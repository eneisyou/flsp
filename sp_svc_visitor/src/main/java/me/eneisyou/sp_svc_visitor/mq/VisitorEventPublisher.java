package me.eneisyou.sp_svc_visitor.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 【L1 文件定位】事务提交后异步事件发布器（{@code @TransactionalEventListener(AFTER_COMMIT)} + Java 25 虚拟线程 {@code @Async}）
 * <p>
 * - 职责：保证只有在访客留言数据库事务<b>真正 COMMIT 成功之后</b>，才在虚拟线程中异步推送至 RabbitMQ
 *   （或在 Serverless 降级模式下完成虚拟线程日志通知）。
 * - 为什么绝不能直接在 {@code VisitorService#submitMessage} 里同步调用 {@code rabbitTemplate.convertAndSend}？
 *   <ol>
 *     <li><b>杜绝幽灵消息</b>：若在事务中发了 MQ，随后数据库提交因约束冲突回滚，下游消费者就会收到一条根本不存在的“幽灵留言”！
 *         使用 {@code TransactionPhase.AFTER_COMMIT} 从根源彻底解决该问题；</li>
 *     <li><b>缩短数据库连接占用时间</b>：把网络 I/O（发 MQ / 发邮件）通过 {@code @Async} 剥离到虚拟线程异步执行，
 *         主请求不等待 MQ RTT，响应延迟骤降且 HikariCP 连接立刻释放回池。</li>
 *   </ol>
 * - 上下游引用：
 *   * 触发源：{@code VisitorService#submitMessage}；
 *   * 消费者：{@link VisitorEventConsumer}（监听 {@code visitor.invite.#} + 死信队列 DLQ）。
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期注入 SLF4J Logger 实例用于输出虚拟线程与 MQ 投递轨迹
@Slf4j
// 【注解】@Component：注册本事件监听器为 Spring 容器单例 Bean，由 EventListenerMethodProcessor 自动扫描并挂载事务事件回调
@Component
public class VisitorEventPublisher {

    // 【技巧】使用 ObjectProvider<RabbitTemplate> 而非直接注入 RabbitTemplate：
    //   当测试环境或 Serverless 精简模式未装配 RabbitMQ 时，getIfAvailable() 优雅返回 null 而不导致启动报 NoSuchBeanDefinitionException
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final boolean mqEnabled;
    private final String exchange;

    public VisitorEventPublisher(
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
            // 【注解】@Value：从 Spring Environment（application.yaml / 环境变量）注入配置值，冒号后 ":false" 为兜底默认值
            //   - [联动] 对应 application.yaml 中的 me.eneisyou.mq.enabled（默认由 MQ_ENABLED 控制）
            @Value("${me.eneisyou.mq.enabled:false}") boolean mqEnabled,
            // 【注解】@Value：注入目标 RabbitMQ Topic 交换机名称（默认 me.eneisyou.events.exchange）
            @Value("${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}") String exchange
    ) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.mqEnabled = mqEnabled;
        this.exchange = exchange;
    }

    /**
     * 【作用】事务提交后由 Spring 异步执行器在 Java 25 虚拟线程上回调本方法。
     * 【原理/注解组合黄金搭档】
     * - {@code @Async}：由 {@code VisitorResilienceConfig} 的 {@code @EnableAsync} + {@code spring.threads.virtual.enabled=true}
     *   驱动，打印 {@code Thread.currentThread()} 可直观看到类似 {@code VirtualThread[#xx]} 的虚拟线程标识；
     * - {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)}：仅在发布方事务成功提交后触发，
     *   事务回滚时自动丢弃事件（若在无事务环境中发布，默认不触发；如需兼容无事务可配 {@code fallbackExecution = true}）。
     * 【性质】[Spring 企业级事件驱动最佳实践]
     */
    // 【注解】@Async：声明本方法通过 AOP 代理提交到异步线程池（本服务开启虚拟线程后即为 JDK 25 VirtualThread）执行，绝不阻塞主请求响应
    //   - [强制] 必须配合 VisitorResilienceConfig 上的 @EnableAsync 才生效。
    @Async
    // 【注解】@TransactionalEventListener：将 Spring 应用事件监听绑定到当前数据库事务生命周期的 AFTER_COMMIT 阶段
    //   - 底层机制：发布事件时通过 TransactionSynchronizationManager 注册回调，仅当数据库 COMMIT 成功后才放行调用；
    //   - [规范] 彻底杜绝“消息已发出但数据库回滚”导致的幽灵消息事故！
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVisitorMessageSubmitted(VisitorMessageSubmittedEvent event) {
        String payload = "[%s] traceId=%s id=%d visitor=%s company=%s".formatted(
                event.messageType(), event.traceId(), event.messageId(), event.visitorName(),
                event.company() == null ? "-" : event.company()
        );

        if (!mqEnabled) {
            // 【演示】日志中直接打印 Thread.currentThread()，实证当前正运行在 Java 25 虚拟线程上
            log.info("[VisitorEvent] MQ 未启用（Serverless 降级模式），使用虚拟线程({})异步处理通知: {}",
                    Thread.currentThread(), payload);
            return;
        }

        RabbitTemplate template = rabbitTemplateProvider.getIfAvailable();
        if (template == null) {
            log.warn("[VisitorEvent] RabbitTemplate 不可用，降级为本地虚拟线程日志: {}", payload);
            return;
        }

        try {
            // 【联动】routingKey "visitor.invite.created" 会被 VisitorEventConsumer 的通配符 "visitor.invite.#" 路由命中
            template.convertAndSend(exchange, "visitor.invite.created", payload);
            log.info("[VisitorEvent] 已投递 RabbitMQ routingKey=visitor.invite.created payload={}", payload);
        } catch (Exception ex) {
            log.warn("[VisitorEvent] RabbitMQ 投递失败已降级忽略 payload={} err={}", payload, ex.getMessage());
        }
    }
}
