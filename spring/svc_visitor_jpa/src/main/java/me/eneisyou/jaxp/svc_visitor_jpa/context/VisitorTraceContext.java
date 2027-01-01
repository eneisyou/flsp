// 声明本工具类所属包路径，位于纯 Spring Data JPA 访客业务模块的请求上下文包下
package me.eneisyou.jaxp.svc_visitor_jpa.context;

// 引入 JDK UUID 生成器，用于在请求缺少 X-Trace-Id 请求头时生成短随机追踪编号
import java.util.UUID;

/**
 * 【文件定位】Java 25 {@link ScopedValue} 全链路追踪上下文工具类（{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/context/VisitorTraceContext.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 请求上下文工具层。
 * - 【作用与原理】
 *   基于 Java 25 正式特性 {@code ScopedValue}（JEP 506），在 {@code VisitorController#submitMessage} 入口开启只读作用域绑定 {@code traceId}，
 *   作用域内的下游方法（{@code VisitorService}、{@code VisitorAuditManager} 以及事件对象构造）可直接调用 [#currentTraceId()] 获取当前追踪编号，
 *   不必在每一层业务方法参数中层层手动传递 {@code traceId}。
 * - 【数据流向】
 *   HTTP 请求头 {@code X-Trace-Id}（缺失则生成 {@code vis-xxxxxxxx}）
 *   -&gt; {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/controller/VisitorController.java} 开启 {@code ScopedValue.where(TRACE_ID, traceId)}
 *   -&gt; {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java} 读取并分别传给
 *      {@code VisitorAuditManager#recordAudit}（写入 {@code visitor.t_visitor_audit_log.trace_id}）和 {@code VisitorMessageSubmittedEvent}（带入 {@code @Async} 虚拟线程），
 *      同时随 {@code ApiResponse.ok(saved, traceId)} 返回给前端。
 * - 【对比学习】相比传统 {@code ThreadLocal}，{@code ScopedValue} 在虚拟线程下具备两大优势：
 *   1. 退出 {@code where(...).call(...)} 代码块即自动释放，无需手写 <code>finally { remove(); }</code>，杜绝线程池串号和内存泄漏；
 *   2. 绑定值不可变，支持海量虚拟线程低开销共享。
 * - 【避坑提醒】
 *   {@code ScopedValue} 不会自动跨越 Spring {@code @Async} 异步虚拟线程边界，必须在主请求线程先调用 [#currentTraceId()] 取出 {@code String}
 *   装入 {@code VisitorMessageSubmittedEvent} 再交给异步监听器。
 */
public final class VisitorTraceContext {

    /**
     * 【作用与原理】全局唯一的 {@link ScopedValue} 访问键，用于在单次请求作用域内存放当前链路追踪编号。
     * 【规则级别】《工程规范》 {@code ScopedValue} 对象仅作为强类型访问键，不保存具体业务值，必须声明为 {@code public static final} 常量。
     */
    public static final ScopedValue<String> TRACE_ID = ScopedValue.newInstance();

    // 私有化无参构造器，阻止外部实例化纯静态工具类
    private VisitorTraceContext() {
    }

    /**
     * 【作用与原理】安全读取当前作用域内的追踪编号；在直接调用 Service 的单元测试等未绑定作用域场景下，
     * 通过 {@code orElse("local-test")} 返回默认占位值，避免 {@code get()} 抛出 {@code NoSuchElementException}。
     *
     * @return 当前作用域绑定的 {@code traceId}，未绑定时返回 {@code "local-test"}
     */
    public static String currentTraceId() {
        // 读取当前线程作用域内的 TRACE_ID，未绑定时回退为 "local-test"
        return TRACE_ID.orElse("local-test");
    }

    /**
     * 【作用与原理】优先沿用上游网关或前端在请求头 {@code X-Trace-Id} 中传入的非空白追踪编号；
     * 未传或纯空白时生成带 {@code "vis-"} 前缀的 8 位短随机编号。
     *
     * @param headerTraceId 来自 {@code VisitorController#submitMessage} 中 {@code httpRequest.getHeader("X-Trace-Id")} 的原始请求头值（可为 {@code null}）
     * @return 去除首尾空白后的追踪编号（上游透传值或 {@code "vis-xxxxxxxx"}）
     */
    public static String resolveOrGenerate(
            // HTTP 请求头 `X-Trace-Id` 的原始字符串值（类型为可空 JDK String，来自 `VisitorController.java`）
            String headerTraceId
    ) {
        // 请求头有效时去空格沿用，保持跨端/跨网关链路连续
        if (headerTraceId != null && !headerTraceId.isBlank()) {
            return headerTraceId.trim();
        }
        // 请求头缺失或空白时生成 "vis-" + 8 位随机 UUID 前缀
        return "vis-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
