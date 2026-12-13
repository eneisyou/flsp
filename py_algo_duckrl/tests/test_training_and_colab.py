# ==============================================================================
# 【文件定位】训练、导出与 Colab 调度子包测试（py_algo_duckrl/tests/test_training_and_colab.py）
# ------------------------------------------------------------------------------
# - 【作用与原理】
#   * `test_colab_bundle_*`：零 PyTorch 依赖，CI 必跑，校验 Colab 瘦身打包绝对排除 bpy/Java；
#   * `test_rsl_rl_ppo_*`：标记 `@pytest.mark.train`，本机/Colab 验收真实 PPO 训练、三端导出与 50Hz 回放。
# ==============================================================================

from __future__ import annotations

import tarfile
from pathlib import Path

import numpy as np
import pytest

from py_algo_duckrl.sim import ColabGpuPreset, run_onnx_rollout
from py_algo_duckrl.training import (
    ColabLaunchConfig,
    build_colab_commands,
    create_colab_bundle,
    run_ppo_training,
)
from py_lib_common import resolve_workspace_paths


def test_colab_bundle_excludes_blender_and_java_and_builds_valid_commands(tmp_path: Path) -> None:
    """校验 Colab 瘦身打包只含 py_lib_common + py_algo_duckrl（绝对排除 py_model_blend/bpy 与 Java/Flutter）。"""
    archive = create_colab_bundle(tmp_path / "bundle.tar.gz")
    assert archive.is_file()

    with tarfile.open(archive, "r:gz") as tar:
        names = tar.getnames()

    assert "pyproject.toml" in names
    assert ".python-version" in names
    assert any(n.startswith("py_lib_common/") for n in names)
    assert any(n.startswith("py_algo_duckrl/assets/microduck/duck.xml") for n in names)
    assert any(n.endswith("training/colab_runner.py") for n in names)
    assert not any(n.startswith("py_model_blend/") for n in names)
    assert not any(n.startswith("sp_svc_") for n in names)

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


@pytest.mark.train
def test_rsl_rl_ppo_smoke_train_export_and_onnx_rollout(tmp_path: Path) -> None:
    """端到端验收：2 轮 PPO 训练 → 导出 ONNX/假模型/weights.bin → 数值一致性核验 → 轨迹数据采集。"""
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

    assert bundle.max_onnx_diff < 1e-4
    assert bundle.max_weights_bin_diff < 1e-4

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
