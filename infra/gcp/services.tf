// ==============================================================================
// 【文件定位】谷歌云 Artifact Registry 与唯一模块化单体 Cloud Run v2 编排（infra/gcp/services.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 镜像仓库与 Serverless 计算底座。
// - 【作用与原理】
//   1. 创建 Google Artifact Registry（GAR）Docker 私有镜像仓，承接 `.github/workflows/uat.yaml`
//      同步过来的 MyBatis 路线无状态单体镜像 `sp-app-flsp-mybatis`（并授予部署 SA 仅限本仓库的 repoAdmin 以支持探活失败清理坏镜像）；
//   2. 仅编排 **1 个** `google_cloud_run_v2_service.monolith`（默认名 `sp-app-flsp-mybatis`，配置 `min_instance_count = 0`
//      无流量缩零、`1` vCPU / `1Gi` 内存、`JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75.0`），
//      同时承载 `/api/v1/resume/**`、`/api/v1/visitor/**`、`/api/v1/twin/**`、`/admin/**` 与 `/internal/events/visitor-invite`；
//   3. 通过 Direct VPC Egress 直连云托管 PostgreSQL 17（Cloud SQL）与云托管 Redis 7（Memorystore，托管缓存、AI 会话与 Spring Session），
//      彻底免除 8 服务两层依赖编排与跨容器 HTTP 环回。
// - 【避坑提醒（Terraform 与 uat.yaml 防打架黄金法则）】
//   资源上显式写了 `lifecycle { ignore_changes = [template[0].containers[0].image] }`：
//   Terraform 负责维护资源骨架、网络、密钥与环境变量；日常发版由 `uat.yaml` 通过 `gcloud run services update --image=...` 仅替换镜像。
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、Google Artifact Registry（GAR）容器镜像仓库
// ------------------------------------------------------------------------------

resource "google_artifact_registry_repository" "services" {
  location      = var.region
  repository_id = var.gar_repository_id
  description   = "存放通过全栈 SIT 验证的 MyBatis 路线模块化单体 OCI 镜像（sp-app-flsp-mybatis）。"
  format        = "DOCKER"

  depends_on = [google_project_service.enabled_apis]
}

// 【作用与原理】仅对当前单个 GAR 仓库授予部署 SA `repoAdmin` 最小权限，使其既能推送镜像，
//   也能在 `uat.yaml` UAT-0 探活失败自动回退时彻底删除刚上传的坏 `:sha-<7>` 镜像（绝不扩大到全项目范围）。
resource "google_artifact_registry_repository_iam_member" "deployer_repo_admin" {
  project    = var.project_id
  location   = google_artifact_registry_repository.services.location
  repository = google_artifact_registry_repository.services.name
  role       = "roles/artifactregistry.repoAdmin"
  member     = "serviceAccount:${google_service_account.github_deploy.email}"
}

// ------------------------------------------------------------------------------
// 【分区】二、唯一模块化单体 Cloud Run v2 环境变量拼装
// ------------------------------------------------------------------------------

locals {
  monolith_env = merge(
    {
      SPRING_PROFILES_ACTIVE   = "prod"
      LIQUIBASE_CONTEXTS       = "prod"
      JAVA_TOOL_OPTIONS        = "-XX:MaxRAMPercentage=75.0"
      MESSAGING_PROVIDER       = "gcp-pubsub"
      GCP_PROJECT_ID           = var.project_id
      GCP_PUBSUB_TOPIC_PREFIX  = var.resource_prefix
      GCP_TOPIC_VISITOR_INVITE = google_pubsub_topic.visitor_invite_created.name
      EVENT_PUSH_TOKEN         = local.effective_event_push_token
      CORS_ALLOWED_ORIGINS     = var.cors_allowed_origins
      THYMELEAF_CACHE          = "true"
      // 生产环境走 Cloud Run HTTPS 入口，强制开启管理台 Session Cookie 的 Secure 属性（由 sp_app_flsp_mybatis/application.yaml 读取）
      ADMIN_COOKIE_SECURE = "true"
      ADMIN_USERNAME      = var.admin_username
      ADMIN_PASSWORD      = var.admin_password
      DB_POOL_MAX_SIZE    = "10"
      DB_POOL_MIN_IDLE    = "2"
    },
    local.pg_host != "" ? {
      // 各业务模块的表均已在实体与 SQL 中显式声明 Schema（resume.* / visitor.*），无需在 URL 中拼接 currentSchema
      SPRING_DATASOURCE_URL      = "jdbc:postgresql://${local.pg_host}:${local.pg_port}/${local.pg_db}${local.pg_ssl_q}"
      SPRING_DATASOURCE_USERNAME = local.pg_username
      SPRING_DATASOURCE_PASSWORD = local.pg_password
    } : {},
    local.common_redis_env,
  )
}

// ------------------------------------------------------------------------------
// 【分区】三、MyBatis 路线无状态模块化单体（sp-app-flsp-mybatis）Cloud Run v2
// ------------------------------------------------------------------------------

resource "google_cloud_run_v2_service" "monolith" {
  name                = var.monolith_service_name
  location            = var.region
  ingress             = "INGRESS_TRAFFIC_ALL"
  deletion_protection = var.deletion_protection

  template {
    service_account = google_service_account.cloud_run_runtime.email

    scaling {
      min_instance_count = 0
      max_instance_count = var.cloud_run_max_instances
    }

    // 【作用与原理】仅在开启云托管 Cloud SQL / Memorystore 时挂上 Direct VPC Egress（内网直连且免 Connector 固定月费）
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
      image = var.bootstrap_image

      ports {
        container_port = 8080
      }

      resources {
        limits = {
          cpu    = var.cloud_run_cpu
          memory = var.cloud_run_memory
        }
        cpu_idle          = true
        startup_cpu_boost = true
      }

      dynamic "env" {
        for_each = local.monolith_env
        content {
          name  = env.key
          value = env.value
        }
      }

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
    // 【规则级别】《工程规范》 忽略由 cd.yaml 滚动发布更新的镜像版本，彻底杜绝 Terraform 与 CD 互相覆盖！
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

resource "google_cloud_run_v2_service_iam_member" "monolith_public_invoker" {
  project  = var.project_id
  location = var.region
  name     = google_cloud_run_v2_service.monolith.name
  role     = "roles/run.invoker"
  member   = "allUsers"
}
