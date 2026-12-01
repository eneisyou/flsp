# `flsp` — Java 25 + Spring Boot 4.2 + Flutter 3D 叙事全栈「代码即教材」Monorepo

`flsp` 根目录保持空壳组织结构，全部 9 个后端多模块与前端多包平铺于根目录，承担双重定位：
1. **「代码即教材（Code-as-Textbook）」全栈教学工程**：摒弃冗长外置长文档，采用「四层结构化教学注释」把架构决策、官方组件/注解原理、框架强制 vs 工程规范与跨端引用关系直接沉淀在全部源码、构建脚本、迁移 YAML 与模板中；同类技术按**独立完整业务流程**分工对照（详见全局导览 [doc/instruct.md](./doc/instruct.md)）。
2. **个人简历 3D 滚轮叙事展示站与管理平台**：黑·青·橙电影渐变 + 顶部悬浮胶囊横 Bar（Animated Scrub Jump）+ 四阶段 3D 滚轮正倒放 + AI 数字分身 + Thymeleaf SSR 管理后台（详见视觉与资产指南 [doc/vision.md](./doc/vision.md)）。

---

## 平铺模块结构

| 模块 / 包 | 技术栈与独立教学定位 | 本地端口 |
| :--- | :--- | :--- |
| `ja_lib_common` | 纯 Java 25 公共契约（零 Spring：`ApiResponse`、`PageQuery`、`BusinessException`、`@AuditLog`、跨服务 DTO） | Library |
| `sp_lib_config` | Spring Boot 4.2 多 `@AutoConfiguration` 自定义 Starter（AOP 审计、全局异常、CORS、AOT 资源白名单） | Library |
| `sp_svc_resume` | 简历与作品集服务（**JPA 全套 CRUD + `@Version`** vs **MyBatis 4.0.1 `Skill` 全套 CRUD + 聚合报表** + 独立 Redis Cache Manager + 平台线程池 + 四层测试金字塔） | `${PORT:8081}` |
| `sp_svc_visitor` | 访客留言、面试邀约与点赞统计服务（**Java 25 虚拟线程 + `ScopedValue`** + **Spring 7 `@ConcurrencyLimit`** + 事务提交后异步事件 + RabbitMQ DLQ） | `${PORT:8082}` |
| `sp_svc_twin` | AI 数字分身服务（Java 25 虚拟线程 + `@HttpExchange` + **Resilience4j 2.4.0 `@CircuitBreaker`** + **Spring Data Redis `@RedisHash`** + **Spring AI 2.0.3 `@Tool`**） | `${PORT:8083}` |
| `sp_svc_admin` | 个人管理后台（平台线程池 + Thymeleaf SSR + Spring Security 7 表单登录/CSRF + **Spring 7 `@Retryable`**） | `${PORT:8084}` |
| `da_pkg_common` | 纯 Dart 3.14 公共契约（零 Flutter：`Freezed` 3 + `JsonSerializable` + `package:meta` + `Dio` API 客户端 + 离线兜底） | Package |
| `fl_pkg_widget` | Flutter 设计系统与 3D 叙事舞台（`ThemeExtension`、响应式栅格、**隐式 `GlassCard`** vs **显式 `FadeSlideEntrance`**、悬浮胶囊顶栏、四阶段滚轮阻尼控制器、双引擎 `AvatarStage`） | Package |
| `fl_app_client` | Flutter 多端主应用（一期 Web，`get_it` 9 / `injectable` 3 + **`Bloc` vs `Cubit`** 对照 + 四大消费组件 + `go_router` `ShellRoute` 局域路由） | Web Dev |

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

### 2. 启动与测试后端微服务
```bash
# 运行全部 6 个后端模块测试（含 JPA + MyBatis + Security + Resilience4j + AOT 编译）
./gradlew test --no-daemon

# 按需分别启动 4 个微服务（开启本地 RabbitMQ / Redis 可追加 MQ_ENABLED=true REDIS_ENABLED=true）
./gradlew :sp_svc_resume:bootRun
./gradlew :sp_svc_visitor:bootRun
./gradlew :sp_svc_twin:bootRun
./gradlew :sp_svc_admin:bootRun
```
- **Thymeleaf 管理后台**：打开 `http://localhost:8084/admin`（默认开发账号 `admin` / 密码 `admin2026`，线上请通过 `ADMIN_USERNAME` / `ADMIN_PASSWORD` 注入）
- **OpenAPI / Swagger UI**：`http://localhost:8081/swagger-ui.html`（8082 / 8083 同理）

### 3. 运行与构建 Flutter Web 前台展示站
```bash
flutter pub get
(cd da_pkg_common && dart run build_runner build && dart test)
(cd fl_pkg_widget && flutter test)
(cd fl_app_client && dart run build_runner build && flutter test)
dart analyze da_pkg_common fl_pkg_widget fl_app_client

# 启动开发预览（未启动后端时也会优雅加载完整演示数据与 3D 滚轮交互）
(cd fl_app_client && flutter run -d chrome)
```

---

## 容器化与 Serverless（GCP Cloud Run / 阿里云 FC）
- **持续集成门禁（CI）**：[.github/workflows/ci.yaml](./.github/workflows/ci.yaml) 在 push / PR 时并行执行 Java 25 全量测试与 Flutter Web 静态检查、单测和构建校验。
- **持续部署蓝图（CD，教学注释态）**：[.github/workflows/cd.yaml](./.github/workflows/cd.yaml) 完整演示从仓库源码编译 `linux/amd64` GraalVM Native 镜像、双推 **GHCR + GCP Artifact Registry / 阿里云 ACR**，并自动更新 **GCP Cloud Run / 阿里云 FC** 与 **Flutter Web CDN**。
- **镜像构建双方案对照**：方案 A 为根 [build.gradle.kts](./build.gradle.kts) 中的 Cloud Native Buildpacks（`./gradlew :sp_svc_xxx:bootBuildImage`）；方案 B 为手控多阶段 [docker/native.Dockerfile](./docker/native.Dockerfile)（GraalVM JDK 25 编译 + Distroless `nonroot` 运行时镜像）。
