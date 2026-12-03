# `flsp` — Java 25 + Spring Boot 4.2 + Flutter 3D 叙事全栈「代码即教材」Monorepo

`flsp` 根目录保持空壳组织结构，全部 **15 个平铺模块（10 后端 + 5 前端）** 围绕**控制变量对照教学**与**个人 3D 简历作品集展示站**双重目标构建：
1. **「代码即教材（Code-as-Textbook）」全栈教学工程**：采用大白话、完整句的四层结构化教学注释，把前后端分层思想、注解原理、官方 Widget 选型、框架强制 vs 工程规范以及跨端来龙去脉直接沉淀在源码与配置文件中；同类主流技术按**相同业务闭环拆分平级模块** 1:1 对照（详见全局导览与分层架构图 [doc/instruct.md](./doc/instruct.md)）。
2. **个人简历 3D 滚轮叙事展示站与管理后台**：黑·青·橙电影渐变 + 悬浮胶囊导航栏 + 四阶段 3D 滚轮正倒放 + AI 数字分身 + 双路线 Thymeleaf SSR 管理后台（视觉与资产蓝图见 [doc/vision.md](./doc/vision.md)）。

---

## 平铺 15 模块全景

### 后端 10 个模块（Java 25 + Spring Boot 4.2 + Gradle 9.9）

| 模块 | 技术路线与独立教学定位 | 本地兜底端口（云端 `${PORT}`） |
| :--- | :--- | :---: |
| `ja_lib_common` | 纯 Java 25 公共契约（零 Spring：`ApiResponse`、`PageQuery`、`BusinessException`、`@AuditLog`、跨服务 DTO 及 Java 25 `record` 替代 Lombok `@Value` 对照） | Library |
| `sp_lib_config` | Spring Boot 4.2 多 `@AutoConfiguration` 自定义 Starter（AOP 审计、全局异常、CORS、AOT 资源白名单） | Library |
| `sp_svc_resume_jpa` | 简历与作品集服务 · **100% 纯 Spring Data JPA**（`@Version` 自动乐观锁 + JPQL 聚合 + Spring Cache + 平台线程 + 四层测试金字塔） | `${PORT:8081}` |
| `sp_svc_resume_mybatis` | 简历与作品集服务 · **100% 纯 MyBatis 4.0.1**（CAS SQL 手写乐观锁 + `<script>` 动态 SQL + `GROUP BY` 聚合 + Spring Cache + 共享 Liquibase `logicalFilePath`） | `${PORT:8181}` |
| `sp_svc_visitor_jpa` | 访客互动服务 · **纯 JPA + Java 25 虚拟线程 + `ScopedValue`** + Spring 7 `@ConcurrencyLimit` + **Spring `@Transactional` 全景深度实战**（`REQUIRES_NEW`、`AFTER_COMMIT`、原子点赞）+ RabbitMQ DLQ | `${PORT:8082}` |
| `sp_svc_visitor_mybatis` | 访客互动服务 · **纯 MyBatis 4.0.1 + 虚拟线程 + `ScopedValue`** + 等价事务全景与原子 SQL 点赞 + RabbitMQ DLQ | `${PORT:8182}` |
| `sp_svc_twin_r4j` | AI 数字分身服务 · **传统稳健 Resilience4j 全家桶路线**（平台线程 + `@CircuitBreaker`/`@RateLimiter`/`@Bulkhead`/`@Retry` + `StringRedisTemplate` + Spring AI 2.0 `@Tool`） | `${PORT:8083}` |
| `sp_svc_twin_vt` | AI 数字分身服务 · **2026 Boot 4 + Java 25 官方推荐生产路线**（虚拟线程 + `ScopedValue` + Spring 7 `@Retryable`/`@ConcurrencyLimit` + Resilience4j `@CircuitBreaker` + `StringRedisTemplate` + Spring AI 2.0） | `${PORT:8183}` |
| `sp_svc_admin_vendor` | 个人管理后台 · **Tailwind v4 Standalone CLI（`static/css/vendor/tailwind.css`）+ 本地 `static/js/vendor/`（HTMX + Alpine.js，零 WebJars）** + 业务域 Thymeleaf 碎片 + Spring Security 7 | `${PORT:8084}` |
| `sp_svc_admin_vanilla` | 个人管理后台 · **纯原生模块化 `static/css/` + 原生 ES `static/js/`（零第三方前端库）** + 对称业务域 Thymeleaf 碎片 + Spring Security 7 | `${PORT:8184}` |

### 前端 5 个包（Dart 3.14 + Flutter `material_ui` + Pub Workspaces）

| 包 / 应用 | 分层定位与技术路线 | 平台目录 |
| :--- | :--- | :---: |
| `da_pkg_common` | **Data 数据层共享包**（零 Flutter：DTO + Dio 请求层 `FlspApiClient` + `Repository` 仓储层统一托管远程调用与离线兜底） | Pure Dart |
| `fl_pkg_widget` | **View 纯展示 UI 共享包**（设计系统 + 动效 + 3D 舞台 + 下沉的全部 6 大纯展示业务视图，零状态管理依赖） | Flutter Pkg |
| `fl_app_client_bloc` | 控制变量前端 1：**纯 `Bloc` 事件驱动** + `get_it`/`injectable` + `go_router` `ShellRoute` + `bloc_test` | `web/` |
| `fl_app_client_cubit` | 控制变量前端 2：**纯 `Cubit` 方法驱动** + `get_it`/`injectable` + `go_router` `ShellRoute` + `bloc_test` | `web/` |
| `fl_app_client_riverpod` | 控制变量前端 3：**纯 `Riverpod`（`@riverpod` 代码生成）+ Riverpod 原生 DI** + `AsyncNotifier`/`family` + `ProviderContainer` 测试（默认发布主线） | `web/` |

---

## 本地快速启动（macOS + Colima）

### 1. 启动基础设施（PostgreSQL 17 + Redis 7 + RabbitMQ 4）
```bash
# 如使用 Colima 运行 Docker，建议在 ~/.zshrc 配置 Testcontainers 兼容变量：
export DOCKER_HOST="unix://${HOME}/.colima/default/docker.sock"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE="/var/run/docker.sock"

docker compose up -d
```
- RabbitMQ 管理台：`http://localhost:15672`（账号 `eneisyou` / 密码 `dev_password`）

### 2. 测试与按需启动后端微服务（端口互不冲突，可并行拉起对照）
```bash
# 一次性运行全部 10 个后端模块测试（含 Spring Boot 4.2 AOT 测试编译）
./gradlew test --no-daemon

# 简历服务（JPA 8081 / MyBatis 8181）
./gradlew :sp_svc_resume_jpa:bootRun
./gradlew :sp_svc_resume_mybatis:bootRun

# 访客服务（JPA 8082 / MyBatis 8182）
./gradlew :sp_svc_visitor_jpa:bootRun
./gradlew :sp_svc_visitor_mybatis:bootRun

# AI 数字分身服务（Resilience4j 8083 / Virtual Threads 8183）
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

# 任选一套状态管理实现启动浏览器预览（未起后端时也会经 Repository 自动回落完整 3D 演示数据）
(cd fl_app_client_riverpod && flutter run -d chrome)
(cd fl_app_client_bloc && flutter run -d chrome)
(cd fl_app_client_cubit && flutter run -d chrome)
```

---

## 容器化与 Serverless（GCP Cloud Run / 阿里云 FC）
- **持续集成门禁（CI）**：[.github/workflows/ci.yaml](./.github/workflows/ci.yaml) 在 push / PR 时并行执行全部 10 个后端模块与 5 个前端包的测试与构建校验。
- **持续部署蓝图（CD，教学注释态）**：[.github/workflows/cd.yaml](./.github/workflows/cd.yaml) 完整演示 8 个微服务源码一次编译 `linux/amd64` GraalVM Native 镜像、双推 **GHCR + GCP Artifact Registry / 阿里云 ACR**、滚动更新 **GCP Cloud Run / 阿里云 FC**，以及前端 `fl_app_client_riverpod`（可一行切 `bloc`/`cubit`）发布至全球 CDN。
- **镜像构建双方案对照**：方案 A 为根 [build.gradle.kts](./build.gradle.kts) 中的 Cloud Native Buildpacks；方案 B 为手控多阶段 [docker/native.Dockerfile](./docker/native.Dockerfile)。
