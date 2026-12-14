// ==============================================================================
// 【文件定位】谷歌云 API 启用、GitHub OIDC 免密钥身份与最小权限 IAM（infra/gcp/apis_and_iam.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 谷歌云 API 开关、安全身份认证与最小权限授权底座。
// - 【作用与原理】
//   1. 按基础列表 + 可选功能开关自动启用全部必需的 GCP 服务 API，避免手工在控制台逐个点击启用；
//   2. 创建 `event_push_token` 随机口令与 4 个 Secret Manager 密钥壳子（仅建壳子与授权，实际密钥值
//      建议通过 `gcloud secrets versions add` 写入，避免敏感明文硬编码进代码仓库）；
//   3. 创建 GitHub Actions OIDC 身份联合池（Workload Identity Federation）：
//      让 `.github/workflows/uat.yaml` 使用 GitHub 动态签发的短期 OIDC JWT 换取 GCP 临时令牌，
//      无需生成或存放任何静态 JSON 服务账号私钥，并通过 `attribute_condition` 强制限定仅放行本仓库；
//   4. 按最小权限原则将「发布部署账号 `github_deploy`」与「容器运行账号 `cloud_run_runtime`」物理拆离：
//      部署账号只管推送/清理镜像、更新 Cloud Run 与同步前端，运行账号只管发布 Pub/Sub 事件和读取 Secret。
// - 【调用链路】
//   * 变量输入：`infra/gcp/variables.tf`（`project_id`、`resource_prefix`、`env`、`github_repository`、`event_push_token` 等）；
//   * 内部下游：`infra/gcp/services.tf`、`infra/gcp/messaging.tf`、`infra/gcp/network_and_data.tf`、`infra/gcp/frontend_cdn.tf`；
//   * 对外输出：`infra/gcp/outputs.tf` 导出 `GCP_WORKLOAD_IDENTITY_PROVIDER` 与 `GCP_SERVICE_ACCOUNT` 供 `.github/workflows/uat.yaml` 使用。
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、按需启用谷歌云服务 API（避免其他资源创建时报 `API not enabled`）
// ------------------------------------------------------------------------------

locals {
  // 无论是否开启可选云库或 CDN，谷歌云基础 Serverless 架构始终必需的核心 API 清单。
  base_gcp_apis = [
    // Google Artifact Registry：存放同步过来的 `sp-app-flsp-mybatis` Docker 镜像。
    "artifactregistry.googleapis.com",
    // Cloud Resource Manager：供 Terraform 查询和绑定项目级 IAM 权限策略。
    "cloudresourcemanager.googleapis.com",
    // IAM：创建服务账号、Workload Identity Pool 与 Provider。
    "iam.googleapis.com",
    // IAM Credentials：支持 OIDC 联合身份模拟服务账号签发短期 OAuth2 访问令牌。
    "iamcredentials.googleapis.com",
    // Cloud Pub/Sub：创建 `visitor-invite-created` 主题与 HTTP Push 订阅。
    "pubsub.googleapis.com",
    // Cloud Run v2：编排与滚动更新 `sp-app-flsp-mybatis` 无状态模块化单体容器。
    "run.googleapis.com",
    // Secret Manager：预建数据库、Redis、管理后台与事件推送令牌的密钥托管壳子。
    "secretmanager.googleapis.com",
    // Cloud Storage（GCS）：创建 3 套 Flutter Web 前端静态源站桶。
    "storage.googleapis.com",
    // Security Token Service（STS）：完成 GitHub OIDC JWT 到 GCP 联合令牌的交换。
    "sts.googleapis.com",
  ]

  // 根据三个可选成本开关动态追加对应的云 API，未开启的昂贵服务连 API 都不启用。
  optional_gcp_apis = concat(
    // 开启托管 Cloud SQL 时额外启用 SQL 管理、私有服务连接（PSA）与 Compute VPC 网络 API。
    var.enable_managed_postgres ? ["sqladmin.googleapis.com", "servicenetworking.googleapis.com", "compute.googleapis.com"] : [],
    // 开启托管 Memorystore Redis 时额外启用 Redis、私有服务连接（PSA）与 Compute VPC 网络 API。
    var.enable_managed_redis ? ["redis.googleapis.com", "servicenetworking.googleapis.com", "compute.googleapis.com"] : [],
    // 开启 Cloud CDN 后端桶与 URL Map 时启用 Compute Engine API。
    var.enable_gcp_cloud_cdn ? ["compute.googleapis.com"] : [],
  )

  // 合并基础与可选 API 并通过 `toset(...)` 去重（防止多开关同时开启时重复启用 `compute.googleapis.com`）。
  required_gcp_apis = toset(concat(local.base_gcp_apis, local.optional_gcp_apis))
}

// 批量启用上述全部去重后的 GCP API；`disable_on_destroy = false` 防止执行 `terraform destroy` 时误关共享项目 API。
resource "google_project_service" "enabled_apis" {
  for_each = local.required_gcp_apis

  project            = var.project_id
  service            = each.value
  disable_on_destroy = false
}

// ------------------------------------------------------------------------------
// 【分区】二、Pub/Sub HTTP Push 入站校验随机口令与 Secret Manager 密钥壳子
// ------------------------------------------------------------------------------

// 生成 32 位纯字母数字高强度随机令牌（关闭特殊字符以避免拼入 `?token=...` URL 查询串时出现转义歧义）。
resource "random_password" "event_push_token" {
  length  = 32
  special = false
}

locals {
  // 若用户在 `terraform.tfvars` 中显式提供了 `var.event_push_token` 则优先采用，否则自动使用上方随机口令。
  // 被 `infra/gcp/services.tf`（注入容器 `EVENT_PUSH_TOKEN`）与 `infra/gcp/messaging.tf`（拼入 Push Endpoint）共用。
  effective_event_push_token = var.event_push_token != "" ? var.event_push_token : random_password.event_push_token.result
}

// 在 GCP Secret Manager 中预先创建 4 个敏感密钥元数据壳子（采用 GCP 自动多区复制；实际密钥值通过 CLI 单独写入版本）。
resource "google_secret_manager_secret" "app_secrets" {
  for_each = toset([
    "${var.resource_prefix}-${var.env}-db-password",
    "${var.resource_prefix}-${var.env}-redis-password",
    "${var.resource_prefix}-${var.env}-admin-password",
    "${var.resource_prefix}-${var.env}-event-push-token",
  ])

  secret_id = each.value

  // 开启自动托管复制策略，由谷歌云自动负责密钥跨区域高可用加密存储。
  replication {
    auto {}
  }

  // 显式等待 `secretmanager.googleapis.com` API 启用完成后再创建密钥壳子。
  depends_on = [google_project_service.enabled_apis]
}

// ------------------------------------------------------------------------------
// 【分区】三、GitHub Actions 免静态密钥 OIDC（Workload Identity Federation）
// ------------------------------------------------------------------------------

// 创建专供 GitHub Actions 外部工作负载换取身份的 Workload Identity Pool。
resource "google_iam_workload_identity_pool" "github" {
  workload_identity_pool_id = "${var.resource_prefix}-${var.env}-gh-pool"
  display_name              = "GitHub Actions OIDC Pool (${var.env})"
  description               = "用于 GitHub Actions 免静态私钥安全认证到谷歌云。"

  depends_on = [google_project_service.enabled_apis]
}

// 在上述池内注册 GitHub OIDC 提供商，校验由 `https://token.actions.githubusercontent.com` 签发的动态 JWT。
resource "google_iam_workload_identity_pool_provider" "github" {
  workload_identity_pool_id          = google_iam_workload_identity_pool.github.workload_identity_pool_id
  workload_identity_pool_provider_id = "github-oidc"
  display_name                       = "GitHub OIDC Provider"
  description                        = "校验 GitHub Actions 签发的 OIDC JWT，仅放行指定仓库。"

  // 将 GitHub JWT 声明字段映射到 GCP IAM 主体与属性，供下方白名单条件和绑定成员表达式引用。
  attribute_mapping = {
    "google.subject"       = "assertion.sub"
    "attribute.actor"      = "assertion.actor"
    "attribute.repository" = "assertion.repository"
    "attribute.ref"        = "assertion.ref"
  }

  // 【避坑提醒】必须强制校验 `assertion.repository == var.github_repository` 白名单，
  // 否则任意第三方 GitHub 仓库的 Actions 作业都可以尝试向该池发起 OIDC 令牌交换。
  attribute_condition = "assertion.repository == '${var.github_repository}'"

  oidc {
    // GitHub Actions 官方 OIDC 签发者地址（与 `.github/workflows/uat.yaml` 的 `id-token: write` 配合生效）。
    issuer_uri = "https://token.actions.githubusercontent.com"
  }
}

// ------------------------------------------------------------------------------
// 【分区】四、部署身份（CI/CD SA）与业务运行身份（Runtime SA）职责分离
// ------------------------------------------------------------------------------

// 创建仅供 `.github/workflows/uat.yaml` 模拟使用的部署服务账号（不用于运行业务容器）。
resource "google_service_account" "github_deploy" {
  account_id   = "${var.resource_prefix}-${var.env}-deployer"
  display_name = "GitHub CD Deployer (${var.env})"
  description  = "仅供 .github/workflows/uat.yaml 推送/清理 GAR 镜像、滚动更新 Cloud Run、同步 GCS 源站并刷新 Cloud CDN。"

  depends_on = [google_project_service.enabled_apis]
}

// 授权只有来自指定 GitHub 仓库的 OIDC 令牌才可以模拟 `github_deploy` 服务账号。
resource "google_service_account_iam_member" "github_wif_binding" {
  service_account_id = google_service_account.github_deploy.name
  role               = "roles/iam.workloadIdentityUser"
  member             = "principalSet://iam.googleapis.com/${google_iam_workload_identity_pool.github.name}/attribute.repository/${var.github_repository}"
}

locals {
  // 为部署账号按最小权限拼装项目级 IAM 角色列表（删除 GAR 坏镜像所需的 `repoAdmin` 在 `services.tf` 中仅收敛到单个 GAR 仓授予）。
  deployer_roles = toset(concat(
    [
      // 允许向 GAR 推送镜像（与 `services.tf` 中的单仓 `repoAdmin` 协同工作）。
      "roles/artifactregistry.writer",
      // 允许执行 `gcloud run services update` / `update-traffic` / `revisions delete` 滚动更新与自动回退。
      "roles/run.developer",
      // 允许在更新 Cloud Run 时将容器挂载到业务运行账号 `cloud_run_runtime`。
      "roles/iam.serviceAccountUser",
      // 允许 `.github/workflows/uat.yaml` 通过 `gcloud storage rsync/cp` 同步 3 套 Flutter Web 前端文件到 GCS 桶。
      "roles/storage.objectAdmin",
    ],
    // 仅当开启 Cloud CDN 时才追加负载均衡管理权限，供 `uat.yaml` 执行 `invalidate-cdn-cache`。
    var.enable_gcp_cloud_cdn ? ["roles/compute.loadBalancerAdmin"] : [],
  ))
}

// 将上述每个角色逐一绑定到部署服务账号（使用 `iam_member` 增量绑定而非 `iam_binding`，避免覆盖项目已有其他成员权限）。
resource "google_project_iam_member" "deployer_permissions" {
  for_each = local.deployer_roles

  project = var.project_id
  role    = each.value
  member  = "serviceAccount:${google_service_account.github_deploy.email}"
}

// 创建供 Cloud Run 业务容器 `sp-app-flsp-mybatis` 运行时使用的独立最小权限服务账号（无法改基础设施或推镜像）。
resource "google_service_account" "cloud_run_runtime" {
  account_id   = "${var.resource_prefix}-${var.env}-runtime"
  display_name = "Cloud Run Services Runtime (${var.env})"
  description  = "MyBatis 路线模块化单体 sp-app-flsp-mybatis 在 Cloud Run 运行时使用的最小权限身份，仅授予 Pub/Sub 发布与 Secret 读取权限。"

  depends_on = [google_project_service.enabled_apis]
}

// 【调用链路】`sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/messaging/GcpPubSubRestEventPublisher.java`
// 在 Cloud Run 内访问 Metadata Server 换取 OAuth2 Token，以本 Runtime SA 身份向 GCP Pub/Sub 发布 CloudEvents 邀约事件。
resource "google_project_iam_member" "runtime_pubsub_publisher" {
  project = var.project_id
  role    = "roles/pubsub.publisher"
  member  = "serviceAccount:${google_service_account.cloud_run_runtime.email}"
}

// 授予运行账号只读 Secret Manager 密钥版本的权限，便于后续把明文环境变量进一步升级为 Secret 引用挂载。
resource "google_project_iam_member" "runtime_secret_accessor" {
  project = var.project_id
  role    = "roles/secretmanager.secretAccessor"
  member  = "serviceAccount:${google_service_account.cloud_run_runtime.email}"
}
