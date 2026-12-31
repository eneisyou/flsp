# ==============================================================================
# 【文件定位】跨环境工作区与资产路径解析模块（py_lib_common/src/py_lib_common/paths.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共库 -> 运行时配置与路径解析层。
# - 【作用与原理】
#   统一屏蔽「本机 macOS 根目录运行」、「任意子项目目录运行」、「GitHub Actions Runner」与
#   「Google Colab `/content/work` 解压目录运行」之间的目录差异：
#   1. 优先读取 `FLSP_REPO_ROOT` 环境变量（通过 `pydantic-settings` 自动映射）；
#   2. 若未设置环境变量，则从调用起点（或当前工作目录 `Path.cwd()`）逐级向上查找包含
#      `[tool.uv.workspace]` 标记的根 `pyproject.toml`；
#   3. 若从外部目录调用已安装的包，再回溯本源码文件 `__file__` 的父级目录定位仓库根目录；
#   4. 通过不可变视图 `WorkspacePaths` 派生全部 3 个 Python 子项目及资产交接目录。
# - 【规则级别】《工程规范》
#   全仓业务代码严禁硬编码 `/Users/...` 等本机绝对路径，所有路径均应从 `resolve_workspace_paths()` 派生。
# - 【调用链路】
#   * `py_model_blend/src/py_model_blend/avatar/pipeline.py` 与 `microduck/pipeline.py`：
#     读取 `blend_raw_dir` 原始资产并写出 `blend_exported_dir` 与 `microduck_mjcf_dir`；
#   * `py_algo_duckrl/src/py_algo_duckrl/cli.py`、`training/ppo.py`、`training/colab_launcher.py`：
#     读取 `microduck_mjcf_dir`（`duck.xml` / `scene.xml`）、`py_lib_common_dir`、`py_algo_duckrl_dir`
#     与 `duckrl_runs_dir`；
#   * 单元测试：`py_lib_common/vmodel/d_put/test_math3d_and_manifest.py`、`py_algo_duckrl/vmodel/d_put/`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），支持 `Path | None` 等现代 Python 3.13 联合类型标注。
from __future__ import annotations

# 引入跨平台路径对象 `Path`，使用 `/` 运算符拼接子目录并统一解析规范绝对路径。
from pathlib import Path

# 引入 Pydantic 字段元信息声明函数 `Field`。
from pydantic import Field

# 引入 `pydantic-settings` 环境变量配置基类与配置字典，实现无需手写 `os.getenv` 的强类型配置解析。
from pydantic_settings import BaseSettings, SettingsConfigDict


class WorkspaceSettings(BaseSettings):
    """【作用与原理】读取带 `FLSP_` 前缀的可选环境变量，支持在 Colab 或容器中显式覆盖工作区根目录。"""

    # 配置环境变量前缀为 `FLSP_`（因此下方 `repo_root` 字段对应环境变量 `FLSP_REPO_ROOT`），
    # 并设置 `extra="ignore"` 忽略同进程中其他无关的 `FLSP_*` 环境变量（如前端/后端测试变量）。
    model_config = SettingsConfigDict(env_prefix="FLSP_", extra="ignore")

    # 可选的显式仓库根目录路径；未设置 `FLSP_REPO_ROOT` 时保持 `None`，交由下方 `detect_repo_root` 自动探测。
    repo_root: Path | None = Field(
        default=None,
        description="显式指定仓库或 Colab 解压工作区根目录，留空时自动向上查找 pyproject.toml",
    )


class WorkspacePaths:
    """【作用与原理】集中管理三栈 Monorepo 中 Python 3 个子项目及资产交接目录的只读路径视图。"""

    def __init__(
        # 当前正在初始化的 `WorkspacePaths` 实例引用。
        self,
        # 已确定好的仓库（或 Colab 解压工作区）根目录路径，来自 `resolve_workspace_paths`。
        repo_root: Path,
    ) -> None:
        # 解析符号链接与相对段，固定保存规范化的绝对根目录路径，确保后续派生子路径稳定一致。
        self.repo_root = repo_root.resolve()

    # ==========================================================================
    # 【分区】Python 3 个扁平子项目根目录
    # ==========================================================================

    # 【注解】@property（Python 内置只读属性描述符）：
    #   1. 实际效果：将无参路径派生方法暴露为只读属性（`paths.py_lib_common_dir`），禁止外部直接覆写；
    #   2. 等效写法：在 `__init__` 中提前计算并存为实例字段，或写成普通方法 `get_py_lib_common_dir()`；
    #   3. 选择原因：按需从 `self.repo_root` 动态拼接，不重复存多份路径状态且读取简洁。
    @property
    def py_lib_common_dir(
        # 当前 `WorkspacePaths` 实例引用。
        self,
    ) -> Path:
        """返回纯 Python 公共底座子项目根目录 `<repo_root>/py_lib_common`。"""
        return self.repo_root / "py_lib_common"

    # 【注解】@property：只读派生属性，返回 Blender 3D 资产工厂子项目根目录。
    @property
    def py_model_blend_dir(
        # 当前 `WorkspacePaths` 实例引用。
        self,
    ) -> Path:
        """返回 Blender `bpy` 3D 资产工厂子项目根目录 `<repo_root>/py_model_blend`。"""
        return self.repo_root / "py_model_blend"

    # 【注解】@property：只读派生属性，返回 MuJoCo + `rsl_rl` 强化学习子项目根目录。
    @property
    def py_algo_duckrl_dir(
        # 当前 `WorkspacePaths` 实例引用。
        self,
    ) -> Path:
        """返回 MuJoCo + `rsl_rl` 强化学习工坊子项目根目录 `<repo_root>/py_algo_duckrl`。"""
        return self.repo_root / "py_algo_duckrl"

    # ==========================================================================
    # 【分区】3D 资产、MuJoCo 模型与训练输出交接目录
    # ==========================================================================

    # 【注解】@property：只读派生属性，指向本地未跟踪大体积原始 3D 资产输入目录。
    @property
    def blend_raw_dir(
        # 当前 `WorkspacePaths` 实例引用。
        self,
    ) -> Path:
        """存放图生 3D 原始 `.glb` 与外部 MicroDuck 原始 `.stl`/`.obj` 的本地输入目录（`.gitignore` 排除大文件）。"""
        return self.py_model_blend_dir / "assets" / "raw"

    # 【注解】@property：只读派生属性，指向 Blender 批处理导出产物目录。
    @property
    def blend_exported_dir(
        # 当前 `WorkspacePaths` 实例引用。
        self,
    ) -> Path:
        """存放 Blender 导出的 `.blend` 工程快照、个人肖像 96 帧 `.webp` 序列帧与轻量化 `.glb`。"""
        return self.py_model_blend_dir / "assets" / "exported"

    # 【注解】@property：只读派生属性，指向跨模块交接的 MuJoCo MJCF 资产目录。
    @property
    def microduck_mjcf_dir(
        # 当前 `WorkspacePaths` 实例引用。
        self,
    ) -> Path:
        """存放供 MuJoCo 与 `rsl_rl` 直接加载的 `duck.xml`、`scene.xml`、`manifest.json` 与 `meshes/`。"""
        return self.py_algo_duckrl_dir / "assets" / "microduck"

    # 【注解】@property：只读派生属性，指向训练实验日志、权重与 ONNX 导出目录。
    @property
    def duckrl_runs_dir(
        # 当前 `WorkspacePaths` 实例引用。
        self,
    ) -> Path:
        """存放本地训练或 Google Colab 回传的检查点、`policy.onnx`、`weights.bin` 与评估报告。"""
        return self.py_algo_duckrl_dir / "runs"

    # 【注解】@property：只读派生属性，指向前端 React 肖像序列帧静态资产目录。
    @property
    def web_avatar_frames_dir(
        # 当前 `WorkspacePaths` 实例引用。
        self,
    ) -> Path:
        """【调用链路】指向 `re_app_client_zustand/public/assets/frames`（对应 `doc/vision.md` 中 React 客户端序列帧静态资源约定路径）。"""
        return self.repo_root / "re_app_client_zustand" / "public" / "assets" / "frames"


def detect_repo_root(
    # 可选的向上探测起点目录；由调用方或测试传入，留空时默认从当前工作目录 `Path.cwd()` 开始向上查找。
    start: Path | None = None,
) -> Path:
    """【作用与原理】按「`FLSP_REPO_ROOT` 环境变量 -> 起点向上找根 `pyproject.toml` -> 源码路径回溯 -> 起点兜底」顺序定位根目录。"""
    # 优先级 1：读取环境变量配置，若设置了 `FLSP_REPO_ROOT`（例如 Colab 远端启动器注入）则直接采纳。
    settings = WorkspaceSettings()
    if settings.repo_root is not None:
        return settings.repo_root.resolve()

    # 优先级 2：从指定起点或进程当前工作目录出发，枚举自身及全部祖先目录逐层寻找工作区根标记。
    cursor = (start or Path.cwd()).resolve()
    candidates = [cursor, *cursor.parents]
    for directory in candidates:
        pyproject = directory / "pyproject.toml"
        # 用 `[tool.uv.workspace]` 精确区分根目录总配置与子项目内各自的 `pyproject.toml`。
        if pyproject.is_file() and "[tool.uv.workspace]" in pyproject.read_text(encoding="utf-8"):
            return directory

    # 优先级 3（兜底）：若用户从仓库外其他目录调用了虚拟环境里的 CLI，则从本源码文件 `__file__` 向上回溯定位仓库根。
    source_dir = Path(__file__).resolve()
    for directory in source_dir.parents:
        pyproject = directory / "pyproject.toml"
        if pyproject.is_file() and "[tool.uv.workspace]" in pyproject.read_text(encoding="utf-8"):
            return directory

    # 最终兜底：以上目录均未命中工作区配置时，退回起始目录本身避免抛出异常。
    return cursor


def resolve_workspace_paths(
    # 可选的显式根目录覆盖路径；单元测试或 `colab_launcher.pack_training_bundle(repo_root=...)` 可直接传入，默认自动探测。
    repo_root: Path | None = None,
) -> WorkspacePaths:
    """【作用与原理】构造并返回 `WorkspacePaths` 路径视图实例，供三包 CLI、资产管线与测试统一调用。"""
    # 若显式传入 `repo_root` 则规范化后直接使用，否则调用 `detect_repo_root()` 自动识别当前环境根目录。
    root = repo_root.resolve() if repo_root is not None else detect_repo_root()
    # 用最终确定的根目录创建不可变路径视图对象并返回。
    return WorkspacePaths(root)
