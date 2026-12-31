# ==============================================================================
# 【文件定位】个人 3D 肖像子包单元测试（py_model_blend/vmodel/d_put/test_avatar.py）
# ------------------------------------------------------------------------------
# - 所属层级：Python 单元测试层（PUT / `py_model_blend/vmodel/d_put/`），完全不依赖 `bpy`，
#   在 `.github/workflows/put.yml` 轻量 CI 环境中每次必跑。
# - 【作用与原理】
#   包含 2 条纯 Python 单元测试：
#   1. `test_narrative_camera_trajectory_covers_four_stages`：抽检 Stage 1（`0.0`）、Stage 2（`0.90`）
#      与 Stage 4（`2.50`）三个关键滚轮进度，验证首屏居中、特写焦距放大与分屏右移注视点停靠效果；
#   2. `test_convert_png_frames_to_webp`：用 Pillow 生成 `64×64` RGBA 透明测试帧并调用
#      `convert_png_frames_to_webp`，验证 `.webp` 输出命名与非空字节数。
# - 【调用链路】
#   * 被测模块：`py_model_blend/src/py_model_blend/avatar/{studio,pipeline}.py`；
#   * 触发方：本地 `uv run pytest` 与 `.github/workflows/put.yml`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入 `Path` 类型标注 Pytest `tmp_path` 临时目录夹具。
from pathlib import Path

# 引入 Pillow `Image` 用于合成内存测试 PNG 图像。
from PIL import Image

# 从 `py_model_blend.avatar` 公共入口导入待测的四阶段相机轨迹函数与 WebP 转码函数。
from py_model_blend.avatar import compute_narrative_camera_pose, convert_png_frames_to_webp


def test_narrative_camera_trajectory_covers_four_stages() -> None:
    """校验四阶段相机轨迹：Stage 1 居中、Stage 2 推近长焦环绕、Stage 4 注视点右移使人物停靠左侧 28%。"""
    # 采样三个代表性叙事进度：首屏起点 `0.0`、特写环绕中段 `0.90`、分屏常驻阶段 `2.50`。
    p0 = compute_narrative_camera_pose(0.0)
    p2 = compute_narrative_camera_pose(0.90)
    p4 = compute_narrative_camera_pose(2.50)

    # 断言首屏注视点水平居中（`x == 0.0`）、特写阶段焦距大于首屏（`68 > 55`）、分屏阶段注视点明显右偏（`0.34 > 0.25`）。
    assert p0.target[0] == 0.0
    assert p2.lens_mm > p0.lens_mm
    assert p4.target[0] > 0.25


def test_convert_png_frames_to_webp(
    # Pytest 内置临时沙盒目录夹具，用于存放输入 PNG 与输出 WebP，测试完毕自动回收。
    tmp_path: Path,
) -> None:
    """校验 Pillow 批量 PNG → WebP（保留 RGBA 通道）压缩流程与输出文件命名。"""
    # 在临时目录创建单张 `64×64` 深海青 RGBA 测试 PNG 帧。
    png_dir = tmp_path / "png"
    webp_dir = tmp_path / "webp"
    png_dir.mkdir()
    Image.new("RGBA", (64, 64), (30, 122, 130, 255)).save(png_dir / "frame_000.png")

    # 执行批量转码并断言恰好输出 1 个同名 `.webp` 文件且文件大小大于 0 字节。
    outputs = convert_png_frames_to_webp(png_dir, webp_dir, quality=85)
    assert len(outputs) == 1
    assert outputs[0].name == "frame_000.webp"
    assert outputs[0].stat().st_size > 0
