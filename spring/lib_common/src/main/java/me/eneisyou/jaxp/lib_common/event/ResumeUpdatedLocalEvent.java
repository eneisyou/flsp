package me.eneisyou.jaxp.lib_common.event;

// 导入 UTC 时间戳类型，记录简历变更事件发生时刻
import java.time.Instant;
// 导入标准非空校验工具类，在紧凑构造器中校验 sourceModule 非空
import java.util.Objects;

/**
 * 【文件定位】简历变更进程内轻量领域事件（spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/ResumeUpdatedLocalEvent.java）
 *
 * - 所属层级：后端纯 Java 公共契约库 -&gt; 模块化单体进程内事件模型（纯 Java 25 {@code record}，不依赖 Spring {@code ApplicationEvent} 父类）。
 * - 【作用与原理】
 *   在双静态模块化单体（{@code app_mybatis} 与 {@code app_jpa}）中，简历域写库后除了通过 {@code @CacheEvict}
 *   清除云托管 Redis 缓存外，还需要通知同进程内的 AI 数字分身清空本地内存降级快照。
 *   因为两个模块在同一个 JVM 进程里，直接由 Spring {@code ApplicationEventPublisher} 发布本普通 Java {@code record} 对象，
 *   同进程的监听器用 {@code @EventListener} 同步/零网络延迟接收即可，不需要绕道公有云消息总线。
 * - 【多对多关联文件】
 *   - 事件发布方（2 个简历实现模块写库后发布）：
 *     1. spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java
 *     2. spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java
 *   - 事件监听消费方（2 个 AI 数字分身模块清空本地降级快照）：
 *     1. spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java 中的 onResumeUpdated()
 *     2. spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinKnowledgeService.java 中的 onResumeUpdated()
 *   - 单元测试覆盖方：spring/lib_common/vmodel/d_put/java/me/eneisyou/jaxp/lib_common/ModuleContractsTest.java
 * - 【架构对比】
 *   - 本事件专门处理进程内微秒级内存快照刷新；
 *   - 访客留言/面试邀约后续通知（邮件、Webhook 等 1~10 秒外部慢 I/O）在 Serverless 环境下仍走 {@link CloudEventEnvelope#TYPE_VISITOR_INVITE_CREATED}
 *     对接 GCP Pub/Sub 或阿里云 EventBridge 完成可靠异步回调与自动重试。
 */
// 语法说明：Spring Framework 4.2+ 支持直接发布任意 POJO / Java record 作为事件，无需继承旧版 ApplicationEvent 父类，
// 从而保证 lib_common 保持零 Spring 依赖。
public record ResumeUpdatedLocalEvent(
        // 触发本次变更的来源模块名（例如 "svc_resume_mybatis" 或 "svc_resume_jpa"），必填
        String sourceModule,
        // 本次简历变更的具体原因标识（例如 "profile_updated"、"project_created:1"），缺省时由紧凑构造器补为 "unknown"
        String reason,
        // 事件产生的 UTC 时间戳，缺省时由紧凑构造器自动填入 Instant.now()
        Instant occurredAt
) {

    /**
     * 【作用与原理】Java 25 {@code record} 紧凑构造器：在字段正式赋值前校验来源模块非空，并把空白 {@code reason} 和空 {@code occurredAt} 规整为合法默认值。
     */
    public ResumeUpdatedLocalEvent {
        // 校验来源模块名不能为 null，防止日志与监控排查不到触发源头
        Objects.requireNonNull(sourceModule, "sourceModule 不能为空");
        // 若 reason 为 null 或纯空格，规整为 "unknown"，保证下游日志打印不会出现空白原因
        reason = (reason == null || reason.isBlank()) ? "unknown" : reason;
        // 若未传入时间，自动补齐当前 UTC 时刻
        occurredAt = (occurredAt == null) ? Instant.now() : occurredAt;
    }

    /**
     * 【作用与原理】便捷静态工厂方法：自动填入当前 UTC 时间创建事件实例，供简历 Service 层在写操作成功后一行代码调用。
     */
    public static ResumeUpdatedLocalEvent of(
            // 【参数】触发本次简历变更的来源模块名（如 `"svc_resume_mybatis"` 或 `"svc_resume_jpa"`），由对应 `Resume*Service` 传入，不能为空
            String sourceModule,
            // 【参数】本次变更的具体动作原因（如 `"profile_updated"`、`"project_created:1"`），供 `TwinKnowledgeService#onResumeUpdated` 记录刷新日志
            String reason
    ) {
        return new ResumeUpdatedLocalEvent(sourceModule, reason, Instant.now());
    }
}
