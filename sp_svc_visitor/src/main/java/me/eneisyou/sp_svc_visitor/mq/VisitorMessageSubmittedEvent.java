package me.eneisyou.sp_svc_visitor.mq;

/**
 * 【L1 文件定位】Spring 应用内领域事件载荷（Java 25 不可变 Record）
 * <p>
 * - 职责：连接「数据库同步写入事务」与「事务提交后异步消息投递」的解耦桥梁，同时携带从 JDK 25
 *   {@code ScopedValue} 提取的 {@code traceId}，确保跨线程异步投递后日志链路不断裂！
 * - 上下游引用：
 *   * 发布方：{@code VisitorService#submitMessage} 通过 {@code ApplicationEventPublisher.publishEvent(...)} 发出；
 *   * 监听方：{@code VisitorEventPublisher#onVisitorMessageSubmitted} 通过 {@code @TransactionalEventListener(AFTER_COMMIT)} 消费。
 */
public record VisitorMessageSubmittedEvent(
        // 【字段】落库后数据库生成的自增主键 ID
        Long messageId,
        // 【字段】访客姓名（已 trim 规整）
        String visitorName,
        // 【字段】访客所属公司（可为 null）
        String company,
        // 【字段】规整后的业务类型（GUESTBOOK / INTERVIEW_INVITE）
        String messageType,
        // 【字段】留言或面试邀约正文
        String content,
        /** 【联动】从 VisitorTraceContext.currentTraceId()（JDK 25 ScopedValue）捕获的请求追踪码，供跨虚拟线程异步日志串联 */
        String traceId
) {
}
