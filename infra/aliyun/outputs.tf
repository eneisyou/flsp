// ==============================================================================
// 【文件定位】阿里云基建结果与 GitHub Actions 配置速查输出（infra/aliyun/outputs.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 与 `.github/workflows/uat.yaml`（`deploy-backend-aliyun`
//   与 `deploy-frontend-aliyun`）的配置交接输出清单。
// - 【作用与原理】
//   在 `infra/aliyun/` 执行完 `terraform apply` 后，运行 `terraform output` 即可直接查看：
//   1. `monolith_http_trigger_url`：唯一模块化单体函数（`sp-app-flsp-jpa`）的公开 HTTP 触发器地址；
//   2. `github_actions_variables`：可直接逐项填入 GitHub Settings -> Actions -> Variables 的 14 项非敏感配置
//      （配合手动填入 Secrets 的 `ALI_ACCESS_KEY_ID`、`ALI_ACCESS_KEY_SECRET`、`ALI_ACR_USERNAME`、`ALI_ACR_PASSWORD` 即可全自动发版）；
//   3. `managed_data_endpoints`：托管 RDS PostgreSQL 与 Redis 实例的启用状态和私有内网连接域名。
// - 【调用链路】
//   * 数据源：`infra/aliyun/{network_and_data,services,frontend_cdn}.tf` 创建的云资源属性；
//   * 消费方：仓库管理员将输出填入 GitHub Variables，供 `.github/workflows/uat.yaml` 自动读取。
// ==============================================================================

// 输出 JPA 路线模块化单体后端（`sp-app-flsp-jpa`）在阿里云 FC 3.0 的公开 HTTP 触发器根地址。
output "monolith_http_trigger_url" {
  description = "JPA 路线模块化单体后端（sp-app-flsp-jpa）在阿里云 FC 3.0 的公开 HTTP 触发器访问地址。"
  value       = alicloud_fcv3_trigger.monolith_http.http_trigger[0].url_internet
}

// 输出需填入 GitHub Actions Variables 的 14 项阿里云非敏感配置（未启用的前端桶或 CDN 自动以 `try(..., "")` 输出空串）。
output "github_actions_variables" {
  description = "请填入 GitHub Settings -> Secrets and variables -> Actions -> Variables 的阿里云配置项（配合 Secrets 中的 AK/SK/ACR 凭据并设 DEPLOY_ALIYUN_ENABLED=true 即可全自动发版）。"
  value = {
    // 阿里云自动发布总开关（`.github/workflows/uat.yaml` 仅在为 `"true"` 时自动执行阿里云后端与前端发布）。
    DEPLOY_ALIYUN_ENABLED = "true"
    // 目标阿里云地域（如 `cn-hangzhou`）。
    ALI_REGION = var.region
    // 公网 ACR 推送域名，供 GitHub Actions Runner 执行 `docker push` 上传镜像。
    ALI_ACR_REGISTRY = "registry.${var.region}.aliyuncs.com"
    // 同地域内网 VPC ACR 拉取域名，供 FC 3.0 拉取镜像走内网通道免公网流量费。
    ALI_ACR_VPC_REGISTRY = "registry-vpc.${var.region}.aliyuncs.com"
    // ACR 镜像命名空间（默认 `eneisyou`）。
    ALI_ACR_NAMESPACE = alicloud_cr_namespace.services.name
    // OSS 公网接入点，供 `uat.yaml` 中的 `ossutil v2` 同步 Flutter Web 静态文件。
    ALI_OSS_ENDPOINT = "oss-${var.region}.aliyuncs.com"
    // FC 3.0 模块化单体函数名（默认 `sp-app-flsp-jpa`）。
    ALI_FC_FUNCTION_APP = alicloud_fcv3_function.monolith.function_name
    // 注入 Flutter Web 生产构建 `--dart-define=API_BASE_URL` 以及用于 UAT-0 探活的后端入口地址。
    ALI_API_BASE_URL = alicloud_fcv3_trigger.monolith_http.http_trigger[0].url_internet
    // Riverpod / Bloc / Cubit 三套前端各自的 OSS 源站桶名与带结尾 `/` 的 CDN 目录刷新前缀（供 `RefreshObjectCaches` 使用）。
    ALI_OSS_BUCKET_RIVERPOD = try(alicloud_oss_bucket.frontend_origin["fl_app_client_riverpod"].bucket, "")
    ALI_CDN_DOMAIN_RIVERPOD = try("https://${alicloud_cdn_domain_new.frontend_cdn["fl_app_client_riverpod"].domain_name}/", "")
    ALI_OSS_BUCKET_BLOC     = try(alicloud_oss_bucket.frontend_origin["fl_app_client_bloc"].bucket, "")
    ALI_CDN_DOMAIN_BLOC     = try("https://${alicloud_cdn_domain_new.frontend_cdn["fl_app_client_bloc"].domain_name}/", "")
    ALI_OSS_BUCKET_CUBIT    = try(alicloud_oss_bucket.frontend_origin["fl_app_client_cubit"].bucket, "")
    ALI_CDN_DOMAIN_CUBIT    = try("https://${alicloud_cdn_domain_new.frontend_cdn["fl_app_client_cubit"].domain_name}/", "")
  }
}

// 输出托管 RDS PostgreSQL 与 Redis 实例的启用状态及内网连接域名（密码不通过本输出直接暴露）。
output "managed_data_endpoints" {
  description = "若开启了云托管 RDS PostgreSQL / Redis，此处展示生成的私有内网地址。"
  value = {
    managed_postgres_enabled = var.enable_managed_postgres
    managed_postgres_host    = var.enable_managed_postgres ? alicloud_db_instance.postgres[0].connection_string : "disabled"
    managed_redis_enabled    = var.enable_managed_redis
    managed_redis_host       = var.enable_managed_redis ? alicloud_kvstore_instance.redis[0].connection_domain : "disabled"
  }
}
