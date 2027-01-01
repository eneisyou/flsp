package me.eneisyou.jaxp.svc_twin_vt.context;

// 导入 JDK 标准 UUID 工具类，用于在请求未携带 X-Trace-Id 请求头时生成短随机追踪编号
import java.util.UUID;

/**
 * 【文件定位】Java 25 正式特性 {@link ScopedValue} 请求追踪号上下文工具类（spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/context/TwinTraceContext.java）
 *
 * - 所属层级：后端 AI 数字分身域（虚拟线程路线）-&gt; 线程作用域上下文工具层（{@code context/}）。
 * - 【作用与原理】
 *   当 HTTP 请求进入 {@code TwinController#chat} 时，控制器调用 {@code ScopedValue.where(TwinTraceContext.TRACE_ID, traceId).call(...)}
 *   把本次对话的只读请求追踪号 {@code traceId} 绑定到当前虚拟线程的动态作用域中；
 *   随后整条调用链（{@code TwinChatService} → {@code TwinKnowledgeService} → {@code TwinSessionManager}）都能直接调用 [#currentTraceId()] 读取同一个追踪号，
 *   不必在每个业务方法的参数列表里层层重复传递 {@code traceId}。
 * - 【对比学习】为什么在 Java 25 虚拟线程架构中使用正式定稿的 {@link ScopedValue}（JEP 506，位于 {@code java.lang} 包，无需预览参数）替代传统 {@code ThreadLocal}？
 *   1. <b>作用域结束自动释放，杜绝内存泄漏与串号</b>：{@code ThreadLocal} 是可变槽位，必须在 {@code try/finally} 中手动调用 {@code remove()}，
 *      在线程池复用线程时一旦漏清就会导致内存泄漏，或让下一个请求读到上一个用户的追踪号；
 *      而 {@link ScopedValue} 的绑定生命周期严格限定在 {@code ScopedValue.where(...).call(...)} 代码块内，代码块退出（含抛异常退出）时 JVM 自动解绑；
 *   2. <b>只读不可变，更契合海量虚拟线程</b>：传统 {@code ThreadLocal} 需要为每个线程维护可变哈希表，在大量虚拟线程并发时内存开销较大；
 *      {@link ScopedValue} 绑定后不可变，内存开销更低，且可配合结构化并发安全共享给子任务。
 *   3. 本项目对照组 {@code svc_twin_r4j} 未引入本类，其 {@code TwinSessionSnapshot} 也不含 {@code lastTraceId} 字段，以便两套模块形成清晰对照。
 * - 【多对多关联文件】
 *   * 写入绑定方：
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/controller/TwinController.java}（{@code chat()} 入口解析 {@code X-Trace-Id} 并绑定作用域）
 *     - {@code spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtChatServiceTest.java}（单元测试显式绑定 {@code TRACE_ID}）
 *   * 读取消费方：
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinChatService.java}（写入对话调试日志与降级告警）
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java}（写入熔断降级与清缓存日志）
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/manager/TwinSessionManager.java}（写入 Redis 会话快照的 {@code lastTraceId} 字段与异常告警）
 *   * 姐妹模块对照实现：{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/context/VisitorTraceContext.java}
 */
// 作用：声明为 final 工具类，禁止被继承扩展，所有能力均通过静态常量与静态方法对外提供。
public final class TwinTraceContext {

    // =========================================================================
    // 【分区】全局 ScopedValue 绑定键常量与私有构造器
    // =========================================================================

    /**
     * 【作用与原理】声明全局唯一的不可变 {@link ScopedValue} 键实例，用于在单次虚拟线程请求作用域内承载字符串形式的链路追踪号。
     * 【规则级别】《工程规范》 Java 25 官方要求将 {@link ScopedValue} 键声明为 {@code public static final} 常量，
     *   保证入口绑定方（{@code TwinController}）与所有下游读取方引用的是同一个不可变键对象。
     */
    // 作用：调用 JDK 25 标准工厂方法创建新的 ScopedValue 实例（java.lang.ScopedValue 无需显式 import）。
    public static final ScopedValue<String> TRACE_ID = ScopedValue.newInstance();

    // 作用：私有化无参构造器，防止外部代码误执行 new TwinTraceContext() 创建无意义实例。
    private TwinTraceContext() {
    }

    // =========================================================================
    // 【分区】安全读取与请求头解析静态方法
    // =========================================================================

    /**
     * 【作用与原理】从当前线程的 {@link ScopedValue} 作用域中安全读取本次请求的 {@code traceId}；
     * 当代码在未经过 {@code TwinController} 的纯单元测试、后台事件监听线程（如 {@code @EventListener}）中执行而未绑定作用域时，
     * 通过 {@code orElse("local-test")} 返回兜底值，避免 {@code TRACE_ID.get()} 抛出 {@code NoSuchElementException}。
     *
     * @return 当前请求绑定的链路追踪号；未绑定时返回固定默认字符串 {@code "local-test"}
     */
    public static String currentTraceId() {
        // 读取当前线程作用域内的绑定值；若当前不在 ScopedValue.where(TRACE_ID, ...) 作用域中，则安全回退为 "local-test"
        return TRACE_ID.orElse("local-test");
    }

    /**
     * 【作用与原理】决定本次请求使用的追踪号：如果上游反向代理、网关或调用方已在 HTTP 请求头 {@code X-Trace-Id} 中传入非空值，
     * 则去除首尾空格后直接沿用（串联全链路日志）；否则自动生成一个以 {@code twin-} 开头加 8 位随机十六进制字符的短追踪号。
     *
     * @param headerTraceId 来自 {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/controller/TwinController.java} 中
     *                      {@code httpRequest.getHeader("X-Trace-Id")} 读取的原始 HTTP 请求头值，允许为 {@code null} 或空白字符串
     * @return 去除首尾空格后的上游追踪号，或新生成的 {@code twin-xxxxxxxx} 格式短追踪号
     */
    public static String resolveOrGenerate(
            // 参数含义：从 HTTP 请求头 X-Trace-Id 读取的外部链路追踪号，允许为空（由 controller/TwinController.java#chat 传入）
            String headerTraceId
    ) {
        // 若调用方显式传入了非空白追踪号，则去掉首尾空白字符并直接沿用，保证与前端或网关日志一致
        if (headerTraceId != null && !headerTraceId.isBlank()) {
            return headerTraceId.trim();
        }
        // 未传入时生成随机 UUID 并截取前 8 位拼接 "twin-" 前缀，便于日志中快速识别数字分身域请求
        return "twin-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
