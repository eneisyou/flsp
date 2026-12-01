package me.eneisyou.sp_svc_visitor.context;

import java.util.UUID;

/**
 * 【L1 文件定位】Java 25 正式特性 {@link ScopedValue} 全链路追踪上下文（取代老式 {@code ThreadLocal}）
 * <p>
 * - 职责：在一次 HTTP 请求进入 {@code VisitorController} 时绑定只读的 {@code traceId}，
 *   无需在所有 Service/辅助方法签名中层层传递 {@code traceId} 参数，即可在任意深层调用与异步事件中读取。
 * - 为什么在 Java 25 虚拟线程时代必须优先用 {@code ScopedValue}（JEP 506 正式转正）而不是 {@code ThreadLocal}？
 *   <ol>
 *     <li><b>防内存泄漏</b>：{@code ThreadLocal} 需要手动在 {@code finally} 中调用 {@code remove()}，漏写会在线程池中造成串号与内存泄漏；
 *         {@code ScopedValue} 的生命周期严格绑定在 {@code where(...).call(...)} 代码块内，出作用域自动解绑回收！</li>
 *     <li><b>极低内存开销</b>：百万级虚拟线程若每个都拷贝一份可写 {@code ThreadLocal} Map 内存会爆炸；
 *         {@code ScopedValue} 天生不可变（Immutable），可被子虚拟线程零拷贝共享！</li>
 *   </ol>
 * - 上下游引用：
 *   * 绑定方：{@code VisitorController#submitMessage}；
 *   * 消费方：{@code VisitorService#submitMessage} -> 装入 {@code VisitorMessageSubmittedEvent} -> {@code VisitorEventPublisher} 日志输出。
 */
public final class VisitorTraceContext {

    /**
     * 【作用】声明不可变的作用域值键（等价于声明一个强类型的只读上下文槽位）。
     * 【性质】[Java 25 正式 API] 必须声明为 {@code public static final}，全局仅需唯一实例。
     */
    public static final ScopedValue<String> TRACE_ID = ScopedValue.newInstance();

    // 【规范】私有构造器防止工具类被意外实例化（全部能力均通过静态常量与静态方法暴露）
    private VisitorTraceContext() {
    }

    /**
     * 【作用】读取当前作用域绑定的 Trace ID；若在非 Web 场景（如直接调用 Service 的单元测试）未绑定则返回 {@code "local-test"}。
     * 【原理】{@code orElse(...)} 是 {@link ScopedValue} 提供的安全读取 API，避免未绑定时抛 {@code NoSuchElementException}。
     */
    public static String currentTraceId() {
        return TRACE_ID.orElse("local-test");
    }

    /**
     * 【作用】优先复用网关/前端透传的 {@code X-Trace-Id} 请求头，缺失时生成短随机 8 位追踪码。
     */
    public static String resolveOrGenerate(String headerTraceId) {
        if (headerTraceId != null && !headerTraceId.isBlank()) {
            return headerTraceId.trim();
        }
        return "vis-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
