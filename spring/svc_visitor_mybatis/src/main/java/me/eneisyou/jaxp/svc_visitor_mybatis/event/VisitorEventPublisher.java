// 声明本类所属包路径，位于纯 MyBatis 访客业务模块的事件（event）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.event;

// 引入 Lombok 必需参数构造器注解，为 private final 字段生成构造器供 Spring 依赖注入
import lombok.RequiredArgsConstructor;
// 引入 Lombok 日志门面生成注解，自动声明 private static final Logger log
import lombok.extern.slf4j.Slf4j;
// 引入公共标准 CloudEvents 1.0 事件信封对象（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/CloudEventEnvelope.java）
import me.eneisyou.jaxp.lib_common.event.CloudEventEnvelope;
// 引入云中立事件发布端口接口（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/DomainEventPublisher.java）
import me.eneisyou.jaxp.lib_common.event.DomainEventPublisher;
// 引入 Spring 异步方法执行注解（需配合 config/VisitorResilienceConfig.java 的 @EnableAsync 生效）
import org.springframework.scheduling.annotation.Async;
// 引入 Spring 通用组件注册注解
import org.springframework.stereotype.Component;
// 引入 Spring 事务事件阶段枚举（本类选用 AFTER_COMMIT 防事务回滚产生假消息）
import org.springframework.transaction.event.TransactionPhase;
// 引入 Spring 事务绑定事件监听注解
import org.springframework.transaction.event.TransactionalEventListener;

// 引入 JDK 有序键值对映射，保证构造的 JSON 载荷字段顺序确定
import java.util.LinkedHashMap;
// 引入 JDK Map 接口
import java.util.Map;

/**
 * 【文件定位】事务提交后虚拟线程异步 CloudEvents 发布器（{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPublisher.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 事务后置异步事件发布层（{@code event}）。
 * - 【作用与原理】
 *   组合使用 {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} 与 {@code @Async}：
 *   1. 当 {@code VisitorService#submitMessage} 发布 {@link VisitorMessageSubmittedEvent} 时，本方法不会立刻执行，
 *      而是先由 Spring 事务同步管理器暂存；
 *   2. 只有当外层 MyBatis JDBC 事务<b>真正 COMMIT 成功后</b>，才提交给 Java 25 虚拟线程异步构造标准 CloudEvents 1.0 信封，
 *      并委托 {@link DomainEventPublisher} 推送（生产按 {@code MESSAGING_PROVIDER} 自动切至 GCP Pub/Sub 或阿里云 EventBridge，离线单测走本地日志适配器）；
 *   3. 如果外层事务因限流或异常发生 ROLLBACK，该事件会被静默丢弃，彻底杜绝“库里没数据却发出了外部通知”的幽灵消息。
 * - 【依赖来源】
 *   - {@code DomainEventPublisher} Bean：由 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java}
 *     根据 {@code me.eneisyou.jaxp.config.messaging.provider} 自动装配（{@code local} / {@code gcp-pubsub} / {@code aliyun-eventbridge}）；
 *   - {@code @Async} 开关：{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/config/VisitorResilienceConfig.java} 上的 {@code @EnableAsync}。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPublisher.java} 逻辑完全一致，
 *   证明 Spring {@code @TransactionalEventListener} 依托统一的 {@code TransactionSynchronizationManager}，与底层用 MyBatis 还是 JPA 无关。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成 `private static final org.slf4j.Logger log = LoggerFactory.getLogger(...)`；
//   等效替代为手工声明 `Logger` 静态常量。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：将本类注册为 Spring 单例 Bean，使容器能够扫描并绑定下方事件监听方法与 `@Async` 代理；
//   等效替代为 `@Service`（元注解同为 `@Component`），事件监听基础设施组件用 `@Component` 语义更贴切。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成单参构造器供 Spring 自动注入 `DomainEventPublisher`；等效于手工编写构造器。
@RequiredArgsConstructor
public class VisitorEventPublisher {

    // CloudEvents 1.0 规范要求的 `source` 事件来源 URI 标识（固定指向纯 MyBatis 访客模块）
    private static final String EVENT_SOURCE = "/svc-visitor-mybatis";

    // 云中立领域事件发布端口（定义于 `spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/DomainEventPublisher.java`），
    // 具体实现由 `lib_config` 按配置项 `me.eneisyou.jaxp.config.messaging.provider` 自动注入
    private final DomainEventPublisher domainEventPublisher;

    // =========================================================================
    // 【分区】事务提交后异步 CloudEvents 发布回调（防事务回滚产生幽灵消息）
    // =========================================================================

    /**
     * 【作用与原理】仅在 {@code VisitorService#submitMessage} 对应的 JDBC 事务成功提交后，在独立 Java 25 虚拟线程中
     * 组装脱敏后的 CloudEvent（不含访客 {@code contact} 联系方式，正文仅保留前 80 字预览）并通过 {@link DomainEventPublisher} 发布。
     *
     * @param event 由 {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java}
     *              在主写事务中发布的不可变事件对象（定义于同包 {@code VisitorMessageSubmittedEvent.java}）
     */
    // 【注解】@Async（来自 Spring Framework）：
    //   1. 作用与效果：把本监听回调交给后台异步执行器运行（开启 `spring.threads.virtual.enabled=true` 后自动使用 Java 25 虚拟线程），
    //      使外部 HTTP 推送或网络抖动绝不拖慢主接口返回时间。
    //   2. 等效替代：方法体内手工 `CompletableFuture.runAsync(..., virtualThreadExecutor)`；注解写法无需显式管理线程池 Bean。
    @Async
    // 【注解】@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)（来自 Spring Transactions）：
    //   1. 作用与效果：把事件投递绑定到当前活跃事务的 `AFTER_COMMIT` 阶段；事务提交成功才触发，回滚则直接丢弃。
    //      （注意：默认 `fallbackExecution = false`，若发布者不在事务内则不触发，确保严格依赖事务边界。）
    //   2. 等效替代：若改用普通 `@EventListener`，事件会在事务尚未提交时立即同步触发，一旦外层事务后续回滚就会发出虚假通知；
    //      或手工调用 `TransactionSynchronizationManager.registerSynchronization(...)` 编写 `afterCommit()` 回调（样板代码繁琐）。
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVisitorMessageSubmitted(
            // 访客留言落库摘要事件，类定义见 `spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorMessageSubmittedEvent.java`，
            // 由 `VisitorService#submitMessage` 通过 `applicationEventPublisher.publishEvent(...)` 发布传入
            VisitorMessageSubmittedEvent event
    ) {
        // 使用 LinkedHashMap 保持 JSON 字段序列化顺序稳定，构建不含隐私 contact 的脱敏事件载荷
        Map<String, Object> payload = new LinkedHashMap<>();
        // 标记来源服务模块，便于双云监控区分 MyBatis 与 JPA 路线
        payload.put("service", "svc-visitor-mybatis");
        // 写入数据库回填后的留言主键 ID
        payload.put("messageId", event.messageId());
        // 写入访客姓名
        payload.put("visitorName", event.visitorName());
        // 公司未填时用 "-" 占位，避免下游展示出现 null 字符串
        payload.put("company", event.company() == null ? "-" : event.company());
        // 写入留言类型（GUESTBOOK / INTERVIEW_INVITE）
        payload.put("messageType", event.messageType());
        // 仅截取前 80 字预览放入外部消息载荷，控制单条事件体积
        payload.put("contentPreview", event.content().length() > 80
                ? event.content().substring(0, 80) + "..."
                : event.content());

        // 封装为标准 CloudEvents 1.0 信封（定义于 `lib_common/.../event/CloudEventEnvelope.java`），
        // 统一事件类型为 `me.eneisyou.visitor.invite.created`，透传主线程捕获的 `traceId`
        CloudEventEnvelope envelope = CloudEventEnvelope.of(
                EVENT_SOURCE,
                CloudEventEnvelope.TYPE_VISITOR_INVITE_CREATED,
                "visitor-message:" + event.messageId(),
                event.traceId(),
                payload
        );

        // 打印当前承载执行的虚拟线程对象、实际激活的云适配器名、事件 ID 与追踪编号
        log.info("[VisitorEvent][MyBatis] 事务提交后在虚拟线程({})通过 provider={} 发布 CloudEvent id={} traceId={}",
                Thread.currentThread(), domainEventPublisher.providerName(), envelope.id(), event.traceId());
        // 调用当前激活的云中立发布器执行实际投递（local 打日志 / gcp-pubsub 调 Pub/Sub / aliyun-eventbridge 调 EventBridge）
        domainEventPublisher.publish(envelope);
    }
}
