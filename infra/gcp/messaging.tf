// ==============================================================================
// 【文件定位】谷歌云 Pub/Sub 异步事件主题与 HTTP Push 订阅编排（infra/gcp/messaging.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> Serverless 异步事件总线层。
// - 【作用与原理】
//   精准对接后端公共库 `sp_lib_config/.../GcpPubSubRestEventPublisher#resolveTopicId` 的默认命名规则：
//   1. 主题 `resume_updated`（名称 `<resource_prefix>-me-eneisyou-resume-updated`）：
//      简历双服务更新档案/项目后自动向该主题发 CloudEvents 1.0；Pub/Sub 通过 HTTP Push 自动唤醒下游
//      `sp_svc_twin_r4j` / `sp_svc_twin_vt` 的 `/internal/events/resume-updated` 清空缓存；
//   2. 主题 `visitor_invite_created`（名称 `<resource_prefix>-me-eneisyou-visitor-invite-created`）：
//      访客双服务主事务提交（AFTER_COMMIT）后发事件，Pub/Sub 通过 HTTP Push 回调
//      `sp_svc_visitor_jpa` / `sp_svc_visitor_mybatis` 的 `/internal/events/visitor-invite`；
//   3. 全部 Push 端点自动附带 `?token=<effective_event_push_token>`，由 `EventPushGuard` 做常量时间鉴权与幂等防重。
// - 【数据流向】
//   Cloud Run（Metadata 换 OAuth2 Token）─► POST Pub/Sub REST API ─► Pub/Sub Push 订阅
//   ─► HTTP POST Cloud Run `/internal/events/**?token=...` ─► 返回 200 ACK（失败则按指数退避自动重试）。
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、CNCF CloudEvents 对应的两个 GCP Pub/Sub 主题
// ------------------------------------------------------------------------------

resource "google_pubsub_topic" "resume_updated" {
  name = "${var.resource_prefix}-me-eneisyou-resume-updated"

  depends_on = [google_project_service.enabled_apis]
}

resource "google_pubsub_topic" "visitor_invite_created" {
  name = "${var.resource_prefix}-me-eneisyou-visitor-invite-created"

  depends_on = [google_project_service.enabled_apis]
}

// ------------------------------------------------------------------------------
// 【分区】二、按已启用微服务动态创建 HTTP Push 订阅（缩容到 0 也能自动唤醒）
// ------------------------------------------------------------------------------

locals {
  enabled_twin_push_targets = {
    for k, svc in google_cloud_run_v2_service.edge_services : k => svc.uri
    if k == "sp_svc_twin_r4j" || k == "sp_svc_twin_vt"
  }

  enabled_visitor_push_targets = {
    for k, svc in google_cloud_run_v2_service.core_services : k => svc.uri
    if k == "sp_svc_visitor_jpa" || k == "sp_svc_visitor_mybatis"
  }
}

resource "google_pubsub_subscription" "twin_resume_updated_push" {
  for_each = local.enabled_twin_push_targets

  name                 = "${var.resource_prefix}-${replace(each.key, "_", "-")}-resume-push"
  topic                = google_pubsub_topic.resume_updated.id
  ack_deadline_seconds = 30

  push_config {
    push_endpoint = "${each.value}/internal/events/resume-updated?token=${local.effective_event_push_token}"
  }

  retry_policy {
    minimum_backoff = "10s"
    maximum_backoff = "600s"
  }
}

resource "google_pubsub_subscription" "visitor_invite_push" {
  for_each = local.enabled_visitor_push_targets

  name                 = "${var.resource_prefix}-${replace(each.key, "_", "-")}-invite-push"
  topic                = google_pubsub_topic.visitor_invite_created.id
  ack_deadline_seconds = 30

  push_config {
    push_endpoint = "${each.value}/internal/events/visitor-invite?token=${local.effective_event_push_token}"
  }

  retry_policy {
    minimum_backoff = "10s"
    maximum_backoff = "600s"
  }
}
