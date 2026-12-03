package me.eneisyou.sp_svc_visitor_mybatis.mq;

/**
 * 【L1 文件定位】访客留言提交成功领域事件载荷（Java 25 不可变 {@code record}，MyBatis 版）
 * <p>
 * - 职责：连接「MyBatis 主写事务」与「事务提交后虚拟线程异步通知」的只读事件信封，并携带提前从 Java 25
 *   {@code ScopedValue} 提取好的 {@code traceId}，保证跨线程异步投递后日志与原 HTTP 请求依旧精准串联。
 * - 隐私说明：事件载荷刻意不放入访客联系方式 {@code contact}，守住消息总线不传敏感隐私数据的安全规范。
 * - 上下游引用：由 {@code VisitorService#submitMessage} 在事务内发布，等数据库真正提交后再交给
 *   {@code VisitorEventPublisher#onVisitorMessageSubmitted} 在虚拟线程中消费。
 * <p>
 * - 【现代 Java 25 {@code record} vs 旧版 Lombok {@code @Value} 写法对照教学】
 *   如果在旧版 Java 项目里想实现同样不可变、自带全参构造和值相等比较的事件类，通常会写成 Lombok {@code @Value}：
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
 *   现在使用 Java 25 原生 {@code record} 后，不仅完全免除编译期字节码插件参与，多线程跨虚拟线程共享时也天然线程安全。
 */
public record VisitorMessageSubmittedEvent(
        // 插入留言后由 MyBatis 主键回填拿到的数据库自增编号。
        Long messageId,
        // 去除首尾空白后的访客姓名。
        String visitorName,
        // 访客所属公司（未填时为 null）。
        String company,
        // 统一转为大写后的业务类型标识（GUESTBOOK 或 INTERVIEW_INVITE）。
        String messageType,
        // 留言或面试邀约正文内容。
        String content,
        // 在主请求线程从 Java 25 ScopedValue 读出并装入事件的链路追踪码，确保进入异步虚拟线程后日志不断链。
        String traceId
) {
}
