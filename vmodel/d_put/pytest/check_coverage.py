# ==============================================================================
# 【文件定位】Python 三包独立 C0/C1 覆盖率双门禁执行器（vmodel/d_put/pytest/check_coverage.py）
# ------------------------------------------------------------------------------
# - 所属层级：仓库根目录 `vmodel/d_put/pytest/` -> 与 Java JaCoCo（根 `pom.xml`）和前端 Vitest V8
#   （`npm run test:coverage --workspaces`）完全对称的 Python 单元测试覆盖率门禁总入口。
# - 【作用与原理】
#   `coverage.py` 自带的 `--cov-fail-under` 只能校验「行 + 分支合并后的总百分比」，无法像日本 SIer
#   现场要求的那样把 C0（命令/行覆盖率）与 C1（分支覆盖率）分开各自卡点。
#   本脚本按子包依次完成 4 件事：
#   1. 为每个目标包准备独立的 `<pkg>/vmodel/d_put/coverage/` 目录，并通过环境变量 `COVERAGE_FILE`
#      把 `.coverage` 原始数据文件隔离在该目录内，绝不在仓库根目录产生残留文件；
#   2. 调用 `pytest -m "not bpy and not train and not gpu"` 仅运行纯 CPU `vmodel/d_put/` 单元测试，
#      同步生成终端明细、HTML（`vmodel/d_put/coverage/html/`）、XML（`vmodel/d_put/coverage/coverage.xml`）与 JSON 报告；
#   3. 解析 `<pkg>/vmodel/d_put/coverage/coverage.json` 的 `totals`，分别独立计算 C0 行覆盖率与 C1 分支覆盖率；
#   4. 按与 Java/JS 完全对称的双门禁标准校验（`py_lib_common` 90%/80%，其余两包 80%/70%），
#      任一包任一指标未达标立即打印明确原因并以退出码 1 阻断本地或 CI 流水线。
# - 【调用链路】
#   * 本地全量执行：`uv run --no-sync python vmodel/d_put/pytest/check_coverage.py`
#   * 增量单包执行：`uv run --no-sync python vmodel/d_put/pytest/check_coverage.py py_lib_common`
#   * CI 流水线调用：`.github/workflows/put.yml` -> `python-put-ut` 任务。
#   * 覆盖率统计规则：`pyproject.toml` 中的 `[tool.coverage.run]` 与 `[tool.coverage.report]`。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 语法。
from __future__ import annotations

# 读取 `pytest-cov` 产出的 JSON 覆盖率汇总数据。
import json

# 复制并覆写子进程环境变量，为每个包单独指定 `COVERAGE_FILE` 防止根目录残留 `.coverage`。
import os

# 安全调用当前虚拟环境里的 `pytest` 子进程（不经 Shell 拼接，避免路径注入）。
import subprocess

# 访问命令行参数与当前 `uv` 虚拟环境 Python 解释器绝对路径（`sys.executable`）。
import sys

# 使用跨平台 `Path` 处理各子包 `put/coverage/` 输出目录与仓库根目录定位。
from pathlib import Path

# 每个 Python 子包对应的日本 SIer C0（行覆盖率）/ C1（分支覆盖率）最低合格线（百分比）。
# 与后端 JaCoCo（ja_lib_common 90/80，业务域 80/70）和前端 Vitest V8（js_lib_common 90/80，其余 80/70）1:1 对齐。
PACKAGE_THRESHOLDS: dict[str, tuple[float, float]] = {
    "py_lib_common": (90.0, 80.0),
    "py_model_blend": (80.0, 70.0),
    "py_algo_duckrl": (80.0, 70.0),
}


def compute_repo_root() -> Path:
    """根据当前脚本所在固定位置（`vmodel/d_put/pytest/check_coverage.py`）向上 4 层解析仓库根目录。"""
    # parents[0]=pytest, parents[1]=d_put, parents[2]=vmodel, parents[3]=仓库根目录。
    return Path(__file__).resolve().parents[3]


def run_package_coverage(
    # 仓库根目录绝对路径，来自 `main()` 的 `compute_repo_root()`。
    repo_root: Path,
    # 目标 Python 子包目录名（如 `"py_lib_common"`、`"py_model_blend"` 或 `"py_algo_duckrl"`）。
    package_name: str,
    # 该子包 C0 行覆盖率最低合格百分比（例如 `90.0` 或 `80.0`）。
    min_line_pct: float,
    # 该子包 C1 分支覆盖率最低合格百分比（例如 `80.0` 或 `70.0`）。
    min_branch_pct: float,
) -> tuple[bool, str]:
    """执行单个 Python 子包的轻量 PUT 测试、输出独立覆盖率报告，并单独核验 C0 与 C1 双门禁。"""
    # 定位该包的源码目录、PUT 单元测试目录以及独立的报告输出目录（`<pkg>/vmodel/d_put/coverage/`）。
    src_dir = repo_root / package_name / "src" / package_name
    put_dir = repo_root / package_name / "vmodel" / "d_put"
    cov_dir = put_dir / "coverage"
    cov_dir.mkdir(parents=True, exist_ok=True)

    # 预先定义 JSON、HTML、XML 与原始 SQLite `.coverage` 数据文件的完整输出路径。
    json_report = cov_dir / "coverage.json"
    xml_report = cov_dir / "coverage.xml"
    html_dir = cov_dir / "html"
    data_file = cov_dir / ".coverage"

    # 复制环境变量并将 `COVERAGE_FILE` 指向 `<pkg>/put/coverage/.coverage`，避免污染仓库根目录。
    env = os.environ.copy()
    env["COVERAGE_FILE"] = str(data_file)

    # 组装 `pytest` 命令行参数：仅运行本包 `put/` 下纯 CPU 用例，同时输出 4 种格式的覆盖率报告。
    cmd = [
        sys.executable,
        "-m",
        "pytest",
        "-m",
        "not bpy and not train and not gpu",
        str(put_dir),
        f"--cov={src_dir}",
        "--cov-branch",
        f"--cov-config={repo_root / 'pyproject.toml'}",
        "--cov-report=term-missing",
        f"--cov-report=html:{html_dir}",
        f"--cov-report=xml:{xml_report}",
        f"--cov-report=json:{json_report}",
    ]

    print(
        f"\n=== [Python PUT 覆盖率] {package_name}（门禁：C0 行 >= {min_line_pct:.1f}%，C1 分支 >= {min_branch_pct:.1f}%）==="
    )
    result = subprocess.run(cmd, cwd=repo_root, env=env, check=False)
    if result.returncode != 0:
        return False, f"{package_name}: pytest 执行失败（退出码 {result.returncode}）"

    if not json_report.is_file():
        return False, f"{package_name}: 未生成预期的覆盖率 JSON 报告 {json_report}"

    # 读取 `coverage.json` 顶层汇总指标，分别计算 C0（行覆盖率）与 C1（分支覆盖率）。
    payload = json.loads(json_report.read_text(encoding="utf-8"))
    totals = payload.get("totals", {})

    num_statements = int(totals.get("num_statements", 0))
    covered_lines = int(totals.get("covered_lines", 0))
    num_branches = int(totals.get("num_branches", 0))
    covered_branches = int(totals.get("covered_branches", 0))

    # 当某模块确实没有可统计语句或分支时视为 100%，避免除零异常。
    c0_line_pct = (covered_lines / num_statements * 100.0) if num_statements > 0 else 100.0
    c1_branch_pct = (covered_branches / num_branches * 100.0) if num_branches > 0 else 100.0

    # 独立校验 C0 行覆盖率与 C1 分支覆盖率是否双双达标。
    line_ok = c0_line_pct >= min_line_pct
    branch_ok = c1_branch_pct >= min_branch_pct
    status_label = "PASS" if (line_ok and branch_ok) else "FAIL"

    summary = (
        f"  [{status_label}] {package_name:<16} "
        f"C0 行={c0_line_pct:6.2f}% ({covered_lines}/{num_statements}, 要求>={min_line_pct:.1f}%) | "
        f"C1 分支={c1_branch_pct:6.2f}% ({covered_branches}/{num_branches}, 要求>={min_branch_pct:.1f}%)"
    )
    return (line_ok and branch_ok), summary


def main(
    # 可选命令行包名列表（来自 `sys.argv[1:]`）；留空时默认校验全部 3 个 Python 工作区子包。
    argv: list[str] | None = None,
) -> int:
    """入口函数：解析待检查包清单、逐包跑覆盖率并打印统一 C0/C1 门禁结果汇总。"""
    repo_root = compute_repo_root()
    requested = list(sys.argv[1:] if argv is None else argv)
    packages = requested if requested else list(PACKAGE_THRESHOLDS.keys())

    # 提前拦截非法包名，给出清晰错误提示而不是静默跳过。
    unknown = [pkg for pkg in packages if pkg not in PACKAGE_THRESHOLDS]
    if unknown:
        print(
            f"错误：未知的 Python 包名 {unknown}，允许值：{list(PACKAGE_THRESHOLDS.keys())}",
            file=sys.stderr,
        )
        return 2

    all_passed = True
    summaries: list[str] = []
    for pkg in packages:
        min_line, min_branch = PACKAGE_THRESHOLDS[pkg]
        passed, summary = run_package_coverage(repo_root, pkg, min_line, min_branch)
        summaries.append(summary)
        if not passed:
            all_passed = False

    print("\n=== Python C0/C1 双门禁汇总 ===")
    for line in summaries:
        print(line)

    return 0 if all_passed else 1


if __name__ == "__main__":
    raise SystemExit(main())
