# ==============================================================================
# 【文件定位】MicroDuck 15-DoF 单一事实来源契约单元测试（py_lib_common/tests/test_microduck_spec.py）
# ==============================================================================

from __future__ import annotations

import math

import pytest

from py_lib_common import (
    MICRODUCK_JOINT_NAMES,
    JointGroup,
    JointSpec,
    build_default_microduck_spec,
)


def test_default_microduck_spec_matches_15_dof_contract() -> None:
    """校验默认规格严格包含 MicroDuck 15 个驱动关节、61 维观测空间与 50Hz 控制周期。"""
    spec = build_default_microduck_spec()

    assert spec.action_dim == 15
    assert spec.joint_names == MICRODUCK_JOINT_NAMES
    assert len(set(spec.joint_names)) == 15
    assert spec.obs_dim == 61
    assert math.isclose(spec.control_dt, 0.02, rel_tol=1e-9)
    # 总质量落在 MicroDuck (~0.80kg) 的合理物理区间
    assert 0.65 <= spec.total_mass_kg <= 0.95


def test_left_and_right_leg_symmetry() -> None:
    """校验左右腿 5 个关节的限位、默认站姿和刚度参数完全对称。"""
    spec = build_default_microduck_spec()
    left = [j for j in spec.joints if j.group is JointGroup.LEFT_LEG]
    right = [j for j in spec.joints if j.group is JointGroup.RIGHT_LEG]

    assert len(left) == 5
    assert len(right) == 5
    for lj, rj in zip(left, right, strict=True):
        assert lj.name.removeprefix("left_") == rj.name.removeprefix("right_")
        assert lj.lower_rad == rj.lower_rad
        assert lj.upper_rad == rj.upper_rad
        assert lj.default_rad == rj.default_rad
        assert lj.kp == rj.kp


def test_joint_spec_rejects_invalid_default_angle() -> None:
    """校验默认站姿角超出限位时 Pydantic 立即拦截报错。"""
    with pytest.raises(ValueError, match="超出限位"):
        JointSpec(
            name="left_knee",
            body_name="left_shin",
            parent_body="left_thigh",
            group=JointGroup.LEFT_LEG,
            axis=(0.0, 1.0, 0.0),
            pos_in_parent=(0.0, 0.0, -0.072),
            lower_rad=-1.5,
            upper_rad=0.0,
            default_rad=0.5,
        )
