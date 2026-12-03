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
 * 【L1 文件定位】RabbitMQ 声明式拓扑创建与死信队列（DLQ）兜底消费者（MyBatis 版）
 * <p>
 * - 职责：在显式开启 {@code MQ_ENABLED=true} 时自动装配生效，通过声明式注解自动在 RabbitMQ 中建好
 *   MyBatis 专属业务队列、主题交换机订阅关系以及死信交换机/死信队列兜底链路，确保坏消息不会卡死主业务队列。
 * - 对照隔离说明：本消费端使用带 {@code sp-svc-visitor-mybatis} 标识的独立队列名与死信路由键，
 *   因此可以与 {@code sp_svc_visitor_jpa} 同时连接本地 RabbitMQ 进行双轨并行观察而不互相冲突。
 * - 上下游引用：接收由 {@link VisitorEventPublisher} 在数据库事务提交后异步投递的访客通知消息。
 */
// 【注解】@Slf4j：Lombok 编译期日志注解，生成 SLF4J 日志记录器用于区分打印正常消费轨迹与死信队列人工告警日志。
//   加上 [VisitorConsumer][MyBatis] 前缀后，双服务同时运行时在控制台也能一眼分辨消息是由哪一套服务消费的。
@Slf4j
// 【注解】@Component：将本消费者类注册为 Spring 容器托管的单例 Bean，交给 Spring AMQP 扫描其中的监听方法并创建后台消费容器。
//   下方叠加了条件开关注解，未开启 MQ 时整个 Bean 根本不会被创建，彻底避免空连报错。
@Component
// 【注解】@ConditionalOnProperty：只有当配置项 me.eneisyou.mq.enabled 显式等于 true 时才装配本消费端，默认 false 保持优雅静默。
//   这样无论是离线跑 JUnit 单元测试，还是部署在按量缩容至零的云端无服务平台上，都不会被常驻 MQ 长连接拖累。
@ConditionalOnProperty(prefix = "me.eneisyou.mq", name = "enabled", havingValue = "true")
public class VisitorEventConsumer {

    /**
     * 声明式自动创建持久化主业务队列、挂载死信转发参数并订阅主题交换机，处理提交成功后的访客邀约通知。
     */
    // 【注解】@RabbitListener：Spring AMQP 核心消费监听注解，自动拉起监听容器从下方声明的持久化队列持续消费消息并回调本方法。
    //   配合内部 @QueueBinding 三合一声明，应用启动时即可向 RabbitMQ 幂等创建队列、交换机与路由关系，无需额外写一堆配置 Bean。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue：声明持久化主队列 me.eneisyou.sp-svc-visitor-mybatis.invite.queue，并附加死信转发扩展参数。
            //   队列名带有 sp-svc-visitor-mybatis 专属前缀，保证和 JPA 对照组同时接入同一 RabbitMQ 实例时各自独立收信互不抢占。
            value = @Queue(
                    value = "me.eneisyou.sp-svc-visitor-mybatis.invite.queue",
                    durable = "true",
                    arguments = {
                            // 【注解】@Argument：给主队列附加 AMQP 参数 x-dead-letter-exchange，告诉 RabbitMQ 消费失败被拒的消息要转往哪个死信交换机。
                            //   与下方死信消费者声明的直连交换机名称完全对应，形成可靠的消息兜底闭环。
                            @Argument(name = "x-dead-letter-exchange", value = "me.eneisyou.dlx.exchange"),
                            // 【注解】@Argument：给主队列附加 AMQP 参数 x-dead-letter-routing-key，指定转入死信交换机时附带的精确路由键。
                            //   使用 MyBatis 专属路由键 visitor.invite.mybatis.dlq，方便把异常死信和 JPA 版分开留存排查。
                            @Argument(name = "x-dead-letter-routing-key", value = "visitor.invite.mybatis.dlq")
                    }
            ),
            // 【注解】@Exchange：声明主题类型（TOPIC）业务主交换机，支持通过配置覆盖名称，默认沿用 me.eneisyou.events.exchange。
            //   配合下方 visitor.invite.# 通配符路由键，可以灵活接住 visitor.invite.created 等各类访客事件。
            exchange = @Exchange(value = "${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}", type = ExchangeTypes.TOPIC),
            key = "visitor.invite.#"
    ))
    public void handleVisitorInvite(String payload) {
        log.info("[VisitorConsumer][MyBatis] 收到访客邀约通知消息: {}", payload);
    }

    /**
     * 死信队列专属消费者：专门兜底处理主队列消费失败被拒的异常消息，输出告警日志供研发排查重放。
     */
    // 【注解】@RabbitListener：为死信队列挂上专门的消费监听容器，保证任何从主队列流转出来的故障消息都不会石沉大海。
    //   通过独立队列与直连交换机兜底，既不堵塞主业务消费进度，又完整保留了事后排查所需的原始报文。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue：声明持久化死信队列 me.eneisyou.sp-svc-visitor-mybatis.invite.dlq，用于安全留存 MyBatis 版的死信消息。
            //   开启持久化后即使消息中间件意外重启，待排查的死信队列和消息依然完整保留。
            value = @Queue(value = "me.eneisyou.sp-svc-visitor-mybatis.invite.dlq", durable = "true"),
            // 【注解】@Exchange：声明直连类型（DIRECT）死信交换机，按路由键精确分流死信，避免不同微服务的死信混进同一个队列。
            //   默认名称读取 me.eneisyou.mq.dlx-exchange，与主队列上配置的 x-dead-letter-exchange 严格匹配。
            exchange = @Exchange(value = "${me.eneisyou.mq.dlx-exchange:me.eneisyou.dlx.exchange}", type = ExchangeTypes.DIRECT),
            key = "visitor.invite.mybatis.dlq"
    ))
    public void handleDeadLetter(String payload) {
        log.error("[VisitorConsumer][MyBatis][DLQ] 捕获死信消息需人工介入排查: {}", payload);
    }
}
