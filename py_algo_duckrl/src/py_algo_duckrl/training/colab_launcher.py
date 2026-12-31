# ==============================================================================
# 【文件定位】本机 Google Colab CLI 一键打包与远端训练调度器（py_algo_duckrl/src/py_algo_duckrl/training/colab_launcher.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `training` 训练与上云子包 -> 本机到 Google Colab GPU 远端调度层
#   （纯标准库 + Pydantic，零 PyTorch 依赖，`.github/workflows/put.yml` 轻量 CI 必跑单测）。
# - 【作用与原理】
#   解决多栈大型 Monorepo 不便直接整仓上传或让 Colab 克隆全部 Java/React/Blender 文件的痛点：
#   1. 瘦身打包（`create_colab_bundle`）：仅将 `py_lib_common/` 与 `py_algo_duckrl/`（包含
#      `assets/microduck/{duck.xml,scene.xml,manifest.json}`，自动剔除 `__pycache__`/`runs`/`.pt`/`.mp4`），
#      配合一份仅含这两个成员的精简根 `pyproject.toml` 和 `.python-version` 打成极小 `.tar.gz`；
#   2. 命令编排与安全防扣费（`build_colab_commands` / `launch_colab_training`）：
#      按 `colab new → upload → exec -f colab_runner.py → download → finally stop` 串联执行；
#      默认 `dry_run=True` 只打包并打印命令不申请计费 GPU；真正 `--execute` 时即便中途报错，
#      `finally` 块也会保证执行 `colab stop` 自动释放远端 GPU 会话。
# - 【调用链路】
#   * 上游调用方：`py_algo_duckrl/src/py_algo_duckrl/cli.py`（`colab-launch` 子命令）与
#     `py_algo_duckrl/vmodel/d_put/test_colab_launcher.py`；
#   * 远端执行脚本：`py_algo_duckrl/src/py_algo_duckrl/training/colab_runner.py`；
#   * 路径依赖源：`py_lib_common/src/py_lib_common/paths.py`（`resolve_workspace_paths`）。
# - 【高频命令速查】
#   # 1. 仅打包并预览即将执行的 Colab 命令（默认安全预览，不申请云端 GPU）
#   uv run py-algo-duckrl colab-launch --gpu L4 --preset l4 --dry-run
#   # 2. 确认 Colab 登录态后正式提交远端 GPU 训练
#   colab sessions
#   uv run py-algo-duckrl colab-launch --gpu L4 --preset l4 --execute
#   # 3. 紧急清理所有运行中的 Colab 会话防止持续计费
#   colab stop --all
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入标准日志模块，记录瘦身包体积与调度状态。
import logging

# 引入 `shutil.which`，用于自动查找本机已安装的 `google-colab-cli` 可执行文件。
import shutil

# 引入 `subprocess`，以参数列表形式安全执行 `colab` CLI 外部子进程（不经 shell 拼接，杜绝注入）。
import subprocess

# 引入 `tarfile` 标准库，用于将精简工作区文件压缩打包为 `.tar.gz`。
import tarfile

# 引入内存字节流 `BytesIO`，把动态生成的精简 `pyproject.toml` 与 `.python-version` 直接写入 tar 归档。
from io import BytesIO

# 引入跨平台路径对象 `Path`。
from pathlib import Path

# 引入 Pydantic v2 不可变模型基类、配置字典与字段约束声明。
from pydantic import BaseModel, ConfigDict, Field

# 引入算力档位预设枚举（定义于 `py_algo_duckrl/src/py_algo_duckrl/sim/config.py`）。
from py_algo_duckrl.sim.config import ColabGpuPreset

# 引入跨环境工作区路径解析函数（定义于 `py_lib_common/src/py_lib_common/paths.py`）。
from py_lib_common import resolve_workspace_paths

# 获取 Colab 远端调度模块日志记录器。
logger = logging.getLogger("flsp_py.duckrl.colab")

# 写入上传归档根目录的极简 `pyproject.toml` 模板：刻意剔除 `py_model_blend`，
# 避免远端 Colab Linux 容器同步工作区时误装不需要的 `bpy` 或校验缺失目录。
_COLAB_ROOT_PYPROJECT = """[tool.uv.workspace]
members = [
    "py_lib_common",
    "py_algo_duckrl",
]

[tool.uv.sources]
py_lib_common = { workspace = true }
py_algo_duckrl = { workspace = true }
"""

# 打包时必须跳过的缓存、虚拟环境、历史实验输出及非运行目录（`doc` 与整个 `vmodel` 六阶段目录）。
_EXCLUDED_DIR_NAMES = frozenset(
    {
        "__pycache__",
        ".pytest_cache",
        ".ruff_cache",
        "runs",
        "logs",
        "wandb",
        ".venv",
        "doc",
        "vmodel",
    }
)


class ColabLaunchConfig(BaseModel):
    """【作用与原理】单次 Google Colab 远端 GPU 训练任务的不可变调度配置参数。"""

    # 锁定配置对象不可变，确保打包、上传与停机全程使用一致的会话名与档位。
    model_config = ConfigDict(frozen=True)

    # Colab CLI 会话名称（长度 2..40 字符），贯穿 `new` / `upload` / `exec` / `download` / `stop` 全链路。
    session_name: str = Field(default="flsp-duckrl", min_length=2, max_length=40)
    # 申请的 Google Colab GPU 型号标识（如 `"T4"`、`"L4"`、`"A100"`、`"H100"`）。
    gpu: str = Field(default="L4", description="Colab GPU 型号：T4 / L4 / A100 / H100")
    # 透传给远端 `colab_runner.py` 环境变量 `DUCKRL_PRESET` 的训练档位预设。
    preset: ColabGpuPreset = ColabGpuPreset.COLAB_L4
    # 可选覆盖远端最大 PPO 迭代轮数（传入 `>= 1` 时透传为 `DUCKRL_MAX_ITERATIONS`）。
    max_iterations: int | None = Field(default=None, ge=1)
    # 是否在 Colab VM 虚拟环境中额外执行 `uv pip install mjlab`（透传为 `DUCKRL_INSTALL_MJLAB=1`）。
    install_mjlab: bool = Field(
        default=False, description="是否在 Colab VM 内额外安装 mjlab（MuJoCo Warp）"
    )
    # 训练结束后是否保留远端会话不自动执行 `colab stop`（默认 `False`，优先自动释放算力省钱）。
    keep_session: bool = Field(
        default=False, description="训练完毕后是否保留会话不自动执行 colab stop"
    )
    # 是否仅执行本地瘦身打包与命令预览（默认 `True`）；只有显式置为 `False` 才真正调用 `subprocess.run`。
    dry_run: bool = Field(
        default=True, description="仅打包并打印即将执行的 colab 命令，不真正申请计费 GPU"
    )


def resolve_colab_binary() -> str:
    """【作用与原理】优先在系统 `PATH` 中定位 `colab` 可执行文件；未重载 shell 时回退探测 `~/.local/bin/colab`。"""
    found = shutil.which("colab")
    if found:
        return found
    # `uv tool install google-colab-cli` 默认把可执行入口软链在 `~/.local/bin/colab`。
    fallback = Path.home() / ".local" / "bin" / "colab"
    if fallback.is_file():
        return str(fallback)
    # 仍未找到时抛出带一键安装指令的中文异常。
    raise FileNotFoundError(
        "未找到 Google Colab CLI（`colab`）。请先执行：\n"
        "  uv tool install google-colab-cli\n"
        "  uv tool update-shell"
    )


def create_colab_bundle(
    # 目标 `.tar.gz` 精简归档输出路径，来自 `launch_colab_training` 或 `py_algo_duckrl/vmodel/d_put/test_colab_launcher.py`。
    output_archive: Path,
    *,
    # 可选的显式仓库根目录覆盖路径；留空时由 `resolve_workspace_paths()` 自动向上探测。
    repo_root: Path | None = None,
) -> Path:
    """【作用与原理】将 `py_lib_common/` + `py_algo_duckrl/`（含 MJCF 资产）与精简 `pyproject.toml` 打包为 `.tar.gz`。"""
    paths = resolve_workspace_paths(repo_root)
    output_archive.parent.mkdir(parents=True, exist_ok=True)

    with tarfile.open(output_archive, "w:gz") as tar:
        # 注入仅含 2 个成员的精简工作区总配置与 Python 3.13 版本锁文件，使远端 `uv sync` 开箱即用。
        _add_bytes(tar, "pyproject.toml", _COLAB_ROOT_PYPROJECT.encode("utf-8"))
        _add_bytes(tar, ".python-version", b"3.13\n")

        # 只遍历 `py_lib_common` 与 `py_algo_duckrl`，天然彻底排除 `py_model_blend`、Java 12 模块、React 4 模块与 IaC。
        for sub_dir in (paths.py_lib_common_dir, paths.py_algo_duckrl_dir):
            if not sub_dir.is_dir():
                raise FileNotFoundError(f"缺少工作区子目录：{sub_dir}")
            for file_path in sorted(sub_dir.rglob("*")):
                if not file_path.is_file():
                    continue
                rel = file_path.relative_to(paths.repo_root)
                # 跳过缓存目录、历史 `runs/` 输出以及编译字节码/大体积权重/视频文件。
                if any(part in _EXCLUDED_DIR_NAMES for part in rel.parts):
                    continue
                if file_path.suffix in {".pyc", ".pt", ".ckpt", ".mp4"}:
                    continue
                # 使用跨平台 `/` 路径写入归档，保证远端 Linux 解压后目录结构与本地完全一致。
                tar.add(file_path, arcname=rel.as_posix())

    return output_archive


def _add_bytes(
    # 正在写入的 `tarfile.TarFile` 归档句柄，来自 `create_colab_bundle`。
    tar: tarfile.TarFile,
    # 归档内的目标相对文件名（如 `"pyproject.toml"` 或 `".python-version"`）。
    arcname: str,
    # 待写入的 UTF-8 原始字节载荷。
    payload: bytes,
) -> None:
    """把内存字节块直接打包成归档中的普通文件条目，无需先落临时磁盘文件。"""
    info = tarfile.TarInfo(name=arcname)
    info.size = len(payload)
    tar.addfile(info, BytesIO(payload))


def build_colab_commands(
    # 单次远端训练调度配置对象，来自 `launch_colab_training` 或单元测试。
    config: ColabLaunchConfig,
    *,
    # `colab` CLI 可执行路径（预览模式下固定传 `"colab"`，正式执行时为绝对路径）。
    colab_bin: str,
    # 本地已生成的瘦身 `.tar.gz` 代码包路径。
    bundle_path: Path,
    # 将发送到 Colab 容器内执行的自包含引导脚本路径（同目录 `colab_runner.py`）。
    runner_script: Path,
    # 远端训练结束后把 `/content/duckrl_artifacts.tar.gz` 下载回本机的目标路径。
    local_artifact_archive: Path,
) -> list[list[str]]:
    """【作用与原理】按 `google-colab-cli` 命令规范组装 `new -> upload -> exec -> download -> [stop]` 完整指令序列。"""
    # 构造远端执行命令，并通过 `--env` 注入档位、是否安装 `mjlab` 与可选最大迭代轮数。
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

    # 依次编排：1. 申请 GPU 会话 -> 2. 上传瘦身代码包 -> 3. 执行远端训练脚本 -> 4. 拉回训练与导出产物压缩包。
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
    # 除非用户显式传入 `--keep-session`，否则在末尾追加自动停机命令防止 GPU 闲置计费。
    if not config.keep_session:
        commands.append([colab_bin, "stop", "-s", config.session_name])
    return commands


def launch_colab_training(
    # 单次远端调度配置对象，来自 `cli.py`（`colab-launch` 子命令）。
    config: ColabLaunchConfig,
) -> list[list[str]]:
    """【作用与原理】先完成本地精简打包与命令组装；在 `--dry-run` 时仅返回计划清单，在 `--execute` 时真正执行并托管停机回收。"""
    paths = resolve_workspace_paths()
    # 将临时上传包与回传产物包统一放在 `py_algo_duckrl/runs/colab_staging/` 下（已由 `.gitignore` 忽略）。
    staging_dir = paths.duckrl_runs_dir / "colab_staging"
    bundle_path = create_colab_bundle(
        staging_dir / "duckrl_bundle.tar.gz", repo_root=paths.repo_root
    )
    local_artifact_archive = staging_dir / f"{config.session_name}_artifacts.tar.gz"
    # 定位同目录下的远端执行脚本 `py_algo_duckrl/src/py_algo_duckrl/training/colab_runner.py`。
    runner_script = Path(__file__).resolve().parent / "colab_runner.py"

    # 预览模式下不强求本机已安装 `colab` 二进制，直接用占位命令名 `"colab"` 展示执行计划。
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

    # 正式执行阶段：记录会话是否已成功创建；无论上传/训练/下载哪一步失败，`finally` 都自动停机避免忘关 GPU。
    created = False
    try:
        subprocess.run(commands[0], check=True)
        created = True
        # 中间步骤为 `upload` -> `exec` -> `download`（若不保留会话则末尾的 `stop` 交由下方 `finally` 统一执行一次）。
        for cmd in commands[1:-1] if not config.keep_session else commands[1:]:
            subprocess.run(cmd, check=True)
    finally:
        if created and not config.keep_session:
            # 停机清理用 `check=False` 避免覆盖掉 `try` 块中真正导致训练中断的原始异常。
            subprocess.run([colab_bin, "stop", "-s", config.session_name], check=False)

    return commands
