# `flsp` — Java 25 + Spring Boot 4.2 + Flutter 3D 叙事全栈「代码即教材」Monorepo

`flsp` 根目录不放具体业务代码，而是统一管理全部 **15 个平铺模块（10 个后端模块 + 5 个前端包）**，同时满足两个核心目标：

1. **「代码即教材（Code-as-Textbook）」全栈对照学习工程**：全仓源码与配置文件统一使用 **11 个标准中文标签** 与通俗完整的大白话注释，把前后端标准分层、依赖注入的对象来源、跨文件调用顺序、数据一步步如何流转、每个 Java/Dart 注解以及 Flutter Widget 的底层原理全部讲透；同类主流技术按**相同业务功能拆成平级对照模块**，方便左右分屏学习（完整导览、标签说明表、分层箭头流程图与全量注解/Widget 索引见 [doc/instruct.md](./doc/instruct.md)）。
2. **个人 3D 滚轮叙事简历展示站与管理后台**：黑·青·橙电影渐变 + 顶部悬浮胶囊导航栏 + 四阶段 3D 滚轮正倒放 + AI 数字分身问答 + 双路线 Thymeleaf 服务端渲染管理后台（视觉规范、组件对应表与 3D 资产替换指南见 [doc/vision.md](./doc/vision.md)）。

---

## 平铺 15 模块总览

### 后端 10 个模块（Java 25 + Spring Boot 4.2 + Gradle 9.9）

| 模块目录 | 职责定位与技术路线 | 本地默认端口（云端自动读 `${PORT}`） |
| :--- | :--- | :---: |
| `ja_lib_common` | 纯 Java 25 公共数据模型与异常库（不依赖 Spring：`ApiResponse`、`PageQuery`、`BusinessException`、`ErrorCode`、`@AuditLog`、跨服务 DTO，以及 Java 25 `record`/`var`/`try-with-resources` 替代旧版 Lombok 写法对照） | 公共依赖库 |
| `sp_lib_config` | Spring Boot 4.2 自动配置公共库（多 `@AutoConfiguration` 条件装配：AOP 操作审计、全局 REST 异常处理、Flutter Web 跨域白名单、GraalVM 原生资源白名单） | 公共依赖库 |
| `sp_svc_resume_jpa` | 简历与作品集服务 · **纯 Spring Data JPA 路线**（`@Version` 自动乐观锁 + JPQL 分组聚合 + Spring Cache + 平台线程 + 四层测试金字塔） | `${PORT:8081}` |
| `sp_svc_resume_mybatis` | 简历与作品集服务 · **纯 MyBatis 4.0.1 路线**（手写 `WHERE version = #{version}` 乐观锁 + `<script>` 动态 SQL + `GROUP BY` 聚合 + Spring Cache + 共享 Liquibase 脚本） | `${PORT:8181}` |
| `sp_svc_visitor_jpa` | 访客互动服务 · **纯 JPA + Java 25 虚拟线程 + `ScopedValue`** + Spring 7 `@ConcurrencyLimit` + **Spring `@Transactional` 全景实战**（`readOnly`、`rollbackFor`、`REQUIRES_NEW` 独立审计、`AFTER_COMMIT` 防假消息、原子点赞）+ RabbitMQ 死信队列 | `${PORT:8082}` |
| `sp_svc_visitor_mybatis` | 访客互动服务 · **纯 MyBatis 4.0.1 + 虚拟线程 + `ScopedValue`** + 等价事务全景、原子 SQL 点赞与 RabbitMQ 死信队列 | `${PORT:8182}` |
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

---

## 本地快速启动（macOS + Colima）

### 1. 启动本地中间件（PostgreSQL 17 + Redis 7 + RabbitMQ 4）
```bash
# 如在 macOS 上使用 Colima 运行 Docker，建议在 ~/.zshrc 里加上下面两行，让 Testcontainers 能自动找到 Docker 引擎：
export DOCKER_HOST="unix://${HOME}/.colima/default/docker.sock"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE="/var/run/docker.sock"

docker compose up -d
```
- RabbitMQ Web 管理台：`http://localhost:15672`（账号 `eneisyou` / 密码 `dev_password`）

### 2. 测试与启动后端微服务（端口互不冲突，可同时拉起左右对比）
```bash
# 一次性运行全部 10 个后端模块测试（含 Spring Boot 4.2 AOT 测试编译）
./gradlew test --no-daemon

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

---

## 容器化与双云部署（谷歌云海外 / 阿里云国内）
- **持续集成门禁（CI）**：[.github/workflows/ci.yaml](./.github/workflows/ci.yaml) 在每次推送或 PR 时并行检验全部 10 个后端模块与 5 个前端包的测试和构建。
- **纯手动双云发布体系（CD）**：[.github/workflows/cd.yaml](./.github/workflows/cd.yaml) 按 11 个可部署模块分块编写（方便未来拆仓），调用后端复用模板 [.github/workflows/cd_sp.yaml](./.github/workflows/cd_sp.yaml)（云端 `linux/amd64` 编镜像 + 容器 `/actuator/health` 冒烟自检 + 推 GHCR → 搬运部署 **谷歌云 GAR + Cloud Run** 与 **阿里云 ACR + SAE 2.0 Web**）与前端复用模板 [.github/workflows/cd_fl.yaml](./.github/workflows/cd_fl.yaml)（独立存储桶同步 **谷歌云 GCS + Cloud CDN** 与 **阿里云 OSS + CDN**）。
- **本地命令行触发示例（需安装并登录 `gh` CLI，绝不通过 `git push` 误触发）**：
  ```bash
  # 仅编译单个微服务并冒烟推送至 GHCR（零第三方云密钥即可验证）
  gh workflow run cd.yaml -f module=sp_svc_twin_vt -f target=ghcr
  # 将已在 GHCR 的镜像发布到谷歌云 Cloud Run 或阿里云 SAE 2.0 Web
  gh workflow run cd.yaml -f module=sp_svc_twin_vt -f target=gcp-gar
  gh workflow run cd.yaml -f module=sp_svc_twin_vt -f target=ali-acr
  # 将单个 Flutter Web 应用发布到谷歌云 GCS+CDN 或阿里云 OSS+CDN
  gh workflow run cd.yaml -f module=fl_app_client_riverpod -f target=gcp-gcs
  gh workflow run cd.yaml -f module=fl_app_client_riverpod -f target=ali-oss
  # 一键全量发布全部 11 个模块到双云（后端自动先跑 ghcr 再并行发双云）
  gh workflow run cd.yaml -f module=all -f target=all
  ```
- **原生容器镜像双方案对照**：方案 A（默认，供 `cd_sp.yaml` 调用）为根目录 [build.gradle.kts](./build.gradle.kts) 中的 Cloud Native Buildpacks；方案 B 为可精细定制底层环境的多阶段 [docker/native.Dockerfile](./docker/native.Dockerfile)。
