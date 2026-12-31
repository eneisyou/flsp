# ==============================================================================
# 【文件定位】MuJoCo 仿真子包单元测试（py_algo_duckrl/vmodel/d_put/test_sim.py）
# ------------------------------------------------------------------------------
# - 所属层级：Python 单元测试层（PUT / `py_algo_duckrl/vmodel/d_put/`），零 PyTorch 与零 `bpy` 依赖，
#   在本地 `uv run pytest` 与 `.github/workflows/put.yml` 轻量 CI 中每次必跑。
# - 【作用与原理】
#   包含 2 条纯仿真单元测试：
#   1. `test_microduck_mjcf_loads_and_stands_stably_in_mujoco`：真正调用 MuJoCo C 物理引擎编译
#      仓库内 `py_algo_duckrl/assets/microduck/scene.xml` 并连续步进 200 步（0.4 秒），
#      断言零 `NaN`/发散、15 执行器顺序与 `MICRODUCK_JOINT_NAMES` 严格一致、整机质量落在 `[0.70, 0.95] kg`、
#      最终躯干高度 `> 0.14 m` 且全程最小直立余弦 `> 0.70`；
#   2. `test_locomotion_rewards_and_terminations`：批量构造两个对照环境（样本 0 精准跟速+直立+踩准步态；
#      样本 1 原地不动+倾斜+踩反步态），验证样本 0 总奖励显著高于样本 1，同时验证 `compute_terminations`
#      能把「走满 750 步截断」与「跌倒提前终止」准确区分，并验证 A100 预设环境数为 4096。
# - 【调用链路】
#   * 被测模块：`py_algo_duckrl/src/py_algo_duckrl/sim/{model_check,rewards,config}.py`；
#   * 被测物理资产：`py_algo_duckrl/assets/microduck/{scene.xml,duck.xml}`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入 `Path`、`mujoco`、`numpy`、`pytest` 用于边缘场景覆盖与异常断言。
from pathlib import Path

import mujoco
import numpy as np
import pytest

# 从 `py_algo_duckrl.sim` 零 PyTorch 门面导入待测体检、奖励、终止与预设函数。
from py_algo_duckrl.sim import (
    ColabGpuPreset,
    RewardWeights,
    build_preset_config,
    compute_locomotion_rewards,
    compute_terminations,
    validate_microduck_mjcf,
)

# 导入 15-DoF 标准关节顺序常量与工作区路径解析函数。
from py_lib_common import MICRODUCK_JOINT_NAMES, resolve_workspace_paths


def test_microduck_mjcf_loads_and_stands_stably_in_mujoco() -> None:
    """真实调用 MuJoCo C 物理引擎加载仓库内 15-DoF `scene.xml` 并完成 200 步站立稳定性校验。"""
    # 定位仓库内提交的 MuJoCo 场景入口并运行 200 步（500 Hz 下 0.4 秒）站立 PD 保持体检。
    scene_xml = resolve_workspace_paths().microduck_mjcf_dir / "scene.xml"
    report = validate_microduck_mjcf(scene_xml, sim_steps=200)

    # 校验无数值发散、15 执行器顺序零错位、整机质量合理、未塌地且保持稳定直立姿态。
    assert report.all_finite is True
    assert report.nu == 15
    assert report.joint_names == MICRODUCK_JOINT_NAMES
    assert 0.70 <= report.total_mass_kg <= 0.95
    assert report.final_trunk_z > 0.14
    assert report.min_upright_cos > 0.70


def test_locomotion_rewards_and_terminations() -> None:
    """校验准确跟踪速度指令时的奖励高于原地倾斜样本，以及跌倒提前终止与满步数超时的严格区分。"""
    weights = RewardWeights()
    # 构造 2 个并行样本：样本 0 完全匹配指令且直立合拍；样本 1 速度为零、偏航超速、躯干歪斜且脚触地反相。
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
    # 断言良好步态样本总奖励严格高于差样本，且分项字典包含核心速度跟踪项。
    assert total[0] > total[1]
    assert "track_lin_vel_xy" in terms

    # 校验终止判定：样本 0 直立走满 750 步应判为 `time_out=True, terminated=False`；
    # 样本 1 倾倒（`gz=-0.20 > -0.45`）且塌地（`z=0.08 < 0.10`）应判为 `terminated=True, time_out=False`。
    terminated, time_out = compute_terminations(
        projected_gravity=np.array([[0.0, 0.0, -1.0], [0.95, 0.0, -0.20]], dtype=np.float32),
        trunk_height=np.array([0.21, 0.08], dtype=np.float32),
        episode_steps=np.array([750, 12], dtype=np.int32),
        max_episode_steps=750,
    )
    assert bool(terminated[0]) is False and bool(time_out[0]) is True
    assert bool(terminated[1]) is True and bool(time_out[1]) is False
    # 核验全部 4 档 Colab/本机 GPU 算力预设的环境数配置，覆盖 `build_preset_config` 全部分支。
    assert build_preset_config(ColabGpuPreset.LOCAL_SMOKE).num_envs == 4
    assert build_preset_config(ColabGpuPreset.COLAB_T4).num_envs == 64
    assert build_preset_config(ColabGpuPreset.COLAB_L4).num_envs == 1024
    assert build_preset_config(ColabGpuPreset.COLAB_A100).num_envs == 4096


def test_model_check_handles_no_keyframe_and_mismatched_actuators(
    # Pytest 内置临时沙盒目录夹具，用于存放无关键帧与错位执行器的测试 XML 文件。
    tmp_path: Path,
) -> None:
    """校验无 `home` 关键帧时的手动复位分支，以及执行器关节顺序不一致时的拦截报错分支。"""
    # 1. 复制仓库内 `duck.xml` 并移除 `<keyframe>` 段，验证 `validate_microduck_mjcf` 手动复位兜底仍能通过。
    mjcf_dir = resolve_workspace_paths().microduck_mjcf_dir
    duck_xml = (mjcf_dir / "duck.xml").read_text(encoding="utf-8")
    no_key_start = duck_xml.find("<keyframe>")
    no_key_end = duck_xml.find("</keyframe>")
    if no_key_start != -1 and no_key_end != -1:
        duck_no_key = duck_xml[:no_key_start] + duck_xml[no_key_end + len("</keyframe>") :]
    else:
        duck_no_key = duck_xml
    no_key_path = tmp_path / "duck_no_key.xml"
    no_key_path.write_text(duck_no_key, encoding="utf-8")
    report = validate_microduck_mjcf(no_key_path, sim_steps=5)
    assert report.all_finite is True
    assert report.nu == 15

    # 2. 构造仅含 1 个执行器的精简 MJCF，确认顺序不一致时 `validate_microduck_mjcf` 立刻抛 ValueError。
    bad_xml = tmp_path / "bad.xml"
    bad_xml.write_text(
        "<mujoco><worldbody><body name='b'><joint name='j0' type='hinge'/>"
        "<geom type='box' size='0.1 0.1 0.1' mass='1'/></body></worldbody>"
        "<actuator><position name='a0' joint='j0'/></actuator></mujoco>",
        encoding="utf-8",
    )
    with pytest.raises(ValueError, match="不一致"):
        validate_microduck_mjcf(bad_xml, sim_steps=1)
    assert mujoco.MjModel.from_xml_path(str(bad_xml)).nu == 1
