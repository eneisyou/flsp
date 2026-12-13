# ==============================================================================
# 【文件定位】真实 Blender bpy 集成冒烟测试（py_model_blend/tests/test_bpy_integration.py）
# ------------------------------------------------------------------------------
# - 【作用与原理】标记为 `@pytest.mark.bpy`，覆盖 `avatar` 与 `microduck` 两大子包的真实 `bpy` 执行路径。
# ==============================================================================

from __future__ import annotations

from pathlib import Path

import pytest

from py_model_blend.avatar import AvatarPipelineConfig, run_avatar_pipeline
from py_model_blend.microduck import MicroDuckPipelineConfig, run_microduck_pipeline


@pytest.mark.bpy
def test_bpy_placeholder_avatar_render_and_glb_export(tmp_path: Path) -> None:
    """真实调用 PyPI bpy：搭建黑青橙摄影棚，低采样渲染 2 帧 WebP 并导出 .glb 与 .blend。"""
    manifest = run_avatar_pipeline(
        AvatarPipelineConfig(
            output_dir=tmp_path / "avatar",
            frame_count=2,
            resolution=(128, 128),
            samples=4,
            export_web_glb=True,
            save_blend_file=True,
        )
    )
    assert manifest.pipeline_mode == "placeholder"
    assert manifest.frame_count == 2
    assert (tmp_path / "avatar" / "frames" / "frame_000.webp").is_file()
    assert (tmp_path / "avatar" / "frames" / "frame_001.webp").is_file()
    assert (tmp_path / "avatar" / "avatar_web.glb").is_file()
    assert (tmp_path / "avatar" / "avatar_studio.blend").is_file()


@pytest.mark.bpy
def test_bpy_microduck_placeholder_blend_snapshot(tmp_path: Path) -> None:
    """真实调用 PyPI bpy：校验 `microduck` 子包导出 15-DoF MJCF。"""
    manifest = run_microduck_pipeline(
        MicroDuckPipelineConfig(
            raw_mesh_dir=tmp_path / "empty",
            output_dir=tmp_path / "mjcf",
            save_blend_file=False,
        )
    )
    assert manifest.dof_count == 15
    assert (tmp_path / "mjcf" / "duck.xml").is_file()
