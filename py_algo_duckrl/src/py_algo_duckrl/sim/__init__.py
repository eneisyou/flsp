# ==============================================================================
# 【文件定位】MuJoCo 仿真与回放子包导出（py_algo_duckrl/src/py_algo_duckrl/sim/__init__.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `sim` 仿真子包公共门面。
# - 【规则级别】《架构取舍》
#   本文件刻意不导入依赖 `torch` 和 `rsl_rl` 的 `py_algo_duckrl/src/py_algo_duckrl/sim/vec_env.py`，
#   使无 PyTorch 的 CI 环境可以安全导入 `sim.config`、`sim.model_check`、`sim.rewards` 与 `sim.play`
#   并执行真实 MuJoCo 单元测试；需要 `MicroDuckVecEnv` 时由 `training/ppo.py` 按需局部导入。
# - 【调用链路】
#   * 上游内部模块：`py_algo_duckrl/src/py_algo_duckrl/sim/{config,model_check,play,rewards}.py`；
#   * 下游消费方：`py_algo_duckrl/src/py_algo_duckrl/{__init__,cli}.py` 与
#     `py_algo_duckrl/tests/{test_sim,test_training_and_colab}.py`。
# ==============================================================================

# 导出算力档位枚举、域随机化配置、环境配置、奖励权重配置与预设构造工厂。
from py_algo_duckrl.sim.config import (
    ColabGpuPreset,
    DomainRandomizationConfig,
    DuckEnvConfig,
    RewardWeights,
    build_preset_config,
)

# 导出 MuJoCo MJCF 体检报告模型、执行器关节名提取函数与站立物理体检入口。
from py_algo_duckrl.sim.model_check import (
    ModelHealthReport,
    extract_actuated_joint_names,
    validate_microduck_mjcf,
)

# 导出 ONNX 策略本机 50 Hz 闭环回放摘要模型与回放执行函数（`onnxruntime` 在函数内延迟导入）。
from py_algo_duckrl.sim.play import RolloutSummary, run_onnx_rollout

# 导出纯 NumPy 双足步态与表情控制批量奖励函数和终止/截断判定函数。
from py_algo_duckrl.sim.rewards import compute_locomotion_rewards, compute_terminations

# 显式声明 `py_algo_duckrl.sim` 公共导出符号表，防止 Ruff 误报未使用导入（F401）。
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
