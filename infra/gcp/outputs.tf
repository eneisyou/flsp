// ==============================================================================
// 【文件定位】谷歌云基建结果与 GitHub Actions 配置速查输出（infra/gcp/outputs.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 与 `.github/workflows/uat.yaml` 的配置交接输出清单。
// - 【作用与原理】
//   在 `infra/gcp/` 执行完 `terraform apply` 后，运行 `terraform output` 即可一次性打印：
//   1. `monolith_service_url`：唯一模块化单体（`sp-app-flsp-mybatis`）的 Cloud Run 公开 HTTPS 入口；
//   2. `github_actions_secrets`：直接对应 GitHub Settings -> Actions -> Secrets 的 3 个 GCP OIDC 凭据项；
//   3. `github_actions_variables`：直接对应 GitHub Settings -> Actions -> Variables 的全部 GCP 发布变量
//      （含总开关 `DEPLOY_GCP_ENABLED`、GAR 仓库名、Cloud Run 服务名、API 地址与 3 套前端桶/URL Map 名称）；
//   4. `managed_data_endpoints`：托管 Cloud SQL 与 Memorystore Redis 启用状态及其私有内网地址。
// - 【调用链路】
//   * 数据源：`infra/gcp/{apis_and_iam,network_and_data,services,frontend_cdn}.tf` 创建的云资源属性；
//   * 消费方：仓库管理员复制输出值至 GitHub Secrets/Variables，供 `.github/workflows/uat.yaml` 的
//     `plan-and-verify-ghcr`、`deploy-backend-gcp` 与 `deploy-frontend-gcp` 三个作业读取。
// ==============================================================================

// 输出 MyBatis 路线模块化单体后端在 GCP Cloud Run 上的公开 HTTPS 访问基址（同时承载 REST API 与 `/admin/**`）。
output "monolith_service_url" {
  description = "MyBatis 路线模块化单体后端（sp-app-flsp-mybatis）在 GCP Cloud Run 的公开 HTTPS 访问地址（承载 /api/v1/** 与 /admin/**）。"
  value       = google_cloud_run_v2_service.monolith.uri
}

// 输出需填入 GitHub Actions Secrets 的 3 项 OIDC 免密钥认证凭据（与 `uat.yaml` `deploy-backend-gcp` / `deploy-frontend-gcp` 键名逐一对应）。
output "github_actions_secrets" {
  description = "请填入 GitHub Settings -> Secrets and variables -> Actions -> Secrets 的谷歌云配置项。"
  value = {
    // 谷歌云项目 ID。
    GCP_PROJECT_ID = var.project_id
    // Workload Identity Pool Provider 完整资源名（供 `google-github-actions/auth@v2` 校验 GitHub JWT）。
    GCP_WORKLOAD_IDENTITY_PROVIDER = google_iam_workload_identity_pool_provider.github.name
    // 最小权限 CI/CD 部署服务账号邮箱。
    GCP_SERVICE_ACCOUNT = google_service_account.github_deploy.email
  }
}

// 输出需填入 GitHub Actions Variables 的 11 项非敏感发布参数（使用 `try(..., "")` 兼容关闭部分前端或关闭 Cloud CDN 的场景）。
output "github_actions_variables" {
  description = "请填入 GitHub Settings -> Secrets and variables -> Actions -> Variables 的谷歌云配置项（填完并设 DEPLOY_GCP_ENABLED=true 即可全自动发版）。"
  value = {
    // 谷歌云自动发布总开关（`uat.yaml` 仅在为 `"true"` 时自动执行 GCP 后端与前端发布）。
    DEPLOY_GCP_ENABLED = "true"
    // 目标 GCP 地域（如 `asia-northeast1`）。
    GCP_REGION = var.region
    // GAR 私有容器镜像仓库 ID（默认 `eneisyou-services`）。
    GCP_GAR_REPO = google_artifact_registry_repository.services.repository_id
    // Cloud Run 模块化单体服务名（默认 `sp-app-flsp-mybatis`）。
    GCP_CLOUD_RUN_SERVICE = google_cloud_run_v2_service.monolith.name
    // 注入 Flutter Web 生产构建 `--dart-define=API_BASE_URL` 以及用于 UAT-0 探活的后端入口地址。
    GCP_API_BASE_URL = google_cloud_run_v2_service.monolith.uri
    // Riverpod / Bloc / Cubit 三套前端各自的 GCS 源站桶名与可选 Cloud CDN URL Map 名（未开启 CDN 时输出空串 `""`）。
    GCP_GCS_BUCKET_RIVERPOD  = try(google_storage_bucket.frontend_origin["fl_app_client_riverpod"].name, "")
    GCP_CDN_URL_MAP_RIVERPOD = try(google_compute_url_map.frontend_cdn["fl_app_client_riverpod"].name, "")
    GCP_GCS_BUCKET_BLOC      = try(google_storage_bucket.frontend_origin["fl_app_client_bloc"].name, "")
    GCP_CDN_URL_MAP_BLOC     = try(google_compute_url_map.frontend_cdn["fl_app_client_bloc"].name, "")
    GCP_GCS_BUCKET_CUBIT     = try(google_storage_bucket.frontend_origin["fl_app_client_cubit"].name, "")
    GCP_CDN_URL_MAP_CUBIT    = try(google_compute_url_map.frontend_cdn["fl_app_client_cubit"].name, "")
  }
}

// 输出托管 Cloud SQL 与 Memorystore Redis 的启用状态与私有内网地址（本输出不包含密码；自动生成的密码保存在 Terraform State 中，不直接暴露在默认摘要里）。
output "managed_data_endpoints" {
  description = "若开启了云托管 Cloud SQL / Memorystore，此处展示生成的私有内网地址（敏感密码请用 terraform output -raw 查看）。"
  value = {
    managed_postgres_enabled = var.enable_managed_postgres
    managed_postgres_ip      = var.enable_managed_postgres ? google_sql_database_instance.postgres[0].private_ip_address : "disabled"
    managed_redis_enabled    = var.enable_managed_redis
    managed_redis_host       = var.enable_managed_redis ? google_redis_instance.redis[0].host : "disabled"
  }
}
