# ==============================================================================
# 【文件定位】blend 肖像工坊跨环境路径解析模块（blend/src/blend/core/paths.py）
# ------------------------------------------------------------------------------
# - 所属层级：blend 肖像工坊 -> `core` 公共底座 -> 运行时路径配置层。
# - 【作用与原理】
#   显式区分 `blend_root`（`jaxp/blend`）与 `repo_root`（Monorepo 根 `jaxp/`），
#   彻底杜绝在源码中硬编码 `/Users/...` 等本机绝对路径：
#   1. 优先使用函数显式传入的 `blend_root` / `repo_root` 参数（方便单元测试传入 `tmp_path` 沙盒）；
#   2. 其次通过 `pydantic-settings` 自动读取环境变量 `JAXP_BLEND_ROOT` 或 `JAXP_REPO_ROOT`；
#   3. 均未指定时，依次从当前工作目录 `Path.cwd()` 与本源码文件 `__file__` 向上逐级查找
#      包含 `name = "jaxp-blend"` 标记的 `pyproject.toml`；
#   4. 跨项目序列帧目标目录 `web_avatar_frames_dir` 精确派生至
#      `<repo_root>/react/app_zustand/public/assets/frames`。
# - 【规则级别】《工程规范》
#   全包严禁写死绝对路径，所有读写目录统一经 `resolve_blend_paths()` 派生。
# - 【调用链路】
#   * 消费方：`blend/src/blend/avatar/pipeline.py`（读取 `raw_dir` 与 `exported_dir`）、
#     `blend/vmodel/d_put/test_avatar.py`（校验全部优先级分支与跨项目帧目录）。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 联合类型标注风格。
from __future__ import annotations

# 引入跨平台路径对象 `Path`，统一处理目录拼接、符号链接解析与相对位置查找。
from pathlib import Path

# 引入 Pydantic 字段元信息声明函数 `Field`，补充中文说明文字。
from pydantic import Field

# 引入 `pydantic-settings` 配置基类与字典，自动将环境变量映射为强类型字段。
from pydantic_settings import BaseSettings, SettingsConfigDict


class BlendSettings(BaseSettings):
    """【作用与原理】读取带 `JAXP_` 前缀的可选环境变量（`JAXP_REPO_ROOT` / `JAXP_BLEND_ROOT`）。"""

    # 配置环境变量前缀为 `JAXP_` 并忽略无关的 `JAXP_*` 环境变量（避免容器或测试环境里混入其他变量时报错）。
    model_config = SettingsConfigDict(env_prefix="JAXP_", extra="ignore")

    # 可选的 Monorepo 根目录覆盖路径，对应环境变量 `JAXP_REPO_ROOT`；未设置时保持 None。
    repo_root: Path | None = Field(
        default=None,
        description="显式指定 jaxp Monorepo 根目录（其下应包含 blend/ 与 react/）",
    )
    # 可选的 blend/ 项目根目录覆盖路径，对应环境变量 `JAXP_BLEND_ROOT`；优先级高于 `JAXP_REPO_ROOT`。
    blend_root: Path | None = Field(
        default=None,
        description="显式指定 blend/ 肖像工坊项目根目录",
    )


class BlendPaths:
    """【作用与原理】集中管理 `blend/` 内部资产目录与跨项目 React 静态帧输出目录的只读路径视图。"""

    def __init__(
        # 当前正在构造的 `BlendPaths` 实例引用，由 Python 在实例化时自动传入。
        self,
        # 已解析规范化的 `blend/` 项目根目录路径，来自 `resolve_blend_paths()`。
        blend_root: Path,
        # 可选的 `jaxp` Monorepo 根目录路径；传 None 时默认取 `blend_root.parent`。
        repo_root: Path | None = None,
    ) -> None:
        # 解析符号链接与 `..` 相对段，固定保存规范化的 `blend/` 绝对路径。
        self.blend_root = blend_root.resolve()
        # 固定保存规范化的 Monorepo 根路径，确保跨项目派生的 React 目录稳定准确。
        self.repo_root = (repo_root or self.blend_root.parent).resolve()

    # 【注解】@property（Python 内置描述符装饰器）：
    #   1. 实际效果：把无参方法暴露为只读属性（通过 `paths.raw_dir` 访问，无需加括号），禁止调用方误赋值覆盖；
    #   2. 等效写法：在 `__init__` 里提前算好并赋给普通实例属性 `self.raw_dir = ...`（但普通属性可被外部意外改写）；
    #   3. 选择原因：用 `@property` 保持视图只读且不额外占用实例存储字段，与 `robot/lib_common` 风格对称。
    @property
    def raw_dir(self) -> Path:
        """存放图生 3D 原始个人 `.glb` 模型的本地输入目录（内容已被根目录 `.gitignore` 排除）。"""
        # 拼装并返回 `<blend_root>/assets/raw`。
        return self.blend_root / "assets" / "raw"

    # 【注解】@property（效果：只读属性访问；等效写法：普通只读字段；选择原因：保持路径视图不可随意修改）。
    @property
    def exported_dir(self) -> Path:
        """存放 Blender 渲染导出的 `.webp` 序列帧、精简 `.glb` 与 `.blend` 工程快照目录。"""
        # 拼装并返回 `<blend_root>/assets/exported`。
        return self.blend_root / "assets" / "exported"

    # 【注解】@property（效果：只读属性访问；等效写法：普通只读字段；选择原因：保证跨项目 React 输出路径派生口径单一）。
    @property
    def web_avatar_frames_dir(self) -> Path:
        """跨项目指向 `react/app_zustand/public/assets/frames` 的前端序列帧静态资源目标目录。"""
        # 拼装并返回 `<repo_root>/react/app_zustand/public/assets/frames`（供 `FrameSequenceAvatarStage` 加载）。
        return self.repo_root / "react" / "app_zustand" / "public" / "assets" / "frames"


def _is_blend_project_root(
    # 待检测的候选目录路径，来自 `resolve_blend_paths()` 向上遍历的每一级父目录。
    directory: Path,
) -> bool:
    """检查给定目录是否为真实的 `blend/` 项目根（存在包含 `name = "jaxp-blend"` 的 `pyproject.toml`）。"""
    # 构造候选配置文件路径 `<directory>/pyproject.toml`。
    pyproject = directory / "pyproject.toml"
    # 同时校验文件存在与项目名匹配，防止误把仓库根或 `robot/pyproject.toml` 当成 `blend/` 项目根。
    return pyproject.is_file() and 'name = "jaxp-blend"' in pyproject.read_text(encoding="utf-8")


def resolve_blend_paths(
    # 可选显式覆盖的 `blend/` 项目根目录路径（单元测试常传入临时目录）。
    blend_root: Path | None = None,
    *,
    # 仅关键字参数：可选显式覆盖的 Monorepo 根目录路径，用于定位 `react/` 静态帧目录。
    repo_root: Path | None = None,
) -> BlendPaths:
    """【作用与原理】按「显式入参 -> `JAXP_BLEND_ROOT` -> `JAXP_REPO_ROOT` -> 自动探测 `pyproject.toml`」顺序解析路径视图。"""
    # 实例化设置对象，一次性从当前进程环境变量读取 `JAXP_REPO_ROOT` 与 `JAXP_BLEND_ROOT`。
    settings = BlendSettings()
    # 先确定候选 Monorepo 根目录（函数入参优先级高于环境变量）。
    resolved_repo = repo_root or settings.repo_root
    # 优先级 1：调用方直接传入了 `blend_root` 时直接使用，不再探测文件系统。
    if blend_root is not None:
        return BlendPaths(blend_root, repo_root=resolved_repo)
    # 优先级 2：环境变量显式设置了 `JAXP_BLEND_ROOT` 时直接使用。
    if settings.blend_root is not None:
        return BlendPaths(settings.blend_root, repo_root=resolved_repo)
    # 优先级 3：只指定了 `repo_root`（或 `JAXP_REPO_ROOT`）时，优先定位 `<repo_root>/blend` 子目录。
    if resolved_repo is not None:
        candidate = resolved_repo.resolve() / "blend"
        # 若 `blend/` 子目录存在则取子目录；否则兼容扁平容器环境直接回退为 `resolved_repo` 自身。
        return BlendPaths(
            candidate if candidate.is_dir() else resolved_repo, repo_root=resolved_repo
        )

    # 优先级 4：均未显式指定时，依次从当前工作目录和本源码所在路径逐级向上查找 `blend/pyproject.toml`。
    for origin in (Path.cwd().resolve(), Path(__file__).resolve()):
        for directory in (origin, *origin.parents):
            if _is_blend_project_root(directory):
                return BlendPaths(directory, repo_root=directory.parent)

    # 最终兜底：无法匹配标记文件时以当前工作目录作为 `blend_root` 返回，避免函数静默返回 None。
    cwd = Path.cwd().resolve()
    return BlendPaths(cwd, repo_root=cwd.parent)
