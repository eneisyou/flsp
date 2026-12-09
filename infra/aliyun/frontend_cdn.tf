// ==============================================================================
// 【文件定位】阿里云 Flutter Web 静态源站桶（OSS）与可选阿里云 CDN 编排（infra/aliyun/frontend_cdn.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 前端静态托管与边缘缓存层。
// - 【作用与原理】
//   严格落实「OSS 源站（仓库）↔ 阿里云 CDN（分店边缘缓存）」双层架构，并与 `infra/gcp/frontend_cdn.tf` 镜像对称：
//   1. 为 3 套 Flutter Web 应用各自建独立 OSS 存储桶（带阿里云账号后 6 位防全局重名），开启公共读；
//   2. 通过新版独立子资源 `alicloud_oss_bucket_website` 自动配置 **SPA 404 回退到 `index.html` 且返回 HTTP 200**，
//      确保 Flutter Web `usePathUrlStrategy()` 直链刷新 `/projects/:slug` 永不报 404；
//   3. 当开启 `enable_aliyun_cdn = true` 并在 `frontend_cdn_domains` 中填写已完成国内 ICP 备案的域名时，
//      自动创建阿里云 CDN 加速域名回源到对应 OSS 源站桶，供 `cd.yaml` Stage 5D 自动执行全网目录刷新。
// ==============================================================================

locals {
  frontend_slugs = {
    fl_app_client_riverpod = "riverpod"
    fl_app_client_bloc     = "bloc"
    fl_app_client_cubit    = "cubit"
  }

  active_frontends = {
    for k, slug in local.frontend_slugs : k => slug
    if contains(toset(var.enabled_frontends), k)
  }

  account_suffix = substr(data.alicloud_caller_identity.current.account_id, -6, 6)

  active_cdn_domains = var.enable_aliyun_cdn ? {
    for k, domain in var.frontend_cdn_domains : k => domain
    if contains(keys(local.active_frontends), k) && trimspace(domain) != ""
  } : {}
}

// ------------------------------------------------------------------------------
// 【分区】一、3 套 Flutter Web 独立 OSS 源站桶 + 静态网站 SPA 404 回退
// ------------------------------------------------------------------------------

resource "alicloud_oss_bucket" "frontend_origin" {
  for_each = local.active_frontends

  bucket        = "${var.resource_prefix}-${var.env}-${each.value}-web-${local.account_suffix}"
  storage_class = "Standard"
  force_destroy = true

  lifecycle {
    // 【避坑提醒】当静态网站托管与 ACL 使用独立子资源管理时，必须忽略主桶上的旧内联块防止状态漂移
    ignore_changes = [website]
  }
}

resource "alicloud_oss_bucket_acl" "frontend_public_read" {
  for_each = alicloud_oss_bucket.frontend_origin

  bucket = each.value.bucket
  acl    = "public-read"
}

resource "alicloud_oss_bucket_website" "frontend_spa" {
  for_each = alicloud_oss_bucket.frontend_origin

  bucket = each.value.bucket

  index_document {
    suffix          = "index.html"
    support_sub_dir = "true"
    type            = "0"
  }

  error_document {
    // 【作用与原理】配合 Flutter Web `usePathUrlStrategy()`：所有前端子路由 404 回退到 index.html 并返回 200
    key         = "index.html"
    http_status = "200"
  }
}

// ------------------------------------------------------------------------------
// 【分区】二、可选阿里云 CDN 边缘加速域名（国内加速需先完成工信部 ICP 备案）
// ------------------------------------------------------------------------------

resource "alicloud_cdn_domain_new" "frontend_cdn" {
  for_each = local.active_cdn_domains

  domain_name = each.value
  cdn_type    = "web"
  scope       = "domestic"

  sources {
    content  = alicloud_oss_bucket.frontend_origin[each.key].extranet_endpoint
    type     = "oss"
    priority = 20
    port     = 80
    weight   = 15
  }
}
