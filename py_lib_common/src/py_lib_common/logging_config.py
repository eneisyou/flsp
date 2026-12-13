# ==============================================================================
# 【文件定位】上下文链路追踪与结构化日志模块（py_lib_common/src/py_lib_common/logging_config.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共库 -> 可观测性基础设施。
# - 【作用与原理】
#   使用 Python 标准库 `contextvars.ContextVar` 在同步函数、协程与子流程间安全传递 `trace_id`，
#   让 Blender 资产批处理日志、MuJoCo 体检日志和 Colab 远端训练日志都能按单次执行编号串联追踪。
# - 【对比学习】
#   本模块的 `ContextVar` + `contextmanager` 用法，与后端 `sp_svc_twin_vt` / `sp_svc_visitor_jpa`
#   中的 **Java 25 `ScopedValue`** 理念完全对称：作用域结束时通过 `Token` 自动恢复旧值，
#   避免传统 `threading.local` 在异步任务切换或线程复用时串号污染。
# ==============================================================================

from __future__ import annotations

import logging
import uuid
from collections.abc import Iterator
from contextlib import contextmanager
from contextvars import ContextVar

# 【作用与原理】声明只属于当前执行上下文的 trace_id 变量，默认值为 "local"
_TRACE_ID_VAR: ContextVar[str] = ContextVar("flsp_trace_id", default="local")


def get_trace_id() -> str:
    """【作用与原理】读取当前调用链路的 `trace_id`。"""
    return _TRACE_ID_VAR.get()


@contextmanager
def bind_trace_id(trace_id: str | None = None) -> Iterator[str]:
    """【作用与原理】在 `with` 作用域内绑定新的 `trace_id`，退出作用域时自动还原上一层上下文。"""
    resolved = trace_id or uuid.uuid4().hex[:12]
    token = _TRACE_ID_VAR.set(resolved)
    try:
        yield resolved
    finally:
        _TRACE_ID_VAR.reset(token)


class _TraceIdFilter(logging.Filter):
    """【作用与原理】在每条日志记录发出前自动注入 `record.trace_id` 字段。"""

    def filter(self, record: logging.LogRecord) -> bool:
        record.trace_id = get_trace_id()
        return True


def configure_logging(level: int = logging.INFO) -> logging.Logger:
    """【作用与原理】初始化全仓统一格式的 Python 日志输出（幂等，重复调用不会叠加 Handler）。"""
    root_logger = logging.getLogger("flsp_py")
    root_logger.setLevel(level)
    if not root_logger.handlers:
        handler = logging.StreamHandler()
        handler.setFormatter(
            logging.Formatter(
                fmt="%(asctime)s [%(levelname)s] [trace=%(trace_id)s] %(name)s - %(message)s",
                datefmt="%H:%M:%S",
            )
        )
        handler.addFilter(_TraceIdFilter())
        root_logger.addHandler(handler)
    return root_logger
