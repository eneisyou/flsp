# ==============================================================================
# 【文件定位】Blender 无头运行时与 Metal Cycles 底座（py_model_blend/src/py_model_blend/core/runtime.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `core` 共享运行时底座（被 `avatar/` 与 `microduck/` 共同复用）。
# - 【作用与原理】
#   1. 延迟导入 `bpy`：保证在未安装 `[blender]` extra 的 Google Colab / GitHub CI 环境中，
#      仍可安全导入纯 Python 模块（如 `microduck.mjcf` 与 `avatar.studio`）；
#   2. **显式开启 Apple Silicon Metal GPU Cycles 渲染**：无头 `bpy` 默认回落 CPU，
#      本模块自动启用 `METAL` Apple GPU 并开启 OpenImageDenoise 降噪；无 GPU 环境自动回退 CPU；
#   3. 提供清空场景、灯光定位与相机盯点等通用 3D 场景基础工具。
# - 【避坑提醒】
#   无头 macOS 环境下切勿使用 EEVEE 引擎（依赖图形窗口上下文，容易黑帧）；统一用 Cycles + Metal GPU。
# ==============================================================================

from __future__ import annotations

import logging
import math
from typing import Any

logger = logging.getLogger("flsp_py.blend.core")


def import_bpy() -> Any:
    """【作用与原理】按需导入 PyPI `bpy` 模块；未安装时抛出带一键安装命令的中文指引。"""
    try:
        import bpy  # type: ignore[import-not-found]
    except ImportError as exc:
        raise RuntimeError(
            "当前环境未安装 Blender Python 模块 `bpy`。\n"
            "请确认根目录 Python 版本为 3.13，并执行：\n"
            "  uv sync --all-packages --extra blender"
        ) from exc
    return bpy


def reset_clean_scene(bpy: Any) -> Any:
    """【作用与原理】清空 Blender 默认启动场景（立方体/相机/灯光），返回干净的场景对象。"""
    bpy.ops.wm.read_factory_settings(use_empty=True)
    return bpy.context.scene


def configure_cycles_renderer(
    bpy: Any,
    *,
    resolution: tuple[int, int] = (720, 720),
    samples: int = 32,
    transparent_bg: bool = True,
    prefer_metal: bool = True,
) -> str:
    """【作用与原理】配置 Cycles 光追渲染器并尝试激活 macOS Metal GPU，返回最终生效的计算设备描述。"""
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.render.resolution_x = resolution[0]
    scene.render.resolution_y = resolution[1]
    scene.render.resolution_percentage = 100
    scene.render.film_transparent = transparent_bg
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA" if transparent_bg else "RGB"

    scene.cycles.samples = samples
    scene.cycles.use_adaptive_sampling = True
    scene.cycles.use_denoising = True

    active_backend = "CPU"
    if prefer_metal:
        try:
            prefs = bpy.context.preferences.addons["cycles"].preferences
            prefs.compute_device_type = "METAL"
            prefs.refresh_devices()
            gpu_enabled = False
            for device in prefs.devices:
                is_gpu = device.type == "METAL" and (
                    "GPU" in device.name.upper() or "APPLE" in device.name.upper()
                )
                device.use = is_gpu
                if is_gpu:
                    gpu_enabled = True
                    active_backend = f"METAL:{device.name}"
            scene.cycles.device = "GPU" if gpu_enabled else "CPU"
        except Exception as err:
            logger.warning("未能激活 Metal GPU，已自动回落为 Cycles CPU 渲染：%s", err)
            scene.cycles.device = "CPU"
    else:
        scene.cycles.device = "CPU"

    scene.view_settings.view_transform = (
        "AgX" if "AgX" in _enum_ids(scene.view_settings, "view_transform") else "Filmic"
    )
    scene.view_settings.exposure = 0.0
    logger.info(
        "Cycles 渲染器就绪：device=%s, resolution=%s, samples=%d",
        active_backend,
        resolution,
        samples,
    )
    return active_backend


def _enum_ids(rna_obj: Any, prop_name: str) -> set[str]:
    """【作用与原理】安全读取 Blender RNA 枚举属性的所有可用选项名，兼容不同 Blender 5.x 子版本。"""
    try:
        return {item.identifier for item in rna_obj.bl_rna.properties[prop_name].enum_items}
    except Exception:
        return set()


def add_area_light(
    bpy: Any,
    *,
    name: str,
    location: tuple[float, float, float],
    target: tuple[float, float, float],
    energy: float,
    color: tuple[float, float, float],
    size: float,
) -> Any:
    """【作用与原理】创建面积灯并自动将其局部 `-Z` 照射方向对准 `target` 目标点。"""
    from mathutils import Vector  # type: ignore[import-not-found]

    light_data = bpy.data.lights.new(name=name, type="AREA")
    light_data.energy = energy
    light_data.color = color
    light_data.size = size
    light_obj = bpy.data.objects.new(name=name, object_data=light_data)
    bpy.context.collection.objects.link(light_obj)
    light_obj.location = location

    direction = Vector(target) - Vector(location)
    light_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    return light_obj


def point_camera_at(
    camera_obj: Any,
    location: tuple[float, float, float],
    target: tuple[float, float, float],
    lens_mm: float = 50.0,
) -> None:
    """【作用与原理】将 Blender 相机定位到 `location` 并精准盯住 `target`，避免视角歪斜。"""
    from mathutils import Vector  # type: ignore[import-not-found]

    camera_obj.location = location
    camera_obj.data.lens = lens_mm
    direction = Vector(target) - Vector(location)
    if direction.length < 1e-6:
        camera_obj.rotation_euler = (math.pi / 2.0, 0.0, 0.0)
    else:
        camera_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
