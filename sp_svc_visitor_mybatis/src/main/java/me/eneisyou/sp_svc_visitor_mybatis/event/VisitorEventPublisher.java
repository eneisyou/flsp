package me.eneisyou.sp_svc_visitor_mybatis.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.event.DomainEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 【文件定位】事务提交后虚拟线程异步 CloudEvents 发布器（sp_svc_visitor_mybatis/.../event/VisitorEventPublisher.java）
 * <p>
 * - 所属层级：访客互动微服务（纯 MyBatis 4.0.1 版）-> 事务后置异步事件发布层（event/）。
 * - 【作用与原理】
 *   通过组合 {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} 与 {@code @Async}，
 *   确保只有在 MyBatis 写入留言的 JDBC 事务<b>真正提交成功后</b>，才由 Java 25 虚拟线程构造标准 CloudEvents 1.0 事件并交给
 *   {@link DomainEventPublisher} 发布（通过配置 {@code MESSAGING_PROVIDER} 在本地、谷歌云 Pub/Sub 与阿里云 EventBridge 间无缝切换）。
 * - 【对比学习】
 *   与 {@code sp_svc_visitor_jpa/.../event/VisitorEventPublisher} 保持完全一致的事务提交后防幽灵消息语义，
 *   印证 Spring {@code @TransactionalEventListener} 与底层是 JPA 还是纯 MyBatis 无关。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志记录器 `log`，打印虚拟线程与事件发布追踪信息。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：注册为 Spring 单例 Bean。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成唯一构造器，自动注入云中立 `DomainEventPublisher`。
@RequiredArgsConstructor
public class VisitorEventPublisher {

    private static final String EVENT_SOURCE = "/sp-svc-visitor-mybatis";

    // 【依赖来源】由 `sp_lib_config` 按 `MESSAGING_PROVIDER` 自动装配的云中立事件发布端口 Bean
    private final DomainEventPublisher domainEventPublisher;

    // =========================================================================
    // 【分区】事务提交后异步 CloudEvents 发布回调（防幽灵消息）
    // =========================================================================

    /**
     * 【作用与原理】仅在外层 JDBC 事务提交成功后于虚拟线程推送标准 CloudEvent；若外层事务回滚，事件直接丢弃。
     */
    // 【注解】@Async（来自 Spring Framework）：交由 Java 25 虚拟线程异步执行，不阻塞主 HTTP 请求。
    @Async
    // 【注解】@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)（来自 Spring Framework）：
    //   强制等待 JDBC 事务真正提交后再执行跨系统异步推送。
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVisitorMessageSubmitted(VisitorMessageSubmittedEvent event) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("service", "sp-svc-visitor-mybatis");
        payload.put("messageId", event.messageId());
        payload.put("visitorName", event.visitorName());
        payload.put("company", event.company() == null ? "-" : event.company());
        payload.put("messageType", event.messageType());
        payload.put("contentPreview", event.content().length() > 80
                ? event.content().substring(0, 80) + "..."
                : event.content());

        CloudEventEnvelope envelope = CloudEventEnvelope.of(
                EVENT_SOURCE,
                CloudEventEnvelope.TYPE_VISITOR_INVITE_CREATED,
                "visitor-message:" + event.messageId(),
                event.traceId(),
                payload
        );

        log.info("[VisitorEvent][MyBatis] 事务提交后在虚拟线程({})通过 provider={} 发布 CloudEvent id={} traceId={}",
                Thread.currentThread(), domainEventPublisher.providerName(), envelope.id(), event.traceId());
        domainEventPublisher.publish(envelope);
    }
}
