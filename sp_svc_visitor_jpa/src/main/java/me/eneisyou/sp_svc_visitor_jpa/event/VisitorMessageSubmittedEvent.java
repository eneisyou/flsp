package me.eneisyou.sp_svc_visitor_jpa.event;

/**
 * 【文件定位】访客留言提交成功应用内领域事件对象（sp_svc_visitor_jpa/.../event/VisitorMessageSubmittedEvent.java）
 * <p>
 * - 所属层级：微服务进程内事务事件模型层（Java 25 不可变 {@code record}）。
 * - 【作用与原理】
 *   用来在「数据库主写事务」与「事务提交后的虚拟线程异步 CloudEvents 发布」之间传递已保存留言的关键摘要字段。
 *   因为监听方法 {@link VisitorEventPublisher#onVisitorMessageSubmitted} 运行在独立的异步虚拟线程中，
 *   无法再直接读取原 HTTP 请求线程里的 {@code ScopedValue}，因此显式携带 {@code traceId}，保证跨线程、跨云日志不断链。
 * - 【数据流向】
 *   {@code VisitorService#submitMessage} 写库后交给 {@code ApplicationEventPublisher#publishEvent}
 *   → 等待外层数据库事务提交（{@code AFTER_COMMIT}）
 *   → {@link VisitorEventPublisher} 转换为标准 {@code CloudEventEnvelope} 并经由 {@code DomainEventPublisher} 发往本地、谷歌云 Pub/Sub 或阿里云 EventBridge。
 * - 【避坑提醒】
 *   刻意不携带访客联系方式 {@code contact}，避免隐私信息进入云端事件总线或运维日志。
 */
public record VisitorMessageSubmittedEvent(
        // 【作用与原理】数据库自增插入后返回的留言主键编号，方便运维日志与下游回查原始记录。
        Long messageId,
        // 【作用与原理】去除首尾空白后的访客姓名。
        String visitorName,
        // 【作用与原理】访客所在公司名称；未填写时为 null。
        String company,
        // 【作用与原理】规范化为大写后的业务类型（GUESTBOOK 或 INTERVIEW_INVITE）。
        String messageType,
        // 【作用与原理】访客提交的留言或面试邀约正文内容。
        String content,
        // 【作用与原理】主请求线程从 Java 25 ScopedValue 读取的追踪编号，确保跨异步虚拟线程不断链。
        String traceId
) {
}
