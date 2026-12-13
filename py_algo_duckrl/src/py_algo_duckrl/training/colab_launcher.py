# ==============================================================================
# 【文件定位】本机 Google Colab CLI 一键打包与远端训练调度器（py_algo_duckrl/.../training/colab_launcher.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `training` 训练与上云子包 -> Google Colab GPU 远端调度层。
# - 【作用与原理】
#   解决大 Monorepo 无法直接给 Colab 指定分支克隆的痛点：
#   1. 仅把 `py_lib_common/` + `py_algo_duckrl/`（含 `assets/microduck/{duck.xml, scene.xml}`）
#      与一份排除 `py_model_blend/bpy` 的精简根 `pyproject.toml` 打包为 ~40KB `.tar.gz`；
#   2. 串联 `colab new → upload → exec -f colab_runner.py → download → finally stop` 自动释放 GPU。
# - 【高频命令速查】
#   # 1. 仅打包并预览即将执行的 Colab 命令（零费用）
#   uv run py-algo-duckrl colab-launch --gpu L4 --preset l4 --dry-run
#   # 2. 确认 Colab 登录态后正式提交远端 GPU 训练
#   colab sessions
#   uv run py-algo-duckrl colab-launch --gpu L4 --preset l4 --execute
#   # 3. 紧急清理所有运行中的 Colab 会话防扣费
#   colab stop --all
# ==============================================================================

from __future__ import annotations

import logging
import shutil
import subprocess
import tarfile
from io import BytesIO
from pathlib import Path

from pydantic import BaseModel, ConfigDict, Field

from py_algo_duckrl.sim.config import ColabGpuPreset
from py_lib_common import resolve_workspace_paths

logger = logging.getLogger("flsp_py.duckrl.colab")

_COLAB_ROOT_PYPROJECT = """[tool.uv.workspace]
members = [
    "py_lib_common",
    "py_algo_duckrl",
]

[tool.uv.sources]
py_lib_common = { workspace = true }
py_algo_duckrl = { workspace = true }
"""

_EXCLUDED_DIR_NAMES = frozenset(
    {
        "__pycache__",
        ".pytest_cache",
        ".ruff_cache",
        "runs",
        "logs",
        "wandb",
        ".venv",
    }
)


class ColabLaunchConfig(BaseModel):
    """【作用与原理】单次 Google Colab 远端 GPU 训练任务的配置参数。"""

    model_config = ConfigDict(frozen=True)

    session_name: str = Field(default="flsp-duckrl", min_length=2, max_length=40)
    gpu: str = Field(default="L4", description="Colab GPU 型号：T4 / L4 / A100 / H100")
    preset: ColabGpuPreset = ColabGpuPreset.COLAB_L4
    max_iterations: int | None = Field(default=None, ge=1)
    install_mjlab: bool = Field(
        default=False, description="是否在 Colab VM 内额外安装 mjlab（MuJoCo Warp）"
    )
    keep_session: bool = Field(
        default=False, description="训练完毕后是否保留会话不自动执行 colab stop"
    )
    dry_run: bool = Field(
        default=True, description="仅打包并打印即将执行的 colab 命令，不真正申请计费 GPU"
    )


def resolve_colab_binary() -> str:
    """【作用与原理】优先在 PATH 中查找 `colab`，若尚未重载 shell 则自动回退 `~/.local/bin/colab`。"""
    found = shutil.which("colab")
    if found:
        return found
    fallback = Path.home() / ".local" / "bin" / "colab"
    if fallback.is_file():
        return str(fallback)
    raise FileNotFoundError(
        "未找到 Google Colab CLI（`colab`）。请先执行：\n"
        "  uv tool install google-colab-cli\n"
        "  uv tool update-shell"
    )


def create_colab_bundle(
    output_archive: Path,
    *,
    repo_root: Path | None = None,
) -> Path:
    """【作用与原理】将 `py_lib_common` + `py_algo_duckrl`（含 MJCF 资产）与精简 `pyproject.toml` 打包为 `.tar.gz`。"""
    paths = resolve_workspace_paths(repo_root)
    output_archive.parent.mkdir(parents=True, exist_ok=True)

    with tarfile.open(output_archive, "w:gz") as tar:
        _add_bytes(tar, "pyproject.toml", _COLAB_ROOT_PYPROJECT.encode("utf-8"))
        _add_bytes(tar, ".python-version", b"3.13\n")

        for sub_dir in (paths.py_lib_common_dir, paths.py_algo_duckrl_dir):
            if not sub_dir.is_dir():
                raise FileNotFoundError(f"缺少工作区子目录：{sub_dir}")
            for file_path in sorted(sub_dir.rglob("*")):
                if not file_path.is_file():
                    continue
                rel = file_path.relative_to(paths.repo_root)
                if any(part in _EXCLUDED_DIR_NAMES for part in rel.parts):
                    continue
                if file_path.suffix in {".pyc", ".pt", ".ckpt", ".mp4"}:
                    continue
                tar.add(file_path, arcname=rel.as_posix())

    return output_archive


def _add_bytes(tar: tarfile.TarFile, arcname: str, payload: bytes) -> None:
    info = tarfile.TarInfo(name=arcname)
    info.size = len(payload)
    tar.addfile(info, BytesIO(payload))


def build_colab_commands(
    config: ColabLaunchConfig,
    *,
    colab_bin: str,
    bundle_path: Path,
    runner_script: Path,
    local_artifact_archive: Path,
) -> list[list[str]]:
    """【作用与原理】按 `google-colab-cli 0.8.x` 实测命令规范组装完整远端训练指令序列。"""
    exec_cmd = [
        colab_bin,
        "exec",
        "-s",
        config.session_name,
        "--env",
        f"DUCKRL_PRESET={config.preset.value}",
        "--env",
        f"DUCKRL_INSTALL_MJLAB={'1' if config.install_mjlab else '0'}",
    ]
    if config.max_iterations is not None:
        exec_cmd.extend(["--env", f"DUCKRL_MAX_ITERATIONS={config.max_iterations}"])
    exec_cmd.extend(["-f", str(runner_script)])

    commands = [
        [colab_bin, "new", "-s", config.session_name, "--gpu", config.gpu.upper()],
        [
            colab_bin,
            "upload",
            "-s",
            config.session_name,
            str(bundle_path),
            "/content/duckrl_bundle.tar.gz",
        ],
        exec_cmd,
        [
            colab_bin,
            "download",
            "-s",
            config.session_name,
            "/content/duckrl_artifacts.tar.gz",
            str(local_artifact_archive),
        ],
    ]
    if not config.keep_session:
        commands.append([colab_bin, "stop", "-s", config.session_name])
    return commands


def launch_colab_training(config: ColabLaunchConfig) -> list[list[str]]:
    """【作用与原理】执行精简打包，并在非 dry-run 模式下驱动 Google Colab GPU 训练与自动回收会话。"""
    paths = resolve_workspace_paths()
    staging_dir = paths.duckrl_runs_dir / "colab_staging"
    bundle_path = create_colab_bundle(
        staging_dir / "duckrl_bundle.tar.gz", repo_root=paths.repo_root
    )
    local_artifact_archive = staging_dir / f"{config.session_name}_artifacts.tar.gz"
    runner_script = Path(__file__).resolve().parent / "colab_runner.py"

    colab_bin = resolve_colab_binary() if not config.dry_run else "colab"
    commands = build_colab_commands(
        config,
        colab_bin=colab_bin,
        bundle_path=bundle_path,
        runner_script=runner_script,
        local_artifact_archive=local_artifact_archive,
    )

    if config.dry_run:
        logger.info(
            "[dry-run] 已生成精简上传包：%s（%.1f KB）",
            bundle_path,
            bundle_path.stat().st_size / 1024.0,
        )
        return commands

    created = False
    try:
        subprocess.run(commands[0], check=True)
        created = True
        for cmd in commands[1:-1] if not config.keep_session else commands[1:]:
            subprocess.run(cmd, check=True)
    finally:
        if created and not config.keep_session:
            subprocess.run([colab_bin, "stop", "-s", config.session_name], check=False)

    return commands
