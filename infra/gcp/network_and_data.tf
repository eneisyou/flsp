// ==============================================================================
// 【文件定位】谷歌云内网 VPC 与可选托管 PostgreSQL / Redis 编排（infra/gcp/network_and_data.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 私有网络、托管数据库、托管缓存与环境变量路由层。
// - 【作用与原理】
//   通过 `var.enable_managed_postgres` 与 `var.enable_managed_redis` 两个默认关闭的布尔开关，
//   支持在「零云库月费外置免费库模式」与「GCP 原生全托管私有内网模式」之间无缝切换：
//   1. `enable_managed_postgres = true`：创建 VPC、子网、私有服务访问（PSA）对等连接与纯内网
//      Cloud SQL for PostgreSQL 17（禁用公网 IPv4，由 Cloud Run 通过 Direct VPC Egress 直连，
//      无需在 Java 应用里引入 Cloud SQL Socket Connector 依赖）；
//   2. `enable_managed_redis = true`：在同一私有 VPC 内创建开启 AUTH 认证的 Memorystore for Redis 7，
//      自动输出 `SPRING_CACHE_TYPE=redis`、`TWIN_REDIS_ENABLED=true`、`MANAGEMENT_HEALTH_REDIS_ENABLED=true`
//      及完整连接参数（同时启用简历缓存、AI 数字分身多轮记忆与 Spring Session 共享登录态）；
//   3. 双开关均保持默认 `false` 时：零 VPC/数据库/缓存资源创建，改用 `var.external_*` 外部连接参数；
//      若外置 Redis 也留空，则自动输出 `SPRING_CACHE_TYPE=simple`、`TWIN_REDIS_ENABLED=false` 并通过
//      `SPRING_AUTOCONFIGURE_EXCLUDE` 排除 Redis Session 自动装配，使单体退回单实例内存模式且不报错。
// - 【调用链路】
//   * 变量输入：`infra/gcp/variables.tf` 分区五；
//   * 下游消费：`infra/gcp/services.tf` 消费 `local.use_private_vpc`、`local.pg_*`、`local.common_redis_env`
//     以及 `google_compute_network.main` / `google_compute_subnetwork.main`；
//   * 对外展示：`infra/gcp/outputs.tf` 输出托管实例内网 IP 与开关状态。
// - 【避坑提醒】
//   `sp_app_flsp_mybatis` 启动时 Liquibase 总清册会自动幂等执行 `CREATE SCHEMA IF NOT EXISTS resume / visitor / twin`
//   并初始化全部数据表；仓库中的 `docker/postgres/init-schemas.sql` 亦可用于建库后手动预初始化 Schema。
// ==============================================================================

locals {
  // 只要开启托管 PostgreSQL 或托管 Redis 中的任意一项，就必须创建私有 VPC 与 PSA 对等网络供内网直连。
  use_private_vpc = var.enable_managed_postgres || var.enable_managed_redis
}

// ------------------------------------------------------------------------------
// 【分区】一、按需创建私有 VPC 与 Private Service Access（PSA）
// ------------------------------------------------------------------------------

// 自定义模式 VPC 网络（`auto_create_subnetworks = false` 关闭全部 30+ 地域自动建子网，保持网络结构干净）。
resource "google_compute_network" "main" {
  // 通过 `count` 实现条件创建：未开托管数据服务时为 `0`（不建任何网络资源）。
  count = local.use_private_vpc ? 1 : 0

  name                    = "${var.resource_prefix}-${var.env}-vpc"
  auto_create_subnetworks = false

  depends_on = [google_project_service.enabled_apis]
}

// 位于 `var.region` 的业务子网（`/20` 提供 4096 个私有 IP，供 Cloud Run Direct VPC Egress 挂载网卡）。
resource "google_compute_subnetwork" "main" {
  count = local.use_private_vpc ? 1 : 0

  name          = "${var.resource_prefix}-${var.env}-subnet"
  ip_cidr_range = "10.20.0.0/20"
  region        = var.region
  network       = google_compute_network.main[0].id
  // 允许无公网 IP 的私有子网实例经内网路由访问谷歌云自身 API（如 Pub/Sub、Secret Manager）。
  private_ip_google_access = true
}

// 为谷歌云托管服务（Cloud SQL / Memorystore）预留一段 `/16` 内部网段，用于 VPC Peering 私有地址分配。
resource "google_compute_global_address" "private_service_range" {
  count = local.use_private_vpc ? 1 : 0

  name          = "${var.resource_prefix}-${var.env}-psa-range"
  purpose       = "VPC_PEERING"
  address_type  = "INTERNAL"
  prefix_length = 16
  network       = google_compute_network.main[0].id
}

// 建立本 VPC 到谷歌云服务生产方网络 `servicenetworking.googleapis.com` 的私有对等连接（PSA）。
resource "google_service_networking_connection" "private_vpc_connection" {
  count = local.use_private_vpc ? 1 : 0

  network                 = google_compute_network.main[0].id
  service                 = "servicenetworking.googleapis.com"
  reserved_peering_ranges = [google_compute_global_address.private_service_range[0].name]

  depends_on = [google_project_service.enabled_apis]
}

// ------------------------------------------------------------------------------
// 【分区】二、可选云托管 PostgreSQL 17（Cloud SQL，默认关闭避免固定月费）
// ------------------------------------------------------------------------------

// 仅当开启托管 PG 且未手工指定 `var.postgres_password` 时，自动生成 24 位不含特殊字符的强密码（避免 JDBC URL 转义问题）。
resource "random_password" "managed_postgres" {
  count = var.enable_managed_postgres && var.postgres_password == "" ? 1 : 0

  length  = 24
  special = false
}

locals {
  // 计算最终生效的托管数据库密码：优先采用用户输入，未填则取上方随机密码；关闭托管时为空串。
  managed_postgres_password = var.enable_managed_postgres ? (
    var.postgres_password != "" ? var.postgres_password : random_password.managed_postgres[0].result
  ) : ""
}

// GCP 托管 Cloud SQL for PostgreSQL 17 实例（纯私有 IP、单可用区低成本规格、磁盘自动扩容与每日自动备份）。
resource "google_sql_database_instance" "postgres" {
  count = var.enable_managed_postgres ? 1 : 0

  name                = "${var.resource_prefix}-${var.env}-pg17"
  database_version    = "POSTGRES_17"
  region              = var.region
  deletion_protection = var.deletion_protection

  settings {
    // 默认 `db-f1-micro` 控制费用，正式生产可在 `terraform.tfvars` 中升级机型。
    tier = var.postgres_tier
    // 单可用区部署降低月费；高可用场景可改为 `"REGIONAL"`。
    availability_type = "ZONAL"
    // 随数据量增长自动扩展磁盘容量，防止日志或留言表写满导致写入失败。
    disk_autoresize = true
    disk_size       = 10

    ip_configuration {
      // 关闭公网 IPv4，彻底杜绝数据库端口直接暴露在公网遭受暴力破解。
      ipv4_enabled    = false
      private_network = google_compute_network.main[0].id
    }

    backup_configuration {
      // 开启托管自动每日快照备份，降低运维误操作数据丢失风险。
      enabled = true
    }
  }

  // 必须等 PSA 私有对等连接就绪后才能为 Cloud SQL 分配私有内网 IP。
  depends_on = [google_service_networking_connection.private_vpc_connection]
}

// 在上述 Cloud SQL 实例中创建应用共享逻辑数据库（内部按 `resume` / `visitor` / `twin` 拆分为独立 Schema）。
resource "google_sql_database" "app_db" {
  count = var.enable_managed_postgres ? 1 : 0

  name     = var.postgres_db_name
  instance = google_sql_database_instance.postgres[0].name
}

// 在上述 Cloud SQL 实例中创建业务应用专用数据库登录用户。
resource "google_sql_user" "app_user" {
  count = var.enable_managed_postgres ? 1 : 0

  name     = var.postgres_username
  instance = google_sql_database_instance.postgres[0].name
  password = local.managed_postgres_password
}

// ------------------------------------------------------------------------------
// 【分区】三、可选云托管 Redis 7（Memorystore，默认关闭避免固定月费）
// ------------------------------------------------------------------------------

// GCP 托管 Memorystore for Redis 7 实例（挂在同一 VPC 下通过 PSA 内网直连，开启密码认证 AUTH）。
resource "google_redis_instance" "redis" {
  count = var.enable_managed_redis ? 1 : 0

  name           = "${var.resource_prefix}-${var.env}-redis"
  tier           = "BASIC"
  memory_size_gb = var.redis_memory_size_gb
  region         = var.region
  redis_version  = "REDIS_7_0"
  // 绑定至同一私有 VPC，并启用 PSA 私有服务访问连接模式。
  authorized_network = google_compute_network.main[0].id
  connect_mode       = "PRIVATE_SERVICE_ACCESS"
  // 开启 Redis AUTH 密码认证，生成随机认证串可通过 `google_redis_instance.redis[0].auth_string` 读取。
  auth_enabled = true

  depends_on = [google_service_networking_connection.private_vpc_connection]
}

// ------------------------------------------------------------------------------
// 【分区】四、自动路由数据库与 Redis 环境变量（托管 / 外置 / 内存降级三态统一输出给 `services.tf`）
// ------------------------------------------------------------------------------

locals {
  // PostgreSQL 连接参数路由：开启托管时直连 Cloud SQL 私有内网 IP（免 SSL 参数），否则透传外置 PG 连接参数。
  pg_host     = var.enable_managed_postgres ? google_sql_database_instance.postgres[0].private_ip_address : var.external_postgres_host
  pg_port     = var.enable_managed_postgres ? 5432 : var.external_postgres_port
  pg_db       = var.enable_managed_postgres ? var.postgres_db_name : var.external_postgres_db
  pg_username = var.enable_managed_postgres ? var.postgres_username : var.external_postgres_username
  pg_password = var.enable_managed_postgres ? local.managed_postgres_password : var.external_postgres_password
  pg_ssl_q    = var.enable_managed_postgres ? "" : "?sslmode=${var.external_postgres_sslmode}"

  // Redis 连接参数路由：判断是否启用了托管 Redis 或填写了外置 Redis 主机。
  redis_configured = var.enable_managed_redis || var.external_redis_host != ""
  redis_host       = var.enable_managed_redis ? google_redis_instance.redis[0].host : var.external_redis_host
  redis_port       = var.enable_managed_redis ? tostring(google_redis_instance.redis[0].port) : tostring(var.external_redis_port)
  // Memorystore AUTH 不使用 ACL 用户名（留空），外置 Redis 6+（如 Upstash）可按需填写用户名。
  redis_username = var.enable_managed_redis ? "" : var.external_redis_username
  redis_password = var.enable_managed_redis ? google_redis_instance.redis[0].auth_string : var.external_redis_password
  // 内网 Memorystore 默认关闭 TLS（`"false"`），公网外置 Redis 按 `var.external_redis_ssl_enabled` 控制（默认 `"true"`）。
  redis_ssl = var.enable_managed_redis ? "false" : tostring(var.external_redis_ssl_enabled)

  // 汇总注入 `sp-app-flsp-mybatis` 容器的 Redis 相关环境变量（供 `sp_app_flsp_mybatis/src/main/resources/application.yaml` 读取）：
  // - 已配置 Redis：开启 Spring Cache Redis、AI 数字分身 Redis 会话持久化、Actuator Redis 健康检查与 Spring Session Redis；
  // - 未配置 Redis：自动回落为 `simple` 内存缓存、关闭 AI Redis 会话与 Redis 健康探测，并排除 Redis Session 自动装配防止启动报错。
  common_redis_env = local.redis_configured ? {
    SPRING_CACHE_TYPE               = "redis"
    TWIN_REDIS_ENABLED              = "true"
    MANAGEMENT_HEALTH_REDIS_ENABLED = "true"
    SPRING_DATA_REDIS_HOST          = local.redis_host
    SPRING_DATA_REDIS_PORT          = local.redis_port
    SPRING_DATA_REDIS_USERNAME      = local.redis_username
    SPRING_DATA_REDIS_PASSWORD      = local.redis_password
    SPRING_DATA_REDIS_SSL_ENABLED   = local.redis_ssl
    } : {
    SPRING_CACHE_TYPE               = "simple"
    TWIN_REDIS_ENABLED              = "false"
    MANAGEMENT_HEALTH_REDIS_ENABLED = "false"
    SPRING_AUTOCONFIGURE_EXCLUDE    = "org.springframework.boot.session.data.redis.autoconfigure.RedisSessionAutoConfiguration,org.springframework.boot.session.autoconfigure.SessionAutoConfiguration"
  }
}
