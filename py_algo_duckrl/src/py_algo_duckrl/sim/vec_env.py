# ==============================================================================
# 【文件定位】MicroDuck 15-DoF rsl_rl 6.x 标准 VecEnv 仿真环境（py_algo_duckrl/src/py_algo_duckrl/sim/vec_env.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `sim` 仿真子包 -> MuJoCo 到 `rsl_rl` `VecEnv` 桥接层
#   （依赖 `torch`、`rsl-rl-lib` 与 `tensordict`，由 `training/ppo.py` 按需延迟导入）。
# - 【作用与原理】
#   继承 `rsl_rl.env.VecEnv` 并用多实例 `mujoco.MjData` 实现并行双足强化学习环境：
#   1. 非对称 Actor-Critic 观测设计：
#      - `"policy"`（61 维）：仅包含真机 IMU、舵机编码器、时钟相位与遥控指令可得的传感器特征
#        （可选叠加 `obs_noise_std` 高斯观测噪声）；
#      - `"critic"`（64 维）：在 61 维 `policy` 观测末尾拼接 3 维仿真特权真值 `base_lin_vel`
#        （世界系线速度），仅在训练期帮助价值网络更准确地评估回报，部署导出时只导出 Actor；
#   2. 50 Hz 策略控制循环：每调用一次 `step(actions)`，应用可选 1 步通信延迟后驱动全部并行环境
#      执行 `spec.decimation = 10` 次 500 Hz MuJoCo 物理子步，再汇总奖励、终止与自动重置已结束的环境；
#   3. 严格遵守 `rsl_rl` 6.x `TensorDict` 协议：每次 `_compute_observations()` 都用 `.copy()` 分配
#      全新的 PyTorch 张量，杜绝原地覆写破坏 `RolloutStorage` 中已收集的历史轨迹。
# - 【调用链路】
#   * 上游调用方：`py_algo_duckrl/src/py_algo_duckrl/training/ppo.py`（`run_ppo_training`）；
#   * 下游依赖方：`py_algo_duckrl/src/py_algo_duckrl/sim/{config,rewards}.py` 与
#     `py_lib_common/src/py_lib_common/{microduck_spec,math3d}.py`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入标准库 `math.pi`，用于 `0..2*pi` 周期步态相位初始化与步进取模。
import math

# 引入跨平台路径对象 `Path`。
from pathlib import Path

# 引入 MuJoCo C 物理引擎 Python 绑定。
import mujoco

# 引入 NumPy 执行批量状态采集、观测拼接与域随机化采样。
import numpy as np

# 引入 PyTorch 提供张量封装与 CPU/CUDA 设备迁移。
import torch

# 引入 NumPy 泛型数组类型标注。
from numpy.typing import NDArray

# 引入 `rsl_rl` 官方向量化环境抽象基类 `VecEnv`，供 `OnPolicyRunner` 按标准协议驱动训练。
from rsl_rl.env import VecEnv

# 引入 `TensorDict`，用于向 `rsl_rl` 6.x 传递带 `"policy"` 与 `"critic"` 分组键的多路观测字典。
from tensordict import TensorDict

# 引入仿真配置模型与批量奖励/终止计算函数（定义于 `py_algo_duckrl/src/py_algo_duckrl/sim/`）。
from py_algo_duckrl.sim.config import DuckEnvConfig
from py_algo_duckrl.sim.rewards import compute_locomotion_rewards, compute_terminations

# 引入 15-DoF 机器人规格书与机身局部系重力投影函数（定义于 `py_lib_common/src/py_lib_common/`）。
from py_lib_common import MicroDuckSpec, build_default_microduck_spec, project_gravity_body


class MicroDuckVecEnv(VecEnv):
    """【作用与原理】基于原生 MuJoCo 引擎实现的 `rsl_rl` 6.x 并行向量化 MicroDuck 15-DoF 双足仿真环境。"""

    def __init__(
        # 当前正在初始化的向量化环境实例引用。
        self,
        # MuJoCo 场景入口文件 `scene.xml` 路径，来自 `training/ppo.py`。
        scene_xml_path: Path,
        # 包含并行环境数、回合时长、域随机化与奖励权重的配置对象，来自 `training/ppo.py`。
        env_cfg: DuckEnvConfig,
        *,
        # 可选自定义机器人规格对象；留空时调用 `build_default_microduck_spec()`。
        spec: MicroDuckSpec | None = None,
        # 输出 PyTorch 张量所在目标设备（如 `"cpu"` 或 `"cuda:0"`），来自 `training/ppo.py`。
        device: str = "cpu",
    ) -> None:
        # 保存规格书、强类型配置以及 `rsl_rl` `VecEnv` 约定要求的纯字典配置 `self.cfg` 和 `torch.device`。
        self.spec = spec or build_default_microduck_spec()
        self.env_cfg = env_cfg
        self.cfg: dict = env_cfg.model_dump(mode="json")
        self.device = torch.device(device)

        # 初始化 `rsl_rl` `OnPolicyRunner` 读取的标准环境属性：并行数、动作维数、最大回合步数与步数计数缓冲。
        self.num_envs = env_cfg.num_envs
        self.num_actions = self.spec.action_dim
        self.max_episode_length = round(env_cfg.episode_length_s / self.spec.control_dt)
        self.episode_length_buf = torch.zeros(self.num_envs, dtype=torch.long, device=self.device)

        # 编译唯一共享的只读物理模型 `MjModel`，并为每个并行环境独立分配一份可变物理状态 `MjData`。
        self.mj_model = mujoco.MjModel.from_xml_path(str(scene_xml_path))
        self.mj_datas = [mujoco.MjData(self.mj_model) for _ in range(self.num_envs)]
        # 查找 `duck.xml` 中预设的屈膝站立关键帧 `"home"` 索引（未找到时返回 `-1`）。
        self._home_key_id = mujoco.mj_name2id(self.mj_model, mujoco.mjtObj.mjOBJ_KEY, "home")

        # 缓存左右脚压力传感器在 `data.sensordata` 中的起始下标，以及默认站姿角和软限位数组。
        self._left_touch_adr = self._sensor_adr("left_foot_touch")
        self._right_touch_adr = self._sensor_adr("right_foot_touch")
        self._default_q = np.asarray(self.spec.default_joint_positions, dtype=np.float32)
        self._joint_lower = np.asarray([j.lower_rad for j in self.spec.joints], dtype=np.float32)
        self._joint_upper = np.asarray([j.upper_rad for j in self.spec.joints], dtype=np.float32)

        # 初始化固定种子随机数生成器与各并行环境的指令/相位/历史动作状态缓冲。
        self._rng = np.random.default_rng(env_cfg.seed)
        self._last_actions = np.zeros((self.num_envs, self.num_actions), dtype=np.float32)
        self._vel_cmd = np.zeros((self.num_envs, 3), dtype=np.float32)
        self._head_jaw_cmd = np.zeros((self.num_envs, 4), dtype=np.float32)
        self._height_cmd = np.full((self.num_envs,), self.spec.standing_height_m, dtype=np.float32)
        self._gait_phase = np.zeros((self.num_envs,), dtype=np.float32)

        # 启动时一次性复位全部 `0..num_envs-1` 个环境并算出初始观测 `TensorDict`。
        self._reset_envs(np.arange(self.num_envs, dtype=np.int64))
        self._obs_td = self._compute_observations()

    def _sensor_adr(
        # 当前环境实例引用。
        self,
        # `duck.xml` 中 `<sensor>` 定义的传感器名称（如 `"left_foot_touch"`）。
        sensor_name: str,
    ) -> int:
        """查询指定传感器在 `data.sensordata` 一维数组中的起始索引；不存在时返回 `-1`。"""
        sid = mujoco.mj_name2id(self.mj_model, mujoco.mjtObj.mjOBJ_SENSOR, sensor_name)
        return int(self.mj_model.sensor_adr[sid]) if sid >= 0 else -1

    def _reset_envs(
        # 当前环境实例引用。
        self,
        # 需要复位重开新回合的并行环境下标一维整型数组，来自 `__init__`（全量）或 `step`（仅已终止子集）。
        env_ids: NDArray[np.int64],
    ) -> None:
        """将指定下标的并行环境复位到带微扰的屈膝站姿，并重新随机采样本回合速度指令、表情指令与步态相位。"""
        # 仅当域随机化总开关启用时才在初始 15 关节角上叠加均匀微扰。
        noise_scale = (
            self.env_cfg.domain_rand.initial_qpos_noise_rad
            if self.env_cfg.domain_rand.enabled
            else 0.0
        )
        for idx in env_ids:
            i = int(idx)
            data = self.mj_datas[i]
            # 优先通过 `home` 关键帧一键复位，否则手工填充高度、单位四元数与默认 15 关节角。
            if self._home_key_id >= 0:
                mujoco.mj_resetDataKeyframe(self.mj_model, data, self._home_key_id)
            else:
                mujoco.mj_resetData(self.mj_model, data)
                data.qpos[2] = self.spec.standing_height_m
                data.qpos[3:7] = [1.0, 0.0, 0.0, 0.0]
                data.qpos[7 : 7 + self.num_actions] = self._default_q

            # 叠加关节初始角度随机微扰并钳位在合法限位内，增强策略对不同起步站姿的鲁棒性。
            if noise_scale > 0.0:
                jitter = self._rng.uniform(-noise_scale, noise_scale, size=self.num_actions)
                data.qpos[7 : 7 + self.num_actions] = np.clip(
                    data.qpos[7 : 7 + self.num_actions] + jitter,
                    self._joint_lower,
                    self._joint_upper,
                )
            # 让位置伺服目标与复位后实际关节角对齐，调用 `mj_forward` 刷新派生运动学与传感器读数。
            data.ctrl[:] = data.qpos[7 : 7 + self.num_actions]
            mujoco.mj_forward(self.mj_model, data)

            # 清零历史动作、随机化初始步态相位并重新采样本回合的速度指令 `(vx, vy, yaw_rate)` 与头嘴表情指令。
            self._last_actions[i] = 0.0
            self._gait_phase[i] = float(self._rng.uniform(0.0, 2.0 * math.pi))
            self._vel_cmd[i] = [
                float(self._rng.uniform(-0.15, 0.35)),
                float(self._rng.uniform(-0.10, 0.10)),
                float(self._rng.uniform(-0.45, 0.45)),
            ]
            self._head_jaw_cmd[i] = [
                float(self._rng.uniform(-0.25, 0.25)),
                float(self._rng.uniform(-0.40, 0.40)),
                float(self._rng.uniform(-0.20, 0.20)),
                float(self._rng.uniform(0.0, 0.35)),
            ]
            self._height_cmd[i] = self.spec.standing_height_m
            self.episode_length_buf[i] = 0

    def _collect_state_arrays(
        # 当前环境实例引用。
        self,
    ) -> dict[str, NDArray[np.float32]]:
        """从全部 `num_envs` 个 `MjData` 中批量抽取物理状态数组，供观测构造与奖励计算共享。"""
        n = self.num_envs
        # 预分配所有状态数组以减少循环内小数组堆分配。
        base_lin_vel = np.zeros((n, 3), dtype=np.float32)
        base_ang_vel = np.zeros((n, 3), dtype=np.float32)
        proj_grav = np.zeros((n, 3), dtype=np.float32)
        trunk_height = np.zeros((n,), dtype=np.float32)
        joint_pos = np.zeros((n, self.num_actions), dtype=np.float32)
        joint_vel = np.zeros((n, self.num_actions), dtype=np.float32)
        foot_contacts = np.zeros((n, 2), dtype=np.float32)

        for i, data in enumerate(self.mj_datas):
            # 广义坐标 `qpos`：`[2]` 躯干高度 Z、`[3:7]` `(w, x, y, z)` 姿态四元数、`[7:22]` 15 个关节角。
            # 广义速度 `qvel`：`[0:3]` 世界线速度、`[3:6]` 机身角速度、`[6:21]` 15 个关节角速度。
            trunk_height[i] = float(data.qpos[2])
            base_lin_vel[i] = data.qvel[0:3].astype(np.float32)
            base_ang_vel[i] = data.qvel[3:6].astype(np.float32)
            proj_grav[i] = project_gravity_body(data.qpos[3:7]).astype(np.float32)
            joint_pos[i] = data.qpos[7 : 7 + self.num_actions].astype(np.float32)
            joint_vel[i] = data.qvel[6 : 6 + self.num_actions].astype(np.float32)
            # 当左右脚底 `<touch>` 压力读数大于 `0.05 N` 阈值时判定为有效触地（`1.0`），过滤微小数值噪声。
            if self._left_touch_adr >= 0:
                foot_contacts[i, 0] = 1.0 if data.sensordata[self._left_touch_adr] > 0.05 else 0.0
            if self._right_touch_adr >= 0:
                foot_contacts[i, 1] = 1.0 if data.sensordata[self._right_touch_adr] > 0.05 else 0.0

        return {
            "base_lin_vel": base_lin_vel,
            "base_ang_vel": base_ang_vel,
            "proj_grav": proj_grav,
            "trunk_height": trunk_height,
            "joint_pos": joint_pos,
            "joint_vel": joint_vel,
            "foot_contacts": foot_contacts,
        }

    def _compute_observations(
        # 当前环境实例引用。
        self,
        # 可选已采集好的物理状态字典（在 `step()` 中用于复用重置前状态构造 `final_obs`）；留空时现场采集。
        state: dict[str, NDArray[np.float32]] | None = None,
    ) -> TensorDict:
        """组装全新分配的 `TensorDict`，包含 61 维真机观测 `"policy"` 与 64 维特权观测 `"critic"`。"""
        st = state or self._collect_state_arrays()
        # 计算周期步态相位二维特征 `(sin, cos)`、高度偏移标量及 15 关节相对默认站姿角度偏差。
        phase_vec = np.stack([np.sin(self._gait_phase), np.cos(self._gait_phase)], axis=-1).astype(
            np.float32
        )
        height_offset = (
            (self._height_cmd - self.spec.standing_height_m).reshape(-1, 1).astype(np.float32)
        )
        joint_pos_rel = (st["joint_pos"] - self._default_q).astype(np.float32)

        # 严格按 `MicroDuckSpec.observation_slices` 顺序拼接 61 维可实机部署观测向量。
        policy_obs = np.concatenate(
            [
                st["base_ang_vel"],
                st["proj_grav"],
                self._vel_cmd,
                phase_vec,
                self._head_jaw_cmd,
                height_offset,
                joint_pos_rel,
                st["joint_vel"],
                self._last_actions,
            ],
            axis=-1,
        ).astype(np.float32)

        # 开启域随机化时，向 61 维策略观测注入零均值高斯噪声，模拟真实 IMU 与舵机编码器测量噪声。
        if self.env_cfg.domain_rand.enabled and self.env_cfg.domain_rand.obs_noise_std > 0.0:
            noise = self._rng.normal(
                0.0, self.env_cfg.domain_rand.obs_noise_std, size=policy_obs.shape
            )
            policy_obs = (policy_obs + noise).astype(np.float32)

        # 非对称 Actor-Critic：在 `policy_obs` 末尾追加 3 维仿真特权真值 `base_lin_vel`，拼成 64 维 Critic 观测。
        critic_obs = np.concatenate([policy_obs, st["base_lin_vel"]], axis=-1).astype(np.float32)

        # 显式 `.copy()` 确保每个 `TensorDict` 持有独立内存块，避免后续步进污染 `rsl_rl` 轨迹缓存。
        return TensorDict(
            {
                "policy": torch.from_numpy(policy_obs.copy()).to(self.device),
                "critic": torch.from_numpy(critic_obs.copy()).to(self.device),
            },
            batch_size=[self.num_envs],
            device=self.device,
        )

    def get_observations(
        # 当前环境实例引用，供 `rsl_rl` `OnPolicyRunner` 在回合开始前获取最新观测 `TensorDict`。
        self,
    ) -> TensorDict:
        """返回当前缓存的最新观测 `TensorDict`（遵循 `rsl_rl` 6.x `VecEnv.get_observations` 契约）。"""
        return self._obs_td

    def step(
        # 当前环境实例引用。
        self,
        # 形状 `(num_envs, 15)` 的 PyTorch 策略动作张量，由 `rsl_rl` `OnPolicyRunner` 每个控制步传入。
        actions: torch.Tensor,
    ) -> tuple[TensorDict, torch.Tensor, torch.Tensor, dict]:
        """推进一个 50 Hz 控制步（含 10 次 500 Hz 物理子步），返回 `(next_obs, rewards, dones, extras)`。"""
        # 将策略输出张量从计算图分离并搬回 CPU NumPy，裁剪到合法归一化范围 `[-1.0, 1.0]`。
        act_np = np.clip(actions.detach().cpu().numpy().astype(np.float32), -1.0, 1.0)
        prev_actions = self._last_actions.copy()

        # 域随机化通信延迟：按 `action_delay_prob` 概率令部分环境沿用上一控制步动作，模拟总线通信 1 帧抖动。
        if self.env_cfg.domain_rand.enabled and self.env_cfg.domain_rand.action_delay_prob > 0.0:
            delayed_mask = (
                self._rng.random(self.num_envs) < self.env_cfg.domain_rand.action_delay_prob
            )
            effective_act = np.where(delayed_mask[:, None], prev_actions, act_np)
        else:
            effective_act = act_np

        # 将归一化动作映射为目标关节角（`default + action * action_scale`）并钳位至各关节机械限位。
        target_q = np.clip(
            self._default_q + effective_act * self.spec.action_scale,
            self._joint_lower,
            self._joint_upper,
        )

        # 驱动全部并行环境执行 `spec.decimation = 10` 次 500 Hz 物理积分步。
        for i, data in enumerate(self.mj_datas):
            data.ctrl[:] = target_q[i]
            for _ in range(self.spec.decimation):
                mujoco.mj_step(self.mj_model, data)

        # 推进各环境回合步数计数、以 `1.8 Hz` 推进步态相位并记录本步动作。
        self.episode_length_buf += 1
        self._gait_phase = (self._gait_phase + 2.0 * math.pi * 1.8 * self.spec.control_dt) % (
            2.0 * math.pi
        )
        self._last_actions = act_np

        # 采集推进后的物理状态并计算批量总奖励及 9 项分项奖励明细；
        # 切片 `[:, 6:10]` 精确对应 `MICRODUCK_JOINT_NAMES` 下标 6..9 的 `(head_pitch, head_yaw, head_roll, jaw)`。
        st = self._collect_state_arrays()
        head_jaw_pos = st["joint_pos"][:, 6:10]
        rewards_np, reward_terms = compute_locomotion_rewards(
            base_lin_vel_xy=st["base_lin_vel"][:, :2],
            base_ang_vel_z=st["base_ang_vel"][:, 2],
            vel_cmd=self._vel_cmd,
            projected_gravity=st["proj_grav"],
            trunk_height=st["trunk_height"],
            target_height=self._height_cmd,
            joint_pos_rel=st["joint_pos"] - self._default_q,
            actions=act_np,
            last_actions=prev_actions,
            head_jaw_pos=head_jaw_pos,
            head_jaw_cmd=self._head_jaw_cmd,
            foot_contacts=st["foot_contacts"],
            gait_phase_sin=np.sin(self._gait_phase).astype(np.float32),
            weights=self.env_cfg.rewards,
        )

        # 判定哪些环境跌倒/发散（`terminated`）或走满最大步数（`timeout`），合并为重置掩码 `dones_np`。
        ep_steps_np = self.episode_length_buf.detach().cpu().numpy().astype(np.int32)
        terminated_np, timeout_np = compute_terminations(
            projected_gravity=st["proj_grav"],
            trunk_height=st["trunk_height"],
            episode_steps=ep_steps_np,
            max_episode_steps=self.max_episode_length,
        )
        dones_np = terminated_np | timeout_np

        # 先基于重置前状态生成 `final_obs` 留给 `extras`（供 PPO 在超时截断处计算末端价值），再重置已结束的环境。
        final_obs = self._compute_observations(st)
        done_ids = np.nonzero(dones_np)[0]
        if done_ids.size > 0:
            self._reset_envs(done_ids)

        # 基于重置后的最新状态生成下一帧观测 `TensorDict` 并缓存供下一次 `get_observations()` 使用。
        self._obs_td = self._compute_observations()

        # 打包返回张量与附加日志字典（`log` 中的 `/Reward/*` 会被 `OnPolicyRunner` 自动写入 TensorBoard）。
        rewards_t = torch.from_numpy(rewards_np.copy()).to(self.device)
        dones_t = torch.from_numpy(dones_np.copy()).to(self.device)
        extras: dict = {
            "time_outs": torch.from_numpy(timeout_np.copy()).to(self.device),
            "final_obs": final_obs,
            "log": {f"/Reward/{k}": float(np.mean(v)) for k, v in reward_terms.items()},
        }
        return self._obs_td, rewards_t, dones_t, extras
