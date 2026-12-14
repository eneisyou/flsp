# ==============================================================================
# 【文件定位】个人 3D 肖像电影光棚与四阶段叙事相机轨迹（py_model_blend/src/py_model_blend/avatar/studio.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `avatar` 个人肖像子包 -> 灯光布景与运镜轨迹层。
# - 【作用与原理】
#   1. `compute_narrative_camera_pose(progress)`（纯 Python 零 `bpy` 依赖）：将单轴滚轮进度
#      `0.00 ~ 3.20` 精确划分为四个连续阶段，算出每一帧的 3D 相机空间坐标、注视点与焦距，
#      与前端 `fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart` 的四阶段叙事节奏
#      1:1 严格对齐；
#   2. `setup_cinematic_teal_orange_studio(bpy)`（依赖 `bpy`）：按 `doc/vision.md` 配色搭建
#      「深邃墨黑世界背景 + 左侧深海青蓝主光 + 右后暖日落橙轮廓光 + 正面暖白补光」三点电影光棚。
# - 【调用链路】
#   * `compute_narrative_camera_pose`：被 `py_model_blend/src/py_model_blend/avatar/pipeline.py`
#     在逐帧渲染循环中调用，并由 `py_model_blend/tests/test_avatar.py` 脱离 Blender 单独单测；
#   * `setup_cinematic_teal_orange_studio`：被 `avatar/pipeline.py` 在 `run_avatar_pipeline` 中调用，
#     内部复用 `py_model_blend/src/py_model_blend/core/runtime.py` 的 `add_area_light`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），支持 Python 3.13 现代类型标注。
from __future__ import annotations

# 引入标准库三角函数，用于将相机轨道极角 `angle` 与半径 `radius` 换算为笛卡尔 `(x, y)` 坐标。
import math

# 引入 `Any` 标注无静态类型存根的 Blender `bpy` 运行时模块。
from typing import Any

# 引入 Pydantic v2 不可变模型基类、配置字典与字段约束声明。
from pydantic import BaseModel, ConfigDict, Field

# 引入公共面光源创建工具（定义于 `py_model_blend/src/py_model_blend/core/runtime.py`）。
from py_model_blend.core.runtime import add_area_light


class CameraPose(BaseModel):
    """【作用与原理】单帧叙事相机位姿快照（进度、空间位置、注视目标点与焦距），纯 Python 数据类便于零 `bpy` 单测。"""

    # 锁定实例不可变，确保单帧位姿参数在渲染传参过程中不被篡改。
    model_config = ConfigDict(frozen=True)

    # 归一化钳位后的单轴滚轮叙事进度（范围严格限定 `[0.0, 3.2]`，对应前端 4 阶段总长）。
    progress: float = Field(..., ge=0.0, le=3.2)
    # 相机在 Blender 右手 Z-Up 世界坐标系中的位置 `(cam_x, cam_y, cam_z)`（单位：米）。
    location: tuple[float, float, float]
    # 相机镜头对准的世界坐标系注视点 `(tx, ty, tz)`（单位：米）。
    target: tuple[float, float, float]
    # 相机镜头焦距（毫米，须 `> 10.0`），用于在人像特写与中景广角之间平滑变焦。
    lens_mm: float = Field(50.0, gt=10.0)


def compute_narrative_camera_pose(
    # 前端滚轮叙事进度值（合法区间 `0.00..3.20`；超出范围会被自动钳位）；来自 `avatar/pipeline.py` 帧循环或单测。
    progress: float,
) -> CameraPose:
    """【作用与原理】将 `doc/vision.md` 单轴滚轮进度 `0.00..3.20` 映射为平滑的四阶段 3D 相机轨迹。

    【数据流向与四阶段几何分段】
    - `0.00 ~ 0.25`（Stage 1 首屏待机）：正前方 55 mm 人像中景，人物位于画面正中直视访客；
    - `0.25 ~ 1.50`（Stage 2 侧颜特写环绕）：焦距推至 68 mm，环绕方位角由 `-0.95 rad`（约 `-54.4°`）扫到 `+0.80 rad`（约 `+45.8°`）；
    - `1.50 ~ 1.85`（Stage 3 拉远左停靠）：采用三次 Smoothstep 缓动拉远半径 `1.55 -> 2.25 m`，同时把注视点 `target.x` 右移 `0.0 -> +0.34 m`（注视点右移后，位于原点的人物在画面中顺势停靠在左侧 28%）；
    - `1.85 ~ 3.20`（Stage 4 分屏常驻）：人物稳定停靠左侧 28%，相机以 52 mm 焦距保持 `target.x = 0.34` 并轻微正弦摆动。
    """
    # 将外部传入进度强制钳位至 `[0.0, 3.2]`，避免测试或边界计算越界导致 Pydantic 校验报错。
    p = max(0.0, min(3.2, float(progress)))

    if p <= 0.25:
        # Stage 1（首屏待机 `0.00..0.25`）：将段内进度归一化到 `t in [0, 1]`，做微幅正弦呼吸与轻微推近。
        t = p / 0.25
        angle = 0.08 * math.sin(t * math.pi)
        radius = 2.05 - 0.10 * t
        target = (0.0, 0.0, 0.56)
        lens = 55.0
    elif p <= 1.50:
        # Stage 2（侧颜特写环绕 `0.25..1.50`）：68 mm 较长焦距压缩透视，绕人物前方扇区从左前环绕至右前。
        t = (p - 0.25) / 1.25
        angle = -0.95 + 1.75 * t
        radius = 1.55 + 0.12 * math.sin(t * math.pi)
        target = (-0.08 * math.sin(t * math.pi), 0.0, 0.62)
        lens = 68.0
    elif p <= 1.85:
        # Stage 3（拉远并向左停靠 `1.50..1.85`）：使用 `3t^2 - 2t^3` Smoothstep 曲线实现起止零速度平滑过渡。
        t = (p - 1.50) / 0.35
        smooth = t * t * (3.0 - 2.0 * t)
        angle = 0.80 * (1.0 - smooth) - 0.28 * smooth
        radius = 1.55 + 0.70 * smooth
        target = (0.34 * smooth, 0.0, 0.62 - 0.06 * smooth)
        lens = 68.0 - 16.0 * smooth
    else:
        # Stage 4（右侧杂志长卷伴随常驻 `1.85..3.20`）：锁定注视点右偏 `+0.34 m` 让人物稳居左侧，仅保留柔和微摆。
        t = (p - 1.85) / 1.35
        angle = -0.28 + 0.12 * math.sin(t * math.pi)
        radius = 2.25
        target = (0.34, 0.0, 0.56)
        lens = 52.0

    # 将以 `-Y` 为正前方的极坐标 `(radius, angle)` 转为 Blender 世界笛卡尔坐标，相机高度略高于注视点 `+0.06 m`。
    cam_x = radius * math.sin(angle)
    cam_y = -radius * math.cos(angle)
    cam_z = target[2] + 0.06
    # 四舍五入消除浮点尾差，组装不可变 `CameraPose` 返回给渲染循环或单元测试。
    return CameraPose(
        progress=p,
        location=(round(cam_x, 5), round(cam_y, 5), round(cam_z, 5)),
        target=(round(target[0], 5), round(target[1], 5), round(target[2], 5)),
        lens_mm=round(lens, 2),
    )


def setup_cinematic_teal_orange_studio(
    # 由 `import_bpy()` 返回的 Blender `bpy` 运行时模块对象，来自 `avatar/pipeline.py`。
    bpy: Any,
) -> None:
    """【作用与原理】搭建符合 `doc/vision.md` 视觉规范的黑·青·橙三点电影边缘光棚。

    【灯光布局与色彩对应】
    - 世界环境底色：深邃墨黑（线性 RGB `(0.008, 0.016, 0.022)`，对应 sRGB 暗底 `#0A1115`，低强度 `0.35` 保留阴影反差）；
    - 左侧主光 `KeyLight_OceanCyan`：深海青蓝柔光箱（160 W），塑造人物正面与左侧冷调受光面；
    - 右后轮廓光 `RimLight_SunsetOrange`：暖日落橙强面积灯（220 W），在人物右肩与头部边缘勾勒高光轮廓；
    - 正面补光 `FillLight_WarmWhite`：低功率暖白大柔光箱（45 W），轻柔提亮暗部细节避免死黑。
    """
    # 获取当前渲染场景对象。
    scene = bpy.context.scene

    # 新建专属墨黑世界环境节点树并绑定到场景（Blender 5.x 默认开启节点树，仅在 `None` 时兼容开启 `use_nodes`）。
    world = bpy.data.worlds.new("FlspObsidianWorld")
    scene.world = world
    if world.node_tree is None:
        world.use_nodes = True
    # 定位背景着色器节点，写入低亮度深青黑环境光与 `0.35` 强度。
    bg_node = world.node_tree.nodes.get("Background")
    if bg_node is not None:
        bg_node.inputs[0].default_value = (0.008, 0.016, 0.022, 1.0)
        bg_node.inputs[1].default_value = 0.35

    # 布置左侧深海青蓝主光，从左前上方照射人物胸像中心 `(0, 0, 0.45)`。
    add_area_light(
        bpy,
        name="KeyLight_OceanCyan",
        location=(-2.2, -1.8, 1.9),
        target=(0.0, 0.0, 0.45),
        energy=160.0,
        color=(0.12, 0.68, 0.74),
        size=1.4,
    )
    # 布置右后暖日落橙轮廓光，高能量窄面积灯从右后上方切出清晰边缘高光。
    add_area_light(
        bpy,
        name="RimLight_SunsetOrange",
        location=(2.1, 1.5, 2.1),
        target=(0.0, 0.0, 0.50),
        energy=220.0,
        color=(0.98, 0.52, 0.14),
        size=1.0,
    )
    # 布置正前方低功率大尺寸暖白补光，平滑过渡暗部阴影层次。
    add_area_light(
        bpy,
        name="FillLight_WarmWhite",
        location=(0.5, -2.6, 1.0),
        target=(0.0, 0.0, 0.40),
        energy=45.0,
        color=(0.96, 0.94, 0.90),
        size=2.0,
    )
