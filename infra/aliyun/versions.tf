// ==============================================================================
// 【文件定位】阿里云 Terraform 版本约束与官方 Provider 声明（infra/aliyun/versions.tf）
// ------------------------------------------------------------------------------
// - 所属层级：基础设施即代码层（IaC）-> 阿里云国内环境独立 Root Module。
// - 【作用与原理】
//   锁定 Terraform CLI 最低版本（>= 1.9）以及阿里云官方维护的 `aliyun/alicloud` Provider（~> 1.240，
//   原生一等支持函数计算 FC 3.0 Custom Container、EventBridge、OSS 静态网站独立子资源与 CDN）。
// - 【对比学习】
//   为什么阿里云不用私有 ROS YAML 而与谷歌云统一使用 Terraform？
//   1. 两者对阿里云产品覆盖度几乎一致（均由阿里云官方维护）；
//   2. 统一使用标准 HCL 语法管双云，避免团队同时背两套完全不同的 IaC 模板语法；
//   3. 阿里云 ROS 本身支持直接托管运行本目录下的 `.tf` 文件（进可攻、退可守）。
// - 【调用链路】执行 `terraform init` 时自动拉取官方 `aliyun/alicloud` 与 `hashicorp/random` 插件。
// ==============================================================================

terraform {
  required_version = ">= 1.9.0"

  required_providers {
    alicloud = {
      source  = "aliyun/alicloud"
      version = "~> 1.240"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }
}

provider "alicloud" {
  region = var.region
}
