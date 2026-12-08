package me.eneisyou.sp_svc_resume_mybatis.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.event.DomainEventPublisher;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 【文件定位】简历变更 CloudEvents 事件发布组件（sp_svc_resume_mybatis/.../event/ResumeEventPublisher.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 4.0.1 版）-> 异步事件出站适配层（event/）。
 * - 【作用与原理】
 *   每当个人档案、项目作品或技能条目经由 MyBatis 成功写入数据库并清除缓存后，
 *   构造标准 CNCF CloudEvents 1.0 事件（{@code type = "me.eneisyou.resume.updated"}），
 *   通过云中立端口 {@link DomainEventPublisher} 发布给下游 AI 数字分身服务刷新简历缓存。
 * - 【依赖来源】
 *   {@code domainEventPublisher} 由 {@code sp_lib_config/.../autoconfigure/CloudMessagingAutoConfiguration}
 *   按配置 {@code MESSAGING_PROVIDER}（{@code local} / {@code gcp-pubsub} / {@code aliyun-eventbridge}）自动装配。
 * - 【对比学习】
 *   本类与 {@code sp_svc_resume_jpa/.../event/ResumeEventPublisher} 保持 100% 对称契约，
 *   仅 {@code source} 与 {@code data.service} 标识为 {@code sp-svc-resume-mybatis} 方便运维排查事件来源。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志对象 `log`，记录简历变更事件的发布追踪日志。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：注册为 Spring 单例 Bean，供 `ResumeMybatisService` 通过构造器注入。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：为 `final` 字段生成唯一构造器，由 Spring 自动注入 `DomainEventPublisher`。
@RequiredArgsConstructor
public class ResumeEventPublisher {

    private static final String EVENT_SOURCE = "/sp-svc-resume-mybatis";

    // 【依赖来源】由 `sp_lib_config` 按 `MESSAGING_PROVIDER` 自动装配的云中立事件发布端口 Bean
    private final DomainEventPublisher domainEventPublisher;

    // =========================================================================
    // 【分区】简历变更 CloudEvents 发布入口
    // =========================================================================

    /**
     * 【作用与原理】构造并发布 {@code me.eneisyou.resume.updated} 标准 CloudEvent，通知下游 AI 数字分身清空缓存。
     */
    public void publishResumeUpdated(String reason) {
        CloudEventEnvelope event = CloudEventEnvelope.of(
                EVENT_SOURCE,
                CloudEventEnvelope.TYPE_RESUME_UPDATED,
                reason,
                null,
                Map.of(
                        "service", "sp-svc-resume-mybatis",
                        "reason", reason == null ? "unknown" : reason
                )
        );
        log.debug("[ResumeMybatisEvent] 准备通过 provider={} 发布简历变更事件 id={} reason={}",
                domainEventPublisher.providerName(), event.id(), reason);
        domainEventPublisher.publish(event);
    }
}
