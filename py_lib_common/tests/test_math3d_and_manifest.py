# ==============================================================================
# 【文件定位】3D 姿态数学、路径解析与资产清单单元测试（py_lib_common/tests/test_math3d_and_manifest.py）
# ==============================================================================

from __future__ import annotations

import math
from pathlib import Path

import numpy as np

from py_lib_common import (
    AssetArtifact,
    MicroDuckExportManifest,
    bind_trace_id,
    build_default_microduck_spec,
    euler_xyz_to_quat_wxyz,
    get_trace_id,
    project_gravity_body,
    quat_wxyz_to_euler_xyz,
    resolve_workspace_paths,
)


def test_euler_quaternion_roundtrip_and_gravity_projection() -> None:
    """校验欧拉角 ↔ (w,x,y,z) 四元数往返精度以及直立/前倾时的机身重力投影方向。"""
    roll, pitch, yaw = 0.18, -0.25, 0.42
    q = euler_xyz_to_quat_wxyz(roll, pitch, yaw)
    r2, p2, y2 = quat_wxyz_to_euler_xyz(q)
    assert math.isclose(roll, r2, abs_tol=1e-7)
    assert math.isclose(pitch, p2, abs_tol=1e-7)
    assert math.isclose(yaw, y2, abs_tol=1e-7)

    # 水平直立（单位四元数）时，机身坐标系重力方向应为 [0, 0, -1]
    upright_g = project_gravity_body((1.0, 0.0, 0.0, 0.0))
    np.testing.assert_allclose(upright_g, [0.0, 0.0, -1.0], atol=1e-9)

    # 向前俯仰 90 度（绕 +Y 轴转 +pi/2）时，世界 -Z 落到机身 +X 方向
    pitched_q = euler_xyz_to_quat_wxyz(0.0, math.pi / 2.0, 0.0)
    pitched_g = project_gravity_body(pitched_q)
    np.testing.assert_allclose(pitched_g, [1.0, 0.0, 0.0], atol=1e-7)


def test_trace_id_context_restores_cleanly() -> None:
    """校验 ContextVar 作用域追踪号嵌套与还原行为（对照 Java 25 ScopedValue）。"""
    outer = get_trace_id()
    with bind_trace_id("duck-run-01") as current:
        assert current == "duck-run-01"
        assert get_trace_id() == "duck-run-01"
    assert get_trace_id() == outer


def test_asset_manifest_and_workspace_paths(tmp_path: Path) -> None:
    """校验 SHA-256 清单序列化及根工作区路径探测。"""
    sample = tmp_path / "duck.xml"
    sample.write_text("<mujoco model='microduck_15dof'/>", encoding="utf-8")

    spec = build_default_microduck_spec()
    artifact = AssetArtifact.from_file(sample, tmp_path)
    manifest = MicroDuckExportManifest(
        robot_name=spec.robot_name,
        source_mode="procedural_placeholder",
        dof_count=spec.action_dim,
        joint_names=spec.joint_names,
        artifacts=(artifact,),
    )
    restored = MicroDuckExportManifest.model_validate_json(manifest.model_dump_json())
    assert restored.dof_count == 15
    assert restored.artifacts[0].relative_path == "duck.xml"
    assert len(restored.artifacts[0].sha256) == 64

    paths = resolve_workspace_paths()
    assert (paths.repo_root / "pyproject.toml").is_file()
    assert paths.py_lib_common_dir.name == "py_lib_common"
