package me.eneisyou.sp_svc_twin_vt.context;

import java.util.UUID;

/**
 * 【文件定位】Java 25 正式特性 {@link ScopedValue} 全链路追踪上下文（sp_svc_twin_vt/.../context/TwinTraceContext.java）
 * <p>
 * - 所属层级：后端通用上下文工具层（context/）。
 * - 【作用与原理】
 *   当 HTTP 请求进入 {@code TwinController} 时，把本次对话的只读请求追踪号 {@code traceId} 放进当前虚拟线程的 {@link ScopedValue} 作用域中；
 *   随后整条调用链（{@code TwinChatService} → {@code TwinKnowledgeService} → {@code TwinSessionManager}）都可以直接调用
 *   {@link #currentTraceId()} 读取同一个追踪号，无需在每个业务方法上层层多传一个 {@code traceId} 形参。
 * - 【对比学习】为什么在 Java 25 虚拟线程时代要用正式转正的 {@code ScopedValue}（JEP 506）替代老式 {@code ThreadLocal}？
 *   <ul>
 *     <li><b>自动清理、彻底杜绝内存泄漏和串号</b>：{@code ThreadLocal} 是可变容器，用完必须在 {@code finally} 里手工调用 {@code remove()}，
 *         在线程池复用场景下一旦漏写就会内存泄漏，甚至把 A 用户的追踪信息串给 B 用户；而 {@code ScopedValue} 的生命周期严格限定在
 *         {@code ScopedValue.where(...).call(...)} 代码块之内，代码块退出瞬间 JVM 自动销毁，不可能忘记清理；</li>
 *     <li><b>天然适合高并发虚拟线程</b>：百万级虚拟线程如果各自维护一份可写 {@code ThreadLocal} 哈希表开销很大，
 *         而 {@code ScopedValue} 天生只读不可变，内存占用极低，还能零拷贝地安全传递给结构化并发子任务。</li>
 *   </ul>
 * - 【调用链路】
 *   写入入口：{@link me.eneisyou.sp_svc_twin_vt.controller.TwinController#chat} 解析 {@code X-Trace-Id} 请求头后写入作用域 →
 *   读取消费：{@link me.eneisyou.sp_svc_twin_vt.service.TwinChatService#chat}、{@link me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService}
 *   与 {@link me.eneisyou.sp_svc_twin_vt.manager.TwinSessionManager#recordTurn} 直接读取并写入日志与 Redis 会话快照。
 */
public final class TwinTraceContext {

    // =========================================================================
    // 【分区】全局 ScopedValue 槽位与防实例化构造器
    // =========================================================================

    /**
     * 【作用与原理】声明全局唯一的不可变作用域值槽位，用来在单次虚拟线程请求作用域内存放当前请求的链路追踪号。
     * 【规则级别】[工程规范] Java 25 官方推荐把 {@link ScopedValue} 实例声明为 {@code public static final} 常量，
     * 让入口写入方和下游读取方共享同一个不可变键引用。
     */
    public static final ScopedValue<String> TRACE_ID = ScopedValue.newInstance();

    // 私有化工具类构造器，禁止外部误创建对象，统一通过静态常量与静态方法访问
    private TwinTraceContext() {
    }

    // =========================================================================
    // 【分区】安全读取与请求头解析方法
    // =========================================================================

    /**
     * 【作用与原理】安全读取当前虚拟线程作用域中的 {@code traceId}；
     * 如果在未经过控制器的纯单元测试或后台线程里调用（作用域未设置值），则返回默认值 {@code "local-test"}，
     * 绝不会抛出 {@code NoSuchElementException} 打断正常业务。
     */
    public static String currentTraceId() {
        return TRACE_ID.orElse("local-test");
    }

    /**
     * 【作用与原理】优先沿用上游网关或前端传来的 {@code X-Trace-Id} 请求头，把跨服务日志串联起来；
     * 如果调用方没有传这个请求头，则自动生成一个 {@code twin-xxxxxxxx} 格式的短随机追踪号。
     */
    public static String resolveOrGenerate(String headerTraceId) {
        if (headerTraceId != null && !headerTraceId.isBlank()) {
            return headerTraceId.trim();
        }
        return "twin-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
