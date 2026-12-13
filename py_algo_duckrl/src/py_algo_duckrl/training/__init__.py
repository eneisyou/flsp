# ==============================================================================
# 【文件定位】PPO 训练、部署导出与 Colab 调度子包导出（py_algo_duckrl/.../training/__init__.py）
# ==============================================================================

from py_algo_duckrl.training.colab_launcher import (
    ColabLaunchConfig,
    build_colab_commands,
    create_colab_bundle,
    launch_colab_training,
    resolve_colab_binary,
)
from py_algo_duckrl.training.export import (
    ExportedPolicyBundle,
    export_actor_policy,
    infer_esp32_weights_bin,
    write_esp32_weights_bin,
)
from py_algo_duckrl.training.ppo import (
    TrainingResult,
    build_rsl_rl_train_cfg,
    run_ppo_training,
)

__all__ = [
    "ColabLaunchConfig",
    "ExportedPolicyBundle",
    "TrainingResult",
    "build_colab_commands",
    "build_rsl_rl_train_cfg",
    "create_colab_bundle",
    "export_actor_policy",
    "infer_esp32_weights_bin",
    "launch_colab_training",
    "resolve_colab_binary",
    "run_ppo_training",
    "write_esp32_weights_bin",
]
