package me.eneisyou.sp_svc_visitor_jpa.mq;

/**
 * 【文件定位】访客留言提交成功应用内领域事件对象（sp_svc_visitor_jpa/.../mq/VisitorMessageSubmittedEvent.java）
 * <p>
 * - 所属层级：微服务异步事件消息模型层（Java 25 不可变 {@code record}）。
 * - 【作用与原理】
 *   用来在「数据库主写事务」与「事务提交后的虚拟线程异步通知」之间传递已保存留言的关键摘要字段。
 *   因为监听方法 {@link VisitorEventPublisher#onVisitorMessageSubmitted} 运行在另一条独立的异步虚拟线程上，
 *   无法直接读取原 HTTP 请求线程里的 {@code ScopedValue}，所以这里显式携带 {@code traceId} 字段，
 *   确保异步日志与原请求日志可以通过同一个追踪编号首尾相连。
 * - 【数据流向】
 *   {@code VisitorService#submitMessage} 在保存留言后构造本不可变事件并交给 {@code ApplicationEventPublisher#publishEvent}
 *   -> Spring 暂存至外层事务提交完成
 *   -> {@link VisitorEventPublisher#onVisitorMessageSubmitted} 在异步虚拟线程读取各字段并组装为消息正文发往 RabbitMQ 或本地日志。
 * - 【对比学习】
 *   过去在老版本 Java 中，这类不可变事件对象常需要贴 Lombok {@code @Value} 由编译器生成 {@code private final} 字段、
 *   全参构造器和读取方法；升级到 Java 25 后直接使用原生 {@code record}，零注解、零额外依赖，
 *   而且不可变对象在多线程之间传递天然线程安全，不存在异步消费者意外修改字段数据的风险。
 * - 【避坑提醒】
 *   本事件对象刻意不携带访客联系方式 {@code contact}，避免把用户邮箱、手机号等隐私信息通过消息队列广播给下游无关消费者。
 */
public record VisitorMessageSubmittedEvent(
        // 【作用与原理】数据库自增插入后返回的留言主键编号，方便运维日志与下游回查原始记录。
        Long messageId,
        // 【作用与原理】去除首尾空白后的访客姓名。
        String visitorName,
        // 【作用与原理】访客所在公司名称；未填写时为 `null`。
        String company,
        // 【作用与原理】规范化为大写后的业务类型（如 `GUESTBOOK` 普通留言或 `INTERVIEW_INVITE` 面试邀约）。
        String messageType,
        // 【作用与原理】访客提交的留言或面试邀约正文内容。
        String content,
        // 【作用与原理】在主请求线程通过 `VisitorTraceContext.currentTraceId()` 从 Java 25 `ScopedValue` 取出的追踪编号，确保跨异步线程不断链。
        String traceId
) {
}
