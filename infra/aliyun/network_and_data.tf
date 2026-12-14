// ==============================================================================
// 【文件定位】阿里云按需 VPC 与可选托管 RDS PostgreSQL / Redis 编排（infra/aliyun/network_and_data.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 私有专有网络、托管数据库、托管缓存与环境变量路由层。
// - 【作用与原理】
//   与谷歌云 `infra/gcp/network_and_data.tf` 保持完全对称的条件创建与三态环境变量路由：
//   1. 仅当 `var.enable_managed_postgres` 或 `var.enable_managed_redis` 任意一项为 `true` 时，
//      才创建专有网络 VPC（`10.30.0.0/16`）、交换机 VSwitch（`10.30.1.0/24`）与安全组；
//   2. 开启 `enable_managed_postgres = true`：创建按量付费阿里云 RDS PostgreSQL（引擎版本 `16.0`）、
//      高权限账号 `alicloud_rds_account` 与 UTF8 逻辑库 `eneisyou_db`，白名单仅放行本 VPC 网段；
//   3. 开启 `enable_managed_redis = true`：在同一交换机下创建按量付费阿里云 Redis 7.0 实例并开启密码认证，
//      同时向 FC 3.0 函数注入 `SPRING_CACHE_TYPE=redis`、`TWIN_REDIS_ENABLED=true` 与 `MANAGEMENT_HEALTH_REDIS_ENABLED=true`；
//   4. 双开关保持 `false` 且外置 Redis 主机留空时，自动输出 `SPRING_CACHE_TYPE=simple` 与
//      `SPRING_AUTOCONFIGURE_EXCLUDE` 排除 Redis Session，使 `sp-app-flsp-jpa` 平滑降级单实例内存模式。
// - 【调用链路】
//   * 变量输入：`infra/aliyun/variables.tf` 分区五；
//   * 数据源复用：`data.alicloud_caller_identity.current` 同时被 `infra/aliyun/frontend_cdn.tf` 用于提取账号后 6 位防 OSS 重名；
//   * 下游消费：`infra/aliyun/services.tf` 消费 `local.use_private_vpc`、`local.pg_*`、`local.common_redis_env`
//     与 VPC/VSwitch/SG ID；`infra/aliyun/outputs.tf` 输出托管库内网域名。
// - 【避坑提醒】
//   1. `sp_app_flsp_jpa` 启动时 Liquibase 总清册会自动幂等创建 `resume` / `visitor` / `twin` 三个 Schema 并建表，
//      亦可通过阿里云 DMS 或 `psql` 手动运行 `docker/postgres/init-schemas.sql` 预先初始化；
//   2. 采用新版 `alicloud_rds_account` 资源替代已废弃的 `alicloud_db_account`。
// ==============================================================================

// 查询当前执行 Terraform 的阿里云主账号身份信息（`account_id` 供 `frontend_cdn.tf` 拼接全局唯一 OSS 桶名）。
data "alicloud_caller_identity" "current" {}

// 查询当前地域下支持创建 `VSwitch` 的可用区列表，自动选取首个可用区部署交换机与数据实例。
data "alicloud_zones" "default" {
  available_resource_creation = "VSwitch"
}

locals {
  // 只要开启了托管 RDS 或托管 Redis 任一项，就需要建立私有 VPC 供 FC 3.0 内网免公网流量费直连。
  use_private_vpc = var.enable_managed_postgres || var.enable_managed_redis
}

// ------------------------------------------------------------------------------
// 【分区】一、按需创建专有网络 VPC、交换机 VSwitch 与安全组
// ------------------------------------------------------------------------------

// 阿里云专有网络 VPC（网段 `10.30.0.0/16`，与 GCP 私有网段 `10.20.0.0/20` 错开避免未来跨云互通冲突）。
resource "alicloud_vpc" "main" {
  count = local.use_private_vpc ? 1 : 0

  vpc_name   = "${var.resource_prefix}-${var.env}-vpc"
  cidr_block = "10.30.0.0/16"
}

// 位于目标地域首个可用区的子网交换机（`/24` 提供约 250 个内网 IP，供 FC 3.0 弹性网卡、RDS 与 Redis 共用）。
resource "alicloud_vswitch" "main" {
  count = local.use_private_vpc ? 1 : 0

  vswitch_name = "${var.resource_prefix}-${var.env}-vsw"
  vpc_id       = alicloud_vpc.main[0].id
  cidr_block   = "10.30.1.0/24"
  zone_id      = data.alicloud_zones.default.zones[0].id
}

// 供 FC 3.0 函数挂载 VPC 网卡时绑定的安全组（默认允许出方向访问本 VPC 内的 RDS 5432 与 Redis 6379）。
resource "alicloud_security_group" "main" {
  count = local.use_private_vpc ? 1 : 0

  security_group_name = "${var.resource_prefix}-${var.env}-sg"
  vpc_id              = alicloud_vpc.main[0].id
  description         = "供阿里云函数计算 FC 3.0 内网访问托管 RDS PostgreSQL 与 Redis。"
}

// ------------------------------------------------------------------------------
// 【分区】二、可选阿里云托管 RDS PostgreSQL（默认关闭防止按小时固定费用）
// ------------------------------------------------------------------------------

// 仅当开启托管 RDS 且用户未手工填写 `var.postgres_password` 时，自动生成满足阿里云密码复杂度要求的 20 位强密码
//（至少 2 个大写、2 个小写、2 个数字，禁用特殊符号防止 JDBC URL 拼装转义失败）。
resource "random_password" "managed_postgres" {
  count = var.enable_managed_postgres && var.postgres_password == "" ? 1 : 0

  length      = 20
  min_upper   = 2
  min_lower   = 2
  min_numeric = 2
  special     = false
}

locals {
  // 最终生效的托管 RDS 密码：优先采用 `var.postgres_password`，未传则取上方随机生成密码。
  managed_postgres_password = var.enable_managed_postgres ? (
    var.postgres_password != "" ? var.postgres_password : random_password.managed_postgres[0].result
  ) : ""
}

// 阿里云按量付费（`Postpaid`）RDS PostgreSQL 实例（引擎版本 16.0，仅放行本 VPC `10.30.0.0/16` 内网白名单）。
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

// 在 RDS PostgreSQL 实例中创建业务高权限账号（需 `Super` 权限以允许 Liquibase 首次启动执行 `CREATE SCHEMA`）。
resource "alicloud_rds_account" "app_user" {
  count = var.enable_managed_postgres ? 1 : 0

  db_instance_id   = alicloud_db_instance.postgres[0].id
  account_name     = var.postgres_username
  account_password = local.managed_postgres_password
  account_type     = "Super"
}

// 在上述 RDS 实例内创建 UTF-8 逻辑数据库（显式等待高权限账号就绪后再建库）。
resource "alicloud_db_database" "app_db" {
  count = var.enable_managed_postgres ? 1 : 0

  instance_id   = alicloud_db_instance.postgres[0].id
  name          = var.postgres_db_name
  character_set = "UTF8"

  depends_on = [alicloud_rds_account.app_user]
}

// ------------------------------------------------------------------------------
// 【分区】三、可选阿里云托管 Redis 7.0 / Tair（默认关闭防止按小时固定费用）
// ------------------------------------------------------------------------------

// 仅当开启托管 Redis 且未手工指定 `var.redis_password` 时，生成符合阿里云复杂度要求的 20 位强密码。
resource "random_password" "managed_redis" {
  count = var.enable_managed_redis && var.redis_password == "" ? 1 : 0

  length      = 20
  min_upper   = 2
  min_lower   = 2
  min_numeric = 2
  special     = false
}

locals {
  // 最终生效的托管 Redis 访问密码：优先取用户输入，留空则采用上方随机生成结果。
  managed_redis_password = var.enable_managed_redis ? (
    var.redis_password != "" ? var.redis_password : random_password.managed_redis[0].result
  ) : ""
}

// 阿里云按量付费（`PostPaid`）托管 Redis 7.0 实例（同交换机内网直连，IP 白名单仅放行 `10.30.0.0/16`）。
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
// 【分区】四、自动路由数据库与 Redis 环境变量（供 `infra/aliyun/services.tf` 注入 FC 3.0）
// ------------------------------------------------------------------------------

locals {
  // PostgreSQL 连接路由：开启托管 RDS 时取内网连接串 `connection_string`（免 SSL 参数），否则透传外置 PG 变量。
  pg_host     = var.enable_managed_postgres ? alicloud_db_instance.postgres[0].connection_string : var.external_postgres_host
  pg_port     = var.enable_managed_postgres ? 5432 : var.external_postgres_port
  pg_db       = var.enable_managed_postgres ? var.postgres_db_name : var.external_postgres_db
  pg_username = var.enable_managed_postgres ? var.postgres_username : var.external_postgres_username
  pg_password = var.enable_managed_postgres ? local.managed_postgres_password : var.external_postgres_password
  pg_ssl_q    = var.enable_managed_postgres ? "" : "?sslmode=${var.external_postgres_sslmode}"

  // Redis 连接路由：判断是否存在可用 Redis（托管实例或外置主机）。
  redis_configured = var.enable_managed_redis || var.external_redis_host != ""
  redis_host       = var.enable_managed_redis ? alicloud_kvstore_instance.redis[0].connection_domain : var.external_redis_host
  redis_port       = var.enable_managed_redis ? tostring(alicloud_kvstore_instance.redis[0].port) : tostring(var.external_redis_port)
  // 阿里云托管 Redis 默认密码鉴权无需 ACL 用户名（留空），外置 Redis 按需透传。
  redis_username = var.enable_managed_redis ? "" : var.external_redis_username
  redis_password = var.enable_managed_redis ? local.managed_redis_password : var.external_redis_password
  // 同 VPC 内网托管 Redis 默认关闭 TLS（`"false"`），公网外置 Redis 由 `var.external_redis_ssl_enabled` 控制。
  redis_ssl = var.enable_managed_redis ? "false" : tostring(var.external_redis_ssl_enabled)

  // 汇总注入 `sp-app-flsp-jpa` 容器的 Redis 相关环境变量（供 `sp_app_flsp_jpa/src/main/resources/application.yaml` 读取）：
  // - 有 Redis：启用 Spring Cache Redis、AI 分身 Redis 记忆、Actuator Redis 探活与 Spring Session Redis；
  // - 无 Redis：自动降级 `simple` 本地缓存并通过 `SPRING_AUTOCONFIGURE_EXCLUDE` 排除 Redis Session 防止启动异常。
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
