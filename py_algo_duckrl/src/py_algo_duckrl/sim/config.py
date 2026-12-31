# ==============================================================================
# 【文件定位】MicroDuck 仿真环境、奖励权重与 Colab GPU 档位配置（py_algo_duckrl/src/py_algo_duckrl/sim/config.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `sim` 仿真子包 -> 配置与算力预设层（零 PyTorch 依赖）。
# - 【作用与原理】
#   集中以 Pydantic v2 不可变模型定义四类训练与仿真超参数：
#   1. `ColabGpuPreset`：针对本机快速冒烟（`local_smoke`）与 Google Colab 三档显卡
#      （T4 15 GB / L4 24 GB / A100 40 GB+）划分的 4 档算力枚举；
#   2. `DomainRandomizationConfig`：Sim-to-Real 域随机化范围配置（其中 `initial_qpos_noise_rad`、
#      `obs_noise_std` 与 `action_delay_prob` 已由 `sim/vec_env.py` 生效，`friction_range` 与
#      `mass_scale_range` 作为物理参数域随机化预留项供未来接入）；
#   3. `RewardWeights`：双足步态跟踪、姿态平衡、动作平滑与头嘴表情奖励的各项系数（其中 9 项已接入
#      `sim/rewards.py`，`torque_penalty` 预留给未来力矩惩罚项接入）；
#   4. `DuckEnvConfig` 与 `build_preset_config`：按档位组装防显存溢出的并发环境数、迭代轮数与网络尺寸。
# - 【调用链路】
#   * 下游消费方：`py_algo_duckrl/src/py_algo_duckrl/sim/{rewards,vec_env}.py`、
#     `py_algo_duckrl/src/py_algo_duckrl/training/{ppo,colab_launcher}.py`、
#     `py_algo_duckrl/src/py_algo_duckrl/cli.py` 与 `py_algo_duckrl/vmodel/d_put/`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入 Python 3.11+ 字符串枚举基类 `StrEnum`，使档位值可直接被 Typer CLI 与 Pydantic JSON 解析。
from enum import StrEnum

# 引入 Pydantic v2 不可变模型基类、配置字典与字段约束声明函数。
from pydantic import BaseModel, ConfigDict, Field


class ColabGpuPreset(StrEnum):
    """【作用与原理】面向本机冒烟验证与 Google Colab 三档 GPU 显存规格的训练规模预设枚举。"""

    # 本机 macOS/Linux CPU 极速冒烟档（4 并行环境 × 2 轮迭代，秒级跑完并验证导出链路）。
    LOCAL_SMOKE = "local_smoke"
    # Colab T4（15 GB 显存）中小规模档（64 并行环境 × 400 轮迭代）。
    COLAB_T4 = "t4"
    # Colab L4（24 GB 显存）中高规模档（1024 并行环境 × 1000 轮迭代）。
    COLAB_L4 = "l4"
    # Colab A100（40 GB+ 显存）大规模档（4096 并行环境 × 1500 轮迭代）。
    COLAB_A100 = "a100"


class DomainRandomizationConfig(BaseModel):
    """【作用与原理】Sim-to-Real 域随机化范围配置，用来缩小仿真与真实 3D 打印舵机硬件间的动力学差距。"""

    # 锁定实例不可变，避免训练中途意外篡改噪声或延迟概率。
    model_config = ConfigDict(frozen=True)

    # 域随机化总开关；设为 `False` 时 `sim/vec_env.py` 会关闭复位关节微扰、观测噪声和动作延迟。
    enabled: bool = True
    # 地面摩擦系数缩放区间（预留给未来在 MuJoCo/Warp 后端按回合随机化 `geom_friction`）。
    friction_range: tuple[float, float] = (0.65, 1.35)
    # 刚体质量缩放区间（预留给未来按回合随机化 `body_mass` 以抵抗装配重量误差）。
    mass_scale_range: tuple[float, float] = (0.90, 1.12)
    # 回合复位时施加到 15 个关节初始角度的均匀随机扰动幅度（弧度，已在 `vec_env.py._reset_envs` 生效）。
    initial_qpos_noise_rad: float = Field(
        0.04, ge=0.0, description="复位时 15 关节初始角度微扰（弧度）"
    )
    # 叠加在 61 维 `policy_obs` 上的零均值高斯噪声标准差（已在 `vec_env.py._compute_observations` 生效）。
    obs_noise_std: float = Field(0.015, ge=0.0, description="模拟真实 IMU 与舵机编码器的观测噪声")
    # 每个控制步发生 1 步动作延迟的概率（0~1，已在 `vec_env.py.step` 生效，模拟串口总线舵机通信抖动）。
    action_delay_prob: float = Field(
        0.15, ge=0.0, le=1.0, description="模拟总线舵机通信 1 步延迟概率"
    )


class RewardWeights(BaseModel):
    """【作用与原理】双足行走与头部/鸭嘴表情控制的各项奖励权重（正数为激励项，负数为惩罚项）。"""

    # 锁定权重对象不可变，确保单次训练全程奖励函数标准恒定。
    model_config = ConfigDict(frozen=True)

    # 平面线速度 `(vx, vy)` 指数核跟踪奖励权重（核心驱动项）。
    track_lin_vel_xy: float = 2.0
    # 绕 Z 轴偏航角速度 `yaw_rate` 指数核跟踪奖励权重。
    track_ang_vel_z: float = 1.0
    # 每存活一个控制步的恒定基础奖励，鼓励策略先学会稳住不倒。
    alive_bonus: float = 0.5
    # 躯干倾角惩罚权重（乘以机身重力投影 `gx² + gy²`，倾斜越严重扣分越多）。
    upright_orientation: float = -3.0
    # 躯干高度偏离目标高度惩罚权重（乘以 `(z - z_target)²`）。
    base_height: float = -4.0
    # 相邻两步动作变化率惩罚权重（乘以 `||a_t - a_{t-1}||²`，抑制舵机高频抖动）。
    action_rate: float = -0.02
    # 关节角度偏离默认屈膝站姿的二次惩罚权重（乘以 `||q - q_default||²`，防止劈叉或奇怪姿态）。
    joint_deviation: float = -0.15
    # 执行器输出力矩二次惩罚预留权重（当前 `sim/rewards.py` 未启用，保留供后续接入 `data.actuator_force`）。
    torque_penalty: float = -0.002
    # 头部三轴与鸭嘴共 4 关节跟踪表情指令的指数核奖励权重。
    expressive_head_jaw: float = 0.35
    # 左右脚触地状态与周期步态时钟相位一致性的奖励权重，引导形成左右交替迈步。
    gait_foot_clearance: float = 0.40


class DuckEnvConfig(BaseModel):
    """【作用与原理】单次仿真或 `rsl_rl` PPO 训练任务的完整环境规模、网络结构与算法超参数。"""

    # 锁定配置不可变；需要覆写单个字段时在 `training/ppo.py` 中使用 `base_cfg.model_copy(update=...)`。
    model_config = ConfigDict(frozen=True)

    # 当前配置来源的算力档位枚举标识。
    preset: ColabGpuPreset = ColabGpuPreset.LOCAL_SMOKE
    # 并行仿真环境实例个数（`>= 1`），由 `MicroDuckVecEnv` 创建对应数量的 `MjData`。
    num_envs: int = Field(default=4, ge=1)
    # 单个回合最长仿真秒数（`> 1.0`；在 50 Hz 下 15.0 秒对应 `max_episode_length = 750` 步）。
    episode_length_s: float = Field(default=15.0, gt=1.0)
    # 每次 PPO 策略更新前，单个并行环境连续采样的控制步数（`>= 4`）。
    num_steps_per_env: int = Field(default=24, ge=4)
    # PPO 训练总迭代轮数（`>= 1`）。
    max_iterations: int = Field(default=300, ge=1)
    # Adam 优化器初始学习率（配合 `schedule="adaptive"` 随 KL 散度动态调整）。
    learning_rate: float = Field(default=1e-3, gt=0.0)
    # Actor 策略网络各隐藏层神经元宽度（61 -> 128 -> 128 -> 64 -> 15，适合 ESP32-S3 轻量部署）。
    actor_hidden_dims: tuple[int, ...] = (128, 128, 64)
    # Critic 价值网络各隐藏层神经元宽度（64 -> 128 -> 128 -> 64 -> 1，仅训练期使用）。
    critic_hidden_dims: tuple[int, ...] = (128, 128, 64)
    # 全局随机种子，同步传给 `MicroDuckVecEnv` NumPy 随机数生成器与 `rsl_rl` 训练器保证可复现。
    seed: int = 42
    # 推荐仿真后端标签（`"mujoco_cpu"` 或 `"mjlab_warp"`；当前 `training/ppo.py` 均通过 `MicroDuckVecEnv` 执行，该字段用于区分预设档位意图）。
    sim_backend: str = Field(
        default="mujoco_cpu",
        description="mujoco_cpu（本机 Mac 与轻量调试）或 mjlab_warp（Colab CUDA GPU 千级并行）",
    )
    # 嵌套的域随机化配置对象，默认按 `DomainRandomizationConfig()` 初始化。
    domain_rand: DomainRandomizationConfig = Field(default_factory=DomainRandomizationConfig)
    # 嵌套的奖励权重配置对象，默认按 `RewardWeights()` 初始化。
    rewards: RewardWeights = Field(default_factory=RewardWeights)


def build_preset_config(
    # 目标算力档位枚举值；来自 `cli.py`（`--preset`）、`training/ppo.py` 或单元测试 `vmodel/d_put/test_sim.py`。
    preset: ColabGpuPreset,
) -> DuckEnvConfig:
    """【作用与原理】按目标算力档位返回预设好并行环境数与迭代轮数的不可变 `DuckEnvConfig`。"""
    if preset is ColabGpuPreset.LOCAL_SMOKE:
        # 本机极速冒烟：4 环境 × 16 步 × 2 轮，用于验证训练与导出代码逻辑正确。
        return DuckEnvConfig(
            preset=preset,
            num_envs=4,
            num_steps_per_env=16,
            max_iterations=2,
            sim_backend="mujoco_cpu",
        )
    if preset is ColabGpuPreset.COLAB_T4:
        # Colab T4 档：64 环境 × 24 步 × 400 轮。
        return DuckEnvConfig(
            preset=preset,
            num_envs=64,
            num_steps_per_env=24,
            max_iterations=400,
            sim_backend="mujoco_cpu",
        )
    if preset is ColabGpuPreset.COLAB_L4:
        # Colab L4 档：1024 环境 × 24 步 × 1000 轮，面向 GPU 加速大规模并行采样。
        return DuckEnvConfig(
            preset=preset,
            num_envs=1024,
            num_steps_per_env=24,
            max_iterations=1000,
            sim_backend="mjlab_warp",
        )
    # 其余情况（即 `ColabGpuPreset.COLAB_A100`）：4096 环境 × 24 步 × 1500 轮。
    return DuckEnvConfig(
        preset=preset,
        num_envs=4096,
        num_steps_per_env=24,
        max_iterations=1500,
        sim_backend="mjlab_warp",
    )
