# ==============================================================================
# 【文件定位】blend 个人 3D 肖像工坊纯 CPU 单元测试（blend/vmodel/d_put/test_avatar.py）
# ------------------------------------------------------------------------------
# - 所属层级：Python 单元测试层（PUT / `blend/vmodel/d_put/`），完全不依赖 `bpy`。
# - 【作用与原理】
#   覆盖所有可在无 GPU、无 Blender 运行时的 CI 环境中稳定执行的核心纯逻辑：
#   1. 四阶段 3D 叙事相机轨迹（含负值与超界边界钳位）；
#   2. Pillow 批量 PNG -> 透明 WebP 压缩、文件 SHA-256 指纹与 `AvatarExportManifest` 清单；
#   3. `bind_trace_id` 嵌套上下文还原、`configure_logging` 幂等初始化及 `resolve_blend_paths()` 全部覆盖分支。
# - 【调用链路】
#   * 本地与 CI 门禁入口：`blend/vmodel/d_put/pytest/check_coverage.py`（C0 >= 80% / C1 >= 70%）；
#   * 被测源码：`blend/src/blend/avatar/{pipeline,studio}.py`、`blend/src/blend/core/{logging_config,manifest,paths}.py`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入日志常量与 `LogRecord`，用于构造测试日志记录检验 `_TraceIdFilter`。
import logging

# 引入 `Path` 标注 Pytest `tmp_path` 临时目录夹具。
from pathlib import Path

# 引入 Pillow 图像构造函数，在内存中生成极简 RGBA 测试 PNG 帧。
from PIL import Image

# 引入待测的相机轨迹计算与 PNG -> WebP 批量转码函数。
from blend.avatar import compute_narrative_camera_pose, convert_png_frames_to_webp

# 引入待测的清单模型、SHA-256 指纹、链路追踪日志与跨项目路径解析工具。
from blend.core import (
    AssetArtifact,
    AvatarExportManifest,
    bind_trace_id,
    compute_sha256,
    configure_logging,
    get_trace_id,
    resolve_blend_paths,
)


def test_narrative_camera_trajectory_covers_four_stages() -> None:
    """校验四阶段相机轨迹（含 Stage 1、Stage 2、Stage 3 与 Stage 4 全分支及边界钳位）。"""
    # 分别采样负越界、Stage 1 起点、Stage 2 环绕中段、Stage 3 左移过渡、Stage 4 停靠与正越界进度。
    p_neg = compute_narrative_camera_pose(-1.0)
    p0 = compute_narrative_camera_pose(0.0)
    p2 = compute_narrative_camera_pose(0.90)
    p3 = compute_narrative_camera_pose(1.70)
    p4 = compute_narrative_camera_pose(2.50)
    p_over = compute_narrative_camera_pose(5.0)

    # 断言负越界被安全钳位到 0.0。
    assert p_neg.progress == 0.0
    # 断言开场 Stage 1 目标点严格居中（x == 0.0）。
    assert p0.target[0] == 0.0
    # 断言 Stage 2 特写环绕焦距大于开场焦距（实现镜头推进特写效果）。
    assert p2.lens_mm > p0.lens_mm
    # 断言 Stage 3 过渡期间目标点正处于居中(0.0)与左侧停靠(0.34)之间。
    assert 0.0 < p3.target[0] < 0.34
    # 断言 Stage 4 人物稳定停靠在左侧构图位置（目标点右偏 0.34）。
    assert p4.target[0] == 0.34
    # 断言正越界被安全钳位到主轴最大值 3.2。
    assert p_over.progress == 3.2


def test_convert_png_frames_to_webp(
    # Pytest 内置临时沙盒目录夹具，测试结束后由框架自动清理。
    tmp_path: Path,
) -> None:
    """校验 Pillow 批量 PNG → WebP（保留 RGBA 通道）压缩流程与导出清单 SHA-256。"""
    # 在沙盒下准备输入 PNG 目录与目标 WebP 输出目录。
    png_dir = tmp_path / "png"
    webp_dir = tmp_path / "webp"
    png_dir.mkdir()
    # 创建一张 64×64 纯青色不透明测试帧模拟 Blender 透明 PNG 渲染产出。
    Image.new("RGBA", (64, 64), (30, 122, 130, 255)).save(png_dir / "frame_000.png")

    # 执行批量转码并校验输出数量、文件名与非空字节大小。
    outputs = convert_png_frames_to_webp(png_dir, webp_dir, quality=85)
    assert len(outputs) == 1
    assert outputs[0].name == "frame_000.webp"
    assert outputs[0].stat().st_size > 0

    # 从落盘文件生成不可变资产记录，核验 POSIX 相对路径与 SHA-256 一致性。
    artifact = AssetArtifact.from_file(outputs[0], tmp_path)
    assert artifact.relative_path == "webp/frame_000.webp"
    assert artifact.sha256 == compute_sha256(outputs[0])
    # 组装标准 `AvatarExportManifest` 清单并核验导出帧数。
    manifest = AvatarExportManifest(
        pipeline_mode="placeholder",
        frame_count=1,
        artifacts=(artifact,),
    )
    assert manifest.frame_count == 1


def test_logging_trace_id_and_blend_paths(
    # Pytest 内置临时沙盒目录夹具，用于构造虚拟 repo 根目录验证全部路径解析分支。
    tmp_path: Path,
    # Pytest 内置环境变量补丁夹具，测试退出后自动恢复原始环境变量。
    monkeypatch,
) -> None:
    """校验 `bind_trace_id` 嵌套还原、`configure_logging` 幂等性以及 `BlendPaths` 跨项目解析。"""
    # 两次调用 `configure_logging` 必须返回同一个根日志器实例（验证幂等不叠加重复 Handler）。
    logger = configure_logging(logging.INFO)
    assert configure_logging(logging.DEBUG) is logger
    # 未进入任何绑定作用域时默认返回 `"local"`。
    assert get_trace_id() == "local"
    # 验证多层嵌套 `bind_trace_id` 退出内层后精确恢复外层追踪号，退出外层后恢复 `"local"`。
    with bind_trace_id("outer-trace") as outer:
        assert outer == "outer-trace"
        assert get_trace_id() == "outer-trace"
        with bind_trace_id("inner-trace") as inner:
            assert inner == "inner-trace"
            # 构造模拟日志记录，确认挂载在 Handler 上的过滤器准确写入当前 `trace_id`。
            record = logging.LogRecord(
                name="jaxp_blend.test",
                level=logging.INFO,
                pathname=__file__,
                lineno=1,
                msg="hello",
                args=(),
                exc_info=None,
            )
            assert all(f.filter(record) for h in logger.handlers for f in h.filters)
            assert record.trace_id == "inner-trace"  # type: ignore[attr-defined]
        assert get_trace_id() == "outer-trace"
    assert get_trace_id() == "local"

    # 分支 1：自动探测当前真实 `blend/` 项目根，核验跨项目 React 帧目录指向。
    auto_paths = resolve_blend_paths()
    assert auto_paths.blend_root.name == "blend"
    assert auto_paths.web_avatar_frames_dir == (
        auto_paths.repo_root / "react" / "app_zustand" / "public" / "assets" / "frames"
    )
    assert auto_paths.raw_dir == auto_paths.blend_root / "assets" / "raw"
    assert auto_paths.exported_dir == auto_paths.blend_root / "assets" / "exported"

    # 构造虚拟仓库与 `blend/` 目录用于测试环境变量与显式入参覆盖。
    fake_repo = tmp_path / "jaxp"
    fake_blend = fake_repo / "blend"
    fake_blend.mkdir(parents=True)

    # 分支 2：仅设置 `JAXP_REPO_ROOT` 时自动向下定位 `<repo_root>/blend`。
    monkeypatch.setenv("JAXP_REPO_ROOT", str(fake_repo))
    monkeypatch.delenv("JAXP_BLEND_ROOT", raising=False)
    env_paths = resolve_blend_paths()
    assert env_paths.blend_root == fake_blend.resolve()
    assert env_paths.repo_root == fake_repo.resolve()

    # 分支 3：显式传入 `blend_root` 与 `repo_root` 参数时优先级最高。
    explicit_paths = resolve_blend_paths(fake_blend, repo_root=fake_repo)
    assert explicit_paths.blend_root == fake_blend.resolve()

    # 分支 4：同时设置 `JAXP_BLEND_ROOT` 时优先采用 `JAXP_BLEND_ROOT`。
    monkeypatch.setenv("JAXP_BLEND_ROOT", str(fake_blend))
    blend_env_paths = resolve_blend_paths()
    assert blend_env_paths.blend_root == fake_blend.resolve()
