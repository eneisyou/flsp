package me.eneisyou.sp_svc_visitor_mybatis.context;

import java.util.UUID;

/**
 * 【文件定位】Java 25 {@link ScopedValue} 全链路追踪上下文工具类（sp_svc_visitor_mybatis/.../context/VisitorTraceContext.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 请求上下文工具层。
 * - 【作用与原理】
 *   在 HTTP 请求进入 {@code VisitorController#submitMessage} 时，将本次请求的只读追踪编号 {@code traceId} 存入 {@link #TRACE_ID} 作用域中；
 *   作用域内的下游方法（{@code VisitorService}、独立审计子事务 {@code VisitorAuditManager} 以及事件对象构造）都可以随时调用
 *   {@link #currentTraceId()} 直接读取，无需在每一层方法参数列表里层层传递 {@code traceId}。
 * - 【数据流向】
 *   HTTP 请求头 {@code X-Trace-Id}（若缺失则自动生成 {@code vis-xxxxxxxx}）-> {@code VisitorController#submitMessage} 放入 {@code ScopedValue.where(TRACE_ID, traceId)}
 *   -> {@code VisitorService#submitMessage} 读取并传给 {@code VisitorAuditManager} 写入 {@code t_visitor_audit_log.trace_id}
 *   -> 同时装入 {@code VisitorMessageSubmittedEvent} 带入异步虚拟线程打印日志，并随 {@code ApiResponse} 的 {@code trace_id} 字段返回给前端。
 * - 【对比学习】
 *   为什么在 Java 25 虚拟线程环境下应优先使用 {@code ScopedValue}（JEP 506）而不是传统的 {@code ThreadLocal}？
 *   <ol>
 *     <li><b>自动释放不泄漏</b>：{@code ScopedValue} 的存活期严格限定在 {@code where(...).call(...)} 代码块内，退出代码块即自动销毁，
 *         不需要在 {@code finally} 里手写 {@code remove()}，彻底避免线程池复用导致的串号与内存泄漏；</li>
 *     <li><b>只读共享低开销</b>：值一旦设定就不可修改，海量虚拟线程并发运行时无需为每条线程维护厚重的可变映射表。</li>
 *   </ol>
 * - 【避坑提醒】
 *   {@code ScopedValue} 不会自动跨 {@code @Async} 异步线程延续，因此在发布 {@code VisitorMessageSubmittedEvent} 前，
 *   必须在主请求线程先调用 {@link #currentTraceId()} 取出字符串并装进事件对象，再交给异步虚拟线程使用。
 */
public final class VisitorTraceContext {

    // =========================================================================
    // 【分区】一、全局只读作用域键声明
    // =========================================================================

    /**
     * 【作用与原理】声明全局唯一的 {@link ScopedValue} 访问钥匙，用于在单次请求作用域内存放当前链路追踪编号。
     * 【规则级别】[框架强制] 按照 Java 25 官方用法，{@code ScopedValue} 实例本身不包含业务值，只作为强类型键，
     * 必须声明为 {@code public static final} 常量供全服务共享访问。
     */
    public static final ScopedValue<String> TRACE_ID = ScopedValue.newInstance();

    /**
     * 【作用与原理】私有化构造器，禁止外部实例化本工具类，明确它仅提供静态常量与静态辅助方法。
     */
    private VisitorTraceContext() {
    }

    // =========================================================================
    // 【分区】二、追踪编号读取与生成辅助方法
    // =========================================================================

    /**
     * 【作用与原理】安全读取当前执行作用域中的追踪编号；在直接调用业务层的单元测试等非 Web 场景下，
     * 如果外层尚未开启 {@code ScopedValue} 作用域，则通过 {@code orElse("local-test")} 返回默认占位值，避免抛出未设置异常。
     */
    public static String currentTraceId() {
        return TRACE_ID.orElse("local-test");
    }

    /**
     * 【作用与原理】优先沿用上游网关或前端在 {@code X-Trace-Id} 请求头中传入的追踪编号；
     * 若请求头缺失或仅包含空白字符，则自动生成以 {@code vis-} 开头的 8 位随机短追踪编号。
     */
    public static String resolveOrGenerate(String headerTraceId) {
        if (headerTraceId != null && !headerTraceId.isBlank()) {
            return headerTraceId.trim();
        }
        return "vis-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
