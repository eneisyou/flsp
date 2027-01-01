# ==============================================================================
# 【文件定位】3D 姿态数学、链路追踪与资产清单单元测试（robot/lib_common/vmodel/d_put/test_math3d_and_manifest.py）
# ------------------------------------------------------------------------------
# - 所属层级：Python 单元测试层（PUT / `robot/lib_common/vmodel/d_put/`），无重型第三方引擎依赖，
#   在本地 `uv run pytest` 与 `.github/workflows/put.yml` 中无条件执行。
# - 【作用与原理】
#   包含 3 条独立单元测试，覆盖 `robot_common` 除机器人规格书外的全部公共基础设施：
#   1. `test_euler_quaternion_roundtrip_and_gravity_projection`：验证弧度制 XYZ 欧拉角与
#      `(w, x, y, z)` 单位四元数双向互转精度，以及水平直立与向前俯仰 90° 时的机身重力投影方向；
#   2. `test_trace_id_context_restores_cleanly`：验证 `bind_trace_id` 进入 `with` 块绑定新号、
#      退出后自动用 `ContextVar.reset` 恢复外层旧值；
#   3. `test_asset_manifest_and_workspace_paths`：验证 `AssetArtifact.from_file` 的 SHA-256 指纹、
#      `MicroDuckExportManifest` JSON 序列化/反序列化往返以及 `resolve_workspace_paths()` 自动探测根目录。
# - 【调用链路】
#   * 被测模块：`robot/lib_common/src/robot_common/{math3d,logging_config,asset_manifest,paths}.py`；
#   * 触发方：根目录 `pyproject.toml` `[tool.pytest.ini_options].testpaths` 与 `.github/workflows/put.yml`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一全仓 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入 `logging` 与 `pytest` 用于校验日志配置幂等性与非法四元数异常分支。
import logging

# 引入标准库 `math.isclose` 与 `math.pi`，用于浮点容差比较与 90° 弧度值构造。
import math

# 引入 `Path` 类型，用于标注 Pytest 内置 `tmp_path` 临时目录夹具参数。
from pathlib import Path

# 引入 NumPy 测试工具 `np.testing.assert_allclose`，对三维向量执行逐分量浮点容差断言。
import numpy as np
import pytest

# 从 `robot_common` 公共门面（`robot/lib_common/src/robot_common/__init__.py`）导入全部待测函数与模型类，
# 同时顺带验证公共 `__all__` 导出入口完整可用。
from robot_common import (
    AssetArtifact,
    MicroDuckExportManifest,
    bind_trace_id,
    build_default_microduck_spec,
    configure_logging,
    euler_xyz_to_quat_wxyz,
    get_trace_id,
    normalize_quat_wxyz,
    project_gravity_body,
    quat_wxyz_to_euler_xyz,
    resolve_workspace_paths,
)
from robot_common.paths import detect_robot_root


def test_euler_quaternion_roundtrip_and_gravity_projection() -> None:
    """校验欧拉角 ↔ `(w, x, y, z)` 四元数往返精度以及直立/前倾 90° 时的机身重力投影方向。"""
    # 选取一组非零且不对称的弧度制 `(roll, pitch, yaw)` 测试角，防止对称巧合掩盖符号错误。
    roll, pitch, yaw = 0.18, -0.25, 0.42
    # 正向转为单位四元数，再反向解回欧拉角，验证往返误差在 `1e-7` 弧度以内。
    q = euler_xyz_to_quat_wxyz(roll, pitch, yaw)
    r2, p2, y2 = quat_wxyz_to_euler_xyz(q)
    assert math.isclose(roll, r2, abs_tol=1e-7)
    assert math.isclose(pitch, p2, abs_tol=1e-7)
    assert math.isclose(yaw, y2, abs_tol=1e-7)

    # 水平直立（单位四元数 `(1, 0, 0, 0)`）时，机身局部坐标系看到的重力方向必须为 `[0, 0, -1]`。
    upright_g = project_gravity_body((1.0, 0.0, 0.0, 0.0))
    np.testing.assert_allclose(upright_g, [0.0, 0.0, -1.0], atol=1e-9)

    # 机身绕 `+Y` 轴正向俯仰 `+pi/2`（低头 90°）后，机身 `+X` 轴指向世界 `-Z`，故重力投影应落在 `[1, 0, 0]`。
    pitched_q = euler_xyz_to_quat_wxyz(0.0, math.pi / 2.0, 0.0)
    pitched_g = project_gravity_body(pitched_q)
    np.testing.assert_allclose(pitched_g, [1.0, 0.0, 0.0], atol=1e-7)


def test_trace_id_context_restores_cleanly() -> None:
    """校验 `ContextVar` 作用域追踪号的绑定、读取与退出自动还原行为（与 Java 25 `ScopedValue` 对照）。"""
    # 记录进入作用域前的外层默认或既有追踪号。
    outer = get_trace_id()
    # 进入 `with` 块绑定自定义追踪号，验证 `as` 返回值与 `get_trace_id()` 读取结果一致。
    with bind_trace_id("duck-run-01") as current:
        assert current == "duck-run-01"
        assert get_trace_id() == "duck-run-01"
    # 退出 `with` 块后，`finally` 里的 `reset(token)` 必须将上下文恢复为外层原值。
    assert get_trace_id() == outer


def test_asset_manifest_and_workspace_paths(
    # Pytest 内置临时目录夹具（每次测试自动创建独立沙盒目录，测试结束后自动清理），避免污染仓库文件。
    tmp_path: Path,
) -> None:
    """校验 `AssetArtifact` SHA-256 指纹、`MicroDuckExportManifest` JSON 往返序列化及根工作区路径探测。"""
    # 在临时目录中写入一份样例 MJCF 文本文件，模拟模型导出产物。
    sample = tmp_path / "duck.xml"
    sample.write_text("<mujoco model='microduck_15dof'/>", encoding="utf-8")

    # 读取默认 15-DoF 规格，调用 `AssetArtifact.from_file` 生成相对路径、字节数和 64 位 SHA-256 指纹。
    spec = build_default_microduck_spec()
    artifact = AssetArtifact.from_file(sample, tmp_path)
    # 组装交接清单，验证通过 Pydantic 序列化为 JSON 字符串后再反序列化还原全部字段无损。
    manifest = MicroDuckExportManifest(
        robot_name=spec.robot_name,
        source_mode="procedural_placeholder",
        dof_count=spec.action_dim,
        joint_names=spec.joint_names,
        artifacts=(artifact,),
    )
    restored = MicroDuckExportManifest.model_validate_json(manifest.model_dump_json())
    assert restored.dof_count == 15
    assert restored.artifacts[0].relative_path == "duck.xml"
    assert len(restored.artifacts[0].sha256) == 64

    # 验证不传参数调用 `resolve_workspace_paths()` 能正确定位 robot/ 工作区根、Monorepo 根及各派生子目录。
    paths = resolve_workspace_paths()
    assert (paths.robot_root / "pyproject.toml").is_file()
    assert paths.robot_root.name == "robot"
    assert paths.lib_common_dir.name == "lib_common"
    assert paths.model_dir.name == "model"
    assert paths.duckrl_dir.name == "duckrl"
    assert paths.model_raw_dir.name == "raw"
    assert paths.model_exported_dir.name == "exported"
    assert paths.microduck_mjcf_dir.name == "microduck"
    assert paths.duckrl_runs_dir.name == "runs"


def test_normalize_quat_edge_cases_and_logging_and_env_root(
    # Pytest 内置环境变量隔离夹具，测试结束自动恢复 `JAXP_REPO_ROOT`。
    monkeypatch: pytest.MonkeyPatch,
    # Pytest 内置临时沙盒目录夹具，用于构造外部目录与环境变量覆写验证。
    tmp_path: Path,
) -> None:
    """覆盖四元数非法形状/零向量守卫、`configure_logging` 幂等性与追踪过滤器、`detect_repo_root` 多分支。"""
    # 1. 非法四元数形状必须立刻抛出 ValueError，零向量必须安全退回单位四元数。
    with pytest.raises(ValueError, match="长度为 4"):
        normalize_quat_wxyz((1.0, 0.0, 0.0))  # type: ignore[arg-type]
    np.testing.assert_allclose(normalize_quat_wxyz((0.0, 0.0, 0.0, 0.0)), [1.0, 0.0, 0.0, 0.0])

    # 2. `configure_logging` 连续调用两次不得重复叠加 Handler，且过滤器能把 `trace_id` 写入日志记录。
    logger = configure_logging(logging.DEBUG)
    handler_count = len(logger.handlers)
    assert handler_count >= 1
    assert configure_logging(logging.INFO) is logger
    assert len(logger.handlers) == handler_count
    record = logger.makeRecord(logger.name, logging.INFO, __file__, 1, "测试日志", (), None)
    assert logger.handlers[0].filters[0].filter(record) is True
    assert record.trace_id == get_trace_id()  # type: ignore[attr-defined]

    # 3. 覆盖 `detect_robot_root` 从外部目录回溯源码树找到工作区根的分支，以及 Monorepo / Colab 扁平目录双模式。
    external_dir = tmp_path / "outside"
    external_dir.mkdir()
    found_robot, _found_repo = detect_robot_root(start=external_dir)
    assert (found_robot / "pyproject.toml").is_file()
    # 模拟 Monorepo 根（其下包含 robot/pyproject.toml）
    fake_repo = tmp_path / "jaxp"
    fake_robot = fake_repo / "robot"
    fake_robot.mkdir(parents=True)
    (fake_robot / "pyproject.toml").write_text("[tool.uv.workspace]\n", encoding="utf-8")
    monkeypatch.setenv("JAXP_REPO_ROOT", str(fake_repo))
    assert detect_robot_root() == (fake_robot.resolve(), fake_repo.resolve())
    assert resolve_workspace_paths(fake_repo).robot_root == fake_robot.resolve()
    # 模拟 Colab 扁平解压目录（自身即含 [tool.uv.workspace]）
    fake_colab = tmp_path / "jaxp_duckrl"
    fake_colab.mkdir()
    (fake_colab / "pyproject.toml").write_text("[tool.uv.workspace]\n", encoding="utf-8")
    monkeypatch.setenv("JAXP_REPO_ROOT", str(fake_colab))
    assert detect_robot_root() == (fake_colab.resolve(), fake_colab.resolve())
    assert resolve_workspace_paths(fake_colab).robot_root == fake_colab.resolve()
    # 模拟既非 workspace 又无嵌套 robot/ 的普通外部目录兜底
    monkeypatch.setenv("JAXP_REPO_ROOT", str(external_dir))
    assert detect_robot_root() == (external_dir.resolve(), external_dir.resolve())
    assert resolve_workspace_paths(external_dir).robot_root == external_dir.resolve()
