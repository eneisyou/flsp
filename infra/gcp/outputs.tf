// ==============================================================================
// 【文件定位】谷歌云基建结果与 GitHub Actions 配置速查输出（infra/gcp/outputs.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 与 `.github/workflows/cd.yaml` 的自动化对接桥梁。
// - 【作用与原理】
//   执行完 `terraform apply` 后，再运行 `terraform output` 即可直接在终端看到全部建好的服务网址、
//   以及可直接逐项填入 GitHub 仓库 Settings -> Secrets / Variables 的完整键值对清单，
//   彻底告别去十几个 GCP 控制台页面翻找 ID 的繁琐操作！
// ==============================================================================

output "cloud_run_service_urls" {
  description = "全部已部署 Cloud Run 微服务的公开 HTTPS 访问地址（按模块名索引）。"
  value = merge(
    { for k, v in google_cloud_run_v2_service.core_services : k => v.uri },
    { for k, v in google_cloud_run_v2_service.edge_services : k => v.uri },
  )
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
    GCP_ENABLED_SERVICES     = join(",", var.enabled_services)
    GCP_RESUME_API_URL       = try(google_cloud_run_v2_service.core_services["sp_svc_resume_jpa"].uri, "")
    GCP_VISITOR_API_URL      = try(google_cloud_run_v2_service.core_services["sp_svc_visitor_jpa"].uri, "")
    GCP_TWIN_API_URL         = try(google_cloud_run_v2_service.edge_services["sp_svc_twin_r4j"].uri, "")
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
