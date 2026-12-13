# ==============================================================================
# 【文件定位】MicroDuck 15-DoF 外部网格二次加工与 MJCF 导出流水线（py_model_blend/.../microduck/pipeline.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `microduck` 机器人独立子包 -> Blender 二次加工与导出编排层。
# - 【作用与原理】
#   提供两种无缝切换模式，统一以 `py_lib_common.MicroDuckSpec`（15-DoF）为单一事实来源：
#   1. **外部模型二次加工模式（`mesh_rework`，真实生产主线）**：
#      读取 `py_model_blend/assets/raw/microduck/` 中按刚体名命名的 `.stl/.obj/.glb`，
#      用 `bpy` 自动转米制、导出视觉 STL + `convex_hull` 凸包碰撞 STL，并生成 `duck.xml` + `scene.xml`；
#   2. **内置 15-DoF 占位鸭模式（`procedural_placeholder`，开箱即跑）**：
#      尚未放入外部 STL 时直接生成物理合法的 `duck.xml` + `scene.xml`（传 `--save-blend` 可同步产出 `.blend`）。
# - 【高频命令速查】
#   # 占位模式生成标准 15-DoF MJCF
#   uv run py-model-blend microduck
#   # 放入开源 STL 零件后执行二次加工（毫米转米传 0.001）并体检物理稳定性
#   uv run py-model-blend microduck --unit-scale 0.001 --save-blend
#   uv run py-algo-duckrl check-model
# ==============================================================================

from __future__ import annotations

import logging
from pathlib import Path
from typing import Any

from pydantic import BaseModel, ConfigDict, Field

from py_lib_common import (
    AssetArtifact,
    MicroDuckExportManifest,
    MicroDuckSpec,
    build_default_microduck_spec,
    resolve_workspace_paths,
)
from py_model_blend.core.runtime import import_bpy, reset_clean_scene
from py_model_blend.microduck.mjcf import MeshMapping, write_microduck_mjcf_bundle

logger = logging.getLogger("flsp_py.blend.microduck")

_SUPPORTED_MESH_SUFFIXES = (".stl", ".obj", ".glb")


class MicroDuckPipelineConfig(BaseModel):
    """【作用与原理】MicroDuck 15-DoF 资产加工与导出流水线配置。"""

    model_config = ConfigDict(frozen=True)

    raw_mesh_dir: Path | None = Field(
        default=None,
        description="存放外部 MicroDuck 原始部件网格（<body_name>.stl/.obj/.glb）的目录；为空时走占位鸭模式",
    )
    output_dir: Path | None = Field(
        default=None,
        description="MJCF 输出目录；留空时默认直写 py_algo_duckrl/assets/microduck",
    )
    unit_scale: float = Field(
        default=1.0,
        gt=0.0,
        description="原始网格尺寸缩放系数（若来自 SolidWorks/Onshape 毫米 STL，请设为 0.001 转为米制）",
    )
    save_blend_file: bool = Field(
        default=False,
        description="是否使用 bpy 保存可视化 .blend 工程文件（CI 无 bpy 环境默认 False）",
    )


def discover_raw_body_meshes(raw_mesh_dir: Path | None, spec: MicroDuckSpec) -> dict[str, Path]:
    """【作用与原理】扫描目录中与 `MicroDuckSpec.bodies` 同名的外部 3D 零件文件（纯 Python，零 bpy 依赖）。"""
    if raw_mesh_dir is None or not raw_mesh_dir.is_dir():
        return {}

    found: dict[str, Path] = {}
    for body in spec.bodies:
        for suffix in _SUPPORTED_MESH_SUFFIXES:
            candidate = raw_mesh_dir / f"{body.name}{suffix}"
            if candidate.is_file():
                found[body.name] = candidate
                break
    return found


def _import_mesh_object(bpy: Any, filepath: Path) -> Any:
    before = set(bpy.data.objects)
    suffix = filepath.suffix.lower()
    if suffix == ".stl":
        bpy.ops.wm.stl_import(filepath=str(filepath))
    elif suffix == ".obj":
        bpy.ops.wm.obj_import(filepath=str(filepath))
    elif suffix == ".glb":
        bpy.ops.import_scene.gltf(filepath=str(filepath))
    else:
        raise ValueError(f"暂不支持的网格格式：{filepath}")

    new_meshes = [obj for obj in bpy.data.objects if obj not in before and obj.type == "MESH"]
    if not new_meshes:
        raise ValueError(f"文件 {filepath} 中未导入任何 Mesh 对象")

    bpy.ops.object.select_all(action="DESELECT")
    for obj in new_meshes:
        obj.select_set(True)
    bpy.context.view_layer.objects.active = new_meshes[0]
    if len(new_meshes) > 1:
        bpy.ops.object.join()
    return bpy.context.active_object


def _export_selected_stl(bpy: Any, obj: Any, out_path: Path) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    bpy.ops.object.select_all(action="DESELECT")
    obj.select_set(True)
    bpy.context.view_layer.objects.active = obj
    bpy.ops.wm.stl_export(filepath=str(out_path), export_selected_objects=True, ascii_format=False)


def _process_raw_meshes_with_blender(
    raw_meshes: dict[str, Path],
    output_dir: Path,
    *,
    unit_scale: float,
    save_blend_path: Path | None,
) -> dict[str, MeshMapping]:
    bpy = import_bpy()
    reset_clean_scene(bpy)

    visual_dir = output_dir / "meshes" / "visual"
    collision_dir = output_dir / "meshes" / "collision"
    mesh_map: dict[str, MeshMapping] = {}

    for body_name, src_path in sorted(raw_meshes.items()):
        obj = _import_mesh_object(bpy, src_path)
        obj.name = f"{body_name}_visual"
        if abs(unit_scale - 1.0) > 1e-9:
            obj.scale = (unit_scale, unit_scale, unit_scale)
            bpy.ops.object.transform_apply(location=False, rotation=True, scale=True)

        visual_stl = visual_dir / f"{body_name}.stl"
        _export_selected_stl(bpy, obj, visual_stl)

        col_obj = obj.copy()
        col_obj.data = obj.data.copy()
        col_obj.name = f"{body_name}_collision"
        bpy.context.collection.objects.link(col_obj)
        bpy.ops.object.select_all(action="DESELECT")
        col_obj.select_set(True)
        bpy.context.view_layer.objects.active = col_obj
        bpy.ops.object.mode_set(mode="EDIT")
        bpy.ops.mesh.select_all(action="SELECT")
        bpy.ops.mesh.convex_hull()
        bpy.ops.object.mode_set(mode="OBJECT")

        collision_stl = collision_dir / f"{body_name}.stl"
        _export_selected_stl(bpy, col_obj, collision_stl)

        mesh_map[body_name] = MeshMapping(
            visual_mesh=f"visual/{body_name}.stl",
            collision_mesh=f"collision/{body_name}.stl",
        )

    if save_blend_path is not None:
        save_blend_path.parent.mkdir(parents=True, exist_ok=True)
        bpy.ops.wm.save_as_mainfile(filepath=str(save_blend_path))

    return mesh_map


def _build_placeholder_duck_blend(spec: MicroDuckSpec, save_blend_path: Path) -> None:
    bpy = import_bpy()
    reset_clean_scene(bpy)

    world_pos: dict[str, tuple[float, float, float]] = {}
    for body in spec.bodies:
        if body.parent is None:
            world_pos[body.name] = (0.0, 0.0, spec.standing_height_m)
        else:
            px, py, pz = world_pos[body.parent]
            dx, dy, dz = body.pos_in_parent
            world_pos[body.name] = (px + dx, py + dy, pz + dz)

        wx, wy, wz = world_pos[body.name]
        gx, gy, gz = body.geom_pos
        center = (wx + gx, wy + gy, wz + gz)
        if body.geom_type == "sphere":
            bpy.ops.mesh.primitive_uv_sphere_add(radius=body.geom_size[0], location=center)
        else:
            bpy.ops.mesh.primitive_cube_add(size=2.0, location=center)
            obj = bpy.context.active_object
            obj.scale = body.geom_size
        part = bpy.context.active_object
        part.name = body.name

    save_blend_path.parent.mkdir(parents=True, exist_ok=True)
    bpy.ops.wm.save_as_mainfile(filepath=str(save_blend_path))


def run_microduck_pipeline(
    config: MicroDuckPipelineConfig | None = None,
    *,
    spec: MicroDuckSpec | None = None,
) -> MicroDuckExportManifest:
    """【作用与原理】执行 MicroDuck 15-DoF 资产导出流水线，产出 `duck.xml`、`scene.xml` 与清单 `manifest.json`。"""
    cfg = config or MicroDuckPipelineConfig()
    robot = spec or build_default_microduck_spec()
    paths = resolve_workspace_paths()

    out_dir = (cfg.output_dir or paths.microduck_mjcf_dir).resolve()
    raw_dir = cfg.raw_mesh_dir or (paths.blend_raw_dir / "microduck")
    raw_meshes = discover_raw_body_meshes(raw_dir, robot)

    blend_out = (
        (paths.blend_exported_dir / "microduck" / "microduck_15dof.blend")
        if cfg.save_blend_file
        else None
    )
    mesh_map: dict[str, MeshMapping] = {}

    if raw_meshes:
        source_mode = "mesh_rework"
        logger.info("发现 %d 个外部 MicroDuck 零件网格，启动 Blender 二次加工模式", len(raw_meshes))
        mesh_map = _process_raw_meshes_with_blender(
            raw_meshes,
            out_dir,
            unit_scale=cfg.unit_scale,
            save_blend_path=blend_out,
        )
    else:
        source_mode = "procedural_placeholder"
        logger.info("未在 %s 检测到外部零件，使用内置 15-DoF 占位规格生成标准 MJCF", raw_dir)
        if blend_out is not None:
            _build_placeholder_duck_blend(robot, blend_out)

    duck_path, scene_path = write_microduck_mjcf_bundle(out_dir, spec=robot, mesh_map=mesh_map)

    artifact_paths: list[Path] = [duck_path, scene_path]
    for mapping in mesh_map.values():
        if mapping.visual_mesh:
            artifact_paths.append(out_dir / "meshes" / mapping.visual_mesh)
        if mapping.collision_mesh:
            artifact_paths.append(out_dir / "meshes" / mapping.collision_mesh)

    manifest = MicroDuckExportManifest(
        robot_name=robot.robot_name,
        source_mode=source_mode,
        dof_count=robot.action_dim,
        joint_names=robot.joint_names,
        robot_xml=duck_path.name,
        scene_xml=scene_path.name,
        artifacts=tuple(AssetArtifact.from_file(p, out_dir) for p in artifact_paths),
    )
    (out_dir / "manifest.json").write_text(manifest.model_dump_json(indent=2), encoding="utf-8")
    return manifest
