// ==============================================================================
// 【文件定位】阿里云 ACR 与唯一模块化单体函数计算 FC 3.0 编排（infra/aliyun/services.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 镜像仓库与 Serverless 计算底座。
// - 【作用与原理】
//   与谷歌云 `infra/gcp/services.tf` 100% 镜像对称，采用阿里云 **函数计算 FC 3.0 Custom Container**：
//   1. 创建 ACR 命名空间（`alicloud_cr_namespace`）与 FC 3.0 执行 RAM 角色；
//   2. 仅编排 **1 个** `alicloud_fcv3_function.monolith`（默认名 `sp-app-flsp-jpa`，`1.0` vCPU / `1024MB` 内存，
//      无流量自动缩零、`JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75.0`）与 1 个公开 HTTP 触发器；
//   3. 可选绑定自定义域名 `alicloud_fcv3_custom_domain.api_gateway`，只需单条 `/*` 路由即可统一承载全站 API 与管理台；
//   4. 当开启托管 RDS PostgreSQL / Tair Redis 时，自动挂载 VPC 内网直连并启用 Redis 缓存、AI 会话与 Spring Session。
// - 【避坑提醒（Terraform 与 uat.yaml 防打架黄金法则）】
//   资源上配置了 `lifecycle { ignore_changes = [custom_container_config[0].image] }`；
//   同时 `.github/workflows/uat.yaml` Stage 2B 每次更新时都会先 `GetFunction` 再仅替换 `.image` 字段，永不互相覆盖配置！
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、共享事件口令、ACR 命名空间与 FC 3.0 执行角色
// ------------------------------------------------------------------------------

resource "random_password" "event_push_token" {
  length  = 32
  special = false
}

locals {
  effective_event_push_token = var.event_push_token != "" ? var.event_push_token : random_password.event_push_token.result
}

resource "alicloud_cr_namespace" "services" {
  name               = var.acr_namespace
  auto_create        = true
  default_visibility = "PRIVATE"
}

resource "alicloud_ram_role" "fc_execution" {
  role_name   = "${var.resource_prefix}-${var.env}-fc3-role"
  description = "阿里云函数计算 FC 3.0 运行时角色，用于拉取同账号 ACR 镜像及按需访问私有 VPC。"
  force       = true

  assume_role_policy_document = jsonencode({
    Version = "1"
    Statement = [
      {
        Action = "sts:AssumeRole"
        Effect = "Allow"
        Principal = {
          Service = ["fc.aliyuncs.com"]
        }
      }
    ]
  })
}

resource "alicloud_ram_role_policy_attachment" "fc_acr_readonly" {
  role_name   = alicloud_ram_role.fc_execution.role_name
  policy_name = "AliyunContainerRegistryReadOnlyAccess"
  policy_type = "System"
}

resource "alicloud_ram_role_policy_attachment" "fc_vpc_access" {
  count = local.use_private_vpc ? 1 : 0

  role_name   = alicloud_ram_role.fc_execution.role_name
  policy_name = "AliyunVPCFullAccess"
  policy_type = "System"
}

// ------------------------------------------------------------------------------
// 【分区】二、唯一模块化单体 FC 3.0 环境变量拼装
// ------------------------------------------------------------------------------

locals {
  monolith_function_env = merge(
    {
      PORT                           = "8080"
      SPRING_PROFILES_ACTIVE         = "prod"
      LIQUIBASE_CONTEXTS             = "prod"
      JAVA_TOOL_OPTIONS              = "-XX:MaxRAMPercentage=75.0"
      MESSAGING_PROVIDER             = "aliyun-eventbridge"
      ALIYUN_EVENTBRIDGE_WEBHOOK_URL = var.eventbridge_webhook_url
      EVENT_PUSH_TOKEN               = local.effective_event_push_token
      CORS_ALLOWED_ORIGINS           = var.cors_allowed_origins
      THYMELEAF_CACHE                = "true"
      // 生产环境走 HTTPS 网关入口，强制开启管理台 Session Cookie 的 Secure 属性（由 sp_app_flsp_jpa/application.yaml 读取）
      ADMIN_COOKIE_SECURE = "true"
      ADMIN_USERNAME      = var.admin_username
      ADMIN_PASSWORD      = var.admin_password
      DB_POOL_MAX_SIZE    = "10"
      DB_POOL_MIN_IDLE    = "2"
    },
    local.pg_host != "" ? {
      // 各业务模块的表均已在实体与 SQL 中显式声明 Schema（resume.* / visitor.*），无需拼接 currentSchema
      SPRING_DATASOURCE_URL      = "jdbc:postgresql://${local.pg_host}:${local.pg_port}/${local.pg_db}${local.pg_ssl_q}"
      SPRING_DATASOURCE_USERNAME = local.pg_username
      SPRING_DATASOURCE_PASSWORD = local.pg_password
    } : {},
    local.common_redis_env,
  )
}

// ------------------------------------------------------------------------------
// 【分区】三、JPA 路线无状态模块化单体（sp-app-flsp-jpa）FC 3.0 Custom Container + HTTP 触发器
// ------------------------------------------------------------------------------

resource "alicloud_fcv3_function" "monolith" {
  function_name        = var.monolith_function_name
  description          = "FLSP 后端 JPA 路线模块化单体 sp-app-flsp-jpa（阿里云 FC 3.0 Custom Container，无流量自动缩零）"
  runtime              = "custom-container"
  handler              = "index.handler"
  cpu                  = var.fc_cpu
  memory_size          = var.fc_memory_mb
  disk_size            = 512
  timeout              = var.fc_timeout_seconds
  instance_concurrency = var.fc_instance_concurrency
  internet_access      = true
  role                 = alicloud_ram_role.fc_execution.arn

  environment_variables = local.monolith_function_env

  custom_container_config {
    image = var.bootstrap_image
    port  = 8080

    health_check_config {
      http_get_url          = "/actuator/health"
      initial_delay_seconds = 3
      period_seconds        = 5
      timeout_seconds       = 3
      failure_threshold     = 18
      success_threshold     = 1
    }
  }

  dynamic "vpc_config" {
    for_each = local.use_private_vpc ? [1] : []
    content {
      vpc_id            = alicloud_vpc.main[0].id
      vswitch_ids       = [alicloud_vswitch.main[0].id]
      security_group_id = alicloud_security_group.main[0].id
    }
  }

  lifecycle {
    // 【规则级别】《工程规范》 忽略由 cd.yaml 滚动发布的容器镜像地址，确保 Terraform 与 CD 绝不互相覆盖！
    ignore_changes = [
      custom_container_config[0].image,
    ]
  }

  depends_on = [
    alicloud_cr_namespace.services,
    alicloud_ram_role_policy_attachment.fc_acr_readonly,
  ]
}

resource "alicloud_fcv3_trigger" "monolith_http" {
  function_name = alicloud_fcv3_function.monolith.function_name
  trigger_name  = "http-public"
  trigger_type  = "http"
  qualifier     = "LATEST"
  description   = "统一公开 HTTP 入口（承载 Flutter Web REST API、Thymeleaf 管理台以及 EventBridge 回调）"

  trigger_config = jsonencode({
    authType = "anonymous"
    methods  = ["GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"]
  })
}

// ------------------------------------------------------------------------------
// 【分区】四、可选 FC 3.0 统一自定义域名单路由转发（`/*` 直通单体函数，零 SLB 固定月费）
// ------------------------------------------------------------------------------

resource "alicloud_fcv3_custom_domain" "api_gateway" {
  count = var.fc_custom_domain != "" ? 1 : 0

  custom_domain_name = var.fc_custom_domain
  protocol           = "HTTP"

  route_config {
    routes {
      path          = "/*"
      function_name = alicloud_fcv3_function.monolith.function_name
      qualifier     = "LATEST"
      methods       = ["GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"]
    }
  }
}
