# ==============================================================================
# 【文件定位】Blender 3D 资产工厂命令行入口（py_model_blend/src/py_model_blend/cli.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> Typer CLI 薄调度层（只做命令行参数解析、日志与追踪号绑定、
#   以及结果打印，核心 3D 处理逻辑全部下沉到 `core` / `avatar` / `microduck` 三个子包中）。
# - 【作用与原理】
#   通过 `typer.Typer` 注册三个平级子命令：
#   1. `check-env`：验证当前虚拟环境是否已安装 PyPI `bpy` 并打印其版本号；
#   2. `avatar`：组装 `AvatarPipelineConfig` 并执行个人 3D 肖像减面、电影布光与 `.webp` 序列帧渲染；
#   3. `microduck`：组装 `MicroDuckPipelineConfig` 并执行 MicroDuck 15-DoF 网格二次加工或占位生成。
# - 【调用链路】
#   * 上游注册入口：`py_model_blend/pyproject.toml` `[project.scripts]` 中 `py-model-blend = "py_model_blend.cli:app"`；
#   * 基础设施依赖：`py_lib_common/src/py_lib_common/logging_config.py`（`configure_logging`、`bind_trace_id`）；
#   * 下游业务调用：
#     - `check-env` → `py_model_blend/src/py_model_blend/core/runtime.py`（`import_bpy`）
#     - `avatar`    → `py_model_blend/src/py_model_blend/avatar/pipeline.py`（`run_avatar_pipeline`）
#     - `microduck` → `py_model_blend/src/py_model_blend/microduck/pipeline.py`（`run_microduck_pipeline`）
# - 【高频命令速查（在仓库根目录执行）】
#   # 1. 验证 bpy 环境就绪
#   uv run py-model-blend check-env
#
#   # 2. 放入真实图生 3D 模型后精修并渲染 96 张 Flutter WebP 序列帧
#   uv run py-model-blend avatar --input-glb py_model_blend/assets/raw/avatar/self.glb --frames 96
#
#   # 3. 放入 MicroDuck 开源部件 STL 后二次加工并刷新 duck.xml / scene.xml（毫米转米传 0.001）
#   uv run py-model-blend microduck --unit-scale 0.001 --save-blend
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入 `Path` 类型，供 Typer 自动将命令行传入的文件/目录字符串转为强类型路径对象。
from pathlib import Path

# 引入 `Annotated`（PEP 593），把参数真实类型与 `typer.Option(...)` 元数据分离挂载，保持静态类型检查纯净。
from typing import Annotated

# 引入现代命令行构建框架 Typer（底层基于 Click，自动根据 Python 类型注解生成帮助文档与数值范围校验）。
import typer

# 引入公共链路追踪与日志配置（定义于 `py_lib_common/src/py_lib_common/logging_config.py`）。
from py_lib_common import bind_trace_id, configure_logging

# 引入个人 3D 肖像流水线配置类与执行函数（定义于 `py_model_blend/src/py_model_blend/avatar/pipeline.py`）。
from py_model_blend.avatar import AvatarPipelineConfig, run_avatar_pipeline

# 引入延迟导入 `bpy` 工具函数（定义于 `py_model_blend/src/py_model_blend/core/runtime.py`）。
from py_model_blend.core import import_bpy

# 引入 MicroDuck 15-DoF 流水线配置类与执行函数（定义于 `py_model_blend/src/py_model_blend/microduck/pipeline.py`）。
from py_model_blend.microduck import MicroDuckPipelineConfig, run_microduck_pipeline

# 创建顶层 Typer 应用实例；`no_args_is_help=True` 表示用户不传任何子命令时自动打印完整帮助说明而非报错退出。
app = typer.Typer(
    name="py-model-blend",
    help="flsp Blender Python 3D 资产工厂：个人肖像渲染 + MicroDuck 15-DoF MJCF 导出",
    no_args_is_help=True,
)


# 【注解】@app.command("check-env")（来自 `typer.Typer`）：
#   1. 实际效果：将下方函数注册为 `py-model-blend check-env` 子命令，并把函数 docstring 自动作为 `--help` 文本；
#   2. 等效写法：底层等效于手动调用 Click 的 `@click.command("check-env")` 并挂到 `click.Group`，或省略字符串参数
#      让 Typer 默认把函数名下划线转为短横线（`check_env` 默认也会映射成 `check-env`）；
#   3. 选择原因：显式写明子命令名 `"check-env"`，避免将来重构 Python 函数名时意外破坏 CLI 契约。
@app.command("check-env")
def check_env() -> None:
    """检查当前环境是否已正确安装 PyPI `bpy` 及其版本号。"""
    # 按需尝试导入 `bpy`；若未安装 `[blender]` 可选组，`import_bpy()` 会抛出带安装命令的中文提示异常。
    bpy = import_bpy()
    # 使用 `typer.echo` 向标准输出打印当前 Blender 版本信息（跨平台处理终端编码更稳妥）。
    typer.echo(f"Blender bpy 就绪：version={bpy.app.version_string}")


# 【注解】@app.command("avatar")（来自 `typer.Typer`）：
#   1. 实际效果：注册 `py-model-blend avatar` 子命令，并自动解析下方每个 `Annotated[..., typer.Option(...)]`
#      参数（其中 `Annotated[T, typer.Option(...)]` 等效于旧写法 `param: T = typer.Option(...)`，但新写法
#      把默认值与元数据分开，避免静态类型检查器把参数误认为 `OptionInfo` 类型）；
#   2. 等效写法：使用 Click `@click.option(...)` 逐个堆叠装饰器或标准库 `argparse` 手动定义参数；
#   3. 选择原因：参数类型、合法取值上下界（`min`/`max`）与帮助说明紧贴函数签名，可读性与校验一次到位。
@app.command("avatar")
def build_avatar(
    # 可选的外部粗糙个人 `.glb` 模型文件路径（命令行 `--input-glb`）；留空时流水线启用内置占位胸像。
    input_glb: Annotated[
        Path | None,
        typer.Option(help="图生 3D 网站生成的粗糙个人 .glb 模型路径（留空则运行内置占位胸像模式）"),
    ] = None,
    # 可选的自定义产物输出目录（命令行 `--output-dir`）；留空时默认写入 `py_model_blend/assets/exported/avatar`。
    output_dir: Annotated[Path | None, typer.Option(help="自定义输出目录")] = None,
    # 导出的 `.webp` 序列帧总张数（命令行 `--frames`，限制 1..240，默认 96 帧对齐 `doc/vision.md`）。
    frames: Annotated[
        int,
        typer.Option(min=1, max=240, help="导出 .webp 序列帧数量（vision.md 推荐 90~120）"),
    ] = 96,
    # 单帧正方形输出分辨率边长（命令行 `--size`，限制 64..2048 像素，默认 720）。
    size: Annotated[int, typer.Option(min=64, max=2048, help="输出正方形帧边长像素")] = 720,
    # Cycles 路径追踪单像素采样数（命令行 `--samples`，限制 4..256，默认 32，快速预览可传 8~16）。
    samples: Annotated[
        int,
        typer.Option(min=4, max=256, help="Cycles 采样数（快速预览可用 8~16）"),
    ] = 32,
    # 粗糙高模导入后的 Decimate 减面保留比例（命令行 `--decimate-ratio`，0.35 表示保留 35% 面数）。
    decimate_ratio: Annotated[
        float,
        typer.Option(min=0.05, max=1.0, help="粗糙高模减面比例"),
    ] = 0.35,
) -> None:
    """运行个人 3D 肖像自动精修、黑青橙电影布光与 WebP 序列帧批量渲染。"""
    # 初始化全仓统一 `flsp_py` 结构化日志格式。
    configure_logging()
    # 为本次命令行批处理绑定唯一 12 位 `trace_id`，退出作用域时自动还原上下文。
    with bind_trace_id():
        # 将 CLI 参数封装进冻结不可变的 Pydantic 配置对象，触发字段级范围校验。
        cfg = AvatarPipelineConfig(
            input_glb=input_glb,
            output_dir=output_dir,
            frame_count=frames,
            resolution=(size, size),
            samples=samples,
            decimate_ratio=decimate_ratio,
        )
        # 执行完整渲染与导出流水线，获得带 SHA-256 产物列表的导出清单。
        manifest = run_avatar_pipeline(cfg)
        # 输出人类可读的执行摘要，标明运行模式、帧数与导出产物总数。
        typer.echo(
            f"[完成] mode={manifest.pipeline_mode}, frames={manifest.frame_count}, "
            f"artifacts={len(manifest.artifacts)}"
        )


# 【注解】@app.command("microduck")（来自 `typer.Typer`）：
#   1. 实际效果：将下方函数注册为 `py-model-blend microduck` 子命令并自动解析全部选项；
#   2. 等效写法：标准库 `argparse` 子解析器或 Click `@group.command("microduck")`；
#   3. 选择原因：与 `avatar`、`check-env` 统一维护在同一个 Typer CLI 应用下，帮助文档风格完全一致。
@app.command("microduck")
def build_microduck(
    # 可选的外部 MicroDuck 部件目录（命令行 `--raw-mesh-dir`）；留空时默认探测 `assets/raw/microduck`，无文件则走占位模式。
    raw_mesh_dir: Annotated[
        Path | None,
        typer.Option(
            help="外部 MicroDuck 零件目录（<body_name>.stl/.obj/.glb）；留空则走 15-DoF 占位生成"
        ),
    ] = None,
    # 可选的 MJCF 导出目录（命令行 `--output-dir`）；留空时默认直写 `py_algo_duckrl/assets/microduck`。
    output_dir: Annotated[
        Path | None,
        typer.Option(help="MJCF 输出目录（默认直写 py_algo_duckrl/assets/microduck）"),
    ] = None,
    # CAD 导出网格的单位换算缩放系数（命令行 `--unit-scale`）；毫米制 STL 转米制请传 `0.001`，默认 `1.0`。
    unit_scale: Annotated[
        float,
        typer.Option(help="CAD 单位缩放系数（毫米转米请传 0.001）"),
    ] = 1.0,
    # 是否额外使用 `bpy` 写出可视化 `.blend` 工程快照（命令行 `--save-blend` / `--no-save-blend`，默认 `False`）。
    save_blend: Annotated[
        bool,
        typer.Option(help="是否额外导出可视化 .blend 工程文件（需安装 bpy）"),
    ] = False,
) -> None:
    """生成对齐 MicroDuck 15-DoF 契约的 MuJoCo MJCF（`duck.xml` + `scene.xml` + `manifest.json`）。"""
    # 初始化统一日志处理器。
    configure_logging()
    # 绑定本次导出任务的上下文 `trace_id`。
    with bind_trace_id():
        # 组装强类型流水线配置并校验 `unit_scale > 0` 等约束。
        cfg = MicroDuckPipelineConfig(
            raw_mesh_dir=raw_mesh_dir,
            output_dir=output_dir,
            unit_scale=unit_scale,
            save_blend_file=save_blend,
        )
        # 运行 MicroDuck 导出流水线，生成 `duck.xml`、`scene.xml` 与 `manifest.json`。
        manifest = run_microduck_pipeline(cfg)
        # 打印完成摘要（机器人名、导出模式、自由度数与主 XML 文件名）。
        typer.echo(
            f"[完成] robot={manifest.robot_name}, mode={manifest.source_mode}, "
            f"dof={manifest.dof_count}, xml={manifest.robot_xml} + {manifest.scene_xml}"
        )


# 允许通过 `python -m py_model_blend.cli ...` 直接运行本模块调试 CLI，被导入为库时不自动触发。
if __name__ == "__main__":
    app()
