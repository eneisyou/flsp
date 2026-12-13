# ==============================================================================
# 【文件定位】MuJoCo MJCF 物理体检与站立稳定性校验模块（py_algo_duckrl/.../sim/model_check.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `sim` 仿真子包 -> 物理资产准入门禁层（纯 CPU MuJoCo，CI 必跑）。
# - 【作用与原理】
#   在提交 Google Colab GPU 训练前，对 `py_model_blend.microduck` 产出的 `scene.xml` / `duck.xml`
#   执行 4 项硬性物理体检（零报错编译、15 关节与执行器顺序严格对齐、200 步站立 PD 保持、零 NaN 且不倒塌）。
# - 【高频命令速查】
#   uv run py-algo-duckrl check-model
#   uv run py-algo-duckrl check-model --steps 500
# ==============================================================================

from __future__ import annotations

from pathlib import Path

import mujoco
import numpy as np
from pydantic import BaseModel, ConfigDict

from py_lib_common import MICRODUCK_JOINT_NAMES, MicroDuckSpec, build_default_microduck_spec


class ModelHealthReport(BaseModel):
    """【作用与原理】一次 MuJoCo MJCF 静态与站立步进体检的结构化报告。"""

    model_config = ConfigDict(frozen=True)

    scene_xml: str
    nq: int
    nv: int
    nu: int
    total_mass_kg: float
    joint_names: tuple[str, ...]
    initial_trunk_z: float
    final_trunk_z: float
    min_upright_cos: float
    steps_simulated: int
    all_finite: bool


def extract_actuated_joint_names(model: mujoco.MjModel) -> tuple[str, ...]:
    """【作用与原理】按执行器索引顺序提取全部驱动关节名，直接核对动作向量映射。"""
    names: list[str] = []
    for act_id in range(model.nu):
        joint_id = int(model.actuator_trnid[act_id, 0])
        j_name = mujoco.mj_id2name(model, mujoco.mjtObj.mjOBJ_JOINT, joint_id)
        if j_name is None:
            raise ValueError(f"执行器 #{act_id} 未绑定有效关节名")
        names.append(j_name)
    return tuple(names)


def validate_microduck_mjcf(
    scene_xml_path: Path,
    *,
    spec: MicroDuckSpec | None = None,
    sim_steps: int = 200,
) -> ModelHealthReport:
    """【作用与原理】加载 `scene.xml` 并运行站立 PD 保持前向仿真，验证物理模型可直接用于 PPO 训练。"""
    robot = spec or build_default_microduck_spec()
    model = mujoco.MjModel.from_xml_path(str(scene_xml_path))
    data = mujoco.MjData(model)

    actuated_names = extract_actuated_joint_names(model)
    if actuated_names != MICRODUCK_JOINT_NAMES:
        raise ValueError(
            f"MJCF 执行器关节顺序与单一事实来源不一致！\n"
            f"期望：{MICRODUCK_JOINT_NAMES}\n"
            f"实际：{actuated_names}"
        )

    key_id = mujoco.mj_name2id(model, mujoco.mjtObj.mjOBJ_KEY, "home")
    if key_id >= 0:
        mujoco.mj_resetDataKeyframe(model, data, key_id)
    else:
        mujoco.mj_resetData(model, data)
        data.qpos[2] = robot.standing_height_m
        data.qpos[3:7] = [1.0, 0.0, 0.0, 0.0]
        data.qpos[7 : 7 + robot.action_dim] = robot.default_joint_positions

    data.ctrl[:] = np.asarray(robot.default_joint_positions, dtype=np.float64)
    mujoco.mj_forward(model, data)
    initial_z = float(data.qpos[2])

    all_finite = True
    min_upright_cos = 1.0
    for _ in range(sim_steps):
        mujoco.mj_step(model, data)
        if not (np.all(np.isfinite(data.qpos)) and np.all(np.isfinite(data.qvel))):
            all_finite = False
            break
        _, qx, qy, _ = data.qpos[3:7]
        upright_cos = float(1.0 - 2.0 * (qx * qx + qy * qy))
        min_upright_cos = min(min_upright_cos, upright_cos)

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
