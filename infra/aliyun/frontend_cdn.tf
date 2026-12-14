// ==============================================================================
// 【文件定位】阿里云 Flutter Web 静态源站桶（OSS）与可选阿里云 CDN 编排（infra/aliyun/frontend_cdn.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 前端静态对象托管与国内边缘缓存层。
// - 【作用与原理】
//   落实「OSS 静态对象源站 + 可选阿里云 CDN 国内边缘缓存」双层托管架构，并与谷歌云
//   `infra/gcp/frontend_cdn.tf` 1:1 对称：
//   1. 为 3 套 Flutter Web 对照应用各自创建独立 OSS 存储桶（后缀拼入当前阿里云账号后 6 位防全局重名），
//      并通过独立子资源 `alicloud_oss_bucket_acl` 开放 `public-read` 公共读权限；
//   2. 通过新版独立子资源 `alicloud_oss_bucket_website` 配置首页 `index.html` 与 SPA 404 回退
//      （`error_document.key = "index.html"` 且 `http_status = "200"`），保证 Flutter Web 的
//      `usePathUrlStrategy()` 直接刷新 `/projects/flsp-monorepo` 等深链时不会报 404 错误；
//   3. 当开启 `var.enable_aliyun_cdn = true` 且在 `var.frontend_cdn_domains` 中配置了已完成国内
//      工信部 ICP 备案的加速域名时，自动创建回源到对应 OSS 桶的阿里云 CDN 域名，
//      由 `.github/workflows/uat.yaml` 的 `deploy-frontend-aliyun` 作业自动同步文件并刷新全网目录缓存。
// - 【调用链路】
//   * 数据与变量源：`infra/aliyun/variables.tf` 与 `infra/aliyun/network_and_data.tf`（`data.alicloud_caller_identity.current`）；
//   * 对外输出：`infra/aliyun/outputs.tf` 导出 `ALI_OSS_BUCKET_*` 与 `ALI_CDN_DOMAIN_*` 填入 GitHub Variables；
//   * 同步与刷新方：`.github/workflows/uat.yaml` 中的 `deploy-frontend-aliyun` 作业（通过 `ossutil v2` 写入三档缓存头并调用 `aliyun cdn RefreshObjectCaches`）。
// ==============================================================================

locals {
  // 映射仓库内 3 套 Flutter Web 应用目录名到简短桶名后缀。
  frontend_slugs = {
    fl_app_client_riverpod = "riverpod"
    fl_app_client_bloc     = "bloc"
    fl_app_client_cubit    = "cubit"
  }

  // 根据 `var.enabled_frontends` 过滤出本次需要创建 OSS 桶的应用子集（默认全量 3 套）。
  active_frontends = {
    for k, slug in local.frontend_slugs : k => slug
    if contains(toset(var.enabled_frontends), k)
  }

  // 截取当前阿里云账号 ID 末尾 6 位数字作为全局防重名后缀（阿里云 OSS 桶名全网唯一）。
  account_suffix = substr(data.alicloud_caller_identity.current.account_id, -6, 6)

  // 仅当开启 `enable_aliyun_cdn` 时，筛出同时属于活跃前端且域名非空的有效加速域名映射。
  active_cdn_domains = var.enable_aliyun_cdn ? {
    for k, domain in var.frontend_cdn_domains : k => domain
    if contains(keys(local.active_frontends), k) && trimspace(domain) != ""
  } : {}
}

// ------------------------------------------------------------------------------
// 【分区】一、3 套 Flutter Web 独立 OSS 静态源站桶 + 公共读 ACL + SPA 404 回退
// ------------------------------------------------------------------------------

resource "alicloud_oss_bucket" "frontend_origin" {
  for_each = local.active_frontends

  // 拼入前缀、环境、应用简称与账号后 6 位，确保在全网阿里云 OSS 命名空间中全局唯一。
  bucket        = "${var.resource_prefix}-${var.env}-${each.value}-web-${local.account_suffix}"
  storage_class = "Standard"
  // 允许 `terraform destroy` 一并清理桶内已同步的静态构建产物，避免非空桶报错阻断销毁。
  force_destroy = true

  lifecycle {
    // 【避坑提醒】静态网站托管已拆出到下方独立子资源 `alicloud_oss_bucket_website`，
    // 必须忽略主桶上旧版内联 `website` 属性的差异，防止每次 `terraform plan` 误判配置漂移。
    ignore_changes = [website]
  }
}

// 使用独立子资源为每个前端 OSS 源站桶授予 `public-read` 公共读权限，允许浏览器与 CDN 回源拉取静态产物。
resource "alicloud_oss_bucket_acl" "frontend_public_read" {
  for_each = alicloud_oss_bucket.frontend_origin

  bucket = each.value.bucket
  acl    = "public-read"
}

// 为每个前端 OSS 源站桶启用静态网站托管与 SPA 404 路由回退配置。
resource "alicloud_oss_bucket_website" "frontend_spa" {
  for_each = alicloud_oss_bucket.frontend_origin

  bucket = each.value.bucket

  index_document {
    // 访问目录根路径时默认返回 Flutter Web 入口页 `index.html`。
    suffix          = "index.html"
    support_sub_dir = "true"
    type            = "0"
  }

  error_document {
    // 配合 Flutter Web `usePathUrlStrategy()`：当请求 `/projects/flsp-monorepo` 等客户端路由在桶中找不到静态文件时，
    // 直接回退返回 `index.html` 且响应状态码设为 `200`，交由前端 `GoRouter` 无缝渲染对应页面。
    key         = "index.html"
    http_status = "200"
  }
}

// ------------------------------------------------------------------------------
// 【分区】二、可选阿里云 CDN 国内边缘加速域名（要求所填域名已完成工信部 ICP 备案）
// ------------------------------------------------------------------------------

resource "alicloud_cdn_domain_new" "frontend_cdn" {
  for_each = local.active_cdn_domains

  domain_name = each.value
  // `web` 表示网页小文件静态加速类型，适配 Flutter Web 的 HTML/JS/Wasm/图标资源。
  cdn_type = "web"
  // 加速区域限定中国内地（`domestic`），对国内访客延迟最低，但强制要求加速域名已完成工信部 ICP 备案。
  scope = "domestic"

  // 配置回源站指向对应应用的 OSS 公网域名，由 `.github/workflows/uat.yaml` 同步后的三档 `Cache-Control` 控制缓存周期。
  sources {
    content  = alicloud_oss_bucket.frontend_origin[each.key].extranet_endpoint
    type     = "oss"
    priority = 20
    port     = 80
    weight   = 15
  }
}
