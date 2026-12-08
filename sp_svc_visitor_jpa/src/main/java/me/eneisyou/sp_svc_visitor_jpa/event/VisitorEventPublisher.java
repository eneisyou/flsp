package me.eneisyou.sp_svc_visitor_jpa.event;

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
 * 【文件定位】事务提交后虚拟线程异步 CloudEvents 发布器（sp_svc_visitor_jpa/.../event/VisitorEventPublisher.java）
 * <p>
 * - 所属层级：访客互动微服务（纯 JPA 版）-> 事务后置异步事件发布层（event/）。
 * - 【作用与原理】
 *   监听 {@code VisitorService#submitMessage} 在主写事务里发出的 {@link VisitorMessageSubmittedEvent}，
 *   借助 {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} 强制推迟到数据库事务
 *   <b>真正提交成功之后</b>，再由 {@code @Async} 切入 Java 25 虚拟线程构造标准 CNCF CloudEvents 1.0 事件并交给
 *   {@link DomainEventPublisher} 发布（按环境变量 {@code MESSAGING_PROVIDER} 自动路由到本地、谷歌云 Pub/Sub 或阿里云 EventBridge）。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code domainEventPublisher}：由 {@code sp_lib_config/.../CloudMessagingAutoConfiguration} 按配置自动装配；</li>
 *     <li>{@code @Async} 虚拟线程调度：由 {@code VisitorResilienceConfig} 的 {@code @EnableAsync} 与 {@code spring.threads.virtual.enabled=true} 共同激活。</li>
 *   </ul>
 * - 【避坑提醒】为什么严禁在 {@code VisitorService#submitMessage} 事务尚未提交时直接向外发送云端事件？
 *   1. <b>防止幽灵消息</b>：若事务未提交就发出外部事件，随后数据库回滚（例如限流 429 或异常回滚），下游却收到了数据库里根本不存在的“假留言”；
 *   2. <b>防止慢网络占死数据库连接池</b>：把外部 HTTP 事件推送移到事务提交后的虚拟线程里异步执行，数据库连接提交后即可立刻归还连接池。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志记录器 `log`，输出异步虚拟线程名称、事件 ID 与追踪编号。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：注册为 Spring 单例 Bean，使 Spring 事件总线自动登记下方的事务监听方法。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成单构造器，自动注入云中立 `DomainEventPublisher`。
@RequiredArgsConstructor
public class VisitorEventPublisher {

    private static final String EVENT_SOURCE = "/sp-svc-visitor-jpa";

    // 【依赖来源】由 `sp_lib_config` 按 `MESSAGING_PROVIDER` 自动装配的云中立事件发布端口 Bean
    private final DomainEventPublisher domainEventPublisher;

    // =========================================================================
    // 【分区】事务提交后异步 CloudEvents 发布回调（防幽灵消息）
    // =========================================================================

    /**
     * 【作用与原理】仅在外层数据库主事务确认提交成功后，在 Java 25 虚拟线程中向云端事件总线或本地日志发布标准 CloudEvent；
     * 若外层主事务因 429 限流或异常回滚，Spring 不会回调本方法，从根源杜绝幽灵事件。
     */
    // 【注解】@Async（来自 Spring Framework）：在后台 Java 25 虚拟线程中异步执行外部事件发送，不阻塞主 HTTP 接口响应。
    @Async
    // 【注解】@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)（来自 Spring Framework）：
    //   挂载到外层数据库事务的提交后回调阶段；提交才触发，回滚直接丢弃。
    // 【规则级别】[工程规范] 一切跨系统的异步事件发送、通知推送等外部副作用，均应在 `AFTER_COMMIT` 后执行。
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVisitorMessageSubmitted(VisitorMessageSubmittedEvent event) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("service", "sp-svc-visitor-jpa");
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

        log.info("[VisitorEvent][JPA] 事务提交后在虚拟线程({})通过 provider={} 发布 CloudEvent id={} traceId={}",
                Thread.currentThread(), domainEventPublisher.providerName(), envelope.id(), event.traceId());
        domainEventPublisher.publish(envelope);
    }
}
