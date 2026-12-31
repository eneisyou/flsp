# ==============================================================================
# 【文件定位】谷歌云 Terraform 状态存储后端说明与远程锁模板（infra/gcp/backend.tf）
# ------------------------------------------------------------------------------
# - 所属层级：基础设施即代码层（IaC）-> 状态文件（State）持久化与并发锁配置。
# - 【作用与原理】
#   Terraform 依靠 `terraform.tfstate` 文件记录「代码里声明的资源」与「谷歌云上实际创建的资源 ID」
#   之间的映射关系：
#   1. 个人首次单机演练时，保持下方配置处于注释状态即可使用默认本地 `terraform.tfstate`
#      （根目录 `.gitignore` 已忽略 `*.tfstate*`，防止被误提交到 Git）；
#   2. 正式长期维护或多人协作时，应先在 GCP 手工创建一个开启对象版本控制（Object Versioning）的
#      专用 GCS 存储桶，然后取消下方 `backend "gcs"` 注释并执行 `terraform init -migrate-state`：
#      GCS 后端原生提供对象级互斥锁（无需额外建锁表），既能防止并发 `apply` 写坏状态文件，
#      也能避免更换开发机或误删本地目录导致丢失云资源追踪记录。
# - 【避坑提醒】
#   1. 严禁把 `terraform.tfstate` 或 `.terraform.tfstate.lock.info` 提交到 Git：状态文件中以明文保存
#      `random_password` 生成的数据库密码、Redis 密码与 `EVENT_PUSH_TOKEN` 等敏感值；
#   2. 谷歌云与阿里云刻意拆分为 `infra/gcp/` 与 `infra/aliyun/` 两套完全独立的 Root Module 与 State，
#      单朵云变更或故障时互不阻塞。
# ==============================================================================

# ------------------------------------------------------------------------------
# 【分区】正式环境推荐模板：切换为 GCS Remote Backend
# （先建好专用 GCS 桶 -> 取消下方注释并替换 bucket 名 -> 运行 `terraform init -migrate-state`）
# ------------------------------------------------------------------------------
# terraform {
#   backend "gcs" {
#     # 存放 Terraform 状态文件的专用 GCS 存储桶名称（全球唯一，建议开启版本控制防误覆盖）。
#     bucket = "your-gcp-project-tfstate"
#     # 状态文件在桶内的目录前缀，按云厂商与环境隔离（最终路径为 `<prefix>/default.tfstate`）。
#     prefix = "eneisyou/gcp/prod"
#   }
# }
