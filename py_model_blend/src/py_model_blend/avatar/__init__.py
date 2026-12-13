# ==============================================================================
# 【文件定位】个人 3D 肖像业务子包导出（py_model_blend/src/py_model_blend/avatar/__init__.py）
# ==============================================================================

from py_model_blend.avatar.pipeline import (
    AvatarPipelineConfig,
    convert_png_frames_to_webp,
    run_avatar_pipeline,
)
from py_model_blend.avatar.studio import (
    CameraPose,
    compute_narrative_camera_pose,
    setup_cinematic_teal_orange_studio,
)

__all__ = [
    "AvatarPipelineConfig",
    "CameraPose",
    "compute_narrative_camera_pose",
    "convert_png_frames_to_webp",
    "run_avatar_pipeline",
    "setup_cinematic_teal_orange_studio",
]
