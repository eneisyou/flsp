# ==============================================================================
# 【文件定位】3D 坐标与姿态数学工具模块（py_lib_common/src/py_lib_common/math3d.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共库 -> 几何与姿态变换层。
# - 【作用与原理】
#   统一约定 **MuJoCo 与 Blender 共用的右手坐标系与四元数顺序 `(w, x, y, z)`**：
#   1. 坐标系：`+X` 朝前、`+Y` 朝左、`+Z` 朝上（Blender 与 MuJoCo 均为 Z-Up 右手系，天然对齐）；
#   2. 四元数顺序：固定使用标量在前 **`(w, x, y, z)`**（与 MuJoCo `qpos[3:7]` 及 Blender `mathutils.Quaternion` 一致）；
#   3. 提供四元数归一化、四元数 ↔ 旋转矩阵、四元数 ↔ XYZ 欧拉角，以及强化学习观测最核心的
#      **机身坐标系重力投影向量 `project_gravity_body`**。
# - 【避坑提醒】
#   SciPy / ROS / Isaac Gym 常见 `(x, y, z, w)` 顺序，而 **MuJoCo 与 Blender 都是 `(w, x, y, z)`**！
#   若混用顺序会导致机器人在仿真里一出生就“倒栽葱”或重力观测方向全反，因此全仓强制统一为 `wxyz`。
# ==============================================================================

from __future__ import annotations

import math

import numpy as np
from numpy.typing import NDArray


def normalize_quat_wxyz(
    quat: NDArray[np.float64] | tuple[float, float, float, float],
) -> NDArray[np.float64]:
    """【作用与原理】将 `(w, x, y, z)` 四元数归一化为单位长度，防止数值漂移；零向量安全退回单位四元数。"""
    arr = np.asarray(quat, dtype=np.float64)
    if arr.shape != (4,):
        raise ValueError(f"四元数必须是长度为 4 的 (w, x, y, z) 向量，实际形状为 {arr.shape}")
    norm = float(np.linalg.norm(arr))
    if norm < 1e-12:
        return np.array([1.0, 0.0, 0.0, 0.0], dtype=np.float64)
    return arr / norm


def quat_wxyz_to_rotmat(
    quat: NDArray[np.float64] | tuple[float, float, float, float],
) -> NDArray[np.float64]:
    """【作用与原理】把单位四元数 `(w, x, y, z)` 转为 `3x3` 旋转矩阵 `R`（机身坐标系 → 世界坐标系）。"""
    w, x, y, z = normalize_quat_wxyz(quat)
    return np.array(
        [
            [1.0 - 2.0 * (y * y + z * z), 2.0 * (x * y - w * z), 2.0 * (x * z + w * y)],
            [2.0 * (x * y + w * z), 1.0 - 2.0 * (x * x + z * z), 2.0 * (y * z - w * x)],
            [2.0 * (x * z - w * y), 2.0 * (y * z + w * x), 1.0 - 2.0 * (x * x + y * y)],
        ],
        dtype=np.float64,
    )


def euler_xyz_to_quat_wxyz(roll: float, pitch: float, yaw: float) -> NDArray[np.float64]:
    """【作用与原理】将弧度制 XYZ 欧拉角 `(roll, pitch, yaw)` 转为 `(w, x, y, z)` 单位四元数。"""
    cr, sr = math.cos(roll * 0.5), math.sin(roll * 0.5)
    cp, sp = math.cos(pitch * 0.5), math.sin(pitch * 0.5)
    cy, sy = math.cos(yaw * 0.5), math.sin(yaw * 0.5)
    w = cr * cp * cy + sr * sp * sy
    x = sr * cp * cy - cr * sp * sy
    y = cr * sp * cy + sr * cp * sy
    z = cr * cp * sy - sr * sp * cy
    return normalize_quat_wxyz((w, x, y, z))


def quat_wxyz_to_euler_xyz(
    quat: NDArray[np.float64] | tuple[float, float, float, float],
) -> tuple[float, float, float]:
    """【作用与原理】把 `(w, x, y, z)` 四元数转回弧度制 `(roll, pitch, yaw)`，便于可读日志与姿态限位检查。"""
    w, x, y, z = normalize_quat_wxyz(quat)
    sinr_cosp = 2.0 * (w * x + y * z)
    cosr_cosp = 1.0 - 2.0 * (x * x + y * y)
    roll = math.atan2(sinr_cosp, cosr_cosp)

    sinp = 2.0 * (w * y - z * x)
    pitch = math.copysign(math.pi / 2.0, sinp) if abs(sinp) >= 1.0 else math.asin(sinp)

    siny_cosp = 2.0 * (w * z + x * y)
    cosy_cosp = 1.0 - 2.0 * (y * y + z * z)
    yaw = math.atan2(siny_cosp, cosy_cosp)
    return (roll, pitch, yaw)


def project_gravity_body(
    quat_wxyz: NDArray[np.float64] | tuple[float, float, float, float],
) -> NDArray[np.float64]:
    """【作用与原理】把世界坐标系单位重力方向 `(0, 0, -1)` 投影到机器人机身局部坐标系。

    【数据流向】
    MuJoCo `data.qpos[3:7]`（或真机 IMU 姿态解算输出） → `R^T @ [0, 0, -1]` →
    当机器人水平直立时返回 `[0, 0, -1]`；若向前倾倒则 `x` 分量变正，策略网络据此立刻调整步态回正。
    """
    rot = quat_wxyz_to_rotmat(quat_wxyz)
    world_gravity_unit = np.array([0.0, 0.0, -1.0], dtype=np.float64)
    return rot.T @ world_gravity_unit
