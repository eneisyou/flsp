// ==============================================================================
// 【文件定位】阿里云 Terraform 输入变量声明清单（infra/aliyun/variables.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 外部化强类型参数声明层。
// - 【作用与原理】
//   定义阿里云国内部署的全部可配置参数，整体分区结构与 `infra/gcp/variables.tf` 完全对称：
//   1. 所有可能产生固定小时费或月费的组件（托管 RDS PostgreSQL、托管 Tair/Redis、阿里云 CDN）
//      默认全部关闭（`false`），纯 FC 3.0 Custom Container 在无请求时自动缩零不收计算费；
//   2. 开启 `enable_managed_postgres` / `enable_managed_redis` 后，自动联动创建专有网络 VPC、
//      交换机、安全组与对应云数据库实例，并将内网连接串与认证信息注入单体函数环境变量。
// - 【规则级别】《工程规范》阿里云访问凭据（`ALICLOUD_ACCESS_KEY` / `ALICLOUD_SECRET_KEY`）
//   一律通过终端环境变量或 `aliyun configure` 注入，绝不定义在本文件或提交进 Git。
// - 【下游读取方】
//   本文件变量被同目录 `versions.tf`、`network_and_data.tf`、`services.tf`、`messaging.tf`、
//   `frontend_cdn.tf` 与 `outputs.tf` 交叉引用。
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、基础地域与资源命名规范
// ------------------------------------------------------------------------------

// 阿里云部署地域；被 `versions.tf` 与 `outputs.tf` 读取（确保 ACR、FC 3.0、EventBridge、OSS 同地域免跨区流量费）。
variable "region" {
  description = "阿里云部署地域，默认杭州（cn-hangzhou），与 ACR、FC 3.0、EventBridge 及 OSS 同地域免跨区流量费。"
  type        = string
  default     = "cn-hangzhou"
}

// 部署环境标识（如 `prod` / `staging`），用于拼接 VPC、RDS、Redis、EventBridge 与 OSS 桶名称。
variable "env" {
  description = "环境标识（如 prod / staging），用于资源命名区分。"
  type        = string
  default     = "prod"
}

// 全局资源前缀（小写字母与连字符），用于隔离并统一命名本项目的阿里云资源。
variable "resource_prefix" {
  description = "全局资源前缀（小写字母与连字符，不写死具体仓库名），用于拼接 OSS 桶名、VPC 名和 EventBridge 总线名。"
  type        = string
  default     = "eneisyou"
}

// ------------------------------------------------------------------------------
// 【分区】二、ACR 容器镜像仓库与 FC 3.0 引导镜像
// ------------------------------------------------------------------------------

// ACR 私有容器镜像命名空间；被 `services.tf` 创建并经 `outputs.tf` 映射为 `.github/workflows/uat.yaml` 的 `ALI_ACR_NAMESPACE`。
variable "acr_namespace" {
  description = "阿里云容器镜像服务（ACR）命名空间名称，需与 GitHub Variables 中的 `ALI_ACR_NAMESPACE` 保持一致。"
  type        = string
  default     = "eneisyou"
}

// 必填：首次 `terraform apply` 建 FC 3.0 函数骨架时指定的初始 ACR 镜像地址（建议使用同地域 VPC 内网域名加快拉取）；
// 后续业务滚动更新由 `.github/workflows/uat.yaml` 的 `deploy-backend-aliyun` 作业负责，并被 `services.tf` 忽略变更。
variable "bootstrap_image" {
  description = "首次执行 terraform apply 创建 FC 3.0 单体函数骨架时使用的初始 ACR 镜像地址（例如同地域 `registry-vpc.cn-hangzhou.aliyuncs.com/<ns>/sp-app-flsp-jpa:latest`）；后续由 `uat.yaml` 自动滚动更新且被 Terraform ignore_changes 保护。"
  type        = string
}

// ------------------------------------------------------------------------------
// 【分区】三、模块化单体函数名与前端应用托管清单（与 `.github/workflows/uat.yaml` 联动）
// ------------------------------------------------------------------------------

// JPA 路线模块化单体 FC 3.0 函数名；与镜像名 `sp-app-flsp-jpa` 及 `uat.yaml` 中的 `ALI_FC_FUNCTION_APP` 保持一致。
variable "monolith_function_name" {
  description = "部署到阿里云 FC 3.0（Custom Container）的 JPA 路线模块化单体函数名称（与镜像名及 GitHub Variables 中的 ALI_FC_FUNCTION_APP 保持一致，默认 sp-app-flsp-jpa）。"
  type        = string
  default     = "sp-app-flsp-jpa"
}

// 需要创建独立 OSS 源站桶的 Flutter Web 应用列表；被 `frontend_cdn.tf` 的 `local.active_frontends` 过滤使用。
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
// 【分区】四、FC 3.0 算力规格、自定义域名、跨域与业务密钥
// ------------------------------------------------------------------------------

// 单实例 FC 3.0 容器 CPU 核数（默认 `1.0` 核）；被 `services.tf` 写入 `alicloud_fcv3_function.monolith.cpu`。
variable "fc_cpu" {
  description = "模块化单体 FC 3.0 容器实例 CPU 核数（JVM 25 + 虚拟线程默认 1.0 核即可流畅承载全部 4 个业务域）。"
  type        = number
  default     = 1.0
}

// 单实例 FC 3.0 容器内存上限（单位 MB，默认 `1024`）；配合 `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75.0` 控制 JVM 堆。
variable "fc_memory_mb" {
  description = "模块化单体 FC 3.0 容器实例内存大小（MB，默认 1024MB 兼顾 JVM 25 + CDS 与 4 大模块运行余量；若切换 GraalVM Native 可调回 512MB）。"
  type        = number
  default     = 1024
}

// 单个 FC 3.0 容器实例并发承载的 HTTP 请求上限（默认 20，充分发挥 Java 25 虚拟线程高并发优势，减少重复扩容实例）。
variable "fc_instance_concurrency" {
  description = "单个 FC 3.0 容器实例最大并发 HTTP 请求数（Java 25 虚拟线程 + Tomcat 可轻松扛住单实例高并发，大幅省实例费）。"
  type        = number
  default     = 20
}

// 单次 HTTP 请求执行超时上限（秒，默认 60 秒以覆盖 AI 数字分身外部大模型推理延迟）。
variable "fc_timeout_seconds" {
  description = "单次 HTTP 请求最长执行超时时间（秒），给 AI 数字分身大模型回复留足等待窗口。"
  type        = number
  default     = 60
}

// 可选：绑定到 FC 3.0 的统一 API 自定义域名（国内使用需完成工信部 ICP 备案；留空时不创建自定义域名资源）。
variable "fc_custom_domain" {
  description = "可选：绑定到阿里云 FC 3.0 的后端统一 API 自定义域名（例如 `api.example.cn`，国内需已完成 ICP 备案；留空则不创建自定义域名，直接使用 FC HTTP 触发器地址）。"
  type        = string
  default     = ""
}

// 浏览器跨域允许来源白名单；被 `services.tf` 注入容器 `CORS_ALLOWED_ORIGINS`，由 `sp_lib_config` 读取。
variable "cors_allowed_origins" {
  description = "允许浏览器跨域访问 `/api/**` 的前端正式域名列表（英文逗号分隔，将注入单体函数 `sp-app-flsp-jpa` 的 CORS_ALLOWED_ORIGINS）。"
  type        = string
  default     = "https://eneisyou.me,https://*.eneisyou.me,http://localhost:*"
}

// Thymeleaf 管理后台登录账号；被 `services.tf` 注入 `ADMIN_USERNAME`，由 `sp_app_flsp_jpa/src/main/resources/application.yaml` 读取。
variable "admin_username" {
  description = "Thymeleaf SSR 管理后台登录用户名（注入 ADMIN_USERNAME）。"
  type        = string
  default     = "admin"
}

// Thymeleaf 管理后台登录密码（`sensitive = true` 屏蔽终端明文打印）；被 `services.tf` 注入 `ADMIN_PASSWORD`。
variable "admin_password" {
  description = "Thymeleaf SSR 管理后台登录密码（请通过本地 terraform.tfvars 或环境变量 TF_VAR_admin_password 传入强口令）。"
  type        = string
  sensitive   = true
  default     = "change-me-in-tfvars"
}

// EventBridge HTTP Push 入站校验令牌（`sensitive = true`）；留空时由 `services.tf` 生成 32 位随机口令，
// 同时注入容器 `EVENT_PUSH_TOKEN`（由 `EventPushGuard` 校验）并拼入 `messaging.tf` 的推送目标 URL。
variable "event_push_token" {
  description = "保护 `/internal/events/**` 入站 HTTP Push 端点的共享令牌；留空时由 Terraform 自动生成 32 位随机口令。"
  type        = string
  sensitive   = true
  default     = ""
}

// 阿里云 EventBridge HTTP 自定义事件源 Webhook 推送地址（`sensitive = true`）；被 `services.tf` 注入
// `ALIYUN_EVENTBRIDGE_WEBHOOK_URL`，由 `sp_lib_config/.../messaging/AliyunEventBridgeHttpEventPublisher.java` 读取发送事件。
variable "eventbridge_webhook_url" {
  description = "可选：EventBridge HTTP 自定义事件源 Webhook 地址（首次 apply 建好事件源后从控制台填入，或通过环境变量注入到单体函数的 ALIYUN_EVENTBRIDGE_WEBHOOK_URL）。"
  type        = string
  sensitive   = true
  default     = ""
}

// ------------------------------------------------------------------------------
// 【分区】五、RDS PostgreSQL 与 Tair/Redis 托管/外置双模式配置（被 `network_and_data.tf` 读取）
// ------------------------------------------------------------------------------

// 是否创建阿里云托管 RDS PostgreSQL（`network_and_data.tf` 创建引擎版本 `16.0`，开启后自动连带创建 VPC/VSwitch/SG）。
variable "enable_managed_postgres" {
  description = "是否由 Terraform 创建阿里云托管 RDS PostgreSQL 16/17（默认 false 防产生月费；开启 true 后自动建 VPC、RDS、数据库、账号并注入 FC 3.0 环境变量）。"
  type        = bool
  default     = false
}

// 阿里云 RDS PostgreSQL 实例规格（仅 `enable_managed_postgres = true` 时生效）。
variable "postgres_instance_type" {
  description = "阿里云 RDS PostgreSQL 实例规格（仅在 enable_managed_postgres=true 时生效，请按目标地域可用规格微调）。"
  type        = string
  default     = "pg.n2.2c.1m"
}

// 阿里云 RDS PostgreSQL 存储空间大小（单位 GB）。
variable "postgres_storage_gb" {
  description = "阿里云 RDS PostgreSQL 磁盘空间（GB）。"
  type        = number
  default     = 20
}

// 托管 RDS 内自动创建的逻辑数据库名（单体启动时 Liquibase 自动幂等创建 `resume` / `visitor` / `twin` 三个 Schema，
// 也可手动运行 `docker/postgres/init-schemas.sql` 预先初始化）。
variable "postgres_db_name" {
  description = "托管 RDS 中自动创建的逻辑数据库名（建完后执行一次 docker/postgres/init-schemas.sql 创建 resume/visitor Schema）。"
  type        = string
  default     = "eneisyou_db"
}

// 托管 RDS 高权限账号名（阿里云要求小写字母开头，仅含小写字母/数字/下划线）。
variable "postgres_username" {
  description = "托管 RDS 数据库账号名（阿里云要求小写字母开头）。"
  type        = string
  default     = "eneisyou"
}

// 托管 RDS 数据库密码（`sensitive = true`；留空时由 `network_and_data.tf` 自动生成 20 位含大小写与数字的强密码）。
variable "postgres_password" {
  description = "托管 RDS 数据库密码（留空时由 Terraform 自动生成含大小写数字的强密码）。"
  type        = string
  sensitive   = true
  default     = ""
}

// 外置 PostgreSQL 主机名（仅 `enable_managed_postgres = false` 时生效）。
variable "external_postgres_host" {
  description = "当 enable_managed_postgres=false 时使用的外置 PostgreSQL 主机；留空时退回默认占位。"
  type        = string
  default     = ""
}

// 外置 PostgreSQL 端口（默认 5432）。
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

// 外置 PostgreSQL JDBC 连接串 `sslmode` 参数。
variable "external_postgres_sslmode" {
  description = "外置 PostgreSQL JDBC sslmode 参数。"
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
  description = "外置 PostgreSQL 密码。"
  type        = string
  sensitive   = true
  default     = ""
}

// 是否创建阿里云托管 Tair/Redis 7 实例（开启后 `network_and_data.tf` 向单体函数 `sp-app-flsp-jpa`
// 注入 `SPRING_CACHE_TYPE=redis`、`TWIN_REDIS_ENABLED=true`、`MANAGEMENT_HEALTH_REDIS_ENABLED=true` 与内网连接参数）。
variable "enable_managed_redis" {
  description = "是否由 Terraform 创建阿里云托管 Tair/Redis 实例（默认 false 防月费；开启 true 后自动开启密码认证并向简历与 AI 服务注入连接信息）。"
  type        = bool
  default     = false
}

// 阿里云托管 Redis 实例规格码（仅 `enable_managed_redis = true` 时生效）。
variable "redis_instance_class" {
  description = "阿里云托管 Redis 实例规格（仅在 enable_managed_redis=true 时生效，社区版单副本 256MB 起步）。"
  type        = string
  default     = "redis.master.small.default"
}

// 阿里云托管 Redis 访问密码（`sensitive = true`；留空时由 `network_and_data.tf` 自动生成 20 位强密码）。
variable "redis_password" {
  description = "阿里云托管 Redis 访问密码（留空时由 Terraform 自动生成强密码）。"
  type        = string
  sensitive   = true
  default     = ""
}

// 外置 Redis 主机名；留空且未开托管 Redis 时，`network_and_data.tf` 自动切回 `simple` 内存缓存并排除 Redis Session。
variable "external_redis_host" {
  description = "当 enable_managed_redis=false 时使用的外置 Redis 主机；留空时单体应用自动降级为内存缓存与本地会话模式。"
  type        = string
  default     = ""
}

// 外置 Redis 端口（默认 6379）。
variable "external_redis_port" {
  description = "外置 Redis 端口，默认 6379。"
  type        = number
  default     = 6379
}

// 外置 Redis 用户名（Redis 6+ ACL 填写，传统密码模式留空）。
variable "external_redis_username" {
  description = "外置 Redis 用户名（无 ACL 留空）。"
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

// 外置 Redis 是否开启 TLS/SSL 加密连接（映射注入 `SPRING_DATA_REDIS_SSL_ENABLED`）。
variable "external_redis_ssl_enabled" {
  description = "外置 Redis 是否启用 TLS 加密。"
  type        = bool
  default     = true
}

// ------------------------------------------------------------------------------
// 【分区】六、前端阿里云 CDN 加速域名可选开关（被 `frontend_cdn.tf` 与 `outputs.tf` 读取）
// ------------------------------------------------------------------------------

// 是否为 `var.frontend_cdn_domains` 中填写的域名创建阿里云国内 CDN 加速域名（`scope = "domestic"` 要求域名已完成 ICP 备案）。
variable "enable_aliyun_cdn" {
  description = "是否为已配置的 frontend_cdn_domains 自动创建阿里云 CDN 加速域名（默认 false；国内加速必须确保域名已完成工信部 ICP 备案）。"
  type        = bool
  default     = false
}

// 应用目录名到 CDN 加速域名的映射表（键需属于 `var.enabled_frontends`）；输出后会经 `outputs.tf` 写入 `ALI_CDN_DOMAIN_*`。
variable "frontend_cdn_domains" {
  description = "各 Flutter Web 应用对应的阿里云 CDN 加速域名映射（如 `fl_app_client_riverpod = \"www.example.cn\"`），仅在 enable_aliyun_cdn=true 且填入域名时创建。"
  type        = map(string)
  default     = {}
}
