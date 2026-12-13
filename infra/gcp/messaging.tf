// ==============================================================================
// 【文件定位】谷歌云 Pub/Sub 异步事件主题与 HTTP Push 订阅编排（infra/gcp/messaging.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> Serverless 异步事件总线层。
// - 【作用与原理】
//   模块化单体化改造后：
//   - 原 `me.eneisyou.resume.updated` 已收敛为同进程 Spring `ResumeUpdatedLocalEvent` + 统一 Redis 缓存失效，不再绕公网消息总线；
//   - 精准保留 `me.eneisyou.visitor.invite.created`（访客面试邀约的外部慢 I/O 异步通知闭环）：
//     主事务提交（AFTER_COMMIT）后投递至本 Topic，由 Pub/Sub HTTP Push 可靠唤醒无状态单体容器的
//     `/internal/events/visitor-invite?token=<effective_event_push_token>`（由 `EventPushGuard` 验签并做幂等防重），
//     防止 Cloud Run 在 HTTP 响应返回后冻结 CPU 导致后台通知丢失。
// ==============================================================================

resource "google_pubsub_topic" "visitor_invite_created" {
  name = "${var.resource_prefix}-visitor-invite-created"

  depends_on = [google_project_service.enabled_apis]
}

resource "google_pubsub_subscription" "visitor_invite_push" {
  name                 = "${var.resource_prefix}-monolith-invite-push"
  topic                = google_pubsub_topic.visitor_invite_created.id
  ack_deadline_seconds = 30

  push_config {
    push_endpoint = "${google_cloud_run_v2_service.monolith.uri}/internal/events/visitor-invite?token=${local.effective_event_push_token}"
  }

  retry_policy {
    minimum_backoff = "10s"
    maximum_backoff = "600s"
  }
}
