package me.eneisyou.sp_svc_twin_vt.context;

import java.util.UUID;

/**
 * 【L1 文件定位】Java 25 正式特性 {@link ScopedValue} 数字分身全链路追踪上下文（取代传统 {@code ThreadLocal}）
 * <p>
 * - 职责：在 HTTP 请求抵达 {@code TwinController} 入口时，给当前虚拟线程作用域临时挂上本次对话的只读追踪码 {@code traceId}；
 *   此后无论调用链深入到 {@code TwinChatService}、{@code TwinKnowledgeService} 还是 {@code TwinSessionManager}，
 *   都不需要把 {@code traceId} 像接力棒一样一层层塞进方法形参列表，随时可以安全读取当前请求的链路编号。
 * - 为什么在 Java 25 虚拟线程时代必须使用 {@code ScopedValue}（JEP 506 正式转正）而不是老式 {@code ThreadLocal}？
 *   1) <b>彻底根治内存泄漏与线程串号</b>：{@code ThreadLocal} 是可变容器，必须在 {@code finally} 里手工调用 {@code remove()}，
 *      一旦漏写就会导致上下文泄露甚至把 A 用户的追踪信息串给 B 用户；而 {@code ScopedValue} 的有效期严格限定在
 *      {@code ScopedValue.where(...).call(...)} 代码块内，代码块结束瞬间由 JVM 自动清理销毁；
 *   2) <b>天然契合百万级轻量虚拟线程</b>：每个虚拟线程如果都维护一份可写的 {@code ThreadLocal} 哈希表会带来可观的内存开销，
 *      而 {@code ScopedValue} 天生不可变（Immutable），不仅内存占用极低，而且可以零拷贝安全继承给结构化并发子任务！
 * - 上下游引用：
 *   * 写入入口：{@link me.eneisyou.sp_svc_twin_vt.controller.TwinController#chat} 从请求头 {@code X-Trace-Id} 提取或自动生成后挂到当前作用域；
 *   * 消费读取：{@link me.eneisyou.sp_svc_twin_vt.service.TwinChatService#chat} 与 {@link me.eneisyou.sp_svc_twin_vt.manager.TwinSessionManager#recordTurn}
 *     在日志与会话快照中记录当前 {@code traceId}，形成完整的端到端可观测链路。
 */
public final class TwinTraceContext {

    /**
     * 【作用】声明全局唯一的不可变作用域值槽位，用来在单次虚拟线程请求作用域内存放当前链路追踪 ID。
     * 【规范】Java 25 官方要求 {@link ScopedValue} 实例必须声明为 {@code public static final} 常量，供写入方与读取方共享同一个键引用。
     */
    public static final ScopedValue<String> TRACE_ID = ScopedValue.newInstance();

    // 私有化工具类构造器，防止外部误创建多余实例，所有能力统一通过静态常量与静态方法访问
    private TwinTraceContext() {
    }

    /**
     * 【作用】安全读取当前虚拟线程作用域里存放的 {@code traceId}；如果在未经过 Controller 的纯单元测试或后台线程中调用，
     * 则温柔返回默认值 {@code "local-test"}，绝不抛出 {@code NoSuchElementException} 打断业务执行。
     */
    public static String currentTraceId() {
        return TRACE_ID.orElse("local-test");
    }

    /**
     * 【作用】优先复用上游网关或前端透传过来的 {@code X-Trace-Id} 请求头，实现跨服务统一链路串联；若请求头为空则自动生成短随机追踪码。
     */
    public static String resolveOrGenerate(String headerTraceId) {
        if (headerTraceId != null && !headerTraceId.isBlank()) {
            return headerTraceId.trim();
        }
        return "twin-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
