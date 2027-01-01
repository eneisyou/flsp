# ==============================================================================
# 【文件定位】robot_model 可选 Blender 运行时辅助模块（robot/model/src/robot_model/blender_runtime.py）
# ------------------------------------------------------------------------------
# - 所属层级：robot/model -> 底层 Blender `bpy` 延迟导入与场景重置辅助层（方案 P-A：零 `blend/` 依赖）。
# - 【作用与原理】
#   将 `import bpy` 延迟到真正需要加工外部网格或导出 `.blend` 快照的函数内部，
#   使 `robot_model` 在未安装 `[blender]` 可选组的轻量 CI 环境中仍可正常导入并跑通纯 MJCF 导出单测。
# - 【调用链路】
#   * 调用方：`robot/model/src/robot_model/cli.py`（`check-env` 子命令）与
#     `robot/model/src/robot_model/pipeline.py`（外部 STL/OBJ/GLB 加工与 `.blend` 快照导出）。
# - 【避坑提醒】
#   PyPI `bpy 5.x` 强绑定 Python 3.13，且切勿在模块顶层直接 `import bpy`，否则 CI 会直接报 `ModuleNotFoundError`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入 `Any` 标注无官方类型存根的 `bpy` 动态运行时模块与场景对象。
from typing import Any


def import_bpy() -> Any:
    """【作用与原理】按需导入 PyPI `bpy` 模块；未安装 `[blender]` 可选组时抛出带修复指令的清晰中文异常。"""
    try:
        # 延迟导入 Blender Python API，仅在真正需要 Blender 内核时触发加载。
        import bpy  # type: ignore[import-not-found]
    except ImportError as exc:
        # 捕获缺失依赖异常并转换为带准确安装命令的 RuntimeError，方便本机开发者一键修复。
        raise RuntimeError(
            "当前环境未安装 Blender Python 模块 `bpy`。\n"
            "请在 robot/ 目录确认 Python 版本为 3.13，并执行：\n"
            "  uv sync --all-packages --extra blender"
        ) from exc
    # 返回已成功加载的 `bpy` 模块对象。
    return bpy


def reset_clean_scene(
    # 由 `import_bpy()` 返回的 Blender `bpy` 运行时模块对象。
    bpy: Any,
) -> Any:
    """【作用与原理】重置为空白 Blender 场景，防止上一轮导入的零件网格、默认立方体或相机残留污染本次导出。"""
    # 使用官方工厂空设置重置整个 `.blend` 内存数据块（连默认 Cube/Light/Camera 一并清除）。
    bpy.ops.wm.read_factory_settings(use_empty=True)
    # 返回干净的新建当前场景对象供调用方挂载几何与导出。
    return bpy.context.scene
