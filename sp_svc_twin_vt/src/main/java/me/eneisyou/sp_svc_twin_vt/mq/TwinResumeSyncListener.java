package me.eneisyou.sp_svc_twin_vt.mq;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 【L1 文件定位】跨微服务缓存最终一致性订阅监听器（虚拟线程路线 RabbitMQ Topic 消费端）
 * <p>
 * - 职责：监听简历微服务在数据变更后广播到公共 Topic 交换机的 {@code resume.updated} 事件，
 *   立即触发 {@link TwinKnowledgeService#evictCache()} 驱逐本实例进程内保留的简历快照，防止数字分身回答过时数据。
 * - 独立队列隔离设计：本服务显式使用专属队列 {@code me.eneisyou.sp-svc-twin-vt.resume-sync.queue}，
 *   与传统路线模块 {@code sp_svc_twin_r4j} 的队列完全隔离，确保双服务同时在线运行时两边都能完整收到每一次广播通知。
 * - 上下游引用：
 *   * 事件发布方：简历微服务向公共交换机 {@code me.eneisyou.events.exchange} 发送路由键 {@code resume.updated}；
 *   * 本地执行方：{@link TwinKnowledgeService#evictCache()}。
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期注入 Logger 记录每次跨服务缓存失效同步事件及变更原因。
@Slf4j
// 【注解】@Component：将本监听器声明为 Spring 容器托管组件，并受下方 @ConditionalOnProperty 开关按需决定是否装配。
@Component
// 【注解】@RequiredArgsConstructor：Lombok 自动生成包含 final 字段的构造器，注入 TwinKnowledgeService 执行缓存驱逐。
@RequiredArgsConstructor
// 【注解】@ConditionalOnProperty：Serverless 零中间件条件装配开关，仅当 me.eneisyou.mq.enabled 显式为 "true" 时才激活本消费端，避免本地单测与无 MQ 云端启动报连接异常。
@ConditionalOnProperty(prefix = "me.eneisyou.mq", name = "enabled", havingValue = "true")
public class TwinResumeSyncListener {

    private final TwinKnowledgeService knowledgeService;

    /**
     * 【作用】消费来自简历微服务的更新广播并即刻清空数字分身本地简历快照，实现多微服务间低延迟数据同步。
     */
    // 【注解】@RabbitListener：Spring AMQP 消息消费回调注解，由监听容器订阅专属队列并在收到消息时回调本方法。
    // 【注解】@QueueBinding：声明式 RabbitMQ 路由配置注解，服务启动连上消息代理时会自动幂等创建队列、Topic 交换机以及两者的路由连接关系，无需手工登录后台逐项配置。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue：为虚拟线程路线服务声明独立持久化队列，确保与 sp_svc_twin_r4j 双开部署时各自收到完整广播而不互相抢消息。
            value = @Queue(value = "me.eneisyou.sp-svc-twin-vt.resume-sync.queue", durable = "true"),
            // 【注解】@Exchange：指定全仓共享的 Topic 事件交换机（默认 me.eneisyou.events.exchange），让队列从这个交换机接收广播，解耦消息发布方与订阅方。
            exchange = @Exchange(value = "${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}", type = ExchangeTypes.TOPIC),
            key = "resume.updated"
    ))
    public void onResumeUpdated(String reason) {
        log.info("[TwinResumeSync][VT] 收到简历更新广播 reason={}，立即失效本地简历缓存快照", reason);
        knowledgeService.evictCache();
    }
}
