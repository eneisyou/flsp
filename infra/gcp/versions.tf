// ==============================================================================
// 【文件定位】谷歌云 Terraform 版本约束与官方 Provider 声明（infra/gcp/versions.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 谷歌云海外环境独立 Root Module（与 `infra/aliyun/` 物理隔离）。
// - 【作用与原理】
//   1. 通过 `terraform` 块锁定 Terraform CLI 最低版本（`>= 1.9.0`）以及 `hashicorp/google`（`~> 6.0`）、
//      `hashicorp/random`（`~> 3.6`）两个官方 Provider 插件的版本区间，防止上游发布破坏性大版本导致语法不兼容；
//   2. 通过 `provider "google"` 块把当前 Root Module 创建的全部 GCP 资源统一绑定到目标项目与地域，
//      并自动附带统一账单标签 `default_labels`，便于在 GCP 账单控制台按 `stack` 和 `environment` 核对开销。
// - 【规则级别】《工程规范》生产 IaC 必须使用悲观版本约束（`~>`）锁定 Provider 主版本，
//   保证本地开发、`terraform validate` 与团队协作使用一致的资源 Schema。
// - 【调用链路】
//   * 变量来源：`infra/gcp/variables.tf` 中的 `var.project_id`、`var.region`、`var.env`；
//   * 触发方：本地执行 `terraform init` / `terraform validate` / `terraform apply` 或 `.github/workflows/put.yaml` 静态检查。
// ==============================================================================

// Terraform 引擎与 Provider 插件版本约束声明块。
terraform {
  // 要求本地与 CI 安装的 Terraform CLI 不低于 1.9.0，确保支持现代 HCL 表达式与验证特性。
  required_version = ">= 1.9.0"

  // 显式列出本模块依赖的 Provider 插件源地址与兼容主版本范围。
  required_providers {
    // 谷歌云官方 Provider，用于编排 GAR、Cloud Run v2、VPC、Cloud SQL、Memorystore、Pub/Sub、GCS 与 Cloud CDN。
    google = {
      source  = "hashicorp/google"
      version = "~> 6.0"
    }
    // HashiCorp 官方随机值 Provider，供 `apis_and_iam.tf` 与 `network_and_data.tf` 自动生成高强度随机口令。
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }
}

// 谷歌云默认 Provider 实例配置，被同目录所有 `google_*` 资源自动继承。
provider "google" {
  // 默认目标 GCP 项目 ID（来自 `infra/gcp/variables.tf` 中 `var.project_id`，值在未入库的 `terraform.tfvars` 中填写）。
  project = var.project_id
  // 默认部署地域（来自 `var.region`，默认东京 `asia-northeast1`）。
  region = var.region

  // 为所有支持标签的谷歌云资源自动附加统一元数据，便于按环境筛选和成本分摊统计。
  default_labels = {
    // 标明该云资源由 Terraform 声明式管理，提醒运维人员不要在控制台手工修改造成配置漂移。
    managed_by = "terraform"
    // 区分部署环境（如 `prod` / `staging`），来自 `var.env`。
    environment = var.env
    // 统一项目技术栈标识，便于在跨项目账单报表中单独归集本项目资源费用。
    stack = "eneisyou-serverless"
  }
}
