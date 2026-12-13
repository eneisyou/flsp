# ==============================================================================
# 【文件定位】py_algo_duckrl 顶层门面导出（py_algo_duckrl/src/py_algo_duckrl/__init__.py）
# ------------------------------------------------------------------------------
# - 【作用与原理】
#   仅聚合导出零 PyTorch 依赖的轻量公共 API（确保 CI 环境下导入顶层包不会触发 `torch` 缺包报错）；
#   需要训练或导出的重型入口按需从 `py_algo_duckrl.training` 或 `py_algo_duckrl.sim.vec_env` 导入。
# ==============================================================================

from py_algo_duckrl.sim import (
    ColabGpuPreset,
    DomainRandomizationConfig,
    DuckEnvConfig,
    ModelHealthReport,
    RewardWeights,
    RolloutSummary,
    build_preset_config,
    compute_locomotion_rewards,
    compute_terminations,
    run_onnx_rollout,
    validate_microduck_mjcf,
)
from py_algo_duckrl.training.colab_launcher import (
    ColabLaunchConfig,
    build_colab_commands,
    create_colab_bundle,
    launch_colab_training,
)

__all__ = [
    "ColabGpuPreset",
    "ColabLaunchConfig",
    "DomainRandomizationConfig",
    "DuckEnvConfig",
    "ModelHealthReport",
    "RewardWeights",
    "RolloutSummary",
    "build_colab_commands",
    "build_preset_config",
    "compute_locomotion_rewards",
    "compute_terminations",
    "create_colab_bundle",
    "launch_colab_training",
    "run_onnx_rollout",
    "validate_microduck_mjcf",
]
