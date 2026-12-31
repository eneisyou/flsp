# ==============================================================================
# 【文件定位】双足步态与表情控制纯 NumPy 奖励/终止函数（py_algo_duckrl/src/py_algo_duckrl/sim/rewards.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `sim` 仿真子包 -> 批量奖励塑形与终止判定层（零 PyTorch 依赖）。
# - 【作用与原理】
#   提供两个面向 `(N,)` 批量并行环境的纯 NumPy 向量化函数：
#   1. `compute_locomotion_rewards`：将速度指令跟踪、存活奖励、躯干直立、高度保持、动作平滑、
#      默认站姿正则、头部/鸭嘴表情跟踪与周期双脚触地节奏共 9 个可解释分项奖励加权求和并裁剪至
#      `[-5.0, 10.0]`（同时返回分项字典供 TensorBoard 逐项记录曲线）；
#   2. `compute_terminations`：严格区分「跌倒或数值发散导致的真实提前终止 `terminated`」与
#      「达到最长回合步数导致的截断 `time_out`」，供 `rsl_rl` PPO 在超时处保留价值函数引导
#      （Value Bootstrapping）而非把正常走满 15 秒误当成失败清零回报。
# - 【调用链路】
#   * 上游调用方：`py_algo_duckrl/src/py_algo_duckrl/sim/vec_env.py`（`MicroDuckVecEnv.step`）与
#     `py_algo_duckrl/vmodel/d_put/test_sim.py`（`test_locomotion_rewards_and_terminations`）；
#   * 权重来源：`py_algo_duckrl/src/py_algo_duckrl/sim/config.py` 中的 `RewardWeights`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 泛型数组标注风格。
from __future__ import annotations

# 引入 NumPy 执行 `(N,)` 批量向量化指数核、平方误差与布尔掩码计算。
import numpy as np

# 引入 NumPy 泛型数组类型标注，精确约束单精度浮点与整型/布尔掩码维度类型。
from numpy.typing import NDArray

# 引入奖励权重不可变配置模型（定义于 `py_algo_duckrl/src/py_algo_duckrl/sim/config.py`）。
from py_algo_duckrl.sim.config import RewardWeights


def compute_locomotion_rewards(
    *,
    # 形状 `(N, 2)`：各并行环境躯干在世界 XY 平面的实际线速度 `(vx, vy)`，来自 `vec_env.py` 中 `data.qvel[0:2]`。
    base_lin_vel_xy: NDArray[np.float32],
    # 形状 `(N,)`：各环境躯干绕 Z 轴的实际偏航角速度 `wz`，来自 `data.qvel[5]`。
    base_ang_vel_z: NDArray[np.float32],
    # 形状 `(N, 3)`：当前回合目标速度指令 `(cmd_vx, cmd_vy, cmd_yaw_rate)`，来自 `MicroDuckVecEnv._vel_cmd`。
    vel_cmd: NDArray[np.float32],
    # 形状 `(N, 3)`：机身局部坐标系重力单位向量投影，直立时为 `[0, 0, -1]`，来自 `project_gravity_body`。
    projected_gravity: NDArray[np.float32],
    # 形状 `(N,)`：各环境当前躯干质心离地高度 `data.qpos[2]`（米）。
    trunk_height: NDArray[np.float32],
    # 形状 `(N,)`：各环境的目标站立躯干高度（默认 `0.215 m`），来自 `MicroDuckVecEnv._height_cmd`。
    target_height: NDArray[np.float32],
    # 形状 `(N, 15)`：15 个关节相对默认屈膝站姿的角度偏差 `q - q_default`（弧度）。
    joint_pos_rel: NDArray[np.float32],
    # 形状 `(N, 15)`：当前控制步策略输出的归一化动作向量 `a_t`。
    actions: NDArray[np.float32],
    # 形状 `(N, 15)`：上一控制步策略输出的归一化动作向量 `a_{t-1}`，用于计算动作变化率惩罚。
    last_actions: NDArray[np.float32],
    # 形状 `(N, 4)`：头部三轴与鸭嘴 4 关节实际角度（对应 15 关节索引 `6:10`：`head_pitch/yaw/roll + jaw`）。
    head_jaw_pos: NDArray[np.float32],
    # 形状 `(N, 4)`：头部与鸭嘴的目标表情角度指令，来自 `MicroDuckVecEnv._head_jaw_cmd`。
    head_jaw_cmd: NDArray[np.float32],
    # 形状 `(N, 2)`：左右脚触地二值标志（`1.0` 表示触地、`0.0` 表示抬脚），来自脚底 `<touch>` 传感器。
    foot_contacts: NDArray[np.float32],
    # 形状 `(N,)`：当前周期步态相位的正弦值 `sin(phase)`；`>= 0` 期望左脚支撑、`< 0` 期望右脚支撑。
    gait_phase_sin: NDArray[np.float32],
    # 各项奖励加权系数配置对象，来自 `DuckEnvConfig.rewards`。
    weights: RewardWeights,
) -> tuple[NDArray[np.float32], dict[str, NDArray[np.float32]]]:
    """【作用与原理】批量计算 `(N,)` 维各环境的总奖励与 9 个可解释分项奖励明细字典。"""
    # 计算平面线速度平方误差 `||cmd_xy - v_xy||²` 与偏航角速度平方误差 `(cmd_wz - wz)²`。
    lin_vel_err = np.sum((vel_cmd[:, :2] - base_lin_vel_xy) ** 2, axis=-1)
    ang_vel_err = (vel_cmd[:, 2] - base_ang_vel_z) ** 2

    # 根据步态时钟正弦符号生成单脚交替支撑期望模板：正半周左脚着地右脚抬起，负半周反之；
    # `foot_match` 落在 `[0.0, 1.0]`，双脚状态与节拍完全吻合时得 `1.0`。
    desired_left = (gait_phase_sin >= 0.0).astype(np.float32)
    desired_right = 1.0 - desired_left
    foot_match = 1.0 - 0.5 * (
        np.abs(foot_contacts[:, 0] - desired_left) + np.abs(foot_contacts[:, 1] - desired_right)
    )

    # 计算头部三轴与鸭嘴 4 个表情关节的平方跟踪误差。
    head_jaw_err = np.sum((head_jaw_pos - head_jaw_cmd) ** 2, axis=-1)

    # 组装 9 个分项奖励字典（高斯核 `exp(-err / sigma)` 将正向跟踪项稳定归一化在 `(0, weight]` 内，防止梯度爆炸）。
    terms: dict[str, NDArray[np.float32]] = {
        # 1. 平面线速度跟踪正奖励（温度系数 `0.12`）。
        "track_lin_vel_xy": weights.track_lin_vel_xy * np.exp(-lin_vel_err / 0.12),
        # 2. 偏航角速度跟踪正奖励（温度系数 `0.20`）。
        "track_ang_vel_z": weights.track_ang_vel_z * np.exp(-ang_vel_err / 0.20),
        # 3. 存活基础正奖励。
        "alive_bonus": np.full_like(trunk_height, weights.alive_bonus, dtype=np.float32),
        # 4. 直立姿态惩罚：直立时 `projected_gravity[:2]` 为 `(0, 0)`，倾斜越大 `gx² + gy²` 越大扣分越多。
        "upright_orientation": weights.upright_orientation
        * np.sum(projected_gravity[:, :2] ** 2, axis=-1),
        # 5. 躯干高度偏离惩罚：惩罚塌腰下蹲或异常跳起。
        "base_height": weights.base_height * ((trunk_height - target_height) ** 2),
        # 6. 动作平滑惩罚：抑制相邻控制步动作剧烈跳变，保护实体微型舵机齿轮箱。
        "action_rate": weights.action_rate * np.sum((actions - last_actions) ** 2, axis=-1),
        # 7. 默认站姿正则惩罚：引导无大步移动时维持自然屈膝姿态。
        "joint_deviation": weights.joint_deviation * np.sum(joint_pos_rel**2, axis=-1),
        # 8. 头部与鸭嘴表情指令跟踪正奖励。
        "expressive_head_jaw": weights.expressive_head_jaw * np.exp(-head_jaw_err / 0.25),
        # 9. 双足交替步态触地匹配正奖励。
        "gait_foot_clearance": weights.gait_foot_clearance * foot_match,
    }

    # 逐项累加全部 9 个分项奖励得到单精度总奖励向量。
    total = np.zeros_like(trunk_height, dtype=np.float32)
    for value in terms.values():
        total += value.astype(np.float32)

    # 将单步总奖励裁剪到 `[-5.0, 10.0]` 区间，避免极端倒地或碰撞瞬态值破坏 PPO Critic 价值估计稳定性。
    total = np.clip(total, -5.0, 10.0)
    return total, terms


def compute_terminations(
    *,
    # 形状 `(N, 3)`：机身局部坐标系重力投影向量；直立时 `z == -1.0`，倾角大于约 63° 时 `z > -0.45`。
    projected_gravity: NDArray[np.float32],
    # 形状 `(N,)`：当前躯干质心离地高度（米）；跌倒塌地时低于 `0.10 m`。
    trunk_height: NDArray[np.float32],
    # 形状 `(N,)`：各并行环境当前回合已执行的控制步数整数数组，来自 `MicroDuckVecEnv.episode_length_buf`。
    episode_steps: NDArray[np.int32],
    # 单个回合允许的最大控制步数（50 Hz × 15 s = 750 步），来自 `MicroDuckVecEnv.max_episode_length`。
    max_episode_steps: int,
) -> tuple[NDArray[np.bool_], NDArray[np.bool_]]:
    """【作用与原理】区分「跌倒/数值异常导致的提前终止 `terminated`」与「满步数截断 `time_out`」供 PPO 价值引导。"""
    # 跌倒条件：躯干严重倾斜（`projected_gravity[:, 2] > -0.45`，约倾倒超 63°）或躯干跌至离地 10 cm 以下。
    fell_over = (projected_gravity[:, 2] > -0.45) | (trunk_height < 0.10)
    # 数值安全条件：检测物理积分是否出现 `NaN` 或 `Inf`，出现时立即强制复位该环境防止污染整个批次。
    non_finite = (~np.isfinite(trunk_height)) | (~np.all(np.isfinite(projected_gravity), axis=-1))
    # 真实失败终止掩码（PPO 在此类终止步不进行价值引导，未来回报置 0）。
    terminated = fell_over | non_finite
    # 回合超时截断掩码（写入 `extras["time_outs"]`，通知 PPO 按 Critic 估计值继续引导残余回报）。
    time_out = episode_steps >= max_episode_steps
    return terminated, time_out
