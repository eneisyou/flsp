// ==============================================================================
// 【文件定位】谷歌云 Terraform 输入变量声明清单（infra/gcp/variables.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 外部化参数定义。
// - 【作用与原理】
//   把所有随账号、地域、预算或域名变化的参数全部抽成强类型变量（具体值写在本地未入库的 `terraform.tfvars` 中），
//   实现「同一套 .tf 代码零修改复用到 dev / staging / prod 多环境」。
// - 【成本控制总览】
//   本模块所有可能产生固定月费/小时费的组件均提供显式布尔开关，默认全部关闭（`false`）：
//   * `enable_managed_postgres = false`（关闭时可填外部免费 Neon/Supabase PG 连接串，\$0/月）；
//   * `enable_managed_redis = false`（关闭时可填外部免费 Upstash Redis 或留空走内存降级，\$0/月）；
//   * `enable_gcp_cloud_cdn = false`（开启时会创建 Global External LB 转发规则，产生按小时固定费用）。
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、基础账号、地域与命名规范
// ------------------------------------------------------------------------------

variable "project_id" {
  description = "谷歌云项目 ID（GCP Project ID），用于创建所有资源与注入微服务 GCP_PROJECT_ID 环境变量。"
  type        = string
}

variable "region" {
  description = "谷歌云部署地域，默认东京（asia-northeast1），对日本及东亚海外访客延迟最低。"
  type        = string
  default     = "asia-northeast1"
}

variable "env" {
  description = "环境标识（如 prod / staging），用于资源命名区分与账单标签。"
  type        = string
  default     = "prod"
}

variable "resource_prefix" {
  description = "全局资源前缀（小写字母与连字符，不写死具体仓库名），用于拼接 GCS 桶名、VPC 名和 Pub/Sub Topic 前缀。"
  type        = string
  default     = "eneisyou"
}

variable "deletion_protection" {
  description = "是否开启 Cloud Run 与 Cloud SQL 删除保护；作品集演练默认 false 方便一键 terraform destroy 省钱，正式生产建议改为 true。"
  type        = bool
  default     = false
}

// ------------------------------------------------------------------------------
// 【分区】二、GitHub Actions 无静态密钥 OIDC 与镜像仓库配置
// ------------------------------------------------------------------------------

variable "github_repository" {
  description = "允许通过 OIDC 免密钥部署到本项目的 GitHub 仓库全名，格式为 `<owner>/<repo>`（例如 `eneisyou/flsp`）。"
  type        = string
}

variable "gar_repository_id" {
  description = "Google Artifact Registry（GAR）Docker 镜像仓库名称，需与 GitHub Variables 中的 `GCP_GAR_REPO` 保持一致。"
  type        = string
  default     = "eneisyou-services"
}

variable "bootstrap_image" {
  description = "首次执行 terraform apply 创建 Cloud Run 骨架时使用的占位镜像；后续真实业务镜像由 `.github/workflows/cd.yaml` 滚动替换，Terraform 通过 ignore_changes 永不覆盖。"
  type        = string
  default     = "us-docker.pkg.dev/cloudrun/container/hello"
}

// ------------------------------------------------------------------------------
// 【分区】三、按需启用微服务与前端应用清单（与 cd.yaml 联动）
// ------------------------------------------------------------------------------

variable "enabled_services" {
  description = "要部署到 GCP Cloud Run 的微服务模块列表（默认全 8 个，闲置缩容到 0 不收计算费；若只想部署 4 个主线服务，在 terraform.tfvars 中精简列表即可，cd.yaml 会按 GCP_ENABLED_SERVICES 自动跳过未启用服务）。"
  type        = list(string)
  default = [
    "sp_svc_resume_jpa",
    "sp_svc_resume_mybatis",
    "sp_svc_visitor_jpa",
    "sp_svc_visitor_mybatis",
    "sp_svc_twin_r4j",
    "sp_svc_twin_vt",
    "sp_svc_admin_vendor",
    "sp_svc_admin_vanilla",
  ]
}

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
// 【分区】四、Cloud Run 容器规格、跨域白名单与业务密钥
// ------------------------------------------------------------------------------

variable "cloud_run_cpu" {
  description = "单个 Cloud Run 容器实例 CPU 核数（GraalVM Native 极轻量，1 核已绰绰有余）。"
  type        = string
  default     = "1"
}

variable "cloud_run_memory" {
  description = "单个 Cloud Run 容器实例内存上限（GraalVM Native 运行内存约 80~150Mi，512Mi 留足余量）。"
  type        = string
  default     = "512Mi"
}

variable "cloud_run_max_instances" {
  description = "单个 Cloud Run 服务最大自动扩容实例数（配合最小实例 0，防止突发异常流量打爆账单）。"
  type        = number
  default     = 3
}

variable "cors_allowed_origins" {
  description = "允许浏览器跨域访问 `/api/**` 的前端正式域名列表（英文逗号分隔，将自动注入 6 个 REST 微服务的 CORS_ALLOWED_ORIGINS）。"
  type        = string
  default     = "https://eneisyou.me,https://*.eneisyou.me,http://localhost:*"
}

variable "admin_username" {
  description = "Thymeleaf SSR 管理后台登录用户名（注入 ADMIN_USERNAME）。"
  type        = string
  default     = "admin"
}

variable "admin_password" {
  description = "Thymeleaf SSR 管理后台登录密码（建议在本地 terraform.tfvars 或环境变量 TF_VAR_admin_password 中传入强口令，绝不提交到 Git）。"
  type        = string
  sensitive   = true
  default     = "change-me-in-tfvars"
}

variable "event_push_token" {
  description = "保护 `/internal/events/**` 入站 HTTP Push 端点的共享令牌；留空时由 Terraform 自动生成 32 位高强度随机口令。"
  type        = string
  sensitive   = true
  default     = ""
}

// ------------------------------------------------------------------------------
// 【分区】五、数据库与 Redis 可选托管开关（本地 / 外置免费库 / 云端全托管无缝切换）
// ------------------------------------------------------------------------------

variable "enable_managed_postgres" {
  description = "是否由 Terraform 创建谷歌云托管 Cloud SQL for PostgreSQL 17（默认 false 防月费；开启 true 后自动建库、配内网 VPC 并向 4 个连库微服务注入连接信息）。"
  type        = bool
  default     = false
}

variable "postgres_tier" {
  description = "Cloud SQL PostgreSQL 机型规格（仅在 enable_managed_postgres=true 时生效，db-f1-micro 为最低成本规格）。"
  type        = string
  default     = "db-f1-micro"
}

variable "postgres_db_name" {
  description = "托管 Cloud SQL 中自动创建的逻辑数据库名（建完后请执行一次 docker/postgres/init-schemas.sql 创建 resume/visitor Schema）。"
  type        = string
  default     = "eneisyou_db"
}

variable "postgres_username" {
  description = "托管 Cloud SQL 数据库用户名。"
  type        = string
  default     = "eneisyou"
}

variable "postgres_password" {
  description = "托管 Cloud SQL 数据库密码（留空时由 Terraform 自动生成随机强密码）。"
  type        = string
  sensitive   = true
  default     = ""
}

variable "external_postgres_host" {
  description = "当 enable_managed_postgres=false 时使用的外置 PostgreSQL 主机（如 Neon / Supabase 免费档主机名）；留空时退回默认占位。"
  type        = string
  default     = ""
}

variable "external_postgres_port" {
  description = "外置 PostgreSQL 端口，默认 5432。"
  type        = number
  default     = 5432
}

variable "external_postgres_db" {
  description = "外置 PostgreSQL 数据库名。"
  type        = string
  default     = "eneisyou_db"
}

variable "external_postgres_sslmode" {
  description = "外置 PostgreSQL JDBC sslmode 参数（Neon / Supabase 通常要求 require）。"
  type        = string
  default     = "require"
}

variable "external_postgres_username" {
  description = "外置 PostgreSQL 用户名。"
  type        = string
  default     = "eneisyou"
}

variable "external_postgres_password" {
  description = "外置 PostgreSQL 密码（敏感信息，通过 terraform.tfvars 传入）。"
  type        = string
  sensitive   = true
  default     = ""
}

variable "enable_managed_redis" {
  description = "是否由 Terraform 创建谷歌云托管 Memorystore for Redis（默认 false 防月费；开启 true 后自动开启 AUTH 并向简历与 AI 服务注入 REDIS_ENABLED=true / SPRING_CACHE_TYPE=redis）。"
  type        = bool
  default     = false
}

variable "redis_memory_size_gb" {
  description = "Memorystore for Redis 内存大小（GB，最小 1GB，仅在 enable_managed_redis=true 时生效）。"
  type        = number
  default     = 1
}

variable "external_redis_host" {
  description = "当 enable_managed_redis=false 时使用的外置 Redis 主机（如 Upstash Serverless Redis）；留空时微服务自动降级为进程内缓存，完全不报错。"
  type        = string
  default     = ""
}

variable "external_redis_port" {
  description = "外置 Redis 端口，默认 6379。"
  type        = number
  default     = 6379
}

variable "external_redis_username" {
  description = "外置 Redis 用户名（Upstash / Redis 6+ ACL 通常填 default，无 ACL 留空）。"
  type        = string
  default     = ""
}

variable "external_redis_password" {
  description = "外置 Redis 密码。"
  type        = string
  sensitive   = true
  default     = ""
}

variable "external_redis_ssl_enabled" {
  description = "外置 Redis 是否启用 TLS 加密（Upstash 必须设为 true）。"
  type        = bool
  default     = true
}

// ------------------------------------------------------------------------------
// 【分区】六、前端 Cloud CDN 与负载均衡器可选开关
// ------------------------------------------------------------------------------

variable "enable_gcp_cloud_cdn" {
  description = "是否为 3 套 Flutter Web GCS 源站桶创建 Cloud CDN 后端桶与 URL Map（默认 false；开启后可配合外部负载均衡器绑定域名并由 cd.yaml 自动刷新全网 CDN 缓存）。"
  type        = bool
  default     = false
}
