# ==============================================================================
# 【文件定位】MuJoCo 仿真子包单元测试（py_algo_duckrl/tests/test_sim.py）
# ------------------------------------------------------------------------------
# - 【作用与原理】零 PyTorch / 零 bpy 依赖，在 GitHub Actions 轻量 CI 中必跑，
#   真实验证 `sim` 子包的 15-DoF MJCF 加载与站立稳定性、奖励函数与终止逻辑。
# ==============================================================================

from __future__ import annotations

import numpy as np

from py_algo_duckrl.sim import (
    ColabGpuPreset,
    RewardWeights,
    build_preset_config,
    compute_locomotion_rewards,
    compute_terminations,
    validate_microduck_mjcf,
)
from py_lib_common import MICRODUCK_JOINT_NAMES, resolve_workspace_paths


def test_microduck_mjcf_loads_and_stands_stably_in_mujoco() -> None:
    """真实调用 MuJoCo C 物理引擎加载仓库内 15-DoF scene.xml 并完成 200 步站立稳定性校验。"""
    scene_xml = resolve_workspace_paths().microduck_mjcf_dir / "scene.xml"
    report = validate_microduck_mjcf(scene_xml, sim_steps=200)

    assert report.all_finite is True
    assert report.nu == 15
    assert report.joint_names == MICRODUCK_JOINT_NAMES
    assert 0.70 <= report.total_mass_kg <= 0.95
    assert report.final_trunk_z > 0.14
    assert report.min_upright_cos > 0.70


def test_locomotion_rewards_and_terminations() -> None:
    """校验准确跟踪速度指令时的奖励高于原地不动，以及倒地 vs 超时截断的区分。"""
    weights = RewardWeights()
    n = 2
    total, terms = compute_locomotion_rewards(
        base_lin_vel_xy=np.array([[0.25, 0.0], [0.0, 0.0]], dtype=np.float32),
        base_ang_vel_z=np.array([0.0, 0.5], dtype=np.float32),
        vel_cmd=np.array([[0.25, 0.0, 0.0], [0.25, 0.0, 0.0]], dtype=np.float32),
        projected_gravity=np.array([[0.0, 0.0, -1.0], [0.7, 0.2, -0.68]], dtype=np.float32),
        trunk_height=np.array([0.215, 0.16], dtype=np.float32),
        target_height=np.array([0.215, 0.215], dtype=np.float32),
        joint_pos_rel=np.zeros((n, 15), dtype=np.float32),
        actions=np.zeros((n, 15), dtype=np.float32),
        last_actions=np.zeros((n, 15), dtype=np.float32),
        head_jaw_pos=np.zeros((n, 4), dtype=np.float32),
        head_jaw_cmd=np.zeros((n, 4), dtype=np.float32),
        foot_contacts=np.array([[1.0, 0.0], [0.0, 1.0]], dtype=np.float32),
        gait_phase_sin=np.array([0.8, 0.8], dtype=np.float32),
        weights=weights,
    )
    assert total[0] > total[1]
    assert "track_lin_vel_xy" in terms

    terminated, time_out = compute_terminations(
        projected_gravity=np.array([[0.0, 0.0, -1.0], [0.95, 0.0, -0.20]], dtype=np.float32),
        trunk_height=np.array([0.21, 0.08], dtype=np.float32),
        episode_steps=np.array([750, 12], dtype=np.int32),
        max_episode_steps=750,
    )
    assert bool(terminated[0]) is False and bool(time_out[0]) is True
    assert bool(terminated[1]) is True and bool(time_out[1]) is False
    assert build_preset_config(ColabGpuPreset.COLAB_A100).num_envs == 4096
