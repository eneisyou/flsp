// ==============================================================================
// 【文件定位】阿里云 ACR 与双层函数计算 FC 3.0 Custom Container 编排（infra/aliyun/services.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 镜像仓库与 Serverless 计算底座。
// - 【作用与原理】
//   全面采用阿里云新一代 **函数计算 FC 3.0 Custom Container（`alicloud_fcv3_*` 一等原生资源）**，
//   架构与成本模型 100% 对标谷歌云 Cloud Run：
//   1. 创建 ACR 命名空间（`alicloud_cr_namespace`）与 FC 3.0 执行 RAM 角色（允许拉取 ACR 与挂 VPC）；
//   2. 与 `infra/gcp/services.tf` 保持相同的两层无循环依赖编排：
//      * **第 1 层（`core_functions` + `core_http_triggers`）**：`sp_svc_resume_{jpa,mybatis}`、`sp_svc_visitor_{jpa,mybatis}`；
//      * **第 2 层（`edge_functions` + `edge_http_triggers`）**：`sp_svc_twin_{r4j,vt}`、`sp_svc_admin_{vendor,vanilla}`，
//        自动读取第 1 层 HTTP 触发器的真实 `url_internet` 注入 `RESUME_SERVICE_URL` / `VISITOR_SERVICE_URL`；
//   3. 所有函数原生**无请求缩容到 0（闲置 0 元）**，配置 `port = 8080` 与 `/actuator/health` 探针，
//      并自动注入 `MESSAGING_PROVIDER=aliyun-eventbridge`、`CORS_ALLOWED_ORIGINS` 与 `ADMIN_COOKIE_SECURE=true`；
//   4. 当传入 `var.fc_custom_domain` 时，自动通过 `alicloud_fcv3_custom_domain` 按路径把单个域名分流到
//      简历、访客、AI 与管理后台函数，免去额外购买 SLB 负载均衡器的固定费用！
// - 【避坑提醒（Terraform 与 cd.yaml 防打架黄金法则）】
//   两个 `alicloud_fcv3_function` 资源均配置了 `lifecycle { ignore_changes = [custom_container_config[0].image] }`；
//   同时 `.github/workflows/cd.yaml` Stage 5B 每次更新时都会先读取现有 `customContainerConfig` 再只替换 `.image`，
//   双方各司其职、永不互相覆盖配置！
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
// 【分区】二、两层微服务元数据与动态环境变量拼装（无循环依赖）
// ------------------------------------------------------------------------------

locals {
  enabled_service_set = toset(var.enabled_services)

  core_service_specs = {
    sp_svc_resume_jpa = {
      function_name = "sp-svc-resume-jpa"
      db_schema     = "resume"
      uses_redis    = true
    }
    sp_svc_resume_mybatis = {
      function_name = "sp-svc-resume-mybatis"
      db_schema     = "resume"
      uses_redis    = true
    }
    sp_svc_visitor_jpa = {
      function_name = "sp-svc-visitor-jpa"
      db_schema     = "visitor"
      uses_redis    = false
    }
    sp_svc_visitor_mybatis = {
      function_name = "sp-svc-visitor-mybatis"
      db_schema     = "visitor"
      uses_redis    = false
    }
  }

  edge_service_specs = {
    sp_svc_twin_r4j = {
      function_name  = "sp-svc-twin-r4j"
      resume_module  = "sp_svc_resume_jpa"
      visitor_module = "sp_svc_visitor_jpa"
      uses_redis     = true
      is_admin       = false
    }
    sp_svc_twin_vt = {
      function_name  = "sp-svc-twin-vt"
      resume_module  = "sp_svc_resume_mybatis"
      visitor_module = "sp_svc_visitor_mybatis"
      uses_redis     = true
      is_admin       = false
    }
    sp_svc_admin_vendor = {
      function_name  = "sp-svc-admin-vendor"
      resume_module  = "sp_svc_resume_jpa"
      visitor_module = "sp_svc_visitor_jpa"
      uses_redis     = false
      is_admin       = true
    }
    sp_svc_admin_vanilla = {
      function_name  = "sp-svc-admin-vanilla"
      resume_module  = "sp_svc_resume_mybatis"
      visitor_module = "sp_svc_visitor_mybatis"
      uses_redis     = false
      is_admin       = true
    }
  }

  active_core_services = {
    for k, v in local.core_service_specs : k => v
    if contains(local.enabled_service_set, k)
  }

  active_edge_services = {
    for k, v in local.edge_service_specs : k => v
    if contains(local.enabled_service_set, k)
  }

  core_function_envs = {
    for k, v in local.active_core_services : k => merge(
      {
        PORT                           = "8080"
        SPRING_PROFILES_ACTIVE         = "prod"
        LIQUIBASE_CONTEXTS             = "prod"
        MESSAGING_PROVIDER             = "aliyun-eventbridge"
        ALIYUN_EVENTBRIDGE_WEBHOOK_URL = var.eventbridge_webhook_url
        EVENT_PUSH_TOKEN               = local.effective_event_push_token
        CORS_ALLOWED_ORIGINS           = var.cors_allowed_origins
        DB_POOL_MAX_SIZE               = "5"
        DB_POOL_MIN_IDLE               = "1"
      },
      local.pg_host != "" ? {
        SPRING_DATASOURCE_URL      = "jdbc:postgresql://${local.pg_host}:${local.pg_port}/${local.pg_db}?currentSchema=${v.db_schema}${local.pg_ssl_q}"
        SPRING_DATASOURCE_USERNAME = local.pg_username
        SPRING_DATASOURCE_PASSWORD = local.pg_password
      } : {},
      v.uses_redis ? local.common_redis_env : {},
    )
  }
}

// ------------------------------------------------------------------------------
// 【分区】三、第 1 层核心微服务（resume_* / visitor_*）FC 3.0 Custom Container + HTTP 触发器
// ------------------------------------------------------------------------------

resource "alicloud_fcv3_function" "core_functions" {
  for_each = local.active_core_services

  function_name        = each.value.function_name
  description          = "FLSP 后端核心微服务 ${each.key}（阿里云 FC 3.0 Custom Container，闲置缩容到 0）"
  runtime              = "custom-container"
  handler              = "index.handler"
  cpu                  = var.fc_cpu
  memory_size          = var.fc_memory_mb
  disk_size            = 512
  timeout              = var.fc_timeout_seconds
  instance_concurrency = var.fc_instance_concurrency
  internet_access      = true
  role                 = alicloud_ram_role.fc_execution.arn

  environment_variables = local.core_function_envs[each.key]

  custom_container_config {
    image = var.bootstrap_image
    port  = 8080

    health_check_config {
      http_get_url          = "/actuator/health"
      initial_delay_seconds = 2
      period_seconds        = 5
      timeout_seconds       = 3
      failure_threshold     = 12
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
    // 【规则级别】[工程规范] 忽略由 cd.yaml 滚动发布的容器镜像地址，确保 Terraform 与 CD 绝不互相覆盖！
    ignore_changes = [
      custom_container_config[0].image,
    ]
  }

  depends_on = [
    alicloud_cr_namespace.services,
    alicloud_ram_role_policy_attachment.fc_acr_readonly,
  ]
}

resource "alicloud_fcv3_trigger" "core_http_triggers" {
  for_each = alicloud_fcv3_function.core_functions

  function_name = each.value.function_name
  trigger_name  = "http-public"
  trigger_type  = "http"
  qualifier     = "LATEST"
  description   = "公开 HTTP 入口（供 Flutter Web、下游服务以及 EventBridge HTTP Target 回调）"

  trigger_config = jsonencode({
    authType = "anonymous"
    methods  = ["GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"]
  })
}

// ------------------------------------------------------------------------------
// 【分区】四、第 2 层聚合与管理后台微服务（twin_* / admin_*）FC 3.0 + HTTP 触发器
// ------------------------------------------------------------------------------

locals {
  edge_function_envs = {
    for k, v in local.active_edge_services : k => merge(
      {
        PORT                   = "8080"
        SPRING_PROFILES_ACTIVE = "prod"
        RESUME_SERVICE_URL     = try(alicloud_fcv3_trigger.core_http_triggers[v.resume_module].http_trigger[0].url_internet, "http://localhost:8081")
        VISITOR_SERVICE_URL    = try(alicloud_fcv3_trigger.core_http_triggers[v.visitor_module].http_trigger[0].url_internet, "http://localhost:8082")
      },
      v.is_admin ? {
        THYMELEAF_CACHE     = "true"
        ADMIN_COOKIE_SECURE = "true"
        ADMIN_USERNAME      = var.admin_username
        ADMIN_PASSWORD      = var.admin_password
      } : {
        MESSAGING_PROVIDER   = "aliyun-eventbridge"
        EVENT_PUSH_TOKEN     = local.effective_event_push_token
        CORS_ALLOWED_ORIGINS = var.cors_allowed_origins
      },
      v.uses_redis ? local.common_redis_env : {},
    )
  }
}

resource "alicloud_fcv3_function" "edge_functions" {
  for_each = local.active_edge_services

  function_name        = each.value.function_name
  description          = "FLSP 后端聚合/后台微服务 ${each.key}（阿里云 FC 3.0 Custom Container，闲置缩容到 0）"
  runtime              = "custom-container"
  handler              = "index.handler"
  cpu                  = var.fc_cpu
  memory_size          = var.fc_memory_mb
  disk_size            = 512
  timeout              = var.fc_timeout_seconds
  instance_concurrency = var.fc_instance_concurrency
  internet_access      = true
  role                 = alicloud_ram_role.fc_execution.arn

  environment_variables = local.edge_function_envs[each.key]

  custom_container_config {
    image = var.bootstrap_image
    port  = 8080

    health_check_config {
      http_get_url          = "/actuator/health"
      initial_delay_seconds = 2
      period_seconds        = 5
      timeout_seconds       = 3
      failure_threshold     = 12
      success_threshold     = 1
    }
  }

  dynamic "vpc_config" {
    for_each = local.use_private_vpc && each.value.uses_redis ? [1] : []
    content {
      vpc_id            = alicloud_vpc.main[0].id
      vswitch_ids       = [alicloud_vswitch.main[0].id]
      security_group_id = alicloud_security_group.main[0].id
    }
  }

  lifecycle {
    ignore_changes = [
      custom_container_config[0].image,
    ]
  }

  depends_on = [
    alicloud_cr_namespace.services,
    alicloud_ram_role_policy_attachment.fc_acr_readonly,
  ]
}

resource "alicloud_fcv3_trigger" "edge_http_triggers" {
  for_each = alicloud_fcv3_function.edge_functions

  function_name = each.value.function_name
  trigger_name  = "http-public"
  trigger_type  = "http"
  qualifier     = "LATEST"
  description   = "公开 HTTP 入口（供 Flutter Web、浏览器管理后台以及 EventBridge HTTP Target 回调）"

  trigger_config = jsonencode({
    authType = "anonymous"
    methods  = ["GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"]
  })
}

// ------------------------------------------------------------------------------
// 【分区】五、可选 FC 3.0 统一自定义域名按路径路由（省掉 SLB 负载均衡固定费用）
// ------------------------------------------------------------------------------

locals {
  custom_domain_routes = compact([
    contains(keys(alicloud_fcv3_function.core_functions), "sp_svc_resume_jpa") ? "resume" : "",
    contains(keys(alicloud_fcv3_function.core_functions), "sp_svc_visitor_jpa") ? "visitor" : "",
    contains(keys(alicloud_fcv3_function.edge_functions), "sp_svc_twin_r4j") ? "twin" : "",
    contains(keys(alicloud_fcv3_function.edge_functions), "sp_svc_admin_vendor") ? "admin" : "",
  ])

  route_target_map = {
    resume = {
      path          = "/api/v1/resume/*"
      function_name = try(alicloud_fcv3_function.core_functions["sp_svc_resume_jpa"].function_name, "")
    }
    visitor = {
      path          = "/api/v1/visitor/*"
      function_name = try(alicloud_fcv3_function.core_functions["sp_svc_visitor_jpa"].function_name, "")
    }
    twin = {
      path          = "/api/v1/twin/*"
      function_name = try(alicloud_fcv3_function.edge_functions["sp_svc_twin_r4j"].function_name, "")
    }
    admin = {
      path          = "/admin/*"
      function_name = try(alicloud_fcv3_function.edge_functions["sp_svc_admin_vendor"].function_name, "")
    }
  }
}

resource "alicloud_fcv3_custom_domain" "api_gateway" {
  count = var.fc_custom_domain != "" && length(local.custom_domain_routes) > 0 ? 1 : 0

  custom_domain_name = var.fc_custom_domain
  protocol           = "HTTP"

  route_config {
    dynamic "routes" {
      for_each = toset(local.custom_domain_routes)
      content {
        path          = local.route_target_map[routes.value].path
        function_name = local.route_target_map[routes.value].function_name
        qualifier     = "LATEST"
        methods       = ["GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"]
      }
    }
  }
}
