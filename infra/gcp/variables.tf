// ==============================================================================
// 【文件定位】谷歌云 Terraform 输入变量声明清单（infra/gcp/variables.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 外部化强类型参数声明层。
// - 【作用与原理】
//   将所有随 GCP 账号、地域、预算策略、域名或密钥而变动的参数统一抽象为 `variable` 声明；
//   实际取值由开发者在本地未入库的 `infra/gcp/terraform.tfvars`（参考 `infra/gcp/terraform.tfvars.example`）
//   或 `TF_VAR_<变量名>` 环境变量中提供，从而实现同一套 `.tf` 代码零修改复用到多套环境。
// - 【成本控制总览】
//   所有可能产生固定按小时/按月费用的云资源均默认关闭（`false`）：
//   * `enable_managed_postgres = false`（关闭时可通过 `external_postgres_*` 接入外部免费库如 Neon/Supabase）；
//   * `enable_managed_redis = false`（关闭时可通过 `external_redis_*` 接入外部 Upstash，或留空自动降级内存缓存与关闭 Redis Session）；
//   * `enable_gcp_cloud_cdn = false`（开启时会创建 Cloud CDN 后端桶与 URL Map，后续挂外部负载均衡器会产生固定小时费）。
// - 【下游读取方】
//   本文件声明的变量被同目录 `versions.tf`、`apis_and_iam.tf`、`network_and_data.tf`、`services.tf`、
//   `messaging.tf`、`frontend_cdn.tf` 与 `outputs.tf` 交叉读取。
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、基础账号、地域与命名规范（被 `versions.tf` 与全部资源命名引用）
// ------------------------------------------------------------------------------

// 必填：目标谷歌云项目 ID；被 `versions.tf`、`apis_and_iam.tf`、`services.tf`（注入容器 `GCP_PROJECT_ID`）与 `outputs.tf` 读取。
variable "project_id" {
  description = "谷歌云项目 ID（GCP Project ID），用于创建所有资源与注入单体容器 GCP_PROJECT_ID 环境变量。"
  type        = string
}

// 谷歌云部署地域；被 `versions.tf`、`network_and_data.tf`、`services.tf`、`frontend_cdn.tf` 与 `outputs.tf` 读取。
variable "region" {
  description = "谷歌云部署地域，默认东京（asia-northeast1），对日本及东亚海外访客延迟最低。"
  type        = string
  default     = "asia-northeast1"
}

// 环境标识（如 `prod` / `staging`）；用于拼接各资源名称以及 `versions.tf` 的 `default_labels.environment`。
variable "env" {
  description = "环境标识（如 prod / staging），用于资源命名区分与账单标签。"
  type        = string
  default     = "prod"
}

// 全局资源命名前缀（仅小写字母与连字符）；用于拼接 IAM 池、Secret、VPC、GCS 桶、Cloud CDN 与 Pub/Sub 主题名。
variable "resource_prefix" {
  description = "全局资源前缀（小写字母与连字符，不写死具体仓库名），用于拼接 GCS 桶名、VPC 名和 Pub/Sub Topic 前缀。"
  type        = string
  default     = "eneisyou"
}

// 云资源防误删总开关；控制 `services.tf`（Cloud Run）、`network_and_data.tf`（Cloud SQL）与 `frontend_cdn.tf`（GCS `force_destroy`）。
variable "deletion_protection" {
  description = "是否开启 Cloud Run 与 Cloud SQL 删除保护；作品集演练默认 false 方便一键 terraform destroy 省钱，正式生产建议改为 true。"
  type        = bool
  default     = false
}

// ------------------------------------------------------------------------------
// 【分区】二、GitHub Actions 免密钥 OIDC 与镜像仓库配置
// ------------------------------------------------------------------------------

// 必填：允许换取 GCP 短期令牌的 GitHub 仓库 `<owner>/<repo>`；在 `apis_and_iam.tf` 中作为 OIDC 白名单断言条件。
variable "github_repository" {
  description = "允许通过 OIDC 免密钥部署到本项目的 GitHub 仓库全名，格式为 `<owner>/<repo>`（例如 `eneisyou/flsp`）。"
  type        = string
}

// GAR 私有 Docker 镜像仓库名；被 `services.tf` 建仓，并通过 `outputs.tf` 输出为 `.github/workflows/uat.yaml` 的 `GCP_GAR_REPO`。
variable "gar_repository_id" {
  description = "Google Artifact Registry（GAR）Docker 镜像仓库名称，需与 GitHub Variables 中的 `GCP_GAR_REPO` 保持一致。"
  type        = string
  default     = "eneisyou-services"
}

// 首次 `terraform apply` 建 Cloud Run 骨架时的官方占位镜像；实际业务镜像由 `.github/workflows/uat.yaml` 滚动替换，
// 并由 `services.tf` 中的 `lifecycle.ignore_changes` 阻止 Terraform 回盖，首次发版失败时也会安全回退到此占位 Revision。
variable "bootstrap_image" {
  description = "首次执行 terraform apply 创建 Cloud Run 骨架时使用的占位镜像；后续真实业务镜像由 `.github/workflows/uat.yaml` 滚动替换，Terraform 通过 ignore_changes 永不覆盖。"
  type        = string
  default     = "us-docker.pkg.dev/cloudrun/container/hello"
}

// ------------------------------------------------------------------------------
// 【分区】三、模块化单体服务名与前端托管清单（与 `.github/workflows/uat.yaml` 联动）
// ------------------------------------------------------------------------------

// MyBatis 路线模块化单体 Cloud Run 服务名；与镜像名 `sp-app-flsp-mybatis` 及 `uat.yaml` 中的 `GCP_CLOUD_RUN_SERVICE` 保持一致。
variable "monolith_service_name" {
  description = "部署到 GCP Cloud Run 的 MyBatis 路线模块化单体服务名称（与镜像名及 GitHub Variables 中的 GCP_CLOUD_RUN_SERVICE 保持一致，默认 sp-app-flsp-mybatis）。"
  type        = string
  default     = "sp-app-flsp-mybatis"
}

// 需要创建独立 GCS 源站桶的 Flutter Web 应用目录名清单；被 `frontend_cdn.tf` 的 `local.active_frontends` 过滤使用。
variable "enabled_frontends" {
  description = "要创建 GCS 源站桶（及可选 Cloud CDN）的 Flutter Web 应用列表（默认全部 3 套，各自独立源站桶互不覆盖）。"
  type        = list(string)
  default = [
    "fl_app_client_riverpod",
    "fl_app_client_bloc",
    "fl_app_client_cubit",
  ]
}

// ------------------------------------------------------------------------------
// 【分区】四、Cloud Run 算力规格、跨域白名单与后台/事件密钥
// ------------------------------------------------------------------------------

// 单个 Cloud Run 容器实例分配的 vCPU 数量；被 `services.tf` 写入 `resources.limits.cpu`。
variable "cloud_run_cpu" {
  description = "模块化单体 Cloud Run 容器实例 CPU 核数（JVM 25 + 虚拟线程默认 1 核即可流畅承载全部 4 个业务域）。"
  type        = string
  default     = "1"
}

// 单个 Cloud Run 容器实例内存上限；配合 `services.tf` 注入 `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75.0` 控制 JVM 堆上限。
variable "cloud_run_memory" {
  description = "模块化单体 Cloud Run 容器实例内存上限（默认 1Gi 兼顾 JVM 25 + CDS 与 4 大模块运行余量；若切换 GraalVM Native 可调回 512Mi）。"
  type        = string
  default     = "1Gi"
}

// 单个 Cloud Run 服务允许自动横向扩容的最大实例数（最小实例在 `services.tf` 固定为 0 实现无流量缩零）。
variable "cloud_run_max_instances" {
  description = "单个 Cloud Run 服务最大自动扩容实例数（配合最小实例 0，防止突发异常流量打爆账单）。"
  type        = number
  default     = 3
}

// 浏览器跨域允许来源白名单；被 `services.tf` 注入容器 `CORS_ALLOWED_ORIGINS`，由 `sp_lib_config` 的 CORS 配置读取。
variable "cors_allowed_origins" {
  description = "允许浏览器跨域访问 `/api/**` 的前端正式域名列表（英文逗号分隔，将自动注入单体容器 `sp-app-flsp-mybatis` 的 CORS_ALLOWED_ORIGINS）。"
  type        = string
  default     = "https://eneisyou.me,https://*.eneisyou.me,http://localhost:*"
}

// Thymeleaf 管理后台登录账号；被 `services.tf` 注入容器 `ADMIN_USERNAME`，由 `sp_app_flsp_mybatis/src/main/resources/application.yaml` 读取。
variable "admin_username" {
  description = "Thymeleaf SSR 管理后台登录用户名（注入 ADMIN_USERNAME）。"
  type        = string
  default     = "admin"
}

// Thymeleaf 管理后台登录口令（`sensitive = true` 隐藏 CLI plan/apply 回显）；被 `services.tf` 注入 `ADMIN_PASSWORD`。
variable "admin_password" {
  description = "Thymeleaf SSR 管理后台登录密码（建议在本地 terraform.tfvars 或环境变量 TF_VAR_admin_password 中传入强口令，绝不提交到 Git）。"
  type        = string
  sensitive   = true
  default     = "change-me-in-tfvars"
}

// Pub/Sub HTTP Push 入站校验令牌（`sensitive = true`）；留空时由 `apis_and_iam.tf` 生成 32 位随机口令，
// 同时写入 `services.tf`（注入容器 `EVENT_PUSH_TOKEN`，由 `sp_lib_config` 的 `EventPushGuard` 校验）与 `messaging.tf` 推送 URL。
variable "event_push_token" {
  description = "保护 `/internal/events/**` 入站 HTTP Push 端点的共享令牌；留空时由 Terraform 自动生成 32 位高强度随机口令。"
  type        = string
  sensitive   = true
  default     = ""
}

// ------------------------------------------------------------------------------
// 【分区】五、PostgreSQL 17 与 Redis 7 托管/外置双模式配置（被 `network_and_data.tf` 读取）
// ------------------------------------------------------------------------------

// 是否创建 GCP 托管 Cloud SQL for PostgreSQL 17（开启后联动创建私有 VPC 并向单体注入内网 `SPRING_DATASOURCE_URL`）。
variable "enable_managed_postgres" {
  description = "是否由 Terraform 创建谷歌云托管 Cloud SQL for PostgreSQL 17（默认 false 防月费；开启 true 后自动建库、配内网 VPC 并向单体容器 `sp-app-flsp-mybatis` 注入单一数据源连接信息）。"
  type        = bool
  default     = false
}

// Cloud SQL 实例机型（仅 `enable_managed_postgres = true` 时生效）。
variable "postgres_tier" {
  description = "Cloud SQL PostgreSQL 机型规格（仅在 enable_managed_postgres=true 时生效，db-f1-micro 为最低成本规格）。"
  type        = string
  default     = "db-f1-micro"
}

// Cloud SQL 内创建的逻辑数据库名（单体启动时 Liquibase 会幂等初始化 `resume` / `visitor` / `twin` 三个 Schema，
// 也可手动执行 `docker/postgres/init-schemas.sql` 预先建好 Schema）。
variable "postgres_db_name" {
  description = "托管 Cloud SQL 中自动创建的逻辑数据库名（建完后请执行一次 docker/postgres/init-schemas.sql 创建 resume/visitor Schema）。"
  type        = string
  default     = "eneisyou_db"
}

// Cloud SQL 应用登录用户名。
variable "postgres_username" {
  description = "托管 Cloud SQL 数据库用户名。"
  type        = string
  default     = "eneisyou"
}

// Cloud SQL 应用登录密码（`sensitive = true`；留空时 `network_and_data.tf` 自动生成 24 位随机密码）。
variable "postgres_password" {
  description = "托管 Cloud SQL 数据库密码（留空时由 Terraform 自动生成随机强密码）。"
  type        = string
  sensitive   = true
  default     = ""
}

// 外置 PostgreSQL 主机名（仅 `enable_managed_postgres = false` 时生效；非空时由 `services.tf` 拼装 `SPRING_DATASOURCE_URL`）。
variable "external_postgres_host" {
  description = "当 enable_managed_postgres=false 时使用的外置 PostgreSQL 主机（如 Neon / Supabase 免费档主机名）；留空时退回默认占位。"
  type        = string
  default     = ""
}

// 外置 PostgreSQL 端口号（默认 5432）。
variable "external_postgres_port" {
  description = "外置 PostgreSQL 端口，默认 5432。"
  type        = number
  default     = 5432
}

// 外置 PostgreSQL 数据库名。
variable "external_postgres_db" {
  description = "外置 PostgreSQL 数据库名。"
  type        = string
  default     = "eneisyou_db"
}

// 外置 PostgreSQL JDBC 连接串的 `sslmode` 查询参数（公网 Serverless 数据库一般要求 `require`）。
variable "external_postgres_sslmode" {
  description = "外置 PostgreSQL JDBC sslmode 参数（Neon / Supabase 通常要求 require）。"
  type        = string
  default     = "require"
}

// 外置 PostgreSQL 登录用户名。
variable "external_postgres_username" {
  description = "外置 PostgreSQL 用户名。"
  type        = string
  default     = "eneisyou"
}

// 外置 PostgreSQL 登录密码（`sensitive = true`）。
variable "external_postgres_password" {
  description = "外置 PostgreSQL 密码（敏感信息，通过 terraform.tfvars 传入）。"
  type        = string
  sensitive   = true
  default     = ""
}

// 是否创建 GCP 托管 Memorystore for Redis 7（开启后 `network_and_data.tf` 会向单体容器 `sp-app-flsp-mybatis`
// 注入 `SPRING_CACHE_TYPE=redis`、`TWIN_REDIS_ENABLED=true` 与 `MANAGEMENT_HEALTH_REDIS_ENABLED=true`，同时启用 Spring Session Redis）。
variable "enable_managed_redis" {
  description = "是否由 Terraform 创建谷歌云托管 Memorystore for Redis（默认 false 防月费；开启 true 后自动开启 AUTH 并向简历与 AI 服务注入 REDIS_ENABLED=true / SPRING_CACHE_TYPE=redis）。"
  type        = bool
  default     = false
}

// Memorystore for Redis 实例内存容量（单位 GB，仅 `enable_managed_redis = true` 时生效）。
variable "redis_memory_size_gb" {
  description = "Memorystore for Redis 内存大小（GB，最小 1GB，仅在 enable_managed_redis=true 时生效）。"
  type        = number
  default     = 1
}

// 外置 Redis 主机名（如 Upstash）；留空且未开托管 Redis 时，`network_and_data.tf` 自动切换至 `simple` 内存缓存并排除 Redis Session。
variable "external_redis_host" {
  description = "当 enable_managed_redis=false 时使用的外置 Redis 主机（如 Upstash Serverless Redis）；留空时单体应用自动降级为进程内缓存，完全不报错。"
  type        = string
  default     = ""
}

// 外置 Redis 端口号（默认 6379）。
variable "external_redis_port" {
  description = "外置 Redis 端口，默认 6379。"
  type        = number
  default     = 6379
}

// 外置 Redis ACL 用户名（Upstash / Redis 6+ 通常为 `default`，传统密码模式留空）。
variable "external_redis_username" {
  description = "外置 Redis 用户名（Upstash / Redis 6+ ACL 通常填 default，无 ACL 留空）。"
  type        = string
  default     = ""
}

// 外置 Redis 访问密码（`sensitive = true`）。
variable "external_redis_password" {
  description = "外置 Redis 密码。"
  type        = string
  sensitive   = true
  default     = ""
}

// 外置 Redis 是否开启 TLS/SSL 加密连接（映射注入容器 `SPRING_DATA_REDIS_SSL_ENABLED`）。
variable "external_redis_ssl_enabled" {
  description = "外置 Redis 是否启用 TLS 加密（Upstash 必须设为 true）。"
  type        = bool
  default     = true
}

// ------------------------------------------------------------------------------
// 【分区】六、前端 Cloud CDN 与 URL Map 可选开关（被 `apis_and_iam.tf` 与 `frontend_cdn.tf` 读取）
// ------------------------------------------------------------------------------

// 是否为 3 套 Flutter Web GCS 桶创建 Cloud CDN 后端桶与 URL Map（开启后同时为部署 SA 补授 `compute.loadBalancerAdmin` 权限，
// 供 `.github/workflows/uat.yaml` 执行 `gcloud compute url-maps invalidate-cdn-cache`）。
variable "enable_gcp_cloud_cdn" {
  description = "是否为 3 套 Flutter Web GCS 源站桶创建 Cloud CDN 后端桶与 URL Map（默认 false；开启后可配合外部负载均衡器绑定域名并由 uat.yaml 自动刷新全网 CDN 缓存）。"
  type        = bool
  default     = false
}
