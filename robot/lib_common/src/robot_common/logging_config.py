# ==============================================================================
# 【文件定位】上下文链路追踪与结构化日志模块（robot/lib_common/src/robot_common/logging_config.py）
# ------------------------------------------------------------------------------
# - 所属层级：纯 Python 公共库 -> 可观测性基础设施层。
# - 【作用与原理】
#   使用 Python 标准库 `contextvars.ContextVar` 在同步函数、协程与嵌套调用间安全传递 `trace_id`，
#   并结合自定义 `logging.Filter` 自动把当前 `trace_id` 写入每条日志记录，使 Blender 资产流水线、
#   MuJoCo 模型体检与 Colab 远端训练日志都能按单次执行编号串联排查。
# - 【调用链路】
#   * 入口绑定与初始化方：`blend/src/blend/cli.py` 与
#     `robot/duckrl/src/duckrl/cli.py` 在 CLI 命令入口调用 `configure_logging()` 与 `bind_trace_id()`；
#   * 单元测试方：`robot/lib_common/vmodel/d_put/test_math3d_and_manifest.py` 验证 `bind_trace_id` 嵌套还原行为。
# - 【对比学习】
#   本模块的 `ContextVar` + `Token` 自动还原机制，与后端 Java 25 的 `ScopedValue`
#   （见 `spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/context/TwinTraceContext.java`、
#   `spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/context/VisitorTraceContext.java`
#   与 `spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/context/VisitorTraceContext.java`）
#   设计思路完全对称：作用域结束时强制恢复外层绑定，避免 `threading.local` 在异步切换或线程复用时串号。
# ==============================================================================

# 延迟求值类型注解（PEP 563），统一现代 Python 3.13 联合类型与泛型标注风格。
from __future__ import annotations

# 引入 Python 标准日志框架，配置全仓统一的 `jaxp_robot` 根日志记录器与控制台输出格式。
import logging

# 引入标准 UUID 生成器，在调用方未指定 `trace_id` 时生成 12 位随机十六进制短编号。
import uuid

# 引入 `Iterator` 抽象基类，用于精确标注 `@contextmanager` 生成器函数的返回类型。
from collections.abc import Iterator

# 引入 `contextmanager` 装饰器，将带 `yield` 的生成器函数转为支持 `with` 语句的上下文管理器。
from contextlib import contextmanager

# 引入 `ContextVar`，提供线程安全且协程隔离的上下文局部变量存储。
from contextvars import ContextVar

# 【作用与原理】声明属于当前执行上下文的私有 `trace_id` 变量；未进入 `bind_trace_id` 作用域时默认返回 `"local"`。
_TRACE_ID_VAR: ContextVar[str] = ContextVar("jaxp_robot_trace_id", default="local")


def get_trace_id() -> str:
    """【作用与原理】读取当前调用链路的 `trace_id`（若尚未绑定则返回默认值 `"local"`）。"""
    # 直接从当前上下文槽位取值，供 `_TraceIdFilter.filter` 与单元测试读取。
    return _TRACE_ID_VAR.get()


# 【注解】@contextmanager（来自标准库 `contextlib`）：
#   1. 实际效果：将单个 `yield` 的生成器函数包装为实现 `__enter__` / `__exit__` 协议的上下文管理器，
#      进入 `with bind_trace_id(...) as tid:` 时执行 `yield` 之前的代码并返回 `resolved`，
#      退出 `with` 块（即使中途抛出异常）时必然执行 `finally` 中的还原语句；
#   2. 等效写法：手写一个包含 `__init__`、`__enter__`（调 `set`）和 `__exit__`（调 `reset`）的类；
#   3. 选择原因：用 6 行 `try / yield / finally` 就能保证令牌绝不泄漏，代码比手写协议类更紧凑直观。
@contextmanager
def bind_trace_id(
    # 可选的自定义追踪编号；来自 CLI 或测试调用方，传 `None` 或空字符串时自动生成 12 位随机十六进制串。
    trace_id: str | None = None,
) -> Iterator[str]:
    """【作用与原理】在 `with` 作用域内绑定新的 `trace_id`，退出作用域时通过 `Token` 自动还原外层旧值。"""
    # 若调用方未提供非空追踪号，则截取 UUID4 的前 12 位十六进制字符作为简短唯一的本次执行编号。
    resolved = trace_id or uuid.uuid4().hex[:12]
    # 写入当前上下文并保存回滚令牌 `token`，以便嵌套作用域退出时精确恢复外层原来的值。
    token = _TRACE_ID_VAR.set(resolved)
    try:
        # 将生效中的追踪编号暴露给 `with bind_trace_id(...) as current:` 的 `as` 目标变量。
        yield resolved
    finally:
        # 无论 `with` 块正常结束还是抛出异常，都强制用 `token` 还原上一层 `trace_id`，绝不污染后续调用。
        _TRACE_ID_VAR.reset(token)


class _TraceIdFilter(logging.Filter):
    """【作用与原理】标准日志过滤器：在每条 `LogRecord` 格式化输出前动态挂载 `record.trace_id` 属性。"""

    def filter(
        # 当前过滤器实例引用，由标准库 `logging.Handler` 在分发日志记录时自动传入。
        self,
        # 待输出的单条日志记录对象，由 `logging.Logger` 创建并传入。
        record: logging.LogRecord,
    ) -> bool:
        # 从当前上下文读取最新 `trace_id` 写入日志记录，供下方 `%(trace_id)s` 格式占位符读取。
        record.trace_id = get_trace_id()
        # 始终返回 `True` 表示不拦截任何日志，本过滤器只负责注入追踪字段。
        return True


def configure_logging(
    # 目标日志输出级别（如 `logging.INFO`、`logging.DEBUG`）；来自各子项目 CLI 启动参数，默认 `logging.INFO`。
    level: int = logging.INFO,
) -> logging.Logger:
    """【作用与原理】初始化全仓统一格式的 `jaxp_robot` 根日志记录器（幂等设计，多次调用不会重复叠加 Handler）。"""
    # 获取命名空间为 `"jaxp_robot"` 的根日志记录器，全仓各业务模块使用 `"jaxp_robot.<子模块>"` 继承此配置。
    root_logger = logging.getLogger("jaxp_robot")
    # 动态更新日志级别（即使 Handler 已初始化，二次调用也能即时调整输出详细程度）。
    root_logger.setLevel(level)
    # 幂等守卫：仅当尚未挂载任何 Handler 时才新建控制台输出器，防止重复调用造成同一条日志打印多遍。
    if not root_logger.handlers:
        # 创建输出到标准错误流 `stderr` 的流式处理器。
        handler = logging.StreamHandler()
        # 配置包含时间、级别、链路追踪号、模块名与消息正文的统一格式模板。
        handler.setFormatter(
            logging.Formatter(
                fmt="%(asctime)s [%(levelname)s] [trace=%(trace_id)s] %(name)s - %(message)s",
                datefmt="%H:%M:%S",
            )
        )
        # 挂载自定义追踪号过滤器，确保格式模板中的 `%(trace_id)s` 字段永远存在而不抛 `KeyError`。
        handler.addFilter(_TraceIdFilter())
        # 将配置好的处理器注册到 `jaxp_robot` 根日志记录器。
        root_logger.addHandler(handler)
    # 返回根日志记录器实例，方便调用方直接使用或链式检查。
    return root_logger
