// 声明本工具类所属包路径，位于纯 MyBatis 访客业务模块的请求上下文包下
package me.eneisyou.jaxp.svc_visitor_mybatis.context;

// 引入 JDK UUID 生成器，用于在请求未携带 X-Trace-Id 请求头时生成短随机追踪编号
import java.util.UUID;

/**
 * 【文件定位】Java 25 {@link ScopedValue} 全链路追踪上下文工具类（{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/context/VisitorTraceContext.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 请求上下文工具层。
 * - 【作用与原理】
 *   借助 Java 25 正式定稿的 {@code ScopedValue}（JEP 506），在请求进入 {@code VisitorController#submitMessage} 时将本次只读追踪编号 {@code traceId}
 *   绑定到 [#TRACE_ID] 作用域内；作用域中的全部下游调用（{@code VisitorService}、{@code VisitorAuditManager} 以及事件对象构造）
 *   都可以随时调用 [#currentTraceId()] 获取当前追踪编号，无需在每一层方法签名中重复透传 {@code traceId} 参数。
 * - 【数据流向】
 *   HTTP 请求头 {@code X-Trace-Id}（缺省自动生成 {@code vis-xxxxxxxx}）
 *   -&gt; {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/controller/VisitorController.java} 的 {@code submitMessage} 开启 {@code ScopedValue.where(TRACE_ID, traceId)}
 *   -&gt; {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java} 读取并交给
 *      {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/manager/VisitorAuditManager.java} 写入 {@code visitor.t_visitor_audit_log.trace_id}
 *   -&gt; 同时复制到 {@code VisitorMessageSubmittedEvent} 显式带入 {@code @Async} 虚拟线程，并由 {@code ApiResponse.ok(saved, traceId)} 返回给前端。
 * - 【对比学习】为什么在 Java 25 虚拟线程环境下优先使用 {@code ScopedValue} 而非传统 {@code ThreadLocal}？
 *   1. <b>生命周期受控、自动释放</b>：值仅在 {@code ScopedValue.where(...).call(...)} 代码块内有效，退出代码块即自动解绑，
 *      不需要写 <code>try / finally { threadLocal.remove(); }</code>，彻底杜绝线程池复用导致的数据串号和内存泄漏；
 *   2. <b>不可变且低内存开销</b>：绑定值只读不可修改，大量虚拟线程并发时不需要为每个线程维护可变 HashMap 副本。
 * - 【避坑提醒】
 *   {@code ScopedValue} 绑定不会自动跨越 Spring {@code @Async} 提交到独立虚拟线程的任务边界；
 *   因此 {@code VisitorService#submitMessage} 必须在当前主请求线程内先调用 [#currentTraceId()] 取出 {@code String} 并放进 {@code VisitorMessageSubmittedEvent}，
 *   再交给 {@code VisitorEventPublisher} 在异步虚拟线程中使用。
 */
public final class VisitorTraceContext {

    // =========================================================================
    // 【分区】一、全局只读 ScopedValue 键常量声明
    // =========================================================================

    /**
     * 【作用与原理】全局唯一的 {@link ScopedValue} 访问键，用于在单次请求作用域中保存当前全链路追踪编号 {@code traceId}。
     * 【规则级别】《框架强制》 {@code ScopedValue} 对象本身不直接存储业务数据，只充当强类型作用域键，必须声明为 {@code public static final} 常量。
     */
    public static final ScopedValue<String> TRACE_ID = ScopedValue.newInstance();

    /**
     * 私有化无参构造器，阻止外部用 {@code new VisitorTraceContext()} 实例化纯静态工具类
     */
    private VisitorTraceContext() {
    }

    // =========================================================================
    // 【分区】二、追踪编号读取与请求头解析辅助方法
    // =========================================================================

    /**
     * 【作用与原理】安全读取当前执行作用域中绑定的追踪编号；若在单元测试或同进程契约直调等尚未开启 {@code ScopedValue}
     * 作用域的场景下被调用，则通过 {@code orElse("local-test")} 返回默认占位值，避免抛出 {@code NoSuchElementException}。
     *
     * @return 当前作用域绑定的 {@code traceId}，未绑定时返回 {@code "local-test"}
     */
    public static String currentTraceId() {
        // 读取当前线程作用域内的 TRACE_ID，未进入 ScopedValue.where(...) 时回退为 "local-test"
        return TRACE_ID.orElse("local-test");
    }

    /**
     * 【作用与原理】优先沿用上游网关或客户端在 HTTP 请求头 {@code X-Trace-Id} 中传入的追踪编号；
     * 若请求头缺失或仅为空白字符，则自动生成以 {@code "vis-"} 开头的 8 位随机短追踪编号。
     *
     * @param headerTraceId 来自 {@code VisitorController#submitMessage} 中 {@code httpRequest.getHeader("X-Trace-Id")} 的原始请求头字符串（可为 {@code null}）
     * @return 去除首尾空格后的有效追踪编号（格式为上游透传值或 {@code "vis-xxxxxxxx"}）
     */
    public static String resolveOrGenerate(
            // HTTP 请求头 `X-Trace-Id` 的原始值（类型为可空 JDK String，来自 `VisitorController.java` 中 `httpRequest.getHeader("X-Trace-Id")`）
            String headerTraceId
    ) {
        // 上游已提供非空白追踪号时直接去空格沿用，保证跨前后端/跨网关联调链路连续
        if (headerTraceId != null && !headerTraceId.isBlank()) {
            return headerTraceId.trim();
        }
        // 请求头缺失或为空白时生成固定前缀 "vis-" 加 8 位随机十六进制串的短追踪编号
        return "vis-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
