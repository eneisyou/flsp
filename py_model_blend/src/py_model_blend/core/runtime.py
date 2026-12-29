# ==============================================================================
# 【文件定位】Blender 无头运行时与 Metal Cycles 底座（py_model_blend/src/py_model_blend/core/runtime.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `core` 共享运行时底座（供 `avatar/` 与 `microduck/` 复用）。
# - 【作用与原理】
#   1. 延迟按需导入 `bpy`：避免在模块顶层直接 `import bpy`，确保在未安装 `[blender]` 可选组的
#      GitHub Actions CI 或 Google Colab 环境中，导入 `py_model_blend` 跑纯 Python 单元测试不报错；
#   2. 显式开启 Apple Silicon Metal GPU Cycles 光追：无头 `bpy` 默认回落 CPU 渲染，本模块自动启用
#      `METAL` 设备并打开自适应采样与降噪；在无 Metal 设备的机器上安全回落 CPU；
#   3. 提供空场景重置、面向目标点的面积灯创建与相机对准三大通用 3D 场景原语。
# - 【调用链路】
#   * `import_bpy`：被 `cli.py`、`avatar/pipeline.py`、`microduck/pipeline.py` 调用；
#   * `reset_clean_scene`：被 `avatar/pipeline.py`、`microduck/pipeline.py` 调用；
#   * `configure_cycles_renderer` / `point_camera_at`：被 `avatar/pipeline.py` 调用；
#   * `add_area_light`：被 `avatar/studio.py` 调用搭建黑·青·橙三点光棚。
# - 【避坑提醒】
#   无头 macOS 脚本进程中没有桌面图形窗口上下文，使用 EEVEE 引擎容易渲染出全黑帧或报上下文错误；
#   因此全仓统一采用 Cycles + Metal GPU（无 GPU 时自动回退 Cycles CPU）。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入标准日志模块，使用 `flsp_py.blend.core` 子记录器自动继承 `logging_config.py` 的格式与 `trace_id`。
import logging

# 引入 `math.pi`，在相机与目标重合的极端退化位置提供安全默认朝向角。
import math

# 引入 `Any` 标注无静态类型存根的 `bpy` 动态运行时对象。
from typing import Any

# 获取隶属于 `flsp_py` 命名空间下的核心运行时日志记录器。
logger = logging.getLogger("flsp_py.blend.core")


def import_bpy() -> Any:
    """【作用与原理】按需导入 PyPI `bpy` 模块；未安装 `[blender]` 可选依赖时抛出带安装命令的中文指引。"""
    try:
        # 延迟在函数内部导入，保证仅使用 MJCF 生成或相机轨迹计算的轻量环境无需安装 `bpy`。
        import bpy  # type: ignore[import-not-found]
    except ImportError as exc:
        # 使用 `raise ... from exc` 保留原始 `ImportError` 堆栈，同时向开发者给出精确修复命令。
        raise RuntimeError(
            "当前环境未安装 Blender Python 模块 `bpy`。\n"
            "请确认根目录 Python 版本为 3.13，并执行：\n"
            "  uv sync --all-packages --extra blender"
        ) from exc
    # 返回已成功加载的 `bpy` 顶层模块对象。
    return bpy


def reset_clean_scene(
    # 由 `import_bpy()` 返回的 Blender `bpy` 运行时模块对象。
    bpy: Any,
) -> Any:
    """【作用与原理】重置为完全空白的 Blender 场景（移除默认立方体、默认相机与默认点光源），返回新场景对象。"""
    # 加载出厂空场景配置（`use_empty=True`），防止上一轮管线残留的对象或材质污染本次渲染/导出。
    bpy.ops.wm.read_factory_settings(use_empty=True)
    # 返回当前激活的空白 `Scene` 对象供调用方继续挂载灯光、相机和网格。
    return bpy.context.scene


def configure_cycles_renderer(
    # 由 `import_bpy()` 返回的 Blender `bpy` 运行时模块对象。
    bpy: Any,
    *,
    # 输出画面的目标分辨率 `(width, height)`（像素），来自 `AvatarPipelineConfig.resolution`，默认 `(720, 720)`。
    resolution: tuple[int, int] = (720, 720),
    # Cycles 每像素路径追踪最大采样数，来自 `AvatarPipelineConfig.samples`，默认 `32`。
    samples: int = 32,
    # 是否启用透明背景（Alpha 通道输出），默认 `True` 以便序列帧叠加在 Flutter 渐变背景之上。
    transparent_bg: bool = True,
    # 是否在 Apple Silicon macOS 上优先启用 Metal GPU 计算后端，来自 `AvatarPipelineConfig.prefer_metal`。
    prefer_metal: bool = True,
) -> str:
    """【作用与原理】配置 Cycles 光追渲染器、透明通道、色彩管理并尝试激活 macOS Metal GPU，返回最终设备描述。"""
    # 取得当前活跃场景对象。
    scene = bpy.context.scene
    # 指定使用基于物理的路径追踪引擎 `CYCLES`（支持无头进程稳定渲染）。
    scene.render.engine = "CYCLES"
    # 配置输出画幅宽、高以及 100% 原始缩放比例。
    scene.render.resolution_x = resolution[0]
    scene.render.resolution_y = resolution[1]
    scene.render.resolution_percentage = 100
    # 控制胶片背景是否透明，开启后无物体处 Alpha 为 0，便于前端自由替换背景渐变。
    scene.render.film_transparent = transparent_bg
    # 先以无损 PNG 写出中间帧，后续再由 Pillow 批量高压缩转为 `.webp`。
    scene.render.image_settings.file_format = "PNG"
    # 透明背景必须保存带 Alpha 通道的 `RGBA`，否则保存 `RGB`。
    scene.render.image_settings.color_mode = "RGBA" if transparent_bg else "RGB"

    # 配置采样数、自适应早停采样（暗部/平滑区提前收敛省时）与内置降噪（OpenImageDenoise）。
    scene.cycles.samples = samples
    scene.cycles.use_adaptive_sampling = True
    scene.cycles.use_denoising = True

    # 记录实际生效的计算后端名称，默认回退为 `"CPU"`。
    active_backend = "CPU"
    if prefer_metal:
        try:
            # 读取 Cycles 插件偏好设置并切至 macOS 专属 `METAL` 后端，刷新当前可用计算设备列表。
            prefs = bpy.context.preferences.addons["cycles"].preferences
            prefs.compute_device_type = "METAL"
            prefs.refresh_devices()
            gpu_enabled = False
            # 遍历所有枚举出的设备：只勾选类型为 `METAL` 且名称含 `GPU` 或 `APPLE` 的 GPU 设备（关闭 CPU 混算以防拖慢）。
            for device in prefs.devices:
                is_gpu = device.type == "METAL" and (
                    "GPU" in device.name.upper() or "APPLE" in device.name.upper()
                )
                device.use = is_gpu
                if is_gpu:
                    gpu_enabled = True
                    active_backend = f"METAL:{device.name}"
            # 只要成功勾选至少一块 Metal GPU，就把场景计算模式切到 `"GPU"`，否则安全保持 `"CPU"`。
            scene.cycles.device = "GPU" if gpu_enabled else "CPU"
        except Exception as err:
            # 捕获无 Metal 驱动（如 Linux 容器或旧硬件）引发的异常，打告警并优雅降级至 CPU 渲染。
            logger.warning("未能激活 Metal GPU，已自动回落为 Cycles CPU 渲染：%s", err)
            scene.cycles.device = "CPU"
    else:
        # 调用方显式关闭 Metal 优先时强制使用 CPU 渲染。
        scene.cycles.device = "CPU"

    # 优先选用现代电影色调映射 `"AgX"`（高光不过曝、青橙过渡更自然），若当前版本不支持则退回 `"Filmic"`。
    scene.view_settings.view_transform = (
        "AgX" if "AgX" in _enum_ids(scene.view_settings, "view_transform") else "Filmic"
    )
    # 保持标准零曝光偏移，由三点光棚的能量值精确控制明暗层次。
    scene.view_settings.exposure = 0.0
    logger.info(
        "Cycles 渲染器就绪：device=%s, resolution=%s, samples=%d",
        active_backend,
        resolution,
        samples,
    )
    # 返回实际启用的计算后端字符串（如 `"METAL:Apple M3 Max"` 或 `"CPU"`）供调用方记录。
    return active_backend


def _enum_ids(
    # 待查询的 Blender RNA 对象（例如 `scene.view_settings`），来自 `configure_cycles_renderer`。
    rna_obj: Any,
    # RNA 对象上枚举属性的名称字符串（例如 `"view_transform"`）。
    prop_name: str,
) -> set[str]:
    """【作用与原理】安全读取 Blender RNA 枚举属性的全部合法标识符集合，用于兼容不同 Blender 5.x 子版本。"""
    try:
        # 通过 `bl_rna.properties[prop_name].enum_items` 提取全部枚举项的 `identifier` 字符串集合。
        return {item.identifier for item in rna_obj.bl_rna.properties[prop_name].enum_items}
    except Exception:
        # 查询失败时返回空集合，触发调用方安全回落分支而不中断渲染流程。
        return set()


def add_area_light(
    # 由 `import_bpy()` 返回的 Blender `bpy` 运行时模块对象。
    bpy: Any,
    *,
    # 灯光数据块与场景对象名称（如 `"KeyLight_OceanCyan"`），来自 `avatar/studio.py`。
    name: str,
    # 面积灯在世界坐标系中的安装位置 `(x, y, z)`（米）。
    location: tuple[float, float, float],
    # 面积灯要瞄准照射的目标点 `(x, y, z)`（米）。
    target: tuple[float, float, float],
    # 光源发光功率（瓦特），控制受光面亮度与高光强度。
    energy: float,
    # 光源线性 RGB 颜色三元组（每通道 `0.0 ~ 1.0`）。
    color: tuple[float, float, float],
    # 方形面光源柔光箱边长（米），尺寸越大阴影边缘越柔和。
    size: float,
) -> Any:
    """【作用与原理】创建面光源（柔光箱）并自动计算旋转欧拉角，使其局部照射轴 `-Z` 精准对准 `target`。"""
    # `mathutils` 随 `bpy` 一起提供，延迟到函数内部导入避免在无 Blender 环境下触发导入错误。
    from mathutils import Vector  # type: ignore[import-not-found]

    # 创建面光源（`AREA`）数据块并设置功率、色温 RGB 与柔光箱尺寸。
    light_data = bpy.data.lights.new(name=name, type="AREA")
    light_data.energy = energy
    light_data.color = color
    light_data.size = size
    # 创建承载灯光数据的场景对象，链接到当前主集合并移动到指定空间位置。
    light_obj = bpy.data.objects.new(name=name, object_data=light_data)
    bpy.context.collection.objects.link(light_obj)
    light_obj.location = location

    # 计算从光源指向目标点的方向向量，通过 `to_track_quat("-Z", "Y")` 让灯光局部 `-Z` 照射方向对准目标且 `Y` 朝上。
    direction = Vector(target) - Vector(location)
    light_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    # 返回已放入场景并对准完毕的灯光对象。
    return light_obj


def point_camera_at(
    # 待定位并调整朝向的 Blender 相机场景对象，来自 `avatar/pipeline.py` 创建的 `NarrativeCamera`。
    camera_obj: Any,
    # 相机在世界坐标系中的目标位置 `(x, y, z)`（米），来自 `CameraPose.location`。
    location: tuple[float, float, float],
    # 相机注视中心点 `(x, y, z)`（米），来自 `CameraPose.target`。
    target: tuple[float, float, float],
    # 相机等效焦距（毫米，决定视野宽窄与景深透视），来自 `CameraPose.lens_mm`，默认 `50.0`。
    lens_mm: float = 50.0,
) -> None:
    """【作用与原理】将 Blender 相机移至 `location`、设置焦距并使其局部视线轴 `-Z` 精确盯住 `target`。"""
    # 延迟导入随 `bpy` 提供的三维向量类 `Vector`。
    from mathutils import Vector  # type: ignore[import-not-found]

    # 更新相机空间位置与镜头焦距参数。
    camera_obj.location = location
    camera_obj.data.lens = lens_mm
    # 计算视线向量；若相机位置与目标几乎重合（长度 `< 1e-6`），退回水平前视姿态防止奇异四元数。
    direction = Vector(target) - Vector(location)
    if direction.length < 1e-6:
        camera_obj.rotation_euler = (math.pi / 2.0, 0.0, 0.0)
    else:
        # Blender 相机默认沿局部 `-Z` 看向前方、局部 `+Y` 朝画面上方，用 `to_track_quat("-Z", "Y")` 保证地平线水平不歪斜。
        camera_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
