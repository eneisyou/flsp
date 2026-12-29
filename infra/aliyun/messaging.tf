// ==============================================================================
// 【文件定位】阿里云 EventBridge 事件总线、HTTP 事件源与单函数路由规则（infra/aliyun/messaging.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> Serverless 异步事件通知总线层。
// - 【作用与原理】
//   与谷歌云 `infra/gcp/messaging.tf` 1:1 镜像对称：
//   1. 简历更新通知 `ResumeUpdatedLocalEvent`（`ja_lib_common`）已收敛为同进程 Spring 本地事件 +
//      Redis 缓存失效，不经公网消息中间件；
//   2. 仅保留访客面试邀约的外部慢通知事件 `me.eneisyou.visitor.invite.created`：
//      - 出站发布：访客写库事务提交后，单体容器内的
//        `sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/messaging/AliyunEventBridgeHttpEventPublisher.java`
//        向本文件创建的自定义 HTTP 事件源 Webhook 发送 CloudEvents JSON；
//      - 入站投递：下方 EventBridge 规则按 `data.body.type` 过滤命中该事件，通过 HTTP 目标（`acs.api.http`）
//        POST 推送到 FC 3.0 单体函数 `sp-app-flsp-jpa` 的 `/internal/events/visitor-invite?token=...`
//        （由 `sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/messaging/EventPushGuard.java` 验签），
//        即使函数已缩容到 0 实例也能可靠唤醒并完成外部通知投递。
// - 【调用链路】
//   * 依赖资源：`infra/aliyun/services.tf` 中的 `alicloud_fcv3_trigger.monolith_http` 公网地址与 `local.effective_event_push_token`；
//   * 运维回填步骤：首次 `terraform apply` 创建完 `http_webhook` 事件源后，在阿里云 EventBridge 控制台复制其生成的
//     Webhook 地址填入 `terraform.tfvars` 的 `eventbridge_webhook_url` 并再次 `apply` 即可打通完整闭环。
// ==============================================================================

// 创建本项目专属的阿里云 EventBridge 自定义事件总线，隔离其他业务事件流。
resource "alicloud_event_bridge_event_bus" "main" {
  event_bus_name = "${var.resource_prefix}-${var.env}-bus"
  description    = "CloudEvents 1.0 领域事件自定义总线（对接阿里云 FC 3.0 模块化单体）"
}

// 创建 HTTPS POST 自定义 Webhook 事件源，接收来自 `AliyunEventBridgeHttpEventPublisher` 的 CloudEvents JSON 报文。
resource "alicloud_event_bridge_event_source_v2" "http_webhook" {
  event_bus_name    = alicloud_event_bridge_event_bus.main.event_bus_name
  event_source_name = "${var.resource_prefix}-${var.env}-http-source"
  description       = "供模块化单体 FC 3.0 提交 visitor.invite.created CloudEvents JSON 的自定义 HTTP 事件源"
  // 标明由外部 HTTP 客户端（单体应用）主动推送接入，而非阿里云内建云产品事件源。
  linked_external_source = true

  source_http_event_parameters {
    // 强制 HTTPS 传输加密，仅放行 `POST` 方法；由 EventBridge 生成的高熵随机 Webhook URL 路径本身作为入站凭证。
    type            = "HTTPS"
    security_config = "none"
    method          = ["POST"]
  }
}

// 创建事件路由规则：精准匹配访客面试邀约事件，并将原始 CloudEvents JSON 原样 POST 推回单体 FC 3.0 内部回调端点。
resource "alicloud_event_bridge_rule" "visitor_invite_to_monolith" {
  event_bus_name = alicloud_event_bridge_event_bus.main.event_bus_name
  rule_name      = "${var.resource_prefix}-${var.env}-visitor-invite"
  description    = "把访客邀约事件（me.eneisyou.visitor.invite.created）可靠推送给模块化单体 FC 3.0 函数"
  // EventBridge HTTP 事件源会把原始 HTTP JSON 请求体包裹在 `data.body` 下，因此按 `data.body.type` 精确过滤。
  filter_pattern = jsonencode({
    data = {
      body = {
        type = ["me.eneisyou.visitor.invite.created"]
      }
    }
  })

  // 配置 HTTP Push 目标：指向 FC 3.0 公开触发器下的 `/internal/events/visitor-invite` 并附上共享校验令牌。
  targets {
    target_id = "sp-app-flsp-jpa-invite"
    type      = "acs.api.http"
    endpoint  = "${alicloud_fcv3_trigger.monolith_http.http_trigger[0].url_internet}/internal/events/visitor-invite?token=${local.effective_event_push_token}"

    // 目标请求地址参数（常量模式，与上方 `endpoint` 保持一致）。
    param_list {
      resource_key = "url"
      form         = "CONSTANT"
      value        = "${alicloud_fcv3_trigger.monolith_http.http_trigger[0].url_internet}/internal/events/visitor-invite?token=${local.effective_event_push_token}"
    }
    // 目标 HTTP 方法固定为 `POST`。
    param_list {
      resource_key = "Method"
      form         = "CONSTANT"
      value        = "POST"
    }
    // 将完整 EventBridge 包装事件原样透传给后端，由 `sp_lib_config/.../messaging/CloudEventPushDecoder.java` 统一解包还原。
    param_list {
      resource_key = "Body"
      form         = "ORIGINAL"
    }
  }
}
