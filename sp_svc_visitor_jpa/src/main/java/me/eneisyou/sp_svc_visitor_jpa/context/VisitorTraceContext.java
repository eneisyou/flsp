package me.eneisyou.sp_svc_visitor_jpa.context;

import java.util.UUID;

/// 【文件定位】基于 Java 25 [ScopedValue] 的请求追踪编号上下文工具类（sp_svc_visitor_jpa/.../context/VisitorTraceContext.java）
///
/// - 所属层级：访客互动域模块（纯 JPA 对照组） -> 请求上下文层。
/// - 【作用与原理】
///   在一次 HTTP 提交留言请求进入 `VisitorController#submitMessage` 时，将本次请求的只读追踪编号 `traceId`
///   放入 `ScopedValue` 作用域中；在作用域内部调用的 `VisitorService` 可以直接通过 [#currentTraceId()]
///   读取到同一个 `traceId`，既传给 `VisitorAuditManager` 写入数据库审计表，又装进 `VisitorMessageSubmittedEvent`
///   带往异步虚拟线程，无需在所有业务方法的参数列表里层层手动传递追踪编号。
/// - 【数据流向】
///   HTTP 请求头 `X-Trace-Id`（若缺失则生成 `vis-xxxxxxxx`）
///   -> `VisitorController#submitMessage` 调用 `ScopedValue.where(TRACE_ID, traceId).call(...)`
///   -> `VisitorService#submitMessage` 调用 [#currentTraceId()] 读取
///   -> 一路传入 `VisitorAuditManager#recordAudit` 写入 `t_visitor_audit_log.trace_id`，
///      另一路装入 `VisitorMessageSubmittedEvent` 交给 `VisitorEventPublisher` 在异步虚拟线程打印日志，
///      同时作为 `ApiResponse.trace_id` 返回给前端。
/// - 【对比学习】为什么在 Java 25 虚拟线程场景下，优先使用 `ScopedValue`（JEP 506 正式特性）而不是传统 `ThreadLocal`？
///   1. 自动清理不泄漏：传统 `ThreadLocal` 必须在 `finally` 块里手动调用 `remove()`，一旦漏写就会在线程复用时
///      把上一位访客的追踪编号串给下一位访客；`ScopedValue` 的生命周期严格限定在 `where(...).call(...)` 代码块内，
///      走出代码块立即自动清空回收。
///   2. 虚拟线程下内存更省：如果系统同时存在数万条虚拟线程，每条线程都维护可变的 `ThreadLocal` 哈希表会明显增加内存开销；
///      `ScopedValue` 天然只读不可改，父子任务之间可以安全共享而不必拷贝。
/// - 【避坑提醒】
///   `ScopedValue` 不会自动跨 Spring 的 `@Async` 独立虚拟线程传播，因此 `VisitorService` 在发布领域事件前，
///   必须先在当前请求线程内调用 [#currentTraceId()] 取出字符串并作为字段写入 `VisitorMessageSubmittedEvent`。
public final class VisitorTraceContext {

    /// 【作用与原理】全局唯一的只读作用域值槽位，用于在单次请求作用域内存放当前链路追踪编号。
    /// 【规则级别】《工程规范》 `ScopedValue` 对象本身不保存具体数据，只是读取和设置当前作用域值的强类型钥匙，
    /// 应按照 JDK 官方推荐声明为 `public static final` 常量。
    public static final ScopedValue<String> TRACE_ID = ScopedValue.newInstance();

    // 【作用与原理】私有化无参构造器，防止外部代码误用 new 实例化这个纯静态工具类。
    private VisitorTraceContext() {
    }

    /// 【作用与原理】安全读取当前执行作用域内的链路追踪编号；如果在非 HTTP 请求场景（例如直接调用业务层的单元测试）
    /// 中尚未进入 `ScopedValue` 作用域，则自动回退到默认值 `"local-test"`，避免调用 `get()` 抛出 `NoSuchElementException`。
    public static String currentTraceId() {
        return TRACE_ID.orElse("local-test");
    }

    /// 【作用与原理】解析本次请求最终使用的链路追踪编号：如果上游网关或前端通过 `X-Trace-Id` 请求头传入了非空值，
    /// 就去除首尾空白后原样沿用，方便跨服务串联排查日志；如果未传或全为空白，则当场生成带 `vis-` 前缀的 8 位短随机编号。
    public static String resolveOrGenerate(String headerTraceId) {
        if (headerTraceId != null && !headerTraceId.isBlank()) {
            return headerTraceId.trim();
        }
        return "vis-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
