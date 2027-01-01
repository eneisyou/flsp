# ==============================================================================
# 【文件定位】robot 三包独立 C0/C1 覆盖率双门禁执行器（robot/vmodel/d_put/pytest/check_coverage.py）
# ------------------------------------------------------------------------------
# - 所属层级：`robot/vmodel/d_put/pytest/` -> 与 Spring JaCoCo（`spring/pom.xml`）、
#   React Vitest V8（`react/package.json`）及 Blend 门禁（`blend/vmodel/d_put/pytest/check_coverage.py`）对称。
# - 【作用与原理】
#   `coverage.py` 自带的 `--cov-fail-under` 只能校验「行 + 分支合并后的总百分比」，无法像日本 SIer
#   现场要求的那样把 C0（命令/行覆盖率）与 C1（分支覆盖率）分开各自卡点。本脚本按子包依次：
#   1. 为每个目标子包准备独立的 `robot/<pkg>/vmodel/d_put/coverage/` 目录，通过环境变量 `COVERAGE_FILE`
#      将 `.coverage` 原始数据文件与 HTML/XML/JSON 报告隔离存放，防止多包覆盖彼此数据；
#   2. 仅执行标记排除 `bpy` / `train` / `gpu` 后的轻量纯 CPU 单元测试；
#   3. 读取 `coverage.json`，分别独立核验各包 C0 与 C1 双门禁（`lib_common` 示范性 **90% / 80%**，
#      `model` 与 `duckrl` 基准 **80% / 70%**），任一子包未达标即返回非零退出码。
# - 【避坑提醒】
#   按方案 P-A 拆分后，子包目录名（`lib_common`、`model`、`duckrl`）与 `src/` 下的 Python 导入包名
#   （`robot_common`、`robot_model`、`duckrl`）不再同名，因此下方 `PACKAGE_SPECS` 显式登记真实导入包目录名。
# - 【调用链路】
#   * 本地执行：`cd robot && uv run --no-sync python vmodel/d_put/pytest/check_coverage.py`（也可传单个包名做增量校验）
#   * CI 执行：`.github/workflows/put.yml` -> `robot-put-ut` 任务
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入 JSON 解析器，读取 `pytest-cov` 产出的 `coverage.json` 精确覆盖统计。
import json

# 引入操作系统环境变量模块，将 `COVERAGE_FILE` 隔离到各子包独立目录。
import os

# 引入子进程执行模块，在当前激活的 `robot/.venv` 解释器下调用 `python -m pytest`。
import subprocess

# 引入 `sys.executable`、`sys.argv` 与标准错误流 `sys.stderr`。
import sys

# 引入跨平台路径对象 `Path`，安全拼接各子模块源码与报告目录。
from pathlib import Path

# 每个子包目录名 -> (src/ 下的真实 Python 导入包目录名, C0 行最低百分比, C1 分支最低百分比)
PACKAGE_SPECS: dict[str, tuple[str, float, float]] = {
    # 公共纯 Python 契约底座：采用日本 SIer 示范性高标准 90% / 80%（与 spring/lib_common、react/lib_common 对齐）。
    "lib_common": ("robot_common", 90.0, 80.0),
    # MicroDuck MJCF 编译子项目：采用一般业务基准 80% / 70%。
    "model": ("robot_model", 80.0, 70.0),
    # MuJoCo + rsl_rl 强化学习子项目：采用一般业务基准 80% / 70%。
    "duckrl": ("duckrl", 80.0, 70.0),
}


def compute_robot_root() -> Path:
    """根据当前脚本固定位置（`robot/vmodel/d_put/pytest/check_coverage.py`）向上 4 层定位 `robot/` 根目录。"""
    # parents[0]=pytest, parents[1]=d_put, parents[2]=vmodel, parents[3]=robot/ 工作区根目录。
    return Path(__file__).resolve().parents[3]


def run_package_coverage(
    # `robot/` 工作区根目录绝对路径，来自 `main()` 的 `compute_robot_root()`。
    robot_root: Path,
    # 目标子包目录名（如 `"lib_common"`、`"model"` 或 `"duckrl"`）。
    package_dir: str,
    # `src/` 下的实际 Python 导入包目录名（如 `"robot_common"`、`"robot_model"` 或 `"duckrl"`）。
    import_name: str,
    # 该子包要求达到的 C0 行覆盖率最低百分比。
    min_line_pct: float,
    # 该子包要求达到的 C1 分支覆盖率最低百分比。
    min_branch_pct: float,
) -> tuple[bool, str]:
    """执行单个 `robot/` 子包的纯 CPU PUT 单元测试并独立校验 C0 与 C1 双门禁。"""
    # 定位被统计覆盖率的源码包目录（`robot/<package_dir>/src/<import_name>`）。
    src_dir = robot_root / package_dir / "src" / import_name
    # 定位该子包专属的 PUT 单元测试目录。
    put_dir = robot_root / package_dir / "vmodel" / "d_put"
    # 定位该子包专属的覆盖率报告目录（已被 `.gitignore` 排除）。
    cov_dir = put_dir / "coverage"
    # 递归创建报告目录（已存在时幂等跳过）。
    cov_dir.mkdir(parents=True, exist_ok=True)

    # 预先定义 JSON/XML/HTML 三种报告路径与原始 `.coverage` 文件路径。
    json_report = cov_dir / "coverage.json"
    xml_report = cov_dir / "coverage.xml"
    html_dir = cov_dir / "html"
    data_file = cov_dir / ".coverage"

    # 复制当前环境变量并定向 `COVERAGE_FILE`，确保三包并跑或连续运行互不覆盖。
    env = os.environ.copy()
    env["COVERAGE_FILE"] = str(data_file)

    # 组装 `pytest-cov` 执行命令：排除需要 GPU、PyTorch 或 Blender 的标记用例，强制开启分支统计。
    cmd = [
        sys.executable,
        "-m",
        "pytest",
        "-m",
        "not bpy and not train and not gpu",
        str(put_dir),
        f"--cov={src_dir}",
        "--cov-branch",
        f"--cov-config={robot_root / 'pyproject.toml'}",
        "--cov-report=term-missing",
        f"--cov-report=html:{html_dir}",
        f"--cov-report=xml:{xml_report}",
        f"--cov-report=json:{json_report}",
    ]

    # 打印当前校验的子包名、导入包名与双门禁要求。
    print(
        f"\n=== [Robot PUT 覆盖率] {package_dir} ({import_name})（门禁：C0 行 >= {min_line_pct:.1f}%，C1 分支 >= {min_branch_pct:.1f}%）==="
    )
    # 在 `robot/` 根目录运行子进程并实时透传终端输出。
    result = subprocess.run(cmd, cwd=robot_root, env=env, check=False)
    # 若任一单元测试本身失败，立即返回失败状态与退出码说明。
    if result.returncode != 0:
        return False, f"{package_dir}: pytest 执行失败（退出码 {result.returncode}）"

    # 防御性检查 JSON 报告是否已落盘，避免静默漏检。
    if not json_report.is_file():
        return False, f"{package_dir}: 未生成预期的覆盖率 JSON 报告 {json_report}"

    # 读取 `coverage.json` 中的 `totals` 汇总字典。
    totals = json.loads(json_report.read_text(encoding="utf-8")).get("totals", {})
    # 提取总语句数、已覆盖语句数、总分支数与已覆盖分支数。
    num_statements = int(totals.get("num_statements", 0))
    covered_lines = int(totals.get("covered_lines", 0))
    num_branches = int(totals.get("num_branches", 0))
    covered_branches = int(totals.get("covered_branches", 0))

    # 计算 C0 与 C1 百分比；分母为 0 时视为 100% 避免除零。
    c0_line_pct = (covered_lines / num_statements * 100.0) if num_statements > 0 else 100.0
    c1_branch_pct = (covered_branches / num_branches * 100.0) if num_branches > 0 else 100.0

    # 分别核验 C0 与 C1 两条独立合格线。
    line_ok = c0_line_pct >= min_line_pct
    branch_ok = c1_branch_pct >= min_branch_pct
    status_label = "PASS" if (line_ok and branch_ok) else "FAIL"

    # 拼装对齐的单行汇总字符串供 `main()` 统一打印。
    summary = (
        f"  [{status_label}] {package_dir:<14} "
        f"C0 行={c0_line_pct:6.2f}% ({covered_lines}/{num_statements}, 要求>={min_line_pct:.1f}%) | "
        f"C1 分支={c1_branch_pct:6.2f}% ({covered_branches}/{num_branches}, 要求>={min_branch_pct:.1f}%)"
    )
    return (line_ok and branch_ok), summary


def main(
    # 可选命令行子包目录名列表（便于单测注入）；传 None 时默认读取 `sys.argv[1:]`。
    argv: list[str] | None = None,
) -> int:
    """解析待检查子包清单、逐包跑覆盖率并打印统一 C0/C1 汇总。"""
    # 计算 `robot/` 工作区根目录绝对路径。
    robot_root = compute_robot_root()
    # 未传参数时默认校验全部 3 个子包；传入包名时支持 CI 增量校验受影响子包。
    requested = list(sys.argv[1:] if argv is None else argv)
    packages = requested if requested else list(PACKAGE_SPECS.keys())

    # 拦截拼写错误或不存在的子包名，立即返回参数错误退出码 2。
    unknown = [pkg for pkg in packages if pkg not in PACKAGE_SPECS]
    if unknown:
        print(
            f"错误：未知的 robot 子包名 {unknown}，允许值：{list(PACKAGE_SPECS.keys())}",
            file=sys.stderr,
        )
        return 2

    # 依次运行所有目标子包（即使前一个包失败也跑完其余包，便于一次性暴露全部问题）。
    all_passed = True
    summaries: list[str] = []
    for pkg in packages:
        import_name, min_line, min_branch = PACKAGE_SPECS[pkg]
        passed, summary = run_package_coverage(robot_root, pkg, import_name, min_line, min_branch)
        summaries.append(summary)
        if not passed:
            all_passed = False

    # 打印三包统一的 C0/C1 双门禁最终汇总表。
    print("\n=== Robot C0/C1 双门禁汇总 ===")
    for line in summaries:
        print(line)

    # 全部子包达标返回 0，否则返回 1 阻断门禁。
    return 0 if all_passed else 1


# 允许通过 `python vmodel/d_put/pytest/check_coverage.py` 直接作为脚本运行。
if __name__ == "__main__":
    raise SystemExit(main())
