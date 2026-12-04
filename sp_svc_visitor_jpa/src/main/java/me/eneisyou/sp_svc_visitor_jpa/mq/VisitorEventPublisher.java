package me.eneisyou.sp_svc_visitor_jpa.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 【文件定位】事务提交后虚拟线程异步事件发布器（sp_svc_visitor_jpa/.../mq/VisitorEventPublisher.java）
 * <p>
 * - 所属层级：微服务事务后置事件与异步消息发布层（JPA 版）。
 * - 【作用与原理】
 *   监听由 {@code VisitorService#submitMessage} 在数据库写事务中发出的 {@link VisitorMessageSubmittedEvent}，
 *   但通过 {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} 强制推迟到数据库主事务
 *   <b>真正提交成功之后</b>，再由 {@code @Async} 切入 Java 25 虚拟线程发送 RabbitMQ 通知
 *   （当 {@code me.eneisyou.mq.enabled=false} 时自动降级为虚拟线程本地结构化日志）。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code rabbitTemplateProvider}：通过 Spring 的 {@link ObjectProvider} 延迟按需获取 {@link RabbitTemplate}
 *         （由 {@code spring-boot-starter-rabbitmq} 的 {@code RabbitAutoConfiguration} 自动注册为 Bean），
 *         即使在未装配 RabbitMQ 的极简测试环境中也不会因缺少 Bean 启动失败；</li>
 *     <li>{@code mqEnabled} / {@code exchange}：通过 {@code @Value} 从 {@code application.yaml} 或环境变量读取。</li>
 *   </ul>
 * - 【调用链路】
 *   {@code VisitorService#submitMessage} 调用 {@code ApplicationEventPublisher#publishEvent}
 *   -> Spring 将本监听回调注册到当前线程的 {@code TransactionSynchronizationManager}
 *   -> 若外层事务回滚，事件直接丢弃；若外层事务提交成功，Spring 通过 {@code VisitorResilienceConfig} 的 {@code @EnableAsync}
 *      将 {@link #onVisitorMessageSubmitted} 交给 Java 25 虚拟线程执行
 *   -> 发送至 RabbitMQ 交换机 {@code me.eneisyou.events.exchange}（由 {@link VisitorEventConsumer} 消费）。
 * - 【避坑提醒】为什么不能在 {@code VisitorService#submitMessage} 里直接调用 {@code rabbitTemplate.convertAndSend(...)}？
 *   1. 防止事务回滚发出幽灵消息：如果数据库事务还没提交就把消息发往 RabbitMQ，随后数据库因唯一约束、连接闪断或后续代码抛异常而回滚，
 *      留言并没有保存进数据库，下游消费者却已经收到了一条根本不存在的“幽灵留言”。改为 {@code AFTER_COMMIT} 后，只要外层事务回滚，
 *      待发事件会被自动丢弃；
 *   2. 避免网络 I/O 长时间占住数据库连接：将跨网络发送 MQ 消息移到 {@code @Async} 虚拟线程里异步执行，
 *      外层事务在数据库提交后即可立刻归还数据库连接池连接，同时大幅缩短主 HTTP 请求的响应耗时。
 */
// 【注解】@Slf4j（来自 Lombok）：生成 SLF4J 日志记录器，用于在虚拟线程回调里输出线程名称、追踪编号与消息投递结果。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：将本类注册为 Spring 单例 Bean，使 Spring 事件监听处理器能够自动扫描并注册下方的事务监听方法。
@Component
public class VisitorEventPublisher {

    // 【依赖来源】包装 `RabbitTemplate`（由 `RabbitAutoConfiguration` 自动配置注册）的延迟获取容器，在无 MQ 环境下可安全返回 `null`。
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final boolean mqEnabled;
    private final String exchange;

    public VisitorEventPublisher(
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
            // 【注解】@Value（来自 Spring Framework）：从 `application.yaml` 或环境变量读取 `me.eneisyou.mq.enabled`，未配置时默认回退为 `false`。
            @Value("${me.eneisyou.mq.enabled:false}") boolean mqEnabled,
            // 【注解】@Value（来自 Spring Framework）：读取目标 RabbitMQ 主题交换机名称，未配置时默认使用 `me.eneisyou.events.exchange`。
            @Value("${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}") String exchange
    ) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.mqEnabled = mqEnabled;
        this.exchange = exchange;
    }

    /**
     * 【作用与原理】仅在外层数据库主事务确认提交成功后，由异步虚拟线程执行消息推送；
     * 若外层事务因限流 429 或其他异常发生回滚，Spring 不会触发本方法，从根源杜绝幽灵通知。
     */
    // 【注解】@Async（来自 Spring Framework）：将本方法交由 Spring 异步执行器在后台线程运行，不阻塞主 HTTP 请求返回。
    // 【依赖来源】由 `VisitorResilienceConfig` 上的 `@EnableAsync` 激活；结合 `application.yaml` 中的 `spring.threads.virtual.enabled=true`，
    //   Spring Boot 4 会自动将异步任务调度到 Java 25 虚拟线程执行。
    @Async
    // 【注解】@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)（来自 Spring Framework）：
    //   将本监听方法挂载到当前数据库事务的提交后同步回调阶段；只有主事务提交成功才触发，回滚则直接丢弃。
    // 【规则级别】[工程规范] 跨系统的消息队列发送、邮件通知等外部副作用，都应放在 `AFTER_COMMIT` 之后执行。
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVisitorMessageSubmitted(VisitorMessageSubmittedEvent event) {
        String payload = "[%s] service=jpa traceId=%s id=%d visitor=%s company=%s".formatted(
                event.messageType(), event.traceId(), event.messageId(), event.visitorName(),
                event.company() == null ? "-" : event.company()
        );

        if (!mqEnabled) {
            log.info("[VisitorEvent][JPA] MQ 开关未开启，已在虚拟线程({})内完成事务提交后本地异步通知: {}",
                    Thread.currentThread(), payload);
            return;
        }

        RabbitTemplate template = rabbitTemplateProvider.getIfAvailable();
        if (template == null) {
            log.warn("[VisitorEvent][JPA] 当前容器未装配 RabbitTemplate，自动降级为虚拟线程日志: {}", payload);
            return;
        }

        try {
            // 【作用与原理】路由键 `visitor.invite.created` 会被消费端 `VisitorEventConsumer` 上的通配符 `visitor.invite.#` 精准匹配。
            template.convertAndSend(exchange, "visitor.invite.created", payload);
            log.info("[VisitorEvent][JPA] 已投递 RabbitMQ exchange={} routingKey=visitor.invite.created payload={}",
                    exchange, payload);
        } catch (Exception ex) {
            // 【作用与原理】消息通知属于主流程之外的非核心副链路，RabbitMQ 临时不可用时只记录告警日志，绝不影响主业务数据一致性。
            log.warn("[VisitorEvent][JPA] RabbitMQ 投递失败已安全降级忽略 payload={} err={}", payload, ex.getMessage());
        }
    }
}
