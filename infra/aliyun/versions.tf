// ==============================================================================
// 【文件定位】阿里云 Terraform 版本约束与官方 Provider 声明（infra/aliyun/versions.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 阿里云国内环境独立 Root Module（与 `infra/gcp/` 物理隔离）。
// - 【作用与原理】
//   1. 锁定 Terraform CLI 最低版本（`>= 1.9.0`）以及阿里云官方 Provider `aliyun/alicloud`（`~> 1.240`，
//      支持函数计算 FC 3.0 Custom Container、EventBridge v2、OSS 独立静态网站子资源与新版 CDN）
//      与 `hashicorp/random`（`~> 3.6`，用于自动生成随机口令）；
//   2. 通过 `provider "alicloud"` 绑定默认地域 `var.region`（访问密钥 `ALICLOUD_ACCESS_KEY` 与
//      `ALICLOUD_SECRET_KEY` 由终端环境变量或 `aliyun configure` 提供，绝不写入本文件）。
// - 【对比学习（为何阿里云同样采用 Terraform HCL 而非阿里云私有 ROS YAML）】
//   1. `aliyun/alicloud` 由阿里云官方维护，资源覆盖度与 ROS 基本一致；
//   2. 谷歌云与阿里云统一采用同一套 HCL 语法与工作流，降低维护两套不同 IaC 模板的认知负担；
//   3. 阿里云 ROS 服务本身原生支持直接托管运行 Terraform 模板目录。
// - 【调用链路】
//   * 变量来源：`infra/aliyun/variables.tf` 中的 `var.region`；
//   * 触发方：本地执行 `terraform init` / `terraform validate` / `terraform apply` 与 `.github/workflows/put.yaml` 静态检查。
// ==============================================================================

// Terraform 引擎与 Provider 插件版本约束声明块。
terraform {
  // 锁定最低 Terraform CLI 版本，与 `infra/gcp/versions.tf` 保持一致。
  required_version = ">= 1.9.0"

  // 声明本 Root Module 依赖的两个官方 Provider 插件及悲观主版本约束。
  required_providers {
    // 阿里云官方 Provider，编排 ACR、RAM、VPC、RDS PostgreSQL、Redis、FC 3.0、EventBridge、OSS 与 CDN。
    alicloud = {
      source  = "aliyun/alicloud"
      version = "~> 1.240"
    }
    // HashiCorp 官方随机值 Provider，供 `network_and_data.tf` 与 `services.tf` 生成高强度随机密码与推送令牌。
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }
}

// 阿里云默认 Provider 实例配置；鉴权凭据自动从 `ALICLOUD_ACCESS_KEY` / `ALICLOUD_SECRET_KEY` 环境变量读取。
provider "alicloud" {
  // 默认部署地域（来自 `infra/aliyun/variables.tf`，默认杭州 `cn-hangzhou`）。
  region = var.region
}
