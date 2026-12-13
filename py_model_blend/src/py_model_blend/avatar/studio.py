# ==============================================================================
# 【文件定位】个人 3D 肖像电影光棚与四阶段叙事相机轨迹（py_model_blend/.../avatar/studio.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `avatar` 个人肖像独立子包 -> 灯光与运镜层。
# - 【作用与原理】
#   1. 严格按 `doc/vision.md` 视觉规范搭建「深邃墨黑 ↔ 深海青蓝 ↔ 暖日落橙」三点电影边缘光棚；
#   2. 纯 Python 计算四阶段单轴滚轮进度（`0.00 → 0.25 → 1.50 → 1.85 → 3.20`）对应的平滑 3D 相机轨迹，
#      与 `fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart` 节奏 1:1 对齐。
# ==============================================================================

from __future__ import annotations

import math
from typing import Any

from pydantic import BaseModel, ConfigDict, Field

from py_model_blend.core.runtime import add_area_light


class CameraPose(BaseModel):
    """【作用与原理】单帧叙事相机位姿（位置、注视点与焦距），纯 Python 数据类便于零 Blender 单测。"""

    model_config = ConfigDict(frozen=True)

    progress: float = Field(..., ge=0.0, le=3.2)
    location: tuple[float, float, float]
    target: tuple[float, float, float]
    lens_mm: float = Field(50.0, gt=10.0)


def compute_narrative_camera_pose(progress: float) -> CameraPose:
    """【作用与原理】将 `doc/vision.md` 单轴滚轮进度 `0.00..3.20` 映射为平滑的四阶段 3D 相机轨迹。

    【数据流向】
    - `0.00 ~ 0.25`（Stage 1 首屏待机）：正前方 55mm 人像中景，人物居中直视访客；
    - `0.25 ~ 1.50`（Stage 2 侧颜特写环绕）：相机推近至 68mm 特写，并绕人物水平环绕 `-55° → +45°`；
    - `1.50 ~ 1.85`（Stage 3 拉远左停靠）：镜头平滑拉远，注视点右移，使人物顺势停靠在画面左侧 28%；
    - `1.85 ~ 3.20`（Stage 4 分屏常驻）：人物稳定停靠左侧 28%，微微呼吸摆动面向右侧杂志专栏。
    """
    p = max(0.0, min(3.2, float(progress)))

    if p <= 0.25:
        t = p / 0.25
        angle = 0.08 * math.sin(t * math.pi)
        radius = 2.05 - 0.10 * t
        target = (0.0, 0.0, 0.56)
        lens = 55.0
    elif p <= 1.50:
        t = (p - 0.25) / 1.25
        angle = -0.95 + 1.75 * t
        radius = 1.55 + 0.12 * math.sin(t * math.pi)
        target = (-0.08 * math.sin(t * math.pi), 0.0, 0.62)
        lens = 68.0
    elif p <= 1.85:
        t = (p - 1.50) / 0.35
        smooth = t * t * (3.0 - 2.0 * t)
        angle = 0.80 * (1.0 - smooth) - 0.28 * smooth
        radius = 1.55 + 0.70 * smooth
        target = (0.34 * smooth, 0.0, 0.62 - 0.06 * smooth)
        lens = 68.0 - 16.0 * smooth
    else:
        t = (p - 1.85) / 1.35
        angle = -0.28 + 0.12 * math.sin(t * math.pi)
        radius = 2.25
        target = (0.34, 0.0, 0.56)
        lens = 52.0

    cam_x = radius * math.sin(angle)
    cam_y = -radius * math.cos(angle)
    cam_z = target[2] + 0.06
    return CameraPose(
        progress=p,
        location=(round(cam_x, 5), round(cam_y, 5), round(cam_z, 5)),
        target=(round(target[0], 5), round(target[1], 5), round(target[2], 5)),
        lens_mm=round(lens, 2),
    )


def setup_cinematic_teal_orange_studio(bpy: Any) -> None:
    """【作用与原理】搭建符合 `doc/vision.md` 视觉蓝图的黑·青·橙三点电影边缘光棚。

    【视觉对应】
    - 环境底色：深邃墨黑 `#0A1115`；
    - 左侧主光（Key Light）：深海青蓝 `#1E7A82` 柔光箱；
    - 右后轮廓光（Rim Light）：暖日落橙 `#F59E0B` 强光斑；
    - 正面补光（Fill Light）：柔和暖白 `#F6F4EF`。
    """
    scene = bpy.context.scene

    # 深邃墨黑环境光（Blender 5.x 起默认已启用节点树，仅在为空时回退开启以兼容旧版）
    world = bpy.data.worlds.new("FlspObsidianWorld")
    scene.world = world
    if world.node_tree is None:
        world.use_nodes = True
    bg_node = world.node_tree.nodes.get("Background")
    if bg_node is not None:
        bg_node.inputs[0].default_value = (0.008, 0.016, 0.022, 1.0)
        bg_node.inputs[1].default_value = 0.35

    add_area_light(
        bpy,
        name="KeyLight_OceanCyan",
        location=(-2.2, -1.8, 1.9),
        target=(0.0, 0.0, 0.45),
        energy=160.0,
        color=(0.12, 0.68, 0.74),
        size=1.4,
    )
    add_area_light(
        bpy,
        name="RimLight_SunsetOrange",
        location=(2.1, 1.5, 2.1),
        target=(0.0, 0.0, 0.50),
        energy=220.0,
        color=(0.98, 0.52, 0.14),
        size=1.0,
    )
    add_area_light(
        bpy,
        name="FillLight_WarmWhite",
        location=(0.5, -2.6, 1.0),
        target=(0.0, 0.0, 0.40),
        energy=45.0,
        color=(0.96, 0.94, 0.90),
        size=2.0,
    )
