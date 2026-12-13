# ==============================================================================
# 【文件定位】个人 3D 肖像精修与 Flutter 序列帧渲染流水线（py_model_blend/.../avatar/pipeline.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `avatar` 个人肖像独立子包 -> 自动化精修与渲染编排层。
# - 【作用与原理】
#   1. **导入与精修**：读取照片生成的粗糙 `.glb`（当前未就绪时自动启用「占位胸像模式」跑通全链路），
#      统一缩放到标准胸像高度（~0.85m）、底部归零居中、应用 Decimate 减面与平滑着色；
#   2. **电影光棚布光**：复用 `setup_cinematic_teal_orange_studio` 构建黑·青·橙边缘光；
#   3. **四阶段相机轨迹渲染**：沿 `compute_narrative_camera_pose(progress)` 批量渲染 PNG 并由 Pillow
#      压缩为 `.webp` 序列帧（`frame_000.webp` ~ `frame_095.webp`），同时导出轻量 `.glb` 与 `.blend`。
# - 【高频命令速查】
#   # 占位胸像快速预览（8 帧低采样）
#   uv run py-model-blend avatar --frames 8 --size 360 --samples 8
#   # 真实个人模型就位后一键精修并渲染 96 帧正式序列帧
#   uv run py-model-blend avatar --input-glb py_model_blend/assets/raw/avatar/self.glb --frames 96 --samples 32
# - 【调用链路】
#   * 下游消费：`fl_pkg_widget/lib/src/stage/avatar_stage.dart` (`FrameSequenceAvatarStage`)
# ==============================================================================

from __future__ import annotations

import logging
from pathlib import Path
from typing import Any

from PIL import Image
from pydantic import BaseModel, ConfigDict, Field

from py_lib_common import AssetArtifact, AvatarExportManifest, resolve_workspace_paths
from py_model_blend.avatar.studio import (
    compute_narrative_camera_pose,
    setup_cinematic_teal_orange_studio,
)
from py_model_blend.core.runtime import (
    configure_cycles_renderer,
    import_bpy,
    point_camera_at,
    reset_clean_scene,
)

logger = logging.getLogger("flsp_py.blend.avatar")


class AvatarPipelineConfig(BaseModel):
    """【作用与原理】个人 3D 肖像精修与批量渲染的可调参数集合。"""

    model_config = ConfigDict(frozen=True)

    input_glb: Path | None = Field(
        default=None,
        description="图生 3D 网站导出的粗糙 .glb 路径；留空或文件不存在时自动切换为内置占位胸像模式",
    )
    output_dir: Path | None = Field(
        default=None,
        description="导出目录；留空时默认写入 py_model_blend/assets/exported/avatar",
    )
    frame_count: int = Field(
        default=96, ge=1, le=240, description="导出 .webp 序列帧数（vision.md 推荐 90~120）"
    )
    resolution: tuple[int, int] = Field(default=(720, 720), description="输出画面分辨率 (宽, 高)")
    samples: int = Field(
        default=32, ge=4, le=256, description="Cycles 采样数（预览 8~16，正式 32~64）"
    )
    decimate_ratio: float = Field(
        default=0.35,
        gt=0.05,
        le=1.0,
        description="导入粗糙高模后的减面比例（例如 0.35 表示保留 35% 面数，显著压缩 Web .glb 体积）",
    )
    webp_quality: int = Field(
        default=84, ge=40, le=100, description="WebP 压缩质量（80~88 兼顾体积与光影渐变）"
    )
    export_web_glb: bool = Field(
        default=True, description="是否同步导出供 flutter_scene 实时渲染的精简 .glb"
    )
    save_blend_file: bool = Field(
        default=True, description="是否保存 .blend 工程快照供桌面 Blender 复查"
    )
    prefer_metal: bool = Field(
        default=True, description="在 Apple Silicon Mac 上优先开启 Metal GPU 加速"
    )


def convert_png_frames_to_webp(
    png_dir: Path,
    webp_dir: Path,
    *,
    quality: int = 84,
) -> list[Path]:
    """【作用与原理】将 Blender 渲染出的 PNG 序列批量转为轻量 `.webp`（带透明通道），供 Flutter 加载。"""
    webp_dir.mkdir(parents=True, exist_ok=True)
    exported: list[Path] = []
    for png_path in sorted(png_dir.glob("*.png")):
        target_path = webp_dir / f"{png_path.stem}.webp"
        with Image.open(png_path) as img:
            img.save(target_path, format="WEBP", quality=quality, method=6)
        exported.append(target_path)
    return exported


def _build_placeholder_bust(bpy: Any) -> Any:
    """【作用与原理】在真实个人 `.glb` 尚未就位前，生成风格化占位 3D 胸像用于验证光影与序列帧管线。

    【后续替换说明】
    当你的个人 `.glb` 模型放到 `py_model_blend/assets/raw/avatar/self.glb` 并通过 `--input-glb` 传入时，
    本函数不会被调用，流水线会自动切换为 `_import_and_refine_raw_glb()` 精修你的真实模型。
    """
    parent = bpy.data.objects.new("AvatarPlaceholderRoot", None)
    bpy.context.collection.objects.link(parent)

    mat_body = bpy.data.materials.new("AvatarMat_ObsidianCeramic")
    if mat_body.node_tree is None:
        mat_body.use_nodes = True
    bsdf = mat_body.node_tree.nodes.get("Principled BSDF")
    if bsdf is not None:
        bsdf.inputs["Base Color"].default_value = (0.14, 0.22, 0.26, 1.0)
        bsdf.inputs["Roughness"].default_value = 0.32
        bsdf.inputs["Metallic"].default_value = 0.15

    mat_accent = bpy.data.materials.new("AvatarMat_CyanOrangeAccent")
    if mat_accent.node_tree is None:
        mat_accent.use_nodes = True
    bsdf_acc = mat_accent.node_tree.nodes.get("Principled BSDF")
    if bsdf_acc is not None:
        bsdf_acc.inputs["Base Color"].default_value = (0.95, 0.55, 0.16, 1.0)
        bsdf_acc.inputs["Roughness"].default_value = 0.22
        bsdf_acc.inputs["Metallic"].default_value = 0.65

    bpy.ops.mesh.primitive_uv_sphere_add(
        segments=32, ring_count=16, radius=0.28, location=(0.0, 0.0, 0.20)
    )
    shoulders = bpy.context.active_object
    shoulders.name = "PlaceholderShoulders"
    shoulders.scale = (1.15, 0.65, 0.72)
    shoulders.data.materials.append(mat_body)
    shoulders.parent = parent

    bpy.ops.mesh.primitive_cylinder_add(
        vertices=24, radius=0.075, depth=0.14, location=(0.0, 0.0, 0.43)
    )
    neck = bpy.context.active_object
    neck.name = "PlaceholderNeck"
    neck.data.materials.append(mat_body)
    neck.parent = parent

    bpy.ops.mesh.primitive_uv_sphere_add(
        segments=32, ring_count=20, radius=0.15, location=(0.0, 0.0, 0.62)
    )
    head = bpy.context.active_object
    head.name = "PlaceholderHead"
    head.scale = (0.92, 1.0, 1.12)
    head.data.materials.append(mat_body)
    head.parent = parent

    bpy.ops.mesh.primitive_cube_add(size=0.18, location=(0.0, -0.12, 0.64))
    visor = bpy.context.active_object
    visor.name = "PlaceholderVisor"
    visor.scale = (1.05, 0.30, 0.28)
    visor.data.materials.append(mat_accent)
    visor.parent = parent

    return parent


def _import_and_refine_raw_glb(bpy: Any, glb_path: Path, decimate_ratio: float) -> Any:
    """【作用与原理】导入图生 3D 网站的粗糙 `.glb` 并执行工程化自动精修（减面 + 居中归一化）。"""
    from mathutils import Vector  # type: ignore[import-not-found]

    before = set(bpy.data.objects)
    bpy.ops.import_scene.gltf(filepath=str(glb_path))
    imported = [obj for obj in bpy.data.objects if obj not in before]
    mesh_objs = [obj for obj in imported if obj.type == "MESH"]
    if not mesh_objs:
        raise ValueError(f"导入的 GLB 文件未包含任何 Mesh 对象：{glb_path}")

    root = bpy.data.objects.new("AvatarImportedRoot", None)
    bpy.context.collection.objects.link(root)
    for obj in imported:
        if obj.parent is None:
            obj.parent = root

    for mesh_obj in mesh_objs:
        if decimate_ratio < 0.999 and len(mesh_obj.data.polygons) > 3000:
            mod = mesh_obj.modifiers.new(name="AutoDecimate", type="DECIMATE")
            mod.ratio = decimate_ratio
            bpy.context.view_layer.objects.active = mesh_obj
            bpy.ops.object.modifier_apply(modifier=mod.name)
        for poly in mesh_obj.data.polygons:
            poly.use_smooth = True

    bpy.context.view_layer.update()

    corners: list[Vector] = []
    for mesh_obj in mesh_objs:
        corners.extend(mesh_obj.matrix_world @ Vector(corner) for corner in mesh_obj.bound_box)
    min_v = Vector(
        (min(v.x for v in corners), min(v.y for v in corners), min(v.z for v in corners))
    )
    max_v = Vector(
        (max(v.x for v in corners), max(v.y for v in corners), max(v.z for v in corners))
    )
    height = max(max_v.z - min_v.z, 1e-4)
    scale = 0.85 / height
    center_xy = ((min_v.x + max_v.x) * 0.5, (min_v.y + max_v.y) * 0.5)

    root.scale = (scale, scale, scale)
    root.location = (-center_xy[0] * scale, -center_xy[1] * scale, -min_v.z * scale)
    bpy.context.view_layer.update()
    return root


def run_avatar_pipeline(config: AvatarPipelineConfig) -> AvatarExportManifest:
    """【作用与原理】执行完整的个人 3D 肖像精修、黑青橙打光、WebP 序列帧渲染与清单写出。"""
    bpy = import_bpy()
    paths = resolve_workspace_paths()
    out_dir = (config.output_dir or (paths.blend_exported_dir / "avatar")).resolve()
    png_dir = out_dir / "_tmp_png"
    webp_dir = out_dir / "frames"
    png_dir.mkdir(parents=True, exist_ok=True)
    webp_dir.mkdir(parents=True, exist_ok=True)

    scene = reset_clean_scene(bpy)
    configure_cycles_renderer(
        bpy,
        resolution=config.resolution,
        samples=config.samples,
        transparent_bg=True,
        prefer_metal=config.prefer_metal,
    )
    setup_cinematic_teal_orange_studio(bpy)

    if config.input_glb is not None and config.input_glb.is_file():
        pipeline_mode = "raw_glb"
        logger.info("检测到真实个人模型，开始自动精修：%s", config.input_glb)
        _import_and_refine_raw_glb(bpy, config.input_glb, config.decimate_ratio)
    else:
        pipeline_mode = "placeholder"
        logger.info("未提供真实 .glb，启用内置风格化占位胸像跑通渲染流水线")
        _build_placeholder_bust(bpy)

    cam_data = bpy.data.cameras.new("NarrativeCamera")
    cam_obj = bpy.data.objects.new("NarrativeCamera", cam_data)
    bpy.context.collection.objects.link(cam_obj)
    scene.camera = cam_obj

    frame_total = config.frame_count
    for idx in range(frame_total):
        progress = 0.0 if frame_total == 1 else (3.2 * idx / (frame_total - 1))
        pose = compute_narrative_camera_pose(progress)
        point_camera_at(cam_obj, pose.location, pose.target, pose.lens_mm)
        scene.render.filepath = str(png_dir / f"frame_{idx:03d}.png")
        bpy.ops.render.render(write_still=True)

    webp_files = convert_png_frames_to_webp(png_dir, webp_dir, quality=config.webp_quality)

    exported_files: list[Path] = list(webp_files)
    if config.export_web_glb:
        glb_out = out_dir / "avatar_web.glb"
        bpy.ops.export_scene.gltf(filepath=str(glb_out), export_format="GLB", export_apply=True)
        exported_files.append(glb_out)

    if config.save_blend_file:
        blend_out = out_dir / "avatar_studio.blend"
        bpy.ops.wm.save_as_mainfile(filepath=str(blend_out))
        exported_files.append(blend_out)

    manifest = AvatarExportManifest(
        pipeline_mode=pipeline_mode,
        frame_count=len(webp_files),
        resolution=config.resolution,
        render_engine="CYCLES",
        artifacts=tuple(AssetArtifact.from_file(p, out_dir) for p in exported_files),
    )
    (out_dir / "manifest.json").write_text(manifest.model_dump_json(indent=2), encoding="utf-8")
    return manifest
