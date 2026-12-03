package me.eneisyou.sp_svc_visitor_jpa.context;

import java.util.UUID;

/**
 * 【L1 文件定位】Java 25 正式特性 {@link ScopedValue} 全链路追踪上下文（取代老式 {@code ThreadLocal}）
 * <p>
 * - 职责：在一次 HTTP 请求进入 {@code VisitorController#submitMessage} 时，把本次请求的只读 {@code traceId}
 *   放进受控作用域中；之后整个调用链里的 {@code VisitorService}、独立事务审计 {@code VisitorAuditManager}
 *   以及领域事件构造都可以随时读取这份 {@code traceId}，完全不需要在每个方法形参列表里层层透传字符串参数。
 * - 为什么进入 Java 25 虚拟线程时代后，应该优先选 {@code ScopedValue}（JEP 506 正式转正）而不是老式 {@code ThreadLocal}？
 *   <ol>
 *     <li><b>彻底告别忘写清理导致的内存泄漏和串号</b>：传统 {@code ThreadLocal} 必须手动在 {@code finally} 里调用
 *         {@code remove()}，一旦漏写，复用线程时下一位访客就会读到上一位访客的脏数据；而 {@code ScopedValue}
 *         的存活期被语法块 {@code ScopedValue.where(...).call(...)} 死死框住，代码一走出花括号就自动清空回收。</li>
 *     <li><b>虚拟线程下内存占用极低</b>：如果系统同时运行十万条虚拟线程，每条都复制一份可修改的 {@code ThreadLocal}
 *         哈希表会迅速吃光堆内存；{@code ScopedValue} 天生只读不可改，父子任务之间可以直接零拷贝安全共享。</li>
 *   </ol>
 * - 上下游引用：入口由 {@code VisitorController#submitMessage} 写入当前请求追踪码，下游由 {@code VisitorService}
 *   读取后一方面传给 {@code VisitorAuditManager} 落入审计表，另一方面装进 {@code VisitorMessageSubmittedEvent} 带去异步虚拟线程。
 */
public final class VisitorTraceContext {

    /**
     * 声明全局唯一的只读作用域值槽位，用来在单次请求执行期间安全存放当前链路追踪编号。
     * 按照 Java 25 官方约定，ScopedValue 实例本身不包含数据，只是一个强类型的访问钥匙，必须声明为公开静态不可变常量。
     */
    public static final ScopedValue<String> TRACE_ID = ScopedValue.newInstance();

    // 私有化无参构造器，明确告知团队成员这是纯静态工具类，不应该通过 new 去创建无意义的对象实例。
    private VisitorTraceContext() {
    }

    /**
     * 安全读取当前执行作用域里存放的链路追踪编号；如果在脱离 HTTP 请求的场景（比如直接调用业务层的单元测试）
     * 中尚未设置追踪码，就自动回退到默认值 {@code "local-test"}，避免直接调用 {@code get()} 抛出未设置异常。
     */
    public static String currentTraceId() {
        return TRACE_ID.orElse("local-test");
    }

    /**
     * 决定本次请求最终使用的链路追踪编号：优先沿用上游网关或前端通过 {@code X-Trace-Id} 请求头传过来的编号，
     * 方便全链路跨服务串联日志；如果前端没传或传了纯空白字符，就当场生成一段带 {@code vis-} 前缀的 8 位随机短码。
     */
    public static String resolveOrGenerate(String headerTraceId) {
        if (headerTraceId != null && !headerTraceId.isBlank()) {
            return headerTraceId.trim();
        }
        return "vis-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
