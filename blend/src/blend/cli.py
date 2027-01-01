# ==============================================================================
# 【文件定位】blend 个人 3D 肖像工坊命令行入口（blend/src/blend/cli.py）
# ------------------------------------------------------------------------------
# - 所属层级：blend 独立项目 -> Typer CLI 薄调度层（方案 P-A：仅含肖像渲染与环境校验，不含机器人子命令）。
# - 【作用与原理】
#   提供两个直观的命令行子命令，内部只做参数解析、日志初始化、绑定 `trace_id` 与调度下层流水线：
#   1. `check-env`：按需导入 PyPI `bpy` 并打印其版本号，快速确认本机渲染环境是否就绪；
#   2. `avatar`：组装不可变 `AvatarPipelineConfig`，调用 `run_avatar_pipeline()` 完成减面、布光与 `.webp` 渲染。
# - 【调用链路】
#   * CLI 入口注册：`blend/pyproject.toml` `[project.scripts]` 中的 `jaxp-blend = "blend.cli:app"`；
#   * 下游调用：`blend/src/blend/core/{logging_config,runtime}.py`、`blend/src/blend/avatar/pipeline.py`。
# - 【高频命令速查（在 blend/ 目录执行）】
#   uv run jaxp-blend check-env
#   uv run jaxp-blend avatar --input-glb assets/raw/avatar/self.glb --frames 96 --samples 32
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入跨平台路径对象 `Path`，供 Typer 自动将命令行字符串参数解析为 Path 对象。
from pathlib import Path

# 引入 `Annotated`，按 Typer 现代推荐写法把参数类型与 CLI 选项元信息绑定在一起。
from typing import Annotated

# 引入 Typer 框架，基于 Python 类型提示自动生成参数校验与 `--help` 中文帮助文档。
import typer

# 引入个人 3D 肖像流水线冻结配置对象与五步执行入口（定义于 `blend/src/blend/avatar/pipeline.py`）。
from blend.avatar import AvatarPipelineConfig, run_avatar_pipeline

# 引入 trace_id 绑定上下文、幂等日志初始化与延迟导入 `bpy` 辅助函数（定义于 `blend/src/blend/core/`）。
from blend.core import bind_trace_id, configure_logging, import_bpy

# 创建 `jaxp-blend` 顶层 CLI 应用；`no_args_is_help=True` 让用户直接运行无参数命令时友好打印帮助文本。
app = typer.Typer(
    name="jaxp-blend",
    help="jaxp 个人 3D 肖像 Blender Python 渲染工坊：自动减面、黑青橙光棚与 WebP 序列帧导出",
    no_args_is_help=True,
)


# 【注解】@app.command("check-env")（来自 Typer）：
#   1. 实际效果：将函数注册为名为 `check-env` 的 CLI 子命令（`uv run jaxp-blend check-env`）；
#   2. 等效写法：底层等价于 Click 的 `@click.command("check-env")`（Typer 基于 Click 封装，额外支持原生类型提示解析）；
#   3. 选择原因：用 Typer 装饰器即可零样板代码获得完整帮助文档、参数范围校验与友好错误提示。
@app.command("check-env")
def check_env() -> None:
    """检查当前虚拟环境是否已正确安装 PyPI `bpy` 及其版本号。"""
    # 延迟导入 `bpy`；若当前是未装 `--extra blender` 的轻量环境，会抛出含安装指令的中文异常。
    bpy = import_bpy()
    # 通过 Typer 标准输出函数打印当前 Blender 运行时版本字符串。
    typer.echo(f"Blender bpy 就绪：version={bpy.app.version_string}")


# 【注解】@app.command("avatar")（效果：注册 `avatar` 子命令；等效写法：Click command；选择原因：原生支持 Annotated 类型约束）。
@app.command("avatar")
def build_avatar(
    # 可选外部粗糙个人 `.glb` 模型文件路径；留空时自动切入内置风格化占位胸像模式。
    input_glb: Annotated[
        Path | None,
        typer.Option(help="图生 3D 网站生成的粗糙个人 .glb 模型路径（留空则运行内置占位胸像模式）"),
    ] = None,
    # 可选自定义产物输出目录；留空时默认写入 `blend/assets/exported/avatar`。
    output_dir: Annotated[Path | None, typer.Option(help="自定义输出目录")] = None,
    # 导出的 `.webp` 序列帧总张数（范围 1..240，默认 96 对齐 `doc/vision.md` 推荐的 90~120 帧）。
    frames: Annotated[
        int,
        typer.Option(min=1, max=240, help="导出 .webp 序列帧数量（vision.md 推荐 90~120）"),
    ] = 96,
    # 输出正方形单帧画面边长像素（范围 64..2048，默认 720）。
    size: Annotated[int, typer.Option(min=64, max=2048, help="输出正方形帧边长像素")] = 720,
    # Cycles 光追采样数（范围 4..256；快速预览建议 8~16，正式渲染建议 32~64）。
    samples: Annotated[
        int,
        typer.Option(min=4, max=256, help="Cycles 采样数（快速预览可用 8~16）"),
    ] = 32,
    # 外部粗糙高模减面保留比例（范围 0.05..1.0；例如 0.35 表示保留 35% 面数）。
    decimate_ratio: Annotated[
        float,
        typer.Option(min=0.05, max=1.0, help="粗糙高模减面比例"),
    ] = 0.35,
) -> None:
    """运行个人 3D 肖像自动精修、黑青橙电影布光与 WebP 序列帧批量渲染。"""
    # 先幂等初始化 `jaxp_blend` 结构化日志格式器与 trace_id 过滤器。
    configure_logging()
    # 为整次渲染命令行执行绑定独立 `trace_id`，便于串联定位各渲染步骤日志。
    with bind_trace_id():
        # 将 CLI 扁平选项组装成不可变的 Pydantic 流水线配置对象（同步触发字段约束校验）。
        cfg = AvatarPipelineConfig(
            input_glb=input_glb,
            output_dir=output_dir,
            frame_count=frames,
            resolution=(size, size),
            samples=samples,
            decimate_ratio=decimate_ratio,
        )
        # 执行五步渲染与导出流水线，接收含全部产物 SHA-256 指纹的清单对象。
        manifest = run_avatar_pipeline(cfg)
        # 打印简明完成摘要（运行模式、生成帧数与清单产物总数）。
        typer.echo(
            f"[完成] mode={manifest.pipeline_mode}, frames={manifest.frame_count}, "
            f"artifacts={len(manifest.artifacts)}"
        )


# 允许通过 `python -m blend.cli` 直接调起 CLI（日常推荐直接使用 `uv run jaxp-blend`）。
if __name__ == "__main__":
    app()
