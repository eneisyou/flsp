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
 * 【文件定位】跨微服务缓存同步 RabbitMQ 消费者（sp_svc_twin_r4j/.../mq/TwinResumeSyncListener.java）
 * <p>
 * - 所属层级：后端异步消息消费层（mq/）。
 * - 【作用与原理】
 *   当管理员通过后台或接口修改了简历、技能或项目数据后，简历微服务会向 RabbitMQ 公共 Topic 交换机发送一条
 *   路由键为 {@code resume.updated} 的广播消息；本监听器收到消息后，立即调用 {@link TwinKnowledgeService#evictCache()}
 *   清空数字分身内存里保存的旧简历快照，确保下一次访客提问时拉到最新数据。
 * - 【依赖来源】
 *   构造器注入的 {@code knowledgeService} 类型定义在 {@code service/TwinKnowledgeService.java}，
 *   由 Spring 扫描 {@code @Service} 创建并注入。本类自身受 {@code @ConditionalOnProperty} 控制，
 *   只有配置了 {@code me.eneisyou.mq.enabled=true} 时才会注册进 Spring 容器并建立 RabbitMQ 连接。
 * - 【数据流向】
 *   简历微服务写库提交 → 向 {@code me.eneisyou.events.exchange} 发送 {@code resume.updated} 消息 →
 *   RabbitMQ 投递到本服务专属队列 {@code me.eneisyou.sp-svc-twin-r4j.resume-sync.queue} →
 *   本类 {@link #onResumeUpdated(String)} 触发 → 清空 {@code TwinKnowledgeService#lastKnownBundle}。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期生成日志对象 `log`，打印收到的简历变更原因，方便排查跨服务缓存刷新时间。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：把本监听器声明为 Spring 容器组件（是否真正创建取决于下方条件注解）。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：为 `final` 字段生成构造器，由 Spring 自动注入 `TwinKnowledgeService`。
@RequiredArgsConstructor
// 【注解】@ConditionalOnProperty（来自 Spring Boot）：只有配置项 `me.eneisyou.mq.enabled` 明确等于 `"true"` 时才创建本 Bean；
//   本地测试或无常驻消息队列的 Serverless 云托管环境中默认关闭，避免服务启动时因连不上 RabbitMQ 而报错。
@ConditionalOnProperty(prefix = "me.eneisyou.mq", name = "enabled", havingValue = "true")
public class TwinResumeSyncListener {

    // 【依赖来源】简历知识源服务 Bean（定义在 `service/TwinKnowledgeService.java`，由 `@Service` 注册）
    private final TwinKnowledgeService knowledgeService;

    // =========================================================================
    // 【分区】RabbitMQ 主题订阅回调方法
    // =========================================================================

    /**
     * 【作用与原理】收到简历更新广播消息后，立即清理本地缓存的旧简历快照，保证多服务间的数据最终一致。
     * 【避坑提醒】这里为 {@code sp_svc_twin_r4j} 使用了独立队列名 {@code me.eneisyou.sp-svc-twin-r4j.resume-sync.queue}，
     * 与姐妹服务 {@code sp_svc_twin_vt} 的队列彻底分开；如果两个服务共用同一个队列名，RabbitMQ 会把同一条广播消息轮询只发给其中一台，
     * 另一台服务就会漏掉清理缓存的通知！
     */
    // 【注解】@RabbitListener（来自 Spring AMQP）：声明这是一个消息监听方法，Spring 会自动启动后台监听容器拉取并派发消息。
    // 【注解】@QueueBinding（来自 Spring AMQP）：服务连上 RabbitMQ 时自动声明队列、Topic 交换机以及两者的路由规则，省去手动去控制台建队列。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue（来自 Spring AMQP）：声明持久化专属队列（`durable = "true"` 表示 RabbitMQ 重启后队列不丢失）。
            value = @Queue(value = "me.eneisyou.sp-svc-twin-r4j.resume-sync.queue", durable = "true"),
            // 【注解】@Exchange（来自 Spring AMQP）：连接跨微服务公共 Topic 交换机（默认 `me.eneisyou.events.exchange`），支持按主题路由键广播。
            exchange = @Exchange(value = "${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}", type = ExchangeTypes.TOPIC),
            key = "resume.updated"
    ))
    public void onResumeUpdated(String reason) {
        log.info("[TwinResumeSync][R4J] 收到简历更新广播 reason={}，立即失效本地简历缓存快照", reason);
        knowledgeService.evictCache();
    }
}
