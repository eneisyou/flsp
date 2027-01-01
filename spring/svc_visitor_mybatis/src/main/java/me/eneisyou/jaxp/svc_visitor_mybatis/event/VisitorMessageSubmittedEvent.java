// 声明本记录类所属包路径，位于纯 MyBatis 访客业务模块的进程内/云端事件（event）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.event;

/**
 * 【文件定位】访客留言提交成功进程内领域事件对象（{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorMessageSubmittedEvent.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 进程内事务事件模型层（Java 25 不可变 {@code record}）。
 * - 【作用与原理】
 *   作为 {@code VisitorService#submitMessage}（同步 JDBC 写库主事务）与 {@code VisitorEventPublisher#onVisitorMessageSubmitted}
 *   （事务提交后在 Java 25 虚拟线程异步推送双云 CloudEvents）之间的数据桥梁：
 *   1. 不可变 {@code record} 保证跨线程传递时绝对线程安全；
 *   2. 显式携带主线程提取好的 {@code traceId} 字符串，弥补 {@code ScopedValue} 无法自动跨越 {@code @Async} 线程边界的问题；
 *   3. 刻意不包含访客私密联系方式 {@code contact}，防止隐私信息进入外部 Pub/Sub 或 EventBridge 消息总线。
 * - 【数据流向】
 *   {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java} 构造本 {@code record} 并调用
 *   {@code applicationEventPublisher.publishEvent(...)} -&gt; Spring 事务同步管理器暂存 -&gt; JDBC 事务 COMMIT 成功后投递给
 *   {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPublisher.java} 转为 {@code CloudEventEnvelope} 推送。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorMessageSubmittedEvent.java}
 *   保持 100% 一致的字段定义与脱敏边界。
 */
public record VisitorMessageSubmittedEvent(
        // 【参数】刚插入数据库并由 MyBatis 回填的自增留言主键 ID（来源于 `VisitorMessageEntity.id`，对应表列 `visitor.t_visitor_message.id`）
        Long messageId,
        // 【参数】访客显示姓名（来源于 `VisitorMessageEntity.visitorName`，对应表列 `visitor.t_visitor_message.visitor_name`）
        String visitorName,
        // 【参数】访客所属公司名称，可为 `null`（来源于 `VisitorMessageEntity.company`，对应表列 `visitor.t_visitor_message.company`）
        String company,
        // 【参数】归一化后的留言业务类型，如 `"GUESTBOOK"` 或 `"INTERVIEW_INVITE"`（来源于 `VisitorMessageEntity.messageType`）
        String messageType,
        // 【参数】留言或面试邀约正文（来源于 `VisitorMessageEntity.content`；异步发布时在 `VisitorEventPublisher` 中会截断前 80 字作为预览）
        String content,
        // 【参数】在主请求线程中从 `VisitorTraceContext#currentTraceId()` 提取的全链路追踪编号，显式带入 `@Async` 虚拟线程与 CloudEvent 信封
        String traceId
) {
    // Java record 自动生成不可变字段、全参规范构造器与各字段访问器，无需额外方法体
}
