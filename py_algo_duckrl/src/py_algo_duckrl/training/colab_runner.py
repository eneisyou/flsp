# ==============================================================================
# 【文件定位】Google Colab 远端 GPU 训练执行脚本（py_algo_duckrl/src/py_algo_duckrl/training/colab_runner.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `training` 训练与上云子包 -> Colab Linux VM 内自包含引导脚本
#   （刻意只使用 Python 标准库，确保在 Colab 原生基础环境尚未装 `uv` 和项目包前就能直接启动）。
# - 【作用与原理】
#   由本机 `py_algo_duckrl/src/py_algo_duckrl/training/colab_launcher.py` 通过命令
#   `colab exec -s <session> --env DUCKRL_PRESET=... -f colab_runner.py` 发送到 Colab 虚拟机执行：
#   1. 探测并打印 `nvidia-smi` 显卡型号与显存；
#   2. 用安全的 `filter="data"` 模式把上传的 `/content/duckrl_bundle.tar.gz` 解压到 `/content/flsp_duckrl`；
#   3. 按需安装 `uv`，执行 `uv sync --python 3.13 --package py-algo-duckrl --extra train --extra colab`
#      （可选追加安装 `mjlab`）；
#   4. 注入 `FLSP_REPO_ROOT=/content/flsp_duckrl` 并调用 `py-algo-duckrl train` 完成训练与三合一导出；
#   5. 把检查点、TensorBoard 日志与 `exported/{policy.onnx,dummy_policy.onnx,weights.bin,weights_meta.json}`
#      打包至 `/content/duckrl_artifacts.tar.gz`，供本机下一步 `colab download` 拉回。
# - 【调用链路】
#   * 上游调用方：`py_algo_duckrl/src/py_algo_duckrl/training/colab_launcher.py`；
#   * 下游子进程调用：`py_algo_duckrl/src/py_algo_duckrl/cli.py`（`train` 子命令），通过环境变量
#     `FLSP_REPO_ROOT` 对接 `py_lib_common/src/py_lib_common/paths.py` 的 `WorkspaceSettings`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入环境变量读取接口，接收 `colab exec --env` 透传的 `DUCKRL_*` 控制变量。
import os

# 引入 `shutil.which`（探测 `nvidia-smi` / `uv`）与 `shutil.rmtree`（清理旧工作目录）。
import shutil

# 引入 `subprocess.run`，在 Colab 容器内依次调度安装、同步与训练子进程。
import subprocess

# 引入 `sys`，用于打印解释器版本及调用当前 Python 执行 `pip install uv`。
import sys

# 引入 `tarfile`，用于安全解压上传的代码包与压缩回传的训练产物包。
import tarfile

# 引入跨平台路径对象 `Path`。
from pathlib import Path

# 远端 Colab 虚拟机内的固定交接路径常量（与 `colab_launcher.py` 中 `upload` / `download` 路径严格成对）。
# 由本机 `colab upload` 写入的精简代码压缩包路径。
BUNDLE_ARCHIVE = Path("/content/duckrl_bundle.tar.gz")
# Colab 容器内解压后的工作区根目录（稍后会写入环境变量 `FLSP_REPO_ROOT`）。
WORK_DIR = Path("/content/flsp_duckrl")
# 训练结束后打包回传产物的位置（供本机 `colab download` 下载）。
ARTIFACTS_ARCHIVE = Path("/content/duckrl_artifacts.tar.gz")


def _run(
    # 待执行的外部命令及参数列表（如 `["uv", "sync", ...]`），来自下方 `main()` 各步骤。
    cmd: list[str],
    *,
    # 可选子进程工作目录；涉及 `uv` 同步与训练命令时传入 `WORK_DIR`。
    cwd: Path | None = None,
    # 可选覆盖给子进程的环境变量字典；运行训练时传入注入了 `FLSP_REPO_ROOT` 的环境。
    env: dict[str, str] | None = None,
) -> None:
    """即时刷新打印待执行命令并以 `check=True` 运行子进程，任意步骤非零退出时立即中止远端任务。"""
    # 使用 `flush=True` 确保在 `colab exec` 流式终端回显中不会因缓冲导致日志卡住不显示。
    print(f"[colab_runner] >>> {' '.join(cmd)}", flush=True)
    subprocess.run(cmd, cwd=str(cwd) if cwd else None, env=env, check=True)


def main() -> None:
    """在 Google Colab GPU 容器内执行解压、环境同步、PPO 训练与产物打包全流程。"""
    # 从 `colab exec --env` 注入的环境变量中读取训练档位、可选迭代轮数与是否安装 `mjlab` 开关。
    preset = os.environ.get("DUCKRL_PRESET", "l4")
    max_iterations = os.environ.get("DUCKRL_MAX_ITERATIONS", "")
    install_mjlab = os.environ.get("DUCKRL_INSTALL_MJLAB", "0") == "1"

    print(f"[colab_runner] Python={sys.version.split()[0]}, preset={preset}", flush=True)
    # 探测当前分配到的 NVIDIA 显卡型号与总显存并打印，方便确认是否拿到目标 GPU。
    if shutil.which("nvidia-smi"):
        _run(["nvidia-smi", "--query-gpu=name,memory.total", "--format=csv,noheader"])
    else:
        print("[colab_runner] 未检测到 NVIDIA GPU，将退回 CPU 运行。", flush=True)

    # 校验本机上传的精简代码包已就位，缺失时立刻报错提示先执行 `colab upload`。
    if not BUNDLE_ARCHIVE.is_file():
        raise FileNotFoundError(f"未找到上传的代码包：{BUNDLE_ARCHIVE}，请先执行 colab upload")

    # 清理同名历史解压目录后重新安全解压（Python 3.12+ `filter="data"` 阻止路径穿越与非法符号链接）。
    if WORK_DIR.exists():
        shutil.rmtree(WORK_DIR)
    WORK_DIR.mkdir(parents=True, exist_ok=True)
    with tarfile.open(BUNDLE_ARCHIVE, "r:gz") as tar:
        tar.extractall(WORK_DIR, filter="data")

    # Colab 基础镜像默认不含 `uv`，缺失时先通过 `pip` 静默安装 `uv`。
    if not shutil.which("uv"):
        _run([sys.executable, "-m", "pip", "install", "-q", "uv"])

    # 在解压工作区内用 `uv sync` 自动拉取 Python 3.13 运行时并安装 `py-algo-duckrl[train,colab]`（跳过 `py-model-blend`）。
    _run(
        [
            "uv",
            "sync",
            "--python",
            "3.13",
            "--package",
            "py-algo-duckrl",
            "--extra",
            "train",
            "--extra",
            "colab",
        ],
        cwd=WORK_DIR,
    )

    # 按需向刚创建好的 `.venv` 虚拟环境中追加安装 `mjlab`（MuJoCo Warp GPU 加速库）。
    if install_mjlab:
        print(
            "[colab_runner] 按需在 Colab CUDA 环境额外安装 mjlab（MuJoCo Warp 后端）...", flush=True
        )
        _run(["uv", "pip", "install", "--python", ".venv/bin/python", "mjlab"], cwd=WORK_DIR)

    # 组装正式 PPO 训练命令，将所有检查点、TensorBoard 日志与三合一导出产物统一写入 `output_dir`。
    output_dir = WORK_DIR / "py_algo_duckrl" / "runs" / f"colab_{preset}"
    train_cmd = [
        "uv",
        "run",
        "--package",
        "py-algo-duckrl",
        "py-algo-duckrl",
        "train",
        "--preset",
        preset,
        "--output-dir",
        str(output_dir),
    ]
    if max_iterations:
        train_cmd.extend(["--max-iterations", max_iterations])

    # 显式注入 `FLSP_REPO_ROOT`，让 `py_lib_common/src/py_lib_common/paths.py` 精确锚定解压目录。
    run_env = dict(os.environ)
    run_env["FLSP_REPO_ROOT"] = str(WORK_DIR)
    _run(train_cmd, cwd=WORK_DIR, env=run_env)

    # 将本次训练输出目录整体压缩为 `/content/duckrl_artifacts.tar.gz`，供本机下一步 `colab download` 取回。
    if ARTIFACTS_ARCHIVE.exists():
        ARTIFACTS_ARCHIVE.unlink()
    with tarfile.open(ARTIFACTS_ARCHIVE, "w:gz") as tar:
        tar.add(output_dir, arcname=output_dir.name)
    print(f"[colab_runner] 训练与导出全部完成，产物已打包至：{ARTIFACTS_ARCHIVE}", flush=True)


# `colab exec -f colab_runner.py` 会直接以主模块运行本文件，触发上方 `main()`。
if __name__ == "__main__":
    main()
