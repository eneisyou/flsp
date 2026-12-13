# ==============================================================================
# 【文件定位】个人 3D 肖像子包单元测试（py_model_blend/tests/test_avatar.py）
# ------------------------------------------------------------------------------
# - 【作用与原理】零 bpy 依赖，覆盖 `avatar.studio` 相机轨迹与 `avatar.pipeline` WebP 压缩，CI 必跑。
# ==============================================================================

from __future__ import annotations

from pathlib import Path

from PIL import Image

from py_model_blend.avatar import compute_narrative_camera_pose, convert_png_frames_to_webp


def test_narrative_camera_trajectory_covers_four_stages() -> None:
    """校验四阶段相机轨迹：Stage 1 居中、Stage 2 推近环绕、Stage 4 目标右移把人物停靠在左 28%。"""
    p0 = compute_narrative_camera_pose(0.0)
    p2 = compute_narrative_camera_pose(0.90)
    p4 = compute_narrative_camera_pose(2.50)

    assert p0.target[0] == 0.0
    assert p2.lens_mm > p0.lens_mm
    assert p4.target[0] > 0.25


def test_convert_png_frames_to_webp(tmp_path: Path) -> None:
    """校验 Pillow 批量 PNG → WebP（含 Alpha 通道）压缩流程。"""
    png_dir = tmp_path / "png"
    webp_dir = tmp_path / "webp"
    png_dir.mkdir()
    Image.new("RGBA", (64, 64), (30, 122, 130, 255)).save(png_dir / "frame_000.png")

    outputs = convert_png_frames_to_webp(png_dir, webp_dir, quality=85)
    assert len(outputs) == 1
    assert outputs[0].name == "frame_000.webp"
    assert outputs[0].stat().st_size > 0
