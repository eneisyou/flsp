# ==============================================================================
# 【文件定位】robot_common 跨环境工作区路径解析模块（robot/lib_common/src/robot_common/paths.py）
# ------------------------------------------------------------------------------
# - 所属层级：robot/lib_common -> 运行时配置与路径解析层（方案 P-A：仅管理 `robot/` 下 3 个子模块）。
# - 【作用与原理】
#   统一兼容三种真实运行环境目录拓扑，杜绝硬编码 `/Users/...` 本机绝对路径：
#   1. 本地 Monorepo 根（`jaxp/`，其下包含 `robot/pyproject.toml`）；
#   2. 本地 `robot/` 工作区根（`jaxp/robot/`，自身直接包含 `[tool.uv.workspace]`）；
#   3. Google Colab 扁平解压目录（如 `/content/jaxp_duckrl/`，直接包含 `[tool.uv.workspace]`）。
#   优先读取环境变量 `JAXP_REPO_ROOT`（通过 `pydantic-settings` 自动映射），未设置时向上探测 `pyproject.toml`。
# - 【规则级别】《工程规范》
#   `robot/` 全部源码严禁写死绝对路径，一律从 `resolve_workspace_paths()` 派生。
# - 【调用链路】
#   * `robot/model/src/robot_model/pipeline.py`：读取 `model_raw_dir`、`model_exported_dir` 与 `microduck_mjcf_dir`；
#   * `robot/duckrl/src/duckrl/cli.py`、`training/{ppo,colab_runner}.py`：读取 `microduck_mjcf_dir`、`lib_common_dir`、`duckrl_dir` 与 `duckrl_runs_dir`；
#   * 单元测试：`robot/lib_common/vmodel/d_put/test_math3d_and_manifest.py`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 联合类型标注风格。
from __future__ import annotations

# 引入跨平台路径对象 `Path`，使用 `/` 运算符安全拼接路径并归一化符号链接。
from pathlib import Path

# 引入 Pydantic 字段元信息声明函数 `Field`。
from pydantic import Field

# 引入 `pydantic-settings` 强类型环境变量配置基类与配置字典。
from pydantic_settings import BaseSettings, SettingsConfigDict


class WorkspaceSettings(BaseSettings):
    """【作用与原理】读取带 `JAXP_` 前缀的可选环境变量 `JAXP_REPO_ROOT`，支持在 Colab 或容器中显式覆盖工作区根目录。"""

    # 设置环境变量前缀为 `JAXP_`（字段 `repo_root` 自动绑定 `JAXP_REPO_ROOT`），忽略无关的 `JAXP_*` 变量。
    model_config = SettingsConfigDict(env_prefix="JAXP_", extra="ignore")

    # 可选显式路径：支持指向 Monorepo 根 `jaxp/`、`robot/` 根或 Colab 解压目录；留空时交由自动探测。
    repo_root: Path | None = Field(
        default=None,
        description="显式指定 Monorepo 根、robot/ 工作区根或 Colab 解压目录；留空时自动向上查找 pyproject.toml",
    )


class WorkspacePaths:
    """【作用与原理】集中管理 `robot/` 下 3 个子模块及资产交接目录的只读路径视图。"""

    def __init__(
        # 当前正在初始化的 `WorkspacePaths` 实例引用。
        self,
        # 已解析的 `robot/` 工作区根（或 Colab 扁平工作区根）路径。
        robot_root: Path,
        # 可选 Monorepo 根目录路径；在 Colab 扁平环境下等同于 `robot_root`。
        repo_root: Path | None = None,
    ) -> None:
        # 解析符号链接与 `..` 相对段，固定保存规范化的工作区绝对根路径。
        self.robot_root = robot_root.resolve()
        # 固定保存外层 Monorepo 根路径（未提供时回退为 `self.robot_root`）。
        self.repo_root = (repo_root or self.robot_root).resolve()

    # 【注解】@property（Python 内置描述符装饰器）：
    #   1. 实际效果：将方法暴露为只读属性（`paths.lib_common_dir` 访问，无需括号），防止调用方意外覆写；
    #   2. 等效写法：在 `__init__` 中赋值普通属性 `self.lib_common_dir = ...`（但缺乏只读保护）；
    #   3. 选择原因：确保全部派生路径统一通过不可变接口读取，保持与 `blend/src/blend/core/paths.py` 对称。
    @property
    def lib_common_dir(self) -> Path:
        """返回机器人公共底座子模块目录 `<robot_root>/lib_common`。"""
        return self.robot_root / "lib_common"

    # 【注解】@property（效果：只读属性访问；等效写法：普通属性；选择原因：保持路径视图不可变）。
    @property
    def model_dir(self) -> Path:
        """返回 MicroDuck MJCF 与网格加工子模块目录 `<robot_root>/model`。"""
        return self.robot_root / "model"

    # 【注解】@property（效果：只读属性访问；等效写法：普通属性；选择原因：保持路径视图不可变）。
    @property
    def duckrl_dir(self) -> Path:
        """返回 MuJoCo + rsl_rl 强化学习子模块目录 `<robot_root>/duckrl`。"""
        return self.robot_root / "duckrl"

    # 【注解】@property（效果：只读属性访问；等效写法：普通属性；选择原因：统一管理原始网格输入路径）。
    @property
    def model_raw_dir(self) -> Path:
        """存放外部 MicroDuck 原始 `.stl`/`.obj`/`.glb` 零件网格的本地输入目录（已被 `.gitignore` 排除）。"""
        return self.model_dir / "assets" / "raw"

    # 【注解】@property（效果：只读属性访问；等效写法：普通属性；选择原因：统一管理模型快照输出路径）。
    @property
    def model_exported_dir(self) -> Path:
        """存放可选可视化 `.blend` 快照等模型导出产物的目录（已被 `.gitignore` 排除）。"""
        return self.model_dir / "assets" / "exported"

    # 【注解】@property（效果：只读属性访问；等效写法：普通属性；选择原因：保证建模导出与仿真加载指向同一目录）。
    @property
    def microduck_mjcf_dir(self) -> Path:
        """存放供 MuJoCo 与 `rsl_rl` 加载的 `duck.xml`、`scene.xml`、`manifest.json` 与 `meshes/`。"""
        return self.duckrl_dir / "assets" / "microduck"

    # 【注解】@property（效果：只读属性访问；等效写法：普通属性；选择原因：统一收敛训练输出产物）。
    @property
    def duckrl_runs_dir(self) -> Path:
        """存放本地训练或 Google Colab 回传的检查点、`policy.onnx`、`weights.bin` 与评估报告。"""
        return self.duckrl_dir / "runs"


def _is_robot_workspace_root(
    # 待探测的候选目录，来自向上逐级遍历的父目录列表。
    directory: Path,
) -> bool:
    """检查给定目录是否为真实的 `robot/` uv 工作区根（存在包含 `[tool.uv.workspace]` 的 `pyproject.toml`）。"""
    # 构造候选 `pyproject.toml` 文件路径。
    pyproject = directory / "pyproject.toml"
    # 同时核验文件存在且包含 uv workspace 标记，防止误匹配 `blend/pyproject.toml` 等单包项目。
    return pyproject.is_file() and "[tool.uv.workspace]" in pyproject.read_text(encoding="utf-8")


def detect_robot_root(
    # 可选的向上探测起点目录；留空时默认从 `Path.cwd()` 开始。
    start: Path | None = None,
) -> tuple[Path, Path]:
    """返回 `(robot_root, repo_root)`：兼容 `JAXP_REPO_ROOT` 指向 Monorepo 根、`robot/` 根或 Colab 扁平目录。"""
    # 读取可选环境变量覆盖配置。
    settings = WorkspaceSettings()
    if settings.repo_root is not None:
        explicit = settings.repo_root.resolve()
        # 情况 A：环境变量直接指向 `robot/` 根或 Colab 扁平工作区根。
        if _is_robot_workspace_root(explicit):
            repo_parent = explicit.parent if explicit.name == "robot" else explicit
            return explicit, repo_parent
        # 情况 B：环境变量指向 Monorepo 根 `jaxp/`，向下探测 `jaxp/robot`。
        nested = explicit / "robot"
        if _is_robot_workspace_root(nested):
            return nested, explicit
        # 情况 C：未发现标记文件时仍尊重用户显式传入路径作为兜底。
        return explicit, explicit

    # 未设置环境变量时，先后从当前工作目录与本源码 `__file__` 向上查找 `[tool.uv.workspace]`。
    cursor = (start or Path.cwd()).resolve()
    for origin in (cursor, Path(__file__).resolve()):
        for directory in (origin, *origin.parents):
            if _is_robot_workspace_root(directory):
                repo_parent = directory.parent if directory.name == "robot" else directory
                return directory, repo_parent

    # 极端兜底：未找到任何标记文件时返回探测起点目录。
    return cursor, cursor


def resolve_workspace_paths(
    # 可选显式覆盖路径（可传 Monorepo 根 `jaxp/`、`robot/` 根或 Colab 扁平解压目录）。
    repo_root: Path | None = None,
) -> WorkspacePaths:
    """【作用与原理】构造并返回 `WorkspacePaths` 路径视图实例，供 `robot/` 三包 CLI、管线与测试统一调用。"""
    if repo_root is not None:
        candidate = repo_root.resolve()
        # 直接指向工作区根或 Colab 扁平根目录。
        if _is_robot_workspace_root(candidate):
            parent = candidate.parent if candidate.name == "robot" else candidate
            return WorkspacePaths(candidate, repo_root=parent)
        # 指向外层 Monorepo 根目录 `jaxp/` 时自动下钻至 `robot/`。
        nested = candidate / "robot"
        if _is_robot_workspace_root(nested):
            return WorkspacePaths(nested, repo_root=candidate)
        # 兜底：保留显式传入路径避免静默丢弃。
        return WorkspacePaths(candidate, repo_root=candidate)

    # 未显式传参时走环境变量 + 自动向上探测逻辑。
    robot_root, detected_repo = detect_robot_root()
    return WorkspacePaths(robot_root, repo_root=detected_repo)
