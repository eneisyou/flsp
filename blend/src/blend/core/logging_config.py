# ==============================================================================
# 【文件定位】blend 上下文链路追踪与结构化日志模块（blend/src/blend/core/logging_config.py）
# ------------------------------------------------------------------------------
# - 所属层级：blend 肖像工坊 -> `core` 公共底座 -> 可观测性日志层（方案 P-A 独立轻量实现，零 `robot/` 依赖）。
# - 【作用与原理】
#   使用 Python 标准库 `contextvars.ContextVar` 在渲染批处理与嵌套函数调用之间安全透传 `trace_id`：
#   1. 类似 Java 25 的 `ScopedValue` / SLF4J MDC，同一调用栈内自动共享编号，嵌套绑定退出时精确还原外层旧值；
#   2. 通过自定义 `logging.Filter`（`_TraceIdFilter`）在每条日志格式化前动态挂载 `record.trace_id`；
#   3. 统一将日志收口到 `jaxp_blend` 命名空间且保证 `configure_logging()` 幂等（重复调用不会刷出多份重复日志）。
# - 【调用链路】
#   * 绑定入口：`blend/src/blend/cli.py`（`avatar` 子命令进入 `with bind_trace_id():`）；
#   * 消费方：`blend/src/blend/avatar/pipeline.py` 使用 `logging.getLogger("jaxp_blend.avatar")` 自动继承过滤与格式；
#   * 单元测试：`blend/vmodel/d_put/test_avatar.py` 校验嵌套还原、默认回退与幂等初始化。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 类型标注风格。
from __future__ import annotations

# 引入 Python 标准日志模块，配置输出格式、级别与自定义过滤器。
import logging

# 引入 UUID 生成器，在未显式传入追踪号时生成短随机编号。
import uuid

# 引入生成器迭代器返回类型，精确标注 `@contextmanager` 生成器函数。
from collections.abc import Iterator

# 引入上下文管理器装饰器，把带 `yield` 的函数转为支持 `with` 语句的资源守卫。
from contextlib import contextmanager

# 引入标准库 `ContextVar`，为异步协程或多线程各自维护相互隔离的链路追踪编号。
from contextvars import ContextVar

# 当前执行上下文私有的链路追踪号变量；在未进入 `bind_trace_id()` 作用域时默认返回 `"local"`。
_TRACE_ID_VAR: ContextVar[str] = ContextVar("jaxp_blend_trace_id", default="local")


def get_trace_id() -> str:
    """【作用与原理】读取当前上下文绑定的 `trace_id`，未显式绑定时返回默认值 `"local"`。"""
    # 直接从当前上下文快照读取 `_TRACE_ID_VAR` 的值。
    return _TRACE_ID_VAR.get()


# 【注解】@contextmanager（来自标准库 `contextlib`）：
#   1. 实际效果：将下面的生成器函数包装为支持 `with bind_trace_id(...):` 的上下文管理器——
#      进入 `with` 时执行到 `yield`，退出 `with`（哪怕中间抛出异常）必执行 `finally` 块恢复旧值；
#   2. 等效写法：手写一个同时实现 `__enter__` 与 `__exit__` 两个魔术方法的类（样板代码多一倍）；
#   3. 选择原因：用单个生成器函数配合 `try ... finally` 表达「设置 -> 使用 -> 必还原」生命周期最简洁清晰。
@contextmanager
def bind_trace_id(
    # 可选的自定义追踪编号（如外部任务 ID）；传 None 或空字符串时自动生成 12 位随机十六进制串。
    trace_id: str | None = None,
) -> Iterator[str]:
    """【作用与原理】在 `with` 作用域内绑定新的 `trace_id`，退出作用域时通过 `Token` 自动恢复外层旧值。"""
    # 若调用方未提供非空追踪号，取 UUIDv4 去掉横杠后的前 12 位十六进制字符作为紧凑可读编号。
    resolved = trace_id or uuid.uuid4().hex[:12]
    # 写入新值并保存还原令牌 `token`，确保多层嵌套 `with` 退出时精准恢复到紧邻的上一层值。
    token = _TRACE_ID_VAR.set(resolved)
    try:
        # 把实际生效的 `resolved` 暴露给 `as` 子句，随后把控制权交回 `with` 块内部业务逻辑。
        yield resolved
    finally:
        # 无论 `with` 块正常结束还是异常中断，强制使用令牌恢复进入前的上下文值（防止追踪号串线泄漏）。
        _TRACE_ID_VAR.reset(token)


class _TraceIdFilter(logging.Filter):
    """【作用与原理】日志过滤器：在每条 `LogRecord` 格式化输出前动态挂载 `record.trace_id` 属性。"""

    def filter(
        # 当前 `_TraceIdFilter` 实例引用。
        self,
        # 待输出的日志记录对象，由 Python `logging` 框架在分发日志时自动传入。
        record: logging.LogRecord,
    ) -> bool:
        # 动态把当前上下文的追踪号写入 `record`，供 Formatter 中的 `%(trace_id)s` 占位符读取。
        record.trace_id = get_trace_id()
        # 始终返回 True，表示仅增强字段而不丢弃任何日志记录。
        return True


def configure_logging(
    # 目标日志输出最低级别，默认 `logging.INFO`（本地排障可传 `logging.DEBUG`）。
    level: int = logging.INFO,
) -> logging.Logger:
    """【作用与原理】初始化 `jaxp_blend` 命名空间根日志记录器（幂等设计，重复调用绝不叠加重复 Handler）。"""
    # 获取 `jaxp_blend` 顶层日志器（子包如 `jaxp_blend.avatar` 的日志会自动向上冒泡至此）。
    root_logger = logging.getLogger("jaxp_blend")
    # 更新最低日志级别（即使已初始化过也允许动态调整级别）。
    root_logger.setLevel(level)
    # 仅在尚未挂载任何输出处理器时创建控制台 Handler，防止多次调用导致同一条日志被重复打印多遍。
    if not root_logger.handlers:
        # 创建默认输出到标准错误流（stderr）的终端日志处理器。
        handler = logging.StreamHandler()
        # 配置包含时间、级别、trace_id、日志名与正文的标准可读输出格式。
        handler.setFormatter(
            logging.Formatter(
                fmt="%(asctime)s [%(levelname)s] [trace=%(trace_id)s] %(name)s - %(message)s",
                datefmt="%H:%M:%S",
            )
        )
        # 在 Handler 上挂载追踪号过滤器，保证所有经过该 Handler 的日志 record 都带有 `trace_id`。
        handler.addFilter(_TraceIdFilter())
        # 将配置好的处理器挂载到根日志器上。
        root_logger.addHandler(handler)
    # 返回已就绪的日志器实例，便于调用方或单元测试直接断言引用一致性。
    return root_logger
