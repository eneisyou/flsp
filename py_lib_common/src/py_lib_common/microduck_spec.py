# ==============================================================================
# 【文件定位】MicroDuck 15-DoF 双足机器人单一事实来源（py_lib_common/src/py_lib_common/microduck_spec.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共库 -> 机器人领域契约层（Single Source of Truth）。
# - 【作用与原理】
#   用 Pydantic v2 不可变模型一次性锁定 MicroDuck 15 自由度双足机器人的全部物理与控制契约：
#   1. **严格的 15 关节顺序**（与 Pollen Robotics `microduck_rl` 生产版 15-DoF `layout.py` 对齐）：
#      - 0..4   左腿 5 DoF：`left_hip_yaw`, `left_hip_roll`, `left_hip_pitch`, `left_knee`, `left_ankle`
#      - 5..8   颈/头 4 DoF：`neck_pitch`, `head_pitch`, `head_yaw`, `head_roll`
#      - 9      鸭嘴 1 DoF：`jaw`
#      - 10..14 右腿 5 DoF：`right_hip_yaw`, `right_hip_roll`, `right_hip_pitch`, `right_knee`, `right_ankle`
#   2. **连杆几何与质量分布**：约 25cm 高、总重约 0.80kg，默认站立高度 `0.215m`；
#   3. **舵机执行器参数**：对应 Dynamixel XL330 级别微型总线舵机（PD 刚度/阻尼、扭矩上限、转子惯量）；
#   4. **61 维可实机部署的 Actor 观测契约**：每一段维度都可由真机 IMU + 舵机编码器 + 指令获得，零作弊特征。
# - 【调用链路】
#   * `py_model_blend/src/py_model_blend/microduck/mjcf.py` 读取本契约自动生成 `duck.xml` + `scene.xml`；
#   * `py_algo_duckrl/src/py_algo_duckrl/sim/vec_env.py` 读取本契约映射 `qpos`/`qvel`/`ctrl` 与观测切片；
#   * `py_algo_duckrl/src/py_algo_duckrl/training/export.py` 将本契约的关节顺序写入导出元数据，确保真机部署零错位。
# - 【避坑提醒】
#   在强化学习 Sim-to-Real 里，90% 的真机“抽搐发疯”都源于「XML 关节顺序、训练动作顺序、
#   真机舵机 ID 映射」三者不一致！因此全仓任何地方都禁止手写关节数组，必须从本文件读取。
# ==============================================================================

from __future__ import annotations

from enum import StrEnum

from pydantic import BaseModel, ConfigDict, Field, model_validator

# 【规则级别】《架构取舍》 对齐 Pollen Robotics MicroDuck 生产版 15-DoF 关节与动作向量顺序
MICRODUCK_JOINT_NAMES: tuple[str, ...] = (
    # 左腿 5 DoF (index 0..4)
    "left_hip_yaw",
    "left_hip_roll",
    "left_hip_pitch",
    "left_knee",
    "left_ankle",
    # 颈与头部 4 DoF (index 5..8)
    "neck_pitch",
    "head_pitch",
    "head_yaw",
    "head_roll",
    # 鸭嘴表情 1 DoF (index 9)
    "jaw",
    # 右腿 5 DoF (index 10..14)
    "right_hip_yaw",
    "right_hip_roll",
    "right_hip_pitch",
    "right_knee",
    "right_ankle",
)


class JointGroup(StrEnum):
    """【作用与原理】按运动链对 15 个驱动关节分组，便于奖励函数区分“步行腿部”与“表情头部”。"""

    LEFT_LEG = "left_leg"
    NECK_HEAD = "neck_head"
    JAW = "jaw"
    RIGHT_LEG = "right_leg"


class JointSpec(BaseModel):
    """【作用与原理】单个驱动关节（1 个微型舵机）的运动学与动力学规格。"""

    model_config = ConfigDict(frozen=True)

    name: str = Field(
        ..., description="关节全局唯一名，与 MJCF <joint name=...> 及 <actuator> 严格对应"
    )
    body_name: str = Field(..., description="该关节所驱动的子刚体名称")
    parent_body: str = Field(..., description="该关节挂载的父刚体名称")
    group: JointGroup
    axis: tuple[float, float, float] = Field(
        ..., description="关节在父坐标系下的旋转单位轴 (x, y, z)"
    )
    pos_in_parent: tuple[float, float, float] = Field(
        ..., description="关节轴心相对父刚体的位移（米）"
    )
    lower_rad: float = Field(..., description="软件/机械最小转角限位（弧度）")
    upper_rad: float = Field(..., description="软件/机械最大转角限位（弧度）")
    default_rad: float = Field(0.0, description="站立默认目标角（弧度），RL 动作在此基准上叠加偏移")
    effort_nm: float = Field(0.55, gt=0.0, description="舵机最大输出力矩（N·m，参考 XL330 级别）")
    kp: float = Field(6.0, gt=0.0, description="位置伺服比例增益 Kp")
    kd: float = Field(0.25, gt=0.0, description="位置伺服微分阻尼 Kd")
    damping: float = Field(0.02, ge=0.0, description="关节被动粘性阻尼")
    armature: float = Field(0.001, ge=0.0, description="电机折算转子惯量，提升 MuJoCo 数值稳定性")

    @model_validator(mode="after")
    def _validate_limits(self) -> JointSpec:
        if self.lower_rad >= self.upper_rad:
            raise ValueError(
                f"关节 {self.name} 下限 {self.lower_rad} 必须小于上限 {self.upper_rad}"
            )
        if not (self.lower_rad <= self.default_rad <= self.upper_rad):
            raise ValueError(
                f"关节 {self.name} 默认站姿角 {self.default_rad} 超出限位 [{self.lower_rad}, {self.upper_rad}]"
            )
        return self


class BodySpec(BaseModel):
    """【作用与原理】单个刚体部件的物理质量、占位碰撞几何体与可选外部网格引用。"""

    model_config = ConfigDict(frozen=True)

    name: str
    parent: str | None = Field(
        default=None, description="父刚体名；躯干 trunk 为 None 表示直接挂在 worldbody"
    )
    pos_in_parent: tuple[float, float, float] = (0.0, 0.0, 0.0)
    mass_kg: float = Field(..., gt=0.0, description="部件质量（千克）")
    geom_type: str = Field("box", description="基础碰撞几何类型：box / capsule / sphere / cylinder")
    geom_size: tuple[float, ...] = Field(
        ..., description="MuJoCo geom size 参数（半长/半径，单位米）"
    )
    geom_pos: tuple[float, float, float] = (0.0, 0.0, 0.0)
    rgba: tuple[float, float, float, float] = (0.95, 0.72, 0.18, 1.0)
    mesh_filename: str | None = Field(
        default=None,
        description="二次加工外部模型时对应的视觉网格文件名（如 trunk_visual.stl），占位模式可为 None",
    )


class ObservationSlice(BaseModel):
    """【作用与原理】描述 Actor 观测向量中每一段语义特征的名称、维度与物理含义。"""

    model_config = ConfigDict(frozen=True)

    name: str
    dim: int = Field(..., gt=0)
    description: str


class MicroDuckSpec(BaseModel):
    """【作用与原理】MicroDuck 15-DoF 双足机器人完整规格书，串联建模、仿真、训练与硬件导出。"""

    model_config = ConfigDict(frozen=True)

    robot_name: str = "microduck_15dof"
    root_body_name: str = "trunk"
    standing_height_m: float = Field(0.215, gt=0.05, description="初始站立时躯干中心离地高度（米）")
    sim_dt: float = Field(0.002, gt=0.0, description="MuJoCo 底层物理步长 500Hz（0.002s）")
    decimation: int = Field(
        10, ge=1, description="每 10 次物理步执行 1 次策略推理 -> 控制频率 50Hz"
    )
    action_scale: float = Field(
        0.25, gt=0.0, description="策略输出 [-1, 1] 映射到目标关节弧度偏移的缩放系数"
    )
    bodies: tuple[BodySpec, ...]
    joints: tuple[JointSpec, ...]
    observation_slices: tuple[ObservationSlice, ...]

    @property
    def control_dt(self) -> float:
        """策略控制周期（默认 0.02s = 50Hz，与 `OEM.md` 真机控制循环一致）。"""
        return self.sim_dt * self.decimation

    @property
    def action_dim(self) -> int:
        return len(self.joints)

    @property
    def obs_dim(self) -> int:
        return sum(s.dim for s in self.observation_slices)

    @property
    def total_mass_kg(self) -> float:
        return round(sum(b.mass_kg for b in self.bodies), 6)

    @property
    def joint_names(self) -> tuple[str, ...]:
        return tuple(j.name for j in self.joints)

    @property
    def default_joint_positions(self) -> tuple[float, ...]:
        return tuple(j.default_rad for j in self.joints)

    @model_validator(mode="after")
    def _validate_consistency(self) -> MicroDuckSpec:
        names = tuple(j.name for j in self.joints)
        if names != MICRODUCK_JOINT_NAMES:
            raise ValueError(
                f"关节顺序必须严格匹配 MicroDuck 15-DoF 标准契约！期望={MICRODUCK_JOINT_NAMES}，实际={names}"
            )
        body_names = {b.name for b in self.bodies}
        if self.root_body_name not in body_names:
            raise ValueError(f"根刚体 {self.root_body_name} 不在 bodies 定义中")
        for body in self.bodies:
            if body.parent is not None and body.parent not in body_names:
                raise ValueError(f"刚体 {body.name} 引用了不存在的父刚体 {body.parent}")
        for joint in self.joints:
            if joint.body_name not in body_names or joint.parent_body not in body_names:
                raise ValueError(
                    f"关节 {joint.name} 引用的刚体 ({joint.parent_body} -> {joint.body_name}) 未定义"
                )
        return self


def build_default_microduck_spec() -> MicroDuckSpec:
    """【作用与原理】构建标准 MicroDuck 15-DoF（~25cm / ~0.80kg）物理与观测契约。

    【数据流向】
    - 躯干（`trunk`，0.34kg）作为运动树根部，向下分出左右对称两条 5-DoF 腿，向上分出 4-DoF 颈头与 1-DoF 鸭嘴；
    - 腿部采用轻微屈膝站姿（hip_pitch=+0.30, knee=-0.60, ankle=+0.30 rad），降低奇异姿态风险、利于 PPO 快速学会迈步；
    - 观测空间合计 **61 维**（与 `microduck_rl` 15-DoF 生产版契约维度对齐），全部基于实机可得传感器。
    """
    yellow = (0.96, 0.74, 0.16, 1.0)
    orange = (0.92, 0.42, 0.14, 1.0)
    teal = (0.14, 0.56, 0.60, 1.0)
    dark = (0.16, 0.20, 0.24, 1.0)

    def _leg_bodies(side: str, y_sign: float) -> list[BodySpec]:
        return [
            BodySpec(
                name=f"{side}_hip_yaw_link",
                parent="trunk",
                pos_in_parent=(0.0, y_sign * 0.045, -0.040),
                mass_kg=0.025,
                geom_type="sphere",
                geom_size=(0.014,),
                rgba=dark,
            ),
            BodySpec(
                name=f"{side}_hip_roll_link",
                parent=f"{side}_hip_yaw_link",
                pos_in_parent=(0.0, 0.0, -0.015),
                mass_kg=0.025,
                geom_type="sphere",
                geom_size=(0.014,),
                rgba=teal,
            ),
            BodySpec(
                name=f"{side}_thigh",
                parent=f"{side}_hip_roll_link",
                pos_in_parent=(0.0, 0.0, 0.0),
                mass_kg=0.055,
                geom_type="box",
                geom_size=(0.016, 0.016, 0.036),
                geom_pos=(0.0, 0.0, -0.036),
                rgba=yellow,
            ),
            BodySpec(
                name=f"{side}_shin",
                parent=f"{side}_thigh",
                pos_in_parent=(0.0, 0.0, -0.072),
                mass_kg=0.045,
                geom_type="box",
                geom_size=(0.014, 0.014, 0.036),
                geom_pos=(0.0, 0.0, -0.036),
                rgba=teal,
            ),
            BodySpec(
                name=f"{side}_foot",
                parent=f"{side}_shin",
                pos_in_parent=(0.0, 0.0, -0.072),
                mass_kg=0.035,
                geom_type="box",
                geom_size=(0.042, 0.026, 0.008),
                geom_pos=(0.012, 0.0, -0.008),
                rgba=orange,
            ),
        ]

    def _leg_joints(side: str, group: JointGroup, y_sign: float) -> list[JointSpec]:
        return [
            JointSpec(
                name=f"{side}_hip_yaw",
                body_name=f"{side}_hip_yaw_link",
                parent_body="trunk",
                group=group,
                axis=(0.0, 0.0, 1.0),
                pos_in_parent=(0.0, y_sign * 0.045, -0.040),
                lower_rad=-0.45,
                upper_rad=0.45,
                default_rad=0.0,
                kp=6.0,
                kd=0.25,
            ),
            JointSpec(
                name=f"{side}_hip_roll",
                body_name=f"{side}_hip_roll_link",
                parent_body=f"{side}_hip_yaw_link",
                group=group,
                axis=(1.0, 0.0, 0.0),
                pos_in_parent=(0.0, 0.0, -0.015),
                lower_rad=-0.45,
                upper_rad=0.45,
                default_rad=0.0,
                kp=7.0,
                kd=0.28,
            ),
            JointSpec(
                name=f"{side}_hip_pitch",
                body_name=f"{side}_thigh",
                parent_body=f"{side}_hip_roll_link",
                group=group,
                axis=(0.0, 1.0, 0.0),
                pos_in_parent=(0.0, 0.0, 0.0),
                lower_rad=-1.10,
                upper_rad=1.20,
                default_rad=0.30,
                kp=8.0,
                kd=0.30,
            ),
            JointSpec(
                name=f"{side}_knee",
                body_name=f"{side}_shin",
                parent_body=f"{side}_thigh",
                group=group,
                axis=(0.0, 1.0, 0.0),
                pos_in_parent=(0.0, 0.0, -0.072),
                lower_rad=-1.55,
                upper_rad=0.10,
                default_rad=-0.60,
                kp=8.0,
                kd=0.30,
            ),
            JointSpec(
                name=f"{side}_ankle",
                body_name=f"{side}_foot",
                parent_body=f"{side}_shin",
                group=group,
                axis=(0.0, 1.0, 0.0),
                pos_in_parent=(0.0, 0.0, -0.072),
                lower_rad=-0.85,
                upper_rad=0.85,
                default_rad=0.30,
                kp=6.0,
                kd=0.25,
            ),
        ]

    bodies: list[BodySpec] = [
        # 躯干（含主板/电池/IMU）
        BodySpec(
            name="trunk",
            parent=None,
            pos_in_parent=(0.0, 0.0, 0.215),
            mass_kg=0.340,
            geom_type="box",
            geom_size=(0.055, 0.052, 0.042),
            geom_pos=(0.0, 0.0, 0.0),
            rgba=yellow,
        ),
        *_leg_bodies("left", y_sign=1.0),
        # 颈部与头部 4 节 + 鸭嘴 1 节
        BodySpec(
            name="neck_link",
            parent="trunk",
            pos_in_parent=(0.025, 0.0, 0.045),
            mass_kg=0.025,
            geom_type="box",
            geom_size=(0.014, 0.014, 0.020),
            geom_pos=(0.0, 0.0, 0.020),
            rgba=dark,
        ),
        BodySpec(
            name="head_pitch_link",
            parent="neck_link",
            pos_in_parent=(0.0, 0.0, 0.040),
            mass_kg=0.015,
            geom_type="sphere",
            geom_size=(0.012,),
            rgba=teal,
        ),
        BodySpec(
            name="head_yaw_link",
            parent="head_pitch_link",
            pos_in_parent=(0.0, 0.0, 0.010),
            mass_kg=0.015,
            geom_type="sphere",
            geom_size=(0.012,),
            rgba=teal,
        ),
        BodySpec(
            name="head",
            parent="head_yaw_link",
            pos_in_parent=(0.0, 0.0, 0.010),
            mass_kg=0.070,
            geom_type="box",
            geom_size=(0.040, 0.036, 0.028),
            geom_pos=(0.008, 0.0, 0.022),
            rgba=yellow,
        ),
        BodySpec(
            name="jaw_beak",
            parent="head",
            pos_in_parent=(0.045, 0.0, 0.010),
            mass_kg=0.015,
            geom_type="box",
            geom_size=(0.022, 0.024, 0.006),
            geom_pos=(0.018, 0.0, 0.0),
            rgba=orange,
        ),
        *_leg_bodies("right", y_sign=-1.0),
    ]

    joints: list[JointSpec] = [
        *_leg_joints("left", JointGroup.LEFT_LEG, y_sign=1.0),
        JointSpec(
            name="neck_pitch",
            body_name="neck_link",
            parent_body="trunk",
            group=JointGroup.NECK_HEAD,
            axis=(0.0, 1.0, 0.0),
            pos_in_parent=(0.025, 0.0, 0.045),
            lower_rad=-0.60,
            upper_rad=0.60,
            default_rad=0.0,
            effort_nm=0.35,
            kp=3.5,
            kd=0.15,
        ),
        JointSpec(
            name="head_pitch",
            body_name="head_pitch_link",
            parent_body="neck_link",
            group=JointGroup.NECK_HEAD,
            axis=(0.0, 1.0, 0.0),
            pos_in_parent=(0.0, 0.0, 0.040),
            lower_rad=-0.60,
            upper_rad=0.60,
            default_rad=0.0,
            effort_nm=0.35,
            kp=3.5,
            kd=0.15,
        ),
        JointSpec(
            name="head_yaw",
            body_name="head_yaw_link",
            parent_body="head_pitch_link",
            group=JointGroup.NECK_HEAD,
            axis=(0.0, 0.0, 1.0),
            pos_in_parent=(0.0, 0.0, 0.010),
            lower_rad=-0.85,
            upper_rad=0.85,
            default_rad=0.0,
            effort_nm=0.35,
            kp=3.5,
            kd=0.15,
        ),
        JointSpec(
            name="head_roll",
            body_name="head",
            parent_body="head_yaw_link",
            group=JointGroup.NECK_HEAD,
            axis=(1.0, 0.0, 0.0),
            pos_in_parent=(0.0, 0.0, 0.010),
            lower_rad=-0.50,
            upper_rad=0.50,
            default_rad=0.0,
            effort_nm=0.35,
            kp=3.5,
            kd=0.15,
        ),
        JointSpec(
            name="jaw",
            body_name="jaw_beak",
            parent_body="head",
            group=JointGroup.JAW,
            axis=(0.0, 1.0, 0.0),
            pos_in_parent=(0.045, 0.0, 0.010),
            lower_rad=-0.10,
            upper_rad=0.55,
            default_rad=0.05,
            effort_nm=0.25,
            kp=2.5,
            kd=0.10,
        ),
        *_leg_joints("right", JointGroup.RIGHT_LEG, y_sign=-1.0),
    ]

    # 【分区】61 维可部署 Actor 观测向量切片定义（全部可在真机 IMU + 编码器上获取）
    observation_slices = (
        ObservationSlice(
            name="base_ang_vel", dim=3, description="机身角速度 (wx, wy, wz)，来自 IMU 陀螺仪"
        ),
        ObservationSlice(
            name="projected_gravity", dim=3, description="机身局部系重力方向投影，来自 IMU 姿态解算"
        ),
        ObservationSlice(
            name="velocity_commands", dim=3, description="目标移动指令 (vx, vy, yaw_rate)"
        ),
        ObservationSlice(name="gait_phase", dim=2, description="双足步行时钟相位 (sin, cos)"),
        ObservationSlice(
            name="head_and_jaw_commands",
            dim=4,
            description="头部与鸭嘴表情指令 (head_pitch, head_yaw, head_roll, jaw)",
        ),
        ObservationSlice(name="height_command", dim=1, description="目标站立躯干高度偏移指令"),
        ObservationSlice(
            name="joint_pos_rel",
            dim=15,
            description="15 关节相对默认站姿的位置偏差 (q - q_default)",
        ),
        ObservationSlice(name="joint_vel", dim=15, description="15 关节角速度 (dq)"),
        ObservationSlice(
            name="last_actions", dim=15, description="上一控制步策略输出的 15 维动作向量"
        ),
    )

    return MicroDuckSpec(
        bodies=tuple(bodies),
        joints=tuple(joints),
        observation_slices=observation_slices,
    )
