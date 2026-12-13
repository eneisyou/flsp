# ==============================================================================
# 【文件定位】MicroDuck 15-DoF rsl_rl 6.x 标准 VecEnv 仿真环境（py_algo_duckrl/.../sim/vec_env.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `sim` 仿真子包 -> MuJoCo 到 `rsl_rl` `VecEnv` 桥接层。
# - 【作用与原理】
#   实现非对称 Actor-Critic 观测设计（Actor 61 维真机可得特征 / Critic 64 维含真实线速度特权特征）
#   与 50Hz 控制循环（10 次 500Hz MuJoCo 物理子步），供 `training.ppo` 在本机冒烟或 Colab GPU 训练调用。
# - 【避坑提醒】
#   `rsl_rl` 6.x 要求每次 `get_observations()` 与 `step()` 返回**全新分配的 `TensorDict`**，
#   绝不原地修改上一帧 Tensor，防止 RolloutStorage 历史记录被覆盖。
# ==============================================================================

from __future__ import annotations

import math
from pathlib import Path

import mujoco
import numpy as np
import torch
from numpy.typing import NDArray
from rsl_rl.env import VecEnv
from tensordict import TensorDict

from py_algo_duckrl.sim.config import DuckEnvConfig
from py_algo_duckrl.sim.rewards import compute_locomotion_rewards, compute_terminations
from py_lib_common import MicroDuckSpec, build_default_microduck_spec, project_gravity_body


class MicroDuckVecEnv(VecEnv):
    """【作用与原理】基于 MuJoCo 引擎实现的 `rsl_rl` 6.x 向量化 MicroDuck 15-DoF 双足仿真环境。"""

    def __init__(
        self,
        scene_xml_path: Path,
        env_cfg: DuckEnvConfig,
        *,
        spec: MicroDuckSpec | None = None,
        device: str = "cpu",
    ) -> None:
        self.spec = spec or build_default_microduck_spec()
        self.env_cfg = env_cfg
        self.cfg: dict = env_cfg.model_dump(mode="json")
        self.device = torch.device(device)

        self.num_envs = env_cfg.num_envs
        self.num_actions = self.spec.action_dim
        self.max_episode_length = round(env_cfg.episode_length_s / self.spec.control_dt)
        self.episode_length_buf = torch.zeros(self.num_envs, dtype=torch.long, device=self.device)

        self.mj_model = mujoco.MjModel.from_xml_path(str(scene_xml_path))
        self.mj_datas = [mujoco.MjData(self.mj_model) for _ in range(self.num_envs)]
        self._home_key_id = mujoco.mj_name2id(self.mj_model, mujoco.mjtObj.mjOBJ_KEY, "home")

        self._left_touch_adr = self._sensor_adr("left_foot_touch")
        self._right_touch_adr = self._sensor_adr("right_foot_touch")
        self._default_q = np.asarray(self.spec.default_joint_positions, dtype=np.float32)
        self._joint_lower = np.asarray([j.lower_rad for j in self.spec.joints], dtype=np.float32)
        self._joint_upper = np.asarray([j.upper_rad for j in self.spec.joints], dtype=np.float32)

        self._rng = np.random.default_rng(env_cfg.seed)
        self._last_actions = np.zeros((self.num_envs, self.num_actions), dtype=np.float32)
        self._vel_cmd = np.zeros((self.num_envs, 3), dtype=np.float32)
        self._head_jaw_cmd = np.zeros((self.num_envs, 4), dtype=np.float32)
        self._height_cmd = np.full((self.num_envs,), self.spec.standing_height_m, dtype=np.float32)
        self._gait_phase = np.zeros((self.num_envs,), dtype=np.float32)

        self._reset_envs(np.arange(self.num_envs, dtype=np.int64))
        self._obs_td = self._compute_observations()

    def _sensor_adr(self, sensor_name: str) -> int:
        sid = mujoco.mj_name2id(self.mj_model, mujoco.mjtObj.mjOBJ_SENSOR, sensor_name)
        return int(self.mj_model.sensor_adr[sid]) if sid >= 0 else -1

    def _reset_envs(self, env_ids: NDArray[np.int64]) -> None:
        noise_scale = (
            self.env_cfg.domain_rand.initial_qpos_noise_rad
            if self.env_cfg.domain_rand.enabled
            else 0.0
        )
        for idx in env_ids:
            i = int(idx)
            data = self.mj_datas[i]
            if self._home_key_id >= 0:
                mujoco.mj_resetDataKeyframe(self.mj_model, data, self._home_key_id)
            else:
                mujoco.mj_resetData(self.mj_model, data)
                data.qpos[2] = self.spec.standing_height_m
                data.qpos[3:7] = [1.0, 0.0, 0.0, 0.0]
                data.qpos[7 : 7 + self.num_actions] = self._default_q

            if noise_scale > 0.0:
                jitter = self._rng.uniform(-noise_scale, noise_scale, size=self.num_actions)
                data.qpos[7 : 7 + self.num_actions] = np.clip(
                    data.qpos[7 : 7 + self.num_actions] + jitter,
                    self._joint_lower,
                    self._joint_upper,
                )
            data.ctrl[:] = data.qpos[7 : 7 + self.num_actions]
            mujoco.mj_forward(self.mj_model, data)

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

    def _collect_state_arrays(self) -> dict[str, NDArray[np.float32]]:
        n = self.num_envs
        base_lin_vel = np.zeros((n, 3), dtype=np.float32)
        base_ang_vel = np.zeros((n, 3), dtype=np.float32)
        proj_grav = np.zeros((n, 3), dtype=np.float32)
        trunk_height = np.zeros((n,), dtype=np.float32)
        joint_pos = np.zeros((n, self.num_actions), dtype=np.float32)
        joint_vel = np.zeros((n, self.num_actions), dtype=np.float32)
        foot_contacts = np.zeros((n, 2), dtype=np.float32)

        for i, data in enumerate(self.mj_datas):
            trunk_height[i] = float(data.qpos[2])
            base_lin_vel[i] = data.qvel[0:3].astype(np.float32)
            base_ang_vel[i] = data.qvel[3:6].astype(np.float32)
            proj_grav[i] = project_gravity_body(data.qpos[3:7]).astype(np.float32)
            joint_pos[i] = data.qpos[7 : 7 + self.num_actions].astype(np.float32)
            joint_vel[i] = data.qvel[6 : 6 + self.num_actions].astype(np.float32)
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
        self, state: dict[str, NDArray[np.float32]] | None = None
    ) -> TensorDict:
        st = state or self._collect_state_arrays()
        phase_vec = np.stack([np.sin(self._gait_phase), np.cos(self._gait_phase)], axis=-1).astype(
            np.float32
        )
        height_offset = (
            (self._height_cmd - self.spec.standing_height_m).reshape(-1, 1).astype(np.float32)
        )
        joint_pos_rel = (st["joint_pos"] - self._default_q).astype(np.float32)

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

        if self.env_cfg.domain_rand.enabled and self.env_cfg.domain_rand.obs_noise_std > 0.0:
            noise = self._rng.normal(
                0.0, self.env_cfg.domain_rand.obs_noise_std, size=policy_obs.shape
            )
            policy_obs = (policy_obs + noise).astype(np.float32)

        critic_obs = np.concatenate([policy_obs, st["base_lin_vel"]], axis=-1).astype(np.float32)

        return TensorDict(
            {
                "policy": torch.from_numpy(policy_obs.copy()).to(self.device),
                "critic": torch.from_numpy(critic_obs.copy()).to(self.device),
            },
            batch_size=[self.num_envs],
            device=self.device,
        )

    def get_observations(self) -> TensorDict:
        return self._obs_td

    def step(self, actions: torch.Tensor) -> tuple[TensorDict, torch.Tensor, torch.Tensor, dict]:
        act_np = np.clip(actions.detach().cpu().numpy().astype(np.float32), -1.0, 1.0)
        prev_actions = self._last_actions.copy()

        if self.env_cfg.domain_rand.enabled and self.env_cfg.domain_rand.action_delay_prob > 0.0:
            delayed_mask = (
                self._rng.random(self.num_envs) < self.env_cfg.domain_rand.action_delay_prob
            )
            effective_act = np.where(delayed_mask[:, None], prev_actions, act_np)
        else:
            effective_act = act_np

        target_q = np.clip(
            self._default_q + effective_act * self.spec.action_scale,
            self._joint_lower,
            self._joint_upper,
        )

        for i, data in enumerate(self.mj_datas):
            data.ctrl[:] = target_q[i]
            for _ in range(self.spec.decimation):
                mujoco.mj_step(self.mj_model, data)

        self.episode_length_buf += 1
        self._gait_phase = (self._gait_phase + 2.0 * math.pi * 1.8 * self.spec.control_dt) % (
            2.0 * math.pi
        )
        self._last_actions = act_np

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

        ep_steps_np = self.episode_length_buf.detach().cpu().numpy().astype(np.int32)
        terminated_np, timeout_np = compute_terminations(
            projected_gravity=st["proj_grav"],
            trunk_height=st["trunk_height"],
            episode_steps=ep_steps_np,
            max_episode_steps=self.max_episode_length,
        )
        dones_np = terminated_np | timeout_np

        final_obs = self._compute_observations(st)
        done_ids = np.nonzero(dones_np)[0]
        if done_ids.size > 0:
            self._reset_envs(done_ids)

        self._obs_td = self._compute_observations()

        rewards_t = torch.from_numpy(rewards_np.copy()).to(self.device)
        dones_t = torch.from_numpy(dones_np.copy()).to(self.device)
        extras: dict = {
            "time_outs": torch.from_numpy(timeout_np.copy()).to(self.device),
            "final_obs": final_obs,
            "log": {f"/Reward/{k}": float(np.mean(v)) for k, v in reward_terms.items()},
        }
        return self._obs_td, rewards_t, dones_t, extras
