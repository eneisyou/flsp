# ==============================================================================
# 【文件定位】MicroDuck 强化学习工坊命令行入口（py_algo_duckrl/src/py_algo_duckrl/cli.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> Typer CLI 薄调度层（仅负责命令行参数解析、日志与上下文
#   `trace_id` 绑定以及 JSON/文本摘要输出，所有核心仿真与训练逻辑均封装在下层子包中）。
# - 【作用与原理】
#   注册四个覆盖「模型体检 → 本地训练 → 远端上云 → 本机回放」完整闭环的子命令：
#   1. `check-model`：加载 `scene.xml` 执行 MuJoCo 结构校验与站立 PD 保持物理体检；
#   2. `train`：按算力档位启动 `rsl_rl` PPO 训练并自动导出 `policy.onnx`、`dummy_policy.onnx` 与 `weights.bin`；
#   3. `play`：加载已导出的 `policy.onnx` 在本机 MuJoCo 中执行 50 Hz 闭环回放并可选采集 `.npz` 轨迹；
#   4. `colab-launch`：生成排除 `py_model_blend`/`bpy`/Java/Flutter 的精简代码包，默认 `--dry-run`
#      仅预览 `google-colab-cli` 命令，显式加 `--execute` 后才真正申请云端 GPU 训练并回收会话。
# - 【调用链路】
#   * 上游注册：`py_algo_duckrl/pyproject.toml` `[project.scripts]` 中 `py-algo-duckrl = "py_algo_duckrl.cli:app"`；
#   * 基础设施：`py_lib_common/src/py_lib_common/{logging_config,paths}.py`；
#   * 下游子包：`py_algo_duckrl/src/py_algo_duckrl/sim/` 与 `py_algo_duckrl/src/py_algo_duckrl/training/`；
#   * 云端反向调用方：`py_algo_duckrl/src/py_algo_duckrl/training/colab_runner.py` 在 Colab 容器内调用
#     `uv run --package py-algo-duckrl py-algo-duckrl train ...` 触发本文件 `train_cmd`。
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
#   # 4. 确认账号登录态（colab sessions）无误后正式启动 Colab GPU 训练
#   uv run py-algo-duckrl colab-launch --gpu L4 --preset l4 --execute
#
#   # 5. 本机 MuJoCo 窗口回放训练好的 policy.onnx，并可选采集 .npz 轨迹数据
#   uv run py-algo-duckrl play --policy py_algo_duckrl/runs/ppo_local_smoke/exported/policy.onnx --viewer
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入 `Path` 类型，供 Typer 自动解析命令行传入的文件/目录路径参数。
from pathlib import Path

# 引入 `Annotated`（PEP 593），将参数静态类型与 `typer.Option(...)` 命令行元数据清晰分离。
from typing import Annotated

# 引入现代命令行框架 Typer，自动基于类型标注生成帮助信息、枚举下拉值校验与数值范围检查。
import typer

# 引入仿真子包的算力预设枚举、ONNX 回放入口与 MJCF 体检入口（定义于 `py_algo_duckrl/src/py_algo_duckrl/sim/`）。
from py_algo_duckrl.sim import ColabGpuPreset, run_onnx_rollout, validate_microduck_mjcf

# 引入训练子包的 Colab 配置/调度器与 PPO 训练总入口（定义于 `py_algo_duckrl/src/py_algo_duckrl/training/`）。
from py_algo_duckrl.training import ColabLaunchConfig, launch_colab_training, run_ppo_training

# 引入公共日志配置、追踪号作用域管理器与跨环境路径解析函数（定义于 `py_lib_common/src/py_lib_common/`）。
from py_lib_common import bind_trace_id, configure_logging, resolve_workspace_paths

# 创建顶层 Typer 应用实例；`no_args_is_help=True` 保证无参数调用时打印帮助菜单而非报缺少参数错误。
app = typer.Typer(
    name="py-algo-duckrl",
    help="MicroDuck 15-DoF MuJoCo 仿真、rsl_rl PPO 训练与 Google Colab GPU 远端调度工具",
    no_args_is_help=True,
)


# 【注解】@app.command("check-model")（来自 `typer.Typer`）：
#   1. 实际效果：注册 `py-algo-duckrl check-model` 子命令并自动解析 `--scene-xml` 与 `--steps` 选项；
#   2. 等效写法：底层等价于 Click `@click.command("check-model")` + `@click.option(...)` 或标准库 `argparse`；
#   3. 选择原因：显式固定子命令名，配合 `Annotated[T, typer.Option(...)]` 实现类型检查与范围校验一体化。
@app.command("check-model")
def check_model(
    # 可选自定义 `scene.xml` 路径（命令行 `--scene-xml`）；留空时默认读取 `py_algo_duckrl/assets/microduck/scene.xml`。
    scene_xml: Annotated[
        Path | None,
        typer.Option(help="MuJoCo scene.xml 路径（默认读取 assets/microduck/scene.xml）"),
    ] = None,
    # 500 Hz 物理步进次数（命令行 `--steps`，合法区间 10..5000，默认 200 步 = 0.4 秒站立保持）。
    steps: Annotated[
        int,
        typer.Option(min=10, max=5000, help="站立保持步进次数（500Hz 下 200 步 = 0.4 秒）"),
    ] = 200,
) -> None:
    """对 MicroDuck 15-DoF MJCF 模型执行编译、15 关节顺序与站立物理稳定性体检。"""
    # 解析工作区路径，未传自定义路径时回落到仓库内默认 `scene.xml`。
    paths = resolve_workspace_paths()
    xml = scene_xml or (paths.microduck_mjcf_dir / "scene.xml")
    # 执行物理体检并以两空格缩进 JSON 格式打印 `ModelHealthReport` 供人工查看或脚本解析。
    report = validate_microduck_mjcf(xml, sim_steps=steps)
    typer.echo(report.model_dump_json(indent=2))


# 【注解】@app.command("train")（来自 `typer.Typer`）：
#   1. 实际效果：注册 `py-algo-duckrl train` 子命令，自动将 `--preset` 字符串解析为 `ColabGpuPreset` 枚举；
#   2. 等效写法：Click `@click.option(..., type=click.Choice(...))` 或 `argparse` `choices=...`；
#   3. 选择原因：利用 `StrEnum` 与 Typer 原生联动，新增或修改算力预设档位时 CLI 帮助和校验自动同步。
@app.command("train")
def train_cmd(
    # 算力与超参数预设档位（命令行 `--preset`，可选 `local_smoke` / `t4` / `l4` / `a100`，默认本机冒烟）。
    preset: Annotated[
        ColabGpuPreset,
        typer.Option(help="算力档位预设：local_smoke / t4 / l4 / a100"),
    ] = ColabGpuPreset.LOCAL_SMOKE,
    # 可选自定义 `scene.xml` 路径（命令行 `--scene-xml`）；留空默认取仓库内 MicroDuck 场景文件。
    scene_xml: Annotated[Path | None, typer.Option(help="自定义 scene.xml 路径")] = None,
    # 可选检查点与导出产物输出目录（命令行 `--output-dir`）；留空默认写入 `py_algo_duckrl/runs/ppo_<preset>`。
    output_dir: Annotated[Path | None, typer.Option(help="检查点与导出产物目录")] = None,
    # 可选覆写最大 PPO 迭代轮数（命令行 `--max-iterations`）；留空沿用预设档位值。
    max_iterations: Annotated[int | None, typer.Option(help="覆盖预设的最大 PPO 迭代轮数")] = None,
    # 可选覆写并行环境数（命令行 `--num-envs`）；留空沿用预设档位值。
    num_envs: Annotated[int | None, typer.Option(help="覆盖预设的并行环境数量")] = None,
) -> None:
    """运行 `rsl_rl` PPO 训练并自动导出 `policy.onnx`、`dummy_policy.onnx` 与 `weights.bin`。"""
    # 初始化统一日志与本次训练会话专属的 `trace_id`。
    configure_logging()
    with bind_trace_id():
        result = run_ppo_training(
            preset=preset,
            scene_xml_path=scene_xml,
            output_dir=output_dir,
            max_iterations=max_iterations,
            num_envs=num_envs,
        )
        # 输出包含检查点路径、导出文件路径、SHA-256 与最大数值误差的完整 `TrainingResult` JSON。
        typer.echo(result.model_dump_json(indent=2))


# 【注解】@app.command("play")（来自 `typer.Typer`）：
#   1. 实际效果：注册 `py-algo-duckrl play` 子命令，其中无默认值的 `policy` 被自动识别为必填选项 `--policy`；
#   2. 等效写法：Click `@click.option("--policy", required=True, type=click.Path(...))`；
#   3. 选择原因：用标准 Python 参数默认值有无区分必填与可选，签名更直观。
@app.command("play")
def play_cmd(
    # 必填：已导出的 `policy.onnx` 策略文件路径（命令行 `--policy`）。
    policy: Annotated[Path, typer.Option(help="已导出的 policy.onnx 路径")],
    # 可选自定义 `scene.xml` 路径（命令行 `--scene-xml`）；留空取默认场景。
    scene_xml: Annotated[Path | None, typer.Option(help="scene.xml 路径")] = None,
    # 50 Hz 控制步数（命令行 `--steps`，范围 10..5000，默认 150 步 = 3 秒回放）。
    steps: Annotated[
        int,
        typer.Option(min=10, max=5000, help="50Hz 控制步数（150 步 = 3 秒）"),
    ] = 150,
    # 可选轨迹数据集保存路径（命令行 `--save-dataset`）；传入时落盘包含 `obs`/`actions`/`qpos` 的 `.npz`。
    save_dataset: Annotated[
        Path | None,
        typer.Option(help="可选：保存采集轨迹数据集（.npz）的路径"),
    ] = None,
    # 是否弹出本机交互式 MuJoCo 3D 窗口（命令行 `--viewer` / `--no-viewer`，默认无头模式 `False`）。
    viewer: Annotated[bool, typer.Option(help="是否弹出交互式 MuJoCo 3D 窗口预览")] = False,
) -> None:
    """在本机 MuJoCo 中加载 ONNX 策略执行 50 Hz 闭环回放并可选采集轨迹数据。"""
    paths = resolve_workspace_paths()
    xml = scene_xml or (paths.microduck_mjcf_dir / "scene.xml")
    # 运行 50 Hz 闭环推理并输出 `RolloutSummary`（步数、平均躯干高度、前进距离与数据集路径）。
    summary = run_onnx_rollout(
        scene_xml_path=xml,
        policy_onnx_path=policy,
        steps=steps,
        save_dataset_path=save_dataset,
        launch_viewer=viewer,
    )
    typer.echo(summary.model_dump_json(indent=2))


# 【注解】@app.command("colab-launch")（来自 `typer.Typer`）：
#   1. 实际效果：注册 `py-algo-duckrl colab-launch` 子命令，其中 `"--dry-run/--execute"` 声明成对布尔开关，
#      默认安全落在 `dry_run=True` 以防止误操作产生云端 GPU 计费；
#   2. 等效写法：Click `@click.option("--dry-run/--execute", default=True)`；
#   3. 选择原因：用语义明确的双极标志避免 `--no-dry-run` 这类双重否定表达。
@app.command("colab-launch")
def colab_launch_cmd(
    # 目标 Google Colab GPU 型号字符串（命令行 `--gpu`，可选 `T4`/`L4`/`A100`/`H100`，默认 `"L4"`）。
    gpu: Annotated[str, typer.Option(help="Google Colab GPU 型号：T4 / L4 / A100 / H100")] = "L4",
    # 传给远端 `colab_runner.py` 的训练超参数预设档位（命令行 `--preset`，默认 `ColabGpuPreset.COLAB_L4`）。
    preset: Annotated[
        ColabGpuPreset,
        typer.Option(help="训练超参数档位：t4 / l4 / a100"),
    ] = ColabGpuPreset.COLAB_L4,
    # Colab CLI 会话标识名（命令行 `--session-name`），用于绑定上传/执行/下载/停机全流程。
    session_name: Annotated[
        str,
        typer.Option(help="Colab CLI 会话名称（用于追踪与自动 stop）"),
    ] = "flsp-duckrl",
    # 可选覆盖远端最大 PPO 迭代轮数（命令行 `--max-iterations`）。
    max_iterations: Annotated[int | None, typer.Option(help="自定义迭代轮数")] = None,
    # 是否在远端 Colab CUDA 环境额外安装 `mjlab`（命令行 `--install-mjlab`，默认 `False`）。
    install_mjlab: Annotated[
        bool,
        typer.Option(help="是否在 Colab CUDA 环境额外安装 mjlab（MuJoCo Warp）"),
    ] = False,
    # 训练结束后是否跳过自动 `colab stop`（命令行 `--keep-session`，默认 `False` 自动回收 GPU 防扣费）。
    keep_session: Annotated[
        bool,
        typer.Option(help="训练结束后保留会话不自动执行 colab stop"),
    ] = False,
    # 执行模式开关（命令行 `--dry-run` 或 `--execute`）；默认 `True` 仅打包并打印命令不发网络请求。
    dry_run: Annotated[
        bool,
        typer.Option(
            "--dry-run/--execute",
            help="默认 --dry-run 仅打包并预览命令；加 --execute 才真正申请 Colab 计费 GPU",
        ),
    ] = True,
) -> None:
    """将 Monorepo 中的 Python 强化学习子集精简打包并通过 `google-colab-cli` 提交至 Colab GPU 训练。"""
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
        # 生成精简包并在非 `dry_run` 时依次执行 Colab 远端命令，返回完整命令清单用于终端回显。
        commands = launch_colab_training(cfg)
        typer.echo("=== Google Colab CLI 执行计划 ===")
        for idx, cmd in enumerate(commands, start=1):
            typer.echo(f"{idx}. {' '.join(cmd)}")
        if dry_run:
            typer.echo(
                "提示：当前为 --dry-run 预览模式，未申请云端 GPU；确认无误后传 --execute 即可开跑。"
            )


# 允许通过 `python -m py_algo_duckrl.cli ...` 直接运行本模块，作为库导入时不自动执行 CLI。
if __name__ == "__main__":
    app()
