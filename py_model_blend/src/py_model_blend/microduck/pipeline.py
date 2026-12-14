# ==============================================================================
# 【文件定位】MicroDuck 15-DoF 外部网格二次加工与 MJCF 导出流水线（py_model_blend/src/py_model_blend/microduck/pipeline.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `microduck` 机器人子包 -> 外部零件加工与资产交接编排层。
# - 【作用与原理】
#   统一以 `py_lib_common/src/py_lib_common/microduck_spec.py` 的 `MicroDuckSpec`（15-DoF）为
#   单一事实来源，根据输入目录是否存在外部零件网格自动切换两条路径：
#   1. 外部模型二次加工模式（`mesh_rework`）：扫描 `py_model_blend/assets/raw/microduck/` 中与
#      16 节刚体名同名的 `.stl`/`.obj`/`.glb` 文件，调用 `bpy` 合并多子网格、按 `unit_scale`
#      转米制、导出视觉二进制 STL，再复制网格运行 `bpy.ops.mesh.convex_hull()` 产出无凹面穿模的
#      凸包碰撞 STL，最终把映射传给 `write_microduck_mjcf_bundle`；
#   2. 内置 15-DoF 占位鸭模式（`procedural_placeholder`，零 `bpy` 即可运行）：未放入外部零件时
#      直接生成基础图元版 `duck.xml` + `scene.xml` + `manifest.json`（仅当 `save_blend_file=True`
#      时才按需调用 `bpy` 写出预览 `.blend` 工程）。
# - 【调用链路】
#   * 上游调用方：`py_model_blend/src/py_model_blend/cli.py`（`microduck` 子命令）与
#     `py_model_blend/tests/{test_microduck,test_bpy_integration}.py`；
#   * 内部协作方：`py_model_blend/src/py_model_blend/microduck/mjcf.py`、`core/runtime.py` 与
#     `py_lib_common/src/py_lib_common/{asset_manifest,microduck_spec,paths}.py`；
#   * 下游消费方：`py_algo_duckrl/assets/microduck/{duck.xml,scene.xml,manifest.json}`。
# - 【高频命令速查】
#   # 占位模式生成标准 15-DoF MJCF（无需 bpy）
#   uv run py-model-blend microduck
#   # 放入开源 STL 零件后执行二次加工（毫米转米传 0.001）并用 MuJoCo 体检稳定性
#   uv run py-model-blend microduck --unit-scale 0.001 --save-blend
#   uv run py-algo-duckrl check-model
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入标准日志模块，使用 `flsp_py.blend.microduck` 子记录器承接上下文 `trace_id`。
import logging

# 引入跨平台路径对象 `Path`。
from pathlib import Path

# 引入 `Any` 标注无静态类型存根的 `bpy` 运行时对象。
from typing import Any

# 引入 Pydantic v2 不可变模型基类、配置字典与字段约束声明。
from pydantic import BaseModel, ConfigDict, Field

# 引入共享清单模型、15-DoF 规格与路径解析函数（定义于 `py_lib_common/src/py_lib_common/`）。
from py_lib_common import (
    AssetArtifact,
    MicroDuckExportManifest,
    MicroDuckSpec,
    build_default_microduck_spec,
    resolve_workspace_paths,
)

# 引入 Blender 延迟导入与场景清空工具（定义于 `py_model_blend/src/py_model_blend/core/runtime.py`）。
from py_model_blend.core.runtime import import_bpy, reset_clean_scene

# 引入网格映射模型与 MJCF 成套写盘函数（定义于 `py_model_blend/src/py_model_blend/microduck/mjcf.py`）。
from py_model_blend.microduck.mjcf import MeshMapping, write_microduck_mjcf_bundle

# 获取 MicroDuck 资产子包日志记录器。
logger = logging.getLogger("flsp_py.blend.microduck")

# 支持自动扫描并导入 Blender 的三种外部 3D 网格文件扩展名（按优先级依次探测）。
_SUPPORTED_MESH_SUFFIXES = (".stl", ".obj", ".glb")


class MicroDuckPipelineConfig(BaseModel):
    """【作用与原理】MicroDuck 15-DoF 外部零件二次加工与 MJCF 导出流水线的不可变配置参数。"""

    # 锁定配置对象不可变，防止流水线运行期间意外修改路径或单位缩放比。
    model_config = ConfigDict(frozen=True)

    # 可选外部原始零件目录；留空时默认探测 `py_model_blend/assets/raw/microduck`，无匹配文件则走占位模式。
    raw_mesh_dir: Path | None = Field(
        default=None,
        description="存放外部 MicroDuck 原始部件网格（<body_name>.stl/.obj/.glb）的目录；为空时走占位鸭模式",
    )
    # 可选 MJCF 输出目录；留空时默认直写 `py_algo_duckrl/assets/microduck`。
    output_dir: Path | None = Field(
        default=None,
        description="MJCF 输出目录；留空时默认直写 py_algo_duckrl/assets/microduck",
    )
    # 原始 CAD 网格到米制（SI）的缩放系数（必须 `> 0.0`；毫米制 STL 请传 `0.001`）。
    unit_scale: float = Field(
        default=1.0,
        gt=0.0,
        description="原始网格尺寸缩放系数（若来自 SolidWorks/Onshape 毫米 STL，请设为 0.001 转为米制）",
    )
    # 是否使用 `bpy` 额外保存一份可视化 `.blend` 工程快照到 `assets/exported/microduck/`（无 `bpy` 环境默认关闭）。
    save_blend_file: bool = Field(
        default=False,
        description="是否使用 bpy 保存可视化 .blend 工程文件（CI 无 bpy 环境默认 False）",
    )


def discover_raw_body_meshes(
    # 待扫描的外部零件目录（可为 `None` 或尚未创建的目录），来自 `run_microduck_pipeline`。
    raw_mesh_dir: Path | None,
    # 机器人规格对象，用于遍历全部合法刚体名（`spec.bodies`），避免导入无关杂文件。
    spec: MicroDuckSpec,
) -> dict[str, Path]:
    """【作用与原理】扫描目录中与 `MicroDuckSpec.bodies` 同名的外部零件文件，返回 `{body_name: filepath}`（纯 Python，零 `bpy` 依赖）。"""
    # 目录为空或磁盘不存在时直接返回空字典，触发上层平滑回退到占位模式。
    if raw_mesh_dir is None or not raw_mesh_dir.is_dir():
        return {}

    found: dict[str, Path] = {}
    # 按规格书刚体列表依次按 `.stl` -> `.obj` -> `.glb` 优先级匹配同名文件，命中首个扩展名即停。
    for body in spec.bodies:
        for suffix in _SUPPORTED_MESH_SUFFIXES:
            candidate = raw_mesh_dir / f"{body.name}{suffix}"
            if candidate.is_file():
                found[body.name] = candidate
                break
    return found


def _import_mesh_object(
    # 由 `import_bpy()` 返回的 Blender `bpy` 运行时模块。
    bpy: Any,
    # 单个外部零件网格路径（`.stl`/`.obj`/`.glb`），来自 `_process_raw_meshes_with_blender`。
    filepath: Path,
) -> Any:
    """将单个外部零件文件导入 Blender；若该文件包含多个子网格对象，则合并为单一 Mesh 对象返回。"""
    # 记录导入前的对象集合，以便通过差集精确提取本次导入产生的新对象。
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

    # 过滤出本次新导入的全部 `MESH` 类型对象，若为空立刻抛错阻断无效资产导出。
    new_meshes = [obj for obj in bpy.data.objects if obj not in before and obj.type == "MESH"]
    if not new_meshes:
        raise ValueError(f"文件 {filepath} 中未导入任何 Mesh 对象")

    # 清空选择后全选新导入网格并激活首个网格；超过 1 个时执行 `object.join()` 合并成一个刚体网格。
    bpy.ops.object.select_all(action="DESELECT")
    for obj in new_meshes:
        obj.select_set(True)
    bpy.context.view_layer.objects.active = new_meshes[0]
    if len(new_meshes) > 1:
        bpy.ops.object.join()
    return bpy.context.active_object


def _export_selected_stl(
    # 由 `import_bpy()` 返回的 Blender `bpy` 运行时模块。
    bpy: Any,
    # 待导出的单个 Blender 网格对象（视觉网格或凸包碰撞网格）。
    obj: Any,
    # 目标二进制 `.stl` 导出文件路径。
    out_path: Path,
) -> None:
    """仅选中指定网格对象并导出为紧凑的二进制 STL 文件（供 MuJoCo `<mesh file="..."/>` 高速加载）。"""
    out_path.parent.mkdir(parents=True, exist_ok=True)
    bpy.ops.object.select_all(action="DESELECT")
    obj.select_set(True)
    bpy.context.view_layer.objects.active = obj
    # `ascii_format=False` 输出二进制 STL，文件体积远小于 ASCII STL 且 MuJoCo 解析更快。
    bpy.ops.wm.stl_export(filepath=str(out_path), export_selected_objects=True, ascii_format=False)


def _process_raw_meshes_with_blender(
    # 由 `discover_raw_body_meshes` 扫描得到的 `{刚体名: 原始零件路径}` 字典。
    raw_meshes: dict[str, Path],
    # MJCF 与 `meshes/` 子目录的目标输出根目录。
    output_dir: Path,
    *,
    # 单位换算缩放系数（如毫米转米 `0.001`），来自 `MicroDuckPipelineConfig.unit_scale`。
    unit_scale: float,
    # 可选 `.blend` 工程快照保存路径；非空时保存场景供桌面 Blender 检视。
    save_blend_path: Path | None,
) -> dict[str, MeshMapping]:
    """用 Blender 对每个外部零件执行米制缩放、视觉 STL 导出与 `convex_hull` 凸包碰撞 STL 生成。"""
    bpy = import_bpy()
    reset_clean_scene(bpy)

    visual_dir = output_dir / "meshes" / "visual"
    collision_dir = output_dir / "meshes" / "collision"
    mesh_map: dict[str, MeshMapping] = {}

    # 按刚体名字典序稳定遍历，逐件加工视觉与碰撞两套网格。
    for body_name, src_path in sorted(raw_meshes.items()):
        obj = _import_mesh_object(bpy, src_path)
        obj.name = f"{body_name}_visual"
        # 当 `unit_scale != 1.0` 时缩放网格并调用 `transform_apply` 把缩放和旋转烘焙进顶点坐标（避免 STL 丢失缩放）。
        if abs(unit_scale - 1.0) > 1e-9:
            obj.scale = (unit_scale, unit_scale, unit_scale)
            bpy.ops.object.transform_apply(location=False, rotation=True, scale=True)

        # 导出外观展示用的视觉 STL。
        visual_stl = visual_dir / f"{body_name}.stl"
        _export_selected_stl(bpy, obj, visual_stl)

        # 深拷贝对象及其底层网格数据块，进入编辑模式执行凸包运算 `convex_hull()` 消除凹面以提高 MuJoCo 碰撞性能。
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

        # 导出物理接触用的凸包碰撞 STL。
        collision_stl = collision_dir / f"{body_name}.stl"
        _export_selected_stl(bpy, col_obj, collision_stl)

        # 记录相对于 `meshdir="meshes"` 的双层网格路径供 `mjcf.py` 写入 `<asset>` 与 `<geom>`。
        mesh_map[body_name] = MeshMapping(
            visual_mesh=f"visual/{body_name}.stl",
            collision_mesh=f"collision/{body_name}.stl",
        )

    # 若调用方要求保留工程文件，将当前全部加工好的视觉与碰撞网格保存为 `.blend`。
    if save_blend_path is not None:
        save_blend_path.parent.mkdir(parents=True, exist_ok=True)
        bpy.ops.wm.save_as_mainfile(filepath=str(save_blend_path))

    return mesh_map


def _build_placeholder_duck_blend(
    # MicroDuck 15-DoF 规格对象，提供 16 节刚体的父子位移、几何类型与半尺寸。
    spec: MicroDuckSpec,
    # 目标 `.blend` 工程快照保存路径，来自 `run_microduck_pipeline`。
    save_blend_path: Path,
) -> None:
    """按 `MicroDuckSpec` 在 Blender 中用立方体和球体搭建 16 节刚体零位装配体，并保存为可视化 `.blend` 快照。"""
    bpy = import_bpy()
    reset_clean_scene(bpy)

    # 按父刚体在前的拓扑顺序累加各刚体原点在世界坐标系中的三维坐标。
    world_pos: dict[str, tuple[float, float, float]] = {}
    for body in spec.bodies:
        if body.parent is None:
            world_pos[body.name] = (0.0, 0.0, spec.standing_height_m)
        else:
            px, py, pz = world_pos[body.parent]
            dx, dy, dz = body.pos_in_parent
            world_pos[body.name] = (px + dx, py + dy, pz + dz)

        # 计算几何中心世界坐标，并按 `geom_type` 生成球体或等比缩放立方体（`size=2.0` 的立方体半长为 1，缩放 `geom_size` 恰好对齐 MuJoCo 半尺寸）。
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

    # 保存可视化装配 `.blend` 文件到目标路径。
    save_blend_path.parent.mkdir(parents=True, exist_ok=True)
    bpy.ops.wm.save_as_mainfile(filepath=str(save_blend_path))


def run_microduck_pipeline(
    # 可选流水线配置对象；留空时使用 `MicroDuckPipelineConfig()` 默认配置（直写 `py_algo_duckrl/assets/microduck`）。
    config: MicroDuckPipelineConfig | None = None,
    *,
    # 可选自定义机器人规格对象；留空时调用 `build_default_microduck_spec()`。
    spec: MicroDuckSpec | None = None,
) -> MicroDuckExportManifest:
    """【作用与原理】执行 MicroDuck 15-DoF 资产导出总流水线，产出 `duck.xml`、`scene.xml` 与带 SHA-256 指纹的 `manifest.json`。"""
    # 解析配置、机器人规格与跨环境工作区路径。
    cfg = config or MicroDuckPipelineConfig()
    robot = spec or build_default_microduck_spec()
    paths = resolve_workspace_paths()

    # 确定 MJCF 输出目录与外部原始网格扫描目录，并执行零 `bpy` 零件发现。
    out_dir = (cfg.output_dir or paths.microduck_mjcf_dir).resolve()
    raw_dir = cfg.raw_mesh_dir or (paths.blend_raw_dir / "microduck")
    raw_meshes = discover_raw_body_meshes(raw_dir, robot)

    # 仅在 `save_blend_file=True` 时指定 `.blend` 快照输出路径。
    blend_out = (
        (paths.blend_exported_dir / "microduck" / "microduck_15dof.blend")
        if cfg.save_blend_file
        else None
    )
    mesh_map: dict[str, MeshMapping] = {}

    if raw_meshes:
        # 分支 1：检测到外部零件，启动 Blender 二次加工产出视觉/凸包碰撞 STL。
        source_mode = "mesh_rework"
        logger.info("发现 %d 个外部 MicroDuck 零件网格，启动 Blender 二次加工模式", len(raw_meshes))
        mesh_map = _process_raw_meshes_with_blender(
            raw_meshes,
            out_dir,
            unit_scale=cfg.unit_scale,
            save_blend_path=blend_out,
        )
    else:
        # 分支 2：未放外部零件，走纯 Python 占位模式（仅当需要保存 `.blend` 快照时才触发 `bpy`）。
        source_mode = "procedural_placeholder"
        logger.info("未在 %s 检测到外部零件，使用内置 15-DoF 占位规格生成标准 MJCF", raw_dir)
        if blend_out is not None:
            _build_placeholder_duck_blend(robot, blend_out)

    # 调用 `mjcf.py` 成对生成 `duck.xml` 与 `scene.xml`。
    duck_path, scene_path = write_microduck_mjcf_bundle(out_dir, spec=robot, mesh_map=mesh_map)

    # 汇总本次生成的所有交付文件路径（主 XML + 场景 XML + 全部二次加工出的视觉/碰撞 STL）。
    artifact_paths: list[Path] = [duck_path, scene_path]
    for mapping in mesh_map.values():
        if mapping.visual_mesh:
            artifact_paths.append(out_dir / "meshes" / mapping.visual_mesh)
        if mapping.collision_mesh:
            artifact_paths.append(out_dir / "meshes" / mapping.collision_mesh)

    # 构造强类型不可变交接清单并格式化落盘为 `manifest.json`，供下游校验文件完整性与 15-DoF 关节契约。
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
