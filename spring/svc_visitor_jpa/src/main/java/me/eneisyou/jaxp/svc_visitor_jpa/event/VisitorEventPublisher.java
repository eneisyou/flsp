// 声明本类所属包路径，位于纯 Spring Data JPA 访客业务模块的事件（event）包下
package me.eneisyou.jaxp.svc_visitor_jpa.event;

// 引入 Lombok 必需参数构造器注解，自动生成单参构造器注入 DomainEventPublisher
import lombok.RequiredArgsConstructor;
// 引入 Lombok 日志门面生成注解
import lombok.extern.slf4j.Slf4j;
// 引入公共标准 CloudEvents 1.0 事件信封（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/CloudEventEnvelope.java）
import me.eneisyou.jaxp.lib_common.event.CloudEventEnvelope;
// 引入云中立事件发布端口接口（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/DomainEventPublisher.java）
import me.eneisyou.jaxp.lib_common.event.DomainEventPublisher;
// 引入 Spring 异步方法执行注解（需配合 config/VisitorResilienceConfig.java 的 @EnableAsync）
import org.springframework.scheduling.annotation.Async;
// 引入 Spring 通用组件注册注解
import org.springframework.stereotype.Component;
// 引入 Spring 事务事件阶段枚举（本类选用 AFTER_COMMIT 防止外层事务回滚后产生假通知）
import org.springframework.transaction.event.TransactionPhase;
// 引入 Spring 事务绑定事件监听注解
import org.springframework.transaction.event.TransactionalEventListener;

// 引入 JDK 有序 Map 实现，保证载荷字段序列化顺序稳定
import java.util.LinkedHashMap;
// 引入 JDK Map 接口
import java.util.Map;

/**
 * 【文件定位】事务提交后虚拟线程异步 CloudEvents 发布器（{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPublisher.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 事务后置异步事件发布层（{@code event}）。
 * - 【作用与原理】
 *   监听 {@code VisitorService#submitMessage} 在主写事务中发布的 {@link VisitorMessageSubmittedEvent}：
 *   借助 {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} 确保仅在 JPA 事务真正 COMMIT 成功后，
 *   才由 {@code @Async} 切入 Java 25 虚拟线程构造标准 CloudEvents 1.0 信封，交由 {@link DomainEventPublisher} 发布
 *   （按 {@code MESSAGING_PROVIDER} 自动路由至本地日志、GCP Pub/Sub 或阿里云 EventBridge）；若主事务回滚则静默丢弃事件，杜绝幽灵消息。
 * - 【依赖来源】
 *   - {@code domainEventPublisher}：由 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java} 按配置自动装配；
 *   - {@code @Async} 虚拟线程调度：由 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/config/VisitorResilienceConfig.java} 的 {@code @EnableAsync}
 *     与 {@code spring.threads.virtual.enabled: true} 共同激活。
 * - 【避坑提醒】
 *   绝不能在 {@code VisitorService#submitMessage} 事务提交前直接向外发送 HTTP 事件：既可能因后续回滚产生假消息，也会让慢网络拖住数据库连接不释放。
 */
// 【注解】@Slf4j（来自 Lombok）：自动生成静态 `Logger log`，打印承载虚拟线程、云适配器名、事件 ID 与追踪编号。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：注册为 Spring 单例 Bean，使容器自动登记事件监听方法并套上 `@Async` 代理；等效于 `@Service`。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成单参构造器供 Spring 自动注入 `DomainEventPublisher`；等效于手工编写构造器。
@RequiredArgsConstructor
public class VisitorEventPublisher {

    // CloudEvents 1.0 事件来源 URI 标识（固定指向纯 JPA 访客模块）
    private static final String EVENT_SOURCE = "/svc-visitor-jpa";

    // 云中立领域事件发布端口（定义于 `spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/DomainEventPublisher.java`），
    // 具体实现由 `spring/lib_config/.../CloudMessagingAutoConfiguration.java` 按 `MESSAGING_PROVIDER` 装配
    private final DomainEventPublisher domainEventPublisher;

    // =========================================================================
    // 【分区】事务提交后异步 CloudEvents 发布回调（防事务回滚产生幽灵消息）
    // =========================================================================

    /**
     * 【作用与原理】仅在外层 JPA 主事务确认提交成功后，于独立 Java 25 虚拟线程中组装脱敏 CloudEvent（不含 {@code contact} 联系方式，
     * 正文仅取前 80 字预览）并通过 {@link DomainEventPublisher} 发布；外层主事务回滚时本方法完全不会被调用。
     *
     * @param event 由 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java}
     *              在主写事务中发布的不可变事件（定义于同包 {@code VisitorMessageSubmittedEvent.java}）
     */
    // 【注解】@Async（来自 Spring Framework）：切入后台 Java 25 虚拟线程异步执行外部推送，不阻塞主 HTTP 响应；
    //   等效替代为方法内手工 `CompletableFuture.runAsync(..., virtualThreadExecutor)`。
    @Async
    // 【注解】@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)（来自 Spring Transactions）：
    //   1. 作用与效果：把回调绑定到外层事务的提交后阶段；主事务 COMMIT 成功才执行，ROLLBACK 直接丢弃。
    //   2. 等效替代：若使用普通 `@EventListener` 会在事务提交前立即触发（回滚即发假消息）；
    //      或手工调用 `TransactionSynchronizationManager.registerSynchronization(...)` 注册 `afterCommit` 回调（样板代码繁琐）。
    // 【规则级别】《工程规范》 一切跨系统外部事件推送必须在 `AFTER_COMMIT` 阶段执行。
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVisitorMessageSubmitted(
            // 访客留言落库摘要事件，类定义见 `spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorMessageSubmittedEvent.java`，
            // 由 `VisitorService#submitMessage` 通过 `applicationEventPublisher.publishEvent(...)` 发布传入
            VisitorMessageSubmittedEvent event
    ) {
        // 使用 LinkedHashMap 保持 JSON 字段顺序确定，构建不含隐私联系方式的脱敏业务载荷
        Map<String, Object> payload = new LinkedHashMap<>();
        // 标记来源服务模块，便于双云日志区分 JPA 与 MyBatis 路线
        payload.put("service", "svc-visitor-jpa");
        // 写入数据库自增主键 ID
        payload.put("messageId", event.messageId());
        // 写入访客姓名
        payload.put("visitorName", event.visitorName());
        // 公司未填时以 "-" 占位
        payload.put("company", event.company() == null ? "-" : event.company());
        // 写入留言业务类型
        payload.put("messageType", event.messageType());
        // 截断前 80 字作为摘要预览，控制单条事件载荷体积
        payload.put("contentPreview", event.content().length() > 80
                ? event.content().substring(0, 80) + "..."
                : event.content());

        // 组装标准 CNCF CloudEvents 1.0 信封（定义于 `lib_common/.../event/CloudEventEnvelope.java`），透传 `traceId`
        CloudEventEnvelope envelope = CloudEventEnvelope.of(
                EVENT_SOURCE,
                CloudEventEnvelope.TYPE_VISITOR_INVITE_CREATED,
                "visitor-message:" + event.messageId(),
                event.traceId(),
                payload
        );

        // 输出虚拟线程名、云适配器名称、事件 ID 与追踪编号便于线上核查
        log.info("[VisitorEvent][JPA] 事务提交后在虚拟线程({})通过 provider={} 发布 CloudEvent id={} traceId={}",
                Thread.currentThread(), domainEventPublisher.providerName(), envelope.id(), event.traceId());
        // 委托当前激活的云中立发布器执行实际投递
        domainEventPublisher.publish(envelope);
    }
}
