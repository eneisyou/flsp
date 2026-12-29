# ==============================================================================
# 【文件定位】Blender 公共运行时子包导出（py_model_blend/src/py_model_blend/core/__init__.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `core` 公共底座子包门面。
# - 【作用与原理】
#   统一重新导出 `py_model_blend/src/py_model_blend/core/runtime.py` 中面向 `avatar` 与 `microduck`
#   两条流水线复用的 5 个 Blender 运行时工具函数，屏蔽底层模块路径。
# - 【调用链路】
#   * 上游实现：`py_model_blend/src/py_model_blend/core/runtime.py`；
#   * 下游消费方：`py_model_blend/src/py_model_blend/cli.py`、`avatar/studio.py`、
#     `avatar/pipeline.py` 与 `microduck/pipeline.py`。
# ==============================================================================

# 导出 `bpy` 延迟导入、空场景重置、Cycles Metal GPU 配置、面光源创建与相机对准工具函数。
from py_model_blend.core.runtime import (
    add_area_light,
    configure_cycles_renderer,
    import_bpy,
    point_camera_at,
    reset_clean_scene,
)

# 显式锁定 `py_model_blend.core` 对外公开符号清单，防止 Ruff 误报未使用导入（F401）。
__all__ = [
    "add_area_light",
    "configure_cycles_renderer",
    "import_bpy",
    "point_camera_at",
    "reset_clean_scene",
]
