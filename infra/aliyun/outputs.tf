// ==============================================================================
// 【文件定位】阿里云基建结果与 GitHub Actions 配置速查输出（infra/aliyun/outputs.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 与 `.github/workflows/cd.yaml` Stage 5B / 5D 的自动化对接桥梁。
// - 【作用与原理】
//   执行完 `terraform apply` 后，运行 `terraform output` 即可直接在终端拿到所有 FC 3.0 HTTP 入口地址、
//   以及可直接逐项填入 GitHub Repository Variables 的全套配置清单（含 `ALI_FC_FUNCTION_*`、`ALI_OSS_BUCKET_*` 等）。
// ==============================================================================

output "fc3_http_trigger_urls" {
  description = "全部已部署阿里云 FC 3.0 函数的公开 HTTP 触发器访问地址（按模块名索引）。"
  value = merge(
    { for k, v in alicloud_fcv3_trigger.core_http_triggers : k => v.http_trigger[0].url_internet },
    { for k, v in alicloud_fcv3_trigger.edge_http_triggers : k => v.http_trigger[0].url_internet },
  )
}

output "github_actions_variables" {
  description = "请填入 GitHub Settings -> Secrets and variables -> Actions -> Variables 的阿里云配置项（配合 Secrets 中的 AK/SK/ACR 凭据并设 DEPLOY_ALIYUN_ENABLED=true 即可全自动发版）。"
  value = {
    DEPLOY_ALIYUN_ENABLED           = "true"
    ALI_REGION                      = var.region
    ALI_ACR_REGISTRY                = "registry.${var.region}.aliyuncs.com"
    ALI_ACR_VPC_REGISTRY            = "registry-vpc.${var.region}.aliyuncs.com"
    ALI_ACR_NAMESPACE               = alicloud_cr_namespace.services.name
    ALI_OSS_ENDPOINT                = "oss-${var.region}.aliyuncs.com"
    ALI_FC_FUNCTION_RESUME_JPA      = try(alicloud_fcv3_function.core_functions["sp_svc_resume_jpa"].function_name, "")
    ALI_FC_FUNCTION_RESUME_MYBATIS  = try(alicloud_fcv3_function.core_functions["sp_svc_resume_mybatis"].function_name, "")
    ALI_FC_FUNCTION_VISITOR_JPA     = try(alicloud_fcv3_function.core_functions["sp_svc_visitor_jpa"].function_name, "")
    ALI_FC_FUNCTION_VISITOR_MYBATIS = try(alicloud_fcv3_function.core_functions["sp_svc_visitor_mybatis"].function_name, "")
    ALI_FC_FUNCTION_TWIN_R4J        = try(alicloud_fcv3_function.edge_functions["sp_svc_twin_r4j"].function_name, "")
    ALI_FC_FUNCTION_TWIN_VT         = try(alicloud_fcv3_function.edge_functions["sp_svc_twin_vt"].function_name, "")
    ALI_FC_FUNCTION_ADMIN_VENDOR    = try(alicloud_fcv3_function.edge_functions["sp_svc_admin_vendor"].function_name, "")
    ALI_FC_FUNCTION_ADMIN_VANILLA   = try(alicloud_fcv3_function.edge_functions["sp_svc_admin_vanilla"].function_name, "")
    ALI_RESUME_API_URL              = try(alicloud_fcv3_trigger.core_http_triggers["sp_svc_resume_jpa"].http_trigger[0].url_internet, "")
    ALI_VISITOR_API_URL             = try(alicloud_fcv3_trigger.core_http_triggers["sp_svc_visitor_jpa"].http_trigger[0].url_internet, "")
    ALI_TWIN_API_URL                = try(alicloud_fcv3_trigger.edge_http_triggers["sp_svc_twin_r4j"].http_trigger[0].url_internet, "")
    ALI_OSS_BUCKET_RIVERPOD         = try(alicloud_oss_bucket.frontend_origin["fl_app_client_riverpod"].bucket, "")
    ALI_CDN_DOMAIN_RIVERPOD         = try("https://${alicloud_cdn_domain_new.frontend_cdn["fl_app_client_riverpod"].domain_name}/", "")
    ALI_OSS_BUCKET_BLOC             = try(alicloud_oss_bucket.frontend_origin["fl_app_client_bloc"].bucket, "")
    ALI_CDN_DOMAIN_BLOC             = try("https://${alicloud_cdn_domain_new.frontend_cdn["fl_app_client_bloc"].domain_name}/", "")
    ALI_OSS_BUCKET_CUBIT            = try(alicloud_oss_bucket.frontend_origin["fl_app_client_cubit"].bucket, "")
    ALI_CDN_DOMAIN_CUBIT            = try("https://${alicloud_cdn_domain_new.frontend_cdn["fl_app_client_cubit"].domain_name}/", "")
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
