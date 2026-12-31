# ==============================================================================
# 【文件定位】个人 3D 肖像精修与 React 序列帧渲染流水线（py_model_blend/src/py_model_blend/avatar/pipeline.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `avatar` 个人肖像子包 -> 自动化精修与渲染编排层。
# - 【作用与原理】
#   将“个人 3D 肖像资产生产”完整自动化为五步流水线：
#   1. 清空场景、配置 Cycles 光追（支持透明背景与 Apple Silicon Metal GPU）并搭建黑·青·橙三点光棚；
#   2. 模型装载：若提供了存在的粗糙 `.glb`（`raw_glb` 模式），自动执行减面（`DECIMATE`）、平滑着色、
#      按世界包围盒等比缩放至标准胸像高度 `0.85 m` 并将底部居中归零；否则走 `placeholder` 模式构建
#      内置风格化占位胸像，确保无个人模型时也能跑通完整渲染闭环；
#   3. 沿 `compute_narrative_camera_pose(progress)` 从 `0.0` 到 `3.2` 等间隔采样并渲染 PNG 序列；
#   4. 通过 Pillow 将 PNG 序列批量压缩为保留 Alpha 透明通道的 `.webp` 序列帧（`frame_000.webp` ~）；
#   5. 按配置同步导出精简 `avatar_web.glb` 与桌面复查工程 `avatar_studio.blend`，并计算全部产物
#      SHA-256 写入 `manifest.json`。
# - 【调用链路】
#   * 上游调用方：`py_model_blend/src/py_model_blend/cli.py`（`avatar` 子命令）与
#     `py_model_blend/put/{test_avatar,test_bpy_integration}.py`；
#   * 内部协作方：`py_model_blend/src/py_model_blend/core/runtime.py`、`avatar/studio.py` 与
#     `py_lib_common/src/py_lib_common/{asset_manifest,paths}.py`；
#   * 下游消费方：React `re_lib_ui/src/stage/AvatarStage.jsx` 中的 `FrameSequenceAvatarStage`。
# - 【高频命令速查】
#   # 占位胸像快速预览（8 帧低采样）
#   uv run py-model-blend avatar --frames 8 --size 360 --samples 8
#   # 真实个人模型就位后一键精修并渲染 96 帧正式序列帧
#   uv run py-model-blend avatar --input-glb py_model_blend/assets/raw/avatar/self.glb --frames 96 --samples 32
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入标准日志模块，使用 `flsp_py.blend.avatar` 子记录器承接上下文 `trace_id`。
import logging

# 引入跨平台路径对象 `Path`，统一处理模型输入路径与渲染输出目录。
from pathlib import Path

# 引入 `Any` 标注无静态类型存根的 `bpy` 运行时对象。
from typing import Any

# 引入 Pillow 图像库，负责将 Blender 产出的透明 PNG 帧无损读入并编码为高压缩比 WebP。
from PIL import Image

# 引入 Pydantic v2 不可变模型基类、配置字典与字段约束声明。
from pydantic import BaseModel, ConfigDict, Field

# 引入共享清单契约与工作区路径解析函数（定义于 `py_lib_common/src/py_lib_common/`）。
from py_lib_common import AssetArtifact, AvatarExportManifest, resolve_workspace_paths

# 引入四阶段相机轨迹函数与三点光棚搭建函数（定义于 `py_model_blend/src/py_model_blend/avatar/studio.py`）。
from py_model_blend.avatar.studio import (
    compute_narrative_camera_pose,
    setup_cinematic_teal_orange_studio,
)

# 引入 Blender 运行时底座函数（定义于 `py_model_blend/src/py_model_blend/core/runtime.py`）。
from py_model_blend.core.runtime import (
    configure_cycles_renderer,
    import_bpy,
    point_camera_at,
    reset_clean_scene,
)

# 获取个人肖像子包专属日志记录器。
logger = logging.getLogger("flsp_py.blend.avatar")


class AvatarPipelineConfig(BaseModel):
    """【作用与原理】个人 3D 肖像精修、批量渲染与导出产物的冻结不可变参数配置。"""

    # 锁定配置对象不可变，防止流水线执行过程中意外改动超参。
    model_config = ConfigDict(frozen=True)

    # 可选外部粗糙 `.glb` 输入路径；留空或文件不存在时自动切入内置占位胸像模式。
    input_glb: Path | None = Field(
        default=None,
        description="图生 3D 网站导出的粗糙 .glb 路径；留空或文件不存在时自动切换为内置占位胸像模式",
    )
    # 可选输出根目录；留空时默认写入 `py_model_blend/assets/exported/avatar`。
    output_dir: Path | None = Field(
        default=None,
        description="导出目录；留空时默认写入 py_model_blend/assets/exported/avatar",
    )
    # 导出的 `.webp` 序列帧总张数（范围 `1..240`，默认 `96` 对齐 `doc/vision.md`）。
    frame_count: int = Field(
        default=96, ge=1, le=240, description="导出 .webp 序列帧数（vision.md 推荐 90~120）"
    )
    # 渲染单帧分辨率 `(width, height)`（像素），默认 `720×720`。
    resolution: tuple[int, int] = Field(default=(720, 720), description="输出画面分辨率 (宽, 高)")
    # Cycles 单像素采样数（范围 `4..256`；快速预览用 `8~16`，正式渲染推荐 `32~64`）。
    samples: int = Field(
        default=32, ge=4, le=256, description="Cycles 采样数（预览 8~16，正式 32~64）"
    )
    # 外部粗糙高模减面保留比例（`> 0.05` 且 `<= 1.0`；例如 `0.35` 表示仅保留 35% 面数，仅对面数 `> 3000` 生效）。
    decimate_ratio: float = Field(
        default=0.35,
        gt=0.05,
        le=1.0,
        description="导入粗糙高模后的减面比例（例如 0.35 表示保留 35% 面数，显著压缩 Web .glb 体积）",
    )
    # Pillow WebP 编码质量参数（范围 `40..100`，`84` 兼顾体积与青橙渐变细腻度）。
    webp_quality: int = Field(
        default=84, ge=40, le=100, description="WebP 压缩质量（80~88 兼顾体积与光影渐变）"
    )
    # 是否在渲染完毕后同步导出精修后的 `avatar_web.glb` 供实时 3D 方案复用。
    export_web_glb: bool = Field(
        default=True, description="是否同步导出供 WebGL / Three.js 实时渲染的精简 .glb"
    )
    # 是否保存完整场景工程 `avatar_studio.blend` 供桌面 Blender 打开微调灯光或材质。
    save_blend_file: bool = Field(
        default=True, description="是否保存 .blend 工程快照供桌面 Blender 复查"
    )
    # 是否在 Apple Silicon macOS 上优先启用 Metal GPU Cycles 加速。
    prefer_metal: bool = Field(
        default=True, description="在 Apple Silicon Mac 上优先开启 Metal GPU 加速"
    )


def convert_png_frames_to_webp(
    # 存放 Blender 渲染输出的中间 PNG 帧目录（如 `_tmp_png/`），来自 `run_avatar_pipeline` 或单元测试。
    png_dir: Path,
    # 目标 `.webp` 序列帧输出目录（如 `frames/`），目录不存在时自动递归创建。
    webp_dir: Path,
    *,
    # WebP 有损压缩质量（0~100，默认 84），来自 `AvatarPipelineConfig.webp_quality` 或单测参数。
    quality: int = 84,
) -> list[Path]:
    """【作用与原理】将 PNG 序列帧按文件名排序批量转为保留 Alpha 透明通道的轻量 `.webp`（纯 Python，零 `bpy` 依赖）。"""
    # 确保目标输出目录已就绪。
    webp_dir.mkdir(parents=True, exist_ok=True)
    exported: list[Path] = []
    # 按文件名字典序遍历所有 `.png` 帧，确保 `frame_000.webp`、`frame_001.webp`... 顺序严格一致。
    for png_path in sorted(png_dir.glob("*.png")):
        target_path = webp_dir / f"{png_path.stem}.webp"
        # 用上下文管理器打开并转码；`method=6` 启用最慢但压缩率最高的 WebP 编码档位以最小化前端下载体积。
        with Image.open(png_path) as img:
            img.save(target_path, format="WEBP", quality=quality, method=6)
        exported.append(target_path)
    # 返回所有新生成的 `.webp` 文件路径列表。
    return exported


def _build_placeholder_bust(  # pragma: no cover - 仅在安装 Apple Silicon Blender bpy 后由 vmodel/e_sit/test_bpy_integration.py 执行
    # 由 `import_bpy()` 返回的 Blender `bpy` 模块，来自 `run_avatar_pipeline`。
    bpy: Any,
) -> Any:
    """【作用与原理】在真实个人 `.glb` 尚未放入时，用基础图元构建高约 `0.85 m` 的风格化占位 3D 胸像。

    【后续替换说明】
    将真实个人模型放置于 `py_model_blend/assets/raw/avatar/self.glb` 并通过 `--input-glb` 传入后，
    流水线会自动转入 `_import_and_refine_raw_glb()`，本占位构造器不会被执行。
    """
    # 创建空父级节点 `AvatarPlaceholderRoot` 统一收纳肩、颈、头、面罩四个子部件。
    parent = bpy.data.objects.new("AvatarPlaceholderRoot", None)
    bpy.context.collection.objects.link(parent)

    # 材质 1：主体深墨青哑光陶瓷材质（低粗糙度 0.32 + 轻微金属度 0.15，便于反射青橙边缘光）。
    mat_body = bpy.data.materials.new("AvatarMat_ObsidianCeramic")
    if mat_body.node_tree is None:
        mat_body.use_nodes = True
    bsdf = mat_body.node_tree.nodes.get("Principled BSDF")
    if bsdf is not None:
        bsdf.inputs["Base Color"].default_value = (0.14, 0.22, 0.26, 1.0)
        bsdf.inputs["Roughness"].default_value = 0.32
        bsdf.inputs["Metallic"].default_value = 0.15

    # 材质 2：暖橙高亮金属材质（高金属度 0.65），用于面罩点缀强化轮廓识别。
    mat_accent = bpy.data.materials.new("AvatarMat_CyanOrangeAccent")
    if mat_accent.node_tree is None:
        mat_accent.use_nodes = True
    bsdf_acc = mat_accent.node_tree.nodes.get("Principled BSDF")
    if bsdf_acc is not None:
        bsdf_acc.inputs["Base Color"].default_value = (0.95, 0.55, 0.16, 1.0)
        bsdf_acc.inputs["Roughness"].default_value = 0.22
        bsdf_acc.inputs["Metallic"].default_value = 0.65

    # 部件 1：扁平椭球肩胸基础形体，位于 `z = 0.20 m`。
    bpy.ops.mesh.primitive_uv_sphere_add(
        segments=32, ring_count=16, radius=0.28, location=(0.0, 0.0, 0.20)
    )
    shoulders = bpy.context.active_object
    shoulders.name = "PlaceholderShoulders"
    shoulders.scale = (1.15, 0.65, 0.72)
    shoulders.data.materials.append(mat_body)
    shoulders.parent = parent

    # 部件 2：圆柱颈部连接件，位于 `z = 0.43 m`。
    bpy.ops.mesh.primitive_cylinder_add(
        vertices=24, radius=0.075, depth=0.14, location=(0.0, 0.0, 0.43)
    )
    neck = bpy.context.active_object
    neck.name = "PlaceholderNeck"
    neck.data.materials.append(mat_body)
    neck.parent = parent

    # 部件 3：略微拉长的椭球头部，中心位于 `z = 0.62 m`（对齐 Stage 2 相机特写注视高度）。
    bpy.ops.mesh.primitive_uv_sphere_add(
        segments=32, ring_count=20, radius=0.15, location=(0.0, 0.0, 0.62)
    )
    head = bpy.context.active_object
    head.name = "PlaceholderHead"
    head.scale = (0.92, 1.0, 1.12)
    head.data.materials.append(mat_body)
    head.parent = parent

    # 部件 4：朝向 `-Y` 正前方的暖橙面罩装饰块，便于观察镜头水平环绕角度变化。
    bpy.ops.mesh.primitive_cube_add(size=0.18, location=(0.0, -0.12, 0.64))
    visor = bpy.context.active_object
    visor.name = "PlaceholderVisor"
    visor.scale = (1.05, 0.30, 0.28)
    visor.data.materials.append(mat_accent)
    visor.parent = parent

    return parent


def _import_and_refine_raw_glb(  # pragma: no cover - 仅在安装 Apple Silicon Blender bpy 后由 vmodel/e_sit/test_bpy_integration.py 执行
    # 由 `import_bpy()` 返回的 Blender `bpy` 运行时模块。
    bpy: Any,
    # 磁盘上已确认存在的粗糙个人 `.glb` 文件路径，来自 `AvatarPipelineConfig.input_glb`。
    glb_path: Path,
    # 高模面数压缩保留比例，来自 `AvatarPipelineConfig.decimate_ratio`。
    decimate_ratio: float,
) -> Any:
    """【作用与原理】导入外部图生 3D `.glb` 并执行工程化精修：高模减面、平滑着色、等比缩放到 `0.85 m` 高度与底部居中归零。"""
    # 延迟导入随 `bpy` 提供的 `Vector` 类用于世界包围盒极值计算。
    from mathutils import Vector  # type: ignore[import-not-found]

    # 记录导入前的场景对象集合，便于通过差集精准识别本次 GLTF 导入新增的全部对象。
    before = set(bpy.data.objects)
    bpy.ops.import_scene.gltf(filepath=str(glb_path))
    imported = [obj for obj in bpy.data.objects if obj not in before]
    # 筛选出其中的网格对象；若 GLB 为空或不含网格则立刻报明确错误。
    mesh_objs = [obj for obj in imported if obj.type == "MESH"]
    if not mesh_objs:
        raise ValueError(f"导入的 GLB 文件未包含任何 Mesh 对象：{glb_path}")

    # 创建统一空根节点 `AvatarImportedRoot`，将所有导入的顶层节点挂在其下以便整体缩放和平移。
    root = bpy.data.objects.new("AvatarImportedRoot", None)
    bpy.context.collection.objects.link(root)
    for obj in imported:
        if obj.parent is None:
            obj.parent = root

    # 对每个网格对象执行有条件的减面（仅在减面比例 `< 0.999` 且面数超过 `3000` 时启用，避免压坏低模）并开启平滑法线着色。
    for mesh_obj in mesh_objs:
        if decimate_ratio < 0.999 and len(mesh_obj.data.polygons) > 3000:
            mod = mesh_obj.modifiers.new(name="AutoDecimate", type="DECIMATE")
            mod.ratio = decimate_ratio
            bpy.context.view_layer.objects.active = mesh_obj
            bpy.ops.object.modifier_apply(modifier=mod.name)
        for poly in mesh_obj.data.polygons:
            poly.use_smooth = True

    # 强制刷新视图层依赖图，确保后续读取的 `matrix_world` 包含最新变换与修改器结果。
    bpy.context.view_layer.update()

    # 将所有网格的 8 个局部包围盒顶点乘以 `matrix_world` 投到世界坐标，求出整个人物的世界轴对齐包围盒（AABB）。
    corners: list[Vector] = []
    for mesh_obj in mesh_objs:
        corners.extend(mesh_obj.matrix_world @ Vector(corner) for corner in mesh_obj.bound_box)
    min_v = Vector(
        (min(v.x for v in corners), min(v.y for v in corners), min(v.z for v in corners))
    )
    max_v = Vector(
        (max(v.x for v in corners), max(v.y for v in corners), max(v.z for v in corners))
    )
    # 计算原始高度（设置 `1e-4` 下限防除零），算出归一化到标准胸像高度 `0.85 m` 所需的统一缩放比与 XY 中心。
    height = max(max_v.z - min_v.z, 1e-4)
    scale = 0.85 / height
    center_xy = ((min_v.x + max_v.x) * 0.5, (min_v.y + max_v.y) * 0.5)

    # 等比缩放根节点并平移使其底部正好贴合 `z = 0`、水平中心落在 `(0, 0)`，精确对准三点光棚与四阶段相机轨迹。
    root.scale = (scale, scale, scale)
    root.location = (-center_xy[0] * scale, -center_xy[1] * scale, -min_v.z * scale)
    bpy.context.view_layer.update()
    return root


def run_avatar_pipeline(  # pragma: no cover - 仅在安装 Apple Silicon Blender bpy 后由 vmodel/e_sit/test_bpy_integration.py 执行
    # 冻结不可变的肖像流水线参数配置，来自 `cli.py`（`avatar` 子命令）或 `vmodel/e_sit/test_bpy_integration.py`。
    config: AvatarPipelineConfig,
) -> AvatarExportManifest:
    """【作用与原理】执行完整的个人 3D 肖像精修、黑青橙打光、WebP 序列帧批量渲染、产物导出与 `manifest.json` 写出。"""
    # 按需导入 `bpy` 并解析工作区路径，确定默认输出目录与 PNG/WebP 子目录。
    bpy = import_bpy()
    paths = resolve_workspace_paths()
    out_dir = (config.output_dir or (paths.blend_exported_dir / "avatar")).resolve()
    png_dir = out_dir / "_tmp_png"
    webp_dir = out_dir / "frames"
    png_dir.mkdir(parents=True, exist_ok=True)
    webp_dir.mkdir(parents=True, exist_ok=True)

    # 初始化空白场景、激活 Cycles（优先 Metal GPU + 透明背景）并布置黑·青·橙电影三点光棚。
    scene = reset_clean_scene(bpy)
    configure_cycles_renderer(
        bpy,
        resolution=config.resolution,
        samples=config.samples,
        transparent_bg=True,
        prefer_metal=config.prefer_metal,
    )
    setup_cinematic_teal_orange_studio(bpy)

    # 根据 `input_glb` 是否存在自动选择真实模型精修模式或内置占位胸像模式。
    if config.input_glb is not None and config.input_glb.is_file():
        pipeline_mode = "raw_glb"
        logger.info("检测到真实个人模型，开始自动精修：%s", config.input_glb)
        _import_and_refine_raw_glb(bpy, config.input_glb, config.decimate_ratio)
    else:
        pipeline_mode = "placeholder"
        logger.info("未提供真实 .glb，启用内置风格化占位胸像跑通渲染流水线")
        _build_placeholder_bust(bpy)

    # 新建叙事渲染专用相机 `NarrativeCamera` 并将其设为当前场景主渲染相机。
    cam_data = bpy.data.cameras.new("NarrativeCamera")
    cam_obj = bpy.data.objects.new("NarrativeCamera", cam_data)
    bpy.context.collection.objects.link(cam_obj)
    scene.camera = cam_obj

    # 沿四阶段总进度 `[0.0, 3.2]` 均匀采样 `frame_count` 个相机位姿，逐帧渲染带 Alpha 的中间 PNG 文件。
    frame_total = config.frame_count
    for idx in range(frame_total):
        progress = 0.0 if frame_total == 1 else (3.2 * idx / (frame_total - 1))
        pose = compute_narrative_camera_pose(progress)
        point_camera_at(cam_obj, pose.location, pose.target, pose.lens_mm)
        scene.render.filepath = str(png_dir / f"frame_{idx:03d}.png")
        bpy.ops.render.render(write_still=True)

    # 用 Pillow 将中间 PNG 序列批量编码为高压缩透明 `.webp` 帧图，供 React 前端加载。
    webp_files = convert_png_frames_to_webp(png_dir, webp_dir, quality=config.webp_quality)

    # 收集所有最终需要记录 SHA-256 指纹的交付产物列表。
    exported_files: list[Path] = list(webp_files)
    if config.export_web_glb:
        # 导出应用全部修改器后的精简二进制 `.glb` 模型，供未来实时 WebGL / Three.js 方案直接加载。
        glb_out = out_dir / "avatar_web.glb"
        bpy.ops.export_scene.gltf(filepath=str(glb_out), export_format="GLB", export_apply=True)
        exported_files.append(glb_out)

    if config.save_blend_file:
        # 保存完整灯光、相机与模型工程文件 `.blend`，方便在桌面版 Blender 打开复查微调。
        blend_out = out_dir / "avatar_studio.blend"
        bpy.ops.wm.save_as_mainfile(filepath=str(blend_out))
        exported_files.append(blend_out)

    # 构造强类型不可变导出清单（逐一计算每个产物的相对路径、字节数与 SHA-256）并格式化落盘为 `manifest.json`。
    manifest = AvatarExportManifest(
        pipeline_mode=pipeline_mode,
        frame_count=len(webp_files),
        resolution=config.resolution,
        render_engine="CYCLES",
        artifacts=tuple(AssetArtifact.from_file(p, out_dir) for p in exported_files),
    )
    (out_dir / "manifest.json").write_text(manifest.model_dump_json(indent=2), encoding="utf-8")
    return manifest
