# ==============================================================================
# 【文件定位】跨环境工作区与资产路径解析模块（py_lib_common/src/py_lib_common/paths.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共库 -> 运行时配置与路径解析层。
# - 【作用与原理】
#   无论脚本是在「本机 macOS 根目录」、「任意子项目目录」还是「Google Colab `/content/work` 解压目录」
#   启动，本模块都会通过环境变量 `FLSP_REPO_ROOT` 或向上嗅探 `pyproject.toml` 自动定位工程根目录，
#   并统一派生 3D 原始输入目录、导出资产目录、MuJoCo MJCF 资产目录与 Flutter 帧图目标目录。
# - 【规则级别】《工程规范》
#   严禁在业务脚本里硬编码 `/Users/xxx/...` 绝对路径，否则在 CI 或 Colab Linux 容器里必然报错。
# - 【调用链路】
#   * `py_model_blend` 调用它读取 `assets/raw/` 并写出 `assets/exported/` 与 `py_algo_duckrl/assets/microduck/`；
#   * `py_algo_duckrl` 调用它定位 `duck.xml` / `scene.xml` 与 `runs/` 训练输出目录。
# ==============================================================================

from __future__ import annotations

from pathlib import Path

from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class WorkspaceSettings(BaseSettings):
    """【作用与原理】读取可选环境变量（前缀 `FLSP_`）以在 Colab 或容器内覆盖默认目录位置。"""

    model_config = SettingsConfigDict(env_prefix="FLSP_", extra="ignore")

    repo_root: Path | None = Field(
        default=None,
        description="显式指定仓库或 Colab 解压工作区根目录，留空时自动向上查找 pyproject.toml",
    )


class WorkspacePaths:
    """【作用与原理】集中管理三栈 Monorepo 中 Python 资产与产出目录的不可变路径视图。"""

    def __init__(self, repo_root: Path) -> None:
        self.repo_root = repo_root.resolve()

    # ==========================================================================
    # 【分区】Python 3 个子项目根目录
    # ==========================================================================

    @property
    def py_lib_common_dir(self) -> Path:
        return self.repo_root / "py_lib_common"

    @property
    def py_model_blend_dir(self) -> Path:
        return self.repo_root / "py_model_blend"

    @property
    def py_algo_duckrl_dir(self) -> Path:
        return self.repo_root / "py_algo_duckrl"

    # ==========================================================================
    # 【分区】3D 资产与 MuJoCo 模型交接目录
    # ==========================================================================

    @property
    def blend_raw_dir(self) -> Path:
        """存放图生 3D 粗糙 `.glb` 与外部 MicroDuck 原始 `.stl/.obj` 的本地输入目录（不提交大文件）。"""
        return self.py_model_blend_dir / "assets" / "raw"

    @property
    def blend_exported_dir(self) -> Path:
        """存放 Blender 脚本导出的 `.blend` 工程快照、个人肖像 `.webp` 序列帧与轻量 `.glb`。"""
        return self.py_model_blend_dir / "assets" / "exported"

    @property
    def microduck_mjcf_dir(self) -> Path:
        """存放供 MuJoCo 与 `rsl_rl` 直接加载的 `duck.xml`、`scene.xml` 与 `meshes/`。"""
        return self.py_algo_duckrl_dir / "assets" / "microduck"

    @property
    def duckrl_runs_dir(self) -> Path:
        """存放本地训练/Colab 回传的检查点、ONNX 模型、weights.bin 与评估轨迹。"""
        return self.py_algo_duckrl_dir / "runs"

    @property
    def flutter_avatar_frames_dir(self) -> Path:
        """【调用链路】对应 `doc/vision.md` 中 Flutter 主线应用的序列帧资产目录。"""
        return self.repo_root / "fl_app_client_riverpod" / "assets" / "frames"


def detect_repo_root(start: Path | None = None) -> Path:
    """【作用与原理】按“环境变量优先 → 向上查找包含 `[tool.uv.workspace]` 的 pyproject.toml”顺序定位根目录。"""
    settings = WorkspaceSettings()
    if settings.repo_root is not None:
        return settings.repo_root.resolve()

    cursor = (start or Path.cwd()).resolve()
    candidates = [cursor, *cursor.parents]
    for directory in candidates:
        pyproject = directory / "pyproject.toml"
        if pyproject.is_file() and "[tool.uv.workspace]" in pyproject.read_text(encoding="utf-8"):
            return directory

    # 兜底：若从安装包内部调用且 cwd 不在仓库内，回溯源码文件自身所在目录
    source_dir = Path(__file__).resolve()
    for directory in source_dir.parents:
        pyproject = directory / "pyproject.toml"
        if pyproject.is_file() and "[tool.uv.workspace]" in pyproject.read_text(encoding="utf-8"):
            return directory

    return cursor


def resolve_workspace_paths(repo_root: Path | None = None) -> WorkspacePaths:
    """【作用与原理】构造并返回 `WorkspacePaths` 实例，供 CLI、管线与测试统一调用。"""
    root = repo_root.resolve() if repo_root is not None else detect_repo_root()
    return WorkspacePaths(root)
