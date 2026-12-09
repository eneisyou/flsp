// ==============================================================================
// 【文件定位】谷歌云 Artifact Registry 与双层 Cloud Run v2 微服务编排（infra/gcp/services.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 镜像仓库与 Serverless 计算底座。
// - 【作用与原理】
//   1. 创建 Google Artifact Registry（GAR）Docker 私有镜像仓，承接 `.github/workflows/cd.yaml`
//      从 GHCR 同步过来的已验真 `linux/amd64` GraalVM 原生镜像；
//   2. 把 8 个微服务按真实调用依赖拆为两层声明，彻底杜绝 Terraform 循环依赖报错：
//      * **第 1 层（`core_services` 叶子数据服务）**：`sp_svc_resume_{jpa,mybatis}`、`sp_svc_visitor_{jpa,mybatis}`，
//        不依赖其他微服务 URL，直连 PostgreSQL（及可选 Redis）；
//      * **第 2 层（`edge_services` 聚合与后台服务）**：`sp_svc_twin_{r4j,vt}`、`sp_svc_admin_{vendor,vanilla}`，
//        直接引用第 1 层产出的真实 `.uri`，自动注入 `RESUME_SERVICE_URL` 与 `VISITOR_SERVICE_URL`！
//   3. 所有服务均配置 `min_instance_count = 0`（无访问缩容到 0 不收计算费）与 `/actuator/health` 启动探针；
//      并统一自动注入 `MESSAGING_PROVIDER=gcp-pubsub`、`CORS_ALLOWED_ORIGINS` 与 `ADMIN_COOKIE_SECURE=true`。
// - 【避坑提醒（Terraform 与 cd.yaml 防打架黄金法则）】
//   两个 `google_cloud_run_v2_service` 资源上均显式写了 `lifecycle { ignore_changes = [template[0].containers[0].image] }`！
//   这样首次 `terraform apply` 用占位镜像建好服务骨架与环境变量后，日常发版由 `cd.yaml` 通过
//   `gcloud run services update --image=...` 滚动替换新镜像；未来再用 Terraform 调内存或加环境变量时，
//   绝不会把刚刚上线的业务镜像回滚成占位镜像！
// ==============================================================================

// ------------------------------------------------------------------------------
// 【分区】一、Google Artifact Registry（GAR）容器镜像仓库
// ------------------------------------------------------------------------------

resource "google_artifact_registry_repository" "services" {
  location      = var.region
  repository_id = var.gar_repository_id
  description   = "存放通过全栈 E2E 验证的后端 GraalVM 原生微服务 OCI 镜像。"
  format        = "DOCKER"

  depends_on = [google_project_service.enabled_apis]
}

// ------------------------------------------------------------------------------
// 【分区】二、两层微服务元数据与动态环境变量拼装（无循环依赖）
// ------------------------------------------------------------------------------

locals {
  enabled_service_set = toset(var.enabled_services)

  // 第 1 层：无下游微服务 HTTP 依赖的核心数据服务
  core_service_specs = {
    sp_svc_resume_jpa = {
      service_name = "sp-svc-resume-jpa"
      db_schema    = "resume"
      uses_redis   = true
    }
    sp_svc_resume_mybatis = {
      service_name = "sp-svc-resume-mybatis"
      db_schema    = "resume"
      uses_redis   = true
    }
    sp_svc_visitor_jpa = {
      service_name = "sp-svc-visitor-jpa"
      db_schema    = "visitor"
      uses_redis   = false
    }
    sp_svc_visitor_mybatis = {
      service_name = "sp-svc-visitor-mybatis"
      db_schema    = "visitor"
      uses_redis   = false
    }
  }

  // 第 2 层：依赖第 1 层服务 URL 的 AI 数字分身与管理后台服务
  edge_service_specs = {
    sp_svc_twin_r4j = {
      service_name   = "sp-svc-twin-r4j"
      resume_module  = "sp_svc_resume_jpa"
      visitor_module = "sp_svc_visitor_jpa"
      uses_redis     = true
      is_admin       = false
    }
    sp_svc_twin_vt = {
      service_name   = "sp-svc-twin-vt"
      resume_module  = "sp_svc_resume_mybatis"
      visitor_module = "sp_svc_visitor_mybatis"
      uses_redis     = true
      is_admin       = false
    }
    sp_svc_admin_vendor = {
      service_name   = "sp-svc-admin-vendor"
      resume_module  = "sp_svc_resume_jpa"
      visitor_module = "sp_svc_visitor_jpa"
      uses_redis     = false
      is_admin       = true
    }
    sp_svc_admin_vanilla = {
      service_name   = "sp-svc-admin-vanilla"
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

  // 为第 1 层服务按需注入 JDBC 数据源、Liquibase 生产模式、Redis、CORS 与 GCP Pub/Sub 环境变量
  core_service_envs = {
    for k, v in local.active_core_services : k => merge(
      {
        SPRING_PROFILES_ACTIVE                               = "prod"
        LIQUIBASE_CONTEXTS                                   = "prod"
        MESSAGING_PROVIDER                                   = "gcp-pubsub"
        GCP_PROJECT_ID                                       = var.project_id
        ME_ENEISYOU_SP_LIB_CONFIG_MESSAGING_GCP_TOPIC_PREFIX = var.resource_prefix
        EVENT_PUSH_TOKEN                                     = local.effective_event_push_token
        CORS_ALLOWED_ORIGINS                                 = var.cors_allowed_origins
        DB_POOL_MAX_SIZE                                     = "5"
        DB_POOL_MIN_IDLE                                     = "1"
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
// 【分区】三、第 1 层核心微服务（resume_* / visitor_*）Cloud Run v2
// ------------------------------------------------------------------------------

resource "google_cloud_run_v2_service" "core_services" {
  for_each = local.active_core_services

  name                = each.value.service_name
  location            = var.region
  ingress             = "INGRESS_TRAFFIC_ALL"
  deletion_protection = var.deletion_protection

  template {
    service_account = google_service_account.cloud_run_runtime.email

    scaling {
      min_instance_count = 0
      max_instance_count = var.cloud_run_max_instances
    }

    // 【作用与原理】仅在开启云托管 Cloud SQL / Memorystore 时挂上 Direct VPC Egress（纯内网直连且免额外 Connector 固定月费）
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
        for_each = local.core_service_envs[each.key]
        content {
          name  = env.key
          value = env.value
        }
      }

      startup_probe {
        initial_delay_seconds = 1
        timeout_seconds       = 3
        period_seconds        = 5
        failure_threshold     = 12
        http_get {
          path = "/actuator/health"
          port = 8080
        }
      }
    }
  }

  lifecycle {
    // 【规则级别】[工程规范] 忽略由 cd.yaml 滚动发布更新的镜像版本，彻底杜绝 Terraform 与 CD 互相覆盖！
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

resource "google_cloud_run_v2_service_iam_member" "core_public_invoker" {
  for_each = google_cloud_run_v2_service.core_services

  project  = var.project_id
  location = var.region
  name     = each.value.name
  role     = "roles/run.invoker"
  member   = "allUsers"
}

// ------------------------------------------------------------------------------
// 【分区】四、第 2 层聚合与管理后台微服务（twin_* / admin_*）Cloud Run v2
// ------------------------------------------------------------------------------

locals {
  edge_service_envs = {
    for k, v in local.active_edge_services : k => merge(
      {
        SPRING_PROFILES_ACTIVE = "prod"
        RESUME_SERVICE_URL     = try(google_cloud_run_v2_service.core_services[v.resume_module].uri, "http://localhost:8081")
        VISITOR_SERVICE_URL    = try(google_cloud_run_v2_service.core_services[v.visitor_module].uri, "http://localhost:8082")
      },
      v.is_admin ? {
        THYMELEAF_CACHE     = "true"
        ADMIN_COOKIE_SECURE = "true"
        ADMIN_USERNAME      = var.admin_username
        ADMIN_PASSWORD      = var.admin_password
      } : {
        MESSAGING_PROVIDER   = "gcp-pubsub"
        GCP_PROJECT_ID       = var.project_id
        EVENT_PUSH_TOKEN     = local.effective_event_push_token
        CORS_ALLOWED_ORIGINS = var.cors_allowed_origins
      },
      v.uses_redis ? local.common_redis_env : {},
    )
  }
}

resource "google_cloud_run_v2_service" "edge_services" {
  for_each = local.active_edge_services

  name                = each.value.service_name
  location            = var.region
  ingress             = "INGRESS_TRAFFIC_ALL"
  deletion_protection = var.deletion_protection

  template {
    service_account = google_service_account.cloud_run_runtime.email

    scaling {
      min_instance_count = 0
      max_instance_count = var.cloud_run_max_instances
    }

    dynamic "vpc_access" {
      for_each = local.use_private_vpc && each.value.uses_redis ? [1] : []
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
        for_each = local.edge_service_envs[each.key]
        content {
          name  = env.key
          value = env.value
        }
      }

      startup_probe {
        initial_delay_seconds = 1
        timeout_seconds       = 3
        period_seconds        = 5
        failure_threshold     = 12
        http_get {
          path = "/actuator/health"
          port = 8080
        }
      }
    }
  }

  lifecycle {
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

resource "google_cloud_run_v2_service_iam_member" "edge_public_invoker" {
  for_each = google_cloud_run_v2_service.edge_services

  project  = var.project_id
  location = var.region
  name     = each.value.name
  role     = "roles/run.invoker"
  member   = "allUsers"
}
