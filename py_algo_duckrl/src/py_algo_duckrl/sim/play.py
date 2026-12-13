# ==============================================================================
# 【文件定位】ONNX 策略本地 MuJoCo 回放与轨迹数据采集模块（py_algo_duckrl/.../sim/play.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `sim` 仿真子包 -> 本机推理验收与轨迹数据集采集层。
# - 【作用与原理】
#   将 Google Colab 训练并回传的 `policy.onnx` 放在本机 Mac 上直接驱动原生 MuJoCo 仿真，
#   可选弹出交互式 3D 窗口预览，或无头采集 `(obs, actions, qpos)` 落盘为 `.npz` 数据集。
# - 【高频命令速查】
#   uv run py-algo-duckrl play --policy py_algo_duckrl/runs/ppo_local_smoke/exported/policy.onnx --viewer
#   uv run py-algo-duckrl play --policy <policy.onnx> --steps 300 --save-dataset py_algo_duckrl/runs/rollout.npz
# ==============================================================================

from __future__ import annotations

import math
from pathlib import Path

import mujoco
import numpy as np
from pydantic import BaseModel, ConfigDict

from py_lib_common import build_default_microduck_spec, project_gravity_body


class RolloutSummary(BaseModel):
    """【作用与原理】一次 ONNX 策略闭环回放与数据采集的统计摘要。"""

    model_config = ConfigDict(frozen=True)

    steps: int
    mean_trunk_z: float
    final_x_m: float
    dataset_path: str | None = None


def run_onnx_rollout(
    *,
    scene_xml_path: Path,
    policy_onnx_path: Path,
    steps: int = 100,
    vel_cmd: tuple[float, float, float] = (0.20, 0.0, 0.0),
    save_dataset_path: Path | None = None,
    launch_viewer: bool = False,
) -> RolloutSummary:
    """【作用与原理】加载 `policy.onnx` 在本地 MuJoCo 中执行 50Hz 闭环控制并采集轨迹数据。"""
    import onnxruntime as ort

    spec = build_default_microduck_spec()
    model = mujoco.MjModel.from_xml_path(str(scene_xml_path))
    data = mujoco.MjData(model)
    key_id = mujoco.mj_name2id(model, mujoco.mjtObj.mjOBJ_KEY, "home")
    if key_id >= 0:
        mujoco.mj_resetDataKeyframe(model, data, key_id)

    session = ort.InferenceSession(str(policy_onnx_path), providers=["CPUExecutionProvider"])
    default_q = np.asarray(spec.default_joint_positions, dtype=np.float32)
    joint_lower = np.asarray([j.lower_rad for j in spec.joints], dtype=np.float32)
    joint_upper = np.asarray([j.upper_rad for j in spec.joints], dtype=np.float32)

    last_action = np.zeros(spec.action_dim, dtype=np.float32)
    vel_arr = np.asarray(vel_cmd, dtype=np.float32)
    head_jaw_cmd = np.array([0.0, 0.0, 0.0, 0.1], dtype=np.float32)

    obs_hist: list[np.ndarray] = []
    act_hist: list[np.ndarray] = []
    qpos_hist: list[np.ndarray] = []
    trunk_z_hist: list[float] = []

    viewer_ctx = mujoco.viewer.launch_passive(model, data) if launch_viewer else None
    try:
        for step_idx in range(steps):
            phase = (2.0 * math.pi * 1.8 * spec.control_dt * step_idx) % (2.0 * math.pi)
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

            raw_action = session.run(["action"], {"obs": obs[None, :]})[0][0]
            action = np.clip(raw_action, -1.0, 1.0).astype(np.float32)
            target_q = np.clip(default_q + action * spec.action_scale, joint_lower, joint_upper)
            data.ctrl[:] = target_q
            for _ in range(spec.decimation):
                mujoco.mj_step(model, data)

            last_action = action
            obs_hist.append(obs)
            act_hist.append(action)
            qpos_hist.append(data.qpos.copy().astype(np.float32))
            trunk_z_hist.append(float(data.qpos[2]))

            if viewer_ctx is not None:
                viewer_ctx.sync()
    finally:
        if viewer_ctx is not None:
            viewer_ctx.close()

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

    return RolloutSummary(
        steps=steps,
        mean_trunk_z=round(float(np.mean(trunk_z_hist)), 4),
        final_x_m=round(float(data.qpos[0]), 4),
        dataset_path=saved_str,
    )
