// ==============================================================================
// 【文件定位】谷歌云 Artifact Registry 与唯一模块化单体 Cloud Run v2 编排（infra/gcp/services.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 容器镜像仓库与 Serverless 业务计算底座。
// - 【作用与原理】
//   1. 创建 Google Artifact Registry（GAR）Docker 私有镜像仓，承接 `.github/workflows/uat.yaml`
//      同步过来的 MyBatis 路线无状态单体镜像 `sp-app-flsp-mybatis`，并仅对这 1 个仓库授予部署 SA
//      `repoAdmin` 权限（支持正常发版探活失败时精准删除 GAR 坏镜像）；
//   2. 编排唯一 1 个 `google_cloud_run_v2_service.monolith`（默认名 `sp-app-flsp-mybatis`，无流量
//      自动缩容至 0 实例、单实例 `1` vCPU / `1Gi` 内存、`JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75.0`），
//      在单一容器进程内同时承载 `/api/v1/resume/**`、`/api/v1/visitor/**`、`/api/v1/twin/**`、
//      `/admin/**` 与 `/internal/events/visitor-invite`；
//   3. 按需挂载原生 Direct VPC Egress 直连内网 Cloud SQL 与 Memorystore Redis，免去 Serverless VPC
//      Access Connector 固定月费与跨容器 HTTP 环回调用；
//   4. 开放公开 HTTPS 调用权限（`allUsers` -> `roles/run.invoker`），让浏览器前端、Thymeleaf 管理台
//      与 Pub/Sub Push 均可直达服务入口（敏感写接口由应用内 Spring Security 与 `EventPushGuard` 守卫）。
// - 【调用链路】
//   * 变量与依赖源：`infra/gcp/variables.tf`、`apis_and_iam.tf`、`network_and_data.tf`、`messaging.tf`；
//   * 容器读取方：`sp_app_flsp_mybatis/src/main/resources/application.yaml` 与 `sp_lib_config`；
//   * 滚动发布方：`.github/workflows/uat.yaml` 的 `deploy-backend-gcp` 作业通过 `gcloud run services update --image=...` 替换镜像。
// - 【避坑提醒（Terraform 与 `.github/workflows/uat.yaml` 防互相覆盖机制）】
//   资源显式声明 `lifecycle { ignore_changes = [template[0].containers[0].image, client, client_version] }`：
//   Terraform 只负责维护服务骨架、VPC、配额与环境变量，日常版本滚动交由 `uat.yaml` 独立管理镜像地址。
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、Google Artifact Registry（GAR）容器镜像仓库与单仓管理授权
// ------------------------------------------------------------------------------

// 创建东京地域（或 `var.region`）Docker 格式私有镜像仓库，存放 `sp-app-flsp-mybatis:<tag>` 镜像。
resource "google_artifact_registry_repository" "services" {
  location      = var.region
  repository_id = var.gar_repository_id
  description   = "存放通过全栈 SIT 验证的 MyBatis 路线模块化单体 OCI 镜像（sp-app-flsp-mybatis）。"
  format        = "DOCKER"

  depends_on = [google_project_service.enabled_apis]
}

// 仅在当前单个 GAR 仓库粒度授予部署 SA `roles/artifactregistry.repoAdmin`：
// 既允许 `.github/workflows/uat.yaml` 推送镜像，也允许 UAT-0 探活失败自动回退时删除刚上传的坏 `:sha-<7>` 镜像，
// 同时把删除权限严格限制在本仓库内，不扩大至整个 GCP 项目。
resource "google_artifact_registry_repository_iam_member" "deployer_repo_admin" {
  project    = var.project_id
  location   = google_artifact_registry_repository.services.location
  repository = google_artifact_registry_repository.services.name
  role       = "roles/artifactregistry.repoAdmin"
  member     = "serviceAccount:${google_service_account.github_deploy.email}"
}

// ------------------------------------------------------------------------------
// 【分区】二、唯一模块化单体 Cloud Run v2 容器环境变量拼装
// ------------------------------------------------------------------------------

locals {
  // 合并「基础运行环境 + 数据库连接（有配置时注入）+ Redis/内存降级配置」为最终容器环境变量表，
  // 全部键名均对应 `sp_app_flsp_mybatis/src/main/resources/application.yaml` 与 `sp_lib_config` 配置属性。
  monolith_env = merge(
    {
      // 激活 Spring Boot `prod` 配置档位（开启生产级日志与安全策略）。
      SPRING_PROFILES_ACTIVE = "prod"
      // 指定 Liquibase 仅执行 `prod` 上下文迁移脚本，不混入本地测试脏数据。
      LIQUIBASE_CONTEXTS = "prod"
      // 约束 JVM 25 最大堆内存占用为容器上限（1Gi）的 75%，为 Metaspace、直接内存与线程栈预留余量防止 OOMKilled。
      JAVA_TOOL_OPTIONS = "-XX:MaxRAMPercentage=75.0"
      // 启用 GCP Pub/Sub HTTP REST 发布器（激活 `GcpPubSubRestEventPublisher` Bean）。
      MESSAGING_PROVIDER = "gcp-pubsub"
      // 告诉 `GcpPubSubRestEventPublisher` 拼接 Pub/Sub REST API 路径时使用的目标项目 ID。
      GCP_PROJECT_ID = var.project_id
      // 告诉发布器默认主题命名前缀（兜底拼接使用）。
      GCP_PUBSUB_TOPIC_PREFIX = var.resource_prefix
      // 直接绑定 `infra/gcp/messaging.tf` 创建的访客面试邀约主题名称，确保发布与订阅主题名绝对一致。
      GCP_TOPIC_VISITOR_INVITE = google_pubsub_topic.visitor_invite_created.name
      // 注入入站 HTTP Push 校验令牌，由 `sp_lib_config/.../messaging/EventPushGuard.java` 核验请求合法性。
      EVENT_PUSH_TOKEN = local.effective_event_push_token
      // 注入浏览器跨域白名单，由 `sp_lib_config/.../autoconfigure/WebCommonAutoConfiguration.java` 读取。
      CORS_ALLOWED_ORIGINS = var.cors_allowed_origins
      // 生产环境开启 Thymeleaf 模板编译缓存，减少管理台 SSR 响应耗时。
      THYMELEAF_CACHE = "true"
      // Cloud Run 对外统一提供 HTTPS，强制给管理台 Session Cookie 加上 `Secure` 属性防止明文传输。
      ADMIN_COOKIE_SECURE = "true"
      // Thymeleaf 管理台基础表单登录账号与密码。
      ADMIN_USERNAME = var.admin_username
      ADMIN_PASSWORD = var.admin_password
      // 针对 Serverless 短连接与单实例并发调优 HikariCP 连接池上限与最小空闲连接数。
      DB_POOL_MAX_SIZE = "10"
      DB_POOL_MIN_IDLE = "2"
    },
    // 仅当托管 Cloud SQL 开启或已填写外置 PG 主机时注入单一 PostgreSQL 数据源连接串；
    // 各业务模块的表均在实体和 SQL 中显式带有 `resume.` / `visitor.` Schema 前缀，因此 URL 无需拼接 `currentSchema`。
    local.pg_host != "" ? {
      SPRING_DATASOURCE_URL      = "jdbc:postgresql://${local.pg_host}:${local.pg_port}/${local.pg_db}${local.pg_ssl_q}"
      SPRING_DATASOURCE_USERNAME = local.pg_username
      SPRING_DATASOURCE_PASSWORD = local.pg_password
    } : {},
    // 合并来自 `infra/gcp/network_and_data.tf` 的 Redis 启用或自动内存降级环境变量组。
    local.common_redis_env,
  )
}

// ------------------------------------------------------------------------------
// 【分区】三、MyBatis 路线无状态模块化单体（sp-app-flsp-mybatis）Cloud Run v2 服务
// ------------------------------------------------------------------------------

resource "google_cloud_run_v2_service" "monolith" {
  // 服务名默认 `sp-app-flsp-mybatis`，与 GAR 镜像名和 `.github/workflows/uat.yaml` 的 `GCP_CLOUD_RUN_SERVICE` 保持一致。
  name     = var.monolith_service_name
  location = var.region
  // 允许来自公网的 HTTPS 请求直达本服务（包含前端浏览器、管理台与 Pub/Sub Push 回调）。
  ingress             = "INGRESS_TRAFFIC_ALL"
  deletion_protection = var.deletion_protection

  template {
    // 绑定最小权限业务运行账号（仅能发布 Pub/Sub 与读 Secret，无法篡改基础设施）。
    service_account = google_service_account.cloud_run_runtime.email

    scaling {
      // 最小实例数为 0：无人访问时自动缩零不产生计算计费。
      min_instance_count = 0
      // 限制最大横向扩容上限（默认 3 实例），避免异常突发流量导致账单失控。
      max_instance_count = var.cloud_run_max_instances
    }

    // 仅当启用了托管 Cloud SQL 或 Memorystore 时，才挂接 Direct VPC Egress 网卡直连私有内网；
    // `PRIVATE_RANGES_ONLY` 表示仅私网地址段走 VPC，访问公网 AI 大模型等流量仍直接出公网，无需 NAT 网关费用。
    dynamic "vpc_access" {
      for_each = local.use_private_vpc ? [1] : []
      content {
        egress = "PRIVATE_RANGES_ONLY"
        network_interfaces {
          network    = google_compute_network.main[0].id
          subnetwork = google_compute_subnetwork.main[0].id
        }
      }
    }

    containers {
      // 首次 `terraform apply` 使用官方占位镜像把服务和域名建出来，随后由 `uat.yaml` 滚动替换为真实业务镜像。
      image = var.bootstrap_image

      ports {
        // 与 Spring Boot `sp_app_flsp_mybatis` 默认监听端口 `8080` 对齐。
        container_port = 8080
      }

      resources {
        limits = {
          cpu    = var.cloud_run_cpu
          memory = var.cloud_run_memory
        }
        // 请求处理完毕后立即回收空闲 CPU 算力（按请求计费模式，显著省钱）。
        cpu_idle = true
        // 容器冷启动期间自动临时提升 CPU 配额，加速 JVM 25 + Spring Boot 4 启动并缩短首请求延迟。
        startup_cpu_boost = true
      }

      // 将 `local.monolith_env` 中的全部键值对批量注入为容器环境变量。
      dynamic "env" {
        for_each = local.monolith_env
        content {
          name  = env.key
          value = env.value
        }
      }

      // 启动探针：容器启动 3 秒后每 5 秒请求一次 `/actuator/health`（最多容忍 18 次即 ~93 秒），
      // 只有返回 200 后 Cloud Run 才会把线上流量切入新 Revision。
      startup_probe {
        initial_delay_seconds = 3
        timeout_seconds       = 3
        period_seconds        = 5
        failure_threshold     = 18
        http_get {
          path = "/actuator/health"
          port = 8080
        }
      }
    }
  }

  lifecycle {
    // 【规则级别】《工程规范》忽略由 `.github/workflows/uat.yaml` 滚动更新的容器镜像与 gcloud 客户端元信息，
    // 确保后续再执行 `terraform apply` 调整环境变量或配额时，绝不会把线上最新镜像回盖回 `bootstrap_image`。
    ignore_changes = [
      template[0].containers[0].image,
      client,
      client_version,
    ]
  }

  depends_on = [
    google_project_service.enabled_apis,
    google_artifact_registry_repository.services,
  ]
}

// 开放本 Cloud Run 服务的匿名公网 HTTPS 访问权（业务层接口权限与管理后台鉴权由 Spring Security 负责）。
resource "google_cloud_run_v2_service_iam_member" "monolith_public_invoker" {
  project  = var.project_id
  location = var.region
  name     = google_cloud_run_v2_service.monolith.name
  role     = "roles/run.invoker"
  member   = "allUsers"
}
