// ==============================================================================
// 【文件定位】谷歌云 Flutter Web 静态源站桶（GCS）与可选 Cloud CDN 编排（infra/gcp/frontend_cdn.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 前端静态托管与边缘缓存层。
// - 【作用与原理】
//   清晰落实「GCS 源站（仓库）↔ Cloud CDN（分店边缘缓存）」双层架构：
//   1. 为 3 套对照 Flutter Web 应用（Riverpod / Bloc / Cubit）各自创建独立 GCS 存储桶，绝不互相覆盖；
//   2. 自动配好 SPA 路径模式（`usePathUrlStrategy()`）必配的 **404 回退到 `index.html`**，
//      确保用户直接刷新 `/projects/flsp-core` 等子路由时不会看到 404 报错页；
//   3. 当开启 `enable_gcp_cloud_cdn = true` 时，自动创建支持 Cloud CDN 的后端桶（`USE_ORIGIN_HEADERS` 严格尊重
//      `cd.yaml` Stage 5C 上传的三档 `Cache-Control` 缓存头）以及 URL Map（供 `cd.yaml` 执行全网 CDN 刷新）。
// - 【调用链路】本文件生成的桶名与 URL Map 名称会通过 `outputs.tf` 直接打印，
//   对应填入 GitHub Variables 中的 `GCP_GCS_BUCKET_*` 与 `GCP_CDN_URL_MAP_*`。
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
}

// ------------------------------------------------------------------------------
// 【分区】一、3 套 Flutter Web 独立 GCS 源站桶（含 SPA 404 回退）
// ------------------------------------------------------------------------------

resource "google_storage_bucket" "frontend_origin" {
  for_each = local.active_frontends

  // 【避坑提醒】GCS 桶名全球唯一，因此拼上 project_id 与环境名避免被别人抢注冲突
  name                        = "${var.project_id}-${var.resource_prefix}-${var.env}-${each.value}-web"
  location                    = var.region
  storage_class               = "STANDARD"
  uniform_bucket_level_access = true
  force_destroy               = !var.deletion_protection

  website {
    main_page_suffix = "index.html"
    // 配合 Flutter Web `usePathUrlStrategy()`：所有前端子路径回退交由 index.html 的 go_router 接管
    not_found_page = "index.html"
  }

  depends_on = [google_project_service.enabled_apis]
}

resource "google_storage_bucket_iam_member" "frontend_public_read" {
  for_each = google_storage_bucket.frontend_origin

  bucket = each.value.name
  role   = "roles/storage.objectViewer"
  member = "allUsers"
}

// ------------------------------------------------------------------------------
// 【分区】二、可选 Cloud CDN 后端桶与 URL Map（与 cd.yaml Stage 5C 刷新命令直连）
// ------------------------------------------------------------------------------

resource "google_compute_backend_bucket" "frontend_cdn" {
  for_each = var.enable_gcp_cloud_cdn ? google_storage_bucket.frontend_origin : {}

  name        = "${var.resource_prefix}-${var.env}-${local.active_frontends[each.key]}-backend-bucket"
  bucket_name = each.value.name
  enable_cdn  = true

  cdn_policy {
    // 【作用与原理】严格遵守 cd.yaml 上传时设置的三档 Cache-Control 头（入口 no-cache、普通产物 s-maxage=1年、canvaskit 30天）
    cache_mode = "USE_ORIGIN_HEADERS"
  }

  depends_on = [google_project_service.enabled_apis]
}

resource "google_compute_url_map" "frontend_cdn" {
  for_each = google_compute_backend_bucket.frontend_cdn

  name            = "${var.resource_prefix}-${var.env}-${local.active_frontends[each.key]}-url-map"
  default_service = each.value.id
}
