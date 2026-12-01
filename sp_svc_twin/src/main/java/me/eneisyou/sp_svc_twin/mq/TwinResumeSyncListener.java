package me.eneisyou.sp_svc_twin.mq;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.sp_svc_twin.service.TwinKnowledgeService;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 【L1 文件定位】跨微服务缓存最终一致性监听器（RabbitMQ 订阅端）
 * <p>
 * - 职责：订阅 {@code sp_svc_resume} 在修改个人档案/项目/技能后广播的 {@code resume.updated} 事件，
 *   立即驱逐 {@code sp_svc_twin} 内存中的最近简历快照，做到多服务间知识零延迟同步。
 * - Serverless 适配：标注 {@code @ConditionalOnProperty(prefix = "me.eneisyou.mq", name = "enabled", havingValue = "true")}，
 *   云端无 MQ 时自动不装配。
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期生成 SLF4J Logger 实例用于记录缓存同步日志
@Slf4j
// 【注解】@Component：将本监听器注册为 Spring 容器单例 Bean
@Component
// 【注解】@RequiredArgsConstructor：Lombok 自动生成构造器注入 TwinKnowledgeService
@RequiredArgsConstructor
// 【注解】@ConditionalOnProperty：Serverless 铁律 #3 —— 仅当 me.eneisyou.mq.enabled == "true" 时才装配本 MQ 消费者
//   - 底层机制：云端无常驻 RabbitMQ 时根本不实例化本 Bean、不建长连接；本地 Docker Compose 开启 MQ_ENABLED=true 即刻生效。
@ConditionalOnProperty(prefix = "me.eneisyou.mq", name = "enabled", havingValue = "true")
public class TwinResumeSyncListener {

    private final TwinKnowledgeService knowledgeService;

    // 【注解】@RabbitListener：声明 RabbitMQ 消息监听回调方法，由 Spring AMQP 容器自动订阅并派发消息
    // 【注解】@QueueBinding：声明式拓扑绑定（队列 + 交换机 + 路由键），启动时自动向 RabbitMQ Broker 幂等创建
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue：声明持久化专属队列（命名规范：me.eneisyou.<服务名>.<用途>.queue）
            value = @Queue(value = "me.eneisyou.sp-svc-twin.resume-sync.queue", durable = "true"),
            // 【注解】@Exchange：绑定跨服务公共 Topic 交换机（默认 me.eneisyou.events.exchange，由 sp_svc_resume 发布更新事件）
            exchange = @Exchange(value = "${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}", type = ExchangeTypes.TOPIC),
            key = "resume.updated"
    ))
    public void onResumeUpdated(String reason) {
        log.info("[TwinResumeSync] 收到简历更新广播 reason={}，立即失效本地快照", reason);
        knowledgeService.evictCache();
    }
}
