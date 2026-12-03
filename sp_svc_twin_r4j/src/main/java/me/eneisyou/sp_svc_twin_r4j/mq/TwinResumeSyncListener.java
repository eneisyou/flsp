package me.eneisyou.sp_svc_twin_r4j.mq;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 【L1 文件定位】跨微服务缓存最终一致性订阅监听器（RabbitMQ Topic 消费端）
 * <p>
 * - 职责：订阅下游简历微服务在修改个人档案、项目作品或技能清单后广播的 {@code resume.updated} 领域事件，
 *   第一时间通知 {@link TwinKnowledgeService#evictCache()} 清理进程内保留的最近简历快照，避免数字分身继续回答过期信息。
 * - Serverless 零中间件兼容设计：通过 {@code @ConditionalOnProperty} 让本监听器受 {@code me.eneisyou.mq.enabled}
 *   开关控制；在无常驻 RabbitMQ 的本地单测或免费云托管环境中不会创建本 Bean，也绝不会发起多余的 Broker 长连接。
 * - 上下游引用：
 *   * 上游事件发布方：简历微服务向公共交换机 {@code me.eneisyou.events.exchange} 投递路由键为 {@code resume.updated} 的消息；
 *   * 下游缓存执行方：{@link TwinKnowledgeService#evictCache()}。
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期注入 Logger 用于输出收到的简历更新事件原因，便于核查跨服务缓存同步延迟。
@Slf4j
// 【注解】@Component：将本消息监听器注册为 Spring 容器管理的组件（受下方 @ConditionalOnProperty 条件控制按需装配）。
@Component
// 【注解】@RequiredArgsConstructor：Lombok 自动为 final 字段生成构造器，注入负责管理内存简历快照的 TwinKnowledgeService。
@RequiredArgsConstructor
// 【注解】@ConditionalOnProperty：条件装配开关注解，只有当配置项 me.eneisyou.mq.enabled 显式等于 "true" 时才初始化本消费者，避免无 MQ 环境启动时报连接拒绝异常。
@ConditionalOnProperty(prefix = "me.eneisyou.mq", name = "enabled", havingValue = "true")
public class TwinResumeSyncListener {

    private final TwinKnowledgeService knowledgeService;

    /**
     * 【作用】消费简历更新广播消息并立即驱逐数字分身内存中的陈旧简历快照，实现多微服务间的缓存最终一致性。
     */
    // 【注解】@RabbitListener：Spring AMQP 声明式消息消费注解，由监听容器自动订阅指定队列并将收到的消息体派发给本回调方法处理。
    // 【注解】@QueueBinding：声明式 RabbitMQ 路由配置注解，服务启动连上 RabbitMQ 时会自动幂等创建队列、Topic 交换机以及两者的路由连接关系，省去人工登录控制台手工建队列的麻烦。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue：为传统 Resilience4j 路线服务声明专属持久化队列，避免与姐妹服务 sp_svc_twin_vt 抢占同一队列导致其中一方漏收缓存失效通知。
            value = @Queue(value = "me.eneisyou.sp-svc-twin-r4j.resume-sync.queue", durable = "true"),
            // 【注解】@Exchange：指定跨微服务公共 Topic 交换机（默认 me.eneisyou.events.exchange），让队列从这个交换机接收广播，使所有订阅该主题的数字分身实例都能同时收到通知。
            exchange = @Exchange(value = "${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}", type = ExchangeTypes.TOPIC),
            key = "resume.updated"
    ))
    public void onResumeUpdated(String reason) {
        log.info("[TwinResumeSync][R4J] 收到简历更新广播 reason={}，立即失效本地简历缓存快照", reason);
        knowledgeService.evictCache();
    }
}
