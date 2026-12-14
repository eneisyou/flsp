# `flsp` — 个人动态 3D 简历网站全栈工程

`flsp` 是一个**个人动态 3D 交互简历网站**的完整全栈项目，覆盖 **Flutter Web 动态 3D 前台展示站**、**Java 25 + Spring Boot 4.2 全栈后端与服务端渲染管理后台**，以及 **Python 3.13 3D 资产渲染与双足机器人仿真工坊**。

同时，本仓库按「代码即教材」的标准编写了全仓逐行与参数级中文注释，并为同一套简历业务提供多组主流技术栈的 1:1 平行对照实现与日本 IT 业界瀑布开发实战文档（架构细节与完整学习路线见 [doc/instruct.md](./doc/instruct.md)）。

---

## 本项目做什么？

- **动态 3D 交互简历前台（Flutter Web）**
  - 采用黑·青·橙电影感渐变视觉与顶部常驻悬浮毛玻璃胶囊导航栏。
  - 通过鼠标滚轮驱动四阶段 3D 叙事（向下正放、向上 100% 原路倒放）：**Stage 1 首屏 3D 肖像开场** → **Stage 2 多机位环绕特写与无卡片 `Résumé` 履历时间线** → **Stage 3 镜头拉远停靠左侧 28%** → **Stage 4 右侧 72% 横向杂志面板（`01 精选项目`、`02 技术栈与架构`、`03 访客留言与面试邀约`、`04 AI 数字分身`）**。
  - 点击项目卡片进入 `/projects/:slug` 时仅替换右侧面板，左侧 3D 舞台原地保活；未启动后端时自动切换本地 3D 演示数据，开箱即可浏览全部页面效果。
- **全栈业务后端与管理后台（Java 25 + Spring Boot 4.2）**
  - 统一提供个人资料/履历/项目/技能 API、访客留言与面试邀约提交、项目点赞统计，以及支持工具调用（`@Tool`）的 **Spring AI 2.0 数字分身问答**。
  - 内置 `/admin` Thymeleaf 服务端渲染管理后台，支持博主登录维护个人简历、项目作品并审核访客留言与邀约。
- **3D 资产与 MicroDuck 双足仿真工坊（Python 3.13）**
  - 通过本机 Blender `bpy` 自动精修个人 3D 胸像、布光并渲染 96 帧 `.webp` 环绕序列供前端舞台使用。
  - 支持 MicroDuck 15-DoF 双足机器人的 MuJoCo MJCF 模型导出、物理稳定性体检与 `rsl_rl` 强化学习训练。

---

## 运行前准备

按你想运行的部分准备对应本地环境即可：

| 运行场景 | 所需工具与版本 |
| :--- | :--- |
| **仅预览 3D 简历前端** | Flutter（Stable，内置 Dart `3.14+`） + Chrome 浏览器 |
| **本地完整全栈启动** | JDK `25`（Temurin 推荐） + Docker Desktop 或 Colima（用于启动临时 PostgreSQL 17 与 Redis 7） |
| **3D 渲染与仿真工坊** | Python `3.13` + `uv` 包管理器（渲染个人 3D 肖像另需 Apple Silicon macOS 环境） |
| **可选工具** | Terraform `1.9+`（双云部署校验）、GitHub CLI `gh`（触发或回滚云端发布） |

---

## 快速启动指南

### 方式 1：只预览 3D 简历前端（无需 Docker 与后端，30 秒启动）

前端内置离线演示数据回退机制，不启动数据库和 Java 后端也能完整体验四阶段 3D 滚轮叙事、项目详情与 AI 分身交互：

```bash
# 1. 在仓库根目录一次性安装 5 个 Dart/Flutter 工作区包依赖
flutter pub get

# 2. 任选一套完全等价的客户端启动 Chrome 预览（三套画面与交互 100% 一致）
(cd fl_app_client_riverpod && flutter run -d chrome)
# 或切换为 Bloc / Cubit 对照客户端：
# (cd fl_app_client_bloc && flutter run -d chrome)
# (cd fl_app_client_cubit && flutter run -d chrome)
```

### 方式 2：本地完整全栈运行（PostgreSQL 17 + Redis 7 + 后端单体 + 管理台 + 前端）

```bash
# 1. 启动本地临时 PostgreSQL 17（自动初始化 resume / visitor / twin 三个 Schema）与 Redis 7
docker compose up -d

# 2. 启动一套模块化单体后端（默认监听 8080 端口，自动执行 Liquibase 建表并写入演示数据）
./gradlew :sp_app_flsp_mybatis:bootRun

# （可选）如需同时启动 JPA 对照单体左右对比，给第二套指定 8081 端口即可：
# PORT=8081 ./gradlew :sp_app_flsp_jpa:bootRun

# 3. 启动 Flutter Web 前台连接本地 8080 后端（默认即指向 http://localhost:8080）
flutter pub get && (cd fl_app_client_riverpod && flutter run -d chrome)
```

启动完成后可直接访问以下本地入口：

| 服务入口 | 本地地址 | 说明 |
| :--- | :--- | :--- |
| **3D 简历展示站** | `flutter run` 输出的 `http://localhost:<端口>` | 默认连接 `http://localhost:8080`；可通过 `--dart-define=API_BASE_URL=...` 切换后端 |
| **管理后台（SSR）** | `http://localhost:8080/admin` | 本地默认开发账号：`admin` / `admin2026` |
| **在线 API 文档** | `http://localhost:8080/swagger-ui.html` | Swagger UI，可直接调试简历、访客与数字分身接口 |
| **健康检查探针** | `http://localhost:8080/actuator/health` | 实时查看应用、PostgreSQL 与 Redis 连接状态 |

> 停止并清理本地临时数据库与 Redis 容器：`docker compose down -v`。

### 方式 3：运行 Python 3D 肖像渲染与 MicroDuck 物理体检

```bash
# 安装工作区依赖（仅做轻量测试可改用 uv sync --all-packages --no-dev --group ci --frozen）
uv sync --all-packages --extra blender --extra train

# 渲染个人 3D 肖像 96 帧 .webp（未放个人 .glb 模型时会自动使用内置占位胸像演示）
uv run py-model-blend avatar --frames 96 --samples 32

# 生成 15-DoF MicroDuck MuJoCo 模型并执行物理稳定性体检
uv run py-model-blend microduck && uv run py-algo-duckrl check-model
```

### 可选：启动本地 PlantUML 服务器预览架构图

如在 VS Code 中配合 PlantUML 插件（端口 `18080`）查看 `doc/design/` 或源码内嵌图表：

```bash
./gradlew startPlantumlServer   # 启动 http://localhost:18080
./gradlew stopPlantumlServer    # 停止并清理容器
```

---

## 仓库顶层结构速览

本仓库采用根目录扁平化 Monorepo 结构，不嵌套语言中间目录：

- **后端（12 模块）**：`ja_lib_common`、`sp_lib_config`、8 个 `sp_svc_*` 业务域库、2 个可执行总装入口 `sp_app_flsp_{mybatis,jpa}`，以及 `gradle/build-logic/` 构建插件；
- **前端（5 包）**：`da_pkg_common`（纯 Dart 数据层）、`fl_pkg_widget`（共享 3D 展示 UI）与 3 套客户端 `fl_app_client_{riverpod,bloc,cubit}`；
- **Python（3 包）**：`py_lib_common`、`py_model_blend`、`py_algo_duckrl`；
- **运维与交付**：`docker/`、`docker-compose.yaml`、`infra/{gcp,aliyun}/`（双云 Terraform）、`.github/workflows/{put,sit,uat}.yaml`；
- **文档与实战教材**：`doc/` 与 `agents.md`。

---

## 延伸文档导航

| 文档 | 内容说明 |
| :--- | :--- |
| **[doc/instruct.md](./doc/instruct.md)** | 全仓 20 模块清单、双静态模块化单体架构、三栈分层图、技术路线对照表、阅读路线、全量注解/Widget 索引与完整测试发布命令大全 |
| **[doc/vision.md](./doc/vision.md)** | 黑·青·橙配色令牌、四阶段 3D 滚轮进度公式、真实 3D 资产替换指南与 Google Stitch 参考提示词 |
| **[doc/design/](./doc/design/)** | 日本 IT 业界 SIer 最佳实践瀑布开发 6 阶段通用教材（[01_rdd](./doc/design/01_rdd.md) 〜 [06_uat](./doc/design/06_uat.md)，以虚构 BtoB ERP 案例贯通 Spring 模块化单体、React / Thymeleaf / Flutter Web 三套假设前端、Python 工具与 GCP 运维全流程） |
| **[agents.md](./agents.md)** | 人类与 AI 长期协作硬规范、双分支三流水线质量门禁、全仓注释标准与 Git 操作红线 |
