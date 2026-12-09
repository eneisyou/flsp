// ==============================================================================
// 【文件定位】阿里云 Terraform 输入变量声明清单（infra/aliyun/variables.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 外部化参数定义。
// - 【作用与原理】
//   集中定义阿里云国内部署的全部参数，结构与 `infra/gcp/variables.tf` 100% 对称：
//   * 默认全部收费固定底座开关为 `false`（FC 3.0 闲置缩容到 0 不收计算费，极低成本即可跑通）；
//   * 需要全托管高可用时把 `enable_managed_postgres` / `enable_managed_redis` 改为 `true` 即可一键建库并注入连接信息。
// - 【规则级别】[工程规范] 阿里云访问密钥（`ALICLOUD_ACCESS_KEY` / `ALICLOUD_SECRET_KEY`）请通过终端环境变量或
//   `aliyun configure` 提供，绝不要写进本文件或提交到 Git。
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、基础地域、账号与命名规范
// ------------------------------------------------------------------------------

variable "region" {
  description = "阿里云部署地域，默认杭州（cn-hangzhou），与 ACR、FC 3.0、EventBridge 及 OSS 同地域免跨区流量费。"
  type        = string
  default     = "cn-hangzhou"
}

variable "env" {
  description = "环境标识（如 prod / staging），用于资源命名区分。"
  type        = string
  default     = "prod"
}

variable "resource_prefix" {
  description = "全局资源前缀（小写字母与连字符，不写死具体仓库名），用于拼接 OSS 桶名、VPC 名和 EventBridge 总线名。"
  type        = string
  default     = "eneisyou"
}

// ------------------------------------------------------------------------------
// 【分区】二、ACR 容器镜像仓库与 FC 3.0 占位引导镜像
// ------------------------------------------------------------------------------

variable "acr_namespace" {
  description = "阿里云容器镜像服务（ACR）命名空间名称，需与 GitHub Variables 中的 `ALI_ACR_NAMESPACE` 保持一致。"
  type        = string
  default     = "eneisyou"
}

variable "bootstrap_image" {
  description = "首次执行 terraform apply 创建 FC 3.0 函数骨架时使用的初始 ACR 镜像地址（例如同地域 `registry-vpc.cn-hangzhou.aliyuncs.com/<ns>/sp-svc-resume-jpa:latest`）；后续由 `cd.yaml` 自动滚动更新且被 Terraform ignore_changes 保护。"
  type        = string
}

// ------------------------------------------------------------------------------
// 【分区】三、按需启用后端函数与前端应用清单（与 cd.yaml 联动）
// ------------------------------------------------------------------------------

variable "enabled_services" {
  description = "要部署到阿里云函数计算 FC 3.0（Custom Container）的后端微服务列表（默认全 8 个，闲置缩容到 0 不收计算费；未列入的服务在 cd.yaml 中会自动优雅跳过）。"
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
  description = "要创建 OSS 源站桶（及可选阿里云 CDN）的 Flutter Web 应用列表（默认全部 3 套，各自独立源站桶）。"
  type        = list(string)
  default = [
    "fl_app_client_riverpod",
    "fl_app_client_bloc",
    "fl_app_client_cubit",
  ]
}

// ------------------------------------------------------------------------------
// 【分区】四、FC 3.0 函数规格、自定义域名、跨域与业务密钥
// ------------------------------------------------------------------------------

variable "fc_cpu" {
  description = "单个 FC 3.0 容器实例 CPU 核数（如 0.5 或 1.0，GraalVM Native 轻快够用）。"
  type        = number
  default     = 0.5
}

variable "fc_memory_mb" {
  description = "单个 FC 3.0 容器实例内存大小（MB，需满足 FC 3.0 与 CPU 的配比规则，512MB~1024MB 足够原生镜像运行）。"
  type        = number
  default     = 512
}

variable "fc_instance_concurrency" {
  description = "单个 FC 3.0 容器实例最大并发 HTTP 请求数（Java 25 虚拟线程 + Tomcat 可轻松扛住单实例高并发，大幅省实例费）。"
  type        = number
  default     = 20
}

variable "fc_timeout_seconds" {
  description = "单次 HTTP 请求最长执行超时时间（秒），给 AI 数字分身大模型回复留足等待窗口。"
  type        = number
  default     = 60
}

variable "fc_custom_domain" {
  description = "可选：绑定到阿里云 FC 3.0 的后端统一 API 自定义域名（例如 `api.example.cn`，国内需已完成 ICP 备案；留空则不创建自定义域名，直接使用 FC HTTP 触发器地址）。"
  type        = string
  default     = ""
}

variable "cors_allowed_origins" {
  description = "允许浏览器跨域访问 `/api/**` 的前端正式域名列表（英文逗号分隔，将注入 6 个 REST 微服务的 CORS_ALLOWED_ORIGINS）。"
  type        = string
  default     = "https://eneisyou.me,https://*.eneisyou.me,http://localhost:*"
}

variable "admin_username" {
  description = "Thymeleaf SSR 管理后台登录用户名（注入 ADMIN_USERNAME）。"
  type        = string
  default     = "admin"
}

variable "admin_password" {
  description = "Thymeleaf SSR 管理后台登录密码（请通过本地 terraform.tfvars 或环境变量 TF_VAR_admin_password 传入强口令）。"
  type        = string
  sensitive   = true
  default     = "change-me-in-tfvars"
}

variable "event_push_token" {
  description = "保护 `/internal/events/**` 入站 HTTP Push 端点的共享令牌；留空时由 Terraform 自动生成 32 位随机口令。"
  type        = string
  sensitive   = true
  default     = ""
}

variable "eventbridge_webhook_url" {
  description = "可选：EventBridge HTTP 自定义事件源 Webhook 地址（首次 apply 建好事件源后从控制台填入，或通过环境变量注入到微服务的 ALIYUN_EVENTBRIDGE_WEBHOOK_URL）。"
  type        = string
  sensitive   = true
  default     = ""
}

// ------------------------------------------------------------------------------
// 【分区】五、数据库与 Redis 可选托管开关（与 infra/gcp/ 完全对称）
// ------------------------------------------------------------------------------

variable "enable_managed_postgres" {
  description = "是否由 Terraform 创建阿里云托管 RDS PostgreSQL 16/17（默认 false 防产生月费；开启 true 后自动建 VPC、RDS、数据库、账号并注入 FC 3.0 环境变量）。"
  type        = bool
  default     = false
}

variable "postgres_instance_type" {
  description = "阿里云 RDS PostgreSQL 实例规格（仅在 enable_managed_postgres=true 时生效，请按目标地域可用规格微调）。"
  type        = string
  default     = "pg.n2.2c.1m"
}

variable "postgres_storage_gb" {
  description = "阿里云 RDS PostgreSQL 磁盘空间（GB）。"
  type        = number
  default     = 20
}

variable "postgres_db_name" {
  description = "托管 RDS 中自动创建的逻辑数据库名（建完后执行一次 docker/postgres/init-schemas.sql 创建 resume/visitor Schema）。"
  type        = string
  default     = "eneisyou_db"
}

variable "postgres_username" {
  description = "托管 RDS 数据库账号名（阿里云要求小写字母开头）。"
  type        = string
  default     = "eneisyou"
}

variable "postgres_password" {
  description = "托管 RDS 数据库密码（留空时由 Terraform 自动生成含大小写数字的强密码）。"
  type        = string
  sensitive   = true
  default     = ""
}

variable "external_postgres_host" {
  description = "当 enable_managed_postgres=false 时使用的外置 PostgreSQL 主机；留空时退回默认占位。"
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
  description = "外置 PostgreSQL JDBC sslmode 参数。"
  type        = string
  default     = "require"
}

variable "external_postgres_username" {
  description = "外置 PostgreSQL 用户名。"
  type        = string
  default     = "eneisyou"
}

variable "external_postgres_password" {
  description = "外置 PostgreSQL 密码。"
  type        = string
  sensitive   = true
  default     = ""
}

variable "enable_managed_redis" {
  description = "是否由 Terraform 创建阿里云托管 Tair/Redis 实例（默认 false 防月费；开启 true 后自动开启密码认证并向简历与 AI 服务注入连接信息）。"
  type        = bool
  default     = false
}

variable "redis_instance_class" {
  description = "阿里云托管 Redis 实例规格（仅在 enable_managed_redis=true 时生效，社区版单副本 256MB 起步）。"
  type        = string
  default     = "redis.master.small.default"
}

variable "redis_password" {
  description = "阿里云托管 Redis 访问密码（留空时由 Terraform 自动生成强密码）。"
  type        = string
  sensitive   = true
  default     = ""
}

variable "external_redis_host" {
  description = "当 enable_managed_redis=false 时使用的外置 Redis 主机；留空时微服务自动降级为内存模式。"
  type        = string
  default     = ""
}

variable "external_redis_port" {
  description = "外置 Redis 端口，默认 6379。"
  type        = number
  default     = 6379
}

variable "external_redis_username" {
  description = "外置 Redis 用户名（无 ACL 留空）。"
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
  description = "外置 Redis 是否启用 TLS 加密。"
  type        = bool
  default     = true
}

// ------------------------------------------------------------------------------
// 【分区】六、前端阿里云 CDN 加速域名可选开关（国内需已完成 ICP 备案）
// ------------------------------------------------------------------------------

variable "enable_aliyun_cdn" {
  description = "是否为已配置的 frontend_cdn_domains 自动创建阿里云 CDN 加速域名（默认 false；国内加速必须确保域名已完成工信部 ICP 备案）。"
  type        = bool
  default     = false
}

variable "frontend_cdn_domains" {
  description = "各 Flutter Web 应用对应的阿里云 CDN 加速域名映射（如 `fl_app_client_riverpod = \"www.example.cn\"`），仅在 enable_aliyun_cdn=true 且填入域名时创建。"
  type        = map(string)
  default     = {}
}
