// ==============================================================================
// 【文件定位】阿里云 EventBridge 事件总线、HTTP 事件源与 FC 3.0 路由规则（infra/aliyun/messaging.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> Serverless 异步事件总线层。
// - 【作用与原理】
//   与谷歌云 `infra/gcp/messaging.tf` 100% 镜像对称，配合 `AliyunEventBridgeHttpEventPublisher`：
//   1. 创建自定义事件总线 `alicloud_event_bridge_event_bus`；
//   2. 创建 HTTP 自定义事件源 `alicloud_event_bridge_event_source_v2`，为简历与访客微服务提供标准 Webhook 入口；
//   3. 按 CloudEvents 1.0 的 `type` 字段建立两条投递规则（`alicloud_event_bridge_rule`），
//      通过 **HTTP Target（`acs.api.http`）** 把事件推送到下游 FC 3.0 HTTP 触发器的 `/internal/events/**?token=...`：
//      * `me.eneisyou.resume.updated` ─► 推送至 `sp_svc_twin_r4j` / `sp_svc_twin_vt` 清空内存简历缓存；
//      * `me.eneisyou.visitor.invite.created` ─► 推送至 `sp_svc_visitor_jpa` / `sp_svc_visitor_mybatis` 记录访客邀约通知。
// - 【调用链路】
//   FC 3.0（`AliyunEventBridgeHttpEventPublisher`）─► POST EventBridge HTTP 事件源 Webhook
//   ─► EventBridge 规则匹配 ─► HTTP Target POST 下游 FC 3.0 `/internal/events/**`（缩容到 0 也能自动唤醒）。
// ==============================================================================

resource "alicloud_event_bridge_event_bus" "main" {
  event_bus_name = "${var.resource_prefix}-${var.env}-bus"
  description    = "双云 CloudEvents 1.0 领域事件自定义总线（对接阿里云 FC 3.0 微服务）"
}

resource "alicloud_event_bridge_event_source_v2" "http_webhook" {
  event_bus_name         = alicloud_event_bridge_event_bus.main.event_bus_name
  event_source_name      = "${var.resource_prefix}-${var.env}-http-source"
  description            = "供简历与访客 FC 3.0 微服务提交 CloudEvents 1.0 JSON 的自定义 HTTP 事件源"
  linked_external_source = true

  source_http_event_parameters {
    type            = "HTTPS"
    security_config = "none"
    method          = ["POST"]
  }
}

// ------------------------------------------------------------------------------
// 【分区】事件路由规则：按已启用目标函数动态绑定 HTTP Target 推送目标
// ------------------------------------------------------------------------------

locals {
  enabled_twin_fc_urls = {
    for k, trig in alicloud_fcv3_trigger.edge_http_triggers : k => trig.http_trigger[0].url_internet
    if k == "sp_svc_twin_r4j" || k == "sp_svc_twin_vt"
  }

  enabled_visitor_fc_urls = {
    for k, trig in alicloud_fcv3_trigger.core_http_triggers : k => trig.http_trigger[0].url_internet
    if k == "sp_svc_visitor_jpa" || k == "sp_svc_visitor_mybatis"
  }
}

resource "alicloud_event_bridge_rule" "resume_updated_to_twin" {
  count = length(local.enabled_twin_fc_urls) > 0 ? 1 : 0

  event_bus_name = alicloud_event_bridge_event_bus.main.event_bus_name
  rule_name      = "${var.resource_prefix}-${var.env}-resume-updated"
  description    = "把简历变更事件（me.eneisyou.resume.updated）推送给已启用的 AI 数字分身 FC 3.0 函数"
  filter_pattern = jsonencode({
    data = {
      body = {
        type = ["me.eneisyou.resume.updated"]
      }
    }
  })

  dynamic "targets" {
    for_each = local.enabled_twin_fc_urls
    content {
      target_id = replace(targets.key, "_", "-")
      type      = "acs.api.http"
      endpoint  = "${targets.value}/internal/events/resume-updated?token=${local.effective_event_push_token}"

      param_list {
        resource_key = "url"
        form         = "CONSTANT"
        value        = "${targets.value}/internal/events/resume-updated?token=${local.effective_event_push_token}"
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
}

resource "alicloud_event_bridge_rule" "visitor_invite_to_visitor" {
  count = length(local.enabled_visitor_fc_urls) > 0 ? 1 : 0

  event_bus_name = alicloud_event_bridge_event_bus.main.event_bus_name
  rule_name      = "${var.resource_prefix}-${var.env}-visitor-invite"
  description    = "把访客邀约事件（me.eneisyou.visitor.invite.created）推送给已启用的访客 FC 3.0 函数"
  filter_pattern = jsonencode({
    data = {
      body = {
        type = ["me.eneisyou.visitor.invite.created"]
      }
    }
  })

  dynamic "targets" {
    for_each = local.enabled_visitor_fc_urls
    content {
      target_id = replace(targets.key, "_", "-")
      type      = "acs.api.http"
      endpoint  = "${targets.value}/internal/events/visitor-invite?token=${local.effective_event_push_token}"

      param_list {
        resource_key = "url"
        form         = "CONSTANT"
        value        = "${targets.value}/internal/events/visitor-invite?token=${local.effective_event_push_token}"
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
}
