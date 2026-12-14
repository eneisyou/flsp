# ==============================================================================
# 【文件定位】训练、导出与 Colab 调度子包测试（py_algo_duckrl/tests/test_training_and_colab.py）
# ------------------------------------------------------------------------------
# - 所属层级：Python 测试层（同时包含 1 条 CI 必跑的轻量单元测试与 1 条 `@pytest.mark.train`
#   端到端训练验收测试）。
# - 【作用与原理】
#   1. `test_colab_bundle_excludes_blender_and_java_and_builds_valid_commands`（零 PyTorch 依赖，
#      `.github/workflows/put.yaml` 每次必跑）：验证 Colab 瘦身打包精确包含 `py_lib_common/`、
#      `py_algo_duckrl/assets/microduck/duck.xml` 与 `colab_runner.py`，同时彻底排除 `py_model_blend/`
#      与 Java `sp_svc_*` 目录，并验证生成的 `colab new ...` / `colab stop ...` 命令格式正确；
#   2. `test_rsl_rl_ppo_smoke_train_export_and_onnx_rollout`（标有 `@pytest.mark.train`，在安装
#      `[train]` 依赖组后本地或 Colab 执行）：端到端跑通 2 轮 PPO 冒烟、检查点落盘、ONNX/假模型/
#      `weights.bin` 三合一导出、两路最大数值误差 `< 1e-4` 门禁，以及 25 步 ONNX 50 Hz 回放与
#      `.npz` 数据集维度 `(25, 61)` / `(25, 15)` 验收。
# - 【调用链路】
#   * 被测模块：`py_algo_duckrl/src/py_algo_duckrl/training/{colab_launcher,ppo,export}.py` 与
#     `py_algo_duckrl/src/py_algo_duckrl/sim/play.py`；
#   * 标记注册源：根目录 `pyproject.toml` `[tool.pytest.ini_options].markers`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入 `tarfile` 检查生成的 Colab 上传压缩包内部精确文件清单。
import tarfile

# 引入 `Path` 类型标注 Pytest `tmp_path` 临时目录夹具。
from pathlib import Path

# 引入 NumPy 读取回放生成的 `.npz` 数据集验证数组维度。
import numpy as np

# 引入 Pytest 框架，用于挂接 `@pytest.mark.train` 自定义测试环境标记。
import pytest

# 导入算力预设枚举、ONNX 回放入口、Colab 打包/命令生成与 PPO 训练总入口。
from py_algo_duckrl.sim import ColabGpuPreset, run_onnx_rollout
from py_algo_duckrl.training import (
    ColabLaunchConfig,
    build_colab_commands,
    create_colab_bundle,
    run_ppo_training,
)
from py_lib_common import resolve_workspace_paths


def test_colab_bundle_excludes_blender_and_java_and_builds_valid_commands(
    # Pytest 内置临时沙盒目录夹具，用于存放本次测试产出的 `.tar.gz` 压缩包，测试结束自动清理。
    tmp_path: Path,
) -> None:
    """校验 Colab 瘦身打包只含 `py_lib_common` + `py_algo_duckrl`（彻底排除 `py_model_blend` 与 Java 模块）且命令序列合法。"""
    # 生成瘦身上传归档并读出内部全部成员相对路径列表。
    archive = create_colab_bundle(tmp_path / "bundle.tar.gz")
    assert archive.is_file()

    with tarfile.open(archive, "r:gz") as tar:
        names = tar.getnames()

    # 校验必须包含的精简根配置、Python 版本锁、公共库、MicroDuck MJCF 资产与远端执行脚本。
    assert "pyproject.toml" in names
    assert ".python-version" in names
    assert any(n.startswith("py_lib_common/") for n in names)
    assert any(n.startswith("py_algo_duckrl/assets/microduck/duck.xml") for n in names)
    assert any(n.endswith("training/colab_runner.py") for n in names)
    # 校验绝对不能混入不需要的 Blender 资产包或 Java 后端模块，保证上传包体积轻量且无 `bpy` 依赖冲突。
    assert not any(n.startswith("py_model_blend/") for n in names)
    assert not any(n.startswith("sp_svc_") for n in names)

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


# 【注解】@pytest.mark.train（由根目录 `pyproject.toml` 注册的自定义 Pytest 标记装饰器）：
#   1. 实际效果：为当前端到端测试打上 `train` 标签，使 `.github/workflows/put.yaml` 执行
#      `uv run pytest -m "not bpy and not train and not gpu"` 时将其跳过（轻量 CI 未安装 `torch`/`rsl-rl-lib`），
#      而在本地安装 `[train]` 组后可通过 `uv run pytest -m train` 单独跑通完整训练+导出+回放验收；
#   2. 等效写法：`@pytest.mark.skipif(not importlib.util.find_spec("torch"), reason=...)` 运行期动态跳过；
#   3. 选择原因：集中由根 `pyproject.toml` 声明环境标签，CI 命令意图一目了然且杜绝缺包静默假绿。
@pytest.mark.train
def test_rsl_rl_ppo_smoke_train_export_and_onnx_rollout(
    # Pytest 内置临时沙盒目录夹具，用于隔离本次 2 轮训练检查点、导出产物与 `.npz` 回放数据集。
    tmp_path: Path,
) -> None:
    """端到端验收：2 轮 PPO 训练 → 导出 ONNX/假模型/`weights.bin` → `< 1e-4` 数值一致性核验 → 25 步 ONNX 回放与数据采集。"""
    # 在 CPU 上执行极速 2 轮 PPO 冒烟并验证检查点与全部四份导出文件均成功落盘。
    result = run_ppo_training(
        preset=ColabGpuPreset.LOCAL_SMOKE,
        output_dir=tmp_path / "run",
        max_iterations=2,
        num_envs=4,
        device="cpu",
    )
    bundle = result.exported_bundle
    assert Path(result.checkpoint_path).is_file()
    assert Path(bundle.policy_onnx).is_file()
    assert Path(bundle.dummy_onnx).is_file()
    assert Path(bundle.weights_bin).is_file()
    assert Path(bundle.weights_meta_json).is_file()

    # 硬数值精度门禁：ONNX Runtime 与纯 NumPy `DKW1` 推理相对 PyTorch 基准的最大绝对误差均必须小于 `1e-4`。
    assert bundle.max_onnx_diff < 1e-4
    assert bundle.max_weights_bin_diff < 1e-4

    # 加载刚导出的 `policy.onnx` 在原生 MuJoCo 中跑 25 步 50 Hz 闭环回放并验证采集的 `.npz` 数组形状。
    scene_xml = resolve_workspace_paths().microduck_mjcf_dir / "scene.xml"
    dataset_path = tmp_path / "rollout.npz"
    summary = run_onnx_rollout(
        scene_xml_path=scene_xml,
        policy_onnx_path=Path(bundle.policy_onnx),
        steps=25,
        save_dataset_path=dataset_path,
        launch_viewer=False,
    )
    assert summary.steps == 25
    assert dataset_path.is_file()
    data = np.load(dataset_path)
    assert data["obs"].shape == (25, 61)
    assert data["actions"].shape == (25, 15)
