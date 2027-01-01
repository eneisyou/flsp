# ==============================================================================
# 【文件定位】blend 个人 3D 肖像 Blender bpy 集成冒烟测试（blend/vmodel/e_sit/test_bpy_integration.py）
# ------------------------------------------------------------------------------
# - 所属层级：Python 重型环境集成测试层（SIT / `blend/vmodel/e_sit/`，标有 `@pytest.mark.bpy`）。
# - 【作用与原理】
#   在真实安装 `bpy` 的 Apple Silicon 本机环境中端到端验证五步肖像渲染流水线：
#   搭建黑·青·橙三点光棚、以低采样率渲染 2 帧透明 `.webp` 序列帧，并同时导出
#   `avatar_web.glb` 与桌面复查工程 `avatar_studio.blend`。
#   轻量 CI（`.github/workflows/put.yml`）通过 `-m "not bpy"` 自动跳过本测试。
# - 【调用链路】
#   * 本地执行：`cd blend && uv run pytest -m bpy`（前提已执行 `uv sync --extra blender`）；
#   * 被测源码：`blend/src/blend/avatar/pipeline.py`、`blend/src/blend/avatar/studio.py`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入 `Path` 标注 Pytest `tmp_path` 临时目录夹具。
from pathlib import Path

# 引入 Pytest 用于挂接自定义 `@pytest.mark.bpy` 环境标记。
import pytest

# 引入个人 3D 肖像流水线冻结配置对象与主控执行函数。
from blend.avatar import AvatarPipelineConfig, run_avatar_pipeline


# 【注解】@pytest.mark.bpy（来自 Pytest + `blend/pyproject.toml` `[tool.pytest.ini_options].markers`）：
#   1. 实际效果：为用例打上 `bpy` 标签，使 CI 命令 `pytest -m "not bpy"` 可精准跳过它，本地用 `-m bpy` 单独触发；
#   2. 等效写法：在函数体开头用 `pytest.importorskip("bpy")` 动态跳过（但无法按 `-m bpy` 分类筛选测试报告）；
#   3. 选择原因：与 `robot/` 的 `train` / `gpu` 标记体系保持一致，清晰区分零 GPU 的 PUT 与重型本机 SIT。
@pytest.mark.bpy
def test_bpy_placeholder_avatar_render_and_glb_export(
    # Pytest 内置临时沙盒目录夹具，承载本次低采样渲染产物与导出模型，测试完毕自动清理。
    tmp_path: Path,
) -> None:
    """真实调用 PyPI `bpy`：搭建黑·青·橙光棚，低采样渲染 2 帧 `.webp` 并同步导出 `.glb` 与 `.blend`。"""
    # 以极低分辨率（128×128）与采样数（4）跑通完整流水线，控制本地冒烟验证耗时。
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
    # 断言运行模式为内置占位胸像且导出帧数为 2。
    assert manifest.pipeline_mode == "placeholder"
    assert manifest.frame_count == 2
    # 断言 2 张透明 `.webp` 序列帧、精简 Web `.glb` 与 `.blend` 复查工程均已真实落盘。
    assert (tmp_path / "avatar" / "frames" / "frame_000.webp").is_file()
    assert (tmp_path / "avatar" / "frames" / "frame_001.webp").is_file()
    assert (tmp_path / "avatar" / "avatar_web.glb").is_file()
    assert (tmp_path / "avatar" / "avatar_studio.blend").is_file()
