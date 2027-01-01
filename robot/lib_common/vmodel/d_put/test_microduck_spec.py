# ==============================================================================
# 【文件定位】MicroDuck 15-DoF 单一事实来源契约单元测试（robot/lib_common/vmodel/d_put/test_microduck_spec.py）
# ------------------------------------------------------------------------------
# - 所属层级：Python 单元测试层（PUT / `robot/lib_common/vmodel/d_put/`），专职守护全仓 15-DoF 机器人
#   物理规格、左右腿镜像对称性与 Pydantic 限位校验不变量。
# - 【作用与原理】
#   包含 3 条单元测试：
#   1. `test_default_microduck_spec_matches_15_dof_contract`：核验动作维度 15、关节名与顺序唯一且
#      严格等于 `MICRODUCK_JOINT_NAMES`、观测维度 61、控制周期 `0.02 s`（50 Hz）及总质量处于合理物理区间；
#   2. `test_left_and_right_leg_symmetry`：核验左右腿各 5 个关节的名称、限位、默认站立角与比例增益完全对称；
#   3. `test_joint_spec_rejects_invalid_default_angle`：核验默认站姿角超出 `[lower_rad, upper_rad]` 时
#      `JointSpec._validate_limits` 立即抛出包含 `"超出限位"` 的 `ValueError`。
# - 【调用链路】
#   * 被测模块：`robot/lib_common/src/robot_common/microduck_spec.py`；
#   * 触发方：本地 `uv run pytest` 与 `.github/workflows/put.yml` Python PUT 作业。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一全仓 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入 `math.isclose`，用于以浮点相对容差校验 `control_dt == 0.02`。
import math

# 引入 Pytest 框架，使用 `pytest.raises(...)` 断言非法关节参数必然触发异常。
import pytest

# 从 `robot_common` 公共出口导入待测常量、枚举、模型类与默认规格工厂。
from robot_common import (
    MICRODUCK_JOINT_NAMES,
    JointGroup,
    JointSpec,
    MicroDuckSpec,
    build_default_microduck_spec,
)


def test_default_microduck_spec_matches_15_dof_contract() -> None:
    """校验默认规格严格包含 MicroDuck 15 个驱动关节、61 维观测空间、50 Hz 控制周期与合理整机质量。"""
    # 构造默认 MicroDuck 15-DoF 不可变规格书。
    spec = build_default_microduck_spec()

    # 校验动作维数、关节名称顺序严格一致且 15 个名称无重复。
    assert spec.action_dim == 15
    assert spec.joint_names == MICRODUCK_JOINT_NAMES
    assert len(set(spec.joint_names)) == 15
    # 校验 9 段可实机观测切片累加总维数严格为 61 维。
    assert spec.obs_dim == 61
    # 校验策略控制周期 `sim_dt * decimation = 0.002 * 10 = 0.02 s`（50 Hz）。
    assert math.isclose(spec.control_dt, 0.02, rel_tol=1e-9)
    # 校验整机总质量（当前默认精确为 0.850 kg）落在小型双足机合理的 `[0.65, 0.95] kg` 区间。
    assert 0.65 <= spec.total_mass_kg <= 0.95


def test_left_and_right_leg_symmetry() -> None:
    """校验左右腿各 5 个驱动关节的命名、转角限位、默认站立角与比例增益 `kp` 完全镜像对称。"""
    # 构造默认规格并按 `JointGroup` 枚举拆出左腿与右腿关节列表。
    spec = build_default_microduck_spec()
    left = [j for j in spec.joints if j.group is JointGroup.LEFT_LEG]
    right = [j for j in spec.joints if j.group is JointGroup.RIGHT_LEG]

    # 左右腿均必须恰好包含 5 个驱动关节。
    assert len(left) == 5
    assert len(right) == 5
    # 使用 `zip(..., strict=True)` 逐对核验去前缀后的关节名、限位、默认屈膝角和伺服增益完全一致。
    for lj, rj in zip(left, right, strict=True):
        assert lj.name.removeprefix("left_") == rj.name.removeprefix("right_")
        assert lj.lower_rad == rj.lower_rad
        assert lj.upper_rad == rj.upper_rad
        assert lj.default_rad == rj.default_rad
        assert lj.kp == rj.kp


def test_joint_spec_rejects_invalid_default_angle() -> None:
    """校验默认站姿角超出 `[lower_rad, upper_rad]` 限位时，Pydantic 后置校验立即拦截并抛出 `ValueError`。"""
    # 故意构造 `default_rad=0.5` 超出 `[-1.5, 0.0]` 上限的非法膝关节规格，验证 `_validate_limits` 生效。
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


def test_microduck_spec_rejects_inconsistent_topology_and_exposes_defaults() -> None:
    """校验默认站姿角元组长度正确，以及错误关节顺序/缺失根刚体/缺失父刚体/缺失关节刚体均被拦截。"""
    spec = build_default_microduck_spec()
    assert len(spec.default_joint_positions) == 15

    # 错误的关节顺序（首尾交换）必须被拦截。
    with pytest.raises(ValueError, match="关节顺序必须严格匹配"):
        MicroDuckSpec(
            **{**spec.model_dump(), "joints": tuple(reversed(spec.joints))},
        )

    # 根刚体不存在于 `bodies` 中必须被拦截。
    with pytest.raises(ValueError, match="不在 bodies 定义中"):
        MicroDuckSpec(
            **{**spec.model_dump(), "root_body_name": "missing_trunk"},
        )

    # 某个刚体引用了不存在的父刚体必须被拦截。
    bad_bodies = (
        spec.bodies[0],
        spec.bodies[1].model_copy(update={"parent": "ghost_parent"}),
        *spec.bodies[2:],
    )
    with pytest.raises(ValueError, match="不存在的父刚体"):
        MicroDuckSpec(
            **{**spec.model_dump(), "bodies": bad_bodies},
        )

    # 某个关节引用了不存在的目标子刚体必须被拦截。
    bad_joints = (
        spec.joints[0].model_copy(update={"body_name": "ghost_child"}),
        *spec.joints[1:],
    )
    with pytest.raises(ValueError, match="引用的刚体"):
        MicroDuckSpec(
            **{**spec.model_dump(), "joints": bad_joints},
        )
