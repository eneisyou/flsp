# ==============================================================================
# 【文件定位】Blender 3D 资产工厂命令行入口（py_model_blend/src/py_model_blend/cli.py）
# ------------------------------------------------------------------------------
# - 所属层级：Blender 3D 资产工厂 -> Typer CLI 极薄调度入口层（只做参数解析，业务全在子包内）。
# - 【调用链路】
#   * `avatar`    子命令 → 调用 `py_model_blend.avatar.run_avatar_pipeline`
#   * `microduck` 子命令 → 调用 `py_model_blend.microduck.run_microduck_pipeline`
#   * `check-env` 子命令 → 调用 `py_model_blend.core.import_bpy`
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

from __future__ import annotations

from pathlib import Path
from typing import Annotated

import typer

from py_lib_common import bind_trace_id, configure_logging
from py_model_blend.avatar import AvatarPipelineConfig, run_avatar_pipeline
from py_model_blend.core import import_bpy
from py_model_blend.microduck import MicroDuckPipelineConfig, run_microduck_pipeline

app = typer.Typer(
    name="py-model-blend",
    help="flsp Blender Python 3D 资产工厂：个人肖像渲染 + MicroDuck 15-DoF MJCF 导出",
    no_args_is_help=True,
)


@app.command("check-env")
def check_env() -> None:
    """检查当前环境是否已正确安装 PyPI bpy 及其版本号。"""
    bpy = import_bpy()
    typer.echo(f"Blender bpy 就绪：version={bpy.app.version_string}")


@app.command("avatar")
def build_avatar(
    input_glb: Annotated[
        Path | None,
        typer.Option(help="图生 3D 网站生成的粗糙个人 .glb 模型路径（留空则运行内置占位胸像模式）"),
    ] = None,
    output_dir: Annotated[Path | None, typer.Option(help="自定义输出目录")] = None,
    frames: Annotated[
        int,
        typer.Option(min=1, max=240, help="导出 .webp 序列帧数量（vision.md 推荐 90~120）"),
    ] = 96,
    size: Annotated[int, typer.Option(min=64, max=2048, help="输出正方形帧边长像素")] = 720,
    samples: Annotated[
        int,
        typer.Option(min=4, max=256, help="Cycles 采样数（快速预览可用 8~16）"),
    ] = 32,
    decimate_ratio: Annotated[
        float,
        typer.Option(min=0.05, max=1.0, help="粗糙高模减面比例"),
    ] = 0.35,
) -> None:
    """运行个人 3D 肖像自动精修、黑青橙电影布光与 WebP 序列帧批量渲染。"""
    configure_logging()
    with bind_trace_id():
        cfg = AvatarPipelineConfig(
            input_glb=input_glb,
            output_dir=output_dir,
            frame_count=frames,
            resolution=(size, size),
            samples=samples,
            decimate_ratio=decimate_ratio,
        )
        manifest = run_avatar_pipeline(cfg)
        typer.echo(
            f"[完成] mode={manifest.pipeline_mode}, frames={manifest.frame_count}, "
            f"artifacts={len(manifest.artifacts)}"
        )


@app.command("microduck")
def build_microduck(
    raw_mesh_dir: Annotated[
        Path | None,
        typer.Option(
            help="外部 MicroDuck 零件目录（<body_name>.stl/.obj/.glb）；留空则走 15-DoF 占位生成"
        ),
    ] = None,
    output_dir: Annotated[
        Path | None,
        typer.Option(help="MJCF 输出目录（默认直写 py_algo_duckrl/assets/microduck）"),
    ] = None,
    unit_scale: Annotated[
        float,
        typer.Option(help="CAD 单位缩放系数（毫米转米请传 0.001）"),
    ] = 1.0,
    save_blend: Annotated[
        bool,
        typer.Option(help="是否额外导出可视化 .blend 工程文件（需安装 bpy）"),
    ] = False,
) -> None:
    """生成对齐 MicroDuck 15-DoF 契约的 MuJoCo MJCF（duck.xml + scene.xml + 清单）。"""
    configure_logging()
    with bind_trace_id():
        cfg = MicroDuckPipelineConfig(
            raw_mesh_dir=raw_mesh_dir,
            output_dir=output_dir,
            unit_scale=unit_scale,
            save_blend_file=save_blend,
        )
        manifest = run_microduck_pipeline(cfg)
        typer.echo(
            f"[完成] robot={manifest.robot_name}, mode={manifest.source_mode}, "
            f"dof={manifest.dof_count}, xml={manifest.robot_xml} + {manifest.scene_xml}"
        )


if __name__ == "__main__":
    app()
