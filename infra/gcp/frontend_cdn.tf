// ==============================================================================
// 【文件定位】谷歌云 Flutter Web 静态源站桶（GCS）与可选 Cloud CDN 编排（infra/gcp/frontend_cdn.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 前端静态托管与全球边缘缓存层。
// - 【作用与原理】
//   落实「GCS 静态对象源站 + 可选 Cloud CDN 全球边缘缓存」双层托管架构：
//   1. 为 3 套 Flutter Web 对照应用（`fl_app_client_riverpod`、`fl_app_client_bloc`、`fl_app_client_cubit`）
//      分别创建独立的公开只读 GCS 存储桶，互不覆盖；
//   2. 开启静态网站托管并将 `not_found_page` 指向 `index.html`，完整支持 Flutter Web 的
//      `usePathUrlStrategy()`：当访客直接打开或刷新 `/projects/flsp-monorepo` 等前端深链时，
//      GCS 返回 `index.html` 交由应用内 `GoRouter` 解析路由，不出现 404 报错页；
//   3. 当开启 `var.enable_gcp_cloud_cdn = true` 时，为每个源站桶创建对应的 Cloud CDN 后端桶
//      （`cache_mode = "USE_ORIGIN_HEADERS"`，严格遵循 `.github/workflows/uat.yaml` 同步文件时写入的
//      三档 `Cache-Control` 缓存策略）与 URL Map（供 `uat.yaml` 发布后自动执行全网缓存失效）。
// - 【调用链路】
//   * 变量输入：`infra/gcp/variables.tf`（`enabled_frontends`、`enable_gcp_cloud_cdn`、`deletion_protection` 等）；
//   * 对外输出：`infra/gcp/outputs.tf` 导出 `GCP_GCS_BUCKET_*` 与 `GCP_CDN_URL_MAP_*` 填入 GitHub Variables；
//   * 同步与刷新方：`.github/workflows/uat.yaml` 中的 `deploy-frontend-gcp` 作业。
// ==============================================================================

locals {
  // 映射仓库内 3 套 Flutter Web 应用目录名到简短桶名后缀，避免超出 GCS 桶名长度限制。
  frontend_slugs = {
    fl_app_client_riverpod = "riverpod"
    fl_app_client_bloc     = "bloc"
    fl_app_client_cubit    = "cubit"
  }

  // 根据 `var.enabled_frontends` 白名单过滤出本次实际需要建桶的前端应用子集（默认全量 3 套）。
  active_frontends = {
    for k, slug in local.frontend_slugs : k => slug
    if contains(toset(var.enabled_frontends), k)
  }
}

// ------------------------------------------------------------------------------
// 【分区】一、3 套 Flutter Web 独立 GCS 静态源站桶（含 SPA 404 回退到 `index.html`）
// ------------------------------------------------------------------------------

resource "google_storage_bucket" "frontend_origin" {
  for_each = local.active_frontends

  // 【避坑提醒】GCS 桶名在全网谷歌云账号间全局唯一，因此拼入 `var.project_id` 与 `var.env` 避免重名抢注冲突。
  name          = "${var.project_id}-${var.resource_prefix}-${var.env}-${each.value}-web"
  location      = var.region
  storage_class = "STANDARD"
  // 启用统一桶级访问控制（Uniform Bucket-Level Access），统一用下方 IAM 策略管理公开只读权限而非旧式对象 ACL。
  uniform_bucket_level_access = true
  // 关闭删除保护时允许 `terraform destroy` 一并清空并删除桶内静态产物，生产开启保护时禁止强删。
  force_destroy = !var.deletion_protection

  website {
    // 访问根路径 `/` 时默认返回 Flutter Web 宿主入口 `index.html`。
    main_page_suffix = "index.html"
    // 配合 Flutter Web `usePathUrlStrategy()`：任意前端深链（如 `/projects/flsp-monorepo`）找不到对应静态文件时
    // 自动回退返回 `index.html`，交由客户端 `GoRouter` 接管路由渲染。
    not_found_page = "index.html"
  }

  depends_on = [google_project_service.enabled_apis]
}

// 为每个前端源站桶授予匿名公开只读权限（`roles/storage.objectViewer`），允许全球浏览器与 CDN 回源拉取静态资源。
resource "google_storage_bucket_iam_member" "frontend_public_read" {
  for_each = google_storage_bucket.frontend_origin

  bucket = each.value.name
  role   = "roles/storage.objectViewer"
  member = "allUsers"
}

// ------------------------------------------------------------------------------
// 【分区】二、可选 Cloud CDN 后端桶与 URL Map（与 `.github/workflows/uat.yaml` 刷新命令直连）
// ------------------------------------------------------------------------------

// 仅当 `var.enable_gcp_cloud_cdn = true` 时为每个 GCS 桶封装开启 Cloud CDN 的后端桶资源。
resource "google_compute_backend_bucket" "frontend_cdn" {
  for_each = var.enable_gcp_cloud_cdn ? google_storage_bucket.frontend_origin : {}

  name        = "${var.resource_prefix}-${var.env}-${local.active_frontends[each.key]}-backend-bucket"
  bucket_name = each.value.name
  enable_cdn  = true

  cdn_policy {
    // 严格遵守 `.github/workflows/uat.yaml` 的 `deploy-frontend-gcp` 上传对象时设置的三档 `Cache-Control` 响应头：
    // 1. 常规产物与 `.wasm`：`public, max-age=60, s-maxage=31536000, must-revalidate`；
    // 2. `canvaskit/` 与 `icons/`：`public, max-age=2592000`（30 天）；
    // 3. `index.html` / `flutter_bootstrap.js` / `flutter_service_worker.js` / `version.json`：`no-cache, no-store, must-revalidate`。
    cache_mode = "USE_ORIGIN_HEADERS"
  }

  depends_on = [google_project_service.enabled_apis]
}

// 为每个启用了 Cloud CDN 的后端桶创建对应的 URL Map，供 `.github/workflows/uat.yaml` 执行
// `gcloud compute url-maps invalidate-cdn-cache "<url-map>" --path="/*" --async` 主动刷新全球边缘缓存。
resource "google_compute_url_map" "frontend_cdn" {
  for_each = google_compute_backend_bucket.frontend_cdn

  name            = "${var.resource_prefix}-${var.env}-${local.active_frontends[each.key]}-url-map"
  default_service = each.value.id
}
