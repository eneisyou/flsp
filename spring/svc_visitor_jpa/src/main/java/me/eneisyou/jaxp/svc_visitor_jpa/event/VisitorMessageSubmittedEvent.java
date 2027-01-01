// 声明本记录类所属包路径，位于纯 Spring Data JPA 访客业务模块的事件（event）包下
package me.eneisyou.jaxp.svc_visitor_jpa.event;

/**
 * 【文件定位】访客留言提交成功进程内领域事件对象（{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorMessageSubmittedEvent.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 进程内事务事件模型层（Java 25 不可变 {@code record}）。
 * - 【作用与原理】
 *   在 {@code VisitorService#submitMessage}（同步 JPA 写库主事务）与 {@code VisitorEventPublisher#onVisitorMessageSubmitted}
 *   （事务提交后切入 Java 25 虚拟线程异步发送双云 CloudEvents）之间安全传递已落库留言摘要：
 *   1. 不可变 {@code record} 天然适合跨线程共享；
 *   2. 显式携带主请求线程读取出的 {@code traceId}，弥补 {@code ScopedValue} 无法自动跨越 {@code @Async} 线程边界的特性；
 *   3. 刻意不携带访客隐私联系方式 {@code contact}，防止隐私信息进入外部消息总线。
 * - 【数据流向】
 *   {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java} 构造并发布本 {@code record}
 *   -&gt; Spring 事务同步管理器暂存至 JPA 事务 COMMIT 成功 -&gt;
 *   {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPublisher.java} 转为 {@code CloudEventEnvelope} 投递。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorMessageSubmittedEvent.java} 字段结构 100% 一致。
 */
public record VisitorMessageSubmittedEvent(
        // 【参数】数据库自增插入后由 JPA `save()` 返回的留言主键 ID（来源于 `VisitorMessageEntity.id`，对应列 `visitor.t_visitor_message.id`）
        Long messageId,
        // 【参数】去除首尾空白后的访客姓名（来源于 `VisitorMessageEntity.visitorName`）
        String visitorName,
        // 【参数】访客所属公司名称，选填可为 `null`（来源于 `VisitorMessageEntity.company`）
        String company,
        // 【参数】规整为大写后的业务类型，如 `"GUESTBOOK"` 或 `"INTERVIEW_INVITE"`（来源于 `VisitorMessageEntity.messageType`）
        String messageType,
        // 【参数】访客提交的留言或面试邀约正文（来源于 `VisitorMessageEntity.content`，异步推送时在 `VisitorEventPublisher` 截取前 80 字预览）
        String content,
        // 【参数】在主请求线程中从 `VisitorTraceContext#currentTraceId()` 读取的全链路追踪编号，显式带入 `@Async` 虚拟线程与 CloudEvent 信封
        String traceId
) {
    // Java record 自动生成不可变字段、全参规范构造器与字段访问器，无需额外方法体
}
