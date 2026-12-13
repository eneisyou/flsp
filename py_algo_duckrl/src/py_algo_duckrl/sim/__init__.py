# ==============================================================================
# 【文件定位】MuJoCo 仿真与回放子包导出（py_algo_duckrl/src/py_algo_duckrl/sim/__init__.py）
# ------------------------------------------------------------------------------
# - 【规则级别】《架构取舍》
#   本子包顶层刻意不立即导入依赖 PyTorch 的 `vec_env.py`，确保在无 PyTorch 的 CI 环境中
#   `sim.model_check`、`sim.rewards`、`sim.config` 可以直接运行单元测试。
# ==============================================================================

from py_algo_duckrl.sim.config import (
    ColabGpuPreset,
    DomainRandomizationConfig,
    DuckEnvConfig,
    RewardWeights,
    build_preset_config,
)
from py_algo_duckrl.sim.model_check import (
    ModelHealthReport,
    extract_actuated_joint_names,
    validate_microduck_mjcf,
)
from py_algo_duckrl.sim.play import RolloutSummary, run_onnx_rollout
from py_algo_duckrl.sim.rewards import compute_locomotion_rewards, compute_terminations

__all__ = [
    "ColabGpuPreset",
    "DomainRandomizationConfig",
    "DuckEnvConfig",
    "ModelHealthReport",
    "RewardWeights",
    "RolloutSummary",
    "build_preset_config",
    "compute_locomotion_rewards",
    "compute_terminations",
    "extract_actuated_joint_names",
    "run_onnx_rollout",
    "validate_microduck_mjcf",
]
