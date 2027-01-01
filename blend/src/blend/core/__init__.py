# ==============================================================================
# 【文件定位】blend core 公共运行时底座导出入口（blend/src/blend/core/__init__.py）
# ------------------------------------------------------------------------------
# - 所属层级：blend 肖像工坊 -> `core` 公共底座门面层（方案 P-A：独立于 `robot/lib_common`）。
# - 【作用与原理】
#   集中重导出本工坊内部共用的 4 组基础能力，避免调用方写冗长的深层模块路径：
#   1. 链路日志：`bind_trace_id`、`configure_logging`、`get_trace_id`（见 `blend/src/blend/core/logging_config.py`）；
#   2. 导出清单与指纹：`AssetArtifact`、`AvatarExportManifest`、`compute_sha256`（见 `blend/src/blend/core/manifest.py`）；
#   3. 跨项目路径解析：`BlendPaths`、`resolve_blend_paths`（见 `blend/src/blend/core/paths.py`）；
#   4. 延迟导入的 Blender 渲染辅助：`import_bpy`、`reset_clean_scene`、`configure_cycles_renderer`、
#      `add_area_light`、`point_camera_at`（见 `blend/src/blend/core/runtime.py`；仅在真正调用时才 `import bpy`）。
# - 【调用链路】
#   * 上游调用方：`blend/src/blend/cli.py`、`blend/src/blend/avatar/{pipeline,studio}.py`
#     以及 `blend/vmodel/d_put/test_avatar.py`。
# ==============================================================================

# 导出基于 contextvars 的 trace_id 绑定与幂等日志初始化工具。
from blend.core.logging_config import bind_trace_id, configure_logging, get_trace_id

# 导出不可变资产产物记录、肖像导出清单模型及分块 SHA-256 指纹函数。
from blend.core.manifest import AssetArtifact, AvatarExportManifest, compute_sha256

# 导出 blend/ 内部目录与跨项目 React 静态帧目标目录解析工具。
from blend.core.paths import BlendPaths, resolve_blend_paths

# 导出延迟导入 bpy 的场景清理、Cycles Metal GPU 配置与通用灯光相机工具。
from blend.core.runtime import (
    add_area_light,
    configure_cycles_renderer,
    import_bpy,
    point_camera_at,
    reset_clean_scene,
)

# 显式声明对外公共导出白名单，按字母序排列（对齐 Ruff RUF022 规范）。
__all__ = [
    "AssetArtifact",
    "AvatarExportManifest",
    "BlendPaths",
    "add_area_light",
    "bind_trace_id",
    "compute_sha256",
    "configure_cycles_renderer",
    "configure_logging",
    "get_trace_id",
    "import_bpy",
    "point_camera_at",
    "reset_clean_scene",
    "resolve_blend_paths",
]
