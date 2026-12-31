# ==============================================================================
# 【文件定位】阿里云 Terraform 状态存储后端说明与远程锁模板（infra/aliyun/backend.tf）
# ------------------------------------------------------------------------------
# - 所属层级：基础设施即代码层（IaC）-> 状态文件（State）持久化与并发锁配置。
# - 【作用与原理】
#   Terraform 使用 `terraform.tfstate` 维护声明式配置与阿里云真实资源 ID 之间的对应关系：
#   1. 首次个人单机试跑时保持下方注释即可使用默认本地 `terraform.tfstate`
#      （根目录 `.gitignore` 已忽略 `*.tfstate*`，防止敏感数据库/Redis 密码被误提交到 Git）；
#   2. 正式长期维护或多人协作时，有两种官方托管路径：
#      * 方式 A（阿里云 OSS Remote Backend）：在阿里云预先创建一个开启对象版本控制的专用 OSS 桶
#        （按需搭配 Tablestore 表实现并发锁），取消下方 `backend "oss"` 注释并执行 `terraform init -migrate-state`；
#      * 方式 B（阿里云 ROS 托管 Terraform）：将 `infra/aliyun/` 目录打包上传至阿里云 ROS 控制台，
#        由服务端自动托管 State、展示变更预览并支持失败回滚。
# - 【避坑提醒】
#   `infra/aliyun/` 与 `infra/gcp/` 物理拆分为两份完全独立的 State，单朵云变更或异常互不影响。
# ==============================================================================

# ------------------------------------------------------------------------------
# 【分区】正式环境推荐模板：切换为阿里云 OSS Remote Backend
# （建好专用 OSS 桶 -> 取消下方注释并替换 bucket 名 -> 运行 `terraform init -migrate-state`）
# ------------------------------------------------------------------------------
# terraform {
#   backend "oss" {
#     # 存放 Terraform 状态文件的专用阿里云 OSS 桶名称（建议开启版本控制防误覆盖）。
#     bucket = "your-aliyun-tfstate-bucket"
#     # 状态文件在桶内的目录前缀，按云厂商和环境名隔离。
#     prefix = "eneisyou/aliyun/prod"
#     # 状态对象文件名。
#     key    = "terraform.tfstate"
#     # 状态桶所在阿里云地域，需与目标 OSS 桶一致。
#     region = "cn-hangzhou"
#   }
# }
