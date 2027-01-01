# ==============================================================================
# 【文件定位】个人 3D 肖像业务子包导出（blend/src/blend/avatar/__init__.py）
# ------------------------------------------------------------------------------
# - 所属层级：blend 肖像工坊 -> `avatar` 业务子包门面层。
# - 【作用与原理】
#   集中重导出个人 3D 肖像精修与电影光棚渲染的核心 API，方便 `cli.py` 与单元测试
#   以扁平路径 `from blend.avatar import ...` 导入，屏蔽内部文件拆分细节。
# - 【调用链路】
#   * 内部实现：`blend/src/blend/avatar/pipeline.py`（五步渲染与 WebP 压缩）、
#     `blend/src/blend/avatar/studio.py`（四阶段相机轨迹与黑·青·橙三点光棚）；
#   * 上游调用方：`blend/src/blend/cli.py`、`blend/vmodel/d_put/test_avatar.py`、
#     `blend/vmodel/e_sit/test_bpy_integration.py`。
# ==============================================================================

# 导出肖像流水线冻结配置、PNG 转 WebP 工具与五步主控入口函数。
from blend.avatar.pipeline import (
    AvatarPipelineConfig,
    convert_png_frames_to_webp,
    run_avatar_pipeline,
)

# 导出相机位姿数据类、四阶段单轴叙事轨迹计算函数与黑·青·橙光棚搭建函数。
from blend.avatar.studio import (
    CameraPose,
    compute_narrative_camera_pose,
    setup_cinematic_teal_orange_studio,
)

# 显式声明公开导出符号清单（按字母序排列对齐 Ruff RUF022）。
__all__ = [
    "AvatarPipelineConfig",
    "CameraPose",
    "compute_narrative_camera_pose",
    "convert_png_frames_to_webp",
    "run_avatar_pipeline",
    "setup_cinematic_teal_orange_studio",
]
