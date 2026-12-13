// ==============================================================================
// 【文件定位】谷歌云基建结果与 GitHub Actions 配置速查输出（infra/gcp/outputs.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 与 `.github/workflows/uat.yaml` 的自动化对接桥梁。
// - 【作用与原理】
//   执行完 `terraform apply` 后，运行 `terraform output` 即可直接查看唯一模块化单体服务网址
//   以及可直接逐项填入 GitHub Settings -> Secrets / Variables 的精简键值对清单。
// ==============================================================================

output "monolith_service_url" {
  description = "MyBatis 路线模块化单体后端（sp-app-flsp-mybatis）在 GCP Cloud Run 的公开 HTTPS 访问地址（承载 /api/v1/** 与 /admin/**）。"
  value       = google_cloud_run_v2_service.monolith.uri
}

output "github_actions_secrets" {
  description = "请填入 GitHub Settings -> Secrets and variables -> Actions -> Secrets 的谷歌云配置项。"
  value = {
    GCP_PROJECT_ID                 = var.project_id
    GCP_WORKLOAD_IDENTITY_PROVIDER = google_iam_workload_identity_pool_provider.github.name
    GCP_SERVICE_ACCOUNT            = google_service_account.github_deploy.email
  }
}

output "github_actions_variables" {
  description = "请填入 GitHub Settings -> Secrets and variables -> Actions -> Variables 的谷歌云配置项（填完并设 DEPLOY_GCP_ENABLED=true 即可全自动发版）。"
  value = {
    DEPLOY_GCP_ENABLED       = "true"
    GCP_REGION               = var.region
    GCP_GAR_REPO             = google_artifact_registry_repository.services.repository_id
    GCP_CLOUD_RUN_SERVICE    = google_cloud_run_v2_service.monolith.name
    GCP_API_BASE_URL         = google_cloud_run_v2_service.monolith.uri
    GCP_GCS_BUCKET_RIVERPOD  = try(google_storage_bucket.frontend_origin["fl_app_client_riverpod"].name, "")
    GCP_CDN_URL_MAP_RIVERPOD = try(google_compute_url_map.frontend_cdn["fl_app_client_riverpod"].name, "")
    GCP_GCS_BUCKET_BLOC      = try(google_storage_bucket.frontend_origin["fl_app_client_bloc"].name, "")
    GCP_CDN_URL_MAP_BLOC     = try(google_compute_url_map.frontend_cdn["fl_app_client_bloc"].name, "")
    GCP_GCS_BUCKET_CUBIT     = try(google_storage_bucket.frontend_origin["fl_app_client_cubit"].name, "")
    GCP_CDN_URL_MAP_CUBIT    = try(google_compute_url_map.frontend_cdn["fl_app_client_cubit"].name, "")
  }
}

output "managed_data_endpoints" {
  description = "若开启了云托管 Cloud SQL / Memorystore，此处展示生成的私有内网地址（敏感密码请用 terraform output -raw 查看）。"
  value = {
    managed_postgres_enabled = var.enable_managed_postgres
    managed_postgres_ip      = var.enable_managed_postgres ? google_sql_database_instance.postgres[0].private_ip_address : "disabled"
    managed_redis_enabled    = var.enable_managed_redis
    managed_redis_host       = var.enable_managed_redis ? google_redis_instance.redis[0].host : "disabled"
  }
}
