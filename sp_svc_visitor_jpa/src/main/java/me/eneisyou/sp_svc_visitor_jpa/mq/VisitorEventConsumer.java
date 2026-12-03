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
 * 【L1 文件定位】RabbitMQ 声明式拓扑创建与死信队列（DLQ）兜底消费者（JPA 版）
 * <p>
 * - 职责：在本地或集群显式开启 {@code MQ_ENABLED=true} 时自动装配生效，完成两件事：
 *   1) {@link #handleVisitorInvite}：向 RabbitMQ 自动声明持久化的 JPA 专属业务队列，挂载死信交换机参数并订阅主题交换机；
 *   2) {@link #handleDeadLetter}：订阅死信队列，兜底接收主队列消费失败被拒或超时的异常消息并输出告警日志，
 *      防止坏消息无限重试把主业务队列彻底堵死。
 * - 对照隔离说明：本服务的队列名带有 {@code sp-svc-visitor-jpa} 前缀，与 {@code sp-svc-visitor-mybatis} 各自独立消费同一主题交换机，
 *   哪怕两个对照组服务同时连上本地 Docker Compose 的 RabbitMQ 也不会互相争抢消息或撞死信参数。
 * - 上下游引用：消息由 {@link VisitorEventPublisher} 在数据库事务提交后异步投递至 {@code me.eneisyou.events.exchange}。
 */
// 【注解】@Slf4j：Lombok 编译期日志注解，生成 SLF4J 日志记录器用于在正常消费与死信兜底告警时打印结构化消息正文。
//   当需要排查为什么某条访客邀约进入死信队列时，直接检索 [VisitorConsumer][JPA][DLQ] 就能迅速定位现场。
@Slf4j
// 【注解】@Component：将本消费端注册为 Spring 容器管理的组件，供 Spring AMQP 启动监听容器来持续拉取 RabbitMQ 消息。
//   配合下方的条件注解，本类只有在明确开启消息队列功能时才会被真正实例化，平时零内存与连接开销。
@Component
// 【注解】@ConditionalOnProperty：Spring Boot 条件装配开关，只有当配置项 me.eneisyou.mq.enabled 的值恰好等于 true 时才创建本 Bean。
//   在单元测试或云端按量缩容至零的无服务环境中，默认值 false 会让整个消费者彻底静默，不会试图去连不存在的 RabbitMQ 而报错。
@ConditionalOnProperty(prefix = "me.eneisyou.mq", name = "enabled", havingValue = "true")
public class VisitorEventConsumer {

    /**
     * 声明式创建持久化主业务队列、挂载死信转发参数并订阅主题交换机，消费提交成功后的访客邀约通知。
     * 一旦消费逻辑抛出不可重试异常，RabbitMQ 服务端就会自动把这条消息转交到死信交换机，避免坏消息卡住后续正常消息。
     */
    // 【注解】@RabbitListener：Spring AMQP 核心消费监听注解，启动时自动拉起消息监听容器订阅下方声明的队列并把消息交给本方法处理。
    //   里面嵌套的 @QueueBinding 省去了手写一堆 Queue/Exchange/Binding Bean 的繁琐代码，启动时即可幂等建好整套路由关系。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue：声明持久化主队列 me.eneisyou.sp-svc-visitor-jpa.invite.queue（重启不丢队列），并在参数里挂上死信路由配置。
            //   队列名称带入本微服务标识 sp-svc-visitor-jpa，确保和 MyBatis 对照组同时连上同一台 RabbitMQ 时各自独立收信互不抢占。
            value = @Queue(
                    value = "me.eneisyou.sp-svc-visitor-jpa.invite.queue",
                    durable = "true",
                    arguments = {
                            // 【注解】@Argument：给主队列附加 AMQP 扩展参数 x-dead-letter-exchange，指明消息被拒或过期后转去哪个死信交换机。
                            //   必须与下方死信监听方法声明的直连交换机名称完全一致，死信才能顺利流转过去而不会静默丢失。
                            @Argument(name = "x-dead-letter-exchange", value = "me.eneisyou.dlx.exchange"),
                            // 【注解】@Argument：给主队列附加 AMQP 扩展参数 x-dead-letter-routing-key，指定转入死信交换机时携带的精确路由键。
                            //   通过给 JPA 版分配专属死信路由键 visitor.invite.jpa.dlq，可以把两套对照服务的异常死信彻底分开排查。
                            @Argument(name = "x-dead-letter-routing-key", value = "visitor.invite.jpa.dlq")
                    }
            ),
            // 【注解】@Exchange：声明主题类型（TOPIC）业务主交换机，名称支持通过配置项覆盖，默认叫 me.eneisyou.events.exchange。
            //   主题交换机支持通配符匹配，未来扩展出 visitor.invite.approved 等新事件时无需改动底层交换机结构。
            exchange = @Exchange(value = "${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}", type = ExchangeTypes.TOPIC),
            key = "visitor.invite.#"
    ))
    public void handleVisitorInvite(String payload) {
        log.info("[VisitorConsumer][JPA] 收到访客邀约通知消息: {}", payload);
    }

    /**
     * 死信队列专属兜底消费者：专门处理从主队列流转过来的失败消息，打印高优先级错误日志供人工介入复盘。
     */
    // 【注解】@RabbitListener：为死信队列注册独立消费者监听容器，确保每条处理失败的异常消息都有明确归宿而不会悄无声息蒸发。
    //   配合外层的 @QueueBinding 一起声明死信队列和直连交换机，让任何生产业务队列都具备“主链路不卡死、失败可追溯”的兜底防线。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue：声明持久化死信队列 me.eneisyou.sp-svc-visitor-jpa.invite.dlq，专门暂存 JPA 版消费失败的异常消息。
            //   持久化配置保证即便 RabbitMQ 容器重启，等待人工排查的死信记录也依然安全保存在磁盘里。
            value = @Queue(value = "me.eneisyou.sp-svc-visitor-jpa.invite.dlq", durable = "true"),
            // 【注解】@Exchange：声明直连类型（DIRECT）死信交换机，只做路由键精确匹配，保证不同业务的死信各回各家不串台。
            //   交换机名称默认读取 me.eneisyou.mq.dlx-exchange，与主队列 x-dead-letter-exchange 参数严格对应。
            exchange = @Exchange(value = "${me.eneisyou.mq.dlx-exchange:me.eneisyou.dlx.exchange}", type = ExchangeTypes.DIRECT),
            key = "visitor.invite.jpa.dlq"
    ))
    public void handleDeadLetter(String payload) {
        log.error("[VisitorConsumer][JPA][DLQ] 捕获死信消息需人工介入排查: {}", payload);
    }
}
