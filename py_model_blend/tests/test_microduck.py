# ==============================================================================
# 【文件定位】MicroDuck 15-DoF 资产子包单元测试（py_model_blend/tests/test_microduck.py）
# ------------------------------------------------------------------------------
# - 【作用与原理】零 bpy 依赖，校验 `microduck` 子包生成的 MJCF 严格对齐 15-DoF 契约，CI 必跑。
# ==============================================================================

from __future__ import annotations

from pathlib import Path
from xml.etree import ElementTree as ET

from py_lib_common import MICRODUCK_JOINT_NAMES
from py_model_blend.microduck import MicroDuckPipelineConfig, run_microduck_pipeline


def test_microduck_mjcf_pipeline_generates_valid_15_dof_xml(tmp_path: Path) -> None:
    """校验占位模式生成的 duck.xml 关节与执行器顺序 100% 对齐 MicroDuck 15-DoF 契约。"""
    manifest = run_microduck_pipeline(
        MicroDuckPipelineConfig(raw_mesh_dir=tmp_path / "empty", output_dir=tmp_path)
    )
    assert manifest.source_mode == "procedural_placeholder"
    assert manifest.dof_count == 15
    assert manifest.joint_names == MICRODUCK_JOINT_NAMES

    duck_xml = ET.fromstring((tmp_path / "duck.xml").read_text(encoding="utf-8"))
    joints = [el.attrib["name"] for el in duck_xml.findall("./worldbody//joint[@type='hinge']")]
    actuators = [el.attrib["joint"] for el in duck_xml.findall("./actuator/position")]
    assert tuple(joints) == MICRODUCK_JOINT_NAMES
    assert tuple(actuators) == MICRODUCK_JOINT_NAMES
    assert (tmp_path / "scene.xml").is_file()
    assert (tmp_path / "manifest.json").is_file()
