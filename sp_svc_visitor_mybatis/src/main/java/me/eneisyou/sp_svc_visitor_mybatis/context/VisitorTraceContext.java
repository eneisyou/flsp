package me.eneisyou.sp_svc_visitor_mybatis.context;

import java.util.UUID;

/**
 * 【L1 文件定位】Java 25 正式特性 {@link ScopedValue} 全链路追踪上下文（取代老式 {@code ThreadLocal}）
 * <p>
 * - 职责：在 HTTP 请求进入 {@code VisitorController#submitMessage} 时把只读 {@code traceId} 放进受控作用域内，
 *   让下游的 {@code VisitorService}、独立审计子事务 {@code VisitorAuditManager} 与领域事件构造都能随时读取追踪码，
 *   不再需要把 {@code traceId} 当成参数在每一层方法签名里来回透传。
 * - 为什么虚拟线程时代必须首选 {@code ScopedValue}（JEP 506）而不是 {@code ThreadLocal}？
 *   <ol>
 *     <li><b>退出花括号即自动清理，彻底杜绝漏删泄漏</b>：{@code ScopedValue} 的生命周期与 {@code where(...).call(...)}
 *         代码块严密一致，不需要在 {@code finally} 里手动清理，绝不会像 {@code ThreadLocal} 那样因忘删引发线程复用串号；</li>
 *     <li><b>只读不可变，海量虚拟线程零拷贝共享</b>：十万条虚拟线程同时运行时不会各自复制沉重的可变哈希表，内存开销极低。</li>
 *   </ol>
 * - 上下游引用：由 {@code VisitorController#submitMessage} 写入追踪码，下游由 {@code VisitorService} 读取后传给
 *   {@code VisitorAuditManager} 写审计表，并装入 {@code VisitorMessageSubmittedEvent} 带到异步虚拟线程输出日志。
 */
public final class VisitorTraceContext {

    /**
     * 声明全局唯一的作用域值键，用于在单次请求作用域内存放当前只读的链路追踪编号。
     * 按照 Java 25 官方规范，它本身只是一把强类型的访问钥匙，必须声明为公开静态不可变常量供全服务共享。
     */
    public static final ScopedValue<String> TRACE_ID = ScopedValue.newInstance();

    // 私有化构造器禁止外部实例化，明确本类只提供静态作用域键与静态辅助方法。
    private VisitorTraceContext() {
    }

    /**
     * 安全获取当前执行作用域里的追踪码；在直接调用业务层的单元测试等非 Web 场景下尚未设置作用域值时，
     * 通过 {@code orElse} 优雅回退为 {@code "local-test"}，不会抛未设置异常。
     */
    public static String currentTraceId() {
        return TRACE_ID.orElse("local-test");
    }

    /**
     * 优先沿用上游网关或前端在 {@code X-Trace-Id} 请求头中传来的追踪编号，若缺失或为空白则生成 8 位随机短追踪码。
     */
    public static String resolveOrGenerate(String headerTraceId) {
        if (headerTraceId != null && !headerTraceId.isBlank()) {
            return headerTraceId.trim();
        }
        return "vis-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
