# ==============================================================================
# 【文件定位】MicroDuck 15-DoF 资产子包导出（robot/model/src/robot_model/__init__.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> `microduck` 机器人资产子包门面。
# - 【作用与原理】
#   统一重新导出纯 Python MuJoCo MJCF 生成器（`mjcf.py`）与 Blender 外部网格二次加工流水线
#   （`pipeline.py`）的公共模型和入口函数，支持在无 `bpy` 环境下直接生成或测试 MJCF 契约。
# - 【调用链路】
#   * 上游实现：`robot/model/src/robot_model/{mjcf,pipeline}.py`；
#   * 下游消费方：`blend/src/blend/__init__.py`、`cli.py` 与
#     `robot_model/put/{test_microduck,test_bpy_integration}.py`。
# ==============================================================================

# 导出视觉/碰撞网格映射模型、本体/场景 XML 生成函数与成套写盘函数（纯 Python，零 `bpy` 依赖）。
from robot_model.mjcf import (
    MeshMapping,
    build_microduck_mjcf_xml,
    build_scene_mjcf_xml,
    write_microduck_mjcf_bundle,
)

# 导出 MicroDuck 导出配置类、外部部件扫描函数与流水线总入口。
from robot_model.pipeline import (
    MicroDuckPipelineConfig,
    discover_raw_body_meshes,
    run_microduck_pipeline,
)

# 显式锁定 `robot_model` 公共导出符号表，防止 Ruff 误报未使用导入（F401）。
__all__ = [
    "MeshMapping",
    "MicroDuckPipelineConfig",
    "build_microduck_mjcf_xml",
    "build_scene_mjcf_xml",
    "discover_raw_body_meshes",
    "run_microduck_pipeline",
    "write_microduck_mjcf_bundle",
]
