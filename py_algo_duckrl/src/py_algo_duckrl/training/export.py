# ==============================================================================
# 【文件定位】策略模型跨端导出器：ONNX + 假模型 + ESP32 weights.bin（py_algo_duckrl/.../training/export.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `training` 训练与上云子包 -> OEM 防泄密交付导出层。
# - 【作用与原理】
#   直接对接项目根目录 [OEM.md] 的三阶段交付产物：
#   1. `policy.onnx`（输入 `"obs"` 61 维、输出 `"action"` 15 维，供本机回放及 `esp-ppq → .espdl` 量化）；
#   2. `dummy_policy.onnx`（同拓扑随机权重假模型，供深圳方案商 A 厂做 C/C++ 联调而不泄露核心权重）；
#   3. `weights.bin` + `weights_meta.json`（`DKW1` 小端序二进制 + SHA-256，供 ESP32-S3 MicroPython 原型验证）。
# ==============================================================================

from __future__ import annotations

import copy
import json
import struct
from pathlib import Path
from typing import Any

import numpy as np
from numpy.typing import NDArray
from pydantic import BaseModel, ConfigDict

from py_lib_common import MicroDuckSpec, build_default_microduck_spec, compute_sha256


class ExportedPolicyBundle(BaseModel):
    """【作用与原理】记录单次导出产出的 ONNX、假模型、ESP32 weights.bin 与数值校验误差。"""

    model_config = ConfigDict(frozen=True)

    output_dir: str
    policy_onnx: str
    policy_onnx_sha256: str
    dummy_onnx: str
    weights_bin: str
    weights_bin_sha256: str
    weights_meta_json: str
    max_onnx_diff: float
    max_weights_bin_diff: float


def _require_train_deps() -> tuple[Any, Any, Any]:
    try:
        import onnxruntime as ort  # type: ignore[import-not-found]
        import torch  # type: ignore[import-not-found]
        import torch.nn as nn  # type: ignore[import-not-found]
    except ImportError as exc:
        raise RuntimeError(
            "导出 ONNX 需要安装训练可选依赖，请执行：\n  uv sync --all-packages --extra train"
        ) from exc
    return torch, nn, ort


def _iter_execution_leaves(module: Any) -> list[Any]:
    """【作用与原理】按实际前向执行顺序展开叶子层，绝不使用 `modules()`/`children()` 避免去重陷阱。

    【避坑提醒】
    PyTorch 的 `modules()` 和 `children()` 内部默认都会按对象 `id` 去重（`remove_duplicate=True`）；
    而 `rsl_rl.modules.MLP`（继承自 `nn.Sequential`）为了省内存，会在多个隐藏层间复用同一个 `nn.ELU()` 实例！
    若用 `modules()`/`children()` 遍历，第 2、3 层的 `ELU` 会被静默吞掉，导致 `weights.bin` 推理产生偏差。
    直接遍历 `target._modules.values()` 则忠实保留每一层出现的激活函数。
    """
    target = getattr(module, "mlp", module)
    raw_children = [m for m in target._modules.values() if m is not None]
    if not raw_children:
        return [target]
    leaves: list[Any] = []
    for child in raw_children:
        leaves.extend(_iter_execution_leaves(child))
    return leaves


def extract_linear_layers(
    module: Any,
) -> list[tuple[NDArray[np.float32], NDArray[np.float32], str]]:
    """【作用与原理】从 PyTorch MLP（Sequential 或 rsl_rl `_OnnxMLPModel`）按执行顺序提取 `(W, b, activation)`。"""
    _torch, nn, _ = _require_train_deps()
    layers: list[tuple[NDArray[np.float32], NDArray[np.float32], str]] = []

    flat_leaves = _iter_execution_leaves(module)
    for idx, leaf in enumerate(flat_leaves):
        if isinstance(leaf, nn.Linear):
            weight = leaf.weight.detach().cpu().numpy().astype(np.float32)
            bias = leaf.bias.detach().cpu().numpy().astype(np.float32)
            activation = "linear"
            if idx + 1 < len(flat_leaves):
                nxt = flat_leaves[idx + 1]
                if isinstance(nxt, nn.ELU):
                    activation = "elu"
                elif isinstance(nxt, nn.ReLU):
                    activation = "relu"
                elif isinstance(nxt, nn.Tanh):
                    activation = "tanh"
            layers.append((weight, bias, activation))
    if not layers:
        raise ValueError("未能从策略网络中提取到任何 nn.Linear 层")
    return layers


def write_esp32_weights_bin(
    layers: list[tuple[NDArray[np.float32], NDArray[np.float32], str]],
    weights_path: Path,
    meta_path: Path,
    *,
    spec: MicroDuckSpec | None = None,
) -> tuple[Path, Path]:
    """【作用与原理】将 MLP 权重按 `DKW1` 小端序二进制格式写入 `weights.bin`，供 ESP32-S3 零依赖读取。"""
    robot = spec or build_default_microduck_spec()
    weights_path.parent.mkdir(parents=True, exist_ok=True)

    layer_metas: list[dict[str, Any]] = []
    with weights_path.open("wb") as stream:
        stream.write(b"DKW1")
        stream.write(struct.pack("<I", len(layers)))
        for weight, bias, activation in layers:
            out_dim, in_dim = weight.shape
            stream.write(struct.pack("<II", in_dim, out_dim))
            stream.write(np.ascontiguousarray(weight, dtype="<f4").tobytes())
            stream.write(np.ascontiguousarray(bias, dtype="<f4").tobytes())
            layer_metas.append({"in_dim": in_dim, "out_dim": out_dim, "activation": activation})

    meta = {
        "format": "DKW1",
        "robot_name": robot.robot_name,
        "obs_dim": robot.obs_dim,
        "action_dim": robot.action_dim,
        "control_dt": robot.control_dt,
        "action_scale": robot.action_scale,
        "joint_names": list(robot.joint_names),
        "default_joint_positions": list(robot.default_joint_positions),
        "layers": layer_metas,
        "weights_sha256": compute_sha256(weights_path),
    }
    meta_path.write_text(json.dumps(meta, indent=2, ensure_ascii=False), encoding="utf-8")
    return weights_path, meta_path


def infer_esp32_weights_bin(
    weights_path: Path,
    meta_path: Path,
    obs: NDArray[np.float32],
) -> NDArray[np.float32]:
    """【作用与原理】纯 NumPy 逐字节解析 `weights.bin` 并执行推理（与 ESP32 MicroPython 端逻辑 1:1 等价）。"""
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    x = np.asarray(obs, dtype=np.float32).reshape(-1)
    with weights_path.open("rb") as stream:
        magic = stream.read(4)
        if magic != b"DKW1":
            raise ValueError(f"非法权重文件头：{magic!r}")
        (layer_count,) = struct.unpack("<I", stream.read(4))
        for idx in range(layer_count):
            in_dim, out_dim = struct.unpack("<II", stream.read(8))
            w = np.frombuffer(stream.read(out_dim * in_dim * 4), dtype="<f4").reshape(
                out_dim, in_dim
            )
            b = np.frombuffer(stream.read(out_dim * 4), dtype="<f4")
            x = w @ x + b
            act = meta["layers"][idx]["activation"]
            if act == "elu":
                x = np.where(x > 0.0, x, np.exp(x) - 1.0).astype(np.float32)
            elif act == "relu":
                x = np.maximum(x, 0.0).astype(np.float32)
            elif act == "tanh":
                x = np.tanh(x).astype(np.float32)
    return x


def export_actor_policy(
    actor_module: Any,
    output_dir: Path,
    *,
    spec: MicroDuckSpec | None = None,
) -> ExportedPolicyBundle:
    """【作用与原理】将训练好的 PyTorch Actor 一次性导出为 `policy.onnx`、`dummy_policy.onnx` 与 `weights.bin`，并完成全量数值一致性校验。"""
    torch, nn, ort = _require_train_deps()
    robot = spec or build_default_microduck_spec()
    output_dir.mkdir(parents=True, exist_ok=True)

    actor_cpu = copy.deepcopy(actor_module).to("cpu").eval()
    sample_obs = torch.randn(1, robot.obs_dim, dtype=torch.float32)

    policy_onnx_path = output_dir / "policy.onnx"
    dummy_onnx_path = output_dir / "dummy_policy.onnx"
    weights_bin_path = output_dir / "weights.bin"
    weights_meta_path = output_dir / "weights_meta.json"

    with torch.no_grad():
        torch_out = actor_cpu(sample_obs).numpy()
        torch.onnx.export(
            actor_cpu,
            (sample_obs,),
            str(policy_onnx_path),
            input_names=["obs"],
            output_names=["action"],
            opset_version=18,
            external_data=False,
        )

    dummy_actor = copy.deepcopy(actor_cpu)
    for sub in dummy_actor.modules():
        if isinstance(sub, nn.Linear):
            nn.init.normal_(sub.weight, mean=0.0, std=0.05)
            nn.init.zeros_(sub.bias)
    with torch.no_grad():
        torch.onnx.export(
            dummy_actor,
            (sample_obs,),
            str(dummy_onnx_path),
            input_names=["obs"],
            output_names=["action"],
            opset_version=18,
            external_data=False,
        )

    layers = extract_linear_layers(actor_cpu)
    write_esp32_weights_bin(layers, weights_bin_path, weights_meta_path, spec=robot)

    session = ort.InferenceSession(str(policy_onnx_path), providers=["CPUExecutionProvider"])
    onnx_out = session.run(["action"], {"obs": sample_obs.numpy()})[0]
    max_onnx_diff = float(np.max(np.abs(torch_out - onnx_out)))

    bin_out = infer_esp32_weights_bin(weights_bin_path, weights_meta_path, sample_obs.numpy()[0])
    max_bin_diff = float(np.max(np.abs(torch_out[0] - bin_out)))

    return ExportedPolicyBundle(
        output_dir=str(output_dir),
        policy_onnx=str(policy_onnx_path),
        policy_onnx_sha256=compute_sha256(policy_onnx_path),
        dummy_onnx=str(dummy_onnx_path),
        weights_bin=str(weights_bin_path),
        weights_bin_sha256=compute_sha256(weights_bin_path),
        weights_meta_json=str(weights_meta_path),
        max_onnx_diff=max_onnx_diff,
        max_weights_bin_diff=max_bin_diff,
    )
