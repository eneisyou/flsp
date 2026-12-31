# ==============================================================================
# 【文件定位】MicroDuck 15-DoF 资产子包单元测试（py_model_blend/vmodel/d_put/test_microduck.py）
# ------------------------------------------------------------------------------
# - 所属层级：Python 单元测试层（PUT / `py_model_blend/vmodel/d_put/`），完全零 `bpy` 依赖，
#   在本地 `uv run pytest` 与 `.github/workflows/put.yml` 中每次必跑。
# - 【作用与原理】
#   在临时目录运行 `run_microduck_pipeline` 的占位模式，解析生成的 `duck.xml` 节点树，
#   断言以下三处 15-DoF 关节序列 100% 严格对齐全局常量 `MICRODUCK_JOINT_NAMES`：
#   1. `manifest.json` 对应的 `manifest.joint_names`；
#   2. `duck.xml` 运动树 `<worldbody>` 中全部 `type="hinge"` 的 `<joint>` 顺序；
#   3. `duck.xml` `<actuator>` 中全部 `<position>` 伺服执行器的 `joint` 引用顺序；
#   同时核验 `scene.xml` 与 `manifest.json` 均已落盘。
# - 【调用链路】
#   * 被测模块：`py_model_blend/src/py_model_blend/microduck/{pipeline,mjcf}.py`；
#   * 契约参照源：`py_lib_common/src/py_lib_common/microduck_spec.py` 中的 `MICRODUCK_JOINT_NAMES`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入 `Path` 类型标注 Pytest `tmp_path` 临时目录夹具。
from pathlib import Path

# 引入标准库 XML 解析器 `ElementTree`，用于用 XPath 验证生成出的 `duck.xml` 结构。
from xml.etree import ElementTree as ET

# 导入 15-DoF 标准关节顺序常量与被测 MicroDuck 流水线配置/入口及 MJCF 网格映射模型。
from py_lib_common import MICRODUCK_JOINT_NAMES, build_default_microduck_spec
from py_model_blend.microduck import MicroDuckPipelineConfig, run_microduck_pipeline
from py_model_blend.microduck.mjcf import MeshMapping, build_microduck_mjcf_xml


def test_microduck_mjcf_pipeline_generates_valid_15_dof_xml(
    # Pytest 内置临时沙盒目录夹具，作为本次测试的隔离输出目录，避免覆盖仓库内已提交的 `duck.xml`。
    tmp_path: Path,
) -> None:
    """校验占位模式生成的 `duck.xml` 关节与执行器顺序 100% 对齐 MicroDuck 15-DoF 契约。"""
    # 传入不存在的 `empty` 目录强制走 `procedural_placeholder` 模式并输出到 `tmp_path`。
    manifest = run_microduck_pipeline(
        MicroDuckPipelineConfig(raw_mesh_dir=tmp_path / "empty", output_dir=tmp_path)
    )
    # 断言清单记录的导出模式、自由度数与关节顺序全部符合 15-DoF 契约。
    assert manifest.source_mode == "procedural_placeholder"
    assert manifest.dof_count == 15
    assert manifest.joint_names == MICRODUCK_JOINT_NAMES

    # 解析生成的 `duck.xml` 并分别提取 `<worldbody>` 下全部铰链关节名与 `<actuator>` 下全部执行器目标关节名。
    duck_xml = ET.fromstring((tmp_path / "duck.xml").read_text(encoding="utf-8"))
    joints = [el.attrib["name"] for el in duck_xml.findall("./worldbody//joint[@type='hinge']")]
    actuators = [el.attrib["joint"] for el in duck_xml.findall("./actuator/position")]
    # 断言 XML 关节顺序、执行器顺序与 `MICRODUCK_JOINT_NAMES` 逐项完全一致，且 `scene.xml` 与 `manifest.json` 存在。
    assert tuple(joints) == MICRODUCK_JOINT_NAMES
    assert tuple(actuators) == MICRODUCK_JOINT_NAMES
    assert (tmp_path / "scene.xml").is_file()
    assert (tmp_path / "manifest.json").is_file()


def test_build_microduck_mjcf_xml_includes_mesh_assets_when_provided() -> None:
    """校验传入外部视觉与碰撞网格映射时，`duck.xml` 正确生成 `<asset>/<mesh>` 与 `type='mesh'` 几何节点。"""
    spec = build_default_microduck_spec()
    xml_text = build_microduck_mjcf_xml(
        spec,
        mesh_map={
            spec.root_body_name: MeshMapping(
                visual_mesh="meshes/trunk_vis.stl",
                collision_mesh="meshes/trunk_col.stl",
            )
        },
    )
    root = ET.fromstring(xml_text)
    mesh_names = {el.attrib["name"] for el in root.findall("./asset/mesh")}
    assert f"{spec.root_body_name}_visual_mesh" in mesh_names
    assert f"{spec.root_body_name}_collision_mesh" in mesh_names
    vis_geom = root.find(f".//geom[@name='{spec.root_body_name}_visual']")
    col_geom = root.find(f".//geom[@name='{spec.root_body_name}_collision']")
    assert vis_geom is not None and vis_geom.attrib["type"] == "mesh"
    assert col_geom is not None and col_geom.attrib["type"] == "mesh"
