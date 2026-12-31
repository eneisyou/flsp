# ==============================================================================
# 【文件定位】PPO 训练、部署导出与 Colab 调度子包导出（py_algo_duckrl/src/py_algo_duckrl/training/__init__.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `training` 训练与上云子包门面。
# - 【作用与原理】
#   聚合重新导出 Google Colab 精简打包与调度器（`colab_launcher.py`）、ONNX/假模型/ESP32
#   三合一导出器（`export.py`）与 `rsl_rl` PPO 训练编排器（`ppo.py`）；三个子模块内部均采用
#   延迟导入 `torch`/`rsl_rl`/`onnxruntime`，因此在无 `[train]` 依赖的 CI 环境中导入本子包同样安全。
# - 【调用链路】
#   * 上游内部实现：`py_algo_duckrl/src/py_algo_duckrl/training/{colab_launcher,export,ppo}.py`；
#   * 下游消费方：`py_algo_duckrl/src/py_algo_duckrl/cli.py` 与
#     `py_algo_duckrl/vmodel/d_put/test_colab_launcher.py` / `vmodel/e_sit/test_training_ppo.py`。
# ==============================================================================

# 导出 Colab 远端调度配置类、精简打包函数、命令生成函数、调度入口与 CLI 二进制探测函数。
from py_algo_duckrl.training.colab_launcher import (
    ColabLaunchConfig,
    build_colab_commands,
    create_colab_bundle,
    launch_colab_training,
    resolve_colab_binary,
)

# 导出三合一策略导出清单模型、总导出函数及 ESP32 `DKW1` 权重读写与推理对拍函数。
from py_algo_duckrl.training.export import (
    ExportedPolicyBundle,
    export_actor_policy,
    infer_esp32_weights_bin,
    write_esp32_weights_bin,
)

# 导出 PPO 训练结果模型、`rsl_rl` 配置工厂与训练总入口。
from py_algo_duckrl.training.ppo import (
    TrainingResult,
    build_rsl_rl_train_cfg,
    run_ppo_training,
)

# 显式锁定 `py_algo_duckrl.training` 公共导出符号表，防止 Ruff 误报未使用导入（F401）。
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
