# `flsp` — Java 25 + Spring Boot 4.2 + Flutter 3D + Python uv 全栈「代码即教材」Monorepo

`flsp` 根目录不放具体业务代码，而是统一管理全部 **18 个平铺模块（10 个后端模块 + 5 个前端包 + 3 个 Python Workspace 子项目）**，同时满足两个核心目标：

1. **「代码即教材（Code-as-Textbook）」全栈对照学习工程**：全仓源码与配置文件统一使用 **14 个标准中文/日企标签（11 源码通用 + 3 工程文档专用）** 与通俗完整的大白话注释，把前后端标准分层、依赖注入的对象来源、跨文件调用顺序、数据一步步如何流转、每个 Java/Dart 注解以及 Flutter Widget 的底层原理全部讲透；同类主流技术按**相同业务功能拆成平级对照模块**，方便左右分屏学习（完整导览、标签说明表、分层箭头流程图与全量注解/Widget 索引见 [doc/instruct.md](./doc/instruct.md)）。
2. **个人 3D 滚轮叙事简历展示站与管理后台**：黑·青·橙电影渐变 + 顶部悬浮胶囊导航栏 + 四阶段 3D 滚轮正倒放 + AI 数字分身问答 + 双路线 Thymeleaf 服务端渲染管理后台（视觉规范、组件对应表与 3D 资产替换指南见 [doc/vision.md](./doc/vision.md)）。
3. **日本 IT 业界最佳实践瀑布开发实战教材（`doc/design/` 18 篇对称文档 + PlantUML）**：以本仓库真实业务为案例，按 **Spring 后端（`sp_`）**、**Flutter Web 前台（`fl_`）**、**Thymeleaf 管理台（`th_`）** 三条线完整演绎「需求定义 → 基本设计 → 详细设计 → 实装单体测试 → 系统集成测试 → 受入测试」6 大工程阶段的任务、成果物与日本 SIer 行业惯例（目录入口见下方或 [doc/instruct.md](./doc/instruct.md)）。

---

## 平铺 18 模块总览

### 后端 10 个模块（Java 25 + Spring Boot 4.2 + Gradle 9.9）

| 模块目录 | 职责定位与技术路线 | 本地默认端口（云端自动读 `${PORT}`） |
| :--- | :--- | :---: |
| `ja_lib_common` | 纯 Java 25 公共数据模型与异常库（不依赖 Spring：`ApiResponse`、`PageQuery`、`BusinessException`、`ErrorCode`、`@AuditLog`、跨服务 DTO，以及 Java 25 `record`/`var`/`try-with-resources` 替代旧版 Lombok 写法对照） | 公共依赖库 |
| `sp_lib_config` | Spring Boot 4.2 自动配置公共库（多 `@AutoConfiguration` 条件装配：AOP 操作审计、全局 REST 异常处理、Flutter Web 跨域白名单、GraalVM 原生白名单，以及 **六边形端口 + CNCF CloudEvents 1.0 双云 Serverless 事件切换器**） | 公共依赖库 |
| `sp_svc_resume_jpa` | 简历与作品集服务 · **纯 Spring Data JPA 路线**（`@Version` 自动乐观锁 + JPQL 分组聚合 + Spring Cache + 平台线程 + 分层测试金字塔） | `${PORT:8081}` |
| `sp_svc_resume_mybatis` | 简历与作品集服务 · **纯 MyBatis 4.0.1 路线**（手写 `WHERE version = #{version}` 乐观锁 + `<script>` 动态 SQL + `GROUP BY` 聚合 + Spring Cache + 共享 Liquibase 脚本） | `${PORT:8181}` |
| `sp_svc_visitor_jpa` | 访客互动服务 · **纯 JPA + Java 25 虚拟线程 + `ScopedValue`** + Spring 7 `@ConcurrencyLimit` + **Spring `@Transactional` 全景实战**（`readOnly`、`rollbackFor`、`REQUIRES_NEW` 独立审计、`AFTER_COMMIT` 防假消息、原子点赞）+ CloudEvents HTTP Push 幂等消费 | `${PORT:8082}` |
| `sp_svc_visitor_mybatis` | 访客互动服务 · **纯 MyBatis 4.0.1 + 虚拟线程 + `ScopedValue`** + 等价事务全景、原子 SQL 点赞与 CloudEvents HTTP Push 幂等消费 | `${PORT:8182}` |
| `sp_svc_twin_r4j` | AI 数字分身服务 · **传统稳健 Resilience4j 全套路线**（平台线程 + `@CircuitBreaker`/`@Retry`/`@RateLimiter`/`@Bulkhead` + `StringRedisTemplate` + Jackson 3 JSON + Spring AI 2.0 `@Tool`） | `${PORT:8083}` |
| `sp_svc_twin_vt` | AI 数字分身服务 · **2026 Boot 4 + Java 25 推荐生产路线**（虚拟线程 + `ScopedValue` + Spring 7 `@Retryable`/`@ConcurrencyLimit` + Resilience4j `@CircuitBreaker` + `StringRedisTemplate` + Spring AI 2.0 `@Tool`） | `${PORT:8183}` |
| `sp_svc_admin_vendor` | 个人管理后台 · **Tailwind v4 独立命令行编译（`static/css/vendor/tailwind.css`）+ 本地 `static/js/vendor/`（HTMX + Alpine.js，零 WebJars）** + 按业务拆分的 Thymeleaf 模板碎片 + Spring Security 7 | `${PORT:8084}` |
| `sp_svc_admin_vanilla` | 个人管理后台 · **纯原生模块化 `static/css/` + 原生 ES `static/js/`（零第三方前端库）** + 完全对称的 Thymeleaf 模板碎片 + Spring Security 7 | `${PORT:8184}` |

### 前端 5 个包（Dart 3.14 + Flutter `material_ui` + Pub Workspaces）

| 包 / 应用目录 | 所属分层与技术路线 | 目标平台 |
| :--- | :--- | :---: |
| `da_pkg_common` | **Data 数据层共享包**（不依赖 Flutter：`model/` 不可变 Freezed DTO、`client/` Dio 远程请求层、`local/` 离线演示数据源、`repository/` 数据仓储层统一负责并发拉取与断网切换本地数据） | 纯 Dart |
| `fl_pkg_widget` | **View 纯展示界面共享包**（不依赖任何状态管理框架：主题样式、响应容器、动画组件、悬浮胶囊顶栏、3D 舞台与全部 6 个纯展示业务视图） | Flutter 共享包 |
| `fl_app_client_bloc` | 控制变量前端 1：**`lib/domain/usecases/` 5 个业务用例 + 纯 `Bloc` 事件驱动状态层** + `get_it`/`injectable` 依赖注入 + `go_router` `ShellRoute` + `bloc_test` | `web/` |
| `fl_app_client_cubit` | 控制变量前端 2：**`lib/domain/usecases/` 5 个相同业务用例 + 纯 `Cubit` 方法驱动状态层** + `get_it`/`injectable` 依赖注入 + `go_router` `ShellRoute` + `bloc_test` | `web/` |
| `fl_app_client_riverpod` | 控制变量前端 3：**`lib/domain/usecases/` 5 个相同业务用例 + 纯 `Riverpod`（`@riverpod` 代码生成与原生依赖注入）** + `AsyncNotifier`/`family` + `ProviderContainer` 测试（默认发布主线） | `web/` |

### Python 3 个子项目（Python 3.13 + `uv` Workspace + `ruff`）

| 子项目目录 | 职责定位与核心技术路线 | 运行环境 / 算力分工 |
| :--- | :--- | :---: |
| `py_lib_common` | **纯 Python 公共底座**（零重型框架依赖：`MicroDuckSpec` 15-DoF 单一事实来源、`math3d` `(w,x,y,z)` 四元数与重力投影、`contextvars` 链路追踪、`AssetArtifact` SHA-256 清单与跨环境路径解析） | 全环境共享 |
| `py_model_blend` | **Blender `bpy` 3D 资产工厂**（个人 3D 肖像自动精修 + 黑·青·橙 Cycles Metal GPU 光棚 + 96 帧 `.webp`/`.glb` 导出；MicroDuck 15-DoF 外部网格二次加工 + 凸包碰撞体 + 原生 MuJoCo MJCF `duck.xml`/`scene.xml` 自动生成） | 本机 macOS（Metal GPU） |
| `py_algo_duckrl` | **MuJoCo + `rsl_rl` 双足强化学习工坊**（非对称 Actor-Critic 61/64 维 `VecEnv`、50Hz 步态与头嘴表情奖励、ONNX / 脱敏假模型 `dummy_policy.onnx` / ESP32 `weights.bin` 三合一导出、以及 `google-colab-cli` 一键瘦身打包上云 GPU 训练） | 本机验证 + Google Colab GPU |

---

## 本地快速启动（macOS + Colima）

### 1. 启动本地基础设施（PostgreSQL 17 + Redis 7）
```bash
# 如在 macOS 上使用 Colima 运行 Docker，建议在 ~/.zshrc 里加上下面两行，让 Testcontainers 能自动找到 Docker 引擎：
export DOCKER_HOST="unix://${HOME}/.colima/default/docker.sock"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE="/var/run/docker.sock"

docker compose up -d
```

### 2. 质量门禁、测试与启动后端微服务（端口互不冲突，可同时拉起左右对比）
```bash
# 快速零 Docker 校验（格式 + SpotBugs + 10 模块 UT + 覆盖率 + AOT）
./gradlew spotlessCheck spotbugsMain test jacocoTestCoverageVerification processAot --no-daemon

# 真容器 + Playwright for Java 浏览器集成测试（需 Docker；首次先执行 :sp_svc_admin_vendor:installPlaywrightChromium）
./gradlew integrationTest --no-daemon

# 简历服务（JPA 8081 / MyBatis 8181）
./gradlew :sp_svc_resume_jpa:bootRun
./gradlew :sp_svc_resume_mybatis:bootRun

# 访客服务（JPA 8082 / MyBatis 8182）
./gradlew :sp_svc_visitor_jpa:bootRun
./gradlew :sp_svc_visitor_mybatis:bootRun

# AI 数字分身服务（Resilience4j 8083 / 虚拟线程 8183）
./gradlew :sp_svc_twin_r4j:bootRun
./gradlew :sp_svc_twin_vt:bootRun

# Thymeleaf 管理后台（Vendor 8084 / Vanilla 8184，默认开发账号 admin / admin2026）
./gradlew :sp_svc_admin_vendor:bootRun
./gradlew :sp_svc_admin_vanilla:bootRun
```

### 3. 运行与构建三套 Flutter Web 前端展示站
```bash
flutter pub get
(cd da_pkg_common && dart run build_runner build && dart test)
(cd fl_pkg_widget && flutter test)
(cd fl_app_client_bloc && dart run build_runner build && flutter test)
(cd fl_app_client_cubit && dart run build_runner build && flutter test)
(cd fl_app_client_riverpod && dart run build_runner build && flutter test)
dart analyze da_pkg_common fl_pkg_widget fl_app_client_bloc fl_app_client_cubit fl_app_client_riverpod

# 任选一套状态管理实现启动浏览器预览（即使没启动后端，仓储层也会自动切换到本地 3D 演示数据）
(cd fl_app_client_riverpod && flutter run -d chrome)
(cd fl_app_client_bloc && flutter run -d chrome)
(cd fl_app_client_cubit && flutter run -d chrome)
```

### 4. 运行 Python `uv` Workspace（Blender 3D 资产工厂 + MuJoCo / `rsl_rl` + Google Colab CLI）
```bash
# 本机全量安装（Python 3.13 + bpy 5.x + MuJoCo + PyTorch + rsl-rl-lib + ONNX + Ruff）
uv sync --all-packages --extra blender --extra train
uv tool install google-colab-cli

# 代码格式、静态检查与测试（CI 同款轻量测试 vs 本机全量含 bpy & PPO 冒烟）
uv run ruff format --check py_lib_common py_model_blend py_algo_duckrl
uv run ruff check py_lib_common py_model_blend py_algo_duckrl
uv run pytest -m "not bpy and not train and not gpu"
uv run pytest

# 生成 15-DoF MicroDuck MuJoCo MJCF（duck.xml + scene.xml）并做物理稳定性体检
uv run py-model-blend microduck
uv run py-algo-duckrl check-model

# 个人 3D 肖像精修与黑青橙电影光棚渲染（未放真实模型时自动用占位胸像演示；就绪后传 --input-glb）
uv run py-model-blend avatar --frames 96 --samples 32

# Google Colab GPU 远端并行训练（默认 --dry-run 仅瘦身打包并预览命令；加 --execute 正式启动 Colab GPU）
uv run py-algo-duckrl colab-launch --gpu L4 --preset l4 --dry-run
```

---

## 基础设施即代码（Terraform IaC）、全自动 CI/CD 与双云部署（谷歌云海外 / 阿里云国内）
- **双云 Terraform IaC（[infra/gcp/](./infra/gcp/) & [infra/aliyun/](./infra/aliyun/)）**：与 15 个业务模块平级、双云独立 State 互不阻塞，一条 `terraform apply` 自动建齐谷歌云（GAR + Cloud Run + Pub/Sub Push + GCS/Cloud CDN + GitHub OIDC）与阿里云（ACR + **函数计算 FC 3.0 Custom Container** + EventBridge + OSS/CDN）以及可选托管 PostgreSQL/Redis 开关，并通过 `lifecycle { ignore_changes }` 与 `cd.yaml` 零冲突协作；`terraform output` 一键生成 GitHub Variables 配置清单。
- **分支策略（`feat/* → dev → main`）**：日常在 `feat/*` 开发推送零 Actions 开销；合并至 `dev` 按依赖图增量跑 CI；向 `main` 提 PR 跑全仓 15 模块 + Terraform 全量回归；合入 `main` 自动触发 CD。
- **持续集成门禁（CI）**：[.github/workflows/ci.yaml](./.github/workflows/ci.yaml) 覆盖后端 Spotless + SpotBugs + UT + 真实 Docker Testcontainers + Playwright for Java + JaCoCo + `processAot`，前端 `build_runner` 防漂移 + `dart format` + `dart analyze` + 覆盖率测试 + 3 套 Web Release 预编译，以及零凭据 `terraform fmt -check` + `terraform validate`。
- **全自动双云交付流水线（CD）**：[.github/workflows/cd.yaml](./.github/workflows/cd.yaml)（仓库内仅保留 `ci.yaml` 与 `cd.yaml` 两份工作流）在 `push: [main]` 时自动执行 **构建与业务冒烟 → 真实容器全栈 E2E（Playwright Java + Flutter 官方 `integration_test`）→ 推送 GHCR → 双云仅滚动更新镜像与静态资源**；谷歌云（GAR + Cloud Run / GCS + Cloud CDN）与阿里云（ACR + **函数计算 FC 3.0** / OSS + CDN）分别受 `vars.DEPLOY_GCP_ENABLED` 与 `vars.DEPLOY_ALIYUN_ENABLED` 开关控制，未配好密钥或未启用模块均优雅跳过。
- **原生容器镜像双方案对照**：方案 A（默认，供 `cd.yaml` 调用）为根目录 [build.gradle.kts](./build.gradle.kts) 中的 Cloud Native Buildpacks；方案 B 为可精细定制底层环境的多阶段 [docker/native.Dockerfile](./docker/native.Dockerfile)。

---

## 日本 IT 业界瀑布开发实战文档（`doc/design/` 18 篇对称教材 + PlantUML）

- **本地 PlantUML 预览服务**（脚本位于 [gradle/plantuml.gradle.kts](./gradle/plantuml.gradle.kts)，配 VS Code `"plantuml.server": "http://localhost:18080"`）：
  ```bash
  ./gradlew startPlantumlServer   # 后台启动本地 PlantUML 渲染服务器（http://localhost:18080）
  ./gradlew stopPlantumlServer    # 停止并移除容器
  ```
- **跨文档共享全景 `.puml`**：[系统架构拓扑](./doc/design/uml/flsp_system_architecture.puml) · [7 表物理 ER 与 Redis](./doc/design/uml/flsp_database_er.puml) · [6 阶段 V 字模型闭环](./doc/design/uml/flsp_v_model_lifecycle.puml) · [CI/CD 流水线](./doc/design/uml/flsp_cicd_pipeline.puml)

| 阶段 | Spring 后端 (`sp_`) | Flutter Web (`fl_`) | Thymeleaf 管理台 (`th_`) |
| :--- | :--- | :--- | :--- |
| **01. 需求定义文档（要件定義書 / RDD）** | [sp_01_rdd.md](./doc/design/sp_01_rdd.md) | [fl_01_rdd.md](./doc/design/fl_01_rdd.md) | [th_01_rdd.md](./doc/design/th_01_rdd.md) |
| **02. 基本设计文档（基本設計書 / BDD）** | [sp_02_bdd.md](./doc/design/sp_02_bdd.md) | [fl_02_bdd.md](./doc/design/fl_02_bdd.md) | [th_02_bdd.md](./doc/design/th_02_bdd.md) |
| **03. 详细设计文档（詳細設計書 / DDD）** | [sp_03_ddd.md](./doc/design/sp_03_ddd.md) | [fl_03_ddd.md](./doc/design/fl_03_ddd.md) | [th_03_ddd.md](./doc/design/th_03_ddd.md) |
| **04. 实装单体测试（実装・単体テスト / PUT）** | [sp_04_put.md](./doc/design/sp_04_put.md) | [fl_04_put.md](./doc/design/fl_04_put.md) | [th_04_put.md](./doc/design/th_04_put.md) |
| **05. 系统集成测试（システム結合・総合 / SIT）** | [sp_05_sit.md](./doc/design/sp_05_sit.md) | [fl_05_sit.md](./doc/design/fl_05_sit.md) | [th_05_sit.md](./doc/design/th_05_sit.md) |
| **06. 受入测试（ユーザー受入テスト / UAT）** | [sp_06_uat.md](./doc/design/sp_06_uat.md) | [fl_06_uat.md](./doc/design/fl_06_uat.md) | [th_06_uat.md](./doc/design/th_06_uat.md) |
