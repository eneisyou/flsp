# ==============================================================================
# 【文件定位】py_model_blend 顶层门面导出（py_model_blend/src/py_model_blend/__init__.py）
# ------------------------------------------------------------------------------
# - 【作用与原理】聚合导出 `avatar` 与 `microduck` 两大子包的公共 API，外部调用方既可从顶层导入，
#   也可按领域精确导入 `py_model_blend.avatar` / `py_model_blend.microduck` / `py_model_blend.core`。
# ==============================================================================

from py_model_blend.avatar import (
    AvatarPipelineConfig,
    CameraPose,
    compute_narrative_camera_pose,
    convert_png_frames_to_webp,
    run_avatar_pipeline,
)
from py_model_blend.microduck import (
    MeshMapping,
    MicroDuckPipelineConfig,
    build_microduck_mjcf_xml,
    build_scene_mjcf_xml,
    run_microduck_pipeline,
    write_microduck_mjcf_bundle,
)

__all__ = [
    "AvatarPipelineConfig",
    "CameraPose",
    "MeshMapping",
    "MicroDuckPipelineConfig",
    "build_microduck_mjcf_xml",
    "build_scene_mjcf_xml",
    "compute_narrative_camera_pose",
    "convert_png_frames_to_webp",
    "run_avatar_pipeline",
    "run_microduck_pipeline",
    "write_microduck_mjcf_bundle",
]
