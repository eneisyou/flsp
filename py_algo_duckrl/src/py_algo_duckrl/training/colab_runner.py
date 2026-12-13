# ==============================================================================
# 【文件定位】Google Colab 远端 GPU 训练执行脚本（py_algo_duckrl/.../training/colab_runner.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `training` 训练与上云子包 -> Colab VM 内自包含运行脚本。
# - 【作用与原理】
#   由本机 `training/colab_launcher.py` 通过 `colab exec -s <session> -f colab_runner.py`
#   发送到远端 Colab Linux GPU 虚拟机内运行：解压精简包 → 安装 `uv` 与 `[train,colab]` →
#   执行 `py-algo-duckrl train` → 打包 `/content/duckrl_artifacts.tar.gz` 供本机下载。
# ==============================================================================

from __future__ import annotations

import os
import shutil
import subprocess
import sys
import tarfile
from pathlib import Path

BUNDLE_ARCHIVE = Path("/content/duckrl_bundle.tar.gz")
WORK_DIR = Path("/content/flsp_duckrl")
ARTIFACTS_ARCHIVE = Path("/content/duckrl_artifacts.tar.gz")


def _run(cmd: list[str], *, cwd: Path | None = None, env: dict[str, str] | None = None) -> None:
    print(f"[colab_runner] >>> {' '.join(cmd)}", flush=True)
    subprocess.run(cmd, cwd=str(cwd) if cwd else None, env=env, check=True)


def main() -> None:
    preset = os.environ.get("DUCKRL_PRESET", "l4")
    max_iterations = os.environ.get("DUCKRL_MAX_ITERATIONS", "")
    install_mjlab = os.environ.get("DUCKRL_INSTALL_MJLAB", "0") == "1"

    print(f"[colab_runner] Python={sys.version.split()[0]}, preset={preset}", flush=True)
    if shutil.which("nvidia-smi"):
        _run(["nvidia-smi", "--query-gpu=name,memory.total", "--format=csv,noheader"])
    else:
        print("[colab_runner] 未检测到 NVIDIA GPU，将退回 CPU 运行。", flush=True)

    if not BUNDLE_ARCHIVE.is_file():
        raise FileNotFoundError(f"未找到上传的代码包：{BUNDLE_ARCHIVE}，请先执行 colab upload")

    if WORK_DIR.exists():
        shutil.rmtree(WORK_DIR)
    WORK_DIR.mkdir(parents=True, exist_ok=True)
    with tarfile.open(BUNDLE_ARCHIVE, "r:gz") as tar:
        tar.extractall(WORK_DIR, filter="data")

    if not shutil.which("uv"):
        _run([sys.executable, "-m", "pip", "install", "-q", "uv"])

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

    if install_mjlab:
        print(
            "[colab_runner] 按需在 Colab CUDA 环境额外安装 mjlab（MuJoCo Warp 后端）...", flush=True
        )
        _run(["uv", "pip", "install", "--python", ".venv/bin/python", "mjlab"], cwd=WORK_DIR)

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

    run_env = dict(os.environ)
    run_env["FLSP_REPO_ROOT"] = str(WORK_DIR)
    _run(train_cmd, cwd=WORK_DIR, env=run_env)

    if ARTIFACTS_ARCHIVE.exists():
        ARTIFACTS_ARCHIVE.unlink()
    with tarfile.open(ARTIFACTS_ARCHIVE, "w:gz") as tar:
        tar.add(output_dir, arcname=output_dir.name)
    print(f"[colab_runner] 训练与导出全部完成，产物已打包至：{ARTIFACTS_ARCHIVE}", flush=True)


if __name__ == "__main__":
    main()
