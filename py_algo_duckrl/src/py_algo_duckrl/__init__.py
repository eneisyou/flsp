# ==============================================================================
# 【文件定位】py_algo_duckrl 顶层门面导出（py_algo_duckrl/src/py_algo_duckrl/__init__.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊顶层公共导出层（Public API Facade）。
# - 【作用与原理】
#   刻意只聚合导出**零 PyTorch 依赖**的轻量公共接口（仿真配置、MJCF 体检、纯 NumPy 奖励/终止、
#   ONNX 回放入口以及 Colab 打包与命令构造），确保在未安装 `[train]` 可选依赖的 CI 环境下
#   执行 `import py_algo_duckrl` 绝不会触发 `ModuleNotFoundError: No module named 'torch'`；
#   需要 PyTorch 或 `rsl_rl` 的入口按需从 `py_algo_duckrl.training` 或 `py_algo_duckrl.sim.vec_env` 导入。
# - 【调用链路】
#   * 上游子包：`py_algo_duckrl/src/py_algo_duckrl/sim/__init__.py` 与
#     `py_algo_duckrl/src/py_algo_duckrl/training/colab_launcher.py`；
#   * 下游消费方：外部脚本及轻量单测可直接从顶层 `py_algo_duckrl` 按需导入。
# ==============================================================================

# 导出零 PyTorch 依赖的仿真配置、物理体检、奖励/终止计算与 ONNX 回放函数（定义于 `py_algo_duckrl/src/py_algo_duckrl/sim/`）。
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

# 导出零 PyTorch 依赖的 Google Colab 精简打包、命令组装与远端调度入口（定义于 `py_algo_duckrl/src/py_algo_duckrl/training/colab_launcher.py`）。
from py_algo_duckrl.training.colab_launcher import (
    ColabLaunchConfig,
    build_colab_commands,
    create_colab_bundle,
    launch_colab_training,
)

# 【规则级别】《工程规范》显式声明公共导出清单，避免 Ruff 报未使用导入（F401）并固定对外契约。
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
