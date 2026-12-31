# ==============================================================================
# 【文件定位】3D 坐标与姿态数学工具模块（py_lib_common/src/py_lib_common/math3d.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共库 -> 几何与姿态变换层。
# - 【作用与原理】
#   统一锁定 **MuJoCo 与 Blender 共用的右手 Z-Up 坐标系与 `(w, x, y, z)` 四元数顺序**：
#   1. 坐标系约定：`+X` 朝前、`+Y` 朝左、`+Z` 朝上（Blender 与 MuJoCo 均采用右手 Z-Up，天然对齐）；
#   2. 四元数顺序：标量分量 `w` 在前、虚部向量 `(x, y, z)` 在后，与 MuJoCo `data.qpos[3:7]`
#      和 Blender `mathutils.Quaternion` 完全一致；
#   3. 提供四元数单位化、四元数 ↔ `3×3` 旋转矩阵、四元数 ↔ 弧度制 XYZ 欧拉角，以及双足强化学习
#      策略最关键的机身局部系重力投影 `project_gravity_body`。
# - 【调用链路】
#   * 仿真观测调用方：`py_algo_duckrl/src/py_algo_duckrl/sim/vec_env.py` 与
#     `py_algo_duckrl/src/py_algo_duckrl/sim/play.py` 调用 `project_gravity_body` 构建 61 维观测；
#   * 单元测试方：`py_lib_common/vmodel/d_put/test_math3d_and_manifest.py` 验证欧拉角往返精度与直立/前倾重力投影。
# - 【避坑提醒】
#   SciPy、ROS 与 Isaac Gym 普遍采用 `(x, y, z, w)` 顺序，而 **MuJoCo 与 Blender 均为 `(w, x, y, z)`**。
#   混用顺序会导致姿态旋转完全错误、重力投影方向反向进而引发策略发散，因此全仓强制统一为 `wxyz`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），支持现代 `A | B` 联合类型与 `NDArray[np.float64]` 标注。
from __future__ import annotations

# 引入标准库标量三角函数与反三角函数模块（`sin`、`cos`、`atan2`、`asin`、`copysign`、`pi`）。
import math

# 引入 NumPy 数值数组库，用于矩阵构造、向量范数归一化与矩阵乘法 `R.T @ g`。
import numpy as np

# 引入 NumPy 泛型数组类型标注 `NDArray`，精确表达返回值为双精度浮点数组 `NDArray[np.float64]`。
from numpy.typing import NDArray


def normalize_quat_wxyz(
    # 待归一化的 `(w, x, y, z)` 四元数；可由 MuJoCo `data.qpos[3:7]`、`euler_xyz_to_quat_wxyz` 或测试传入。
    quat: NDArray[np.float64] | tuple[float, float, float, float],
) -> NDArray[np.float64]:
    """【作用与原理】将 `(w, x, y, z)` 四元数归一化为单位模长以消除浮点漂移；近零向量安全退回单位四元数 `[1, 0, 0, 0]`。"""
    # 统一转换为双精度浮点的一维 NumPy 数组，兼容元组、列表与各类浮点精度数组入参。
    arr = np.asarray(quat, dtype=np.float64)
    # 严格校验形状必须为一维 4 元素向量，防止误传 `3×3` 矩阵或批量二维数组静默出错。
    if arr.shape != (4,):
        raise ValueError(f"四元数必须是长度为 4 的 (w, x, y, z) 向量，实际形状为 {arr.shape}")
    # 计算四元数欧几里得二范数 `sqrt(w^2 + x^2 + y^2 + z^2)`。
    norm = float(np.linalg.norm(arr))
    # 若输入退化为零向量（模长小于 `1e-12`），返回代表“零旋转”的单位四元数避免除以零产生 `NaN`。
    if norm < 1e-12:
        return np.array([1.0, 0.0, 0.0, 0.0], dtype=np.float64)
    # 各分量除以模长得到严格单位四元数。
    return arr / norm


def quat_wxyz_to_rotmat(
    # 机身姿态四元数 `(w, x, y, z)`；来自 `project_gravity_body` 或外部几何变换调用方。
    quat: NDArray[np.float64] | tuple[float, float, float, float],
) -> NDArray[np.float64]:
    """【作用与原理】将单位四元数 `(w, x, y, z)` 转换为 `3×3` 正交旋转矩阵 `R`（映射方向：机身局部系 → 世界坐标系）。"""
    # 先归一化再拆包四个分量，保证即使用户传入未单位化的近似四元数也能生成严格正交的旋转矩阵。
    w, x, y, z = normalize_quat_wxyz(quat)
    # 按标准右手系单位四元数到旋转矩阵闭式公式组装 `3×3` 矩阵（满足 `R @ v_body = v_world`）。
    return np.array(
        [
            [1.0 - 2.0 * (y * y + z * z), 2.0 * (x * y - w * z), 2.0 * (x * z + w * y)],
            [2.0 * (x * y + w * z), 1.0 - 2.0 * (x * x + z * z), 2.0 * (y * z - w * x)],
            [2.0 * (x * z - w * y), 2.0 * (y * z + w * x), 1.0 - 2.0 * (x * x + y * y)],
        ],
        dtype=np.float64,
    )


def euler_xyz_to_quat_wxyz(
    # 绕机身 X 轴的横滚角（弧度，正值表示向右倾斜）；来自姿态测试或初始化配置。
    roll: float,
    # 绕机身 Y 轴的俯仰角（弧度，正值表示向前低头）；来自姿态测试或初始化配置。
    pitch: float,
    # 绕世界/机身 Z 轴的偏航角（弧度，正值表示逆时针左转）；来自姿态测试或初始化配置。
    yaw: float,
) -> NDArray[np.float64]:
    """【作用与原理】将弧度制外旋 XYZ（等价内旋 ZYX）欧拉角 `(roll, pitch, yaw)` 转换为 `(w, x, y, z)` 单位四元数。"""
    # 分别预计算三个半角（`angle / 2`）的余弦与正弦，对应绕 X、Y、Z 轴单轴旋转四元数的实部和虚部。
    cr, sr = math.cos(roll * 0.5), math.sin(roll * 0.5)
    cp, sp = math.cos(pitch * 0.5), math.sin(pitch * 0.5)
    cy, sy = math.cos(yaw * 0.5), math.sin(yaw * 0.5)
    # 按四元数乘积 `q_z(yaw) * q_y(pitch) * q_x(roll)` 展开计算四个分量。
    w = cr * cp * cy + sr * sp * sy
    x = sr * cp * cy - cr * sp * sy
    y = cr * sp * cy + sr * cp * sy
    z = cr * cp * sy - sr * sp * cy
    # 归一化消除三角函数舍入误差并返回双精度单位四元数。
    return normalize_quat_wxyz((w, x, y, z))


def quat_wxyz_to_euler_xyz(
    # 待反解的 `(w, x, y, z)` 四元数；来自日志输出、姿态限位检查或单元测试。
    quat: NDArray[np.float64] | tuple[float, float, float, float],
) -> tuple[float, float, float]:
    """【作用与原理】将 `(w, x, y, z)` 四元数反解为弧度制 `(roll, pitch, yaw)`，并安全处理 `pitch = ±pi/2` 万向锁边界。"""
    # 先单位化再解包，确保下方三角恒等式精确成立。
    w, x, y, z = normalize_quat_wxyz(quat)
    # 由旋转矩阵元素 `R[2, 1]` 与 `R[2, 2]` 用 `atan2` 解出横滚角 `roll`（范围 `[-pi, pi]`）。
    sinr_cosp = 2.0 * (w * x + y * z)
    cosr_cosp = 1.0 - 2.0 * (x * x + y * y)
    roll = math.atan2(sinr_cosp, cosr_cosp)

    # 计算 `sin(pitch) = -R[2, 0] = 2(wy - zx)`；浮点误差可能略超 `±1.0`，达到或超出边界时钳位到 `±pi/2` 防止 `asin` 抛域错误。
    sinp = 2.0 * (w * y - z * x)
    pitch = math.copysign(math.pi / 2.0, sinp) if abs(sinp) >= 1.0 else math.asin(sinp)

    # 由旋转矩阵元素 `R[1, 0]` 与 `R[0, 0]` 用 `atan2` 解出偏航角 `yaw`（范围 `[-pi, pi]`）。
    siny_cosp = 2.0 * (w * z + x * y)
    cosy_cosp = 1.0 - 2.0 * (y * y + z * z)
    yaw = math.atan2(siny_cosp, cosy_cosp)
    # 返回标准三元组 `(roll, pitch, yaw)`（单位：弧度）。
    return (roll, pitch, yaw)


def project_gravity_body(
    # 机器人躯干相对世界坐标系的姿态四元数 `(w, x, y, z)`；仿真时来自 MuJoCo `data.qpos[3:7]`，真机来自 IMU 解算。
    quat_wxyz: NDArray[np.float64] | tuple[float, float, float, float],
) -> NDArray[np.float64]:
    """【作用与原理】将世界坐标系单位重力向量 `[0, 0, -1]` 投影到机器人机身局部坐标系，供策略感知机身倾角。

    【数据流向】
    MuJoCo `data.qpos[3:7]`（或真机 IMU 四元数） → `quat_wxyz_to_rotmat` 得 `R`（机身→世界） →
    左乘转置 `R.T`（世界→机身）作用于 `[0, 0, -1]` → 水平直立时返回 `[0, 0, -1]`；
    若机身绕 `+Y` 向前倾倒，则世界 `-Z` 在机身 `+X` 方向出现正分量，策略网络据此感知前倾并调整步态。
    """
    # 获取由机身局部系到世界坐标系的 `3×3` 正交旋转矩阵 `R`（其逆矩阵等于转置 `R.T`）。
    rot = quat_wxyz_to_rotmat(quat_wxyz)
    # 定义世界坐标系中竖直向下的单位重力方向向量。
    world_gravity_unit = np.array([0.0, 0.0, -1.0], dtype=np.float64)
    # 用逆旋转 `R.T` 将世界重力方向变换至机身局部坐标系并返回 3 维浮点向量。
    return rot.T @ world_gravity_unit
