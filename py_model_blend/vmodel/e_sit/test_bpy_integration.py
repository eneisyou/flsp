# ==============================================================================
# 【文件定位】Blender bpy 集成冒烟测试（py_model_blend/vmodel/e_sit/test_bpy_integration.py）
# ------------------------------------------------------------------------------
# - 所属层级：Python 重型环境集成测试层（标有 `@pytest.mark.bpy`），由根目录 `pyproject.toml`
#   注册该标记；轻量 CI 执行 `uv run pytest -m "not bpy and not train and not gpu"` 时会自动跳过，
#   在本机安装 `[blender]` 可选组后可通过 `uv run pytest -m bpy` 手动验证。
# - 【作用与原理】
#   包含 2 条标记为 `bpy` 的流水线冒烟用例：
#   1. `test_bpy_placeholder_avatar_render_and_glb_export`：真实调用 PyPI `bpy` 搭建黑·青·橙
#      电影光棚、以 `128×128` 低分辨率和 `4` 采样快速渲染 2 帧透明 `.webp`，并同步导出
#      `avatar_web.glb` 与 `avatar_studio.blend`；
#   2. `test_bpy_microduck_placeholder_blend_snapshot`：在同一测试模块中运行 `microduck` 占位导出
#      （注意本用例显式传入 `save_blend_file=False` 与空 `raw_mesh_dir`，走纯 Python 占位分支快速核验
#      `dof_count == 15` 与 `duck.xml` 生成，并不触发 `.blend` 写入）。
# - 【调用链路】
#   * 被测模块：`py_model_blend/src/py_model_blend/avatar/pipeline.py` 与
#     `py_model_blend/src/py_model_blend/microduck/pipeline.py`；
#   * 标记声明源：根目录 `pyproject.toml` `[tool.pytest.ini_options].markers`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入 `Path` 类型标注 Pytest `tmp_path` 临时目录夹具。
from pathlib import Path

# 引入 Pytest 框架，用于挂接 `@pytest.mark.bpy` 自定义测试环境标记。
import pytest

# 导入两条 3D 资产流水线的配置类与执行函数。
from py_model_blend.avatar import AvatarPipelineConfig, run_avatar_pipeline
from py_model_blend.microduck import MicroDuckPipelineConfig, run_microduck_pipeline


# 【注解】@pytest.mark.bpy（由根目录 `pyproject.toml` 注册的自定义 Pytest 标记装饰器）：
#   1. 实际效果：为当前测试函数打上 `bpy` 标签，使命令行 `-m "not bpy ..."` 可将其排除在无 Blender 的 CI 之外，
#      而在安装了 `[blender]` 的本机可通过 `-m bpy` 精准筛选执行；
#   2. 等效写法：使用 `@pytest.mark.skipif(not importlib.util.find_spec("bpy"), reason=...)` 动态跳过；
#   3. 选择原因：用声明式标记搭配根目录 `markers` 白名单，可与 `train`/`gpu`/`slow` 统一在 CLI 组合筛选，且避免静默跳过掩盖环境缺失。
@pytest.mark.bpy
def test_bpy_placeholder_avatar_render_and_glb_export(
    # Pytest 内置临时沙盒目录夹具，承载本次低采样渲染产物与导出模型，测试后自动销毁。
    tmp_path: Path,
) -> None:
    """真实调用 PyPI `bpy`：搭建黑·青·橙光棚，低采样渲染 2 帧 `.webp` 并同步导出 `.glb` 与 `.blend`。"""
    # 使用极小画幅 `128×128` 和最低采样 `4` 控制耗时在数秒内，完整覆盖 Cycles 渲染、WebP 转码与双格式导出。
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
    # 断言进入占位胸像模式、产出 2 帧 WebP，且 `avatar_web.glb` 与 `avatar_studio.blend` 均实际落盘。
    assert manifest.pipeline_mode == "placeholder"
    assert manifest.frame_count == 2
    assert (tmp_path / "avatar" / "frames" / "frame_000.webp").is_file()
    assert (tmp_path / "avatar" / "frames" / "frame_001.webp").is_file()
    assert (tmp_path / "avatar" / "avatar_web.glb").is_file()
    assert (tmp_path / "avatar" / "avatar_studio.blend").is_file()


# 【注解】@pytest.mark.bpy：归类进 `bpy` 集成套件，与上方肖像渲染冒烟用例一同在本地 `-m bpy` 模式下执行。
@pytest.mark.bpy
def test_bpy_microduck_placeholder_blend_snapshot(
    # Pytest 内置临时沙盒目录夹具，用于隔离写入本次测试的 `duck.xml` 等产物。
    tmp_path: Path,
) -> None:
    """校验 `microduck` 子包在无外部 STL 且 `save_blend_file=False` 时可正常导出 15-DoF `duck.xml`。"""
    # 传入不存在的 `empty` 目录并关闭 `.blend` 保存，验证占位模式下能稳定产出 15 自由度 MJCF 文件。
    manifest = run_microduck_pipeline(
        MicroDuckPipelineConfig(
            raw_mesh_dir=tmp_path / "empty",
            output_dir=tmp_path / "mjcf",
            save_blend_file=False,
        )
    )
    # 断言自由度数为 15 且本体 XML 文件成功写入。
    assert manifest.dof_count == 15
    assert (tmp_path / "mjcf" / "duck.xml").is_file()
