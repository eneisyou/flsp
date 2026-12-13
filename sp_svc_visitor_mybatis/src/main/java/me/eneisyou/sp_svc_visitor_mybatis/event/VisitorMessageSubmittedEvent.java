package me.eneisyou.sp_svc_visitor_mybatis.event;

/// 【文件定位】访客留言提交成功应用内领域事件对象（sp_svc_visitor_mybatis/.../event/VisitorMessageSubmittedEvent.java）
///
/// - 所属层级：访客互动域模块（纯 MyBatis 默认主线） -> 进程内事务事件模型层（Java 25 不可变 `record`）。
/// - 【作用与原理】
///   在 MyBatis JDBC 主写事务与事务提交后的虚拟线程异步 CloudEvents 发布之间安全传递已落库留言摘要，
///   显式携带 `traceId` 防止切入异步虚拟线程后链路追踪断链，并刻意排除访客隐私联系方式 `contact`。
/// - 【对比学习】
///   与 `sp_svc_visitor_jpa/.../event/VisitorMessageSubmittedEvent` 保持 100% 一致的数据结构。
public record VisitorMessageSubmittedEvent(
        Long messageId,
        String visitorName,
        String company,
        String messageType,
        String content,
        String traceId
) {
}
