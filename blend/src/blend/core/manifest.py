# ==============================================================================
# 【文件定位】个人 3D 肖像资产导出清单与 SHA-256 校验模块（blend/src/blend/core/manifest.py）
# ------------------------------------------------------------------------------
# - 所属层级：blend 肖像工坊 -> `core` 公共底座 -> 跨项目资产交接契约层（方案 P-A 独立于 `robot/lib_common`）。
# - 【作用与原理】
#   为 `blend/src/blend/avatar/pipeline.py` 生成标准化的 `manifest.json` 导出清单，
#   记录每一帧 `.webp`、精简 `.glb` 与 `.blend` 快照的文件大小及 SHA-256 完整性指纹，
#   方便前端消费校验与产物版本比对。
# - 【调用链路】
#   * 写入方：`blend/src/blend/avatar/pipeline.py`（组装并落盘 `AvatarExportManifest`）；
#   * 验证方：`blend/vmodel/d_put/test_avatar.py`（校验 SHA-256 计算与清单序列化字段）。
# ==============================================================================

# 延迟求值类型注解（PEP 563），允许 `AssetArtifact.from_file` 在类体定义完成前直接返回 `AssetArtifact`。
from __future__ import annotations

# 引入标准库哈希模块，提供 `hashlib.sha256()` 密码学摘要算法。
import hashlib

# 引入 UTC 时区常量与时间戳类，为清单记录跨时区一致的导出生成时间。
from datetime import UTC, datetime

# 引入跨平台路径对象 `Path`，统一处理文件读取、绝对路径归一化与相对 POSIX 路径计算。
from pathlib import Path

# 引入 Pydantic v2 基类、不可变配置字典与字段约束声明函数。
from pydantic import BaseModel, ConfigDict, Field


def compute_sha256(
    # 待计算指纹的导出文件路径；来自 `AssetArtifact.from_file` 或单元测试。
    file_path: Path,
) -> str:
    """【作用与原理】按 64 KiB 分块流式计算文件 64 位小写十六进制 SHA-256 指纹，避免大文件一次性读入内存。"""
    # 初始化空的 SHA-256 增量哈希状态机。
    hasher = hashlib.sha256()
    # 以二进制只读模式打开文件，借助 `with` 确保读取结束或报错时自动关闭文件描述符。
    with file_path.open("rb") as stream:
        # 使用两参数 `iter(callable, sentinel)` 循环每次读取 65536 字节（64 KiB），读到 EOF 空字节 `b""` 自动终止。
        for chunk in iter(lambda: stream.read(65536), b""):
            # 将当前字节块增量送入哈希计算器。
            hasher.update(chunk)
    # 返回固定 64 字符的小写十六进制摘要字符串。
    return hasher.hexdigest()


class AssetArtifact(BaseModel):
    """【作用与原理】单个导出文件的相对路径、字节数与 SHA-256 指纹不可变记录。"""

    # 锁定对象不可变（`frozen=True`），防止清单生成后意外改写文件元信息。
    model_config = ConfigDict(frozen=True)

    # 相对于导出根目录的标准 POSIX 路径（统一 `/` 分隔符，保证 macOS 与 Linux 清单格式一致）。
    relative_path: str
    # 文件实际字节数，通过 `ge=0` 约束禁止出现非法负数大小。
    size_bytes: int = Field(..., ge=0)
    # 64 位小写十六进制 SHA-256 指纹，强制长度精确为 64 个字符拦截空串或截断摘要。
    sha256: str = Field(..., min_length=64, max_length=64)

    # 【注解】@classmethod（Python 内置描述符装饰器）：
    #   1. 实际效果：将首个参数绑定为类对象 `cls` 而非实例 `self`，可直接通过 `AssetArtifact.from_file(...)` 调用；
    #   2. 等效写法：写在类外的独立工厂函数 `build_asset_artifact(...)` 或用 `@staticmethod` 硬编码 `AssetArtifact(...)`；
    #   3. 选择原因：返回 `cls(...)` 在子类继承时可自动构造子类实例，同时把“从磁盘构建产物记录”收口在本类命名空间内。
    @classmethod
    def from_file(
        # 当前调用的类对象本身（`AssetArtifact` 或其子类），由 Python 解释器自动传入。
        cls,
        # 磁盘上已生成的产物文件路径，来自 `blend/src/blend/avatar/pipeline.py` 或测试。
        file_path: Path,
        # 导出产物所属根目录，用于裁剪出稳定的相对 POSIX 路径写入清单。
        base_dir: Path,
    ) -> AssetArtifact:
        """从磁盘文件读取真实字节大小、计算 SHA-256 并构造不可变的 `AssetArtifact` 记录。"""
        # 先解析符号链接与相对段获得规范绝对路径，避免 `relative_to` 因混合路径报错。
        resolved = file_path.resolve()
        # 计算相对于 `base_dir` 的路径并强制转成 `/` 分隔的 POSIX 字符串。
        rel = resolved.relative_to(base_dir.resolve()).as_posix()
        # 读取字节数与指纹后组装不可变记录返回。
        return cls(
            relative_path=rel,
            size_bytes=resolved.stat().st_size,
            sha256=compute_sha256(resolved),
        )


class AvatarExportManifest(BaseModel):
    """【作用与原理】个人 3D 肖像渲染流水线（`blend/` -> `react/lib_ui` 序列帧舞台）标准导出清单。"""

    # 锁定清单不可变，确保落盘前后数据完全一致。
    model_config = ConfigDict(frozen=True)

    # 本次流水线模式：`placeholder`（内置占位胸像）或 `raw_glb`（真实图生 3D 粗糙模型精修）。
    pipeline_mode: str = Field(
        ..., description="placeholder（内置占位胸像）或 raw_glb（真实图生 3D 模型）"
    )
    # 导出的 `.webp` 序列帧总张数（不可为负数）。
    frame_count: int = Field(..., ge=0, description="导出的 .webp 序列帧数量")
    # 单帧画面分辨率元组 `(宽, 高)`，默认 `720×720` 像素。
    resolution: tuple[int, int] = Field((720, 720), description="输出帧宽高像素")
    # Blender 使用的渲染引擎名称，默认 `"CYCLES"`（配合 Apple Silicon Metal GPU 加速）。
    render_engine: str = Field("CYCLES", description="Blender 渲染引擎（推荐 CYCLES + Metal GPU）")
    # 清单生成的 UTC 标准时间戳（通过 `default_factory` 保证每次实例化动态取当前时间）。
    generated_at: datetime = Field(default_factory=lambda: datetime.now(UTC))
    # 本次导出的全部文件产物记录元组（含全部 `.webp` 帧、可选 `avatar_web.glb` 与 `avatar_studio.blend`）。
    artifacts: tuple[AssetArtifact, ...] = ()
