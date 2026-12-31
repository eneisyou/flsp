# ==============================================================================
# 【文件定位】ONNX 策略本地 MuJoCo 回放与轨迹数据采集模块（py_algo_duckrl/src/py_algo_duckrl/sim/play.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `sim` 仿真子包 -> 本机推理验收与轨迹数据集采集层。
# - 【作用与原理】
#   将本机或 Google Colab 训练导出的 `policy.onnx` 直接加载进 ONNX Runtime CPU 会话，
#   严格按照与 `sim/vec_env.py` 1:1 相同的 61 维观测拼接顺序和 50 Hz 控制周期（每控制步执行
#   `spec.decimation = 10` 次 500 Hz MuJoCo 物理步）驱动 MicroDuck 仿真闭环：
#   1. 支持通过 `launch_viewer=True` 弹出交互式 MuJoCo 3D 窗口实时观察步态与姿态；
#   2. 支持通过 `save_dataset_path` 把采集到的 `(obs, actions, qpos)` 压缩保存为 `.npz` 数据集，
#      供离线分析或硬件在环对拍验证。
# - 【调用链路】
#   * 上游调用方：`py_algo_duckrl/src/py_algo_duckrl/cli.py`（`play` 子命令）与
#     `py_algo_duckrl/vmodel/d_put/test_colab_launcher.py` / `vmodel/e_sit/test_training_ppo.py`；
#   * 依赖模块：`py_lib_common/src/py_lib_common/{microduck_spec,math3d}.py`；
#   * 模型来源：`py_algo_duckrl/src/py_algo_duckrl/training/export.py` 导出的 `policy.onnx`。
# - 【高频命令速查】
#   uv run py-algo-duckrl play --policy py_algo_duckrl/runs/ppo_local_smoke/exported/policy.onnx --viewer
#   uv run py-algo-duckrl play --policy <policy.onnx> --steps 300 --save-dataset py_algo_duckrl/runs/rollout.npz
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入标准库三角函数，用于计算 1.8 Hz 步态时钟相位 `(sin, cos)`。
import math

# 引入跨平台路径对象 `Path`。
from pathlib import Path

# 引入 MuJoCo 物理仿真引擎及被动 3D 预览窗口接口（`mujoco.viewer`）。
import mujoco

# 引入 NumPy，用于 61 维单精度观测拼接、动作裁剪与 `.npz` 压缩数据集写出。
import numpy as np

# 引入 Pydantic v2 不可变模型基类与配置字典，用于序列化输出回放统计摘要。
from pydantic import BaseModel, ConfigDict

# 引入默认 15-DoF 机器人规格工厂与机身局部系重力投影函数（定义于 `py_lib_common/src/py_lib_common/`）。
from py_lib_common import build_default_microduck_spec, project_gravity_body


class RolloutSummary(BaseModel):
    """【作用与原理】一次 ONNX 策略本地 50 Hz 闭环回放与数据采集的不可变统计摘要。"""

    # 锁定摘要不可变，供 CLI JSON 输出和单元测试直接断言。
    model_config = ConfigDict(frozen=True)

    # 本次实际执行的 50 Hz 策略控制步数。
    steps: int
    # 全程平均躯干质心高度 `mean(qpos[2])`（米），用于直观判断机器人是否稳住未倒地。
    mean_trunk_z: float
    # 回放结束时躯干沿世界 `+X` 轴的最终前进位移 `qpos[0]`（米）。
    final_x_m: float
    # 若保存了 `.npz` 轨迹数据集则记录其文件路径字符串，否则为 `None`。
    dataset_path: str | None = None


def run_onnx_rollout(
    *,
    # MuJoCo 场景入口文件 `scene.xml` 路径，来自 `cli.py`（`play`）或 `vmodel/d_put/test_colab_launcher.py` / `vmodel/e_sit/test_training_ppo.py`。
    scene_xml_path: Path,
    # 已导出的 `policy.onnx` 模型文件路径（输入 `"obs"` 形状 `(1, 61)`、输出 `"action"` 形状 `(1, 15)`）。
    policy_onnx_path: Path,
    # 50 Hz 策略控制步数（默认 100 步 = 2 秒回放）。
    steps: int = 100,
    # 回放期间固定下发的速度指令 `(vx, vy, yaw_rate)`，默认以 `0.20 m/s` 直线前行。
    vel_cmd: tuple[float, float, float] = (0.20, 0.0, 0.0),
    # 可选 `.npz` 压缩轨迹保存路径；为 `None` 时不落盘数据集。
    save_dataset_path: Path | None = None,
    # 是否弹出本机交互式 MuJoCo 3D 视图窗口；无头测试与批处理采集保持 `False`。
    launch_viewer: bool = False,
) -> RolloutSummary:
    """【作用与原理】用 ONNX Runtime 加载 `policy.onnx`，在本地 MuJoCo 中执行 50 Hz 闭环控制并可选保存 `.npz` 轨迹。"""
    # 延迟导入 `onnxruntime`，使未安装 `[train]` 依赖组的 CI 环境在导入 `py_algo_duckrl.sim` 时不会报错。
    import onnxruntime as ort

    # 加载 15-DoF 规格、编译 MuJoCo 物理模型并用 `home` 屈膝关键帧复位初始状态。
    spec = build_default_microduck_spec()
    model = mujoco.MjModel.from_xml_path(str(scene_xml_path))
    data = mujoco.MjData(model)
    key_id = mujoco.mj_name2id(model, mujoco.mjtObj.mjOBJ_KEY, "home")
    if key_id >= 0:
        mujoco.mj_resetDataKeyframe(model, data, key_id)

    # 创建 ONNX Runtime 纯 CPU 推理会话，并预转换默认站姿角与关节软限位数组为 `float32`。
    session = ort.InferenceSession(str(policy_onnx_path), providers=["CPUExecutionProvider"])
    default_q = np.asarray(spec.default_joint_positions, dtype=np.float32)
    joint_lower = np.asarray([j.lower_rad for j in spec.joints], dtype=np.float32)
    joint_upper = np.asarray([j.upper_rad for j in spec.joints], dtype=np.float32)

    # 初始化上一帧动作零向量、固定速度指令以及回放用默认头嘴表情指令（鸭嘴微张 `0.1 rad`）。
    last_action = np.zeros(spec.action_dim, dtype=np.float32)
    vel_arr = np.asarray(vel_cmd, dtype=np.float32)
    head_jaw_cmd = np.array([0.0, 0.0, 0.0, 0.1], dtype=np.float32)

    # 轨迹采样缓冲区：按时间步收集 61 维观测、15 维动作、22 维完整广义坐标与躯干高度。
    obs_hist: list[np.ndarray] = []
    act_hist: list[np.ndarray] = []
    qpos_hist: list[np.ndarray] = []
    trunk_z_hist: list[float] = []

    # 按需启动被动渲染窗口，并用 `try ... finally` 确保异常退出时也安全关闭窗口句柄。
    viewer_ctx = mujoco.viewer.launch_passive(model, data) if launch_viewer else None
    try:
        for step_idx in range(steps):
            # 以与训练环境 `vec_env.py` 一致的 `1.8 Hz` 频率推进双足步态相位角（弧度制，模 `2*pi`）。
            phase = (2.0 * math.pi * 1.8 * spec.control_dt * step_idx) % (2.0 * math.pi)
            # 严格按 `MicroDuckSpec.observation_slices` 顺序拼接 61 维观测：
            # `3(角速度) + 3(重力投影) + 3(速度指令) + 2(步态相位) + 4(头嘴指令) + 1(高度偏移) + 15(相对关节角) + 15(关节角速度) + 15(上一步动作) = 61`。
            obs = np.concatenate(
                [
                    data.qvel[3:6].astype(np.float32),
                    project_gravity_body(data.qpos[3:7]).astype(np.float32),
                    vel_arr,
                    np.array([math.sin(phase), math.cos(phase)], dtype=np.float32),
                    head_jaw_cmd,
                    np.array([0.0], dtype=np.float32),
                    data.qpos[7 : 7 + spec.action_dim].astype(np.float32) - default_q,
                    data.qvel[6 : 6 + spec.action_dim].astype(np.float32),
                    last_action,
                ]
            ).astype(np.float32)

            # 扩展批量维为 `(1, 61)` 送入 ONNX 策略推理，取回 15 维原始动作并裁剪到 `[-1, 1]`。
            raw_action = session.run(["action"], {"obs": obs[None, :]})[0][0]
            action = np.clip(raw_action, -1.0, 1.0).astype(np.float32)
            # 将归一化动作叠加到默认站姿角并钳位在关节机械限位内，写入 MuJoCo 位置伺服目标 `data.ctrl`。
            target_q = np.clip(default_q + action * spec.action_scale, joint_lower, joint_upper)
            data.ctrl[:] = target_q
            # 按 `spec.decimation = 10` 执行 10 次 500 Hz 物理子步，完成一个 50 Hz（20 ms）控制周期。
            for _ in range(spec.decimation):
                mujoco.mj_step(model, data)

            # 更新上一步动作缓存并记录本步轨迹快照。
            last_action = action
            obs_hist.append(obs)
            act_hist.append(action)
            qpos_hist.append(data.qpos.copy().astype(np.float32))
            trunk_z_hist.append(float(data.qpos[2]))

            # 交互窗口模式下将最新物理状态同步推送到 3D 渲染画面。
            if viewer_ctx is not None:
                viewer_ctx.sync()
    finally:
        # 无论回放正常结束还是中途出错，确保关闭 3D 窗口释放原生图形资源。
        if viewer_ctx is not None:
            viewer_ctx.close()

    # 若指定了数据集输出路径，则堆叠为 `(steps, 61)`、`(steps, 15)`、`(steps, 22)` 数组压缩写入 `.npz`。
    saved_str: str | None = None
    if save_dataset_path is not None:
        save_dataset_path.parent.mkdir(parents=True, exist_ok=True)
        np.savez_compressed(
            save_dataset_path,
            obs=np.stack(obs_hist, axis=0),
            actions=np.stack(act_hist, axis=0),
            qpos=np.stack(qpos_hist, axis=0),
        )
        saved_str = str(save_dataset_path)

    # 返回结构化统计摘要（总步数、平均站立高度、最终前向距离与数据集路径）。
    return RolloutSummary(
        steps=steps,
        mean_trunk_z=round(float(np.mean(trunk_z_hist)), 4),
        final_x_m=round(float(data.qpos[0]), 4),
        dataset_path=saved_str,
    )
