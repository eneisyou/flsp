// ==============================================================================
// 【文件定位】谷歌云 API 启用、GitHub OIDC 免密钥身份与最小权限 IAM（infra/gcp/apis_and_iam.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 身份认证与安全权限底座。
// - 【作用与原理】
//   1. 自动启用本项目需要用到的 GCP API（Artifact Registry、Cloud Run、Pub/Sub、Storage、Secret Manager 等），
//      免去在控制台一个个点“启用 API”的繁琐步骤；
//   2. 创建 **GitHub Actions OIDC（Workload Identity Federation）**：
//      让 `.github/workflows/cd.yaml` 凭 GitHub 签发的短期动态 JWT 换取 GCP 临时令牌，
//      **彻底告别容易泄漏的 JSON 静态私钥文件**，并严格限定只有本仓库（`var.github_repository`）能通过校验；
//   3. 严格贯彻「最小权限原则」：把 **部署身份（CI/CD SA）** 与 **业务运行身份（Cloud Run Runtime SA）**
//      拆成两个独立 Service Account，部署账号不读业务数据，运行账号不能改基础设施；
//   4. 为敏感密钥创建 Secret Manager 壳子（仅建壳子与授权，实际密钥值建议通过 `gcloud secrets versions add` 写入）。
// - 【调用链路】本文件输出的 `workload_identity_provider` 与 `deploy_sa` 邮箱会通过 `outputs.tf` 直接打印，
//   供你复制到 GitHub Secrets 的 `GCP_WORKLOAD_IDENTITY_PROVIDER` 与 `GCP_SERVICE_ACCOUNT`。
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、按需启用谷歌云服务 API
// ------------------------------------------------------------------------------

locals {
  base_gcp_apis = [
    "artifactregistry.googleapis.com",
    "cloudresourcemanager.googleapis.com",
    "iam.googleapis.com",
    "iamcredentials.googleapis.com",
    "pubsub.googleapis.com",
    "run.googleapis.com",
    "secretmanager.googleapis.com",
    "storage.googleapis.com",
    "sts.googleapis.com",
  ]

  optional_gcp_apis = concat(
    var.enable_managed_postgres ? ["sqladmin.googleapis.com", "servicenetworking.googleapis.com", "compute.googleapis.com"] : [],
    var.enable_managed_redis ? ["redis.googleapis.com", "servicenetworking.googleapis.com", "compute.googleapis.com"] : [],
    var.enable_gcp_cloud_cdn ? ["compute.googleapis.com"] : [],
  )

  required_gcp_apis = toset(concat(local.base_gcp_apis, local.optional_gcp_apis))
}

resource "google_project_service" "enabled_apis" {
  for_each = local.required_gcp_apis

  project            = var.project_id
  service            = each.value
  disable_on_destroy = false
}

// ------------------------------------------------------------------------------
// 【分区】二、共享事件校验随机口令与 Secret Manager 壳子
// ------------------------------------------------------------------------------

resource "random_password" "event_push_token" {
  length  = 32
  special = false
}

locals {
  effective_event_push_token = var.event_push_token != "" ? var.event_push_token : random_password.event_push_token.result
}

// 【作用与原理】在 GCP Secret Manager 中预建敏感密钥壳子（实际密钥版本建议通过 gcloud CLI 安全写入，不入 Git）
resource "google_secret_manager_secret" "app_secrets" {
  for_each = toset([
    "${var.resource_prefix}-${var.env}-db-password",
    "${var.resource_prefix}-${var.env}-redis-password",
    "${var.resource_prefix}-${var.env}-admin-password",
    "${var.resource_prefix}-${var.env}-event-push-token",
  ])

  secret_id = each.value

  replication {
    auto {}
  }

  depends_on = [google_project_service.enabled_apis]
}

// ------------------------------------------------------------------------------
// 【分区】三、GitHub Actions 无静态密钥 OIDC（Workload Identity Federation）
// ------------------------------------------------------------------------------

resource "google_iam_workload_identity_pool" "github" {
  workload_identity_pool_id = "${var.resource_prefix}-${var.env}-gh-pool"
  display_name              = "GitHub Actions OIDC Pool (${var.env})"
  description               = "用于 GitHub Actions 免静态私钥安全认证到谷歌云。"

  depends_on = [google_project_service.enabled_apis]
}

resource "google_iam_workload_identity_pool_provider" "github" {
  workload_identity_pool_id          = google_iam_workload_identity_pool.github.workload_identity_pool_id
  workload_identity_pool_provider_id = "github-oidc"
  display_name                       = "GitHub OIDC Provider"
  description                        = "校验 GitHub Actions 签发的 OIDC JWT，仅放行指定仓库。"

  attribute_mapping = {
    "google.subject"       = "assertion.sub"
    "attribute.actor"      = "assertion.actor"
    "attribute.repository" = "assertion.repository"
    "attribute.ref"        = "assertion.ref"
  }

  // 【避坑提醒】必须加上仓库白名单条件！否则任何人的 GitHub Actions 都能尝试向你的身份池发起认证。
  attribute_condition = "assertion.repository == '${var.github_repository}'"

  oidc {
    issuer_uri = "https://token.actions.githubusercontent.com"
  }
}

// ------------------------------------------------------------------------------
// 【分区】四、部署身份（CI/CD SA）与业务运行身份（Runtime SA）职责分离
// ------------------------------------------------------------------------------

resource "google_service_account" "github_deploy" {
  account_id   = "${var.resource_prefix}-${var.env}-deployer"
  display_name = "GitHub CD Deployer (${var.env})"
  description  = "仅供 .github/workflows/uat.yaml 推送/清理 GAR 镜像、滚动更新 Cloud Run、同步 GCS 源站并刷新 Cloud CDN。"

  depends_on = [google_project_service.enabled_apis]
}

resource "google_service_account_iam_member" "github_wif_binding" {
  service_account_id = google_service_account.github_deploy.name
  role               = "roles/iam.workloadIdentityUser"
  member             = "principalSet://iam.googleapis.com/${google_iam_workload_identity_pool.github.name}/attribute.repository/${var.github_repository}"
}

locals {
  deployer_roles = toset(concat(
    [
      "roles/artifactregistry.writer",
      "roles/run.developer",
      "roles/iam.serviceAccountUser",
      "roles/storage.objectAdmin",
    ],
    var.enable_gcp_cloud_cdn ? ["roles/compute.loadBalancerAdmin"] : [],
  ))
}

resource "google_project_iam_member" "deployer_permissions" {
  for_each = local.deployer_roles

  project = var.project_id
  role    = each.value
  member  = "serviceAccount:${google_service_account.github_deploy.email}"
}

resource "google_service_account" "cloud_run_runtime" {
  account_id   = "${var.resource_prefix}-${var.env}-runtime"
  display_name = "Cloud Run Services Runtime (${var.env})"
  description  = "MyBatis 路线模块化单体 sp-app-flsp-mybatis 在 Cloud Run 运行时使用的最小权限身份，仅授予 Pub/Sub 发布与 Secret 读取权限。"

  depends_on = [google_project_service.enabled_apis]
}

// 【调用链路】`GcpPubSubRestEventPublisher` 在 Cloud Run 内调用 Metadata Server 换取的 OAuth2 Token，
//   正是以本 Runtime SA 身份向 GCP Pub/Sub Topic 发布 CloudEvents 消息。
resource "google_project_iam_member" "runtime_pubsub_publisher" {
  project = var.project_id
  role    = "roles/pubsub.publisher"
  member  = "serviceAccount:${google_service_account.cloud_run_runtime.email}"
}

resource "google_project_iam_member" "runtime_secret_accessor" {
  project = var.project_id
  role    = "roles/secretmanager.secretAccessor"
  member  = "serviceAccount:${google_service_account.cloud_run_runtime.email}"
}
