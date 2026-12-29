// ==============================================================================
// 【文件定位】阿里云 ACR 与唯一模块化单体函数计算 FC 3.0 编排（infra/aliyun/services.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 镜像仓库、执行角色与 Serverless 业务计算底座。
// - 【作用与原理】
//   与谷歌云 `infra/gcp/services.tf` 1:1 镜像对称，采用阿里云函数计算 FC 3.0 Custom Container：
//   1. 生成 32 位 `event_push_token` 随机口令、创建私有 ACR 命名空间以及最小权限 FC 3.0 运行时 RAM 角色
//      （只读拉取 ACR 镜像 + 开启托管数据底座时按需绑定 VPC 访问权限）；
//   2. 编排唯一 1 个 `alicloud_fcv3_function.monolith`（默认名 `sp-app-flsp-jpa`，1.0 vCPU / 1024 MB 内存、
//      单实例 20 并发、无请求自动缩容到 0、`JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75.0`），
//      连同 1 个公开匿名 HTTP 触发器统一承载 `/api/v1/**`、`/admin/**` 与 `/internal/events/visitor-invite`；
//   3. 可选绑定统一自定义域名 `alicloud_fcv3_custom_domain.api_gateway`，通过单条 `/*` 路由直通单体函数，
//      免除传统负载均衡 SLB 的按小时固定月费。
// - 【调用链路】
//   * 变量与依赖源：`infra/aliyun/variables.tf` 与 `infra/aliyun/network_and_data.tf`；
//   * 容器读取方：`sp_app_flsp_jpa/src/main/resources/application.yaml` 与 `sp_lib_config`；
//   * 滚动发布方：`.github/workflows/uat.yaml` 中的 `deploy-backend-aliyun` 作业先 `GetFunction` 快照旧镜像，
//     再仅替换 `customContainerConfig.image` 滚动更新，探活失败自动切回旧镜像。
// - 【避坑提醒（Terraform 与 `.github/workflows/uat.yaml` 防互相覆盖机制）】
//   本文件在 `alicloud_fcv3_function.monolith` 上配置 `lifecycle { ignore_changes = [custom_container_config[0].image] }`，
//   确保后续再次执行 `terraform apply` 调整环境变量或配额时，绝不会把线上最新业务镜像回盖成 `bootstrap_image`。
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、共享事件校验口令、ACR 私有命名空间与 FC 3.0 运行时 RAM 角色
// ------------------------------------------------------------------------------

// 生成 32 位纯字母数字高强度随机口令（关闭特殊字符避免拼入 URL 查询串 `?token=...` 时产生转义歧义）。
resource "random_password" "event_push_token" {
  length  = 32
  special = false
}

locals {
  // 若用户在 `terraform.tfvars` 中显式提供了 `var.event_push_token` 则优先使用，否则采用上方随机口令；
  // 同时注入本文件容器环境变量 `EVENT_PUSH_TOKEN` 并写入 `infra/aliyun/messaging.tf` 的推送目标 URL。
  effective_event_push_token = var.event_push_token != "" ? var.event_push_token : random_password.event_push_token.result
}

// 创建阿里云容器镜像服务（ACR）私有命名空间；`auto_create = true` 允许 `uat.yaml` 首次推送 `sp-app-flsp-jpa` 时自动建仓。
resource "alicloud_cr_namespace" "services" {
  name               = var.acr_namespace
  auto_create        = true
  default_visibility = "PRIVATE"
}

// 创建专供阿里云函数计算服务 `fc.aliyuncs.com` 扮演的运行时 RAM 角色（`force = true` 允许销毁时自动解绑关联策略）。
resource "alicloud_ram_role" "fc_execution" {
  role_name   = "${var.resource_prefix}-${var.env}-fc3-role"
  description = "阿里云函数计算 FC 3.0 运行时角色，用于拉取同账号 ACR 镜像及按需访问私有 VPC。"
  force       = true

  // 信任策略仅允许函数计算服务主体 `fc.aliyuncs.com` 临时扮演本角色。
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

// 为 FC 3.0 运行时角色授予同账号 ACR 只读权限，允许拉取 `sp-app-flsp-jpa` 私有镜像但禁止修改/删除镜像。
resource "alicloud_ram_role_policy_attachment" "fc_acr_readonly" {
  role_name   = alicloud_ram_role.fc_execution.role_name
  policy_name = "AliyunContainerRegistryReadOnlyAccess"
  policy_type = "System"
}

// 仅当开启托管 RDS 或托管 Redis 需要挂接私有 VPC 时，才追加 VPC 访问系统策略供 FC 3.0 创建弹性网卡 ENI。
resource "alicloud_ram_role_policy_attachment" "fc_vpc_access" {
  count = local.use_private_vpc ? 1 : 0

  role_name   = alicloud_ram_role.fc_execution.role_name
  policy_name = "AliyunVPCFullAccess"
  policy_type = "System"
}

// ------------------------------------------------------------------------------
// 【分区】二、唯一模块化单体 FC 3.0 容器环境变量拼装
// ------------------------------------------------------------------------------

locals {
  // 合并「基础运行环境 + 数据库连接（有配置时注入）+ Redis/内存降级配置」，
  // 全部键名直接对应 `sp_app_flsp_jpa/src/main/resources/application.yaml` 与 `sp_lib_config` 配置项。
  monolith_function_env = merge(
    {
      // 显式指定容器内 Spring Boot 监听端口 8080，与下方 `custom_container_config.port` 一致。
      PORT = "8080"
      // 激活 Spring Boot `prod` 生产环境配置档。
      SPRING_PROFILES_ACTIVE = "prod"
      // 限定 Liquibase 只运行 `prod` 上下文迁移脚本，不导入本地开发测试样例数据。
      LIQUIBASE_CONTEXTS = "prod"
      // 将 JVM 25 最大堆内存限制为容器上限（1024 MB）的 75%，为元空间与直接内存留出安全余量防 OOM。
      JAVA_TOOL_OPTIONS = "-XX:MaxRAMPercentage=75.0"
      // 启用阿里云 EventBridge HTTP Webhook 发布器（激活 `AliyunEventBridgeHttpEventPublisher` Bean）。
      MESSAGING_PROVIDER = "aliyun-eventbridge"
      // 注入 EventBridge 自定义 HTTP 事件源 Webhook 地址，由 `sp_lib_config/.../messaging/AliyunEventBridgeHttpEventPublisher.java` 读取。
      ALIYUN_EVENTBRIDGE_WEBHOOK_URL = var.eventbridge_webhook_url
      // 注入入站 HTTP Push 校验令牌，由 `sp_lib_config/.../messaging/EventPushGuard.java` 拦截未授权回调。
      EVENT_PUSH_TOKEN = local.effective_event_push_token
      // 注入允许跨域访问 `/api/**` 的前端正式域名白名单。
      CORS_ALLOWED_ORIGINS = var.cors_allowed_origins
      // 生产环境启用 Thymeleaf 模板缓存，加速管理台 SSR 首屏响应。
      THYMELEAF_CACHE = "true"
      // 线上走 HTTPS 网关入口，开启管理台 Session Cookie 的 `Secure` 标记防止明文传输（由 `sp_app_flsp_jpa/src/main/resources/application.yaml` 读取）。
      ADMIN_COOKIE_SECURE = "true"
      // Thymeleaf 管理后台登录用户名与口令。
      ADMIN_USERNAME = var.admin_username
      ADMIN_PASSWORD = var.admin_password
      // 面向 Serverless 单实例连接数约束配置 HikariCP 最大连接数与最小空闲连接数。
      DB_POOL_MAX_SIZE = "10"
      DB_POOL_MIN_IDLE = "2"
    },
    // 仅当托管 RDS 开启或填写了外置 PG 主机时注入单一 PostgreSQL 数据源连接串；
    // 各业务表均已在 JPA `@Table(schema = ...)` 与 Liquibase 中显式声明 `resume` / `visitor` Schema，无需拼接 `currentSchema`。
    local.pg_host != "" ? {
      SPRING_DATASOURCE_URL      = "jdbc:postgresql://${local.pg_host}:${local.pg_port}/${local.pg_db}${local.pg_ssl_q}"
      SPRING_DATASOURCE_USERNAME = local.pg_username
      SPRING_DATASOURCE_PASSWORD = local.pg_password
    } : {},
    // 合并来自 `infra/aliyun/network_and_data.tf` 的托管/外置 Redis 或自动内存降级配置。
    local.common_redis_env,
  )
}

// ------------------------------------------------------------------------------
// 【分区】三、JPA 路线无状态模块化单体（sp-app-flsp-jpa）FC 3.0 Custom Container + 公开 HTTP 触发器
// ------------------------------------------------------------------------------

resource "alicloud_fcv3_function" "monolith" {
  // 函数名默认 `sp-app-flsp-jpa`，与 ACR 镜像名及 `.github/workflows/uat.yaml` 的 `ALI_FC_FUNCTION_APP` 同名。
  function_name = var.monolith_function_name
  description   = "FLSP 后端 JPA 路线模块化单体 sp-app-flsp-jpa（阿里云 FC 3.0 Custom Container，无流量自动缩零）"
  // 使用自定义 OCI 容器运行时（直接运行 `sit.yaml` 构建并由 `uat.yaml` 同步到 ACR 的镜像）。
  runtime = "custom-container"
  // FC 3.0 Custom Container 规范必填占位入口名（实际流量直接转发至容器内 8080 端口 HTTP 服务）。
  handler     = "index.handler"
  cpu         = var.fc_cpu
  memory_size = var.fc_memory_mb
  // 临时磁盘分配 512 MB（满足 JVM 日志与临时文件需求，采用最低计费档）。
  disk_size            = 512
  timeout              = var.fc_timeout_seconds
  instance_concurrency = var.fc_instance_concurrency
  // 允许容器访问公网（用于调用外部 AI 大模型 API 或外置 Neon/Upstash 数据库）。
  internet_access = true
  role            = alicloud_ram_role.fc_execution.arn

  // 将上述拼接好的全部键值对注入容器运行环境。
  environment_variables = local.monolith_function_env

  custom_container_config {
    // 首次建函数时指向初始引导镜像，日常发版由 `.github/workflows/uat.yaml` 通过 `aliyun fc UpdateFunction` 滚动更新。
    image = var.bootstrap_image
    port  = 8080

    // 容器就绪健康检查：启动 3 秒后每 5 秒探测 `/actuator/health`（最多容忍 18 次即 ~93 秒），返回 200 后才接入线上请求。
    health_check_config {
      http_get_url          = "/actuator/health"
      initial_delay_seconds = 3
      period_seconds        = 5
      timeout_seconds       = 3
      failure_threshold     = 18
      success_threshold     = 1
    }
  }

  // 仅当开启托管 RDS 或托管 Redis 时将函数绑定到私有 VPC 交换机与安全组，实现内网直连免公网流量费。
  dynamic "vpc_config" {
    for_each = local.use_private_vpc ? [1] : []
    content {
      vpc_id            = alicloud_vpc.main[0].id
      vswitch_ids       = [alicloud_vswitch.main[0].id]
      security_group_id = alicloud_security_group.main[0].id
    }
  }

  lifecycle {
    // 【规则级别】《工程规范》忽略由 `.github/workflows/uat.yaml` 滚动更新的容器镜像地址，确保 Terraform 与 CD 绝不互相覆盖。
    ignore_changes = [
      custom_container_config[0].image,
    ]
  }

  // 确保 ACR 命名空间与只读拉镜像权限已就绪后再创建函数，防止首次校验拉取镜像失败。
  depends_on = [
    alicloud_cr_namespace.services,
    alicloud_ram_role_policy_attachment.fc_acr_readonly,
  ]
}

// 为单体函数绑定匿名公网 HTTP 触发器（支持全部 REST 动词，接口权限与管理后台认证交由应用内 Spring Security 控制）。
resource "alicloud_fcv3_trigger" "monolith_http" {
  function_name = alicloud_fcv3_function.monolith.function_name
  trigger_name  = "http-public"
  trigger_type  = "http"
  // 指向最新版本 `LATEST`，使 `.github/workflows/uat.yaml` 更新函数镜像后立即对公网入口生效。
  qualifier   = "LATEST"
  description = "统一公开 HTTP 入口（承载 Flutter Web REST API、Thymeleaf 管理台以及 EventBridge 回调）"

  trigger_config = jsonencode({
    authType = "anonymous"
    methods  = ["GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"]
  })
}

// ------------------------------------------------------------------------------
// 【分区】四、可选 FC 3.0 统一自定义域名单路由转发（`/*` 直通单体函数，零 SLB 固定月费）
// ------------------------------------------------------------------------------

// 仅当在 `terraform.tfvars` 填写了已备案自定义域名 `var.fc_custom_domain` 时创建；
// 当前默认协议为 `HTTP`（上线 HTTPS 时需追加 `cert_config` 证书配置并将 `protocol` 改为 `"HTTP,HTTPS"`）。
resource "alicloud_fcv3_custom_domain" "api_gateway" {
  count = var.fc_custom_domain != "" ? 1 : 0

  custom_domain_name = var.fc_custom_domain
  protocol           = "HTTP"

  route_config {
    // 单一模块化单体仅需一条通配路径 `/*`，即可统一代理全部业务 REST 接口、管理后台 SSR 与内部事件回调。
    routes {
      path          = "/*"
      function_name = alicloud_fcv3_function.monolith.function_name
      qualifier     = "LATEST"
      methods       = ["GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"]
    }
  }
}
