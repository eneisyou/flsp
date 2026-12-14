# ==============================================================================
# 【文件定位】个人 3D 肖像业务子包导出（py_model_blend/src/py_model_blend/avatar/__init__.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `avatar` 业务子包门面。
# - 【作用与原理】
#   统一重新导出个人 3D 肖像流水线的配置类、渲染执行入口、WebP 转换函数、相机位姿模型、
#   四阶段叙事相机轨迹算法以及黑·青·橙电影光棚搭建函数。
# - 【调用链路】
#   * 上游实现：`py_model_blend/src/py_model_blend/avatar/pipeline.py` 与 `studio.py`；
#   * 下游消费方：`py_model_blend/src/py_model_blend/__init__.py`、`cli.py` 与
#     `py_model_blend/tests/{test_avatar,test_bpy_integration}.py`。
# ==============================================================================

# 导出肖像精修与批量渲染配置类、PNG 转 WebP 工具及完整执行流水线函数。
from py_model_blend.avatar.pipeline import (
    AvatarPipelineConfig,
    convert_png_frames_to_webp,
    run_avatar_pipeline,
)

# 导出单帧相机位姿模型、四阶段滚轮进度相机轨迹函数及三点光棚搭建函数。
from py_model_blend.avatar.studio import (
    CameraPose,
    compute_narrative_camera_pose,
    setup_cinematic_teal_orange_studio,
)

# 显式锁定 `py_model_blend.avatar` 公共导出清单，防止 Ruff 误报未使用导入（F401）。
__all__ = [
    "AvatarPipelineConfig",
    "CameraPose",
    "compute_narrative_camera_pose",
    "convert_png_frames_to_webp",
    "run_avatar_pipeline",
    "setup_cinematic_teal_orange_studio",
]
