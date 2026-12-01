package me.eneisyou.sp_svc_visitor.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Argument;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 【L1 文件定位】RabbitMQ 声明式拓扑绑定与死信队列（DLQ）消费者
 * <p>
 * - 职责：
 *   1) 业务消费端（{@link #handleVisitorInvite}）：自动声明持久化队列、绑定 Topic 交换机，并挂载死信交换机参数；
 *   2) 死信兜底端（{@link #handleDeadLetter}）：接收消费失败/被拒绝/超时的死信消息，落盘告警供人工排查，防止毒丸消息无限重试阻塞主队列！
 * - 上下游引用：
 *   * 生产端：{@link VisitorEventPublisher} 往 {@code me.eneisyou.events.exchange} 投递 {@code visitor.invite.created}；
 *   * 中间件：本地 {@code docker-compose.yml} 中的 RabbitMQ 4（管理台 {@code http://localhost:15672} 可直接查看自动建好的拓扑）。
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期自动生成 private static final Logger log = LoggerFactory.getLogger(VisitorEventConsumer.class)
@Slf4j
// 【注解】@Component：将本消费者类注册为 Spring IoC 容器托管的单例 Bean，供 Spring AMQP 扫描其中的 @RabbitListener 方法
@Component
// 【注解】@ConditionalOnProperty：Spring Boot 条件装配注解，仅当配置项 me.eneisyou.mq.enabled == "true" 时才创建本 Bean
//   - 底层机制：在容器解析 BeanDefinition 阶段动态求值，未命中时整个类不会被实例化，也不会向 RabbitMQ 建立任何长连接；
//   - [强制/Serverless 铁律 #3] 云端 Cloud Run / FC 无 HTTP 流量时会冻结 CPU 甚至缩容至 0，常驻 MQ 消费者无法存活；
//     通过此条件注解在云端设 MQ_ENABLED=false 优雅静默，本地开启 Docker Compose 时设 MQ_ENABLED=true 即刻激活全套 RabbitMQ + DLQ 消费演示！
@ConditionalOnProperty(prefix = "me.eneisyou.mq", name = "enabled", havingValue = "true")
public class VisitorEventConsumer {

    /**
     * 【作用】声明式一键创建队列、Topic 交换机并完成路由绑定（无需手写十几个 {@code @Bean Queue/Exchange/Binding} 样板代码）。
     * 【原理/死信路由机制】
     * - {@code durable = "true"}：RabbitMQ 重启后队列元数据不丢失；
     * - {@code x-dead-letter-exchange} + {@code x-dead-letter-routing-key}：一旦本方法抛出不可重试异常（如 {@code AmqpRejectAndDontRequeueException}），
     *   RabbitMQ Broker 会自动把该消息转发到死信交换机 {@code me.eneisyou.dlx.exchange}，再由下方 {@link #handleDeadLetter} 捕获！
     * - {@code key = "visitor.invite.#"}：Topic 模式下 {@code #} 匹配零个或多个单词（命中 {@code visitor.invite.created} 等）。
     */
    // 【注解】@RabbitListener：Spring AMQP 核心消费注解，为本方法自动创建 SimpleMessageListenerContainer 订阅指定队列
    // 【注解】@QueueBinding：声明式绑定（Queue + Exchange + RoutingKey 三合一），应用启动时自动通过 RabbitAdmin 向 Broker 幂等声明拓扑
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue：声明持久化业务队列 me.eneisyou.sp-svc-visitor.invite.queue，并挂载死信扩展参数
            value = @Queue(
                    value = "me.eneisyou.sp-svc-visitor.invite.queue",
                    durable = "true",
                    arguments = {
                            // 【注解】@Argument：向 RabbitMQ 队列声明附加 AMQP x-arguments（此处绑定死信交换机 DLX）
                            @Argument(name = "x-dead-letter-exchange", value = "me.eneisyou.dlx.exchange"),
                            // 【注解】@Argument：指定死信转发时使用的路由键（精准路由到下方 DLQ 队列）
                            @Argument(name = "x-dead-letter-routing-key", value = "visitor.invite.dlq")
                    }
            ),
            // 【注解】@Exchange：声明 Topic 类型主题交换机（支持 SpEL/占位符读取配置项，默认 me.eneisyou.events.exchange）
            exchange = @Exchange(value = "${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}", type = ExchangeTypes.TOPIC),
            key = "visitor.invite.#"
    ))
    public void handleVisitorInvite(String payload) {
        log.info("[VisitorConsumer] 消费访客邀约通知: {}", payload);
    }

    /**
     * 【作用】死信队列（Dead Letter Queue, DLQ）专属消费者，使用精确匹配的 {@code DIRECT} 交换机兜底处理所有异常遗留消息。
     * 【性质】[消息队列可靠性最佳实践] 任何生产业务队列都应配套 DLQ，做到“故障可观测、消息零丢失、主队列不卡死”。
     */
    // 【注解】@RabbitListener + @QueueBinding：订阅死信队列，兜底消费所有从主队列流转过来的失败消息
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue：声明持久化死信队列 me.eneisyou.sp-svc-visitor.invite.dlq
            value = @Queue(value = "me.eneisyou.sp-svc-visitor.invite.dlq", durable = "true"),
            // 【注解】@Exchange：声明 DIRECT 精确匹配死信交换机（默认 me.eneisyou.dlx.exchange）
            exchange = @Exchange(value = "${me.eneisyou.mq.dlx-exchange:me.eneisyou.dlx.exchange}", type = ExchangeTypes.DIRECT),
            key = "visitor.invite.dlq"
    ))
    public void handleDeadLetter(String payload) {
        log.error("[VisitorConsumer][DLQ] 捕获死信消息需人工介入: {}", payload);
    }
}
