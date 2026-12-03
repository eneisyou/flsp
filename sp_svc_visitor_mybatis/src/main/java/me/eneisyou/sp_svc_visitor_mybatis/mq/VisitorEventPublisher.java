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
 * 【L1 文件定位】事务提交后虚拟线程异步事件发布器（MyBatis 版：{@code @TransactionalEventListener(AFTER_COMMIT)} + {@code @Async}）
 * <p>
 * - 职责：保证只有在 MyBatis 写入留言的 JDBC 数据库事务<b>真正提交成功后</b>，才把通知任务交给 Java 25 虚拟线程
 *   发往 RabbitMQ（或在 {@code MQ_ENABLED=false} 时降级为虚拟线程本地结构化日志）。
 * - 【跨持久层事务事件教学要点】
 *   {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} 依赖的是 Spring 事务同步管理器，
 *   与底层是 Hibernate 还是 MyBatis 毫无耦合！只要外层方法运行在 {@code @Transactional} 中，提交就触发、回滚就丢弃，
 *   彻底杜绝「消息已经发出去了，结果数据库事务最后回滚」造成的幽灵消息故障。
 * - 上下游引用：由 {@code VisitorService#submitMessage} 发布事件触发，开启 MQ 时发往交换机交由 {@link VisitorEventConsumer} 消费。
 */
// 【注解】@Slf4j：Lombok 编译期日志注解，注入 SLF4J 日志记录器用来输出异步虚拟线程名称和 RabbitMQ 投递结果。
//   在本地无 MQ 跑单测时，观察日志中的 VirtualThread 标识即可直观确认虚拟线程异步回调已生效。
@Slf4j
// 【注解】@Component：将本事件发布器注册为 Spring 单例 Bean，供框架在启动期扫描并登记下方的事务提交后回调监听器。
//   将发消息的副作用与 VisitorService 拆分开来，也让核心业务层保持专注干净、易于单独测试。
@Component
public class VisitorEventPublisher {

    // 使用 ObjectProvider 延迟按需获取 RabbitTemplate，确保在离线单测或未装配 RabbitMQ 时容器依然平滑启动。
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final boolean mqEnabled;
    private final String exchange;

    public VisitorEventPublisher(
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
            // 【注解】@Value：从 application.yaml 或环境变量读取 me.eneisyou.mq.enabled 开关，未设置时默认 false 走本地降级模式。
            //   这样开发者在未启动 Docker RabbitMQ 的机器上也能顺畅运行本服务及全部自动化测试。
            @Value("${me.eneisyou.mq.enabled:false}") boolean mqEnabled,
            // 【注解】@Value：从配置读取 RabbitMQ 主题交换机名称，默认使用全仓统一的 me.eneisyou.events.exchange。
            //   发出的路由键固定为 visitor.invite.created，能够被对应消费者的通配符路由键 visitor.invite.# 命中。
            @Value("${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}") String exchange
    ) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.mqEnabled = mqEnabled;
        this.exchange = exchange;
    }

    /**
     * 仅在发布方数据库事务成功提交之后，由 Spring 异步执行器在 Java 25 虚拟线程上回调本方法推送通知。
     * 若外层因为限流抛 429 或其他异常发生回滚，本方法根本不会被调用，做到零幽灵消息。
     */
    // 【注解】@Async：把网络发 MQ 或日志通知从主 HTTP 请求线程剥离到后台虚拟线程异步执行，避免网络延迟拉长接口响应与连接占用时间。
    //   依赖 VisitorResilienceConfig 上的 @EnableAsync 与 application.yaml 中的虚拟线程开关共同生效。
    @Async
    // 【注解】@TransactionalEventListener：将监听时机精确挂钩在事务生命周期的 AFTER_COMMIT 阶段，保证数据库落盘成功才放行通知。
    //   即便底层是纯 MyBatis 的 JDBC 事务管理器，Spring 事务同步机制同样严格保障回滚时自动丢弃待发事件。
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
