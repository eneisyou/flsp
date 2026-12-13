# ==============================================================================
# 【文件定位】MicroDuck 仿真环境、奖励权重与 Colab GPU 档位配置（py_algo_duckrl/.../sim/config.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `sim` 仿真子包 -> 配置与算力预设层。
# - 【作用与原理】
#   1. 集中定义奖励函数权重（`RewardWeights`）与 Sim-to-Real 域随机化参数（`DomainRandomizationConfig`）；
#   2. 针对本机冒烟与 Google Colab 三档显卡显存（T4 15GB / L4 24GB / A100 40GB+），
#      预置 4 套开箱防 OOM 的并发环境数与 PPO 超参数档位（`ColabGpuPreset`）。
# ==============================================================================

from __future__ import annotations

from enum import StrEnum

from pydantic import BaseModel, ConfigDict, Field


class ColabGpuPreset(StrEnum):
    """【作用与原理】面向本地冒烟与 Google Colab 三档 GPU 的训练规模预设。"""

    LOCAL_SMOKE = "local_smoke"
    COLAB_T4 = "t4"
    COLAB_L4 = "l4"
    COLAB_A100 = "a100"


class DomainRandomizationConfig(BaseModel):
    """【作用与原理】Sim-to-Real 域随机化范围（参考 MicroDuck BAM + 机械背隙思想）。"""

    model_config = ConfigDict(frozen=True)

    enabled: bool = True
    friction_range: tuple[float, float] = (0.65, 1.35)
    mass_scale_range: tuple[float, float] = (0.90, 1.12)
    initial_qpos_noise_rad: float = Field(
        0.04, ge=0.0, description="复位时 15 关节初始角度微扰（弧度）"
    )
    obs_noise_std: float = Field(0.015, ge=0.0, description="模拟真实 IMU 与舵机编码器的观测噪声")
    action_delay_prob: float = Field(
        0.15, ge=0.0, le=1.0, description="模拟总线舵机通信 1 步延迟概率"
    )


class RewardWeights(BaseModel):
    """【作用与原理】双足行走 + 头部/鸭嘴表情控制的奖励各项权重配置。"""

    model_config = ConfigDict(frozen=True)

    track_lin_vel_xy: float = 2.0
    track_ang_vel_z: float = 1.0
    alive_bonus: float = 0.5
    upright_orientation: float = -3.0
    base_height: float = -4.0
    action_rate: float = -0.02
    joint_deviation: float = -0.15
    torque_penalty: float = -0.002
    expressive_head_jaw: float = 0.35
    gait_foot_clearance: float = 0.40


class DuckEnvConfig(BaseModel):
    """【作用与原理】单次仿真或 PPO 训练任务的完整环境与算法参数。"""

    model_config = ConfigDict(frozen=True)

    preset: ColabGpuPreset = ColabGpuPreset.LOCAL_SMOKE
    num_envs: int = Field(default=4, ge=1)
    episode_length_s: float = Field(default=15.0, gt=1.0)
    num_steps_per_env: int = Field(default=24, ge=4)
    max_iterations: int = Field(default=300, ge=1)
    learning_rate: float = Field(default=1e-3, gt=0.0)
    actor_hidden_dims: tuple[int, ...] = (128, 128, 64)
    critic_hidden_dims: tuple[int, ...] = (128, 128, 64)
    seed: int = 42
    sim_backend: str = Field(
        default="mujoco_cpu",
        description="mujoco_cpu（本机 Mac 与轻量调试）或 mjlab_warp（Colab CUDA GPU 千级并行）",
    )
    domain_rand: DomainRandomizationConfig = Field(default_factory=DomainRandomizationConfig)
    rewards: RewardWeights = Field(default_factory=RewardWeights)


def build_preset_config(preset: ColabGpuPreset) -> DuckEnvConfig:
    """【作用与原理】根据目标算力档位返回经过验证的 `DuckEnvConfig`。"""
    if preset is ColabGpuPreset.LOCAL_SMOKE:
        return DuckEnvConfig(
            preset=preset,
            num_envs=4,
            num_steps_per_env=16,
            max_iterations=2,
            sim_backend="mujoco_cpu",
        )
    if preset is ColabGpuPreset.COLAB_T4:
        return DuckEnvConfig(
            preset=preset,
            num_envs=64,
            num_steps_per_env=24,
            max_iterations=400,
            sim_backend="mujoco_cpu",
        )
    if preset is ColabGpuPreset.COLAB_L4:
        return DuckEnvConfig(
            preset=preset,
            num_envs=1024,
            num_steps_per_env=24,
            max_iterations=1000,
            sim_backend="mjlab_warp",
        )
    return DuckEnvConfig(
        preset=preset,
        num_envs=4096,
        num_steps_per_env=24,
        max_iterations=1500,
        sim_backend="mjlab_warp",
    )
