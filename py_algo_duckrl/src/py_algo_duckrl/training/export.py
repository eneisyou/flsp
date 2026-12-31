# ==============================================================================
# 【文件定位】策略模型跨端导出器：ONNX + 假模型 + ESP32 weights.bin（py_algo_duckrl/src/py_algo_duckrl/training/export.py）
# ------------------------------------------------------------------------------
# - 所属层级：强化学习与仿真工坊 -> `training` 训练与上云子包 -> 多端部署与 OEM 防泄密交付导出层。
# - 【作用与原理】
#   直接承接仓库根目录 `OEM.md` 定义的三阶段交付需求，将训练完成的 PyTorch 确定性 Actor
#   一次性导出为三套格式并执行数值一致性对拍校验：
#   1. `policy.onnx`（opset 18，单文件无外部数据分片；输入 `"obs"` 61 维、输出 `"action"` 15 维）：
#      供本机 `sim/play.py` 50 Hz 回放以及后续 `esp-ppq → .espdl` 量化编译；
#   2. `dummy_policy.onnx`（与真模型拓扑/输入输出完全一致，但权重重新随机初始化为 `N(0, 0.05)`、
#      偏置置零）：供外部方案商做 C/C++ 推理联调而不泄露真实训练权重；
#   3. `weights.bin` + `weights_meta.json`（自定义 `DKW1` 小端序二进制格式 + 64 位 SHA-256）：
#      供 ESP32-S3 MicroPython 端零依赖直接逐层矩阵乘推理，并用 `infer_esp32_weights_bin` 在导出时
#      现场与 PyTorch 前向输出做误差比对（验收门禁 `< 1e-4`）。
# - 【调用链路】
#   * 上游调用方：`py_algo_duckrl/src/py_algo_duckrl/training/ppo.py`（训练收尾时调用 `export_actor_policy`）；
#   * 依赖模块：`py_lib_common/src/py_lib_common/{microduck_spec,asset_manifest}.py`；
#   * 下游消费方：`py_algo_duckrl/src/py_algo_duckrl/sim/play.py` 与 `py_algo_duckrl/vmodel/d_put/test_colab_launcher.py` / `vmodel/e_sit/test_training_ppo.py`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型语法。
from __future__ import annotations

# 引入深拷贝工具：用于无副作用地克隆 CPU 评估态模型，以及基于真模型克隆并覆写随机权重制作假模型。
import copy

# 引入标准 JSON 序列化库，写出人类可读的 `weights_meta.json` 元数据伴生文件。
import json

# 引入二进制结构打包库 `struct`，按小端序无符号 32 位整数（`<I` / `<II`）读写 `DKW1` 头部与层维度。
import struct

# 引入跨平台路径对象 `Path`。
from pathlib import Path

# 引入 `Any` 标注按需延迟导入的 `torch` / `nn` / `onnxruntime` 动态对象。
from typing import Any

# 引入 NumPy 与泛型数组类型标注，用于权重字节序列化、纯 NumPy 推理对拍与误差计算。
import numpy as np
from numpy.typing import NDArray

# 引入 Pydantic v2 不可变模型基类与配置字典。
from pydantic import BaseModel, ConfigDict

# 引入 15-DoF 规格模型、默认规格工厂与流式 SHA-256 计算函数（定义于 `py_lib_common/src/py_lib_common/`）。
from py_lib_common import MicroDuckSpec, build_default_microduck_spec, compute_sha256


class ExportedPolicyBundle(BaseModel):
    """【作用与原理】记录单次三合一导出产出的文件路径、SHA-256 指纹以及与 PyTorch 基准输出的最大绝对误差。"""

    # 锁定导出摘要对象不可变，供 `TrainingResult` 嵌套返回与自动化测试断言。
    model_config = ConfigDict(frozen=True)

    # 本次导出文件所在目录路径字符串（通常为 `<run_dir>/exported`）。
    output_dir: str
    # 真实策略 ONNX 模型文件路径。
    policy_onnx: str
    # `policy.onnx` 的 64 位小写 SHA-256 校验指纹。
    policy_onnx_sha256: str
    # 同拓扑随机权重假模型 `dummy_policy.onnx` 路径（供外部联调防泄密）。
    dummy_onnx: str
    # ESP32 `DKW1` 小端序二进制权重文件 `weights.bin` 路径。
    weights_bin: str
    # `weights.bin` 的 64 位小写 SHA-256 校验指纹。
    weights_bin_sha256: str
    # 与 `weights.bin` 配套的维度、激活函数与 15 关节顺序描述文件 `weights_meta.json` 路径。
    weights_meta_json: str
    # ONNX Runtime 输出与 PyTorch 原生前向输出之间的最大逐元素绝对误差。
    max_onnx_diff: float
    # 纯 NumPy 解析 `weights.bin` 输出与 PyTorch 原生前向输出之间的最大逐元素绝对误差。
    max_weights_bin_diff: float


def _require_train_deps() -> tuple[Any, Any, Any]:
    """按需延迟导入 `torch`、`torch.nn` 与 `onnxruntime`；未安装 `[train]` 依赖组时抛出带安装指令的中文提示。"""
    try:
        import onnxruntime as ort  # type: ignore[import-not-found]
        import torch  # type: ignore[import-not-found]
        import torch.nn as nn  # type: ignore[import-not-found]
    except ImportError as exc:
        raise RuntimeError(
            "导出 ONNX 需要安装训练可选依赖，请执行：\n  uv sync --all-packages --extra train"
        ) from exc
    return torch, nn, ort


def _iter_execution_leaves(
    # 待展开的 PyTorch 策略模块（如 `nn.Sequential` 或 `rsl_rl` 返回的 `_OnnxMLPModel`）。
    module: Any,
) -> list[Any]:
    """【作用与原理】按真实前向执行顺序递归展开全部叶子子层，严格绕开 `modules()`/`children()` 的对象去重陷阱。

    【避坑提醒】
    PyTorch 的 `modules()` 与 `children()` 默认开启对象 `id` 去重（`remove_duplicate=True`）；
    而 `rsl_rl.modules.MLP` 为省内存会在多个隐藏层之间复用同一个 `nn.ELU()` 激活实例。
    如果用 `modules()`/`children()` 遍历，第 2、3 层之后的 `ELU` 会被静默跳过，导致导出 `weights.bin`
    漏掉激活函数并产生严重推理偏差。直接读取有序字典 `target._modules.values()` 可完整保留每一层激活。
    """
    # 若外层包装对象带有 `.mlp` 属性（如 `rsl_rl` 的 `_OnnxMLPModel`），先解包到内部 `MLP` 序列。
    target = getattr(module, "mlp", module)
    # 直接遍历内部有序注册表 `_modules.values()`（不去重，严格按注册与执行顺序返回子模块）。
    raw_children = [m for m in target._modules.values() if m is not None]
    # 无子模块时即为叶子层（例如 `nn.Linear` 或 `nn.ELU`），直接以单元素列表返回。
    if not raw_children:
        return [target]
    leaves: list[Any] = []
    for child in raw_children:
        leaves.extend(_iter_execution_leaves(child))
    return leaves


def extract_linear_layers(
    # 已切换至 CPU 评估态的 PyTorch Actor 模型对象，来自 `export_actor_policy`。
    module: Any,
) -> list[tuple[NDArray[np.float32], NDArray[np.float32], str]]:
    """【作用与原理】按实际前向执行顺序提取全部线性层的 `(weight, bias, activation_name)` 三元组列表。"""
    _torch, nn, _ = _require_train_deps()
    layers: list[tuple[NDArray[np.float32], NDArray[np.float32], str]] = []

    flat_leaves = _iter_execution_leaves(module)
    for idx, leaf in enumerate(flat_leaves):
        if isinstance(leaf, nn.Linear):
            # 将权重矩阵（形状 `(out_dim, in_dim)`）与偏置向量（形状 `(out_dim,)`）转为连续 `float32` 数组。
            weight = leaf.weight.detach().cpu().numpy().astype(np.float32)
            bias = leaf.bias.detach().cpu().numpy().astype(np.float32)
            # 默认无激活（最后一层动作输出头为 `"linear"`）；若紧随其后是常见非线性层则记录其名称。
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
    # 由 `extract_linear_layers` 提取的 `(W, b, activation)` 列表，来自 `export_actor_policy`。
    layers: list[tuple[NDArray[np.float32], NDArray[np.float32], str]],
    # 二进制权重输出路径（如 `<exported>/weights.bin`）。
    weights_path: Path,
    # 伴生 JSON 元数据输出路径（如 `<exported>/weights_meta.json`）。
    meta_path: Path,
    *,
    # 可选机器人规格对象；留空时取 `build_default_microduck_spec()` 写入 15 关节顺序与缩放系数。
    spec: MicroDuckSpec | None = None,
) -> tuple[Path, Path]:
    """【作用与原理】按自定义 `DKW1` 小端序二进制协议写出 `weights.bin` 及伴生 `weights_meta.json`。

    【二进制布局（全部采用小端序 `<`，可直接由 ESP32-S3 Xtensa/RISC-V CPU 零转换读取）】
    - 文件头 8 字节：`b"DKW1"`（4 字节魔数） + `<I`（4 字节无符号整数 `layer_count`）；
    - 每层数据：`<II`（8 字节 `in_dim, out_dim`） + `out_dim * in_dim * 4` 字节行主序 `<f4` 权重
      + `out_dim * 4` 字节 `<f4` 偏置。
    """
    robot = spec or build_default_microduck_spec()
    weights_path.parent.mkdir(parents=True, exist_ok=True)

    layer_metas: list[dict[str, Any]] = []
    with weights_path.open("wb") as stream:
        # 写入 4 字节协议魔数与 4 字节层总数。
        stream.write(b"DKW1")
        stream.write(struct.pack("<I", len(layers)))
        for weight, bias, activation in layers:
            # PyTorch `nn.Linear.weight` 形状固定为 `(out_dim, in_dim)`。
            out_dim, in_dim = weight.shape
            stream.write(struct.pack("<II", in_dim, out_dim))
            # 强制转为 C 连续小端序 32 位浮点字节流写出，杜绝视图步长或平台字节序不一致。
            stream.write(np.ascontiguousarray(weight, dtype="<f4").tobytes())
            stream.write(np.ascontiguousarray(bias, dtype="<f4").tobytes())
            layer_metas.append({"in_dim": in_dim, "out_dim": out_dim, "activation": activation})

    # 将 15-DoF 关节名、默认站姿、控制周期、各层激活函数与 `weights.bin` SHA-256 一起落盘，防止固件读错模型。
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
    # 待验证的 `DKW1` 格式二进制权重文件路径（`weights.bin`）。
    weights_path: Path,
    # 配套的层激活函数元数据文件路径（`weights_meta.json`）。
    meta_path: Path,
    # 单帧 61 维观测向量（任意一维或 `(1, 61)` 浮点数组），来自 `export_actor_policy` 数值对拍。
    obs: NDArray[np.float32],
) -> NDArray[np.float32]:
    """【作用与原理】纯 NumPy 逐字节解析 `weights.bin` 并执行前向推理（与 ESP32 MicroPython 固件推理逻辑 1:1 等价）。"""
    # 读取各层激活函数配置，并将输入观测拉平为一维单精度向量。
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    x = np.asarray(obs, dtype=np.float32).reshape(-1)
    with weights_path.open("rb") as stream:
        # 校验 4 字节魔数防止读取损坏或版本不兼容文件。
        magic = stream.read(4)
        if magic != b"DKW1":
            raise ValueError(f"非法权重文件头：{magic!r}")
        # 解包层数后逐层读取维度、权重矩阵、偏置并做仿射变换 `W @ x + b` 与非线性激活。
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
                # 标准 ELU（`alpha = 1.0`）：正区间恒等，负区间 `exp(x) - 1`。
                x = np.where(x > 0.0, x, np.exp(x) - 1.0).astype(np.float32)
            elif act == "relu":
                x = np.maximum(x, 0.0).astype(np.float32)
            elif act == "tanh":
                x = np.tanh(x).astype(np.float32)
    return x


def export_actor_policy(
    # 待导出的确定性 PyTorch Actor 模块（由 `ppo.py` 通过 `runner.alg.get_policy().as_onnx()` 剥离高斯采样头得到）。
    actor_module: Any,
    # 目标导出目录（如 `<run_dir>/exported`），不存在时自动创建。
    output_dir: Path,
    *,
    # 可选机器人规格对象；留空时使用 `build_default_microduck_spec()`。
    spec: MicroDuckSpec | None = None,
) -> ExportedPolicyBundle:
    """【作用与原理】一次性导出 `policy.onnx`、`dummy_policy.onnx` 与 `weights.bin`，并用随机观测现场验证全端数值一致性。"""
    torch, nn, ort = _require_train_deps()
    robot = spec or build_default_microduck_spec()
    output_dir.mkdir(parents=True, exist_ok=True)

    # 深拷贝一份模型到 CPU 并切至 `.eval()` 推理模式，防止影响仍在 GPU 上的原训练对象。
    actor_cpu = copy.deepcopy(actor_module).to("cpu").eval()
    # 构造形状为 `(1, 61)` 的标准正态随机样例观测，同时作为 ONNX 追踪输入与三端数值对拍基准输入。
    sample_obs = torch.randn(1, robot.obs_dim, dtype=torch.float32)

    policy_onnx_path = output_dir / "policy.onnx"
    dummy_onnx_path = output_dir / "dummy_policy.onnx"
    weights_bin_path = output_dir / "weights.bin"
    weights_meta_path = output_dir / "weights_meta.json"

    # 步骤 1：在 `torch.no_grad()` 下计算 PyTorch 基准输出，并导出单文件自包含 `policy.onnx`（`external_data=False` 避免外挂 `.data` 文件）。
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

    # 步骤 2：深拷贝同结构模型并用小方差正态随机权重和零偏置覆写全部线性层，导出供外包联调防泄密的 `dummy_policy.onnx`。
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

    # 步骤 3：提取顺序线性层与激活函数并写出 ESP32 `DKW1` 二进制权重与元数据。
    layers = extract_linear_layers(actor_cpu)
    write_esp32_weights_bin(layers, weights_bin_path, weights_meta_path, spec=robot)

    # 步骤 4：用同一份 `sample_obs` 分别运行 ONNX Runtime 与纯 NumPy `weights.bin` 推理，量化两路最大绝对误差。
    session = ort.InferenceSession(str(policy_onnx_path), providers=["CPUExecutionProvider"])
    onnx_out = session.run(["action"], {"obs": sample_obs.numpy()})[0]
    max_onnx_diff = float(np.max(np.abs(torch_out - onnx_out)))

    bin_out = infer_esp32_weights_bin(weights_bin_path, weights_meta_path, sample_obs.numpy()[0])
    max_bin_diff = float(np.max(np.abs(torch_out[0] - bin_out)))

    # 返回完整产物路径、SHA-256 指纹与两项误差指标供上游与测试门禁验收。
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
