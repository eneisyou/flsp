// ==============================================================================
// 【文件定位】谷歌云内网 VPC 与可选托管 PostgreSQL / Redis 编排（infra/gcp/network_and_data.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 网络与可选数据底座。
// - 【作用与原理】
//   本文件通过两个默认关闭的开关实现「零成本省钱模式 ↔ 企业级全托管数据底座」一键切换：
//   1. `enable_managed_postgres = true`：自动创建 VPC + 私有服务访问（PSA）+ Cloud SQL for PostgreSQL 17
//      （纯内网私有 IP，Cloud Run 通过原生 Direct VPC Egress 直连，**无需在 Java 中引入 Cloud SQL Socket 依赖**，
//      100% 保持 GraalVM 原生镜像轻量化）；
//   2. `enable_managed_redis = true`：在同一私有 VPC 内创建 Memorystore for Redis 7（开启密码认证 AUTH），
//      并自动向模块化单体注入 `SPRING_CACHE_TYPE=redis`、`TWIN_REDIS_ENABLED=true`、`MANAGEMENT_HEALTH_REDIS_ENABLED=true`（同时激活 Spring Session Data Redis）；
//   3. 两个开关都保持默认 `false` 时：不建任何按小时计费的 VPC/数据库/缓存资源，直接透传 `external_*` 外部免费库
//      连接参数（如 Neon PostgreSQL / Upstash Redis，或 Redis 留空并自动排除 Redis Spring Session 走内存降级）。
// - 【避坑提醒】
//   模块化单体启动时 Liquibase 已自动幂等执行 `CREATE SCHEMA IF NOT EXISTS resume / visitor / twin` 与全量建表，
//   仓库中的 `docker/postgres/init-schemas.sql` 亦可用于建库后手动预初始化。
// ==============================================================================

locals {
  use_private_vpc = var.enable_managed_postgres || var.enable_managed_redis
}

// ------------------------------------------------------------------------------
// 【分区】一、按需创建私有 VPC 与 Private Service Access（供 Cloud SQL / Memorystore 内网直连）
// ------------------------------------------------------------------------------

resource "google_compute_network" "main" {
  count = local.use_private_vpc ? 1 : 0

  name                    = "${var.resource_prefix}-${var.env}-vpc"
  auto_create_subnetworks = false

  depends_on = [google_project_service.enabled_apis]
}

resource "google_compute_subnetwork" "main" {
  count = local.use_private_vpc ? 1 : 0

  name                     = "${var.resource_prefix}-${var.env}-subnet"
  ip_cidr_range            = "10.20.0.0/20"
  region                   = var.region
  network                  = google_compute_network.main[0].id
  private_ip_google_access = true
}

resource "google_compute_global_address" "private_service_range" {
  count = local.use_private_vpc ? 1 : 0

  name          = "${var.resource_prefix}-${var.env}-psa-range"
  purpose       = "VPC_PEERING"
  address_type  = "INTERNAL"
  prefix_length = 16
  network       = google_compute_network.main[0].id
}

resource "google_service_networking_connection" "private_vpc_connection" {
  count = local.use_private_vpc ? 1 : 0

  network                 = google_compute_network.main[0].id
  service                 = "servicenetworking.googleapis.com"
  reserved_peering_ranges = [google_compute_global_address.private_service_range[0].name]

  depends_on = [google_project_service.enabled_apis]
}

// ------------------------------------------------------------------------------
// 【分区】二、可选云托管 PostgreSQL 17（Cloud SQL，默认关闭防产生月费）
// ------------------------------------------------------------------------------

resource "random_password" "managed_postgres" {
  count = var.enable_managed_postgres && var.postgres_password == "" ? 1 : 0

  length  = 24
  special = false
}

locals {
  managed_postgres_password = var.enable_managed_postgres ? (
    var.postgres_password != "" ? var.postgres_password : random_password.managed_postgres[0].result
  ) : ""
}

resource "google_sql_database_instance" "postgres" {
  count = var.enable_managed_postgres ? 1 : 0

  name                = "${var.resource_prefix}-${var.env}-pg17"
  database_version    = "POSTGRES_17"
  region              = var.region
  deletion_protection = var.deletion_protection

  settings {
    tier              = var.postgres_tier
    availability_type = "ZONAL"
    disk_autoresize   = true
    disk_size         = 10

    ip_configuration {
      ipv4_enabled    = false
      private_network = google_compute_network.main[0].id
    }

    backup_configuration {
      enabled = true
    }
  }

  depends_on = [google_service_networking_connection.private_vpc_connection]
}

resource "google_sql_database" "app_db" {
  count = var.enable_managed_postgres ? 1 : 0

  name     = var.postgres_db_name
  instance = google_sql_database_instance.postgres[0].name
}

resource "google_sql_user" "app_user" {
  count = var.enable_managed_postgres ? 1 : 0

  name     = var.postgres_username
  instance = google_sql_database_instance.postgres[0].name
  password = local.managed_postgres_password
}

// ------------------------------------------------------------------------------
// 【分区】三、可选云托管 Redis 7（Memorystore，默认关闭防产生月费）
// ------------------------------------------------------------------------------

resource "google_redis_instance" "redis" {
  count = var.enable_managed_redis ? 1 : 0

  name               = "${var.resource_prefix}-${var.env}-redis"
  tier               = "BASIC"
  memory_size_gb     = var.redis_memory_size_gb
  region             = var.region
  redis_version      = "REDIS_7_0"
  authorized_network = google_compute_network.main[0].id
  connect_mode       = "PRIVATE_SERVICE_ACCESS"
  auth_enabled       = true

  depends_on = [google_service_networking_connection.private_vpc_connection]
}

// ------------------------------------------------------------------------------
// 【分区】四、自动汇总最终注入模块化单体容器的数据库与 Redis 环境变量（托管 / 外置 / 降级自动切换）
// ------------------------------------------------------------------------------

locals {
  pg_host     = var.enable_managed_postgres ? google_sql_database_instance.postgres[0].private_ip_address : var.external_postgres_host
  pg_port     = var.enable_managed_postgres ? 5432 : var.external_postgres_port
  pg_db       = var.enable_managed_postgres ? var.postgres_db_name : var.external_postgres_db
  pg_username = var.enable_managed_postgres ? var.postgres_username : var.external_postgres_username
  pg_password = var.enable_managed_postgres ? local.managed_postgres_password : var.external_postgres_password
  pg_ssl_q    = var.enable_managed_postgres ? "" : "?sslmode=${var.external_postgres_sslmode}"

  redis_configured = var.enable_managed_redis || var.external_redis_host != ""
  redis_host       = var.enable_managed_redis ? google_redis_instance.redis[0].host : var.external_redis_host
  redis_port       = var.enable_managed_redis ? tostring(google_redis_instance.redis[0].port) : tostring(var.external_redis_port)
  redis_username   = var.enable_managed_redis ? "" : var.external_redis_username
  redis_password   = var.enable_managed_redis ? google_redis_instance.redis[0].auth_string : var.external_redis_password
  redis_ssl        = var.enable_managed_redis ? "false" : tostring(var.external_redis_ssl_enabled)

  // 仅当真正接通了云托管 Redis 或外置 Redis 时才开启 Redis 缓存、AI 会话与 Spring Session；否则自动排除 Redis Session 降级为内存模式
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
