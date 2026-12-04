package me.eneisyou.sp_svc_visitor_mybatis.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 【文件定位】事务提交后虚拟线程异步事件发布器（sp_svc_visitor_mybatis/.../mq/VisitorEventPublisher.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 异步事件与 RabbitMQ 发送组件层。
 * - 【作用与原理】
 *   通过组合 {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} 与 {@code @Async}，
 *   确保只有在 MyBatis 写入留言的 JDBC 事务<b>真正提交成功后</b>，才由 Java 25 虚拟线程向 RabbitMQ 发送通知消息
 *   （当 {@code me.eneisyou.mq.enabled=false} 时自动降级为虚拟线程本地结构化日志，不依赖外部 RabbitMQ 服务）。
 * - 【依赖来源】
 *   1. 本类标注 {@code @Component}，启动时由包扫描注册为 Spring 单例 Bean，其中的 {@code @TransactionalEventListener} 方法会自动登记到事件分发器；
 *   2. {@link RabbitTemplate} 由 {@code spring-boot-starter-rabbitmq} 的 {@code RabbitAutoConfiguration} 按需自动注册；
 *      这里用 {@link ObjectProvider} 延迟获取它，防止在离线测试或排除 RabbitMQ 自动配置的场景下因缺 Bean 导致启动失败；
 *   3. 后台异步线程执行能力依赖 {@code config/VisitorResilienceConfig.java} 上的 {@code @EnableAsync} 与 {@code application.yaml} 中的虚拟线程开关。
 * - 【调用链路】
 *   {@code VisitorService#submitMessage} 调用 {@code applicationEventPublisher.publishEvent(...)}
 *   -> Spring 事务同步管理器等待当前 JDBC 事务提交 -> 事务提交成功后，{@code @Async} 在 Java 25 虚拟线程中回调本类 {@link #onVisitorMessageSubmitted}
 *   -> 若 {@code mqEnabled=true} 则通过 {@code RabbitTemplate} 发送到交换机 {@code me.eneisyou.events.exchange}（路由键 {@code visitor.invite.created}）
 *   -> 交给 {@link VisitorEventConsumer} 消费。
 * - 【对比学习】
 *   {@code @TransactionalEventListener(AFTER_COMMIT)} 依托 Spring 事务同步机制工作，与底层是 JPA 还是纯 MyBatis 毫无关系；
 *   无论是 {@code sp_svc_visitor_jpa} 还是本模块，外层事务提交就放行、回滚就丢弃，表现完全一致。
 * - 【避坑提醒】
 *   【规则级别】[架构取舍] 绝不能在 {@code VisitorService#submitMessage} 事务尚未提交时直接同步调用 {@code rabbitTemplate.convertAndSend(...)}！
 *   否则一旦后续代码抛异常导致数据库回滚，外部消息队列却已经发出了“留言成功”通知，就会产生数据库查无此记录的“幽灵消息”。
 */
// 【注解】@Slf4j（Lombok）：编译期自动生成 SLF4J 日志记录器 log，用于打印异步虚拟线程名和 RabbitMQ 投递结果。
@Slf4j
// 【注解】@Component（Spring Framework）：将本事件发布器注册为 Spring 单例 Bean，供框架扫描并注册下方的事务提交后监听方法。
@Component
public class VisitorEventPublisher {

    // 【依赖来源】使用 ObjectProvider 包装由 RabbitAutoConfiguration 注册的 RabbitTemplate，缺失时不阻断容器启动。
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final boolean mqEnabled;
    private final String exchange;

    public VisitorEventPublisher(
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
            // 【注解】@Value("${me.eneisyou.mq.enabled:false}")（Spring Framework）：从配置或环境变量读取 MQ 开关，未配置时默认 false 走本地日志降级。
            @Value("${me.eneisyou.mq.enabled:false}") boolean mqEnabled,
            // 【注解】@Value("${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}")（Spring Framework）：读取主题交换机名，默认 me.eneisyou.events.exchange。
            @Value("${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}") String exchange
    ) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.mqEnabled = mqEnabled;
        this.exchange = exchange;
    }

    // =========================================================================
    // 【分区】事务提交后异步通知回调（防幽灵消息）
    // =========================================================================

    /**
     * 【作用与原理】仅在外层数据库事务成功提交后，于 Java 25 虚拟线程中推送访客留言通知；
     * 若外层因限流抛 429 或其他异常发生回滚，本方法根本不会被触发，从而彻底杜绝幽灵消息。
     */
    // 【注解】@Async（Spring Framework）：将发消息或写异步日志剥离到后台虚拟线程执行，避免 RabbitMQ 网络抖动拖慢主 HTTP 接口响应。
    // 【依赖来源】依赖 VisitorResilienceConfig 上的 @EnableAsync 与 application.yaml 中的 spring.threads.virtual.enabled=true 共同激活。
    @Async
    // 【注解】@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)（Spring 事务事件注解）：
    //   将监听回调严格安排在发布方 JDBC 事务成功提交之后；若外层事务回滚，事件直接丢弃。
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVisitorMessageSubmitted(VisitorMessageSubmittedEvent event) {
        String payload = "[%s] service=mybatis traceId=%s id=%d visitor=%s company=%s".formatted(
                event.messageType(), event.traceId(), event.messageId(), event.visitorName(),
                event.company() == null ? "-" : event.company()
        );

        if (!mqEnabled) {
            log.info("[VisitorEvent][MyBatis] MQ 开关未开启，已在虚拟线程({})内完成事务提交后本地异步通知: {}",
                    Thread.currentThread(), payload);
            return;
        }

        RabbitTemplate template = rabbitTemplateProvider.getIfAvailable();
        if (template == null) {
            log.warn("[VisitorEvent][MyBatis] 当前容器未装配 RabbitTemplate，自动降级为虚拟线程日志: {}", payload);
            return;
        }

        try {
            template.convertAndSend(exchange, "visitor.invite.created", payload);
            log.info("[VisitorEvent][MyBatis] 已投递 RabbitMQ exchange={} routingKey=visitor.invite.created payload={}",
                    exchange, payload);
        } catch (Exception ex) {
            log.warn("[VisitorEvent][MyBatis] RabbitMQ 投递失败已安全降级忽略 payload={} err={}", payload, ex.getMessage());
        }
    }
}
