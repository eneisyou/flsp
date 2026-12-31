# ==============================================================================
# 【文件定位】3D 与强化学习资产导出清单契约（py_lib_common/src/py_lib_common/asset_manifest.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共库 -> 跨模块资产交接契约层。
# - 【作用与原理】
#   定义 `py_model_blend` 产出资产并交给下游消费方（Flutter 3D 序列帧舞台、`py_algo_duckrl`
#   MuJoCo 仿真训练）时的标准不可变 JSON 清单模型，同时提供流式文件 SHA-256 校验函数
#   （与根目录 `OEM.md` 中描述的模型产物 SHA-256 完整性校验实践保持一致）：
#   1. `compute_sha256`：按 64 KiB 分块流式计算文件 64 位小写十六进制 SHA-256 指纹；
#   2. `AssetArtifact`：记录单个导出文件的相对 POSIX 路径、文件字节数与 SHA-256 指纹；
#   3. `AvatarExportManifest`：描述个人 3D 肖像流水线导出的 `.webp` 序列帧与 `.glb` 清单；
#   4. `MicroDuckExportManifest`：描述 MicroDuck 15-DoF 模型导出的 `duck.xml`、`scene.xml`、
#      关节顺序列表与全部产物指纹清单（落地为 `py_algo_duckrl/assets/microduck/manifest.json`）。
# - 【调用链路】
#   * 写入方：`py_model_blend/src/py_model_blend/avatar/pipeline.py`（写出 `AvatarExportManifest`）、
#     `py_model_blend/src/py_model_blend/microduck/pipeline.py`（写出 `MicroDuckExportManifest`）、
#     `py_algo_duckrl/src/py_algo_duckrl/training/export.py`（调用 `compute_sha256` 校验导出权重）；
#   * 验证方：`py_lib_common/vmodel/d_put/test_math3d_and_manifest.py` 与 `py_model_blend/vmodel/d_put/`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），允许 `AssetArtifact.from_file` 在类体尚未定义完成前直接写返回类型 `AssetArtifact`。
from __future__ import annotations

# 引入标准库哈希模块，提供 `hashlib.sha256()` 密码学摘要算法。
import hashlib

# 引入 UTC 时区常量与时间戳类，为清单自动记录标准的 UTC 导出生成时间。
from datetime import UTC, datetime

# 引入跨平台路径对象 `Path`，统一处理文件读取、绝对路径归一化与相对路径计算。
from pathlib import Path

# 引入 Pydantic v2 基类、不可变配置类 `ConfigDict` 与字段约束声明函数 `Field`。
from pydantic import BaseModel, ConfigDict, Field


def compute_sha256(
    # 待计算指纹的目标文件路径；来自 `AssetArtifact.from_file` 或 `py_algo_duckrl/src/py_algo_duckrl/training/export.py`。
    file_path: Path,
) -> str:
    """【作用与原理】按 64 KiB 分块流式计算文件的 64 位小写 SHA-256 校验指纹，避免大体积 3D/模型文件一次性读入内存。"""
    # 创建空的 SHA-256 增量哈希计算器。
    hasher = hashlib.sha256()
    # 以二进制只读模式打开目标文件，使用上下文管理器确保无论是否报错都自动关闭文件句柄。
    with file_path.open("rb") as stream:
        # 使用两参数 `iter(callable, sentinel)` 每次读取 65536 字节（64 KiB），读到 EOF 空字节 `b""` 自动停止。
        for chunk in iter(lambda: stream.read(65536), b""):
            # 将当前读取的字节块增量喂入 SHA-256 状态机。
            hasher.update(chunk)
    # 返回 64 字符的小写十六进制摘要字符串。
    return hasher.hexdigest()


class AssetArtifact(BaseModel):
    """【作用与原理】单个导出产物的相对路径、字节数与 SHA-256 指纹不可变记录。"""

    # 配置 Pydantic 模型为冻结不可变（`frozen=True`）：创建后禁止改写字段，并自动支持哈希与值相等比较。
    model_config = ConfigDict(frozen=True)

    # 相对输出根目录的标准化 POSIX 路径（统一使用 `/` 分隔符，保证 macOS 与 Linux 产出清单一致）。
    relative_path: str
    # 文件实际字节数；通过 `ge=0` 约束禁止出现负数文件大小。
    size_bytes: int = Field(..., ge=0)
    # 64 位小写十六进制 SHA-256 摘要；强制长度精确为 64 个字符以拦截截断或空指纹。
    sha256: str = Field(..., min_length=64, max_length=64)

    # 【注解】@classmethod（Python 内置描述符装饰器）：
    #   1. 实际效果：把方法的首个参数绑定为类对象 `cls`（即 `AssetArtifact` 或其子类）而非实例 `self`，
    #      调用方直接通过 `AssetArtifact.from_file(path, base_dir)` 即可构造新实例；
    #   2. 等效写法：等价于在类外写独立工厂函数 `build_asset_artifact(file_path, base_dir)` 或用
    #      `@staticmethod` 硬编码 `AssetArtifact(...)`（底层等价于 `from_file = classmethod(from_file)`）；
    #   3. 选择原因：用 `cls(...)` 返回实例可在子类继承时自动产出子类对象，同时把“从磁盘文件生成记录”的
    #      辅助构造逻辑清晰归口在 `AssetArtifact` 命名空间下。
    @classmethod
    def from_file(
        # 当前调用的类对象本身（`AssetArtifact` 或其子类），由 Python 解释器通过 `@classmethod` 自动传入。
        cls,
        # 磁盘上已生成的具体导出文件路径，来自 `avatar/pipeline.py`、`microduck/pipeline.py` 或单元测试。
        file_path: Path,
        # 导出产物所属的基准目录路径，用于裁剪出稳定的相对路径写入清单。
        base_dir: Path,
    ) -> AssetArtifact:
        # 先解析符号链接与相对段得到规范绝对路径，避免 `relative_to` 因混合相对/绝对路径报错。
        resolved = file_path.resolve()
        # 计算相对于基准目录的路径并强制转为 `/` 分隔的 POSIX 字符串，确保跨操作系统清单格式统一。
        rel = resolved.relative_to(base_dir.resolve()).as_posix()
        # 读取文件真实字节大小并流式计算 SHA-256，组装不可变的 `AssetArtifact` 实例返回。
        return cls(
            relative_path=rel,
            size_bytes=resolved.stat().st_size,
            sha256=compute_sha256(resolved),
        )


class AvatarExportManifest(BaseModel):
    """【作用与原理】个人 3D 肖像流水线（`py_model_blend` → React `re_lib_ui` 序列帧舞台）的标准导出清单。"""

    # 锁定清单对象为只读不可变，避免写出 JSON 前被意外修改字段。
    model_config = ConfigDict(frozen=True)

    # 本次渲染使用的模型来源模式：`'placeholder'`（内置程序化占位胸像）或 `'raw_glb'`（外部图生 3D 模型）。
    pipeline_mode: str = Field(
        ..., description="placeholder（内置占位胸像）或 raw_glb（真实图生 3D 模型）"
    )
    # 实际导出的 `.webp` 序列帧张数（允许 0 张用于仅导出 `.glb` 或校验模式；`doc/vision.md` 推荐 90~120 张）。
    frame_count: int = Field(
        ..., ge=0, description="导出的 .webp 序列帧数量（vision.md 推荐 90~120 张）"
    )
    # 渲染输出单帧像素宽高 `(width, height)`，默认 `720×720` 方形透明背景图。
    resolution: tuple[int, int] = Field((720, 720), description="输出帧宽高像素")
    # Blender 使用的渲染引擎标识，默认 `"CYCLES"`（在本机 Apple Silicon 上自动启用 Metal GPU 加速）。
    render_engine: str = Field("CYCLES", description="Blender 渲染引擎（推荐 CYCLES + Metal GPU）")
    # 清单生成的 UTC 时间戳；使用 `default_factory` 在每次实例化时动态求值，防止所有实例共用导入时刻的旧时间。
    generated_at: datetime = Field(default_factory=lambda: datetime.now(UTC))
    # 本次导出的全部产物文件清单元组（含 `.webp` 序列帧、`.glb`、`.blend` 等各自的大小与 SHA-256）。
    artifacts: tuple[AssetArtifact, ...] = ()


class MicroDuckExportManifest(BaseModel):
    """【作用与原理】MicroDuck 15-DoF 模型流水线（`py_model_blend` → `py_algo_duckrl`）的交接清单，落盘为 `manifest.json`。"""

    # 锁定清单模型不可变，保证序列化前后内容一致。
    model_config = ConfigDict(frozen=True)

    # 机器人名称标识，直接来自 `MicroDuckSpec.robot_name`（默认 `"microduck_15dof"`）。
    robot_name: str
    # 本次导出模式：`'procedural_placeholder'`（纯参数占位几何）或 `'mesh_rework'`（外部网格二次加工）。
    source_mode: str = Field(
        ..., description="procedural_placeholder（内置占位）或 mesh_rework（外部网格二次加工）"
    )
    # 驱动自由度数量（必须 `>= 1`，MicroDuck 固定为 15）。
    dof_count: int = Field(..., ge=1)
    # 严格有序的驱动关节名称元组，必须与 `MICRODUCK_JOINT_NAMES` 逐项对齐。
    joint_names: tuple[str, ...]
    # 机器人本体 MJCF 文件名，默认 `"duck.xml"`。
    robot_xml: str = "duck.xml"
    # 包含光照、地面与相机的 MuJoCo 仿真场景入口文件名，默认 `"scene.xml"`。
    scene_xml: str = "scene.xml"
    # 清单生成的 UTC 时间戳（每次实例化动态生成）。
    generated_at: datetime = Field(default_factory=lambda: datetime.now(UTC))
    # 本次生成并校验的全部文件产物记录元组（通常包含 `duck.xml`、`scene.xml` 及可选 `meshes/*.stl`）。
    artifacts: tuple[AssetArtifact, ...] = ()
