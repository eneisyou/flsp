# ==============================================================================
# 【文件定位】3D 与强化学习资产导出清单契约（py_lib_common/src/py_lib_common/asset_manifest.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共库 -> 跨模块交接契约层。
# - 【作用与原理】
#   定义 `py_model_blend` 导出产物交给下游消费方（Flutter 3D 舞台 / `py_algo_duckrl` MuJoCo 训练）
#   的标准 JSON 清单结构，并附带文件 SHA-256 指纹校验工具（呼应 `OEM.md` 里的 SHA-256 完整性校验实践）。
# - 【调用链路】
#   * 写入方：`py_model_blend` 导出 `.webp` 序列帧、`.glb`、或 `duck.xml`/`scene.xml` 后写入 `manifest.json`；
#   * 读取方：`py_algo_duckrl` 与自动化测试读取 `manifest.json` 校验 15-DoF 关节列表和文件完整性。
# ==============================================================================

from __future__ import annotations

import hashlib
from datetime import UTC, datetime
from pathlib import Path

from pydantic import BaseModel, ConfigDict, Field


def compute_sha256(file_path: Path) -> str:
    """【作用与原理】流式计算文件的 64 位小写 SHA-256 校验指纹，支持大体积模型文件不爆内存。"""
    hasher = hashlib.sha256()
    with file_path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(65536), b""):
            hasher.update(chunk)
    return hasher.hexdigest()


class AssetArtifact(BaseModel):
    """【作用与原理】单个导出产物的相对路径、字节数与 SHA-256 指纹记录。"""

    model_config = ConfigDict(frozen=True)

    relative_path: str
    size_bytes: int = Field(..., ge=0)
    sha256: str = Field(..., min_length=64, max_length=64)

    @classmethod
    def from_file(cls, file_path: Path, base_dir: Path) -> AssetArtifact:
        resolved = file_path.resolve()
        rel = resolved.relative_to(base_dir.resolve()).as_posix()
        return cls(
            relative_path=rel,
            size_bytes=resolved.stat().st_size,
            sha256=compute_sha256(resolved),
        )


class AvatarExportManifest(BaseModel):
    """【作用与原理】个人 3D 肖像流水线（`py_model_blend` → Flutter `fl_pkg_widget`）的导出清单。"""

    model_config = ConfigDict(frozen=True)

    pipeline_mode: str = Field(
        ..., description="placeholder（内置占位胸像）或 raw_glb（真实图生 3D 模型）"
    )
    frame_count: int = Field(
        ..., ge=0, description="导出的 .webp 序列帧数量（vision.md 推荐 90~120 张）"
    )
    resolution: tuple[int, int] = Field((720, 720), description="输出帧宽高像素")
    render_engine: str = Field("CYCLES", description="Blender 渲染引擎（推荐 CYCLES + Metal GPU）")
    generated_at: datetime = Field(default_factory=lambda: datetime.now(UTC))
    artifacts: tuple[AssetArtifact, ...] = ()


class MicroDuckExportManifest(BaseModel):
    """【作用与原理】MicroDuck 15-DoF 模型流水线（`py_model_blend` → `py_algo_duckrl`）的交接清单。"""

    model_config = ConfigDict(frozen=True)

    robot_name: str
    source_mode: str = Field(
        ..., description="procedural_placeholder（内置占位）或 mesh_rework（外部网格二次加工）"
    )
    dof_count: int = Field(..., ge=1)
    joint_names: tuple[str, ...]
    robot_xml: str = "duck.xml"
    scene_xml: str = "scene.xml"
    generated_at: datetime = Field(default_factory=lambda: datetime.now(UTC))
    artifacts: tuple[AssetArtifact, ...] = ()
