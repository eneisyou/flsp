package me.eneisyou.ja_lib_common.event;

import java.time.Instant;
import java.util.Objects;

/// 【文件定位】简历变更进程内轻量领域事件（ja_lib_common/.../event/ResumeUpdatedLocalEvent.java）
///
/// - 所属层级：后端纯 Java 公共库 -> 模块化单体进程内事件契约（纯 Java `record`，不依赖 Spring）。
/// - 【作用与原理】
///   在模块化单体架构（`sp_app_flsp`）中，简历域写库后会立即清除云端托管 Redis 缓存（`@CacheEvict`），
///   无需再绕公有云消息总线通知同进程内的 AI 数字分身清空兜底内存快照；
///   而是由简历服务通过 Spring `ApplicationEventPublisher` 发布本轻量进程内事件，
///   同进程内的 AI 数字分身通过 `@EventListener` 零网络延迟接收并清理内存降级快照。
/// - 【对比学习】
///   - 本事件用于**零耗时、进程内可瞬时完成的缓存失效通知**；
///   - 而访客留言/面试邀约后续通知（发邮件、推 Webhook、AI 审核）属于 **1~10 秒慢 I/O 外部耗时任务**，
///     在 Cloud Run / FC 3.0 响应后 CPU 冻结的 Serverless 环境下依然走 [CloudEventEnvelope#TYPE_VISITOR_INVITE_CREATED]
///     对接 GCP Pub/Sub / 阿里云 EventBridge 完成可靠异步回调与自动重试。
public record ResumeUpdatedLocalEvent(
        String sourceModule,
        String reason,
        Instant occurredAt
) {

    /// 【作用与原理】紧凑构造器补齐默认发生时间并校验来源模块非空。
    public ResumeUpdatedLocalEvent {
        Objects.requireNonNull(sourceModule, "sourceModule 不能为空");
        reason = (reason == null || reason.isBlank()) ? "unknown" : reason;
        occurredAt = (occurredAt == null) ? Instant.now() : occurredAt;
    }

    /// 【作用与原理】便捷工厂方法：按当前 UTC 时刻创建简历变更进程内事件。
    public static ResumeUpdatedLocalEvent of(String sourceModule, String reason) {
        return new ResumeUpdatedLocalEvent(sourceModule, reason, Instant.now());
    }
}
