# ==============================================================================
# 【文件定位】blend 肖像工坊单包 C0/C1 覆盖率双门禁执行器（blend/vmodel/d_put/pytest/check_coverage.py）
# ------------------------------------------------------------------------------
# - 所属层级：`blend/vmodel/d_put/pytest/` -> 与 Spring JaCoCo（`spring/pom.xml`）、
#   React Vitest V8（`react/package.json`）及 Robot 门禁（`robot/vmodel/d_put/pytest/check_coverage.py`）完全对称。
# - 【作用与原理】
#   `coverage.py` 自带的 `--cov-fail-under` 只能校验「行 + 分支合并后的总百分比」，无法像日本 SIer
#   现场要求的那样把 C0（命令/行覆盖率）与 C1（分支覆盖率）分开各自卡点。本脚本：
#   1. 将 `.coverage` 数据文件及 HTML/XML/JSON 报告统一收敛至 `blend/vmodel/d_put/coverage/`；
#   2. 仅运行标记排除 `bpy` 后的纯 CPU 单元测试（确保无 GPU 的 CI 秒级跑通）；
#   3. 解析 `coverage.json`，分别独立核验 **C0 >= 80.0%** 与 **C1 >= 70.0%**，任一项未达标即返回非零退出码。
# - 【调用链路】
#   * 本地执行：`cd blend && uv run --no-sync python vmodel/d_put/pytest/check_coverage.py`
#   * CI 执行：`.github/workflows/put.yml` -> `blend-put-ut` 任务
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入 JSON 解析器，读取 `pytest-cov` 生成的 `coverage.json` 精确分子/分母统计。
import json

# 引入操作系统环境变量访问模块，用于把 `COVERAGE_FILE` 定向到独立报告目录。
import os

# 引入子进程执行模块，在当前虚拟环境解释器下调用 `python -m pytest`。
import subprocess

# 引入 `sys.executable` 与标准错误流 `sys.stderr`，确保始终复用当前激活的 `blend/.venv` 解释器。
import sys

# 引入跨平台路径对象 `Path`，安全计算 `blend/` 根目录与报告输出路径。
from pathlib import Path

# 日本 SIer 一般业务代码基准阈值：C0 命令/行覆盖率最低 80.0%。
MIN_LINE_PCT = 80.0
# 日本 SIer 一般业务代码基准阈值：C1 分支覆盖率最低 70.0%。
MIN_BRANCH_PCT = 70.0


def compute_project_root() -> Path:
    """根据当前脚本固定位置（`blend/vmodel/d_put/pytest/check_coverage.py`）向上 4 层定位 `blend/` 根目录。"""
    # parents[0]=pytest, parents[1]=d_put, parents[2]=vmodel, parents[3]=blend/ 项目根目录。
    return Path(__file__).resolve().parents[3]


def main() -> int:
    """执行 `blend/vmodel/d_put/` 轻量单测，输出独立报告并严格校验 C0/C1 双门禁。"""
    # 计算 `blend/` 项目根目录绝对路径。
    project_root = compute_project_root()
    # 定位被统计覆盖率的生产源码包目录（`blend/src/blend`）。
    src_dir = project_root / "src" / "blend"
    # 定位 PUT 单元测试用例目录（`blend/vmodel/d_put`）。
    put_dir = project_root / "vmodel" / "d_put"
    # 定位覆盖率报告集中输出目录（已被根目录 `.gitignore` 排除，CI 中通过 Artifact 上传）。
    cov_dir = put_dir / "coverage"
    # 递归创建报告目录（已存在时幂等跳过）。
    cov_dir.mkdir(parents=True, exist_ok=True)

    # 预先定义 JSON/XML/HTML 三种报告路径及原始 SQLite 数据文件 `.coverage` 路径。
    json_report = cov_dir / "coverage.json"
    xml_report = cov_dir / "coverage.xml"
    html_dir = cov_dir / "html"
    data_file = cov_dir / ".coverage"

    # 拷贝当前环境变量并把 `COVERAGE_FILE` 指向报告目录，避免在 `blend/` 根残留隐藏 `.coverage` 文件。
    env = os.environ.copy()
    env["COVERAGE_FILE"] = str(data_file)

    # 组装 `pytest-cov` 执行命令：排除需要真实 Blender 的 `bpy` 用例，并强制开启分支统计（`--cov-branch`）。
    cmd = [
        sys.executable,
        "-m",
        "pytest",
        "-m",
        "not bpy",
        str(put_dir),
        f"--cov={src_dir}",
        "--cov-branch",
        f"--cov-config={project_root / 'pyproject.toml'}",
        "--cov-report=term-missing",
        f"--cov-report=html:{html_dir}",
        f"--cov-report=xml:{xml_report}",
        f"--cov-report=json:{json_report}",
    ]

    # 打印当前校验包与双门禁阈值提示，便于在本地与 CI 日志中快速检索。
    print(
        f"\n=== [Blend PUT 覆盖率] jaxp-blend（门禁：C0 行 >= {MIN_LINE_PCT:.1f}%，C1 分支 >= {MIN_BRANCH_PCT:.1f}%）==="
    )
    # 在 `blend/` 目录下执行 Pytest 子进程，实时透传输出。
    result = subprocess.run(cmd, cwd=project_root, env=env, check=False)
    # 若任一单元测试本身失败，直接返回原退出码阻断门禁。
    if result.returncode != 0:
        print(f"blend: pytest 执行失败（退出码 {result.returncode}）", file=sys.stderr)
        return result.returncode

    # 防御性检查 JSON 报告是否已落盘，避免配置变更导致静默漏检。
    if not json_report.is_file():
        print(f"blend: 未生成预期覆盖率 JSON 报告 {json_report}", file=sys.stderr)
        return 1

    # 读取 `coverage.json` 中的汇总节点 `totals`。
    totals = json.loads(json_report.read_text(encoding="utf-8")).get("totals", {})
    # 提取总可执行语句数、已覆盖语句数、总分支数与已覆盖分支数。
    num_statements = int(totals.get("num_statements", 0))
    covered_lines = int(totals.get("covered_lines", 0))
    num_branches = int(totals.get("num_branches", 0))
    covered_branches = int(totals.get("covered_branches", 0))

    # 计算 C0 与 C1 百分比；分母为 0 时视为 100% 避免除零异常。
    c0_line_pct = (covered_lines / num_statements * 100.0) if num_statements > 0 else 100.0
    c1_branch_pct = (covered_branches / num_branches * 100.0) if num_branches > 0 else 100.0
    # 必须同时满足 C0 与 C1 两个独立下限才判定 PASS。
    passed = c0_line_pct >= MIN_LINE_PCT and c1_branch_pct >= MIN_BRANCH_PCT
    status_label = "PASS" if passed else "FAIL"

    # 打印对齐格式的双门禁汇总结果行。
    print("\n=== Blend C0/C1 双门禁汇总 ===")
    print(
        f"  [{status_label}] jaxp-blend       "
        f"C0 行={c0_line_pct:6.2f}% ({covered_lines}/{num_statements}, 要求>={MIN_LINE_PCT:.1f}%) | "
        f"C1 分支={c1_branch_pct:6.2f}% ({covered_branches}/{num_branches}, 要求>={MIN_BRANCH_PCT:.1f}%)"
    )
    # 通过返回退出码 0，未达标返回 1 使 CI 红灯阻断合入。
    return 0 if passed else 1


# 允许通过 `python vmodel/d_put/pytest/check_coverage.py` 直接作为脚本入口运行。
if __name__ == "__main__":
    raise SystemExit(main())
