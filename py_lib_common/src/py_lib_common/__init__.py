# ==============================================================================
# 【文件定位】py_lib_common 包公共导出入口（py_lib_common/src/py_lib_common/__init__.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共库顶层门面。
# - 【作用与原理】
#   对外统一暴露机器人 15-DoF 契约、资产清单、路径解析、3D 数学工具与上下文追踪日志，
#   让下游 `py_model_blend` 与 `py_algo_duckrl` 无需关心内部模块细节即可直接按语义导入。
# ==============================================================================

from py_lib_common.asset_manifest import (
    AssetArtifact,
    AvatarExportManifest,
    MicroDuckExportManifest,
    compute_sha256,
)
from py_lib_common.logging_config import bind_trace_id, configure_logging, get_trace_id
from py_lib_common.math3d import (
    euler_xyz_to_quat_wxyz,
    normalize_quat_wxyz,
    project_gravity_body,
    quat_wxyz_to_euler_xyz,
    quat_wxyz_to_rotmat,
)
from py_lib_common.microduck_spec import (
    MICRODUCK_JOINT_NAMES,
    BodySpec,
    JointGroup,
    JointSpec,
    MicroDuckSpec,
    ObservationSlice,
    build_default_microduck_spec,
)
from py_lib_common.paths import WorkspacePaths, resolve_workspace_paths

__all__ = [
    "MICRODUCK_JOINT_NAMES",
    "AssetArtifact",
    "AvatarExportManifest",
    "BodySpec",
    "JointGroup",
    "JointSpec",
    "MicroDuckExportManifest",
    "MicroDuckSpec",
    "ObservationSlice",
    "WorkspacePaths",
    "bind_trace_id",
    "build_default_microduck_spec",
    "compute_sha256",
    "configure_logging",
    "euler_xyz_to_quat_wxyz",
    "get_trace_id",
    "normalize_quat_wxyz",
    "project_gravity_body",
    "quat_wxyz_to_euler_xyz",
    "quat_wxyz_to_rotmat",
    "resolve_workspace_paths",
]
