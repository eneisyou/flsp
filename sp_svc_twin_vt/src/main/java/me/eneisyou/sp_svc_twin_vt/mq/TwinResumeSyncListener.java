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
 * 【文件定位】简历更新广播 RabbitMQ 订阅监听器（sp_svc_twin_vt/.../mq/TwinResumeSyncListener.java）
 * <p>
 * - 所属层级：后端异步消息消费层（mq/）。
 * - 【作用与原理】
 *   当简历微服务数据发生修改并向公共 Topic 交换机发送 {@code resume.updated} 事件时，
 *   本监听器收到消息后会立刻调用 {@link TwinKnowledgeService#evictCache()} 清空本实例内存里保留的旧简历快照，
 *   保证数字分身下一次回答能拉到最新简历数据。
 * - 【对比学习】
 *   本服务特意使用专属队列名 {@code me.eneisyou.sp-svc-twin-vt.resume-sync.queue}，
 *   与传统路线模块 {@code sp_svc_twin_r4j} 的独立队列互不干扰；
 *   这样两个数字分身服务同时运行时，都能各自完整收到每一条广播消息，而不会发生互相抢消息导致另一边缓存漏刷新的问题。
 * - 【依赖来源】
 *   构造器注入的 {@code knowledgeService} 定义在 {@code service/TwinKnowledgeService.java}，由 Spring 容器注入。
 * - 【调用链路】
 *   简历微服务向 {@code me.eneisyou.events.exchange} 发布路由键为 {@code resume.updated} 的消息 →
 *   RabbitMQ 投递到本服务专属队列 → {@link #onResumeUpdated(String)} → {@link TwinKnowledgeService#evictCache()}。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志对象 `log`，记录每次收到简历变更通知及清理缓存的日志。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：声明为 Spring 组件，是否真正创建实例受下方 `@ConditionalOnProperty` 控制。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成包含 `final` 字段的构造器，由 Spring 自动注入 `TwinKnowledgeService`。
@RequiredArgsConstructor
// 【注解】@ConditionalOnProperty（来自 Spring Boot）：条件装配开关，仅当配置项 `me.eneisyou.mq.enabled=true` 时才创建本 Bean；
//   默认关闭，这样在没有部署 RabbitMQ 的云端无中间件环境或单元测试中启动不会报连接失败。
@ConditionalOnProperty(prefix = "me.eneisyou.mq", name = "enabled", havingValue = "true")
public class TwinResumeSyncListener {

    // 【依赖来源】简历知识源服务 Bean（定义在 `service/TwinKnowledgeService.java`）
    private final TwinKnowledgeService knowledgeService;

    // =========================================================================
    // 【分区】RabbitMQ 消息监听回调方法
    // =========================================================================

    /**
     * 【作用与原理】接收简历微服务发出的更新广播，并立即清空本地内存中的简历缓存快照。
     */
    // 【注解】@RabbitListener（来自 Spring AMQP）：启动消息监听容器订阅指定队列，收到匹配路由键的消息后自动回调本方法。
    // 【注解】@QueueBinding（来自 Spring AMQP）：声明队列、Topic 交换机以及路由键之间的关联规则，服务连上 RabbitMQ 时会自动幂等创建，无需手工到控制台配置。
    @RabbitListener(bindings = @QueueBinding(
            // 【注解】@Queue（来自 Spring AMQP）：为虚拟线程路线声明独立持久化队列（`durable = "true"`），确保与 `sp_svc_twin_r4j` 同时在线时互不抢消息。
            value = @Queue(value = "me.eneisyou.sp-svc-twin-vt.resume-sync.queue", durable = "true"),
            // 【注解】@Exchange（来自 Spring AMQP）：声明全仓共用的 Topic 交换机（默认 `me.eneisyou.events.exchange`），让发布方和订阅方彻底解耦。
            exchange = @Exchange(value = "${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}", type = ExchangeTypes.TOPIC),
            key = "resume.updated"
    ))
    public void onResumeUpdated(String reason) {
        log.info("[TwinResumeSync][VT] 收到简历更新广播 reason={}，立即失效本地简历缓存快照", reason);
        knowledgeService.evictCache();
    }
}
