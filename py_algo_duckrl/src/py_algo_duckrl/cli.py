# ==============================================================================
# 【文件定位】MicroDuck 强化学习工坊命令行入口（py_algo_duckrl/src/py_algo_duckrl/cli.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> Typer CLI 极薄调度入口层。
# - 【调用链路】
#   * `check-model` / `play`   → 调度 `py_algo_duckrl.sim`（MuJoCo 物理体检与本机 ONNX 回放）
#   * `train` / `colab-launch` → 调度 `py_algo_duckrl.training`（rsl_rl PPO 训练与 Colab GPU 上云）
# - 【高频命令速查（在仓库根目录执行）】
#   # 1. 体检 15-DoF MicroDuck MuJoCo 模型（duck.xml + scene.xml）
#   uv run py-algo-duckrl check-model
#
#   # 2. 本机 2 轮 PPO 冒烟并验证 ONNX / 假模型 / ESP32 weights.bin 导出
#   uv run py-algo-duckrl train --preset local_smoke
#
#   # 3. 预览通过 Google Colab GPU 远端训练的打包与命令（默认 --dry-run 不申请计费 GPU）
#   uv run py-algo-duckrl colab-launch --gpu L4 --preset l4 --dry-run
#
#   # 4. 确认账号登录态（colab sessions）无误后正式启动 Colab GPU 并行训练
#   uv run py-algo-duckrl colab-launch --gpu L4 --preset l4 --execute
#
#   # 5. 本机 MuJoCo 窗口回放训练好的 policy.onnx，并可选采集 .npz 轨迹数据
#   uv run py-algo-duckrl play --policy py_algo_duckrl/runs/ppo_local_smoke/exported/policy.onnx --viewer
# ==============================================================================

from __future__ import annotations

from pathlib import Path
from typing import Annotated

import typer

from py_algo_duckrl.sim import ColabGpuPreset, run_onnx_rollout, validate_microduck_mjcf
from py_algo_duckrl.training import ColabLaunchConfig, launch_colab_training, run_ppo_training
from py_lib_common import bind_trace_id, configure_logging, resolve_workspace_paths

app = typer.Typer(
    name="py-algo-duckrl",
    help="MicroDuck 15-DoF MuJoCo 仿真、rsl_rl PPO 训练与 Google Colab GPU 远端调度工具",
    no_args_is_help=True,
)


@app.command("check-model")
def check_model(
    scene_xml: Annotated[
        Path | None,
        typer.Option(help="MuJoCo scene.xml 路径（默认读取 assets/microduck/scene.xml）"),
    ] = None,
    steps: Annotated[
        int,
        typer.Option(min=10, max=5000, help="站立保持步进次数（500Hz 下 200 步 = 0.4 秒）"),
    ] = 200,
) -> None:
    """对 MicroDuck 15-DoF MJCF 模型执行结构、关节顺序与站立物理稳定性体检。"""
    paths = resolve_workspace_paths()
    xml = scene_xml or (paths.microduck_mjcf_dir / "scene.xml")
    report = validate_microduck_mjcf(xml, sim_steps=steps)
    typer.echo(report.model_dump_json(indent=2))


@app.command("train")
def train_cmd(
    preset: Annotated[
        ColabGpuPreset,
        typer.Option(help="算力档位预设：local_smoke / t4 / l4 / a100"),
    ] = ColabGpuPreset.LOCAL_SMOKE,
    scene_xml: Annotated[Path | None, typer.Option(help="自定义 scene.xml 路径")] = None,
    output_dir: Annotated[Path | None, typer.Option(help="检查点与导出产物目录")] = None,
    max_iterations: Annotated[int | None, typer.Option(help="覆盖预设的最大 PPO 迭代轮数")] = None,
    num_envs: Annotated[int | None, typer.Option(help="覆盖预设的并行环境数量")] = None,
) -> None:
    """运行 `rsl_rl` PPO 训练并自动导出 `policy.onnx`、`dummy_policy.onnx` 与 `weights.bin`。"""
    configure_logging()
    with bind_trace_id():
        result = run_ppo_training(
            preset=preset,
            scene_xml_path=scene_xml,
            output_dir=output_dir,
            max_iterations=max_iterations,
            num_envs=num_envs,
        )
        typer.echo(result.model_dump_json(indent=2))


@app.command("play")
def play_cmd(
    policy: Annotated[Path, typer.Option(help="已导出的 policy.onnx 路径")],
    scene_xml: Annotated[Path | None, typer.Option(help="scene.xml 路径")] = None,
    steps: Annotated[
        int,
        typer.Option(min=10, max=5000, help="50Hz 控制步数（150 步 = 3 秒）"),
    ] = 150,
    save_dataset: Annotated[
        Path | None,
        typer.Option(help="可选：保存采集轨迹数据集（.npz）的路径"),
    ] = None,
    viewer: Annotated[bool, typer.Option(help="是否弹出交互式 MuJoCo 3D 窗口预览")] = False,
) -> None:
    """在本机 MuJoCo 中加载 ONNX 策略执行 50Hz 闭环回放并可选采集轨迹数据。"""
    paths = resolve_workspace_paths()
    xml = scene_xml or (paths.microduck_mjcf_dir / "scene.xml")
    summary = run_onnx_rollout(
        scene_xml_path=xml,
        policy_onnx_path=policy,
        steps=steps,
        save_dataset_path=save_dataset,
        launch_viewer=viewer,
    )
    typer.echo(summary.model_dump_json(indent=2))


@app.command("colab-launch")
def colab_launch_cmd(
    gpu: Annotated[str, typer.Option(help="Google Colab GPU 型号：T4 / L4 / A100 / H100")] = "L4",
    preset: Annotated[
        ColabGpuPreset,
        typer.Option(help="训练超参数档位：t4 / l4 / a100"),
    ] = ColabGpuPreset.COLAB_L4,
    session_name: Annotated[
        str,
        typer.Option(help="Colab CLI 会话名称（用于追踪与自动 stop）"),
    ] = "flsp-duckrl",
    max_iterations: Annotated[int | None, typer.Option(help="自定义迭代轮数")] = None,
    install_mjlab: Annotated[
        bool,
        typer.Option(help="是否在 Colab CUDA 环境额外安装 mjlab（MuJoCo Warp）"),
    ] = False,
    keep_session: Annotated[
        bool,
        typer.Option(help="训练结束后保留会话不自动执行 colab stop"),
    ] = False,
    dry_run: Annotated[
        bool,
        typer.Option(
            "--dry-run/--execute",
            help="默认 --dry-run 仅打包并预览命令；加 --execute 才真正申请 Colab 计费 GPU",
        ),
    ] = True,
) -> None:
    """将 Monorepo 中的 Python 强化学习子集精简打包并通过 google-colab-cli 提交至 Colab GPU 训练。"""
    configure_logging()
    with bind_trace_id():
        cfg = ColabLaunchConfig(
            session_name=session_name,
            gpu=gpu,
            preset=preset,
            max_iterations=max_iterations,
            install_mjlab=install_mjlab,
            keep_session=keep_session,
            dry_run=dry_run,
        )
        commands = launch_colab_training(cfg)
        typer.echo("=== Google Colab CLI 执行计划 ===")
        for idx, cmd in enumerate(commands, start=1):
            typer.echo(f"{idx}. {' '.join(cmd)}")
        if dry_run:
            typer.echo(
                "提示：当前为 --dry-run 预览模式，未申请云端 GPU；确认无误后传 --execute 即可开跑。"
            )


if __name__ == "__main__":
    app()
