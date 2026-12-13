# `flsp` — Java 25 + Spring Boot 4.2 + Flutter 3D + Python 全栈「代码即教材」Monorepo

`flsp` 是一个**根目录扁平化、零业务源码**的 20 模块多技术栈 Monorepo（**12 个 Java/Spring 后端模块 + 5 个 Dart/Flutter 前端包 + 3 个 Python `uv` 子项目**），专门服务于三个目标：

1. **个人动态 3D 简历站与双路线管理后台**：黑·青·橙电影感配色 + 顶部悬浮毛玻璃胶囊导航栏 + 四阶段 3D 滚轮正倒放叙事 + AI 数字分身问答 + 两套 Thymeleaf 服务端渲染后台。
2. **「代码即教材（Code-as-Textbook）」全栈对照学习工程**：全仓源码与配置均按统一标签写了小白也能看懂的大白话注释；同一套业务用多组主流生产技术 1:1 平行实现（MyBatis vs JPA、虚拟线程 vs Resilience4j、Tailwind/HTMX vs 原生 CSS/JS、Riverpod vs Bloc vs Cubit），方便左右分屏对照学习。
3. **日本 IT 业界最佳实践瀑布开发实战教材**：围绕本仓库真实业务，完整演绎「需求定义 → 基本设计 → 详细设计 → 实装单体测试 → 系统集成测试 → 受入测试」6 大阶段、覆盖 Spring / Flutter / Thymeleaf 三条线的 18 篇对称工程文档与 PlantUML 图表。

---

## 一眼看懂技术骨架

- **后端（12 个 Gradle 模块 + `gradle/build-logic/` 5 张约定插件卡）**：采用日本 SIer 主流**双静态模块化单体（モジュラーモノリス）**——8 个 `sp_svc_*` 业务域库各自独立测试、同进程内走 Java 接口直调，最终静态装进 2 个无状态可执行容器镜像：
  - **`sp_app_flsp_mybatis`**（`resume_mybatis + visitor_mybatis + twin_vt + admin_vendor`）→ 部署 **GCP Cloud Run**（`sp-app-flsp-mybatis`）；
  - **`sp_app_flsp_jpa`**（`resume_jpa + visitor_jpa + twin_r4j + admin_vanilla`）→ 部署 **阿里云 FC 3.0**（`sp-app-flsp-jpa`）；
  - 生产环境直连双云**托管 PostgreSQL 17**（按域分 Schema）与**托管 Redis**（缓存 / AI 会话 / Spring Session），仅访客邀约慢通知保留 Pub/Sub / EventBridge HTTP Push 回调。
- **前端（5 个 Dart Pub Workspace 包）**：`da_pkg_common`（纯 Dart 数据层，断网自动切本地 3D 演示数据）+ `fl_pkg_widget`（共享纯展示 UI）+ `fl_app_client_{riverpod,bloc,cubit}` 三套 1:1 对照 Flutter Web 应用，统一只认 1 个后端入口 `--dart-define=API_BASE_URL`。
- **Python（3 个 `uv` Workspace 子项目，Python 3.13）**：`py_lib_common` 公共底座 + `py_model_blend`（本机 Metal GPU Blender `bpy` 3D 肖像 96 帧 `.webp` 与 MicroDuck MJCF 工厂）+ `py_algo_duckrl`（MuJoCo + `rsl_rl` 双足强化学习与 Google Colab GPU 一键训练）。
- **交付体系**：双常驻分支（`dev → PR main`，`dev` 长期复用）配合三条对称 GitHub Actions 流水线（`put.yaml` → `PUT Gate`、`sit.yaml` → `SIT Gate`、`uat.yaml` → `UAT Gate`），并与双云 Terraform IaC（`infra/gcp/`、`infra/aliyun/`）解耦协作；版本 Release 由站主在 GitHub 网页手工发布。

---

## 文档直达导航（按需跳转，零重复）

为了避免同一份说明在多个文档里来回复制导致过时，所有详细表格、架构图和完整命令都只维护在一处，请按需要直接点击进入对应章节：

| 你想了解什么？ | 直达文档与具体章节 |
| :--- | :--- |
| **全仓 20 模块清单、5 张 Gradle 插件卡、为什么用双单体、端口规则** | [doc/instruct.md · 二、20 模块整体架构与双静态模块化单体设计](./doc/instruct.md#二20-模块整体架构与双静态模块化单体设计) |
| **Spring / Flutter / Python 三栈标准分层与调用流程图** | [doc/instruct.md · 三、三栈标准分层设计与调用流程图](./doc/instruct.md#三三栈标准分层设计与调用流程图) |
| **左右分屏对照表（MyBatis vs JPA、VT vs R4j、Riverpod vs Bloc vs Cubit 等）** | [doc/instruct.md · 4.1 同业务多技术路线对照学习表](./doc/instruct.md#41-同业务多技术路线对照学习表) |
| **双分支三流水线 CI/CD、双云 Terraform、CloudEvents 事件与测试分层** | [doc/instruct.md · 4.2 工程治理、双云事件、Terraform IaC 与三流水线 CICD 速查](./doc/instruct.md#42-工程治理双云事件terraform-iac-与三流水线-cicd-速查) |
| **新人从零到全栈贯通的 7 站源码阅读路线** | [doc/instruct.md · 五、从零贯通全栈的源码阅读路线图](./doc/instruct.md#五从零贯通全栈的源码阅读路线图) |
| **全仓 14 个标准标签、注释写法约定与全量 Java/Dart 注解 & Widget 索引** | [doc/instruct.md · 一、14 个标签与注释约定](./doc/instruct.md#一全仓统一-14-个标签与注释语法约定) · [六、全仓注解与 Widget 速查索引](./doc/instruct.md#六全仓注解与-widget-速查索引) |
| **日本瀑布开发 6 阶段 18 篇实战教材（`doc/design/`）与 4 张共享 PlantUML** | [doc/instruct.md · 1.3 日本 IT 业界最佳实践瀑布开发实战教材](./doc/instruct.md#13-日本-it-业界最佳实践瀑布开发实战教材) · [`doc/design/uml/`](./doc/design/uml/) |
| **黑·青·橙视觉配色、四阶段 3D 滚轮节奏、替换真实 3D 资产与 Stitch 提示词** | [doc/vision.md · 视觉与交互设计蓝图](./doc/vision.md)（[配色对照](./doc/vision.md#一视觉基调与源码文件对照表) · [滚轮节奏](./doc/vision.md#二四阶段-3d-滚轮叙事节奏) · [3D 资产替换](./doc/vision.md#三替换个人-3d-形象资产指南) · [Stitch 提示词](./doc/vision.md#四google-stitch-专属-4-画板参考提示词)） |
| **仓库长期协作红线、质量门禁、注释铁律与 Git 规范（人机通用）** | [agents.md · 仓库常驻协作规范](./agents.md)（[模块拓扑](./agents.md#1-架构与-20-模块拓扑) · [三流水线门禁](./agents.md#2-双分支三流水线与测试质量门禁) · [注释规范](./agents.md#3-代码注释与设计文档规范) · [Git 红线](./agents.md#4-git-操作与保留模板规范)） |
| **全栈本地检查、Testcontainers、Python/Colab、Terraform 与手动回滚命令大全** | [doc/instruct.md · 七、分层本地验证、启动与发布命令速查](./doc/instruct.md#七分层本地验证启动与发布命令速查) |

---

## 1 分钟本地预览起步

日常业务改动推送 `dev` 即由 GitHub Actions 自动验证；如想在自己电脑先跑起来看看画面，只需下面 4 条最核心命令（完整测试门禁、Python、Terraform 与发布回滚命令请见 [doc/instruct.md §七](./doc/instruct.md#七分层本地验证启动与发布命令速查)）：

```bash
# 1. 启动临时本地 PostgreSQL 17（自动建 3 个 Schema）与 Redis 7
docker compose up -d

# 2. 启动一套模块化单体后端（默认监听 8080；管理台 /admin 账号 admin / admin2026）
./gradlew :sp_app_flsp_mybatis:bootRun

# 3. 任选一套 Flutter Web 客户端预览 3D 简历站（即使不启后端也会自动切到本地演示数据）
flutter pub get && (cd fl_app_client_riverpod && flutter run -d chrome)

# 4. 可选：启动本地 PlantUML 渲染服务器（http://localhost:18080）供 VS Code 预览设计图
./gradlew startPlantumlServer
```
