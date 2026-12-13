// ==============================================================================
// 【文件定位】阿里云 EventBridge 事件总线、HTTP 事件源与单函数路由规则（infra/aliyun/messaging.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> Serverless 异步事件总线层。
// - 【作用与原理】
//   与谷歌云 `infra/gcp/messaging.tf` 100% 镜像对称：
//   - 原 `me.eneisyou.resume.updated` 已收敛为同进程 Spring 本地事件 + 统一 Redis 缓存失效；
//   - 精准保留 `me.eneisyou.visitor.invite.created` 的 Serverless 外部慢 I/O 异步回调闭环：
//     访客提交邀约后经 EventBridge HTTP Target（`acs.api.http`）可靠推送到唯一 FC 3.0 函数
//     `sp-app-flsp-jpa` 的 `/internal/events/visitor-invite?token=...`（即使函数已缩容到 0 也能自动唤醒）。
// ==============================================================================

resource "alicloud_event_bridge_event_bus" "main" {
  event_bus_name = "${var.resource_prefix}-${var.env}-bus"
  description    = "CloudEvents 1.0 领域事件自定义总线（对接阿里云 FC 3.0 模块化单体）"
}

resource "alicloud_event_bridge_event_source_v2" "http_webhook" {
  event_bus_name         = alicloud_event_bridge_event_bus.main.event_bus_name
  event_source_name      = "${var.resource_prefix}-${var.env}-http-source"
  description            = "供模块化单体 FC 3.0 提交 visitor.invite.created CloudEvents JSON 的自定义 HTTP 事件源"
  linked_external_source = true

  source_http_event_parameters {
    type            = "HTTPS"
    security_config = "none"
    method          = ["POST"]
  }
}

resource "alicloud_event_bridge_rule" "visitor_invite_to_monolith" {
  event_bus_name = alicloud_event_bridge_event_bus.main.event_bus_name
  rule_name      = "${var.resource_prefix}-${var.env}-visitor-invite"
  description    = "把访客邀约事件（me.eneisyou.visitor.invite.created）可靠推送给模块化单体 FC 3.0 函数"
  filter_pattern = jsonencode({
    data = {
      body = {
        type = ["me.eneisyou.visitor.invite.created"]
      }
    }
  })

  targets {
    target_id = "sp-app-flsp-jpa-invite"
    type      = "acs.api.http"
    endpoint  = "${alicloud_fcv3_trigger.monolith_http.http_trigger[0].url_internet}/internal/events/visitor-invite?token=${local.effective_event_push_token}"

    param_list {
      resource_key = "url"
      form         = "CONSTANT"
      value        = "${alicloud_fcv3_trigger.monolith_http.http_trigger[0].url_internet}/internal/events/visitor-invite?token=${local.effective_event_push_token}"
    }
    param_list {
      resource_key = "Method"
      form         = "CONSTANT"
      value        = "POST"
    }
    param_list {
      resource_key = "Body"
      form         = "ORIGINAL"
    }
  }
}
