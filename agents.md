# 仓库常驻协作规范（`agents.md`）

> 本文件供人类协作者与 AI Agent 在本仓库内长期共同遵守。凡是改代码、调配置、写注释、跑检查或动流水线，都以这里的硬规则为准。想看完整架构图、分层目录与学习导览请读 [doc/instruct.md](./doc/instruct.md)；快速本地启动说明请读 [README.md](./README.md)。

---

## 1. 架构与 20 模块拓扑

- **扁平モノレポ（Monorepo）布局**：全仓 **20 个子模块（12 后端 + 5 前端 + 3 Python）**全部直接平铺在仓库根目录，不套 `backend/`、`frontend/`、`python/` 中间层目录；Gradle 约定插件工程收纳在 `gradle/build-logic/`，不占用根目录。
- **后端 12 个 Gradle 子模块（日本 SIer 主流モジュラーモノリス / 双静态模块化单体，Java 25 + Spring Boot 4.2 + Gradle 9.9.2）**：
  - **`gradle/build-logic/` 5 张约定插件卡（Composite Build）**：
    - `me.eneisyou.put-tool`：Java 25 工具链、`java-library`、BOM、Lombok、`-parameters` 与 JUnit 5；
    - `me.eneisyou.put-lint`：Spotless 格式检查、SpotBugs 缺陷扫描与 JaCoCo（行覆盖率 ≥ 50%）；
    - `me.eneisyou.sit-test`：Gradle 9 `jvm-test-suite` 独立 `integrationTest` 套件与精简 `APP_URL` 透传；
    - `me.eneisyou.sit-build`：Spring Boot、GraalVM Native、Actuator、Swagger UI 与 `bootBuildImage`（仅给 2 个总装入口用）；
    - `me.eneisyou.uat-tool`：仅根目录领取（12 模块 JaCoCo 聚合 `testCodeCoverageReport`、全局唯一 `:installPlaywrightChromium` 与 PlantUML 容器启停）。
  - **2 个公共底座库**：
    - `ja_lib_common`：纯 Java 25 公共契约库（**零 Spring 依赖**），放跨模块直调接口 `ResumeModuleApi` / `VisitorModuleApi`、不可变 DTO、`ApiResponse`、`ResumeUpdatedLocalEvent` 与 `CloudEventEnvelope`；
    - `sp_lib_config`：Spring Boot 4 自动装配基座（CORS、`GlobalExceptionHandler`、`@AuditLog` 审计切面、双云 CloudEvents HTTP Push 发布器与令牌守卫、GraalVM AOT 白名单，以及按需开启的 `@Order(1)` `MonolithApiSecurityAutoConfiguration`）。
  - **8 个 `sp_svc_*` 业务域实现库**（均用 `java-library` 插件，各自独立跑単体テスト和結合テスト，**绝不单独产出 Docker 镜像**）：
    - 简历域：`sp_svc_resume_mybatis` / `sp_svc_resume_jpa`
    - 访客域：`sp_svc_visitor_mybatis` / `sp_svc_visitor_jpa`
    - 数字分身域：`sp_svc_twin_vt` / `sp_svc_twin_r4j`
    - 管理后台 SSR 域：`sp_svc_admin_vendor` / `sp_svc_admin_vanilla`
  - **2 个静态可执行模块化单体入口（真正打 OCI 镜像并上线）**：
    - `sp_app_flsp_mybatis`（主类 `FlspMybatisApplication`）：固定装配 `resume_mybatis + visitor_mybatis + twin_vt + admin_vendor` → 产出无状态镜像 **`sp-app-flsp-mybatis`** → 部署 **GCP Cloud Run**（服务名同名）；
    - `sp_app_flsp_jpa`（主类 `FlspJpaApplication`）：固定装配 `resume_jpa + visitor_jpa + twin_r4j + admin_vanilla` → 产出无状态镜像 **`sp-app-flsp-jpa`** → 部署 **阿里云 FC 3.0**（函数名同名）。
- **模块间通信与云托管基础设施红线**：
  - 同一单体进程内的跨模块同步调用**一律走 Java 接口直调**（`ResumeModuleApi` / `VisitorModuleApi`），严禁自己调自己走回环 HTTP。
  - 全部业务表共享同一台 PostgreSQL 17 实例，按业务域拆成独立 Schema（`resume.t_*`、`visitor.t_*`、`twin` 保留 Schema），**严禁跨 Schema 直接 `JOIN`**。
  - 生产环境直连双云 **マネージドサービス（托管 PostgreSQL 17 与托管 Redis）**，绝不在 Serverless 生产环境里自建数据库容器；Redis 统一承担简历缓存、AI 数字分身会话和 Spring Session 管理台登录态共享。仅慢外部通知事件 `me.eneisyou.visitor.invite.created` 保留 GCP Pub/Sub / 阿里云 EventBridge 的 HTTP Push 回调（`/internal/events/visitor-invite`）。
- **前端 5 个 Dart Pub Workspace 包（Dart 3.14 + Flutter Web）**：
  - `da_pkg_common`（纯 Dart 数据层）、`fl_pkg_widget`（纯展示 UI 层）与 3 套控制变量应用 `fl_app_client_{riverpod,bloc,cubit}` 统一只认 1 个后端入口 `--dart-define=API_BASE_URL`（本地默认 `http://localhost:8080`，生产由 `uat.yaml` 分别注入 Cloud Run / FC 3.0 入口）。
- **Python 3 个 `uv` Workspace 子项目（Python 3.13 + `pyproject.toml`）**：
  - `py_lib_common`（纯 Python 共享底座：15-DoF MicroDuck 规格、3D 数学与跨环境路径解析）、`py_model_blend`（本机 macOS Metal GPU Blender `bpy` 3D 资产工厂：个人肖像 96 帧 `.webp` 渲染 + MicroDuck MJCF 导出）、`py_algo_duckrl`（MuJoCo + `rsl_rl` 强化学习、ONNX/`weights.bin` 导出与 Google Colab CLI 远端训练）。

---

## 2. 双分支三流水线与测试质量门禁

- **双常驻分支 × 三对称流水线（`dev → PR main`，`dev` 长期复用）**：
  - **`put.yaml`**（`dev` 分支 push / PR）：**0 Docker 容器**极速纯 PUT（20 模块静态检查 + 单测 + 覆盖率 + 双总装 AOT + 前端预编译 + Terraform 语法）→ 汇总产出 **`PUT Gate`**；
  - **`sit.yaml`**（`dev → main` PR，合并前触发）：**完整 SIT**（ITa + ITb + 双并行真容器 E2E：`mybatis` 配 `vendor`/`bloc`/`riverpod`，`jpa` 配 `vanilla`/`cubit`/`riverpod`）→ 全绿后**仅推送 2 个单体启动镜像**（`:tree-<12>` & `:sha-<7>`，绝不推 `postgres`/`redis` 等测试辅助镜像、绝不动 `:latest`）至 GHCR → 汇总产出 **`SIT Gate`**；
  - **`uat.yaml`**（PR Merge 合入 `main` 触发，**零镜像构建**）：原子预检 GHCR `:tree-<12>`（缺则立刻报错退出）→ 补挂 `:sha-<main7>` → 双云 1:1 部署 + UAT-0 线上探活 → 探活失败自动秒切旧版/占位镜像，且**仅在正常 `push: [main]` 发版失败时清理 GAR/ACR/GHCR 坏镜像**（`workflow_dispatch` 手动回滚或前进测试绝不删任何已上传镜像）→ 全绿后推进 `:latest` 并汇总产出 **`UAT Gate`**；版本 Release 由站主纯手工在 GitHub 网页按需发布。
- **镜像构建边界**：容器镜像只由 `sit.yaml` 构建并推送（默认 `bootBuildImage` 产出精简 JVM 25 OCI 镜像，GraalVM Native Image 靠 `-PnativeImage=true` 按需开启；备选手动脚本为 `docker/Dockerfile.jvm` 与 `docker/Dockerfile.native`）。**严禁在本地执行任何容器镜像推送**。
- **本地离线验证与品質ゲート（改动对应技术栈后必须跑通）**：
  - **后端 12 模块 PUT 检查**：`./gradlew spotlessCheck spotbugsMain test javadoc compileIntegrationTestJava jacocoTestCoverageVerification testCodeCoverageReport :sp_app_flsp_mybatis:processAot :sp_app_flsp_jpa:processAot --no-daemon`
  - **后端临时容器边界**：临时 PostgreSQL 17 与 Redis 7 容器仅用于結合テスト（Testcontainers `./gradlew integrationTest`）、`sit.yaml` 真容器 E2E（复用 `docker-compose.yaml` + `flsp-net`）或按需本地预览（`docker compose up -d` + `./gradlew :sp_app_flsp_mybatis:bootRun`）。**严禁删除 `docker/postgres/init-schemas.sql`**（`sit.yaml` 与 `docker-compose.yaml` 共同依赖它初始化 `resume` / `visitor` / `twin` 三个 Schema）。
  - **前端 5 包检查**：`dart run build_runner build`（变更模型或 DI 时）、`dart format --output=none --set-exit-if-changed`、`dart analyze`、`dart test`（`da_pkg_common`）与 `flutter test`（`fl_pkg_widget` 及 3 套客户端）。
  - **Python 3 包检查**：`uv run --no-sync ruff format --check py_lib_common py_model_blend py_algo_duckrl`、`uv run --no-sync ruff check py_lib_common py_model_blend py_algo_duckrl`、`uv run --no-sync pytest -m "not bpy and not train and not gpu"`（离线环境加 `--no-sync` 可避免联网重解构建后端）。
  - **IaC（Terraform）检查**：`terraform fmt -check -recursive -diff infra/`，并在 `infra/gcp` 与 `infra/aliyun` 执行 `terraform init -backend=false && terraform validate`（校验完成后**立即清理 `.terraform/` 与 `.terraform.lock.hcl`，切勿遗留未跟踪文件**）。

---

## 3. 代码注释与设计文档规范

- **彻底弃用 `/** ... */` 旧式块注释**：Java 25 与 Dart 统一使用 `///` 原生 Markdown 文档注释；空白 `///` 行尾严禁留空格（配合 Spotless `trimTrailingWhitespace` 检查）。
- **按语言统一的普通注释风格**：
  - Java、Dart、`.kts`、JS、Terraform（`.tf` / `.tfvars.example`，`infra/` 下严禁出现 `#` 注释）统一用 `//`；
  - Python 使用 `#` 行注释与 `"""..."""` 文档字符串（`pyproject.toml` 已忽略 `RUF001~003` 以兼容中文全角标点）；
  - YAML、`.properties` 与 Dockerfile 用 `#`；CSS 用 `/* ... */`；Thymeleaf 局部碎片用 `<!--/* ... */-->`。
- **源码内嵌 PlantUML 图**：在 Java / Dart / Kotlin / Terraform 里画 `@startuml ... @enduml` 时，统一包裹在**无行前缀的普通块注释 `/* ... */`** 中，防止 VS Code PlantUML 插件把 `//` 或 `*` 当成图表语法报错。
- **14 类标准标签与双书名号徽标**：源码注释遵循 [doc/instruct.md](./doc/instruct.md#11-14-个中文和日企标准标签汇总) 定义的 11 类源码标签（`【文件定位】`、`【分区】`、`【注解】`、`【Widget】`、`【作用与原理】`、`【规则级别】`、`【依赖来源】`、`【调用链路】`、`【数据流向】`、`【对比学习】`、`【避坑提醒】`），`doc/design/`（6 篇通用日本 SIer 瀑布工程文档 `01_rdd.md` 〜 `06_uat.md`）额外使用 3 类工程文档标签；规则级别一律写双书名号 **`《框架强制》`、`《工程规范》`、`《架构取舍》`**，严禁在 Java `///` 里写裸 `[中文]`（JDK 25 JEP 467 会把它误解析成 `{@link}` 导致 `javadoc` 报错）。
- **以真实代码为唯一事实来源（严禁脚本批量生成或机械替换）**：
  - 写或改注释前必须先按模块通读上下游代码与跨文件引用关系；发现过时、不准确或与现行架构矛盾的旧注释时，以实际业务代码和配置逻辑为准逐条纠正。
- **逐行目的说明、全参数注释与注解三段式解释**：
  - 关键语句、配置项以及**每一个函数、方法、构造器、记录类的全部参数**都必须写明「代表什么含义、来自哪个上游文件或调用方、起什么作用」，禁止省略成分、掐头去尾或模棱两可。
  - 对 Java / Dart 注解与 Python 装饰器，写清三点：① 加上后在编译期或运行期获得的实际效果；② 是否存在等效替代写法以及为何等效/不等效；③ 本项目选择当前写法的原因。
- **多对多可跳转路径与无隐喻大白话**：
  - 跨文件关联统一使用「仓库根目录相对路径 + 类/方法/配置键」标注（支持多对多引用，不写易随编辑失效的硬编码行号），并确保所引用路径在磁盘真实存在。
  - 全文使用通俗、完整、无歧义的中文大白话说明（保留日企现场/官方专有名词），**不使用比喻或拟人说法**；纯注释改动完成后必须确认未误改任何运行逻辑并跑通对应质量门禁。

---

## 4. Git 操作与保留模板规范

- 除非用户明确要求，**严禁自行执行 `git commit` 或 `git push`**。
- 完整保留 `build.gradle.kts`、`settings.gradle.kts` 与 `pubspec.yaml` 中已注释掉的 GitHub Packages（`maven-publish`、`maven {}`）及 Dart `git:` 独立制品分发参考模板，勿擅自删除。
