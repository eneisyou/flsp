package me.eneisyou.sp_svc_resume_jpa.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.event.DomainEventPublisher;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 【文件定位】简历变更 CloudEvents 事件发布组件（sp_svc_resume_jpa/.../event/ResumeEventPublisher.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 JPA 版）-> 异步事件出站适配层（event/）。
 * - 【作用与原理】
 *   每当个人档案、项目作品或技能条目成功写入数据库并清除本地/Redis 缓存后，
 *   构造一条标准 CNCF CloudEvents 1.0 事件（{@code type = "me.eneisyou.resume.updated"}），
 *   交给公共端口 {@link DomainEventPublisher} 发布，通知下游 AI 数字分身服务清空内存里的旧简历快照。
 * - 【依赖来源】
 *   构造器注入的 {@code domainEventPublisher} 接口定义在 {@code ja_lib_common/.../event/DomainEventPublisher.java}，
 *   运行期具体实现由公共自动配置库 {@code sp_lib_config/.../autoconfigure/CloudMessagingAutoConfiguration}
 *   按环境变量 {@code MESSAGING_PROVIDER}（{@code local} / {@code gcp-pubsub} / {@code aliyun-eventbridge}）自动装配，
 *   本业务类代码里完全不出现任何云厂商类名。
 * - 【调用链路】
 *   {@code ResumeJpaService} 写操作 → 本类 {@link #publishResumeUpdated(String)} →
 *   {@code DomainEventPublisher#publish} →（云端 Pub/Sub Push 或 EventBridge HTTP Target，或本地直推）→
 *   {@code sp_svc_twin_*} 的 {@code POST /internal/events/resume-updated} 清空旧缓存。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志对象 `log`，记录事件触发来源与当前激活的消息提供方名称。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：注册为 Spring 单例 Bean，供 `ResumeJpaService` 通过构造器注入使用。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：为 `final` 字段生成唯一构造器，由 Spring 自动注入 `DomainEventPublisher`。
@RequiredArgsConstructor
public class ResumeEventPublisher {

    private static final String EVENT_SOURCE = "/sp-svc-resume-jpa";

    // 【依赖来源】由 `sp_lib_config` 按 `MESSAGING_PROVIDER` 自动装配的云中立事件发布端口 Bean
    private final DomainEventPublisher domainEventPublisher;

    // =========================================================================
    // 【分区】简历变更 CloudEvents 发布入口（弱依赖隔离，绝不影响已提交的主业务）
    // =========================================================================

    /**
     * 【作用与原理】构造并发布 {@code me.eneisyou.resume.updated} 标准 CloudEvent，通知下游数字分身服务刷新简历缓存。
     */
    public void publishResumeUpdated(String reason) {
        CloudEventEnvelope event = CloudEventEnvelope.of(
                EVENT_SOURCE,
                CloudEventEnvelope.TYPE_RESUME_UPDATED,
                reason,
                null,
                Map.of(
                        "service", "sp-svc-resume-jpa",
                        "reason", reason == null ? "unknown" : reason
                )
        );
        log.debug("[ResumeJpaEvent] 准备通过 provider={} 发布简历变更事件 id={} reason={}",
                domainEventPublisher.providerName(), event.id(), reason);
        domainEventPublisher.publish(event);
    }
}
