# ==============================================================================
# 【文件定位】Colab 远端打包与调度器纯 CPU 单元测试（py_algo_duckrl/vmodel/d_put/test_colab_launcher.py）
# ------------------------------------------------------------------------------
# - 所属层级：Python 测试层 -> V 字模型第 4 阶段（PUT 单元测试，零 PyTorch / 零 GPU 依赖）。
# - 【作用与原理】
#   由原旧目录 `py_algo_duckrl/tests` 拆分出来的轻量单元测试部分，
#   专门在 `.github/workflows/put.yml` 每次必跑：
#   1. 校验 `create_colab_bundle` 生成的精简上传包只含 `py_lib_common/`、`py_algo_duckrl/`
#      （含 `duck.xml` 与 `colab_runner.py`）以及精简 `pyproject.toml` / `.python-version`；
#   2. 严格断言打包结果彻底排除了 `py_model_blend/`、Java `sp_svc_*` 模块以及 V 字模型
#      非运行目录（`doc/`、`rdd/`、`bdd/`、`ddd/`、`put/`、`sit/`、`uat/`）；
#   3. 校验 `build_colab_commands` 首条命令申请指定 GPU，末条命令自动执行 `colab stop` 防扣费。
# - 【调用链路】
#   * 被测模块：`py_algo_duckrl/src/py_algo_duckrl/training/colab_launcher.py`；
#   * 拆出的端到端训练集成测试：`py_algo_duckrl/vmodel/e_sit/test_training_ppo.py`（带 `@pytest.mark.train`）。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入 `tarfile` 检查生成的 Colab 上传压缩包内部精确文件清单。
import tarfile

# 引入 `Path` 类型标注 Pytest `tmp_path` 临时目录夹具。
from pathlib import Path

# 引入 `pytest` 用于断言未找到 `colab` CLI 时的明确报错分支。
import pytest

# 导入算力预设枚举与 Colab 打包/命令生成/调度入口。
from py_algo_duckrl.sim import ColabGpuPreset
from py_algo_duckrl.training import (
    ColabLaunchConfig,
    build_colab_commands,
    create_colab_bundle,
    launch_colab_training,
    resolve_colab_binary,
)


def test_colab_bundle_excludes_blender_java_and_vmodel_dirs_and_builds_valid_commands(
    # Pytest 内置临时沙盒目录夹具，用于存放本次测试产出的 `.tar.gz` 压缩包，测试结束自动清理。
    tmp_path: Path,
) -> None:
    """校验 Colab 瘦身打包只含精简运行源码与 MJCF 资产（排除 Blender、Java 及各模块文档/测试目录），且命令序列合法。"""
    # 生成瘦身上传归档并读出内部全部成员相对路径列表。
    archive = create_colab_bundle(tmp_path / "bundle.tar.gz")
    assert archive.is_file()

    with tarfile.open(archive, "r:gz") as tar:
        names = tar.getnames()

    # 校验必须包含精简根配置、Python 版本锁、公共库、MicroDuck MJCF 资产与远端执行脚本。
    assert "pyproject.toml" in names
    assert ".python-version" in names
    assert any(n.startswith("py_lib_common/") for n in names)
    assert any(n.startswith("py_algo_duckrl/assets/microduck/duck.xml") for n in names)
    assert any(n.endswith("training/colab_runner.py") for n in names)

    # 校验绝对不能混入无关的 Blender 资产包或 Java 后端模块，确保上传包轻量且无 `bpy` 依赖冲突。
    assert not any(n.startswith("py_model_blend/") for n in names)
    assert not any(n.startswith("sp_svc_") for n in names)

    # 校验 V 字模型非运行目录（模块 doc/ 与整个 vmodel/ 六阶段目录）均已从上传包中剔除，避免浪费 Colab 上传流量。
    excluded_vmodel_segments = {"doc", "vmodel"}
    for name in names:
        parts = set(name.split("/"))
        assert not (parts & excluded_vmodel_segments), f"Colab 上传包误包含了非运行目录文件：{name}"

    # 校验 `build_colab_commands` 首条命令为申请 L4 GPU 会话，末条命令为自动 `colab stop` 防扣费。
    cfg = ColabLaunchConfig(session_name="duck-l4", gpu="L4", preset=ColabGpuPreset.COLAB_L4)
    cmds = build_colab_commands(
        cfg,
        colab_bin="colab",
        bundle_path=archive,
        runner_script=tmp_path / "colab_runner.py",
        local_artifact_archive=tmp_path / "out.tar.gz",
    )
    assert cmds[0] == ["colab", "new", "-s", "duck-l4", "--gpu", "L4"]
    assert cmds[-1] == ["colab", "stop", "-s", "duck-l4"]


def test_colab_binary_resolution_max_iterations_and_dry_run_launch(
    # Pytest 内置环境变量与函数打桩夹具，隔离本机真实的 `~/.local/bin/colab` 与 `PATH`。
    monkeypatch: pytest.MonkeyPatch,
    # Pytest 内置临时沙盒目录夹具，用于构造模拟 `colab` 可执行文件。
    tmp_path: Path,
) -> None:
    """覆盖 `resolve_colab_binary` 三条查找分支、`max_iterations` / `keep_session` 参数与 `dry_run` 调度入口。"""
    # 1. `shutil.which` 命中分支。
    monkeypatch.setattr("shutil.which", lambda _name: "/usr/local/bin/colab")
    assert resolve_colab_binary() == "/usr/local/bin/colab"

    # 2. `which` 未命中但 `~/.local/bin/colab` 存在的回退分支。
    monkeypatch.setattr("shutil.which", lambda _name: None)
    monkeypatch.setattr(Path, "home", classmethod(lambda _cls: tmp_path))
    fake_bin = tmp_path / ".local" / "bin" / "colab"
    fake_bin.parent.mkdir(parents=True)
    fake_bin.write_text("#!/bin/sh\n", encoding="utf-8")
    assert resolve_colab_binary() == str(fake_bin)

    # 3. 两处均未找到时抛出带安装指令的 FileNotFoundError。
    fake_bin.unlink()
    with pytest.raises(FileNotFoundError, match="google-colab-cli"):
        resolve_colab_binary()

    # 4. 校验 `max_iterations` 透传与 `keep_session=True` 不追加 `colab stop` 命令。
    cfg = ColabLaunchConfig(
        session_name="duck-keep",
        gpu="T4",
        preset=ColabGpuPreset.COLAB_T4,
        max_iterations=5,
        keep_session=True,
        dry_run=True,
    )
    cmds = build_colab_commands(
        cfg,
        colab_bin="colab",
        bundle_path=tmp_path / "b.tar.gz",
        runner_script=tmp_path / "r.py",
        local_artifact_archive=tmp_path / "o.tar.gz",
    )
    assert any("DUCKRL_MAX_ITERATIONS=5" in arg for arg in cmds[2])
    assert cmds[-1][1] == "download"

    # 5. 执行 `launch_colab_training(dry_run=True)` 验证仅生成本地计划而不触发真实云端申请。
    planned = launch_colab_training(ColabLaunchConfig(session_name="duck-dry", dry_run=True))
    assert planned[0][:2] == ["colab", "new"]
    assert planned[-1][:2] == ["colab", "stop"]
