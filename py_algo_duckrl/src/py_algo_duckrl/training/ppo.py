# ==============================================================================
# 【文件定位】rsl_rl 6.x PPO 训练编排与自动导出入口（py_algo_duckrl/src/py_algo_duckrl/training/ppo.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `training` 训练与上云子包（单向依赖 `sim` 子包）。
# - 【作用与原理】
#   将算力档位配置 `DuckEnvConfig` 映射为 `rsl-rl-lib` 6.x `OnPolicyRunner` 所需的配置字典，
#   实例化 `py_algo_duckrl/src/py_algo_duckrl/sim/vec_env.py` 中的 `MicroDuckVecEnv` 并执行
#   PPO 策略梯度迭代训练；训练结束后确保写出最终检查点 `model_<last>.pt`，调用
#   `runner.alg.get_policy().as_onnx()` 剥离训练期高斯探索采样头，再交由 `training/export.py`
#   一键产出 `policy.onnx`、`dummy_policy.onnx` 与 `weights.bin`。
# - 【调用链路】
#   * 上游调用方：`py_algo_duckrl/src/py_algo_duckrl/cli.py`（`train` 子命令）、
#     `py_algo_duckrl/src/py_algo_duckrl/training/colab_runner.py`（Colab 容器内通过 CLI 间接触发）与
#     `py_algo_duckrl/vmodel/d_put/test_colab_launcher.py` / `vmodel/e_sit/test_training_ppo.py`；
#   * 下游依赖方：`py_algo_duckrl/src/py_algo_duckrl/sim/{config,vec_env}.py`、
#     `py_algo_duckrl/src/py_algo_duckrl/training/export.py` 与 `py_lib_common`。
# - 【高频命令速查】
#   # 本机极速冒烟验证（2 轮迭代 + 三合一导出）
#   uv run py-algo-duckrl train --preset local_smoke
#   # 在 Google Colab 远端通过 colab-launch 调度（不建议在本机直接跑 l4/a100 档位）
#   uv run py-algo-duckrl colab-launch --gpu L4 --preset l4 --dry-run
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入标准日志模块，使用 `flsp_py.duckrl.training` 记录训练档位、设备与迭代进度。
import logging

# 引入跨平台路径对象 `Path`。
from pathlib import Path

# 引入 Pydantic v2 不可变模型基类与配置字典。
from pydantic import BaseModel, ConfigDict

# 引入算力档位预设枚举、环境配置模型与预设工厂（定义于 `py_algo_duckrl/src/py_algo_duckrl/sim/config.py`）。
from py_algo_duckrl.sim.config import ColabGpuPreset, DuckEnvConfig, build_preset_config

# 引入三合一导出清单模型与导出入口（定义于 `py_algo_duckrl/src/py_algo_duckrl/training/export.py`）。
from py_algo_duckrl.training.export import ExportedPolicyBundle, export_actor_policy

# 引入默认 15-DoF 机器人规格与工作区路径解析函数（定义于 `py_lib_common/src/py_lib_common/`）。
from py_lib_common import build_default_microduck_spec, resolve_workspace_paths

# 获取强化学习训练子包日志记录器。
logger = logging.getLogger("flsp_py.duckrl.training")


class TrainingResult(BaseModel):
    """【作用与原理】单次 PPO 训练任务完成后的运行目录、检查点路径、计算设备与三合一导出摘要。"""

    # 锁定训练结果不可变，供 CLI JSON 输出和自动化测试直接校验。
    model_config = ConfigDict(frozen=True)

    # 本次训练日志、检查点与 `exported/` 子目录所在根目录路径。
    run_dir: str
    # 最终保存的 PyTorch 检查点文件路径（`model_<max_iterations - 1>.pt`）。
    checkpoint_path: str
    # 本次实际执行的 PPO 迭代总轮数。
    iterations: int
    # 本次训练实际使用的 PyTorch 设备标识（`"cuda:0"` 或 `"cpu"`）。
    device: str
    # 嵌套的三合一策略导出清单（含 ONNX、假模型、`weights.bin` 路径、SHA-256 与数值对拍误差）。
    exported_bundle: ExportedPolicyBundle


def build_rsl_rl_train_cfg(
    # 包含种子、步数、迭代轮数、学习率与网络层宽的不可变环境配置，来自 `run_ppo_training`。
    env_cfg: DuckEnvConfig,
) -> dict:
    """【作用与原理】构造适配 `rsl-rl-lib` 6.x `OnPolicyRunner` 的完整训练配置字典（含非对称观测分组）。

    【规则级别】《架构取舍》
    将 Actor 与 Critic 的 `obs_normalization` 均显式设为 `False`，使导出的 Actor 保持为纯粹的
    `Linear + ELU` 顺序 MLP，避免在 ESP32-S3 固件侧额外维护运行时滑动均值/方差统计量，
    并保证 PyTorch / ONNX / `weights.bin` 三端推理误差稳定小于 `1e-4`。
    """
    return {
        # 全局随机数种子，保证网络权重初始化与小批量打乱可复现。
        "seed": env_cfg.seed,
        # 每次 PPO 策略更新前每个环境采集的控制步数。
        "num_steps_per_env": env_cfg.num_steps_per_env,
        # 检查点保存间隔：按总轮数四等分定期落盘（至少每 1 轮保存一次）。
        "save_interval": max(1, env_cfg.max_iterations // 4),
        # 开启 `NaN` 自动检测，物理或梯度异常时立即报错中断而非继续空烧 GPU。
        "check_for_nan": True,
        # 使用 TensorBoard 写出奖励分项、策略损失与价值损失曲线。
        "logger": "tensorboard",
        # 非对称 Actor-Critic 观测分组映射（键名精确对应 `MicroDuckVecEnv._compute_observations` 的 `TensorDict` 键）。
        "obs_groups": {
            "actor": ["policy"],
            "critic": ["critic"],
        },
        # 单卡/单机训练不启用多卡分布式同步。
        "multi_gpu": None,
        # PPO 核心优化超参数配置块。
        "algorithm": {
            "class_name": "PPO",
            # 每轮采集数据复用做 4 个梯度更新 epoch。
            "num_learning_epochs": 4,
            # 环境数少于 16（如 `local_smoke` 4 环境）时用 2 个 mini-batch，否则拆成 4 个 mini-batch。
            "num_mini_batches": 2 if env_cfg.num_envs < 16 else 4,
            # PPO 重要性采样比率裁剪阈值 `epsilon = 0.2`。
            "clip_param": 0.2,
            # 未来回报折扣因子 `gamma = 0.99`（50 Hz 下约对应 2 秒有效视野）。
            "gamma": 0.99,
            # 广义优势估计（GAE）平滑系数 `lambda = 0.95`。
            "lam": 0.95,
            "value_loss_coef": 1.0,
            # 策略熵正则系数 `0.01`，防止训练早期探索方差塌缩过快。
            "entropy_coef": 0.01,
            "learning_rate": env_cfg.learning_rate,
            # 梯度范数裁剪上限 `1.0`，防止偶发大梯度冲毁策略权重。
            "max_grad_norm": 1.0,
            "use_clipped_value_loss": True,
            # 自适应学习率调度：当策略更新 KL 散度偏离 `desired_kl = 0.01` 时自动升降学习率。
            "schedule": "adaptive",
            "desired_kl": 0.01,
        },
        # Actor 策略网络配置（61 维输入 -> `(128, 128, 64)` ELU 隐藏层 -> 15 维高斯动作分布）。
        "actor": {
            "class_name": "MLPModel",
            "hidden_dims": list(env_cfg.actor_hidden_dims),
            "activation": "elu",
            "obs_normalization": False,
            "distribution_cfg": {
                "class_name": "GaussianDistribution",
                "init_std": 0.6,
                "std_type": "scalar",
            },
        },
        # Critic 价值网络配置（64 维特权输入 -> `(128, 128, 64)` ELU 隐藏层 -> 1 维状态价值标量）。
        "critic": {
            "class_name": "MLPModel",
            "hidden_dims": list(env_cfg.critic_hidden_dims),
            "activation": "elu",
            "obs_normalization": False,
        },
    }


def run_ppo_training(
    *,
    # 算力与超参数预设档位，默认 `ColabGpuPreset.LOCAL_SMOKE`（本机 2 轮冒烟）。
    preset: ColabGpuPreset = ColabGpuPreset.LOCAL_SMOKE,
    # 可选自定义 `scene.xml` 路径；留空时默认读取 `py_algo_duckrl/assets/microduck/scene.xml`。
    scene_xml_path: Path | None = None,
    # 可选训练输出目录；留空时默认写入 `py_algo_duckrl/runs/ppo_<preset>`。
    output_dir: Path | None = None,
    # 可选覆写最大 PPO 迭代轮数；为 `None` 时沿用预设档位值。
    max_iterations: int | None = None,
    # 可选覆写并行环境数量；为 `None` 时沿用预设档位值。
    num_envs: int | None = None,
    # 可选显式指定 PyTorch 设备（如 `"cpu"` 或 `"cuda:0"`）；为 `None` 时自动检测 CUDA 可用性。
    device: str | None = None,
) -> TrainingResult:
    """【作用与原理】执行完整的 MuJoCo + `rsl_rl` PPO 训练循环，并在收尾后自动导出 ONNX、假模型与 `weights.bin`。"""
    # 延迟导入重型训练依赖（`torch`、`rsl_rl` 与依赖二者的 `MicroDuckVecEnv`），保证轻量 CI 导入本文件不报错。
    import torch
    from rsl_rl.runners import OnPolicyRunner

    from py_algo_duckrl.sim.vec_env import MicroDuckVecEnv

    # 解析工作区路径与 15-DoF 规格，校验目标 `scene.xml` 已存在。
    paths = resolve_workspace_paths()
    spec = build_default_microduck_spec()
    xml_path = (scene_xml_path or (paths.microduck_mjcf_dir / "scene.xml")).resolve()
    if not xml_path.is_file():
        raise FileNotFoundError(
            f"未找到 MicroDuck 仿真场景文件：{xml_path}\n请先运行：`uv run py-model-blend microduck`"
        )

    # 先按预设档位构造基准配置，再用 `model_copy(update=...)` 不可变派生应用命令行覆写项。
    base_cfg = build_preset_config(preset)
    overrides: dict = {}
    if max_iterations is not None:
        overrides["max_iterations"] = max_iterations
    if num_envs is not None:
        overrides["num_envs"] = num_envs
    env_cfg = base_cfg.model_copy(update=overrides)

    # 决定运行设备（优先显式参数，否则有 CUDA 用 `"cuda:0"`、无 CUDA 退回 `"cpu"`）并创建实验输出目录。
    resolved_device = device or ("cuda:0" if torch.cuda.is_available() else "cpu")
    run_dir = (output_dir or (paths.duckrl_runs_dir / f"ppo_{preset.value}")).resolve()
    run_dir.mkdir(parents=True, exist_ok=True)

    logger.info(
        "启动 MicroDuck 15-DoF PPO 训练：preset=%s, num_envs=%d, iters=%d, device=%s",
        preset.value,
        env_cfg.num_envs,
        env_cfg.max_iterations,
        resolved_device,
    )

    # 实例化 MuJoCo 并行环境与 `rsl_rl` `OnPolicyRunner` 并启动完整 PPO 迭代学习。
    env = MicroDuckVecEnv(xml_path, env_cfg, spec=spec, device=resolved_device)
    train_cfg = build_rsl_rl_train_cfg(env_cfg)
    runner = OnPolicyRunner(env, train_cfg, log_dir=str(run_dir), device=resolved_device)
    runner.learn(num_learning_iterations=env_cfg.max_iterations, init_at_random_ep_len=False)

    # 确保最后一轮检查点一定落盘（当 `max_iterations - 1` 未恰好命中 `save_interval` 时主动补存一次）。
    final_ckpt = run_dir / f"model_{env_cfg.max_iterations - 1}.pt"
    if not final_ckpt.is_file():
        runner.save(str(final_ckpt))

    # 通过 `rsl_rl` 内置 `.as_onnx()` 获取去除了训练探索噪声采样头的纯确定性 Actor，并执行三合一跨端导出与数值对拍。
    exportable_actor = runner.alg.get_policy().as_onnx()
    bundle = export_actor_policy(exportable_actor, run_dir / "exported", spec=spec)

    # 返回完整训练与导出结果摘要。
    return TrainingResult(
        run_dir=str(run_dir),
        checkpoint_path=str(final_ckpt),
        iterations=env_cfg.max_iterations,
        device=resolved_device,
        exported_bundle=bundle,
    )
