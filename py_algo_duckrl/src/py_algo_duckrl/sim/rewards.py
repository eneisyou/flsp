# ==============================================================================
# 【文件定位】双足步态与表情控制纯 NumPy 奖励/终止函数（py_algo_duckrl/.../sim/rewards.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `sim` 仿真子包 -> 奖励塑形与终止判定层（零 PyTorch 依赖）。
# ==============================================================================

from __future__ import annotations

import numpy as np
from numpy.typing import NDArray

from py_algo_duckrl.sim.config import RewardWeights


def compute_locomotion_rewards(
    *,
    base_lin_vel_xy: NDArray[np.float32],
    base_ang_vel_z: NDArray[np.float32],
    vel_cmd: NDArray[np.float32],
    projected_gravity: NDArray[np.float32],
    trunk_height: NDArray[np.float32],
    target_height: NDArray[np.float32],
    joint_pos_rel: NDArray[np.float32],
    actions: NDArray[np.float32],
    last_actions: NDArray[np.float32],
    head_jaw_pos: NDArray[np.float32],
    head_jaw_cmd: NDArray[np.float32],
    foot_contacts: NDArray[np.float32],
    gait_phase_sin: NDArray[np.float32],
    weights: RewardWeights,
) -> tuple[NDArray[np.float32], dict[str, NDArray[np.float32]]]:
    """【作用与原理】批量计算 `(N,)` 维各环境的总奖励与 9 个可解释分项奖励明细。"""
    lin_vel_err = np.sum((vel_cmd[:, :2] - base_lin_vel_xy) ** 2, axis=-1)
    ang_vel_err = (vel_cmd[:, 2] - base_ang_vel_z) ** 2

    desired_left = (gait_phase_sin >= 0.0).astype(np.float32)
    desired_right = 1.0 - desired_left
    foot_match = 1.0 - 0.5 * (
        np.abs(foot_contacts[:, 0] - desired_left) + np.abs(foot_contacts[:, 1] - desired_right)
    )

    head_jaw_err = np.sum((head_jaw_pos - head_jaw_cmd) ** 2, axis=-1)

    terms: dict[str, NDArray[np.float32]] = {
        "track_lin_vel_xy": weights.track_lin_vel_xy * np.exp(-lin_vel_err / 0.12),
        "track_ang_vel_z": weights.track_ang_vel_z * np.exp(-ang_vel_err / 0.20),
        "alive_bonus": np.full_like(trunk_height, weights.alive_bonus, dtype=np.float32),
        "upright_orientation": weights.upright_orientation
        * np.sum(projected_gravity[:, :2] ** 2, axis=-1),
        "base_height": weights.base_height * ((trunk_height - target_height) ** 2),
        "action_rate": weights.action_rate * np.sum((actions - last_actions) ** 2, axis=-1),
        "joint_deviation": weights.joint_deviation * np.sum(joint_pos_rel**2, axis=-1),
        "expressive_head_jaw": weights.expressive_head_jaw * np.exp(-head_jaw_err / 0.25),
        "gait_foot_clearance": weights.gait_foot_clearance * foot_match,
    }

    total = np.zeros_like(trunk_height, dtype=np.float32)
    for value in terms.values():
        total += value.astype(np.float32)

    total = np.clip(total, -5.0, 10.0)
    return total, terms


def compute_terminations(
    *,
    projected_gravity: NDArray[np.float32],
    trunk_height: NDArray[np.float32],
    episode_steps: NDArray[np.int32],
    max_episode_steps: int,
) -> tuple[NDArray[np.bool_], NDArray[np.bool_]]:
    """【作用与原理】区分「跌倒提前终止（terminated）」与「回合超时截断（time_out）」供 PPO 价值引导。"""
    fell_over = (projected_gravity[:, 2] > -0.45) | (trunk_height < 0.10)
    non_finite = (~np.isfinite(trunk_height)) | (~np.all(np.isfinite(projected_gravity), axis=-1))
    terminated = fell_over | non_finite
    time_out = episode_steps >= max_episode_steps
    return terminated, time_out
