package me.eneisyou.sp_svc_visitor_mybatis.mq;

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
 * 【文件定位】RabbitMQ 声明式拓扑创建与死信队列（DLQ）兜底消费者（sp_svc_visitor_mybatis/.../mq/VisitorEventConsumer.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 异步消息消费与死信兜底层。
 * - 【作用与原理】
 *   仅在显式开启 {@code me.eneisyou.mq.enabled=true}（环境变量 {@code MQ_ENABLED=true}）时注册生效；
 *   通过声明式注解自动向 RabbitMQ 幂等创建 MyBatis 版专属主队列、订阅主题交换机，并配置死信交换机（DLX）与死信队列（DLQ），
 *   使消费失败被拒绝的异常消息自动转入死信队列保留排查，不会堵死主业务队列。
 * - 【依赖来源】
 *   本类标注 {@code @Component} 与 {@code @ConditionalOnProperty}，只有开关为 {@code true} 时才进入 Spring 容器；
 *   由 {@code spring-boot-starter-rabbitmq} 的 {@code RabbitAnnotationDrivenConfiguration} 自动扫描 {@code @RabbitListener}
 *   并创建后台消费监听容器，连接参数来自 {@code application.yaml} 的 {@code spring.rabbitmq.*}。
 * - 【数据流向】
 *   {@link VisitorEventPublisher} 在事务提交后向 {@code me.eneisyou.events.exchange} 发送路由键 {@code visitor.invite.created} 的消息
 *   -> 命中主队列路由规则 {@code visitor.invite.#} 进入 {@link #handleVisitorInvite(String)} 消费；
 *   若消息处理失败被拒绝，RabbitMQ 按 {@code x-dead-letter-exchange} 与 {@code x-dead-letter-routing-key} 自动转发到
 *   {@code me.eneisyou.dlx.exchange} -> 落入死信队列 {@code me.eneisyou.sp-svc-visitor-mybatis.invite.dlq}
 *   -> 由 {@link #handleDeadLetter(String)} 打印错误告警日志供人工介入。
 * - 【对比学习】
 *   本消费者刻意使用带有 {@code sp-svc-visitor-mybatis} 前缀的专属主队列名、死信队列名和死信路由键，
 *   与 {@code sp_svc_visitor_jpa} 各自独立收信互不抢占，支持两套对照组同时连接同一个本地 RabbitMQ 实例并行观察。
 */
// 【注解】@Slf4j（Lombok）：编译期自动生成 SLF4J 日志记录器 log，用 [VisitorConsumer][MyBatis] 前缀清晰区分双服务日志。
@Slf4j
// 【注解】@Component（Spring Framework）：满足下方条件开关时注册为 Spring 单例 Bean，供 Spring AMQP 启动监听容器。
@Component
// 【注解】@ConditionalOnProperty（Spring Boot）：仅当 me.eneisyou.mq.enabled 显式等于 true 时才创建本 Bean，默认 false 保持静默。
// 【规则级别】[工程规范] 离线跑单元测试或部署在按量缩容至零的无服务环境时，不应强依赖外部 RabbitMQ 常驻连接。
@ConditionalOnProperty(prefix = "me.eneisyou.mq", name = "enabled", havingValue = "true")
public class VisitorEventConsumer {

    // =========================================================================
    // 【分区】一、主业务队列消费者（挂载死信转发规则）
    // =========================================================================

    /**
     * 【作用与原理】声明式创建持久化主队列、设置死信转发参数并订阅主题交换机，接收数据库提交成功后发出的访客留言通知。
     */
    // 【注解】@RabbitListener（Spring AMQP）：拉起后台消息监听容器持续消费下方队列的消息并回调本方法。
    // 【注解】@QueueBinding（Spring AMQP）：一次性声明队列、交换机以及路由键对应关系，启动时幂等同步到 RabbitMQ，省去手写多个 @Bean。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue（Spring AMQP）：声明持久化主队列 me.eneisyou.sp-svc-visitor-mybatis.invite.queue（durable=true），并附加死信参数。
            value = @Queue(
                    value = "me.eneisyou.sp-svc-visitor-mybatis.invite.queue",
                    durable = "true",
                    arguments = {
                            // 【注解】@Argument（Spring AMQP）：配置队列参数 x-dead-letter-exchange，指定消息被拒绝或过期后转往哪个死信交换机。
                            @Argument(name = "x-dead-letter-exchange", value = "me.eneisyou.dlx.exchange"),
                            // 【注解】@Argument（Spring AMQP）：配置队列参数 x-dead-letter-routing-key，指定转入死信交换机时使用的精确路由键。
                            @Argument(name = "x-dead-letter-routing-key", value = "visitor.invite.mybatis.dlq")
                    }
            ),
            // 【注解】@Exchange（Spring AMQP）：声明主题类型（TOPIC）业务主交换机，支持通过配置覆盖，默认使用 me.eneisyou.events.exchange。
            // 【作用与原理】配合 key = "visitor.invite.#" 通配符，可接收 visitor.invite.created 等同类访客事件。
            exchange = @Exchange(value = "${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}", type = ExchangeTypes.TOPIC),
            key = "visitor.invite.#"
    ))
    public void handleVisitorInvite(String payload) {
        log.info("[VisitorConsumer][MyBatis] 收到访客邀约通知消息: {}", payload);
    }

    // =========================================================================
    // 【分区】二、死信队列（DLQ）兜底消费者
    // =========================================================================

    /**
     * 【作用与原理】专门消费从主队列转入死信队列的故障消息，输出错误日志供研发排查或重放，防止坏消息丢失或堵塞主队列。
     */
    // 【注解】@RabbitListener + @QueueBinding（Spring AMQP）：声明持久化死信队列并按精确路由键订阅直连死信交换机。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue（Spring AMQP）：声明持久化死信队列 me.eneisyou.sp-svc-visitor-mybatis.invite.dlq，RabbitMQ 重启后消息仍保留。
            value = @Queue(value = "me.eneisyou.sp-svc-visitor-mybatis.invite.dlq", durable = "true"),
            // 【注解】@Exchange（Spring AMQP）：声明直连类型（DIRECT）死信交换机，按精确路由键分流，避免与 JPA 版死信混在一起。
            exchange = @Exchange(value = "${me.eneisyou.mq.dlx-exchange:me.eneisyou.dlx.exchange}", type = ExchangeTypes.DIRECT),
            key = "visitor.invite.mybatis.dlq"
    ))
    public void handleDeadLetter(String payload) {
        log.error("[VisitorConsumer][MyBatis][DLQ] 捕获死信消息需人工介入排查: {}", payload);
    }
}
