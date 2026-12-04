package me.eneisyou.sp_svc_resume_mybatis.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 【文件定位】简历变更 RabbitMQ 事件发布组件（sp_svc_resume_mybatis/.../mq/ResumeEventPublisher.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 消息队列事件发布层。
 * - 【作用与原理】
 *   每当个人档案、项目或技能成功写入数据库后，向 RabbitMQ Topic 交换机发送路由键为 {@code resume.updated} 的变更消息，
 *   通知下游 AI 数字分身服务刷新简历知识缓存。
 * - 【依赖来源】
 *   通过 {@link ObjectProvider} 按需获取 Spring Boot 自动配置的 {@link RabbitTemplate} Bean，
 *   并从 {@code application.yaml}（或环境变量）读取 {@code me.eneisyou.mq.enabled} 与 {@code me.eneisyou.mq.exchange}；
 *   本类注册为 Spring 单例 Bean 后通过构造器注入到 {@code ResumeMybatisService}。
 * - 【避坑提醒】
 *   消息通知属于弱依赖：即使 RabbitMQ 未启动或发送超时，也只记录告警日志而绝不向外抛异常，避免把已经成功提交的数据库主业务写操作连带回滚。
 * - 【对比学习】
 *   事件开关、交换机名和降级策略均与 {@code sp_svc_resume_jpa} 保持完全一致。
 */
// 【注解】@Slf4j（Lombok 日志注解）：编译期自动生成 `private static final Logger log`，用于输出事件发送与降级日志。
@Slf4j
// 【注解】@Component（Spring 核心注解）：将事件发布器注册为 Spring 单例 Bean，供 `ResumeMybatisService` 通过构造器注入。
@Component
public class ResumeEventPublisher {

    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final boolean mqEnabled;
    private final String exchange;

    public ResumeEventPublisher(
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
            // 【注解】@Value（Spring 配置注入注解）：读取 `me.eneisyou.mq.enabled` 开关，默认 `false`，方便本地无 RabbitMQ 时直接启动。
            @Value("${me.eneisyou.mq.enabled:false}") boolean mqEnabled,
            // 【注解】@Value（Spring 配置注入注解）：读取消息发送目标 RabbitMQ Topic 交换机名，默认 `me.eneisyou.events.exchange`。
            @Value("${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}") String exchange
    ) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.mqEnabled = mqEnabled;
        this.exchange = exchange;
    }

    // =========================================================================
    // 【分区】简历变更事件发布入口（弱依赖降级，不影响主业务事务）
    // =========================================================================

    /**
     * 【作用与原理】发送简历更新通知；若开关未开启、容器内缺少 {@link RabbitTemplate} 或网络发送失败，均只记日志后直接返回，不阻断主流程。
     */
    public void publishResumeUpdated(String reason) {
        if (!mqEnabled) {
            log.debug("[ResumeMybatisEvent] MQ 广播开关未启用，当前以零依赖降级模式跳过通知 reason={}", reason);
            return;
        }
        RabbitTemplate template = rabbitTemplateProvider.getIfAvailable();
        if (template == null) {
            log.warn("[ResumeMybatisEvent] 容器中未找到 RabbitTemplate，跳过本次事件广播 reason={}", reason);
            return;
        }
        try {
            template.convertAndSend(exchange, "resume.updated", reason);
            log.info("[ResumeMybatisEvent] 已向 RabbitMQ 广播简历变更通知 routingKey=resume.updated reason={}", reason);
        } catch (Exception ex) {
            log.warn("[ResumeMybatisEvent] 广播简历变更事件失败但已自动忽略，不影响主业务落库 reason={} err={}", reason, ex.getMessage());
        }
    }
}
