// ==============================================================================
// 【文件定位】谷歌云 Terraform 版本约束与官方 Provider 声明（infra/gcp/versions.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 谷歌云海外环境独立 Root Module。
// - 【作用与原理】
//   锁定 Terraform CLI 最低版本（>= 1.9）以及 Google Cloud 官方维护的 `hashicorp/google`
//   Provider 大版本（~> 6.0），确保本地开发与 CI 校验使用同一套资源语法，同时默认把所有
//   资源绑定到 `var.project_id`、`var.region` 并贴上统一项目标签，方便在账单里一键按标签核对开销。
// - 【规则级别】[工程规范] 永远锁定 Provider 主版本（如 `~> 6.0`），避免上游发不兼容大版本把现有基建炸掉。
// - 【调用链路】执行 `terraform init` 时由 Terraform 引擎自动读取并下载对应 Provider 插件。
// ==============================================================================

terraform {
  required_version = ">= 1.9.0"

  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 6.0"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }
}

provider "google" {
  project = var.project_id
  region  = var.region

  default_labels = {
    managed_by  = "terraform"
    environment = var.env
    stack       = "eneisyou-serverless"
  }
}
