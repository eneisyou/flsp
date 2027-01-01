# ==============================================================================
# 【文件定位】robot_model MicroDuck 资产工坊 CLI 入口（robot/model/src/robot_model/cli.py）
# ------------------------------------------------------------------------------
# - 所属层级：robot/model -> Typer CLI 薄调度层（方案 P-A：仅包含机器人建模与 MJCF 导出命令，不含个人肖像命令）。
# - 【作用与原理】
#   提供两个命令：
#   1. `check-env`：按需检测当前虚拟环境是否已安装 PyPI `bpy` 并打印其版本号；
#   2. `microduck`：组装不可变 `MicroDuckPipelineConfig`，调用 `run_microduck_pipeline()` 生成
#      严格对齐 15-DoF 契约的 `duck.xml`、`scene.xml` 与 `manifest.json`。
# - 【调用链路】
#   * CLI 入口注册：`robot/model/pyproject.toml` `[project.scripts]` 中的 `robot-model = "robot_model.cli:app"`；
#   * 下游调用：`robot/lib_common/src/robot_common/logging_config.py`、
#     `robot/model/src/robot_model/{blender_runtime,pipeline}.py`。
# - 【高频命令速查（在 robot/ 目录执行）】
#   uv run robot-model check-env
#   uv run robot-model microduck
#   uv run robot-model microduck --unit-scale 0.001 --save-blend
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入跨平台路径对象 `Path`，供 Typer 自动解析目录参数。
from pathlib import Path

# 引入 `Annotated`，按 Typer 现代写法将类型标注与选项帮助元信息绑定。
from typing import Annotated

# 引入 Typer 命令行框架，自动生成类型校验与中文 `--help` 输出。
import typer

# 引入 `robot_common` 统一的链路追踪绑定上下文与幂等日志初始化工具。
from robot_common import bind_trace_id, configure_logging

# 引入延迟导入 `bpy` 辅助函数（未装 `--extra blender` 时抛出带修复命令的中文异常）。
from robot_model.blender_runtime import import_bpy

# 引入 MicroDuck 资产导出冻结配置与主执行流水线（定义于 `robot/model/src/robot_model/pipeline.py`）。
from robot_model.pipeline import MicroDuckPipelineConfig, run_microduck_pipeline

# 创建 `robot-model` 顶层 CLI 应用；`no_args_is_help=True` 让无参数调用时直接展示帮助信息。
app = typer.Typer(
    name="robot-model",
    help="MicroDuck 15-DoF 外部网格二次加工（可选 bpy）与 MuJoCo MJCF 导出工坊",
    no_args_is_help=True,
)


# 【注解】@app.command("check-env")（来自 Typer）：
#   1. 实际效果：将函数注册为 `robot-model check-env` 子命令；
#   2. 等效写法：底层等价于 Click `@click.command("check-env")`（Typer 额外支持 Python 类型提示解析）；
#   3. 选择原因：与 `blend` 及 `duckrl` 保持完全一致的 CLI 框架与用户体验。
@app.command("check-env")
def check_env() -> None:
    """检查当前环境是否已正确安装 PyPI `bpy` 及其版本号。"""
    # 按需延迟导入 `bpy`，未安装时给出清晰的安装指引。
    bpy = import_bpy()
    # 输出当前就绪的 Blender 运行时版本字符串。
    typer.echo(f"Blender bpy 就绪：version={bpy.app.version_string}")


# 【注解】@app.command("microduck")（效果：注册 `microduck` 子命令；等效写法：Click command；选择原因：原生支持 Annotated 参数说明）。
@app.command("microduck")
def build_microduck(
    # 可选外部 MicroDuck 零件目录；留空时默认探测 `robot/model/assets/raw/microduck`，无文件则走 15-DoF 占位几何模式。
    raw_mesh_dir: Annotated[
        Path | None,
        typer.Option(
            help="外部 MicroDuck 零件目录（<body_name>.stl/.obj/.glb）；留空则走 15-DoF 占位生成"
        ),
    ] = None,
    # 可选 MJCF 输出目录；留空时默认直写 `robot/duckrl/assets/microduck` 供仿真与训练直接加载。
    output_dir: Annotated[
        Path | None,
        typer.Option(help="MJCF 输出目录（默认直写 robot/duckrl/assets/microduck）"),
    ] = None,
    # CAD 网格导出单位缩放系数（很多 CAD 默认导出毫米单位，转 MuJoCo 标准米制需传 `0.001`）。
    unit_scale: Annotated[
        float,
        typer.Option(help="CAD 单位缩放系数（毫米转米请传 0.001）"),
    ] = 1.0,
    # 是否额外保存可视化 `.blend` 工程快照（开启时会触发延迟导入 `bpy`）。
    save_blend: Annotated[
        bool,
        typer.Option(help="是否额外导出可视化 .blend 工程文件（需安装 bpy）"),
    ] = False,
) -> None:
    """生成对齐 MicroDuck 15-DoF 契约的 MuJoCo MJCF（`duck.xml` + `scene.xml` + `manifest.json`）。"""
    # 幂等初始化日志格式器与 `trace_id` 过滤器。
    configure_logging()
    # 为整次模型编译过程绑定统一追踪号，便于排查零件导入与凸包生成日志。
    with bind_trace_id():
        # 组装冻结不可变的流水线配置对象（同步执行 Pydantic 字段校验）。
        cfg = MicroDuckPipelineConfig(
            raw_mesh_dir=raw_mesh_dir,
            output_dir=output_dir,
            unit_scale=unit_scale,
            save_blend_file=save_blend,
        )
        # 运行模型编译流水线并获取含关节顺序与 SHA-256 指纹的清单对象。
        manifest = run_microduck_pipeline(cfg)
        # 打印简洁的完成摘要（机器人名、模式、自由度与产出的 MJCF 文件名）。
        typer.echo(
            f"[完成] robot={manifest.robot_name}, mode={manifest.source_mode}, "
            f"dof={manifest.dof_count}, xml={manifest.robot_xml} + {manifest.scene_xml}"
        )


# 允许通过 `python -m robot_model.cli` 直接调起 CLI（日常推荐直接使用 `uv run robot-model`）。
if __name__ == "__main__":
    app()
