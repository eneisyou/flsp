# ==============================================================================
# 【文件定位】MuJoCo MJCF (.xml) 自动生成器（py_model_blend/src/py_model_blend/microduck/mjcf.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `microduck` 机器人独立子包 -> 物理描述文件生成层（零 bpy 依赖）。
# - 【作用与原理】
#   读取 `py_lib_common.MicroDuckSpec`（15-DoF 单一事实来源），自动拼装两份分层 MuJoCo MJCF 文件：
#   1. `duck.xml`：完整机器人本体（刚体层级、15 个 `<joint>`、零质量视觉与真实质量碰撞双层 `<geom>`、
#      严格按 `MICRODUCK_JOINT_NAMES` 排序的 15 个 `<actuator>`、IMU 与脚底 `<sensor>`、`home` 站立关键帧）；
#   2. `scene.xml`：棋盘格地面、照明与预览相机，通过 `<include file="duck.xml"/>` 引入本体。
# - 【调用链路】
#   * 被 `microduck/pipeline.py` 调用，输出至 `py_algo_duckrl/assets/microduck/{duck.xml, scene.xml}`。
# ==============================================================================

from __future__ import annotations

from pathlib import Path
from xml.dom import minidom
from xml.etree import ElementTree as ET

from pydantic import BaseModel, ConfigDict

from py_lib_common import BodySpec, JointSpec, MicroDuckSpec, build_default_microduck_spec


class MeshMapping(BaseModel):
    """【作用与原理】记录某刚体经 Blender 二次加工后导出的视觉网格与凸包碰撞网格相对路径。"""

    model_config = ConfigDict(frozen=True)

    visual_mesh: str | None = None
    collision_mesh: str | None = None


def _fmt_vec(values: tuple[float, ...] | list[float]) -> str:
    return " ".join(f"{v:.5g}" for v in values)


def build_microduck_mjcf_xml(
    spec: MicroDuckSpec | None = None,
    *,
    mesh_map: dict[str, MeshMapping] | None = None,
) -> str:
    """【作用与原理】将 `MicroDuckSpec` 编译为可直接被 `mujoco.MjModel` 加载的 `duck.xml` 文本。"""
    robot = spec or build_default_microduck_spec()
    meshes = mesh_map or {}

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
    # 【分区】一、默认物理类（视觉网格不参与碰撞且零质量，碰撞体使用简化几何/凸包防穿模）
    # 【避坑提醒】
    #   MuJoCo 若未给视觉 `<geom>` 显式写 `mass="0"`，会默认按密度 `1000 kg/m³` 给外观几何体算体积质量，
    #   导致整机质量莫名翻倍！因此 `visual` 默认类必须显式声明 `mass="0"`，只让 `collision` 承担真实质量。
    # ==========================================================================
    default = ET.SubElement(root, "default")
    ET.SubElement(
        default,
        "joint",
        {"type": "hinge", "limited": "true", "damping": "0.02", "armature": "0.001"},
    )
    visual_cls = ET.SubElement(default, "default", {"class": "visual"})
    ET.SubElement(
        visual_cls, "geom", {"contype": "0", "conaffinity": "0", "group": "2", "mass": "0"}
    )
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

    if meshes:
        asset_el = ET.SubElement(root, "asset")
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

    children_by_parent: dict[str | None, list[BodySpec]] = {}
    for body in robot.bodies:
        children_by_parent.setdefault(body.parent, []).append(body)

    joint_by_body: dict[str, JointSpec] = {j.body_name: j for j in robot.joints}
    worldbody = ET.SubElement(root, "worldbody")

    def _append_body(parent_el: ET.Element, body: BodySpec) -> None:
        pos = (0.0, 0.0, robot.standing_height_m) if body.parent is None else body.pos_in_parent
        body_el = ET.SubElement(parent_el, "body", {"name": body.name, "pos": _fmt_vec(pos)})

        if body.parent is None:
            ET.SubElement(body_el, "freejoint", {"name": "root_freejoint"})
            ET.SubElement(body_el, "site", {"name": "imu", "pos": "0 0 0", "size": "0.006"})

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

        for child in children_by_parent.get(body.name, []):
            _append_body(body_el, child)

    for root_body in children_by_parent.get(None, []):
        _append_body(worldbody, root_body)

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

    sensor_el = ET.SubElement(root, "sensor")
    ET.SubElement(sensor_el, "gyro", {"name": "imu_gyro", "site": "imu"})
    ET.SubElement(sensor_el, "accelerometer", {"name": "imu_acc", "site": "imu"})
    ET.SubElement(sensor_el, "framequat", {"name": "imu_quat", "objtype": "site", "objname": "imu"})
    ET.SubElement(sensor_el, "velocimeter", {"name": "imu_linvel", "site": "imu"})
    ET.SubElement(sensor_el, "touch", {"name": "left_foot_touch", "site": "left_foot_site"})
    ET.SubElement(sensor_el, "touch", {"name": "right_foot_touch", "site": "right_foot_site"})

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

    return _pretty_xml(root)


def build_scene_mjcf_xml(robot_xml_filename: str = "duck.xml") -> str:
    """【作用与原理】构建带棋盘格地面、照明与预览相机的仿真场景 `scene.xml`，通过 `<include>` 引用机器人本体。"""
    root = ET.Element("mujoco", {"model": "microduck_flat_scene"})
    ET.SubElement(root, "include", {"file": robot_xml_filename})

    visual = ET.SubElement(root, "visual")
    ET.SubElement(visual, "headlight", {"diffuse": "0.65 0.65 0.65", "ambient": "0.35 0.35 0.35"})
    ET.SubElement(visual, "rgba", {"haze": "0.08 0.14 0.17 1"})
    ET.SubElement(visual, "global", {"azimuth": "140", "elevation": "-20"})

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
    output_dir: Path,
    *,
    spec: MicroDuckSpec | None = None,
    mesh_map: dict[str, MeshMapping] | None = None,
) -> tuple[Path, Path]:
    """【作用与原理】将 `duck.xml` 与 `scene.xml` 写入目标目录并返回两者的文件路径。"""
    output_dir.mkdir(parents=True, exist_ok=True)
    duck_path = output_dir / "duck.xml"
    scene_path = output_dir / "scene.xml"
    duck_path.write_text(build_microduck_mjcf_xml(spec, mesh_map=mesh_map), encoding="utf-8")
    scene_path.write_text(build_scene_mjcf_xml(duck_path.name), encoding="utf-8")
    return duck_path, scene_path


def _pretty_xml(element: ET.Element) -> str:
    raw = ET.tostring(element, encoding="utf-8")
    parsed = minidom.parseString(raw)
    return parsed.toprettyxml(indent="  ", encoding="utf-8").decode("utf-8")
