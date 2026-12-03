package me.eneisyou.sp_svc_visitor_jpa.mq;

/**
 * 【L1 文件定位】访客留言提交成功领域事件载荷（Java 25 不可变 {@code record}）
 * <p>
 * - 职责：充当「数据库主写事务」与「事务提交后异步发 RabbitMQ 通知」之间的不可变数据信封。
 *   同时特意把从 Java 25 {@code ScopedValue} 读取出的 {@code traceId} 显式装进事件里，因为事件真正被消费时
 *   已经切到了另一条异步虚拟线程上，提前把追踪码带过来才能让异步日志与原 HTTP 请求首尾相连。
 * - 隐私说明：事件载荷刻意不携带访客联系方式 {@code contact}，避免隐私信息顺着消息队列广播给下游不相关的消费服务。
 * - 上下游引用：由 {@code VisitorService#submitMessage} 在数据库写事务内发布，但会被 Spring 暂存起来，
 *   直到主事务真正提交成功后再交给 {@code VisitorEventPublisher#onVisitorMessageSubmitted} 在虚拟线程里处理。
 * <p>
 * - 【现代 Java 25 {@code record} vs 旧版 Lombok {@code @Value} 写法对照教学】
 *   在老项目里，这类不可变领域事件经常写成 Lombok {@code @Value} 类：
 *   <pre>{@code
 *   // 旧版 Lombok @Value 等同写法（编译期自动生成 private final 字段、全参构造、getter、equals、hashCode、toString）：
 *   @Value
 *   public class VisitorMessageSubmittedEvent {
 *       Long messageId;
 *       String visitorName;
 *       String company;
 *       String messageType;
 *       String content;
 *       String traceId;
 *   }
 *   }</pre>
 *   现在使用 Java 25 原生 {@code record} 后，不仅完全零注解、零额外依赖，而且多线程之间传递不可变对象天生线程安全，
 *   没有任何被消费者偷偷改脏字段的隐患。
 */
public record VisitorMessageSubmittedEvent(
        // 数据库事务插入后拿到的留言自增主键，供日志排查和下游回溯原始记录使用。
        Long messageId,
        // 经过去首尾空白整理后的访客称呼。
        String visitorName,
        // 访客所在公司名称，如果访客未填写则为 null。
        String company,
        // 规范化为大写后的业务类型，例如 GUESTBOOK 普通留言或 INTERVIEW_INVITE 面试邀约。
        String messageType,
        // 访客提交的留言或面试邀约正文内容。
        String content,
        // 在主请求线程通过 VisitorTraceContext.currentTraceId() 从 Java 25 ScopedValue 读取出的追踪编号，确保跨线程不断链。
        String traceId
) {
}
