# ==============================================================================
# 【文件定位】rsl_rl 6.x PPO 训练编排与自动导出入口（py_algo_duckrl/.../training/ppo.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `training` 训练与上云子包（单向依赖 `sim` 子包）。
# - 【作用与原理】
#   组装 `rsl-rl-lib 6.1.0` `OnPolicyRunner` 配置并驱动 `sim.vec_env.MicroDuckVecEnv` 迭代训练 PPO，
#   结束后自动剥离采样头并导出 `policy.onnx`、`dummy_policy.onnx` 与 `weights.bin`。
# - 【高频命令速查】
#   # 本机极速冒烟验证（2 轮）
#   uv run py-algo-duckrl train --preset local_smoke
#   # 在 Google Colab 远端通过 colab_launcher 自动调用（不建议在本机直接跑 l4/a100 档位）
#   uv run py-algo-duckrl colab-launch --gpu L4 --preset l4 --dry-run
# ==============================================================================

from __future__ import annotations

import logging
from pathlib import Path

from pydantic import BaseModel, ConfigDict

from py_algo_duckrl.sim.config import ColabGpuPreset, DuckEnvConfig, build_preset_config
from py_algo_duckrl.training.export import ExportedPolicyBundle, export_actor_policy
from py_lib_common import build_default_microduck_spec, resolve_workspace_paths

logger = logging.getLogger("flsp_py.duckrl.training")


class TrainingResult(BaseModel):
    """【作用与原理】单次 PPO 训练完成后的检查点路径与导出产物汇总。"""

    model_config = ConfigDict(frozen=True)

    run_dir: str
    checkpoint_path: str
    iterations: int
    device: str
    exported_bundle: ExportedPolicyBundle


def build_rsl_rl_train_cfg(env_cfg: DuckEnvConfig) -> dict:
    """【作用与原理】构造适配 `rsl-rl-lib 6.1.0` 的 `OnPolicyRunner` 完整训练配置字典。

    【规则级别】《架构取舍》
    将 `obs_normalization` 设为 `False`，使导出的 Actor 为纯粹的顺序 `Linear + ELU` MLP，
    确保 ESP32-S3 `weights.bin` 推理零额外统计量且与 PyTorch/ONNX 数值误差 `< 1e-4`。
    """
    return {
        "seed": env_cfg.seed,
        "num_steps_per_env": env_cfg.num_steps_per_env,
        "save_interval": max(1, env_cfg.max_iterations // 4),
        "check_for_nan": True,
        "logger": "tensorboard",
        "obs_groups": {
            "actor": ["policy"],
            "critic": ["critic"],
        },
        "multi_gpu": None,
        "algorithm": {
            "class_name": "PPO",
            "num_learning_epochs": 4,
            "num_mini_batches": 2 if env_cfg.num_envs < 16 else 4,
            "clip_param": 0.2,
            "gamma": 0.99,
            "lam": 0.95,
            "value_loss_coef": 1.0,
            "entropy_coef": 0.01,
            "learning_rate": env_cfg.learning_rate,
            "max_grad_norm": 1.0,
            "use_clipped_value_loss": True,
            "schedule": "adaptive",
            "desired_kl": 0.01,
        },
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
        "critic": {
            "class_name": "MLPModel",
            "hidden_dims": list(env_cfg.critic_hidden_dims),
            "activation": "elu",
            "obs_normalization": False,
        },
    }


def run_ppo_training(
    *,
    preset: ColabGpuPreset = ColabGpuPreset.LOCAL_SMOKE,
    scene_xml_path: Path | None = None,
    output_dir: Path | None = None,
    max_iterations: int | None = None,
    num_envs: int | None = None,
    device: str | None = None,
) -> TrainingResult:
    """【作用与原理】执行完整的 MuJoCo + `rsl_rl` PPO 训练并导出 ONNX / 假模型 / ESP32 权重。"""
    import torch
    from rsl_rl.runners import OnPolicyRunner

    from py_algo_duckrl.sim.vec_env import MicroDuckVecEnv

    paths = resolve_workspace_paths()
    spec = build_default_microduck_spec()
    xml_path = (scene_xml_path or (paths.microduck_mjcf_dir / "scene.xml")).resolve()
    if not xml_path.is_file():
        raise FileNotFoundError(
            f"未找到 MicroDuck 仿真场景文件：{xml_path}\n请先运行：`uv run py-model-blend microduck`"
        )

    base_cfg = build_preset_config(preset)
    overrides: dict = {}
    if max_iterations is not None:
        overrides["max_iterations"] = max_iterations
    if num_envs is not None:
        overrides["num_envs"] = num_envs
    env_cfg = base_cfg.model_copy(update=overrides)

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

    env = MicroDuckVecEnv(xml_path, env_cfg, spec=spec, device=resolved_device)
    train_cfg = build_rsl_rl_train_cfg(env_cfg)
    runner = OnPolicyRunner(env, train_cfg, log_dir=str(run_dir), device=resolved_device)
    runner.learn(num_learning_iterations=env_cfg.max_iterations, init_at_random_ep_len=False)

    final_ckpt = run_dir / f"model_{env_cfg.max_iterations - 1}.pt"
    if not final_ckpt.is_file():
        runner.save(str(final_ckpt))

    exportable_actor = runner.alg.get_policy().as_onnx()
    bundle = export_actor_policy(exportable_actor, run_dir / "exported", spec=spec)

    return TrainingResult(
        run_dir=str(run_dir),
        checkpoint_path=str(final_ckpt),
        iterations=env_cfg.max_iterations,
        device=resolved_device,
        exported_bundle=bundle,
    )
