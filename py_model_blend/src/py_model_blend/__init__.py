# ==============================================================================
# 【文件定位】py_model_blend 顶层门面导出（py_model_blend/src/py_model_blend/__init__.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂顶层公共导出层（Public API Facade）。
# - 【作用与原理】
#   聚合重新导出 `avatar`（个人 3D 肖像渲染）与 `microduck`（MicroDuck 15-DoF MJCF 导出）
#   两个业务子包的核心配置类、数据模型与执行函数，并通过 `__all__` 固定对外公共接口；
#   所有导出项均采用延迟导入 `bpy` 的安全设计，在未安装 Blender 的 CI 环境中导入本包绝不会报错。
# - 【调用链路】
#   * 上游子包入口：`py_model_blend/src/py_model_blend/avatar/__init__.py` 与
#     `py_model_blend/src/py_model_blend/microduck/__init__.py`；
#   * 下游消费方：外部脚本或测试可直接 `from py_model_blend import ...`，也可按子领域导入
#     `py_model_blend.avatar`、`py_model_blend.microduck` 或 `py_model_blend.core`。
# ==============================================================================

# 导出个人 3D 肖像流水线的配置类、相机位姿模型、四阶段轨迹计算、PNG 转 WebP 函数与总入口。
from py_model_blend.avatar import (
    AvatarPipelineConfig,
    CameraPose,
    compute_narrative_camera_pose,
    convert_png_frames_to_webp,
    run_avatar_pipeline,
)

# 导出 MicroDuck 15-DoF 流水线的网格映射模型、配置类、MJCF 生成函数与总入口。
from py_model_blend.microduck import (
    MeshMapping,
    MicroDuckPipelineConfig,
    build_microduck_mjcf_xml,
    build_scene_mjcf_xml,
    run_microduck_pipeline,
    write_microduck_mjcf_bundle,
)

# 【规则级别】《工程规范》显式声明顶层公共导出符号清单，防止 Ruff 误报未使用导入（F401）并约束 `*` 导入范围。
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
