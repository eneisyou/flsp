# ==============================================================================
# 【文件定位】MuJoCo MJCF (.xml) 自动生成器（py_model_blend/src/py_model_blend/microduck/mjcf.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `microduck` 机器人子包 -> 物理模型 XML 编译层（纯 Python，零 `bpy` 依赖）。
# - 【作用与原理】
#   以 `py_lib_common/src/py_lib_common/microduck_spec.py` 中的 `MicroDuckSpec` 为单一事实来源，
#   自动生成两份结构分层的 MuJoCo MJCF 文件：
#   1. `duck.xml`：机器人本体描述，包括编译选项、隐式积分器、零质量视觉类与真实质量碰撞类、
#      可选 `<asset><mesh>` 引用、递归刚体运动树（含根 `<freejoint>`、15 个 `<joint>` 与左右脚底 `<site>`）、
#      严格按 `MICRODUCK_JOINT_NAMES` 排序的 15 个 `<position>` 位置伺服执行器、IMU 4 项与双脚触地
#      2 项 `<sensor>`，以及 22 维 `qpos` + 15 维 `ctrl` 的 `home` 屈膝站立关键帧；
#   2. `scene.xml`：仿真测试与训练场景入口，通过 `<include file="duck.xml"/>` 引入本体，并叠加
#      天空盒、棋盘格地面平面、顶光与侧视跟踪相机 `track_side`。
# - 【调用链路】
#   * 上游调用方：`py_model_blend/src/py_model_blend/microduck/pipeline.py` 中的 `run_microduck_pipeline`；
#   * 输出产物：`py_algo_duckrl/assets/microduck/duck.xml` 与 `py_algo_duckrl/assets/microduck/scene.xml`；
#   * 下游消费方：`py_algo_duckrl/src/py_algo_duckrl/sim/{model_check,vec_env,play}.py` 加载 `scene.xml`
#     并通过 `mujoco.MjModel.from_xml_path` 编译物理仿真模型。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入跨平台路径对象 `Path`，供 `write_microduck_mjcf_bundle` 创建输出目录并写出 XML 文件。
from pathlib import Path

# 引入标准库 `minidom` 用于把 `ElementTree` 紧凑 XML 格式化为两空格缩进的人类可读文本。
from xml.dom import minidom

# 引入标准库 `ElementTree` 构建合法转义的 XML 节点树，避免手工字符串拼接产生标签不闭合错误。
from xml.etree import ElementTree as ET

# 引入 Pydantic v2 不可变模型基类与配置字典。
from pydantic import BaseModel, ConfigDict

# 引入机器人单一事实来源规格类与默认规格工厂（定义于 `py_lib_common/src/py_lib_common/microduck_spec.py`）。
from py_lib_common import BodySpec, JointSpec, MicroDuckSpec, build_default_microduck_spec


class MeshMapping(BaseModel):
    """【作用与原理】记录单个刚体经 Blender 二次加工后导出的视觉 STL 与凸包碰撞 STL 相对路径（相对于 `meshdir="meshes"`）。"""

    # 锁定实例不可变，保证生成 `<asset>` 与 `<geom>` 期间网格路径不会变动。
    model_config = ConfigDict(frozen=True)

    # 相对 `meshes/` 的视觉网格文件名（如 `"visual/trunk.stl"`）；占位模式为 `None`。
    visual_mesh: str | None = None
    # 相对 `meshes/` 的凸包碰撞网格文件名（如 `"collision/trunk.stl"`）；占位模式为 `None`。
    collision_mesh: str | None = None


def _fmt_vec(
    # 待格式化的浮点数元组或列表（如位移、尺寸、RGBA 或 `home_qpos` 向量），由下方各 XML 属性构造处传入。
    values: tuple[float, ...] | list[float],
) -> str:
    """将数值序列格式化为 MuJoCo XML 约定的空格分隔字符串（最多 5 位有效数字，去除冗余尾零）。"""
    return " ".join(f"{v:.5g}" for v in values)


def build_microduck_mjcf_xml(
    # 可选的机器人规格对象；留空时调用 `build_default_microduck_spec()` 使用标准 15-DoF MicroDuck 规格。
    spec: MicroDuckSpec | None = None,
    *,
    # 可选的「刚体名 -> 视觉/碰撞 STL 映射」字典；来自 `pipeline.py` 的 `mesh_rework` 模式，为空时使用基础图元占位。
    mesh_map: dict[str, MeshMapping] | None = None,
) -> str:
    """【作用与原理】将 `MicroDuckSpec` 与可选网格映射编译为可直接被 `mujoco.MjModel` 加载的 `duck.xml` 字符串。"""
    # 解析有效规格对象与网格映射表。
    robot = spec or build_default_microduck_spec()
    meshes = mesh_map or {}

    # 根节点 `<mujoco model="microduck_15dof">` 以及全局编译参数（弧度制、自动识别限位、外部网格子目录 `meshes`）。
    root = ET.Element("mujoco", {"model": robot.robot_name})
    ET.SubElement(
        root,
        "compiler",
        {
            "angle": "radian",
            "autolimits": "true",
            "meshdir": "meshes",
        },
    )
    # 物理求解器参数：使用规格书步长（`0.002 s = 500 Hz`）、50 次约束迭代与 `implicitfast` 隐式快速积分器提升接触稳定性。
    ET.SubElement(
        root,
        "option",
        {
            "timestep": f"{robot.sim_dt:.6g}",
            "iterations": "50",
            "integrator": "implicitfast",
        },
    )

    # ==========================================================================
    # 【分区】一、默认物理类（视觉几何零质量不参与碰撞；碰撞体承担真实质量与摩擦接触）
    # 【避坑提醒】
    #   MuJoCo 若未给视觉 `<geom>` 显式写 `mass="0"`，会按默认密度 `1000 kg/m³` 为外观几何体累加质量，
    #   导致整机质量翻倍且惯量张量失真；因此 `visual` 默认类必须写死 `mass="0"`。
    # ==========================================================================
    default = ET.SubElement(root, "default")
    ET.SubElement(
        default,
        "joint",
        {"type": "hinge", "limited": "true", "damping": "0.02", "armature": "0.001"},
    )
    # 视觉类：`contype="0" conaffinity="0"` 彻底屏蔽碰撞检测，`group="2"` 归入视觉图层，`mass="0"` 不计入质量。
    visual_cls = ET.SubElement(default, "default", {"class": "visual"})
    ET.SubElement(
        visual_cls, "geom", {"contype": "0", "conaffinity": "0", "group": "2", "mass": "0"}
    )
    # 碰撞类：`contype/conaffinity=1` 参与地面接触，`group="3"` 归入碰撞图层，`condim="3"` 启用三轴滑动摩擦锥。
    collision_cls = ET.SubElement(default, "default", {"class": "collision"})
    ET.SubElement(
        collision_cls,
        "geom",
        {
            "contype": "1",
            "conaffinity": "1",
            "group": "3",
            "friction": "1.0 0.005 0.0001",
            "condim": "3",
        },
    )

    # 【分区】二、外部网格资源注册（仅在 `mesh_rework` 模式提供 `meshes` 时输出 `<asset>` 块）
    if meshes:
        asset_el = ET.SubElement(root, "asset")
        # 按刚体名字典序输出 `<mesh>`，保证跨运行生成的 XML 文本稳定可比对。
        for body_name, mapping in sorted(meshes.items()):
            if mapping.visual_mesh:
                ET.SubElement(
                    asset_el,
                    "mesh",
                    {"name": f"{body_name}_visual_mesh", "file": mapping.visual_mesh},
                )
            if mapping.collision_mesh:
                ET.SubElement(
                    asset_el,
                    "mesh",
                    {"name": f"{body_name}_collision_mesh", "file": mapping.collision_mesh},
                )

    # 【分区】三、递归构建刚体运动树 `<worldbody>`
    # 先把扁平的 `robot.bodies` 按父刚体名分组为邻接表，并建立「子刚体名 -> 驱动关节」快速索引表。
    children_by_parent: dict[str | None, list[BodySpec]] = {}
    for body in robot.bodies:
        children_by_parent.setdefault(body.parent, []).append(body)

    joint_by_body: dict[str, JointSpec] = {j.body_name: j for j in robot.joints}
    worldbody = ET.SubElement(root, "worldbody")

    def _append_body(
        # 当前要挂载新刚体的父 XML 节点（根刚体时为 `<worldbody>`，子节点时为父 `<body/>`）。
        parent_el: ET.Element,
        # 当前待序列化的刚体规格对象，来自 `robot.bodies`。
        body: BodySpec,
    ) -> None:
        """递归生成单个 `<body>` 节点及其关节、视觉/碰撞几何、传感器位点与全部子刚体。"""
        # 根刚体（`parent is None`）直接使用 `robot.standing_height_m` 作为初始 Z 高度，其余刚体使用相对父位移。
        pos = (0.0, 0.0, robot.standing_height_m) if body.parent is None else body.pos_in_parent
        body_el = ET.SubElement(parent_el, "body", {"name": body.name, "pos": _fmt_vec(pos)})

        if body.parent is None:
            # 根躯干挂载 6-DoF 浮动基座 `<freejoint>`（占 `qpos[0:7]` 与 `qvel[0:6]`）及 IMU 传感器基准点 `site="imu"`。
            ET.SubElement(body_el, "freejoint", {"name": "root_freejoint"})
            ET.SubElement(body_el, "site", {"name": "imu", "pos": "0 0 0", "size": "0.006"})

        # 若该刚体由某个旋转关节驱动，在此刚体坐标系原点声明 `<joint>`（旋转轴、限位、阻尼与转子惯量）。
        joint = joint_by_body.get(body.name)
        if joint is not None:
            ET.SubElement(
                body_el,
                "joint",
                {
                    "name": joint.name,
                    "type": "hinge",
                    "axis": _fmt_vec(joint.axis),
                    "range": f"{joint.lower_rad:.5g} {joint.upper_rad:.5g}",
                    "damping": f"{joint.damping:.5g}",
                    "armature": f"{joint.armature:.5g}",
                },
            )

        # 写入视觉层 `<geom class="visual">`：存在外部视觉 STL 时引用网格，否则用规格书基础图元占位。
        mapping = meshes.get(body.name)
        if mapping and mapping.visual_mesh:
            ET.SubElement(
                body_el,
                "geom",
                {
                    "name": f"{body.name}_visual",
                    "class": "visual",
                    "type": "mesh",
                    "mesh": f"{body.name}_visual_mesh",
                    "rgba": _fmt_vec(body.rgba),
                },
            )
        else:
            ET.SubElement(
                body_el,
                "geom",
                {
                    "name": f"{body.name}_visual",
                    "class": "visual",
                    "type": body.geom_type,
                    "size": _fmt_vec(body.geom_size),
                    "pos": _fmt_vec(body.geom_pos),
                    "rgba": _fmt_vec(body.rgba),
                },
            )

        # 写入碰撞层 `<geom class="collision">` 并挂上该刚体的真实物理质量 `mass_kg`。
        if mapping and mapping.collision_mesh:
            ET.SubElement(
                body_el,
                "geom",
                {
                    "name": f"{body.name}_collision",
                    "class": "collision",
                    "type": "mesh",
                    "mesh": f"{body.name}_collision_mesh",
                    "mass": f"{body.mass_kg:.5g}",
                },
            )
        else:
            ET.SubElement(
                body_el,
                "geom",
                {
                    "name": f"{body.name}_collision",
                    "class": "collision",
                    "type": body.geom_type,
                    "size": _fmt_vec(body.geom_size),
                    "pos": _fmt_vec(body.geom_pos),
                    "mass": f"{body.mass_kg:.5g}",
                    "rgba": _fmt_vec(body.rgba),
                },
            )

        # 为左右脚底额外挂接扁平薄盒 `<site>`，供下方 `<touch>` 压力传感器实时检测双脚触地状态。
        if body.name in {"left_foot", "right_foot"}:
            ET.SubElement(
                body_el,
                "site",
                {
                    "name": f"{body.name}_site",
                    "pos": "0.012 0 -0.014",
                    "size": "0.036 0.022 0.004",
                    "type": "box",
                    "rgba": "0.1 0.8 0.9 0.25",
                },
            )

        # 深度优先递归挂载该刚体下属的全部子刚体。
        for child in children_by_parent.get(body.name, []):
            _append_body(body_el, child)

    # 从全部根刚体（`parent is None`，即 `trunk`）启动递归生成整棵刚体树。
    for root_body in children_by_parent.get(None, []):
        _append_body(worldbody, root_body)

    # 【分区】四、位置伺服执行器 `<actuator>`（严格按 `robot.joints` 的 0..14 顺序输出，确保 `data.ctrl` 与策略动作 1:1 对齐）
    actuator_el = ET.SubElement(root, "actuator")
    for joint in robot.joints:
        ET.SubElement(
            actuator_el,
            "position",
            {
                "name": f"act_{joint.name}",
                "joint": joint.name,
                "kp": f"{joint.kp:.5g}",
                "kv": f"{joint.kd:.5g}",
                "ctrlrange": f"{joint.lower_rad:.5g} {joint.upper_rad:.5g}",
                "forcerange": f"{-joint.effort_nm:.5g} {joint.effort_nm:.5g}",
            },
        )

    # 【分区】五、机载传感器 `<sensor>`（躯干 IMU 四项 + 双脚触地压力两项）
    sensor_el = ET.SubElement(root, "sensor")
    ET.SubElement(sensor_el, "gyro", {"name": "imu_gyro", "site": "imu"})
    ET.SubElement(sensor_el, "accelerometer", {"name": "imu_acc", "site": "imu"})
    ET.SubElement(sensor_el, "framequat", {"name": "imu_quat", "objtype": "site", "objname": "imu"})
    ET.SubElement(sensor_el, "velocimeter", {"name": "imu_linvel", "site": "imu"})
    ET.SubElement(sensor_el, "touch", {"name": "left_foot_touch", "site": "left_foot_site"})
    ET.SubElement(sensor_el, "touch", {"name": "right_foot_touch", "site": "right_foot_site"})

    # 【分区】六、屈膝站立复位关键帧 `<keyframe name="home">`
    # 供 MuJoCo `mj_resetDataKeyframe(model, data, 0)` 一键复位：
    # `home_qpos` 共 22 维 = 躯干位置 `(0, 0, standing_height_m)` + 单位四元数 `(1, 0, 0, 0)` + 15 个默认关节角；
    # `ctrl` 共 15 维 = 与默认关节角对齐的初始位置伺服目标，避免复位首步产生大扭矩冲击。
    keyframe_el = ET.SubElement(root, "keyframe")
    home_qpos = [
        0.0,
        0.0,
        robot.standing_height_m,
        1.0,
        0.0,
        0.0,
        0.0,
        *robot.default_joint_positions,
    ]
    ET.SubElement(
        keyframe_el,
        "key",
        {
            "name": "home",
            "qpos": _fmt_vec(home_qpos),
            "ctrl": _fmt_vec(list(robot.default_joint_positions)),
        },
    )

    # 返回两空格缩进格式化后的完整 UTF-8 XML 文本。
    return _pretty_xml(root)


def build_scene_mjcf_xml(
    # 要通过 `<include>` 引入的同目录机器人本体 MJCF 文件名，默认 `"duck.xml"`。
    robot_xml_filename: str = "duck.xml",
) -> str:
    """【作用与原理】构建带深青黑天空盒、棋盘格地面、顶光与侧视跟踪相机的 MuJoCo 仿真场景 `scene.xml`。"""
    # 场景根节点 `<mujoco model="microduck_flat_scene">`，首行通过 `<include>` 组合机器人本体。
    root = ET.Element("mujoco", {"model": "microduck_flat_scene"})
    ET.SubElement(root, "include", {"file": robot_xml_filename})

    # 配置预览窗口默认头灯、深青雾效与默认观察视角（方位角 140°、俯角 -20°）。
    visual = ET.SubElement(root, "visual")
    ET.SubElement(visual, "headlight", {"diffuse": "0.65 0.65 0.65", "ambient": "0.35 0.35 0.35"})
    ET.SubElement(visual, "rgba", {"haze": "0.08 0.14 0.17 1"})
    ET.SubElement(visual, "global", {"azimuth": "140", "elevation": "-20"})

    # 配置与全站黑·青·橙视觉呼应的渐变天空盒纹理与带橙色网格线的深灰青棋盘格地面材质。
    asset = ET.SubElement(root, "asset")
    ET.SubElement(
        asset,
        "texture",
        {
            "type": "skybox",
            "builtin": "gradient",
            "rgb1": "0.07 0.22 0.27",
            "rgb2": "0.04 0.07 0.09",
            "width": "512",
            "height": "3072",
        },
    )
    ET.SubElement(
        asset,
        "texture",
        {
            "type": "2d",
            "name": "groundplane",
            "builtin": "checker",
            "mark": "edge",
            "rgb1": "0.14 0.20 0.24",
            "rgb2": "0.10 0.15 0.18",
            "markrgb": "0.85 0.48 0.20",
            "width": "300",
            "height": "300",
        },
    )
    ET.SubElement(
        asset,
        "material",
        {
            "name": "groundplane",
            "texture": "groundplane",
            "texuniform": "true",
            "texrepeat": "5 5",
            "reflectance": "0.15",
        },
    )

    # 场景世界物体：竖直向下的平行顶光、无限大高摩擦平面地面 `floor`（`size="0 0 0.05"`）以及侧前方跟踪相机 `track_side`。
    worldbody = ET.SubElement(root, "worldbody")
    ET.SubElement(worldbody, "light", {"pos": "0 0 2.2", "dir": "0 0 -1", "directional": "true"})
    ET.SubElement(
        worldbody,
        "geom",
        {
            "name": "floor",
            "size": "0 0 0.05",
            "type": "plane",
            "material": "groundplane",
            "friction": "1.0 0.005 0.0001",
        },
    )
    ET.SubElement(
        worldbody,
        "camera",
        {
            "name": "track_side",
            "pos": "0.55 -0.60 0.34",
            "xyaxes": "0.74 0.67 0 -0.18 0.20 0.96",
        },
    )
    return _pretty_xml(root)


def write_microduck_mjcf_bundle(
    # MJCF 目标输出目录（如 `py_algo_duckrl/assets/microduck`），不存在时自动创建。
    output_dir: Path,
    *,
    # 可选机器人规格对象，留空使用 `build_default_microduck_spec()`。
    spec: MicroDuckSpec | None = None,
    # 可选外部视觉/碰撞 STL 网格映射表，留空输出基础几何占位模型。
    mesh_map: dict[str, MeshMapping] | None = None,
) -> tuple[Path, Path]:
    """【作用与原理】将编译好的 `duck.xml` 与 `scene.xml` 成对写入 `output_dir` 并返回二者的文件路径元组。"""
    # 确保目标目录树存在。
    output_dir.mkdir(parents=True, exist_ok=True)
    duck_path = output_dir / "duck.xml"
    scene_path = output_dir / "scene.xml"
    # 依次写出本体 XML 与引入本体的场景 XML。
    duck_path.write_text(build_microduck_mjcf_xml(spec, mesh_map=mesh_map), encoding="utf-8")
    scene_path.write_text(build_scene_mjcf_xml(duck_path.name), encoding="utf-8")
    return duck_path, scene_path


def _pretty_xml(
    # 待格式化的 `ElementTree` 根元素节点（来自 `build_microduck_mjcf_xml` 或 `build_scene_mjcf_xml`）。
    element: ET.Element,
) -> str:
    """将紧凑的 `ElementTree` 节点树转为带 `<?xml version="1.0" encoding="utf-8"?>` 头与两空格缩进的 UTF-8 文本。"""
    raw = ET.tostring(element, encoding="utf-8")
    parsed = minidom.parseString(raw)
    return parsed.toprettyxml(indent="  ", encoding="utf-8").decode("utf-8")
