# ==============================================================================
# 【文件定位】MicroDuck 15-DoF 双足机器人单一事实来源（py_lib_common/src/py_lib_common/microduck_spec.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共库 -> 机器人领域契约层（Single Source of Truth）。
# - 【作用与原理】
#   使用 Pydantic v2 冻结不可变模型一次性锁定 MicroDuck 15 自由度双足机器人的全部物理参数、
#   运动树拓扑、执行器增益与强化学习观测向量布局：
#   1. 严格的 15 关节顺序（对齐 Pollen Robotics `microduck_rl` 15-DoF 生产版 `layout.py`）：
#      - 0..4   左腿 5 DoF：`left_hip_yaw`, `left_hip_roll`, `left_hip_pitch`, `left_knee`, `left_ankle`
#      - 5..8   颈/头 4 DoF：`neck_pitch`, `head_pitch`, `head_yaw`, `head_roll`
#      - 9      鸭嘴 1 DoF：`jaw`
#      - 10..14 右腿 5 DoF：`right_hip_yaw`, `right_hip_roll`, `right_hip_pitch`, `right_knee`, `right_ankle`
#   2. 16 节刚体（`trunk` + 左腿 5 节 + 颈头嘴 5 节 + 右腿 5 节），总质量精确为 `0.850 kg`，
#      躯干默认初始离地高度 `0.215 m`；
#   3. 微型总线舵机参数（对应 Dynamixel XL330 级别位置伺服 PD 增益 `kp`/`kd`、力矩上限、阻尼与转子惯量）；
#   4. 61 维可实机部署的 Actor 观测向量（`3+3+3+2+4+1+15+15+15 = 61`），每一维均可由真机 IMU、
#      舵机编码器、时钟相位与外部遥控指令直接获取，不含仿真特权作弊信息。
# - 【调用链路】
#   * 模型生成方：`py_model_blend/src/py_model_blend/microduck/mjcf.py` 与 `pipeline.py`
#     读取本规格书生成 `py_algo_duckrl/assets/microduck/duck.xml`、`scene.xml` 与 `manifest.json`；
#   * 仿真与体检方：`py_algo_duckrl/src/py_algo_duckrl/sim/{model_check,vec_env,play}.py`
#     按本规格书映射 MuJoCo `qpos`/`qvel`/`ctrl` 索引并构建 61 维观测；
#   * 训练与导出方：`py_algo_duckrl/src/py_algo_duckrl/training/{ppo,export}.py`
#     将本规格书的关节顺序、默认站姿角与缩放系数写入导出元数据，保证真机部署零错位。
# - 【避坑提醒】
#   在强化学习 Sim-to-Real 部署中，若 MJCF 关节顺序、训练策略动作顺序与真机舵机 ID 映射三者不一致，
#   真机通电后会立刻发生关节乱动或自撞；因此全仓严禁另行手写关节列表，必须统一引用本模块。
# ==============================================================================

# 延迟求值类型注解（PEP 563），允许 `JointSpec._validate_limits` 与 `MicroDuckSpec._validate_consistency`
# 在类体内部直接写自身类名作为返回值类型标注。
from __future__ import annotations

# 引入 Python 3.11+ 标准字符串枚举基类 `StrEnum`：枚举成员本身即是 `str` 实例，序列化为 JSON 时无需额外转换。
from enum import StrEnum

# 引入 Pydantic v2 模型基类、冻结配置类、字段约束声明与模型级后置校验装饰器。
from pydantic import BaseModel, ConfigDict, Field, model_validator

# 【规则级别】《架构取舍》锁定 MicroDuck 15-DoF 标准关节与策略动作向量顺序（下标 0..14）。
# 所有 MJCF `<actuator>` 顺序、向量化环境动作映射与导出权重元数据都必须与此元组逐项一致。
MICRODUCK_JOINT_NAMES: tuple[str, ...] = (
    # 左腿运动链 5 个驱动关节（索引 0..4）：髋偏航 -> 髋横滚 -> 髋俯仰 -> 膝关节 -> 踝关节。
    "left_hip_yaw",
    "left_hip_roll",
    "left_hip_pitch",
    "left_knee",
    "left_ankle",
    # 颈部与头部运动链 4 个驱动关节（索引 5..8）：颈俯仰 -> 头俯仰 -> 头偏航 -> 头横滚。
    "neck_pitch",
    "head_pitch",
    "head_yaw",
    "head_roll",
    # 鸭嘴表情 1 个驱动关节（索引 9）：控制下喙张合角度。
    "jaw",
    # 右腿运动链 5 个驱动关节（索引 10..14）：与左腿 5 关节镜像对称，便于步行奖励函数统一处理。
    "right_hip_yaw",
    "right_hip_roll",
    "right_hip_pitch",
    "right_knee",
    "right_ankle",
)


class JointGroup(StrEnum):
    """【作用与原理】按运动链对 15 个驱动关节逻辑分组，方便奖励函数与对称性测试区分腿部、颈头与鸭嘴。"""

    # 左腿 5 关节分组。
    LEFT_LEG = "left_leg"
    # 颈部与头部 4 关节分组。
    NECK_HEAD = "neck_head"
    # 鸭嘴 1 关节分组。
    JAW = "jaw"
    # 右腿 5 关节分组。
    RIGHT_LEG = "right_leg"


class JointSpec(BaseModel):
    """【作用与原理】单个驱动关节（对应 1 颗微型总线舵机）的运动学拓扑、转角限位与位置伺服动力学规格。"""

    # 锁定实例不可变，防止运行期仿真或导出流程意外修改规格参数。
    model_config = ConfigDict(frozen=True)

    # 关节全局唯一标识，须与 `duck.xml` 中 `<joint name="...">` 及 `<position joint="...">` 完全一致。
    name: str = Field(
        ..., description="关节全局唯一名，与 MJCF <joint name=...> 及 <actuator> 严格对应"
    )
    # 该关节直接驱动的子刚体名（必须存在于 `MicroDuckSpec.bodies` 中）。
    body_name: str = Field(..., description="该关节所驱动的子刚体名称")
    # 该关节所附着的父刚体名（必须存在于 `MicroDuckSpec.bodies` 中）。
    parent_body: str = Field(..., description="该关节挂载的父刚体名称")
    # 关节所属运动链分组枚举值，用于对称性测试与分部位奖励加权。
    group: JointGroup
    # 关节在父刚体局部坐标系下的旋转单位轴向量 `(x, y, z)`（如 `(0, 1, 0)` 表示绕 Y 轴俯仰）。
    axis: tuple[float, float, float] = Field(
        ..., description="关节在父坐标系下的旋转单位轴 (x, y, z)"
    )
    # 关节旋转轴心相对父刚体原点的三维位移 `(x, y, z)`（单位：米）。
    pos_in_parent: tuple[float, float, float] = Field(
        ..., description="关节轴心相对父刚体的位移（米）"
    )
    # 软件与机械允许的最小转角下限（弧度），写入 MJCF `<joint range="lower upper"/>`。
    lower_rad: float = Field(..., description="软件/机械最小转角限位（弧度）")
    # 软件与机械允许的最大转角上限（弧度），必须严格大于 `lower_rad`。
    upper_rad: float = Field(..., description="软件/机械最大转角限位（弧度）")
    # 机器人标准屈膝站立姿势的基准目标角（弧度），策略输出动作在此角度基础上叠加 `action * action_scale`。
    default_rad: float = Field(0.0, description="站立默认目标角（弧度），RL 动作在此基准上叠加偏移")
    # 舵机允许输出的最大力矩绝对值（牛·米），写入 MJCF `forcerange="-effort effort"`。
    effort_nm: float = Field(0.55, gt=0.0, description="舵机最大输出力矩（N·m，参考 XL330 级别）")
    # 位置伺服比例增益 `Kp`（对应 MuJoCo `<position kp="..."/>`）。
    kp: float = Field(6.0, gt=0.0, description="位置伺服比例增益 Kp")
    # 位置伺服微分阻尼 `Kd`（对应 MuJoCo `<position kv="..."/>`）。
    kd: float = Field(0.25, gt=0.0, description="位置伺服微分阻尼 Kd")
    # 关节内部被动粘性阻尼系数（写入 `<joint damping="..."/>`，抑制高频抖动）。
    damping: float = Field(0.02, ge=0.0, description="关节被动粘性阻尼")
    # 舵机齿轮箱折算到关节侧的等效转子惯量（写入 `<joint armature="..."/>`，防止隐式积分发散）。
    armature: float = Field(0.001, ge=0.0, description="电机折算转子惯量，提升 MuJoCo 数值稳定性")

    # 【注解】@model_validator(mode="after")（来自 `pydantic`）：
    #   1. 实际效果：在 Pydantic 完成所有单字段类型转换和 `Field(gt=...)` 校验并构造出 `self` 实例后，
    #      自动调用本方法执行跨字段一致性检查，校验失败直接抛出 `ValidationError`（包装 `ValueError`）；
    #   2. 等效写法：可改用 `@model_validator(mode="before")` 直接校验原始输入 `dict`，或在非 Pydantic 类里
    #      重写 `__post_init__` / `__init__` 手动检查；
    #   3. 选择原因：`mode="after"` 可以直接访问已经完成类型转换和默认值填充的 `self.lower_rad` 等强类型属性，
    #      无需手动从字典里 `get(...)` 或处理缺省字段。
    @model_validator(mode="after")
    def _validate_limits(
        # 已完成单字段解析的当前 `JointSpec` 实例，由 Pydantic 在实例化末尾自动传入。
        self,
    ) -> JointSpec:
        # 校验最小转角必须严格小于最大转角，避免向 MuJoCo 写出非法限位区间导致编译失败。
        if self.lower_rad >= self.upper_rad:
            raise ValueError(
                f"关节 {self.name} 下限 {self.lower_rad} 必须小于上限 {self.upper_rad}"
            )
        # 校验默认站立基准角落在合法限位区间内，防止复位瞬间关节直接顶死撞限位。
        if not (self.lower_rad <= self.default_rad <= self.upper_rad):
            raise ValueError(
                f"关节 {self.name} 默认站姿角 {self.default_rad} 超出限位 [{self.lower_rad}, {self.upper_rad}]"
            )
        # Pydantic v2 要求 `mode="after"` 模型校验器必须返回校验通过的模型实例本身。
        return self


class BodySpec(BaseModel):
    """【作用与原理】单个刚体连杆的质量、占位碰撞几何尺寸、视觉颜色与可选外部视觉网格配置。"""

    # 冻结实例不可变，保证生成 MJCF 与计算总质量期间数据不会被篡改。
    model_config = ConfigDict(frozen=True)

    # 刚体唯一名称（写入 `duck.xml` 中 `<body name="...">`）。
    name: str
    # 父刚体名称；根躯干 `"trunk"` 为 `None`，表示直接挂载于 `<worldbody>` 并附带 6-DoF `<freejoint>`。
    parent: str | None = Field(
        default=None, description="父刚体名；躯干 trunk 为 None 表示直接挂在 worldbody"
    )
    # 该刚体坐标系原点相对父刚体坐标系的位移 `(x, y, z)`（单位：米）。
    pos_in_parent: tuple[float, float, float] = (0.0, 0.0, 0.0)
    # 刚体物理质量（千克，必须大于 0 否则 MuJoCo 动力学质量矩阵奇异）。
    mass_kg: float = Field(..., gt=0.0, description="部件质量（千克）")
    # 占位几何体形状类型，支持 MuJoCo 标准基础图元 `"box"`、`"sphere"`、`"capsule"`、`"cylinder"`。
    geom_type: str = Field("box", description="基础碰撞几何类型：box / capsule / sphere / cylinder")
    # 对应 `geom_type` 的半尺寸元组（如 `box` 为 `(hx, hy, hz)`，`sphere` 为 `(radius,)`，单位：米）。
    geom_size: tuple[float, ...] = Field(
        ..., description="MuJoCo geom size 参数（半长/半径，单位米）"
    )
    # 几何体中心相对本刚体原点的偏移 `(x, y, z)`（例如大腿向下延伸时偏移 `(0, 0, -0.036)`）。
    geom_pos: tuple[float, float, float] = (0.0, 0.0, 0.0)
    # 渲染与可视化用的线性 RGBA 颜色元组（各通道范围 `0.0 ~ 1.0`）。
    rgba: tuple[float, float, float, float] = (0.95, 0.72, 0.18, 1.0)
    # 外部 3D 网格二次加工模式下绑定的视觉网格文件名（如 `"trunk_visual.stl"`）；占位模式为 `None`。
    mesh_filename: str | None = Field(
        default=None,
        description="二次加工外部模型时对应的视觉网格文件名（如 trunk_visual.stl），占位模式可为 None",
    )


class ObservationSlice(BaseModel):
    """【作用与原理】描述 61 维 Actor 观测向量中某一段连续特征的名称、维度长度与物理传感器来源。"""

    # 冻结不可变，确保观测切片定义在训练与推理导出阶段严格一致。
    model_config = ConfigDict(frozen=True)

    # 观测切片的语义名称（例如 `"projected_gravity"`、`"joint_pos_rel"`），写入导出元数据便于核对。
    name: str
    # 该切片在观测向量中占用的浮点数维度（必须为正整数）。
    dim: int = Field(..., gt=0)
    # 中文物理含义与传感器来源说明，便于排查 Sim-to-Real 观测对齐问题。
    description: str


class MicroDuckSpec(BaseModel):
    """【作用与原理】MicroDuck 15-DoF 双足机器人完整不可变规格书，贯穿 Blender 建模、MuJoCo 仿真、PPO 训练与真机导出。"""

    # 冻结全量规格树，防止任意下游模块修改物理或控制超参。
    model_config = ConfigDict(frozen=True)

    # 机器人模型标识，写入 `<mujoco model="...">` 与 `manifest.json`。
    robot_name: str = "microduck_15dof"
    # 运动树根刚体名（须存在于 `bodies` 中，默认 `"trunk"`）。
    root_body_name: str = "trunk"
    # 回合复位时躯干质心相对地面的初始高度（米），略高于自然站姿使脚底轻触地面不穿透。
    standing_height_m: float = Field(0.215, gt=0.05, description="初始站立时躯干中心离地高度（米）")
    # MuJoCo 单次物理积分步长（默认 `0.002 s = 500 Hz`），写入 `<option timestep="0.002"/>`。
    sim_dt: float = Field(0.002, gt=0.0, description="MuJoCo 底层物理步长 500Hz（0.002s）")
    # 策略抽样倍率：每执行 `decimation` 次物理步才进行 1 次神经网络推理（`10 × 0.002 s = 0.02 s = 50 Hz`）。
    decimation: int = Field(
        10, ge=1, description="每 10 次物理步执行 1 次策略推理 -> 控制频率 50Hz"
    )
    # 策略网络输出 `[-1, 1]` 映射到相对默认站姿的目标关节弧度偏移量缩放系数（`target = default + action * 0.25`）。
    action_scale: float = Field(
        0.25, gt=0.0, description="策略输出 [-1, 1] 映射到目标关节弧度偏移的缩放系数"
    )
    # 全身 16 节刚体的不可变规格元组。
    bodies: tuple[BodySpec, ...]
    # 严格按 `MICRODUCK_JOINT_NAMES` 排列的 15 个驱动关节规格元组。
    joints: tuple[JointSpec, ...]
    # 构成 61 维 Actor 观测空间的有序切片定义元组。
    observation_slices: tuple[ObservationSlice, ...]

    # 【注解】@property（Python 内置只读属性描述符装饰器）：
    #   1. 实际效果：把零参实例方法暴露为只读属性，调用方直接写 `spec.control_dt` 即可动态求值且禁止赋值改写；
    #   2. 等效写法：等价于普通方法 `spec.get_control_dt()`、或显式调用 `control_dt = property(control_dt)`、
    #      或在 Pydantic 里用 `@computed_field`（`@computed_field` 还会把该属性序列化进 JSON，普通 `@property` 不会）；
    #   3. 选择原因：`control_dt` 等派生指标完全由底层字段决定，用 `@property` 既保持属性读取简洁，又避免冗余落盘字段。
    @property
    def control_dt(
        # 当前 `MicroDuckSpec` 实例引用。
        self,
    ) -> float:
        """策略控制周期（单位：秒；默认 `0.002 * 10 = 0.02 s`，即 50 Hz，与 `OEM.md` 真机控制循环一致）。"""
        return self.sim_dt * self.decimation

    # 【注解】@property：只读派生属性，动态返回策略动作向量维度（等于驱动关节总数 15）。
    @property
    def action_dim(
        # 当前 `MicroDuckSpec` 实例引用。
        self,
    ) -> int:
        return len(self.joints)

    # 【注解】@property：只读派生属性，按全部观测切片维度累加返回 Actor 观测向量总维数（61 维）。
    @property
    def obs_dim(
        # 当前 `MicroDuckSpec` 实例引用。
        self,
    ) -> int:
        return sum(s.dim for s in self.observation_slices)

    # 【注解】@property：只读派生属性，累加全部刚体质量并四舍五入到小数点后 6 位消除二进制浮点尾差（默认 0.850 kg）。
    @property
    def total_mass_kg(
        # 当前 `MicroDuckSpec` 实例引用。
        self,
    ) -> float:
        return round(sum(b.mass_kg for b in self.bodies), 6)

    # 【注解】@property：只读派生属性，按序提取全部关节名称元组，供 MJCF 导出与向量环境校验使用。
    @property
    def joint_names(
        # 当前 `MicroDuckSpec` 实例引用。
        self,
    ) -> tuple[str, ...]:
        return tuple(j.name for j in self.joints)

    # 【注解】@property：只读派生属性，按 `joint_names` 顺序提取默认站立关节角度元组（弧度）。
    @property
    def default_joint_positions(
        # 当前 `MicroDuckSpec` 实例引用。
        self,
    ) -> tuple[float, ...]:
        return tuple(j.default_rad for j in self.joints)

    # 【注解】@model_validator(mode="after")（来自 `pydantic`）：
    #   1. 实际效果：实例化完成后一次性校验整棵机器人运动树的拓扑完整性与 15 关节顺序约束；
    #   2. 等效写法：外部手动调用校验函数 `validate_spec(spec)`；
    #   3. 选择原因：把不变量锁死在模型构造期，确保全仓任何拿到 `MicroDuckSpec` 实例的代码都天然合法。
    @model_validator(mode="after")
    def _validate_consistency(
        # 已完成所有字段解析的当前 `MicroDuckSpec` 实例，由 Pydantic 自动传入。
        self,
    ) -> MicroDuckSpec:
        # 校验 1：关节名称与排列顺序必须与全局常量 `MICRODUCK_JOINT_NAMES` 逐项完全一致。
        names = tuple(j.name for j in self.joints)
        if names != MICRODUCK_JOINT_NAMES:
            raise ValueError(
                f"关节顺序必须严格匹配 MicroDuck 15-DoF 标准契约！期望={MICRODUCK_JOINT_NAMES}，实际={names}"
            )
        # 收集所有已声明刚体名称集合，用于下方运动树父子引用检查。
        body_names = {b.name for b in self.bodies}
        # 校验 2：根刚体名必须实际存在于 `bodies` 中。
        if self.root_body_name not in body_names:
            raise ValueError(f"根刚体 {self.root_body_name} 不在 bodies 定义中")
        # 校验 3：除根节点（`parent is None`）外，每个刚体引用的父刚体必须都已定义，杜绝悬空连杆。
        for body in self.bodies:
            if body.parent is not None and body.parent not in body_names:
                raise ValueError(f"刚体 {body.name} 引用了不存在的父刚体 {body.parent}")
        # 校验 4：每个关节连接的父刚体与子刚体均必须已定义，确保 MJCF 嵌套生成不遗漏关节。
        for joint in self.joints:
            if joint.body_name not in body_names or joint.parent_body not in body_names:
                raise ValueError(
                    f"关节 {joint.name} 引用的刚体 ({joint.parent_body} -> {joint.body_name}) 未定义"
                )
        # 所有拓扑与契约校验通过，返回合法的 `MicroDuckSpec` 实例。
        return self


def build_default_microduck_spec() -> MicroDuckSpec:
    """【作用与原理】构建标准 MicroDuck 15-DoF（高约 25 cm、总质量精确为 0.850 kg）完整物理与观测契约。

    【数据流向】
    - 躯干（`trunk`，0.340 kg）作为运动树根部，向下镜像分出左右两条 5-DoF 腿（各 0.185 kg），
      向上分出 4-DoF 颈/头与 1-DoF 鸭嘴（共 0.140 kg），全身 16 节刚体合计 0.850 kg；
    - 双腿默认采用轻微屈膝站姿（`hip_pitch=+0.30`、`knee=-0.60`、`ankle=+0.30 rad`），
      使脚底保持水平并远离膝关节完全伸直的运动学奇异点，便于 PPO 快速探索迈步动作；
    - 观测空间共 9 段切片合计 61 维（`3+3+3+2+4+1+15+15+15`），全部可由真机 IMU、舵机编码器与遥控指令获取。
    """
    # 定义 4 组与全站视觉一致的占位几何 RGBA 配色（黄、橙、青、深灰），便于在 MuJoCo 视图中直观分辨关节部位。
    yellow = (0.96, 0.74, 0.16, 1.0)
    orange = (0.92, 0.42, 0.14, 1.0)
    teal = (0.14, 0.56, 0.60, 1.0)
    dark = (0.16, 0.20, 0.24, 1.0)

    def _leg_bodies(
        # 腿侧名称前缀（`"left"` 或 `"right"`），用于拼出对称刚体名称与父子连接关系。
        side: str,
        # Y 轴镜像符号（左腿为 `+1.0` 沿 `+Y` 向左，右腿为 `-1.0` 沿 `-Y` 向右，符合右手 Z-Up 坐标系）。
        y_sign: float,
    ) -> list[BodySpec]:
        """构造单侧腿部的 5 节串联刚体：髋偏航连杆 -> 髋横滚连杆 -> 大腿 -> 小腿 -> 脚掌（合计 0.185 kg）。"""
        return [
            # 第 1 节：髋偏航过渡连杆，挂在躯干下方左右两侧 `±0.045 m` 处。
            BodySpec(
                name=f"{side}_hip_yaw_link",
                parent="trunk",
                pos_in_parent=(0.0, y_sign * 0.045, -0.040),
                mass_kg=0.025,
                geom_type="sphere",
                geom_size=(0.014,),
                rgba=dark,
            ),
            # 第 2 节：髋横滚过渡连杆，位于髋偏航轴心正下方 `1.5 cm`。
            BodySpec(
                name=f"{side}_hip_roll_link",
                parent=f"{side}_hip_yaw_link",
                pos_in_parent=(0.0, 0.0, -0.015),
                mass_kg=0.025,
                geom_type="sphere",
                geom_size=(0.014,),
                rgba=teal,
            ),
            # 第 3 节：大腿刚体（全长 `0.072 m`，几何中心下移半长 `-0.036 m` 使顶端对准髋俯仰轴心）。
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
            # 第 4 节：小腿刚体（挂在大腿底端 `-0.072 m` 处，同样向下延伸 `0.072 m`）。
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
            # 第 5 节：宽平脚掌刚体（挂在小腿底端，几何中心前移 `+0.012 m` 形成前伸脚尖以扩大支撑多边形）。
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

    def _leg_joints(
        # 腿侧名称前缀（`"left"` 或 `"right"`），拼装对称关节名称与所驱动刚体名。
        side: str,
        # 所属运动链分组枚举值（`JointGroup.LEFT_LEG` 或 `JointGroup.RIGHT_LEG`）。
        group: JointGroup,
        # Y 轴镜像符号（左腿 `+1.0`、右腿 `-1.0`），用于计算髋偏航关节相对躯干的横向安装坐标。
        y_sign: float,
    ) -> list[JointSpec]:
        """构造单侧腿部的 5 个串联驱动关节（髋偏航/横滚/俯仰 + 膝 + 踝），左右侧共享对称限位与 PD 增益。"""
        return [
            # 髋偏航关节：绕 Z 轴转动，负责腿部原地转向控制。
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
            # 髋横滚关节：绕 X 轴转动，负责步态周期中的左右重心转移与防侧翻。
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
            # 髋俯仰关节：绕 Y 轴摆腿；默认站立角 `+0.30 rad`（微屈），承担主要承重与前迈动力（`kp=8.0`）。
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
            # 膝关节：绕 Y 轴向后屈曲（`lower=-1.55, upper=0.10`）；默认站立角 `-0.60 rad` 与髋/踝构成零倾角闭环。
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
            # 踝关节：绕 Y 轴俯仰；默认 `+0.30 rad` 抵消 `hip_pitch(+0.30) + knee(-0.60)`，确保脚底水平贴地。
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

    # 组装全身 16 节刚体列表：根躯干 + 左腿 5 节 + 颈/头/嘴 5 节 + 右腿 5 节。
    bodies: list[BodySpec] = [
        # 根刚体：躯干（承载主控板、电池与 IMU 传感器，质量 0.340 kg）。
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
        # 展开左腿 5 节刚体（`y_sign=+1.0` 位于机身左侧 `+Y`）。
        *_leg_bodies("left", y_sign=1.0),
        # 颈部连杆：从躯干前上方 `(0.025, 0, 0.045)` 向上延伸 `4 cm`。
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
        # 头部俯仰万向节过渡连杆。
        BodySpec(
            name="head_pitch_link",
            parent="neck_link",
            pos_in_parent=(0.0, 0.0, 0.040),
            mass_kg=0.015,
            geom_type="sphere",
            geom_size=(0.012,),
            rgba=teal,
        ),
        # 头部偏航万向节过渡连杆。
        BodySpec(
            name="head_yaw_link",
            parent="head_pitch_link",
            pos_in_parent=(0.0, 0.0, 0.010),
            mass_kg=0.015,
            geom_type="sphere",
            geom_size=(0.012,),
            rgba=teal,
        ),
        # 头部主体刚体（0.070 kg，视觉与相机/外壳主要集中区域）。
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
        # 鸭嘴下喙连杆（挂在头部前方，负责交互表情开合）。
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
        # 展开右腿 5 节刚体（`y_sign=-1.0` 位于机身右侧 `-Y`）。
        *_leg_bodies("right", y_sign=-1.0),
    ]

    # 严格按 `MICRODUCK_JOINT_NAMES` 的 0..14 顺序组装全部 15 个驱动关节。
    joints: list[JointSpec] = [
        # 0..4：左腿 5 关节。
        *_leg_joints("left", JointGroup.LEFT_LEG, y_sign=1.0),
        # 5：颈部俯仰关节（较轻负载，采用较小力矩上限 `0.35 N·m` 与柔和刚度 `kp=3.5`）。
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
        # 6：头部俯仰关节（控制点头/抬头）。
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
        # 7：头部偏航关节（控制左右转头）。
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
        # 8：头部横滚关节（控制歪头表情）。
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
        # 9：鸭嘴开合关节（超轻负载，默认微张 `0.05 rad`）。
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
        # 10..14：右腿 5 关节（与左腿完全镜像对称）。
        *_leg_joints("right", JointGroup.RIGHT_LEG, y_sign=-1.0),
    ]

    # 【分区】61 维可实机部署 Actor 观测向量切片表（与 `vec_env.py` 与 `play.py` 的观测拼接顺序一一对应）
    observation_slices = (
        # 下标 0..2：躯干三轴角速度（来自机身 IMU 陀螺仪）。
        ObservationSlice(
            name="base_ang_vel", dim=3, description="机身角速度 (wx, wy, wz)，来自 IMU 陀螺仪"
        ),
        # 下标 3..5：世界重力单位向量在机身局部系下的投影（来自 IMU 姿态解算 + `project_gravity_body`）。
        ObservationSlice(
            name="projected_gravity", dim=3, description="机身局部系重力方向投影，来自 IMU 姿态解算"
        ),
        # 下标 6..8：遥控器/上层规划器下发的速度指令 `(vx, vy, yaw_rate)`。
        ObservationSlice(
            name="velocity_commands", dim=3, description="目标移动指令 (vx, vy, yaw_rate)"
        ),
        # 下标 9..10：周期步态时钟相位 `(sin(2*pi*phase), cos(2*pi*phase))`，辅助形成稳定左右交替步态。
        ObservationSlice(name="gait_phase", dim=2, description="双足步行时钟相位 (sin, cos)"),
        # 下标 11..14：头部三轴姿态与鸭嘴张合目标表情指令。
        ObservationSlice(
            name="head_and_jaw_commands",
            dim=4,
            description="头部与鸭嘴表情指令 (head_pitch, head_yaw, head_roll, jaw)",
        ),
        # 下标 15：目标站立躯干高度相对标准高度的偏移指令。
        ObservationSlice(name="height_command", dim=1, description="目标站立躯干高度偏移指令"),
        # 下标 16..30：15 个舵机当前实际角度减去默认站姿角的相对偏差 `q - q_default`。
        ObservationSlice(
            name="joint_pos_rel",
            dim=15,
            description="15 关节相对默认站姿的位置偏差 (q - q_default)",
        ),
        # 下标 31..45：15 个舵机当前角速度 `dq`（来自编码器差分或速度寄存器）。
        ObservationSlice(name="joint_vel", dim=15, description="15 关节角速度 (dq)"),
        # 下标 46..60：上一个 50 Hz 控制步策略网络输出的 15 维动作向量，帮助网络抑制动作高频震荡。
        ObservationSlice(
            name="last_actions", dim=15, description="上一控制步策略输出的 15 维动作向量"
        ),
    )

    # 构造并返回通过全部跨字段拓扑与顺序校验的不可变 `MicroDuckSpec` 实例。
    return MicroDuckSpec(
        bodies=tuple(bodies),
        joints=tuple(joints),
        observation_slices=observation_slices,
    )
