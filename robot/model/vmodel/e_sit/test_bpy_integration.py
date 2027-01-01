# ==============================================================================
# 【文件定位】robot_model MicroDuck 15-DoF 网格加工 Blender bpy 集成测试（robot/model/vmodel/e_sit/test_bpy_integration.py）
# ------------------------------------------------------------------------------
# - 所属层级：Python 重型环境集成测试层（SIT / `robot/model/vmodel/e_sit/`，标有 `@pytest.mark.bpy`）。
# - 【作用与原理】
#   标记为 `@pytest.mark.bpy`，在轻量 CI（`put.yml`）中通过 `-m "not bpy"` 自动跳过；
#   本机安装 `[blender]` 后可执行 `cd robot && uv run pytest -m bpy`，验证无外部 STL 场景下
#   `robot_model` 流水线仍能稳定导出 15-DoF `duck.xml`。
# - 【调用链路】
#   * 本地执行：`cd robot && uv run pytest -m bpy`；
#   * 被测源码：`robot/model/src/robot_model/pipeline.py`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入 `Path` 标注 Pytest `tmp_path` 临时沙盒目录夹具。
from pathlib import Path

# 引入 Pytest 用于挂接自定义 `@pytest.mark.bpy` 环境标记。
import pytest

# 引入 MicroDuck 模型流水线冻结配置对象与执行入口。
from robot_model import MicroDuckPipelineConfig, run_microduck_pipeline


# 【注解】@pytest.mark.bpy（来自 Pytest + `robot/pyproject.toml` `[tool.pytest.ini_options].markers`）：
#   1. 实际效果：为用例打上 `bpy` 标签，使 CI 命令 `pytest -m "not bpy and not train and not gpu"` 精准跳过；
#   2. 等效写法：函数体内调用 `pytest.importorskip("bpy")` 动态跳过（但无法按 `-m bpy` 精确分组筛选）；
#   3. 选择原因：与 `blend/` 及 `robot/` 中 `train`、`gpu`、`slow` 标记体系保持一致。
@pytest.mark.bpy
def test_bpy_microduck_placeholder_blend_snapshot(
    # Pytest 内置临时沙盒目录夹具，用于隔离写入本次生成的 MJCF，测试结束自动清理。
    tmp_path: Path,
) -> None:
    """校验 `robot_model` 在无外部 STL 且 `save_blend_file=False` 时可正常导出 15-DoF `duck.xml`。"""
    # 指定空零件目录触发占位模式，并输出到沙盒子目录 `mjcf/` 避免污染真实工作区资产。
    manifest = run_microduck_pipeline(
        MicroDuckPipelineConfig(
            raw_mesh_dir=tmp_path / "empty",
            output_dir=tmp_path / "mjcf",
            save_blend_file=False,
        )
    )
    # 断言导出的驱动自由度严格等于 MicroDuck 契约值 15。
    assert manifest.dof_count == 15
    # 断言核心 MJCF 机器人本体定义文件已成功落盘。
    assert (tmp_path / "mjcf" / "duck.xml").is_file()
