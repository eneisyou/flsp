package me.eneisyou.sp_svc_resume_mybatis.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 【L1 文件定位】简历变更 RabbitMQ 事件发布器（纯 MyBatis 版，支持本地零中间件与 Serverless 一键降级）
 * <p>
 * - 核心职责：与 {@code sp_svc_resume_jpa} 保持完全一致的事件契约，每当档案、项目或技能成功写入数据库后，
 *   向 RabbitMQ 的 Topic 交换机发送路由键为 {@code resume.updated} 的变更通知，提醒下游 AI 数字分身刷新知识缓存。
 * - 弹性依赖设计：通过 {@link ObjectProvider} 延迟获取 {@link RabbitTemplate}，同时由配置开关 {@code me.eneisyou.mq.enabled} 控制是否真正发送，
 *   确保本地无 Docker 或云端精简部署时服务照常启动，网络抖动时也绝不回滚已提交的主业务数据库事务。
 * - 上下游引用：由 {@code ResumeMybatisService} 的全部写操作调用；由 {@code application.yaml} 中的 {@code me.eneisyou.mq.*} 控制参数。
 */
// 【注解】@Slf4j：Lombok 编译期自动为本类注入 SLF4J 日志记录器 log，用于输出广播成功日志、降级跳过提示与异常告警，免去手写 LoggerFactory 代码。
@Slf4j
// 【注解】@Component：将事件发布器注册为 Spring 容器中的单例组件，供 ResumeMybatisService 通过构造器注入调用。
@Component
public class ResumeEventPublisher {

    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final boolean mqEnabled;
    private final String exchange;

    public ResumeEventPublisher(
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
            // 【注解】@Value：从外部配置文件或环境变量读取 me.eneisyou.mq.enabled 布尔开关，缺省为 false 以便在没有 RabbitMQ 的环境零依赖直接启动。
            @Value("${me.eneisyou.mq.enabled:false}") boolean mqEnabled,
            // 【注解】@Value：从外部配置读取广播目标 RabbitMQ Topic 交换机名，默认值为 me.eneisyou.events.exchange，与消费端保持完全一致。
            @Value("${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}") String exchange
    ) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.mqEnabled = mqEnabled;
        this.exchange = exchange;
    }

    // =========================================================================
    // 【L2 简历变更事件广播入口（弱依赖降级，绝不阻断主库写事务）】
    // =========================================================================

    /**
     * 【作用】向外广播简历更新通知；若开关未开、容器无模板实例或网络发送超时，均优雅降级记录日志而不影响主流程返回。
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
