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
 * 【L1 文件定位】事务提交后虚拟线程异步事件发布器（JPA 版：{@code @TransactionalEventListener(AFTER_COMMIT)} + {@code @Async}）
 * <p>
 * - 职责：专门负责在访客留言数据库事务<b>确确实实提交成功之后</b>，再切到 Java 25 虚拟线程里去往 RabbitMQ 投递通知
 *   （当 {@code MQ_ENABLED=false} 时，则自动降级为虚拟线程本地结构化日志，确保零外部依赖也能跑通全链路）。
 * - 【事务教学重点：为什么绝不能在 {@code VisitorService#submitMessage} 里顺手直接调 {@code rabbitTemplate.convertAndSend}？】
 *   <ol>
 *     <li><b>杜绝事务回滚幽灵消息</b>：如果在事务提交前就把 MQ 消息发了出去，紧接着数据库因为唯一约束或网络闪断回滚了，
 *         留言压根没存进库，可下游消费者已经收到了一条根本不存在的“幽灵留言”！换成 {@code TransactionPhase.AFTER_COMMIT}
 *         后，只要外层事务发生回滚，Spring 就会自动丢弃这条待发事件，一条幽灵消息都不会漏出去。</li>
 *     <li><b>绝不让网络 I/O 拖着数据库连接一起干等</b>：把跨网络发 MQ 的耗时操作放进 {@code @Async} 虚拟线程里异步跑，
 *         主请求的数据库事务和连接池连接能够立刻释放，HTTP 接口响应速度也大幅提升。</li>
 *   </ol>
 * - 上下游引用：上游事件来自 {@code VisitorService#submitMessage}；当开启 MQ 时，发往主题交换机的消息会被 {@link VisitorEventConsumer} 订阅消费。
 */
// 【注解】@Slf4j：Lombok 编译期日志注解，为本类注入 SLF4J 日志记录器，用来在异步回调时打印当前虚拟线程名字和投递状态。
//   读者在本地或测试日志里看到 VirtualThread 字样时，就能亲眼确认 @Async 确实跑在 Java 25 虚拟线程上。
@Slf4j
// 【注解】@Component：将本发布器注册为 Spring 容器单例 Bean，让 Spring 事件监听器处理器在启动时自动扫描并挂载下方的事务事件回调方法。
//   本类本身不依赖具体的 JPA 或 MyBatis，完全只面向领域事件工作，保持消息通知与持久层彻底解耦。
@Component
public class VisitorEventPublisher {

    // 刻意通过 ObjectProvider 延迟获取 RabbitTemplate，这样在没连 RabbitMQ 的测试或无服务精简环境下也不会启动报错。
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final boolean mqEnabled;
    private final String exchange;

    public VisitorEventPublisher(
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
            // 【注解】@Value：从 application.yaml 或环境变量读取 me.eneisyou.mq.enabled 开关，找不到配置时安全回退为 false。
            //   当开关关闭时本发布器不尝试连 RabbitMQ，而是走虚拟线程本地日志分支，保证本地单测与云端缩容环境零报错。
            @Value("${me.eneisyou.mq.enabled:false}") boolean mqEnabled,
            // 【注解】@Value：从配置中心或环境变量读取目标 RabbitMQ 主题交换机名称，默认值为 me.eneisyou.events.exchange。
            //   发送消息时路由键固定为 visitor.invite.created，恰好能被消费端的通配符路由键 visitor.invite.# 精准匹配。
            @Value("${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}") String exchange
    ) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.mqEnabled = mqEnabled;
        this.exchange = exchange;
    }

    /**
     * 只有当发布事件的数据库主事务成功提交后，Spring 才会把本方法提交给异步虚拟线程执行器去跑。
     * 如果外层事务因为限流或其他异常发生回滚，本方法根本不会被触发，从而彻底杜绝幽灵通知。
     */
    // 【注解】@Async：声明本回调方法由 Spring 异步执行器放到后台独立线程执行，绝不卡住主 HTTP 请求的响应返回。
    //   因为 VisitorResilienceConfig 开启了 @EnableAsync 且配置打开了虚拟线程，每次回调都会由轻量的 Java 25 虚拟线程来跑。
    @Async
    // 【注解】@TransactionalEventListener：把事件监听挂钩到事务同步回调的 AFTER_COMMIT 阶段，确保数据真落盘后才触发通知。
    //   底层借助 TransactionSynchronizationManager 登记回调：外层事务提交就放行进入虚拟线程，外层事务回滚就直接丢弃事件。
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
            template.convertAndSend(exchange, "visitor.invite.created", payload);
            log.info("[VisitorEvent][JPA] 已投递 RabbitMQ exchange={} routingKey=visitor.invite.created payload={}",
                    exchange, payload);
        } catch (Exception ex) {
            log.warn("[VisitorEvent][JPA] RabbitMQ 投递失败已安全降级忽略 payload={} err={}", payload, ex.getMessage());
        }
    }
}
