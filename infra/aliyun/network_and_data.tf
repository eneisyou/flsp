// ==============================================================================
// 【文件定位】阿里云按需 VPC 与可选托管 RDS PostgreSQL / Redis 编排（infra/aliyun/network_and_data.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 网络与可选数据底座。
// - 【作用与原理】
//   与 `infra/gcp/network_and_data.tf` 100% 镜像对称：
//   1. 仅当 `enable_managed_postgres = true` 或 `enable_managed_redis = true` 时才自动创建专有网络 VPC、
//      可用区交换机 VSwitch 与安全组，避免在“零成本纯 FC 3.0 + 外置免费库”模式下创建多余网络资源；
//   2. 开启 `enable_managed_postgres = true`：创建阿里云 RDS PostgreSQL + `eneisyou_db` 数据库 + `alicloud_rds_account`
//      高权限账号，并把内网连接串自动注入到模块化单体 FC 3.0 函数；
//   3. 开启 `enable_managed_redis = true`：创建阿里云托管 Redis（Tair 社区版）并把内网地址、密码以及
//      `SPRING_CACHE_TYPE=redis` / `TWIN_REDIS_ENABLED=true` / `MANAGEMENT_HEALTH_REDIS_ENABLED=true` 注入到单体函数（同时激活 Spring Session）。
// - 【避坑提醒】
//   1. 模块化单体启动时 Liquibase 已自动幂等执行 `CREATE SCHEMA IF NOT EXISTS resume / visitor / twin` 与全量建表，
//      亦可通过 DMS 或 psql 手动执行 `docker/postgres/init-schemas.sql` 预先建好 Schema；
//   2. 使用 `alicloud_rds_account` 替代已废弃的 `alicloud_db_account`，紧跟新版 Provider 规范。
// ==============================================================================

data "alicloud_caller_identity" "current" {}

data "alicloud_zones" "default" {
  available_resource_creation = "VSwitch"
}

locals {
  use_private_vpc = var.enable_managed_postgres || var.enable_managed_redis
}

// ------------------------------------------------------------------------------
// 【分区】一、按需创建专有网络 VPC、交换机 VSwitch 与安全组
// ------------------------------------------------------------------------------

resource "alicloud_vpc" "main" {
  count = local.use_private_vpc ? 1 : 0

  vpc_name   = "${var.resource_prefix}-${var.env}-vpc"
  cidr_block = "10.30.0.0/16"
}

resource "alicloud_vswitch" "main" {
  count = local.use_private_vpc ? 1 : 0

  vswitch_name = "${var.resource_prefix}-${var.env}-vsw"
  vpc_id       = alicloud_vpc.main[0].id
  cidr_block   = "10.30.1.0/24"
  zone_id      = data.alicloud_zones.default.zones[0].id
}

resource "alicloud_security_group" "main" {
  count = local.use_private_vpc ? 1 : 0

  security_group_name = "${var.resource_prefix}-${var.env}-sg"
  vpc_id              = alicloud_vpc.main[0].id
  description         = "供阿里云函数计算 FC 3.0 内网访问托管 RDS PostgreSQL 与 Redis。"
}

// ------------------------------------------------------------------------------
// 【分区】二、可选托管 RDS PostgreSQL（默认关闭防产生月费）
// ------------------------------------------------------------------------------

resource "random_password" "managed_postgres" {
  count = var.enable_managed_postgres && var.postgres_password == "" ? 1 : 0

  length      = 20
  min_upper   = 2
  min_lower   = 2
  min_numeric = 2
  special     = false
}

locals {
  managed_postgres_password = var.enable_managed_postgres ? (
    var.postgres_password != "" ? var.postgres_password : random_password.managed_postgres[0].result
  ) : ""
}

resource "alicloud_db_instance" "postgres" {
  count = var.enable_managed_postgres ? 1 : 0

  engine               = "PostgreSQL"
  engine_version       = "16.0"
  instance_type        = var.postgres_instance_type
  instance_storage     = var.postgres_storage_gb
  instance_charge_type = "Postpaid"
  instance_name        = "${var.resource_prefix}-${var.env}-pg"
  vswitch_id           = alicloud_vswitch.main[0].id
  security_ips         = ["10.30.0.0/16"]
}

resource "alicloud_rds_account" "app_user" {
  count = var.enable_managed_postgres ? 1 : 0

  db_instance_id   = alicloud_db_instance.postgres[0].id
  account_name     = var.postgres_username
  account_password = local.managed_postgres_password
  account_type     = "Super"
}

resource "alicloud_db_database" "app_db" {
  count = var.enable_managed_postgres ? 1 : 0

  instance_id   = alicloud_db_instance.postgres[0].id
  name          = var.postgres_db_name
  character_set = "UTF8"

  depends_on = [alicloud_rds_account.app_user]
}

// ------------------------------------------------------------------------------
// 【分区】三、可选托管 Redis / Tair（默认关闭防产生月费）
// ------------------------------------------------------------------------------

resource "random_password" "managed_redis" {
  count = var.enable_managed_redis && var.redis_password == "" ? 1 : 0

  length      = 20
  min_upper   = 2
  min_lower   = 2
  min_numeric = 2
  special     = false
}

locals {
  managed_redis_password = var.enable_managed_redis ? (
    var.redis_password != "" ? var.redis_password : random_password.managed_redis[0].result
  ) : ""
}

resource "alicloud_kvstore_instance" "redis" {
  count = var.enable_managed_redis ? 1 : 0

  db_instance_name = "${var.resource_prefix}-${var.env}-redis"
  instance_type    = "Redis"
  engine_version   = "7.0"
  instance_class   = var.redis_instance_class
  payment_type     = "PostPaid"
  vswitch_id       = alicloud_vswitch.main[0].id
  password         = local.managed_redis_password
  security_ips     = ["10.30.0.0/16"]
}

// ------------------------------------------------------------------------------
// 【分区】四、自动汇总最终注入 FC 3.0 函数的数据库与 Redis 环境变量
// ------------------------------------------------------------------------------

locals {
  pg_host     = var.enable_managed_postgres ? alicloud_db_instance.postgres[0].connection_string : var.external_postgres_host
  pg_port     = var.enable_managed_postgres ? 5432 : var.external_postgres_port
  pg_db       = var.enable_managed_postgres ? var.postgres_db_name : var.external_postgres_db
  pg_username = var.enable_managed_postgres ? var.postgres_username : var.external_postgres_username
  pg_password = var.enable_managed_postgres ? local.managed_postgres_password : var.external_postgres_password
  pg_ssl_q    = var.enable_managed_postgres ? "" : "?sslmode=${var.external_postgres_sslmode}"

  redis_configured = var.enable_managed_redis || var.external_redis_host != ""
  redis_host       = var.enable_managed_redis ? alicloud_kvstore_instance.redis[0].connection_domain : var.external_redis_host
  redis_port       = var.enable_managed_redis ? tostring(alicloud_kvstore_instance.redis[0].port) : tostring(var.external_redis_port)
  redis_username   = var.enable_managed_redis ? "" : var.external_redis_username
  redis_password   = var.enable_managed_redis ? local.managed_redis_password : var.external_redis_password
  redis_ssl        = var.enable_managed_redis ? "false" : tostring(var.external_redis_ssl_enabled)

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
