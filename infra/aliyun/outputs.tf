// ==============================================================================
// 【文件定位】阿里云基建结果与 GitHub Actions 配置速查输出（infra/aliyun/outputs.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 与 `.github/workflows/uat.yaml` Stage 2B / 2D 的自动化对接桥梁。
// - 【作用与原理】
//   执行完 `terraform apply` 后，运行 `terraform output` 即可直接查看唯一模块化单体函数的公开 HTTP 入口
//   以及可直接逐项填入 GitHub Repository Variables 的精简配置清单。
// ==============================================================================

output "monolith_http_trigger_url" {
  description = "JPA 路线模块化单体后端（sp-app-flsp-jpa）在阿里云 FC 3.0 的公开 HTTP 触发器访问地址。"
  value       = alicloud_fcv3_trigger.monolith_http.http_trigger[0].url_internet
}

output "github_actions_variables" {
  description = "请填入 GitHub Settings -> Secrets and variables -> Actions -> Variables 的阿里云配置项（配合 Secrets 中的 AK/SK/ACR 凭据并设 DEPLOY_ALIYUN_ENABLED=true 即可全自动发版）。"
  value = {
    DEPLOY_ALIYUN_ENABLED   = "true"
    ALI_REGION              = var.region
    ALI_ACR_REGISTRY        = "registry.${var.region}.aliyuncs.com"
    ALI_ACR_VPC_REGISTRY    = "registry-vpc.${var.region}.aliyuncs.com"
    ALI_ACR_NAMESPACE       = alicloud_cr_namespace.services.name
    ALI_OSS_ENDPOINT        = "oss-${var.region}.aliyuncs.com"
    ALI_FC_FUNCTION_APP     = alicloud_fcv3_function.monolith.function_name
    ALI_API_BASE_URL        = alicloud_fcv3_trigger.monolith_http.http_trigger[0].url_internet
    ALI_OSS_BUCKET_RIVERPOD = try(alicloud_oss_bucket.frontend_origin["fl_app_client_riverpod"].bucket, "")
    ALI_CDN_DOMAIN_RIVERPOD = try("https://${alicloud_cdn_domain_new.frontend_cdn["fl_app_client_riverpod"].domain_name}/", "")
    ALI_OSS_BUCKET_BLOC     = try(alicloud_oss_bucket.frontend_origin["fl_app_client_bloc"].bucket, "")
    ALI_CDN_DOMAIN_BLOC     = try("https://${alicloud_cdn_domain_new.frontend_cdn["fl_app_client_bloc"].domain_name}/", "")
    ALI_OSS_BUCKET_CUBIT    = try(alicloud_oss_bucket.frontend_origin["fl_app_client_cubit"].bucket, "")
    ALI_CDN_DOMAIN_CUBIT    = try("https://${alicloud_cdn_domain_new.frontend_cdn["fl_app_client_cubit"].domain_name}/", "")
  }
}

output "managed_data_endpoints" {
  description = "若开启了云托管 RDS PostgreSQL / Redis，此处展示生成的私有内网地址。"
  value = {
    managed_postgres_enabled = var.enable_managed_postgres
    managed_postgres_host    = var.enable_managed_postgres ? alicloud_db_instance.postgres[0].connection_string : "disabled"
    managed_redis_enabled    = var.enable_managed_redis
    managed_redis_host       = var.enable_managed_redis ? alicloud_kvstore_instance.redis[0].connection_domain : "disabled"
  }
}
