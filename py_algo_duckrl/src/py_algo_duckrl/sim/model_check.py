# ==============================================================================
# 【文件定位】MuJoCo MJCF 物理体检与站立稳定性校验模块（py_algo_duckrl/src/py_algo_duckrl/sim/model_check.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `sim` 仿真子包 -> 物理资产准入门禁层（纯 CPU MuJoCo，
#   零 PyTorch 依赖，`.github/workflows/put.yml` 轻量 CI 必跑）。
# - 【作用与原理】
#   在把模型送往 Google Colab GPU 耗费算力训练前，先在本机或 CI 用原生 MuJoCo C 物理引擎对
#   `py_algo_duckrl/assets/microduck/{scene.xml,duck.xml}` 执行四道硬体检：
#   1. 编译加载检查：调用 `mujoco.MjModel.from_xml_path` 验证 XML 语法、质量与约束合法无报错；
#   2. 15-DoF 执行器契约检查：调用 `extract_actuated_joint_names` 核对 `model.nu` 个执行器绑定的
#      关节顺序与 `MICRODUCK_JOINT_NAMES` 逐项完全一致；
#   3. 屈膝站立 PD 保持仿真：用 `home` 关键帧复位并将 `data.ctrl` 锁定在默认站姿角，连续步进 `sim_steps` 次；
#   4. 数值稳定性与直立度记录：每步检测 `qpos`/`qvel` 无 `NaN`/`Inf`，并计算机身 `+Z` 轴与世界 `+Z`
#      轴夹角余弦 `R[2, 2] = 1 - 2(qx² + qy²)` 的最小值 `min_upright_cos` 输出结构化体检报告。
# - 【调用链路】
#   * CLI 调用方：`py_algo_duckrl/src/py_algo_duckrl/cli.py`（`check-model` 子命令）；
#   * 单元测试方：`py_algo_duckrl/vmodel/d_put/test_sim.py`（`test_microduck_mjcf_loads_and_stands_stably_in_mujoco`）；
#   * 契约依赖源：`py_lib_common/src/py_lib_common/microduck_spec.py`。
# - 【高频命令速查】
#   uv run py-algo-duckrl check-model
#   uv run py-algo-duckrl check-model --steps 500
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入跨平台路径对象 `Path`。
from pathlib import Path

# 引入 DeepMind MuJoCo 物理引擎 Python 绑定。
import mujoco

# 引入 NumPy，用于有限值检查（`np.isfinite`）、总质量累加与控制向量构造。
import numpy as np

# 引入 Pydantic v2 不可变模型基类与配置字典，用于序列化输出 JSON 体检报告。
from pydantic import BaseModel, ConfigDict

# 引入 15-DoF 标准关节名常量、规格模型与默认规格工厂（定义于 `py_lib_common/src/py_lib_common/microduck_spec.py`）。
from py_lib_common import MICRODUCK_JOINT_NAMES, MicroDuckSpec, build_default_microduck_spec


class ModelHealthReport(BaseModel):
    """【作用与原理】一次 MuJoCo MJCF 静态结构校验与站立前向仿真体检的不可变结构化报告。"""

    # 锁定报告不可变，保证 CLI 输出和单元测试读取的体检指标一致。
    model_config = ConfigDict(frozen=True)

    # 被体检的 `scene.xml` 路径字符串。
    scene_xml: str
    # 广义坐标维度（MicroDuck 为 7 维浮动基座 + 15 维关节 = 22）。
    nq: int
    # 广义速度维度（MicroDuck 为 6 维浮动基座线/角速度 + 15 维关节角速度 = 21）。
    nv: int
    # 执行器数量（MicroDuck 严格等于 15）。
    nu: int
    # MuJoCo 实际编译出的整机总质量（`sum(model.body_mass)`，单位千克，四舍五入至 4 位小数）。
    total_mass_kg: float
    # 按执行器编号 `0..nu-1` 实际绑定顺序提取出的关节名称元组。
    joint_names: tuple[str, ...]
    # 复位后第 0 步躯干质心离地高度 `qpos[2]`（米）。
    initial_trunk_z: float
    # 完成 `sim_steps` 步站立保持后的最终躯干离地高度 `qpos[2]`（米）。
    final_trunk_z: float
    # 仿真全程最小直立余弦 `min(1 - 2(qx² + qy²))`（直立为 `1.0`，倾倒越严重越接近 `0` 或负数）。
    min_upright_cos: float
    # 计划仿真的物理步数（500 Hz 下默认 200 步 = 0.4 秒）。
    steps_simulated: int
    # 仿真全程所有 `qpos` 与 `qvel` 元素是否均保持有限值（无 `NaN` / `Inf` 物理爆炸）。
    all_finite: bool


def extract_actuated_joint_names(
    # 已编译加载的 MuJoCo 静态物理模型对象，来自 `validate_microduck_mjcf`。
    model: mujoco.MjModel,
) -> tuple[str, ...]:
    """【作用与原理】按 `data.ctrl` 执行器索引 `0..model.nu-1` 依次反查所绑定的关节名，校验动作向量映射顺序。"""
    names: list[str] = []
    # 遍历每个执行器编号，读取传动目标表 `actuator_trnid[act_id, 0]` 得到对应的底层关节 ID。
    for act_id in range(model.nu):
        joint_id = int(model.actuator_trnid[act_id, 0])
        # 将整数关节 ID 反查为 XML 中定义的关节名称字符串。
        j_name = mujoco.mj_id2name(model, mujoco.mjtObj.mjOBJ_JOINT, joint_id)
        if j_name is None:
            raise ValueError(f"执行器 #{act_id} 未绑定有效关节名")
        names.append(j_name)
    return tuple(names)


def validate_microduck_mjcf(
    # 待体检的 MuJoCo 场景入口文件 `scene.xml` 路径；来自 `cli.py`（`check-model`）或 `vmodel/d_put/test_sim.py`。
    scene_xml_path: Path,
    *,
    # 可选自定义机器人规格对象；留空时采用 `build_default_microduck_spec()`。
    spec: MicroDuckSpec | None = None,
    # 站立 PD 保持的前向仿真物理步数（500 Hz 步长下 200 步等于 0.4 秒），来自 CLI `--steps` 或单测参数。
    sim_steps: int = 200,
) -> ModelHealthReport:
    """【作用与原理】编译加载 `scene.xml`、核验 15-DoF 执行器顺序并跑通站立 PD 保持前向仿真，输出体检报告。"""
    # 加载机器人规格书并调用 MuJoCo C 引擎编译 XML 模型与运行时状态缓冲区 `MjData`。
    robot = spec or build_default_microduck_spec()
    model = mujoco.MjModel.from_xml_path(str(scene_xml_path))
    data = mujoco.MjData(model)

    # 硬门禁校验：XML 执行器实际绑定的关节顺序必须与 `MICRODUCK_JOINT_NAMES` 逐项完全一致，否则立刻抛错。
    actuated_names = extract_actuated_joint_names(model)
    if actuated_names != MICRODUCK_JOINT_NAMES:
        raise ValueError(
            f"MJCF 执行器关节顺序与单一事实来源不一致！\n"
            f"期望：{MICRODUCK_JOINT_NAMES}\n"
            f"实际：{actuated_names}"
        )

    # 优先用 `duck.xml` 内置的 `home` 屈膝站立关键帧一键复位；若模型无关键帧则手动填入初始高度、单位四元数与默认角。
    key_id = mujoco.mj_name2id(model, mujoco.mjtObj.mjOBJ_KEY, "home")
    if key_id >= 0:
        mujoco.mj_resetDataKeyframe(model, data, key_id)
    else:
        mujoco.mj_resetData(model, data)
        data.qpos[2] = robot.standing_height_m
        data.qpos[3:7] = [1.0, 0.0, 0.0, 0.0]
        data.qpos[7 : 7 + robot.action_dim] = robot.default_joint_positions

    # 将全部 15 个位置伺服执行器的目标位置固定在默认屈膝站姿角，并调用 `mj_forward` 刷新运动学与传感器状态。
    data.ctrl[:] = np.asarray(robot.default_joint_positions, dtype=np.float64)
    mujoco.mj_forward(model, data)
    initial_z = float(data.qpos[2])

    # 连续推进 `sim_steps` 次物理积分，实时监控是否出现 `NaN`/`Inf` 以及躯干最大倾倒程度。
    all_finite = True
    min_upright_cos = 1.0
    for _ in range(sim_steps):
        mujoco.mj_step(model, data)
        # 一旦出现非有限数值（通常因碰撞穿透或刚度过大引发积分爆炸），立刻标记失败并中止循环。
        if not (np.all(np.isfinite(data.qpos)) and np.all(np.isfinite(data.qvel))):
            all_finite = False
            break
        # 从机身四元数 `(qw, qx, qy, qz)` 计算旋转矩阵 `R[2, 2] = 1 - 2(qx² + qy²)`，即机身 `+Z` 轴与世界竖直 `+Z` 轴的夹角余弦。
        _, qx, qy, _ = data.qpos[3:7]
        upright_cos = float(1.0 - 2.0 * (qx * qx + qy * qy))
        min_upright_cos = min(min_upright_cos, upright_cos)

    # 汇总关键结构维度、实际编译总质量与站立物理指标返回不可变报告对象。
    return ModelHealthReport(
        scene_xml=str(scene_xml_path),
        nq=int(model.nq),
        nv=int(model.nv),
        nu=int(model.nu),
        total_mass_kg=round(float(np.sum(model.body_mass)), 4),
        joint_names=actuated_names,
        initial_trunk_z=round(initial_z, 4),
        final_trunk_z=round(float(data.qpos[2]), 4),
        min_upright_cos=round(min_upright_cos, 4),
        steps_simulated=sim_steps,
        all_finite=all_finite,
    )
