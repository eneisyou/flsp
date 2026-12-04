package me.eneisyou.sp_svc_visitor_jpa.mq;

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
 * 【文件定位】RabbitMQ 声明式队列拓扑与死信队列（DLQ）兜底消费者（sp_svc_visitor_jpa/.../mq/VisitorEventConsumer.java）
 * <p>
 * - 所属层级：微服务异步消息消费层（JPA 版）。
 * - 【作用与原理】
 *   仅在配置项 {@code me.eneisyou.mq.enabled=true}（即环境变量 {@code MQ_ENABLED=true}）时生效，自动向 RabbitMQ 声明两套结构并启动监听：
 *   1. {@link #handleVisitorInvite}：声明持久化的 JPA 专属主业务队列，配置死信交换机转发参数，并订阅主题交换机；
 *   2. {@link #handleDeadLetter}：订阅死信队列，接收主队列中消费失败被拒或超时的异常消息并输出错误日志，
 *      防止坏消息不断重试堵塞主业务队列。
 * - 【依赖来源】
 *   底层的 {@code RabbitListenerContainerFactory} 与 {@code ConnectionFactory} 由 Spring Boot 4 的
 *   {@code spring-boot-starter-rabbitmq} 自动配置类（{@code RabbitAutoConfiguration}）依据 {@code application.yaml}
 *   中的 {@code spring.rabbitmq.*} 配置自动注册为 Spring Bean，并在启动时自动扫描本类中的 {@code @RabbitListener} 方法。
 * - 【调用链路】
 *   {@code VisitorService#submitMessage} 提交数据库事务
 *   -> {@link VisitorEventPublisher#onVisitorMessageSubmitted} 在事务提交后切入虚拟线程发送到主题交换机 {@code me.eneisyou.events.exchange}（路由键 {@code visitor.invite.created}）
 *   -> RabbitMQ 按通配符 {@code visitor.invite.#} 路由至本类 {@link #handleVisitorInvite}；
 *   若消费失败被拒或超时 -> RabbitMQ 自动经死信交换机 {@code me.eneisyou.dlx.exchange}（路由键 {@code visitor.invite.jpa.dlq}）转入死信队列
 *   -> 本类 {@link #handleDeadLetter} 兜底记录错误日志供人工排查。
 * - 【对比学习】
 *   本服务的队列名带有 {@code sp-svc-visitor-jpa} 前缀，死信路由键为 {@code visitor.invite.jpa.dlq}；
 *   {@code sp_svc_visitor_mybatis} 使用独立的前缀与死信路由键。即使两个对照服务同时连上同一台本地 RabbitMQ，
 *   也能各自独立收到同一主题交换机发出的通知，既不会互相抢夺消息，也不会因为死信参数不同导致队列声明冲突。
 */
// 【注解】@Slf4j（来自 Lombok）：自动生成 SLF4J 日志对象 `log`，用于在正常消费和死信兜底告警时打印消息内容。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：将本类注册为 Spring 单例 Bean，供 Spring AMQP 监听器处理器扫描并启动消息监听容器。
@Component
// 【注解】@ConditionalOnProperty（来自 Spring Boot）：条件装配开关，只有当 `me.eneisyou.mq.enabled` 明确设为 `true` 时才创建本 Bean。
// 【作用与原理】在单元测试或没有 RabbitMQ 的云端精简部署环境中，默认值 `false` 会让整个消费者跳过加载，避免应用启动时反复重连不存在的 RabbitMQ 报错。
// 【规则级别】[架构取舍] 通过属性开关实现“本地零外部中间件可跑、开启 Docker Compose 后即刻连通真实 RabbitMQ”。
@ConditionalOnProperty(prefix = "me.eneisyou.mq", name = "enabled", havingValue = "true")
public class VisitorEventConsumer {

    // =========================================================================
    // 【分区】一、主业务队列消费者（订阅访客邀约事件并配置死信转发参数）
    // =========================================================================

    /**
     * 【作用与原理】声明持久化主业务队列、配置死信转发参数并订阅主题交换机，接收数据库事务提交后发出的访客邀约通知。
     * 当消费过程抛出不可重试异常时，RabbitMQ 会根据队列上的死信参数自动将该消息转发至死信交换机，避免坏消息卡住后续正常消息。
     */
    // 【注解】@RabbitListener（来自 Spring AMQP）：声明消息监听入口，应用启动时自动拉起后台监听容器从目标队列拉取消息并交给本方法处理。
    // 【注解】@QueueBinding（来自 Spring AMQP）：用声明式注解一次性向 RabbitMQ 幂等创建队列、交换机及路由匹配规则，无需额外手写大量配置 Bean。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue（来自 Spring AMQP）：声明持久化主业务队列 `me.eneisyou.sp-svc-visitor-jpa.invite.queue`（`durable = "true"` 保证 RabbitMQ 重启后队列不丢失）。
            value = @Queue(
                    value = "me.eneisyou.sp-svc-visitor-jpa.invite.queue",
                    durable = "true",
                    arguments = {
                            // 【注解】@Argument（来自 Spring AMQP）：为队列设置 AMQP 扩展参数 `x-dead-letter-exchange`，指定死信消息转交的死信交换机名称。
                            // 【避坑提醒】此处名称必须与下方死信监听声明的交换机名称完全一致，否则死信会被 RabbitMQ 静默丢弃。
                            @Argument(name = "x-dead-letter-exchange", value = "me.eneisyou.dlx.exchange"),
                            // 【注解】@Argument（来自 Spring AMQP）：设置 AMQP 扩展参数 `x-dead-letter-routing-key`，指定转入死信交换机时携带的精确路由键。
                            @Argument(name = "x-dead-letter-routing-key", value = "visitor.invite.jpa.dlq")
                    }
            ),
            // 【注解】@Exchange（来自 Spring AMQP）：声明主题类型（`TOPIC`）业务主交换机，默认名称为 `me.eneisyou.events.exchange`，支持配置覆盖。
            // 【作用与原理】主题交换机配合通配符路由键 `visitor.invite.#`，后续新增 `visitor.invite.approved` 等细分事件时无需修改交换机结构。
            exchange = @Exchange(value = "${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}", type = ExchangeTypes.TOPIC),
            key = "visitor.invite.#"
    ))
    public void handleVisitorInvite(String payload) {
        log.info("[VisitorConsumer][JPA] 收到访客邀约通知消息: {}", payload);
    }

    // =========================================================================
    // 【分区】二、死信队列（DLQ）兜底消费者
    // =========================================================================

    /**
     * 【作用与原理】订阅 JPA 版专属死信队列，兜底接收从主队列转入的失败消息并打印高优先级错误日志，方便人工介入复盘和补偿处理。
     */
    // 【注解】@RabbitListener + @QueueBinding（来自 Spring AMQP）：声明并监听死信队列与直连类型死信交换机的路由关系，确保每条失败消息都可追溯。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue（来自 Spring AMQP）：声明持久化死信队列 `me.eneisyou.sp-svc-visitor-jpa.invite.dlq`，保障等待人工排查的异常消息在重启后依然留存。
            value = @Queue(value = "me.eneisyou.sp-svc-visitor-jpa.invite.dlq", durable = "true"),
            // 【注解】@Exchange（来自 Spring AMQP）：声明直连类型（`DIRECT`）死信交换机，按路由键精确匹配，保证不同服务的死信各进各的队列不串台。
            exchange = @Exchange(value = "${me.eneisyou.mq.dlx-exchange:me.eneisyou.dlx.exchange}", type = ExchangeTypes.DIRECT),
            key = "visitor.invite.jpa.dlq"
    ))
    public void handleDeadLetter(String payload) {
        log.error("[VisitorConsumer][JPA][DLQ] 捕获死信消息需人工介入排查: {}", payload);
    }
}
