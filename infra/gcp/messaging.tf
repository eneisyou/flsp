// ==============================================================================
// 【文件定位】谷歌云 Pub/Sub 异步事件主题与 HTTP Push 订阅编排（infra/gcp/messaging.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> Serverless 异步事件通知总线层。
// - 【作用与原理】
//   在模块化单体架构下，模块间异步解耦按「同进程快事件」与「跨进程慢通知」清晰分层：
//   1. 简历更新通知 `ResumeUpdatedLocalEvent`（`ja_lib_common`）已收敛为同进程 Spring 本地事件 +
//      Redis 缓存失效，不走公网消息总线；
//   2. 访客面试邀约的外部通知事件 `me.eneisyou.visitor.invite.created` 属于慢 I/O 外部回调，
//      刻意保留 GCP Pub/Sub：业务事务提交后（`@TransactionalEventListener(phase = AFTER_COMMIT)`）
//      由 `sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/messaging/GcpPubSubRestEventPublisher.java`
//      投递至本 Topic，再由下方 HTTP Push 订阅可靠回调 Cloud Run 单体容器的
//      `/internal/events/visitor-invite?token=<effective_event_push_token>`（经
//      `sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/messaging/EventPushGuard.java` 验签），
//      避免 Cloud Run 在 HTTP 响应返回后立即冻结 CPU（`cpu_idle = true`）导致后台异步通知线程被中断丢失。
// - 【调用链路】
//   * 依赖资源：`infra/gcp/apis_and_iam.tf`（API 开关与 `local.effective_event_push_token`）、
//     `infra/gcp/services.tf`（`google_cloud_run_v2_service.monolith.uri`）；
//   * 容器反向引用：`infra/gcp/services.tf` 把本文件主题名注入容器环境变量 `GCP_TOPIC_VISITOR_INVITE`。
// ==============================================================================

// 创建承载访客面试邀约 CloudEvents 消息的 GCP Pub/Sub 主题。
resource "google_pubsub_topic" "visitor_invite_created" {
  // 主题名称默认 `eneisyou-visitor-invite-created`，同步通过 `GCP_TOPIC_VISITOR_INVITE` 注入单体容器。
  name = "${var.resource_prefix}-visitor-invite-created"

  // 等待 `pubsub.googleapis.com` API 启用后再创建主题。
  depends_on = [google_project_service.enabled_apis]
}

// 创建 HTTP Push 订阅：Pub/Sub 收到消息后主动以 HTTPS POST 唤醒无状态 Cloud Run 单体容器处理慢通知。
resource "google_pubsub_subscription" "visitor_invite_push" {
  name  = "${var.resource_prefix}-monolith-invite-push"
  topic = google_pubsub_topic.visitor_invite_created.id
  // 投递确认超时设为 30 秒：为容器冷启动与外部通知发送留足响应窗口，超时未返回 2xx 将触发指数退避重试。
  ack_deadline_seconds = 30

  push_config {
    // 拼接 Cloud Run 公网 HTTPS 地址 + 内部事件接收路径 + 与容器 `EVENT_PUSH_TOKEN` 一致的共享校验令牌。
    push_endpoint = "${google_cloud_run_v2_service.monolith.uri}/internal/events/visitor-invite?token=${local.effective_event_push_token}"
  }

  // 配置失败指数退避重试策略：首次重试等待 10 秒，随后逐步拉长至最长 600 秒（10 分钟），防止瞬时抖动丢消息。
  retry_policy {
    minimum_backoff = "10s"
    maximum_backoff = "600s"
  }
}
