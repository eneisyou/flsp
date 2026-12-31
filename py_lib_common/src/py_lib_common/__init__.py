# ==============================================================================
# 【文件定位】py_lib_common 包公共导出入口（py_lib_common/src/py_lib_common/__init__.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共底座顶层门面（Barrel File / Public API Facade）。
# - 【作用与原理】
#   将本包内部 5 个子模块（`asset_manifest`、`logging_config`、`math3d`、`microduck_spec`、
#   `paths`）中最常跨模块引用的类、常量与工具函数集中重新导出，并通过显式 `__all__` 锁定
#   对外公开 API 清单，使下游包只需 `from py_lib_common import ...` 即可完成导入，无需强耦合
#   内部子文件拆分结构。
# - 【调用链路】
#   * 上游内部实现模块：`py_lib_common/src/py_lib_common/{asset_manifest,logging_config,math3d,microduck_spec,paths}.py`；
#   * 下游消费方：`py_model_blend/src/py_model_blend/`（`cli.py`、`avatar/pipeline.py`、`microduck/{mjcf,pipeline}.py`）、
#     `py_algo_duckrl/src/py_algo_duckrl/`（`cli.py`、`sim/{model_check,play,vec_env}.py`、
#     `training/{colab_launcher,export,ppo}.py`）以及三包 `vmodel/d_put/` 与 `vmodel/e_sit/` 下的测试。
# ==============================================================================

# 导出资产产物记录、肖像/MicroDuck 清单模型及流式 SHA-256 计算函数（定义于 `py_lib_common/src/py_lib_common/asset_manifest.py`）。
from py_lib_common.asset_manifest import (
    AssetArtifact,
    AvatarExportManifest,
    MicroDuckExportManifest,
    compute_sha256,
)

# 导出基于 `ContextVar` 的链路追踪号读写、作用域绑定与统一日志初始化函数（定义于 `py_lib_common/src/py_lib_common/logging_config.py`）。
from py_lib_common.logging_config import bind_trace_id, configure_logging, get_trace_id

# 导出右手 Z-Up 坐标系与 `(w, x, y, z)` 四元数数学转换及重力投影函数（定义于 `py_lib_common/src/py_lib_common/math3d.py`）。
from py_lib_common.math3d import (
    euler_xyz_to_quat_wxyz,
    normalize_quat_wxyz,
    project_gravity_body,
    quat_wxyz_to_euler_xyz,
    quat_wxyz_to_rotmat,
)

# 导出 MicroDuck 15-DoF 机器人唯一事实来源常量、模型类与默认规格工厂（定义于 `py_lib_common/src/py_lib_common/microduck_spec.py`）。
from py_lib_common.microduck_spec import (
    MICRODUCK_JOINT_NAMES,
    BodySpec,
    JointGroup,
    JointSpec,
    MicroDuckSpec,
    ObservationSlice,
    build_default_microduck_spec,
)

# 导出跨环境工作区路径视图类与统一解析函数（定义于 `py_lib_common/src/py_lib_common/paths.py`）。
from py_lib_common.paths import WorkspacePaths, resolve_workspace_paths

# 【规则级别】《工程规范》显式声明公共导出符号清单：
#   1. 控制 `from py_lib_common import *` 的导出范围；
#   2. 向 Ruff / IDE 类型检查器明确这些导入并非“未使用导入（F401）”，而是有意对外再导出的公共接口。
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
