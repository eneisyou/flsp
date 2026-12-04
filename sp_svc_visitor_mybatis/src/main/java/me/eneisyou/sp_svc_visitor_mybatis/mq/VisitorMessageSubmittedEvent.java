package me.eneisyou.sp_svc_visitor_mybatis.mq;

/**
 * 【文件定位】访客留言提交成功领域事件数据对象（sp_svc_visitor_mybatis/.../mq/VisitorMessageSubmittedEvent.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 事务后异步事件数据模型层（Java 25 不可变 {@code record}）。
 * - 【作用与原理】
 *   用于连接“MyBatis 主写入事务”与“事务提交后的虚拟线程异步通知”，封装一条留言写入成功后的只读摘要信息，
 *   并携带在主请求线程提前从 Java 25 {@code ScopedValue} 读出的 {@code traceId}，保证切入异步虚拟线程后日志依然能和原 HTTP 请求对应起来。
 * - 【数据流向】
 *   {@code VisitorService#submitMessage} 在事务中通过 {@code ApplicationEventPublisher#publishEvent} 发布本事件
 *   -> Spring 事务同步管理器暂存该事件 -> 若当前 JDBC 事务成功提交，交给 {@code VisitorEventPublisher#onVisitorMessageSubmitted} 在虚拟线程消费；
 *   若事务回滚，该事件自动丢弃不会触发。
 * - 【对比学习】
 *   与旧版 Java 使用 Lombok {@code @Value} 定义不可变事件类相比，Java 25 原生 {@code record} 不需要编译期注解插件介入，
 *   所有字段天然 {@code final} 不可变，跨虚拟线程共享时完全线程安全。
 * - 【避坑提醒】
 *   事件对象刻意不携带访客联系方式 {@code contact}，守住异步消息与日志中不传播个人隐私数据的安全原则。
 */
public record VisitorMessageSubmittedEvent(
        // 【作用与原理】插入留言后由 MyBatis 主键回填拿到的数据库自增编号。
        Long messageId,
        // 【作用与原理】去除首尾空白后的访客姓名。
        String visitorName,
        // 【作用与原理】访客所属公司名称（未填时为 null）。
        String company,
        // 【作用与原理】统一转为大写后的业务类型标识（GUESTBOOK 或 INTERVIEW_INVITE）。
        String messageType,
        // 【作用与原理】留言或面试邀约正文内容。
        String content,
        // 【作用与原理】在主请求线程提前从 Java 25 ScopedValue 读取的追踪编号，因为 ScopedValue 不会自动跨 @Async 线程传递，必须显式装入事件。
        String traceId
) {
}
