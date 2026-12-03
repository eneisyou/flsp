# `flsp` 全局学习导航与分层架构手册（Code-as-Textbook 索引）

> **阅读方式**：本项目遵循 **「Code as Text（代码即教材）」** 原则——所有分层理由、注解底层机制、官方 Widget 选型、Java 25 vs Lombok 演进对比、以及私有仓库 / CI-CD 部署说明，均已采用**大白话完整句**直接沉淀在真实可运行的源码与配置文件中。
> 本文件作为**15 模块全局地图、前后端标准分层与调用流指南、源码阅读路线图以及全量 `【注解】` / `【Widget】` 速查表**；视觉与 3D 动效资产蓝图见 [vision.md](./vision.md)。

---

## 一、双栈平铺 15 模块架构全景

根目录为空壳总管（[settings.gradle.kts](../settings.gradle.kts) + [pubspec.yaml](../pubspec.yaml)），全部 **15 个模块（10 后端 + 5 前端）** 平铺于根目录，包名、配置前缀与镜像名全部与仓库名 `flsp` 解耦，且所有对照模块均采用**真实生产可上线写法**：

| 层次 | 后端（Java 25 + Spring Boot 4.2 + Gradle 9.9） | 前端（Dart 3.14 + Flutter `material_ui` + Pub Workspaces） | 对称职责 |
| :--- | :--- | :--- | :--- |
| **纯语言公共基座** | [`ja_lib_common/`](../ja_lib_common/build.gradle.kts)（零 Spring） | [`da_pkg_common/`](../da_pkg_common/pubspec.yaml)（零 Flutter） | 不可变 DTO、`ApiResponse` 响应信封、异常体系 + 前端 Data 仓储层（`Repository` + Dio `FlspApiClient`） |
| **框架公共基座** | [`sp_lib_config/`](../sp_lib_config/build.gradle.kts)（多 `@AutoConfiguration`） | [`fl_pkg_widget/`](../fl_pkg_widget/pubspec.yaml)（设计系统 + 3D 舞台 + 共享纯展示 View） | 跨服务横切能力（AOP 审计/全局异常/CORS/AOT） ↔ 跨应用共享 UI 视图与动效（零状态库依赖） |
| **控制变量业务层** | 简历：`sp_svc_resume_jpa` (`8081`) / `sp_svc_resume_mybatis` (`8181`)<br>访客：`sp_svc_visitor_jpa` (`8082`) / `sp_svc_visitor_mybatis` (`8182`)<br>AI 分身：`sp_svc_twin_r4j` (`8083`) / `sp_svc_twin_vt` (`8183`)<br>管理后台：`sp_svc_admin_vendor` (`8084`) / `sp_svc_admin_vanilla` (`8184`) | 3 套极薄控制变量前端应用（仅留 `web/`）：<br>[`fl_app_client_bloc/`](../fl_app_client_bloc/pubspec.yaml)<br>[`fl_app_client_cubit/`](../fl_app_client_cubit/pubspec.yaml)<br>[`fl_app_client_riverpod/`](../fl_app_client_riverpod/pubspec.yaml) | 后端 4 组 8 服务按持久层/并发韧性/SSR 路线 1:1 对照；前端 3 壳按 Bloc / Cubit / Riverpod 1:1 驱动同一套 3D 界面 |

---

## 二、前后端标准分层设计与箭头调用流程图

> 本章完整列出 Spring Boot 与 Flutter 官方推荐标准分层中**每一个层级与对应目录**（包含企业工程中常见、但本项目当前按需未启用或仅在特定模块出现的目录），并用箭头标出完整调用方向。

### 2.1 Spring Boot 后端务实 4 层架构（顶层平铺目录规范）

#### 调用流向图（由外向内，逐层收口）

```text
外部 HTTP / 浏览器表单 / HTMX 请求
  │
  ▼
[第 1 层 · 控制层]  controller/  ◀── 使用 ──▶  dto/（请求入参、表单对象、字段校验 @Valid）
  │  （只管接请求、做校验、返回 ApiResponse JSON 或 Thymeleaf 视图名，严禁直接碰数据库！）
  ▼
[第 2 层 · 服务层]  service/（核心业务编排、@Transactional 事务边界、发领域事件）
  │  （若涉及 JDK 25 ScopedValue 追踪，通过 context/ 零参数透传上下文）
  ▼
[第 3 层 · 通用能力与集成层（按业务按需存在）]
  ├──▶ manager/（Redis 缓存与会话管理、独立 REQUIRES_NEW 审计事务，防止 Spring AOP 自调用失效）
  ├──▶ client/（@HttpExchange + RestClient 调用下游其他微服务）
  ├──▶ mq/（RabbitMQ 异步事件生产与消费、死信队列 DLQ）
  └──▶ ai/（Spring AI 2.0 @Tool 大模型工具函数）
  │
  ▼
[第 4 层 · 数据访问 / 持久化层]
  ├── JPA 路线模块：   repository/（JpaRepository + JPQL） ◀── 操作 ──▶ entity/（带 @Entity 的可变实体）
  └── MyBatis 路线模块：mapper/（@Mapper + 原生/动态 SQL）  ◀── 操作 ──▶ entity/（无 @Entity 的纯 POJO）
  │
  ▼
基础设施存储与中间件：PostgreSQL 17（由 resources/db/changelog/ Liquibase 管控表结构）/ Redis 7 / RabbitMQ 4
```

#### 后端标准分层目录全清单（含跨层配置与资源目录）

| 所属层次 | 目录名（位于 `me.eneisyou.<module>/` 或 `src/main/resources/` 下） | 职责说明 | 本项目是否存在及分布 |
| :--- | :--- | :--- | :--- |
| **全局配置与入口** | `config/` | 放 `@Configuration` 配置类（缓存开关、Spring Security 规则、`RestClient` 代理、韧性注解开关） | 存在（各微服务按需拥有） |
| **全局配置与入口** | `context/` | 放请求级上下文载体（如 Java 25 `ScopedValue` 追踪码） | 存在（`sp_svc_visitor_*`、`sp_svc_twin_vt`） |
| **全局配置与入口** | `aspect/` / `autoconfigure/` / `properties/` / `aot/` | 自定义 Starter 横切切面、自动装配类、强类型配置属性与 GraalVM AOT 资源提示 | 存在（集中于共享库 `sp_lib_config`） |
| **全局配置与入口** | `scheduler/` 或 `batch/` | 定时任务（`@Scheduled`）或批处理作业入口 | **本项目当前无定时任务需求，故未建此目录**（有定时任务时应与 `controller/` 平级） |
| **第 1 层 · 控制层** | `controller/` | 接收 HTTP 请求（`@RestController` 返回 JSON，`@Controller` 返回 Thymeleaf HTML 模板或碎片） | 存在（全部 8 个微服务） |
| **第 1 层 · 控制层** | `dto/` | 存放请求入参（Java 25 `record`）与后台表单对象；位于顶层与 `controller/` 平级，因为 `controller` 和 `service` 都会使用它 | 存在（全部 8 个微服务；公共响应 DTO 集中在 `ja_lib_common/dto/`） |
| **第 2 层 · 服务层** | `service/` | 承载核心业务规则、事务控制（`@Transactional`）、缓存清理触发与领域事件发布 | 存在（全部 8 个微服务） |
| **第 3 层 · 通用能力层** | `manager/` | 封装 Redis 读写（`@Cacheable` / `StringRedisTemplate`）及需要跨 Bean 调用的独立子事务（`REQUIRES_NEW`），避免同类自调用导致 Spring 代理失效 | 存在（`sp_svc_resume_*`、`sp_svc_visitor_*`、`sp_svc_twin_*`） |
| **第 3 层 · 外部集成层** | `client/` | 存放声明式 HTTP 接口客户端（`@HttpExchange`），专职调用其他微服务接口 | 存在（`sp_svc_twin_*`、`sp_svc_admin_*`） |
| **第 3 层 · 消息集成层** | `mq/` | 存放领域事件对象、RabbitMQ 发布者与 `@RabbitListener` 消费者 | 存在（`sp_svc_resume_*`、`sp_svc_visitor_*`、`sp_svc_twin_*`） |
| **第 3 层 · AI 工具层** | `ai/` | 存放 Spring AI 2.0 `@Tool` 工具类，供大模型按需回调业务方法 | 存在（`sp_svc_twin_*`） |
| **第 4 层 · 持久化层** | `repository/` | Spring Data JPA 数据访问接口（继承 `JpaRepository`，写派生查询与 `@Query` JPQL） | 存在（仅 JPA 路线：`sp_svc_resume_jpa`、`sp_svc_visitor_jpa`） |
| **第 4 层 · 持久化层** | `mapper/` | MyBatis 4.0.1 数据访问接口（`@Mapper` + `@Select`/`@Insert`/`@Update`/`@Delete` 动态 SQL） | 存在（仅 MyBatis 路线：`sp_svc_resume_mybatis`、`sp_svc_visitor_mybatis`） |
| **第 4 层 · 持久化层** | `entity/` | 与数据库表行一一对应的 Java 类（JPA 路线带 `@Entity` 且禁贴 `@Data`；MyBatis 路线为纯 POJO） | 存在（`sp_svc_resume_*`、`sp_svc_visitor_*`） |
| **资源 · 数据库迁移** | `resources/db/changelog/` | Liquibase YAML 建表与增量变更脚本（同域 JPA/MyBatis 共享一致 `logicalFilePath`） | 存在（`sp_svc_resume_*`、`sp_svc_visitor_*`） |
| **资源 · SSR 模板碎片** | `resources/templates/{common,auth,dashboard,projects,visitors}/` | 按业务域拆分的 Thymeleaf 页面与可复用碎片（不设笼统 `fragments/` 目录） | 存在（`sp_svc_admin_vendor`、`sp_svc_admin_vanilla`） |
| **资源 · 静态文件** | `resources/static/{css,js}/`（含 `vendor/`） | 浏览器加载的 CSS 与 JS（`vendor` 版把 Tailwind CLI 产物与 HTMX/Alpine 放 `static/{css,js}/vendor/`；`vanilla` 版放纯原生模块） | 存在（`sp_svc_admin_vendor`、`sp_svc_admin_vanilla`） |

---

### 2.2 Flutter 前端官方标准分层架构（MVVM + 单向数据流 UDF）

Flutter 官方现行架构指南（`docs.flutter.dev/app-architecture`）将前端划分为 **UI 层**、**可选 Domain 层**、**Data 层** 三大层次。在 MVVM 语境下：**V（View）= 视图组件**、**VM（ViewModel）= 状态管理层（Bloc / Cubit / Riverpod Notifier）**、**M（Model）= 不可变数据模型（DTO）+ Data 层（Repository + ApiClient）**。

#### 双向闭环 · 严格单向数据流（Unidirectional Data Flow）图

```text
【正向：用户操作意图向上提交，逐层取数】
浏览器地址栏 / 用户点击与滚轮交互
  │
  ▼
[UI 层 · 路由]      router/（go_router + ShellRoute，决定当前渲染哪个视图与详情覆盖层）
  │
  ▼
[UI 层 · 视图 V]    fl_pkg_widget/views/（纯展示界面）+ 各应用 pages/（极薄胶水层）
  │  ── 向上发出用户意图（Bloc: add(Event) ｜ Cubit/Riverpod: 调用方法）──▶
  ▼
[UI 层 · 状态 VM]   features/<域>/{bloc | cubit | provider}/（管理加载/成功/报错/筛选状态）
  │
  ▼
[可选 · Domain 层]  domain/usecases/（本项目业务尚未复杂到跨多状态机复用编排，故暂不建立）
  │
  ▼
[Data 层 · 仓储 M]  da_pkg_common/repository/（单一真相源：协调远程请求与断网自动降级 DemoResumeData）
  │
  ▼
[Data 层 · 请求 M]  da_pkg_common/client/（FlspApiClient + Dio：无状态发送 HTTP 并解包 ApiResponse）
  │
  ▼
后端 Spring Boot 4 微服务（8081 / 8082 / 8083）

【反向：全新不可变状态向下流动，驱动界面自动重绘】
后端 JSON ──▶ client/ 解包为不可变 DTO ──▶ repository/ 容错组装结果 ──▶ state 层生成全新不可变 State
  ── 状态向下流入（BlocBuilder/BlocSelector/BlocConsumer 或 ref.watch/ref.select）──▶ View 自动局部重绘
```

#### 前端标准分层目录全清单

| 所属大层 | 具体目录位置 | 职责说明 | 本项目是否存在及分布 |
| :--- | :--- | :--- | :--- |
| **UI 层 · 入口与装配** | `fl_app_client_*/lib/main.dart` + `di/` 或 `providers/` | 应用启动入口与依赖注入装配（Bloc/Cubit 用 `di/` 配 `get_it + injectable`；Riverpod 用 `providers/` 原生 DI） | 存在（全部 3 个前端应用） |
| **UI 层 · 路由层** | `fl_app_client_*/lib/router/` | `go_router` 声明式路由与 `ShellRoute` 持久化壳层（跳转 `/projects/:slug` 时左侧 3D 舞台零重建保活） | 存在（全部 3 个前端应用） |
| **UI 层 · 视图层（V）** | `fl_pkg_widget/lib/src/{theme,layout,animation,components,navbar,stage,views}/` + `fl_app_client_*/lib/pages/` | 纯展示设计系统、3D 叙事引擎与 6 大业务视图全部下沉到 `fl_pkg_widget` 共享；各应用 `pages/` 只保留极薄状态绑定胶水 | 存在（零 UI 重复维护） |
| **UI 层 · 状态管理层（VM）** | `fl_app_client_bloc/lib/features/*/bloc/`<br>`fl_app_client_cubit/lib/features/*/cubit/`<br>`fl_app_client_riverpod/lib/features/*/provider/` | 各自用纯 Bloc、纯 Cubit、纯 Riverpod（`@riverpod`）实现相同的 Resume / Visitor / Twin 三大业务状态闭环 | 存在（3 套 1:1 控制变量对照） |
| **Domain 层（官方可选）** | `lib/domain/usecases/` | 当存在极复杂跨页面共享业务规则（如多步结账、风控计价）时封装 `UseCase`；官方明确建议常规页面跳过此层以防过度封装 | **本项目业务清晰，按官方建议暂未建立此目录** |
| **Data 层 · 模型（M）** | `da_pkg_common/lib/src/model/` | 不可变 Freezed 3 DTO、`ApiResponse<T>` 泛型信封与 `ApiException`（1:1 镜像后端 `ja_lib_common`） | 存在（`da_pkg_common`） |
| **Data 层 · 仓储（M）** | `da_pkg_common/lib/src/repository/` | 单一真相源（`ResumeRepository`、`VisitorRepository`、`TwinRepository`），统一负责并发请求、数据合并与断网回落演示数据 | 存在（`da_pkg_common`） |
| **Data 层 · 本地兜底（M）** | `da_pkg_common/lib/src/data/` | 离线演示数据常量源 `DemoResumeData`（镜像后端 Liquibase 种子数据） | 存在（`da_pkg_common`） |
| **Data 层 · 请求层（M）** | `da_pkg_common/lib/src/client/` | 无状态 `FlspApiClient`（Dio 封装超时、HTTP 错误翻译与 JSON 序列化） | 存在（`da_pkg_common`） |
| **Web 宿主目录** | `fl_app_client_*/web/` | Flutter Web SPA 入口 HTML、清单与图标（移动端/桌面端按需随时 `flutter create --platforms=...` 补齐） | 存在（全部 3 个前端应用） |

---

## 三、全仓控制变量教学对照总表

推荐在 IDE 中左右分屏并排打开任意一组对照模块，业务逻辑与接口 100% 一致，看到的差异全是纯粹的技术栈差异：

| 对照维度 | 路线 A（真实生产写法） | 路线 B / C（真实生产写法） |
| :--- | :--- | :--- |
| **简历服务持久层** | **`sp_svc_resume_jpa`** (`8081`)：纯 Spring Data JPA + Hibernate `@Version` 自动乐观锁 + JPQL 聚合（[`ResumeJpaService.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java)） | **`sp_svc_resume_mybatis`** (`8181`)：纯 MyBatis 4.0.1 + 手写 CAS SQL 乐观锁 + `<script>` 动态 SQL（[`ResumeMybatisService.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/service/ResumeMybatisService.java)） |
| **访客服务持久层 + 事务** | **`sp_svc_visitor_jpa`** (`8082`)：纯 JPA + 虚拟线程 + `ScopedValue` + `REQUIRES_NEW` 独立审计 + `@Modifying` 原子点赞（[`VisitorService.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/service/VisitorService.java)） | **`sp_svc_visitor_mybatis`** (`8182`)：纯 MyBatis + 虚拟线程 + `ScopedValue` + `REQUIRES_NEW` + 原子 SQL 点赞（[`VisitorService.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/service/VisitorService.java)） |
| **并发模型与容错韧性** | **`sp_svc_twin_r4j`** (`8083`)：平台线程 + **Resilience4j 四件套**（`@CircuitBreaker`/`@Retry`/`@RateLimiter`/`@Bulkhead`）+ `StringRedisTemplate`（[`TwinKnowledgeService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinKnowledgeService.java)） | **`sp_svc_twin_vt`** (`8183`)：**Java 25 虚拟线程 + `ScopedValue`** + **Spring 7 `@Retryable`/`@ConcurrencyLimit`** + **官方推荐 Resilience4j `@CircuitBreaker`** + `StringRedisTemplate`（[`TwinResilienceConfig.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/config/TwinResilienceConfig.java)） |
| **Redis 生产主流用法** | **声明式 Spring Cache**：`sp_svc_resume_*` 中的 [`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java)（`@Cacheable`/`@CacheEvict`） | **命令式 `StringRedisTemplate`**：`sp_svc_twin_*` 中的 [`TwinSessionManager.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/manager/TwinSessionManager.java)（规范 Key + Jackson 3 `JsonMapper` + 滑动 TTL） |
| **Thymeleaf SSR 后台前端** | **`sp_svc_admin_vendor`** (`8084`)：业务域碎片 + **Tailwind v4 Standalone CLI（`static/css/vendor/tailwind.css`）+ 本地 `static/js/vendor/{htmx,alpine}.min.js`**（零 WebJars，[`head.html`](../sp_svc_admin_vendor/src/main/resources/templates/common/head.html)） | **`sp_svc_admin_vanilla`** (`8184`)：对称业务域碎片 + **纯原生模块化 `static/css/` + 原生 ES `static/js/`**（`fetch` + CSRF + 原生 `<dialog>`，[`head.html`](../sp_svc_admin_vanilla/src/main/resources/templates/common/head.html)） |
| **Flutter 状态管理 & DI** | **`fl_app_client_bloc`**（纯 `Bloc` 事件驱动 + `get_it/injectable`，[`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart)） | **`fl_app_client_cubit`**（纯 `Cubit` 方法驱动 + `get_it/injectable`，[`portfolio_shell_page.dart`](../fl_app_client_cubit/lib/pages/portfolio_shell_page.dart)）<br>**`fl_app_client_riverpod`**（**`@riverpod` 代码生成 + 原生 DI + `AsyncNotifier` + `family` + `ProviderContainer`**，[`portfolio_shell_page.dart`](../fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart)） |
| **Java 25 vs Lombok** | **Java 25 原生替代**：`record` 替代 `@Value`、`var`/`final var` 替代 `val`、`try-with-resources` 替代 `@Cleanup`（[`ResumeContracts.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java)） | **Lombok 不可替代标配**：`@RequiredArgsConstructor`、`@Slf4j`、JPA 实体专用 `@Getter`/`@Setter`/`@EqualsAndHashCode(onlyExplicitlyIncluded=true)`/`@ToString(exclude=...)`（[`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java)） |
| **Native 镜像与动画** | Buildpacks 根 [`build.gradle.kts`](../build.gradle.kts) + [`.github/workflows/cd.yaml`](../.github/workflows/cd.yaml) ｜ 隐式动画 [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) | 多阶段 [`docker/native.Dockerfile`](../docker/native.Dockerfile) ｜ 显式动画 [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) & [`narrative_scroll_controller.dart`](../fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart) |

---

## 四、推荐源码阅读路线图

1. **第 1 站 · 工程骨架与基座**：[`gradle/libs.versions.toml`](../gradle/libs.versions.toml) → [`settings.gradle.kts`](../settings.gradle.kts) → [`build.gradle.kts`](../build.gradle.kts) → [`docker-compose.yaml`](../docker-compose.yaml) → [`.github/workflows/ci.yaml`](../.github/workflows/ci.yaml) & [`.github/workflows/cd.yaml`](../.github/workflows/cd.yaml) → [`ResumeContracts.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java) → [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java)
2. **第 2 站 · 持久层 1:1 对照（简历域）**：并排对比 [`sp_svc_resume_jpa/.../ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) & [`SkillRepository.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/repository/SkillRepository.java) vs [`sp_svc_resume_mybatis/.../ProjectMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/ProjectMapper.java) & [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java)
3. **第 3 站 · 虚拟线程与事务全景（访客域）**：[`VisitorTraceContext.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/context/VisitorTraceContext.java) → [`VisitorAuditManager.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/manager/VisitorAuditManager.java)（`REQUIRES_NEW`）→ [`VisitorService.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/service/VisitorService.java) → [`VisitorEventPublisher.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventPublisher.java)（`AFTER_COMMIT`）→ 并排对比 [`sp_svc_visitor_mybatis/.../ProjectStatsMapper.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/mapper/ProjectStatsMapper.java)
4. **第 4 站 · 容错韧性与 `StringRedisTemplate`（AI 分身域）**：并排对比 [`sp_svc_twin_r4j/.../TwinChatService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinChatService.java) vs [`sp_svc_twin_vt/.../TwinResilienceConfig.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/config/TwinResilienceConfig.java) & [`TwinSessionManager.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/manager/TwinSessionManager.java)
5. **第 5 站 · Thymeleaf 业务碎片与 SSR 双路线（管理后台域）**：并排对比 [`sp_svc_admin_vendor/build.gradle.kts`](../sp_svc_admin_vendor/build.gradle.kts) + [`common/head.html`](../sp_svc_admin_vendor/src/main/resources/templates/common/head.html) + [`visitors/visitor-row.html`](../sp_svc_admin_vendor/src/main/resources/templates/visitors/visitor-row.html) vs [`sp_svc_admin_vanilla/.../visitor-actions.js`](../sp_svc_admin_vanilla/src/main/resources/static/js/visitor-actions.js)
6. **第 6 站 · 前端 Data 仓储 + 共享 3D 视图 + 三方状态管理对照**：[`resume_repository.dart`](../da_pkg_common/lib/src/repository/resume_repository.dart) → [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) → [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) → 并排打开 [`fl_app_client_bloc/.../resume_bloc.dart`](../fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart)、[`fl_app_client_cubit/.../resume_cubit.dart`](../fl_app_client_cubit/lib/features/resume/cubit/resume_cubit.dart) 与 [`fl_app_client_riverpod/.../resume_providers.dart`](../fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart)

---

## 五、全仓全量 `【注解】` 与 `【Widget】` 速查索引表（按出现频次降序，100% 零遗漏）

### 5.1 Java 25 / Spring Boot 4 / 生态全量注解索引（共 121 个不重复注解）

| 注解 | 频次 | 核心作用（大白话速览） | 源码直达 |
| :--- | :---: | :--- | :--- |
| `@Size` | 82 | 校验字符串长度或集合元素数量必须落在允许范围内 | [`ProfileForm.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/dto/ProfileForm.java) |
| `@Test` | 80 | JUnit 5 标记一个可独立执行的自动化测试方法 | [`ApiResponseTest.java`](../ja_lib_common/src/test/java/me/eneisyou/ja_lib_common/ApiResponseTest.java) |
| `@DisplayName` | 80 | 给测试用例起一句中文业务标题，让测试报告一眼看懂测了什么 | [`ApiResponseTest.java`](../ja_lib_common/src/test/java/me/eneisyou/ja_lib_common/ApiResponseTest.java) |
| `@Column` | 53 | 指定 JPA 实体字段对应哪一列、是否允许为空、最大长度或列类型 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@Transactional` | 51 | 为方法划定数据库事务边界（含只读优化、异常回滚规则与 `REQUIRES_NEW` 传播行为） | [`VisitorService.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/service/VisitorService.java) |
| `@Operation` | 48 | OpenAPI / Swagger 写清接口用途摘要，自动生成交互式接口文档 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@NotBlank` | 38 | 校验字符串不能为 null、空串或纯空格 | [`UpsertProfileRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertProfileRequest.java) |
| `@PathVariable` | 38 | 把 URL 路径里的动态占位符（如 `{slug}`、`{id}`）取出来传给方法参数 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@GetMapping` | 34 | 让该方法专门处理指定路径的 HTTP GET 只读查询请求 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@AuditLog` | 32 | 本项目自定义审计注解，由 `sp_lib_config` 切面自动记录操作耗时与成败 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@Autowired` | 30 | 指示 Spring 从容器里按类型注入所需对象（生产代码首选构造器注入，此注解主要用于测试类与多构造器指定） | [`TwinSessionManager.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/manager/TwinSessionManager.java) |
| `@Param` | 29 | 给 SQL 里的命名参数起名字（注意区分 MyBatis 与 Spring Data JPA 两个不同导包） | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) / [`ProjectRepository.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/repository/ProjectRepository.java) |
| `@JsonProperty` | 28 | 指定 Jackson 转 JSON 时的精确字段名（把 Java 驼峰名转为蛇形键名与 Dart 对齐） | [`ResumeContracts.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java) |
| `@PostMapping` | 28 | 让该方法专门处理指定路径的 HTTP POST 新增或动作提交请求 | [`VisitorController.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/controller/VisitorController.java) |
| `@Slf4j` | 24 | Lombok 编译期自动生成 SLF4J 日志字段 `log`，免手写工厂代码 | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@RequiredArgsConstructor` | 24 | Lombok 为所有 `final` 字段生成构造器，配合 Spring 实现推荐的构造器注入 | [`ResumeJpaService.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java) |
| `@Value` | 24 | 从 `application.yaml` 或环境变量读取配置值并填入参数/字段（支持冒号写默认值） | [`AdminHttpClientConfig.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminHttpClientConfig.java) |
| `@Select` | 24 | MyBatis 在接口方法上直接声明查询 SQL（支持 `<script>` 动态拼接条件） | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@RequestBody` | 20 | 让 Spring 用 Jackson 3 把 HTTP 请求体里的 JSON 自动反序列化成 Java 对象 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@Bean` | 18 | 在配置类里把方法返回的对象注册进 Spring 容器供其他组件注入 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@Valid` | 18 | 在参数进入方法前自动触发对象上所有校验注解，不通过则拦截报错或写入 `BindingResult` | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@Component` | 16 | 把普通辅助类（如缓存管理、MQ 收发、AI 工具）注册为 Spring 托管组件 | [`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java) |
| `@SpringBootTest` | 14 | 在测试中拉起完整 Spring Boot 应用容器，用来验证真实代理、事务与全链路行为 | [`TwinVtResilienceIntegrationTest.java`](../sp_svc_twin_vt/src/test/java/me/eneisyou/sp_svc_twin_vt/TwinVtResilienceIntegrationTest.java) |
| `@Getter` | 13 | Lombok 自动生成所有字段的读取方法（JPA 实体和枚举类的安全首选） | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@Configuration` | 13 | 声明一个 Spring Java 配置类，集中定义内部 `@Bean` 与全局功能开关 | [`AdminSecurityConfig.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminSecurityConfig.java) |
| `@RequestMapping` | 12 | 给整个 Controller 类统一加上 URL 路径前缀 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@GetExchange` | 12 | Spring 7 声明式 HTTP 客户端发起 GET 请求调下游微服务 | [`ResumeHttpClient.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/client/ResumeHttpClient.java) |
| `@Setter` | 11 | Lombok 为可变字段生成修改方法（用于 JPA 实体和 Thymeleaf 表单对象） | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@WithMockUser` | 11 | 在安全测试里直接模拟一个已登录用户与角色，不用每次先发登录请求 | [`AdminVendorSecurityTest.java`](../sp_svc_admin_vendor/src/test/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorSecurityTest.java) |
| `@Service` | 10 | 标记核心业务编排层组件并交给 Spring 容器管理与代理增强 | [`ResumeJpaService.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java) |
| `@ToolParam` | 10 | Spring AI 2.0 为大模型工具参数补充中文含义说明，自动生成函数调用 Schema | [`TwinResumeAiTools.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/ai/TwinResumeAiTools.java) |
| `@ActiveProfiles` | 9 | 让测试类强制启用 `test` 环境配置（切到独立 H2 内存库） | [`VisitorServiceTest.java`](../sp_svc_visitor_jpa/src/test/java/me/eneisyou/sp_svc_visitor_jpa/VisitorServiceTest.java) |
| `@Retryable` | 9 | Spring Framework 7 原生零外部依赖自动重试（指数退避 + 随机抖动，仅用于幂等读） | [`AdminGatewayService.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/service/AdminGatewayService.java) |
| `@Data` | 8 | Lombok 一键生成 Getter/Setter/equals/hashCode/toString（仅用于纯 POJO、MyBatis 实体或表单，严禁贴在 JPA `@Entity` 上） | [`SkillEntity.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/entity/SkillEntity.java) |
| `@Builder` | 8 | Lombok 生成链式建造者 API，解决多字段对象构造参数易写错顺序的痛点 | [`PageQuery.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/PageQuery.java) |
| `@NoArgsConstructor` | 8 | Lombok 生成无参构造器，供框架反射反序列化使用 | [`SkillEntity.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/entity/SkillEntity.java) |
| `@AllArgsConstructor` | 8 | Lombok 生成全参构造器，配合 `@Builder` 一起使用 | [`SkillEntity.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/entity/SkillEntity.java) |
| `@SpringBootApplication` | 8 | 标记 Spring Boot 启动类，开启自动装配与同包组件扫描 | [`ResumeJpaApplication.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaApplication.java) |
| `@ToString` | 8 | Lombok 自动生成便于排错的字符串输出，可用 `exclude` 屏蔽手机号/邮箱等隐私字段 | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@HttpExchange` | 8 | 声明一个由 Spring 7 自动生成动态代理的跨服务 HTTP 客户端接口 | [`ResumeHttpClient.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/client/ResumeHttpClient.java) |
| `@Controller` | 8 | 声明服务端渲染控制器，返回逻辑模板名交给 Thymeleaf 渲染 HTML | [`VisitorAdminController.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/controller/VisitorAdminController.java) |
| `@Builder.Default` | 7 | 让 Lombok `@Builder` 保留字段上写的初始默认值，不被重置成 0 或 null | [`PageQuery.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/PageQuery.java) |
| `@EqualsAndHashCode` | 7 | 配合 `onlyExplicitlyIncluded = true` 让 JPA 实体仅按主键比较相等，避开集合丢对象大坑 | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@Entity` | 7 | 标记该类是交给 Hibernate 管理的 JPA 数据库表映射实体 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@Table` | 7 | 显式指明 JPA 实体对应的物理数据库表名 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@Id` | 7 | 声明 JPA 实体对应的数据库主键列 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@GeneratedValue` | 7 | 声明主键由数据库自增列（`IDENTITY`）自动分配 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@EqualsAndHashCode.Include` | 7 | 把主键 `id` 单独加入 `equals`/`hashCode` 比较白名单 | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@Mapper` | 7 | 告诉 MyBatis 扫描该接口并在启动时自动生成执行 SQL 的代理实现 | [`ProjectMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/ProjectMapper.java) |
| `@Insert` | 7 | MyBatis 在接口方法上直接声明插入数据的 INSERT 语句 | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@Options` | 7 | 配置 MyBatis 插入后把数据库自增主键自动填回实体对象的 `id` 字段 | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@RestController` | 6 | 组合了 `@Controller` 与 `@ResponseBody`，返回值直接序列化为 JSON 响应 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@Tag` | 6 | 在 Swagger UI 文档里为当前 Controller 下所有接口归入同一分组标题 | [`VisitorController.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/controller/VisitorController.java) |
| `@PutMapping` | 6 | 映射 HTTP PUT 幂等全量更新请求 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@RequestParam` | 6 | 读取 URL 问号后面的查询参数（如 `?category=Backend`） | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@DeleteMapping` | 6 | 映射 HTTP DELETE 删除资源请求 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@Update` | 6 | MyBatis 在接口方法上直接声明修改数据的 UPDATE 语句（含手写 CAS 乐观锁与原子点赞） | [`ProjectMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/ProjectMapper.java) |
| `@JsonAlias` | 6 | 让 Jackson 反序列化同时兼容蛇形与驼峰多个输入字段名 | [`CreateVisitorMessageRequest.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/dto/CreateVisitorMessageRequest.java) |
| `@RabbitListener` | 6 | 让方法持续监听指定 RabbitMQ 队列，收到消息自动触发消费 | [`VisitorEventConsumer.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventConsumer.java) |
| `@QueueBinding` | 6 | 在消费者注解内一次性声明队列、交换机和路由键之间的投递关系 | [`VisitorEventConsumer.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventConsumer.java) |
| `@Queue` | 6 | 声明 RabbitMQ 持久化队列属性及附加参数 | [`VisitorEventConsumer.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventConsumer.java) |
| `@Exchange` | 6 | 声明 RabbitMQ 交换机名称与类型（如 Topic） | [`TwinResumeSyncListener.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/mq/TwinResumeSyncListener.java) |
| `@BeforeEach` | 6 | JUnit 5 在每个测试方法开跑之前执行前置初始化或清理 | [`AdminVendorSecurityTest.java`](../sp_svc_admin_vendor/src/test/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorSecurityTest.java) |
| `@MockitoBean` | 6 | Spring Boot 4 新一代测试替换容器 Bean 的 Mock 注解（取代已废弃的 `@MockBean`） | [`TwinR4jResilienceIntegrationTest.java`](../sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jResilienceIntegrationTest.java) |
| `@Tool` | 6 | Spring AI 2.0 把普通 Java 方法暴露给大模型作为可主动调用的工具函数 | [`TwinResumeAiTools.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/ai/TwinResumeAiTools.java) |
| `@ConditionalOnProperty` | 5 | 只有配置文件里指定开关等于目标值时，才把该组件装配进容器（例如关闭 MQ） | [`VisitorEventConsumer.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventConsumer.java) |
| `@Query` | 5 | 在 JPA Repository 上手写 JPQL 语句实现复杂模糊搜索、聚合报表或原子更新 | [`SkillRepository.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/repository/SkillRepository.java) |
| `@EnableResilientMethods` | 5 | 开启 Spring Framework 7 原生韧性注解（`@Retryable` / `@ConcurrencyLimit`）拦截支持 | [`TwinResilienceConfig.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/config/TwinResilienceConfig.java) |
| `@ResponseBody` | 5 | 在普通 SSR `@Controller` 里让个别方法直接输出 JSON 或空响应体（供原生 `fetch` / HTMX 删除使用） | [`VisitorAdminController.java`](../sp_svc_admin_vanilla/src/main/java/me/eneisyou/sp_svc_admin_vanilla/controller/VisitorAdminController.java) |
| `@Min` | 4 | 校验数值字段不能小于指定下限 | [`UpsertSkillRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertSkillRequest.java) |
| `@ExceptionHandler` | 4 | 告诉全局异常处理类专门捕获哪一种异常并转成统一错误响应 | [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java) |
| `@AutoConfigureMockMvc` | 4 | 自动装配 `MockMvc`，不用起真实端口就能模拟完整 HTTP 请求与过滤器链 | [`ResumeJpaControllerTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaControllerTest.java) |
| `@Pattern` | 4 | 用正则表达式约束字符串格式（如 slug 只允许小写字母、数字和短横线） | [`UpsertProjectRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertProjectRequest.java) |
| `@Email` | 4 | 校验字符串必须符合合法电子邮箱格式 | [`UpsertProfileRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertProfileRequest.java) |
| `@Delete` | 4 | MyBatis 在接口方法上直接声明删除数据的 DELETE 语句 | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@Argument` | 4 | 给 RabbitMQ 队列传入扩展参数（如 `x-dead-letter-exchange` 指定死信目的地） | [`VisitorEventConsumer.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventConsumer.java) |
| `@Mock` | 4 | Mockito 为纯单元测试创建隔离替身对象，无需启动 Spring 容器 | [`TwinR4jChatServiceTest.java`](../sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jChatServiceTest.java) |
| `@PostExchange` | 4 | Spring 7 声明式 HTTP 客户端发起 POST 请求 | [`ResumeAdminClient.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/client/ResumeAdminClient.java) |
| `@ModelAttribute` | 4 | 把 HTML 表单提交的一组字段自动组装进 Java 表单对象 | [`ResumeAdminController.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/controller/ResumeAdminController.java) |
| `@DeleteExchange` | 4 | Spring 7 声明式 HTTP 客户端发起 DELETE 请求 | [`VisitorAdminClient.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/client/VisitorAdminClient.java) |
| `@Max` | 3 | 校验数值字段不能大于指定上限 | [`UpsertSkillRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertSkillRequest.java) |
| `@ConditionalOnMissingBean` | 3 | 只有业务微服务自己没提供同类 Bean 时，Starter 才注册默认兜底实现 | [`AuditAopAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/AuditAopAutoConfiguration.java) |
| `@ConcurrencyLimit` | 3 | Spring 7 原生并发限流，配合 Java 25 虚拟线程防止海量并发瞬间打满下游连接池 | [`TwinChatService.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/service/TwinChatService.java) |
| `@AutoConfiguration` | 2 | Spring Boot 4 自定义 Starter 自动配置类标记（登记在 `AutoConfiguration.imports` 中） | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@Override` | 2 | 让 Java 编译器核对该方法确实正确覆写了父类或接口定义 | [`SpLibConfigRuntimeHints.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aot/SpLibConfigRuntimeHints.java) |
| `@Testcontainers` | 2 | JUnit 5 自动托管测试用 Docker 容器启停（无 Docker 时优雅跳过） | [`ResumeJpaSystemIntegrationTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaSystemIntegrationTest.java) |
| `@Container` | 2 | 声明需要由 Testcontainers 自动拉起和销毁的真实 PostgreSQL 17 容器 | [`ResumeJpaSystemIntegrationTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaSystemIntegrationTest.java) |
| `@ServiceConnection` | 2 | Spring Boot 4 自动把测试容器随机端口和账号密码注入数据源，免手写测试 URL | [`ResumeJpaSystemIntegrationTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaSystemIntegrationTest.java) |
| `@EnableCaching` | 2 | 启用 Spring Cache 缓存拦截（放在独立配置类里避免影响 `@DataJpaTest` 切片测试） | [`ResumeCacheConfig.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/config/ResumeCacheConfig.java) |
| `@Cacheable` | 2 | 方法执行前先查缓存，命中直接返回，未命中再查数据库并回填缓存 | [`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java) |
| `@CacheEvict` | 2 | 数据修改成功后自动清除旧缓存，保证后续读到最新内容 | [`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java) |
| `@Modifying` | 2 | 告诉 Spring Data JPA 这条 `@Query` 是修改数据的 UPDATE/DELETE，并清理一级缓存防止读到旧值 | [`ProjectStatsRepository.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/repository/ProjectStatsRepository.java) |
| `@EnableAsync` | 2 | 开启 Spring 异步执行支持（虚拟线程开启时自动交由虚拟线程调度） | [`VisitorResilienceConfig.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/config/VisitorResilienceConfig.java) |
| `@PatchMapping` | 2 | 映射 HTTP PATCH 局部状态修改请求（如审核通过留言） | [`VisitorController.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/controller/VisitorController.java) |
| `@Async` | 2 | 把发通知等耗时副操作放到后台线程异步执行，不拖慢主接口返回 | [`VisitorEventPublisher.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventPublisher.java) |
| `@TransactionalEventListener` | 2 | 等外层数据库事务真正提交成功（`AFTER_COMMIT`）后再执行事件回调，杜绝回滚发假消息 | [`VisitorEventPublisher.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventPublisher.java) |
| `@ExtendWith` | 2 | 为 JUnit 5 挂上 Mockito 扩展，自动初始化测试类里的 `@Mock` 字段 | [`TwinR4jChatServiceTest.java`](../sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jChatServiceTest.java) |
| `@SuppressWarnings` | 2 | 在已确认类型安全的单元测试泛型 Mock 处安静屏蔽编译器冗余告警 | [`TwinR4jChatServiceTest.java`](../sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jChatServiceTest.java) |
| `@CircuitBreaker` | 2 | Resilience4j 2.4.0 断路器：下游连续报错时自动跳闸快速失败并改走降级方法 | [`TwinKnowledgeService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinKnowledgeService.java) |
| `@EnableWebSecurity` | 2 | 启用 Spring Security 7 Web 安全过滤链以生效自定义登录与 CSRF 规则 | [`AdminSecurityConfig.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminSecurityConfig.java) |
| `@EnableMethodSecurity` | 2 | 启用方法级别的权限校验注解能力（如 `@PreAuthorize`） | [`AdminSecurityConfig.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminSecurityConfig.java) |
| `@PutExchange` | 2 | Spring 7 声明式 HTTP 客户端发起 PUT 全量更新请求 | [`ResumeAdminClient.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/client/ResumeAdminClient.java) |
| `@PatchExchange` | 2 | Spring 7 声明式 HTTP 客户端发起 PATCH 局部更新请求（需配 JDK HttpClient） | [`VisitorAdminClient.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/client/VisitorAdminClient.java) |
| `@Target` | 1 | Java 元注解，规定自定义注解只能贴在方法等指定位置上 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@Retention` | 1 | Java 元注解，设为 `RUNTIME` 让程序跑起来后 AOP 还能读取到注解信息 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@Documented` | 1 | Java 元注解，让自定义注解随 Javadoc 文档一起生成展示 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@JsonInclude` | 1 | 让 Jackson 在输出 JSON 时跳过值为 null 的字段，节省网络传输体积 | [`ApiResponse.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java) |
| `@JsonFormat` | 1 | 指定日期时间字段输出为标准 ISO-8601 字符串格式 | [`ApiResponse.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java) |
| `@RestControllerAdvice` | 1 | 全局拦截所有 `@RestController` 抛出的异常，统一包装成标准 JSON 错误信封 | [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java) |
| `@ConfigurationProperties` | 1 | 把配置文件中指定前缀下的整组配置项自动装进不可变 Java Record | [`SpLibConfigProperties.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/properties/SpLibConfigProperties.java) |
| `@Aspect` | 1 | 声明一个 AOP 切面类，集中封装日志审计等横切公共逻辑 | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@Around` | 1 | AOP 环绕通知：在目标方法执行前后自动包上一层计时与异常记录逻辑 | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@ConditionalOnClass` | 1 | 只有项目真的引入了 AspectJ 相关类时，才装配审计切面配置 | [`AuditAopAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/AuditAopAutoConfiguration.java) |
| `@ConditionalOnWebApplication` | 1 | 仅在 Servlet Web 应用下生效，防止纯命令行程序误加载 Web 异常处理器 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@EnableConfigurationProperties` | 1 | 显式启用指定配置属性类并注册到 Spring 容器中 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@ImportRuntimeHints` | 1 | 提前告知 GraalVM Native 编译期需要打包进二进制的模板与 YAML 资源白名单 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@DataJpaTest` | 1 | Spring Boot 4.2 JPA 切片测试：只起持久层和内存库，极速验证 Repository 与 SQL | [`ResumeJpaRepositorySliceTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaRepositorySliceTest.java) |
| `@Version` | 1 | JPA 自动乐观锁版本号列：更新时自动校验版本防并发互相覆盖 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@Retry` | 1 | Resilience4j 重试注解：下游短暂网络抖动时自动按配置重发请求 | [`TwinKnowledgeService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinKnowledgeService.java) |
| `@RateLimiter` | 1 | Resilience4j 限流注解：控制单位时间内进入 AI 对话接口的最大次数，保护大模型费用 | [`TwinChatService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinChatService.java) |
| `@Bulkhead` | 1 | Resilience4j 信号量舱壁隔离：限制同时在跑的 AI 调用并发数，防止拖垮整个服务 | [`TwinChatService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinChatService.java) |

---

### 5.2 Dart 3.14 / Freezed 3 / Injectable 3 / Riverpod 4 / `package:meta` 全量注解索引（共 17 个不重复注解）

| 注解 | 频次 | 核心作用（大白话速览） | 源码直达 |
| :--- | :---: | :--- | :--- |
| `@override` | 108 | 让 Dart 编译器确认当前方法确实覆写了父类或接口里定义的方法，防手误拼错 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@Default` | 65 | 给 Freezed 不可变类的可选参数指定安全默认值（如空列表或 `false`） | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@JsonKey` | 29 | 告诉代码生成器把后端蛇形 JSON 键名（如 `trace_id`）对应到 Dart 驼峰属性 | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@freezed` | 22 | 编译期自动生成不可变数据类、`copyWith`、值相等比较与 `sealed` 穷尽模式匹配 | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@Named` | 18 | 当容器里存在多个同类型对象（如 3 个 `String` 地址）时，贴上名字标签以便按名精准注入 | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@Riverpod` | 11 | Riverpod 代码生成高级配置注解，设为 `keepAlive: true` 让全局数据/状态在切页时不自动销毁 | [`resume_providers.dart`](../fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart) |
| `@immutable` | 9 | `package:meta` 强制类及子类所有字段都是 `final`，保护值对象和 `const` 界面性能 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@lazySingleton` | 8 | 首次使用时才创建唯一实例并全应用复用（如 `FlspApiClient` 复用 Dio 连接池与三大仓储） | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@dev` | 6 | 仅在开发环境激活注册（直连本机 `localhost:8081/8082/8083`） | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@prod` | 6 | 仅在生产环境激活注册（读取 `--dart-define` 云端网关域名） | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@injectable` | 6 | 标记为多例工厂，每次获取都新建一个干净实例（专供 `Bloc` / `Cubit`） | [`resume_bloc.dart`](../fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart) |
| `@InjectableInit` | 2 | 标记 `injectable_generator` 的扫描起点，自动生成 `injection.config.dart` 装配代码 | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@module` | 2 | 声明第三方类工厂配置类，用来把外部包里的 `FlspApiClient` 和仓储注册进 `get_it` | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@riverpod` | 2 | Riverpod 默认自动销毁（autoDispose）代码生成注解，适合随用随算的派生 Provider 和 Family 查询 | [`resume_providers.dart`](../fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart) |
| `@JsonSerializable` | 1 | 编译期生成零反射 `fromJson`/`toJson`（开启 `genericArgumentFactories` 支撑泛型信封） | [`api_response.dart`](../da_pkg_common/lib/src/model/api_response.dart) |
| `@useResult` | 1 | 提醒调用者必须接收处理方法返回值，不要顺手丢弃造成遗漏 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@visibleForTesting` | 1 | 限制测试辅助构造器只能在 `test/` 目录里调用，在正式业务代码里误用会标黄警告 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |

---

### 5.3 Flutter 官方与生态全量 `【Widget】` 索引（含 `child` / `children`）

| Widget / 布局原语 | 频次 | 核心作用（大白话速览） | 源码直达 |
| :--- | :---: | :--- | :--- |
| `SizedBox`（含 `.shrink`/`.expand`） | 87 | 极轻量的固定留白、精确尺寸约束、零占位裁剪或铺满父容器 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `child` / `children` | 75 | Flutter 组合树骨架：父组件通过单子/多子插槽把尺寸约束传给内部子界面 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `Text` | 70 | 显示文字并读取主题字号、字重与配色令牌 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `Container` | 34 | 集合背景色、圆角、边框、阴影与内外边距的多合一常用盒子 | [`projects_section_view.dart`](../fl_pkg_widget/lib/src/views/projects_section_view.dart) |
| `Row` | 30 | 从左到右水平排布多个子组件 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `Column` | 25 | 从上到下垂直排布多个子组件 | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |
| `MouseRegion` | 18 | 桌面/Web 鼠标移入移出监听、切换手型光标与内滚列表滚轮锁 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `GestureDetector` | 18 | 监听自定义点击与手势交互（非水波纹风格的精致卡片与按钮） | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `Expanded` | 16 | 在 `Row`/`Column` 里占满剩余空间并给内部滚动列表提供明确高度，防止溢出报错 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `Icon` | 15 | 渲染矢量图标（Web 打包自动剔除未用图标，体积缩减 99%+） | [`scoped_project_detail_view.dart`](../fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart) |
| `AnimatedContainer` | 9 | 隐式动画主力：颜色、边框、阴影、尺寸变化时自动平滑过渡 | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `Padding` | 8 | 只管加内边距的轻量单子盒，不需要背景装饰时比 `Container` 更省开销 | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `Align` | 8 | 把子组件贴齐父容器的指定角落或居中（聊天气泡左右分边、大屏居中限宽） | [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) |
| `Wrap` | 8 | 流式自动换行排布，防止技能标签和筛选胶囊在窄屏右侧爆框 | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |
| `BlocBuilder` | 8 | `flutter_bloc` 监听状态变化并只重建包裹的那一小块 UI | [`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart) |
| `Positioned` | 6 | 在 `Stack` 内按四边坐标绝对摆放悬浮顶栏、右侧栏与架构角标 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `SnackBar` | 6 | 底部轻量非阻塞提示条（展示离线演示提示、提交反馈与复制邮箱） | [`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart) |
| `BlocProvider` | 6 | 向子树提供 Bloc 或 Cubit 实例并在卸载时自动关闭释放内存 | [`main.dart`](../fl_app_client_bloc/lib/main.dart) |
| `NoTransitionPage` | 6 | `go_router` 零默认转场页包装，让动效完全交给壳层 `AnimatedSwitcher` 掌控 | [`app_router.dart`](../fl_app_client_bloc/lib/router/app_router.dart) |
| `ConstrainedBox` | 5 | 对子组件施加最大/最小宽高限制（如顶栏最大宽度、气泡最大宽） | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `IgnorePointer` | 5 | 让完全透明或纯装饰层放行鼠标和滚轮事件，不挡住下层交互 | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `MaterialApp` / `MaterialApp.router` | 7 | 应用总容器（`.router` 接入 `GoRouter`、浏览器前进后退与黑青橙主题） | [`main.dart`](../fl_app_client_riverpod/lib/main.dart) |
| `RepaintBoundary` | 4 | 独立 GPU 绘制缓存层，隔离 60fps 3D 画布重绘不波及周边文字 | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `Transform.translate` | 4 | 在 GPU 合成层直接平移位置，零重排驱动视差漂移与专栏滑入滑出 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `TextFormField` | 4 | 配合 `Form` 做统一规则校验与错误提示的表单输入框 | [`visitor_section_view.dart`](../fl_pkg_widget/lib/src/views/visitor_section_view.dart) |
| `Scaffold` | 3 | 页面顶级视觉框架，提供深黑底色与底部 `SnackBar` 显示容器 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `Spacer` | 3 | 自动撑开空白把左右元素推向两端 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `LayoutBuilder` | 3 | 读取父级真实可用宽度做容器级自适应排版（比全局屏宽更准确） | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `Stack` | 3 | 前后多层叠放画布（实现 3D 舞台背景 + 履历浮层 + 右侧专栏 + 顶栏 5 层叠置） | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `ShellRoute` | 3 | `go_router` 持久壳层路由：进入 `/projects/:slug` 时左侧 3D 舞台不重建 | [`app_router.dart`](../fl_app_client_riverpod/lib/router/app_router.dart) |
| `ClipRRect` | 2 | 圆角裁剪，强制把毛玻璃模糊效果关在圆角框内不溢满全屏 | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `BackdropFilter` | 2 | 对底层背景像素做高斯模糊，呈现电影级毛玻璃质感 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `SingleChildScrollView` | 2 | 单子滚动视口（平板顶栏横滑防溢出、详情页纵向滚动） | [`scoped_project_detail_view.dart`](../fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart) |
| `Tooltip` | 2 | 鼠标悬停时显示简短说明浮层，提升可用性 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `Center` | 2 | 快速把子组件放进父容器正中央 | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `Opacity` | 2 | 同步透明度控制（与滚轮进度精确锁步淡入淡出） | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `MediaQuery` / `MediaQuery.sizeOf` | 3 | 只精准订阅屏幕宽高变化，避免无关系统属性引发全树无谓重绘 | [`flsp_theme.dart`](../fl_pkg_widget/lib/src/theme/flsp_theme.dart) |
| `CustomPaint` | 2 | 直接调用 Skia/Impeller 画布绘制 7 层 2.5D 角色舞台与序列帧 | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `CircularProgressIndicator` | 2 | 异步提交或 AI 思考中的旋转加载提示 | [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) |
| `ListView.separated` | 2 | 懒加载长列表并自动在相邻条目间插入固定间距 | [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) |
| `AnimatedSwitcher` | 2 | 通过 `ValueKey` 识别新旧组件切换，自动执行交叉淡入淡出过渡 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `KeyedSubtree` | 2 | 为已存在子界面补充显式身份 `Key`，配合 `AnimatedSwitcher` 触发过渡 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `DecoratedBox` | 2 | 只画背景渐变与边框，比 `Container` 更轻量 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `MultiBlocProvider` | 2 | 扁平合并多个顶层 `BlocProvider`，避免层层嵌套 | [`main.dart`](../fl_app_client_bloc/lib/main.dart) |
| `BlocListener` | 2 | 只用来在状态变化时触发弹窗等一次性副作用，不触发界面重绘 | [`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart) |
| `BlocConsumer` | 2 | 把 `BlocListener`（弹反馈条）和 `BlocBuilder`（刷界面）合二为一 | [`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart) |
| `BlocSelector` | 2 | 只盯住状态里的单个字段（如 `isThinking`），其他字段变了绝不重绘 | [`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart) |
| `ProviderScope` | 2 | `flutter_riverpod` 应用根容器，存放所有 `@riverpod` Provider 状态并支持测试覆写 | [`main.dart`](../fl_app_client_riverpod/lib/main.dart) |
| `SafeArea` | 1 | 自动避开移动端刘海屏或灵动岛区域 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `Flexible` | 1 | 允许子项在剩余空间里弹性收缩而不硬撑满 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `InkWell` | 1 | 提供标准点击交互热区与键盘焦点支持 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `FadeTransition` | 1 | 显式透明度过渡组件，直接听命于 `AnimationController` 零 `build` 渲染 | [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) |
| `SlideTransition` | 1 | 显式位移过渡组件，与 `FadeTransition` 配合实现卡片交错滑入 | [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) |
| `AnimatedOpacity` | 1 | 隐式透明度渐变（用于离散的里程碑聚光灯高亮） | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `AnimatedScale` | 1 | 隐式微缩放动效（鼠标悬停卡片轻微浮起） | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `AnimatedSlide` | 1 | 隐式位移微动效（悬停杂志行项右滑营造层次感） | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `Theme` | 1 | 向下广播深色配色与自定义 `FlspThemeTokens` 设计令牌 | [`flsp_theme.dart`](../fl_pkg_widget/lib/src/theme/flsp_theme.dart) |
| `Listener` | 1 | 捕获原始鼠标滚轮事件 `PointerScrollEvent`（`GestureDetector` 抓不到滚轮） | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `AnimatedBuilder` | 1 | 订阅动画驱动器只刷新内部单棵动画子树 | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `Form` | 1 | 配合 `GlobalKey<FormState>` 一次性校验访客留言表单全部输入项 | [`visitor_section_view.dart`](../fl_pkg_widget/lib/src/views/visitor_section_view.dart) |
| `ListenableBuilder` | 1 | 监听 `NarrativeScrollController` 滚轮进度变化并只局部刷新舞台 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `LinearProgressIndicator` | 1 | 顶部 2px 极细非阻塞异步加载进度条 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `ClipRect` | 1 | 矩形裁切视口，配合 `OverflowBox` 防止专栏滑入瞬间出现黄黑溢出条 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `OverflowBox` | 1 | 允许子专栏保持目标设计宽度平滑进出场，再由外层 `ClipRect` 整齐裁边 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `TextField` | 1 | 轻量单框输入（AI 数字分身回车即发场景，无需整套 `Form` 表单校验） | [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) |
| `ListView` | 1 | 异构组合内容的纵向滚动容器（技能页筛选条 + 报表摘要 + 技能卡片） | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |
| `ListView.builder` | 1 | 按需惰性构建同构长列表（作品集目录） | [`projects_section_view.dart`](../fl_pkg_widget/lib/src/views/projects_section_view.dart) |
| `TweenAnimationBuilder` | 1 | 无需手写 `AnimationController` 的一次性声明式插值动画（熟练度进度条） | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |
| `FractionallySizedBox` | 1 | 按父宽度百分比（0.0~1.0）渲染技能熟练度填充条 | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |

---

### 5.4 本项目公开自定义 `【Widget】` 组件索引

| 自定义组件 | 所属包 | 职责说明 | 源码直达 |
| :--- | :---: | :--- | :--- |
| `PortfolioShellView` | `fl_pkg_widget` | 零状态管理依赖的 5 层 3D 滚轮叙事主舞台壳层（被 3 套前端应用共享） | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `ProjectsSectionView` | `fl_pkg_widget` | 纯展示作品集目录专栏（悬停预览横幅 + 实时点赞胶囊） | [`projects_section_view.dart`](../fl_pkg_widget/lib/src/views/projects_section_view.dart) |
| `ScopedProjectDetailView` | `fl_pkg_widget` | 右侧 72% 局域项目详情纯展示视图（含“问问 AI 分身”追问入口） | [`scoped_project_detail_view.dart`](../fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart) |
| `SkillsSectionView` | `fl_pkg_widget` | 纯展示技能矩阵与聚合统计看板专栏 | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |
| `VisitorSectionView` | `fl_pkg_widget` | 纯展示访客留言表单与审核通过留言墙专栏 | [`visitor_section_view.dart`](../fl_pkg_widget/lib/src/views/visitor_section_view.dart) |
| `TwinChatSectionView` | `fl_pkg_widget` | 纯展示 AI 数字分身多轮对话专栏 | [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) |
| `GlassCard` | `fl_pkg_widget` | 隐式动画毛玻璃卡片（含 `enableBlur` Web 60fps 性能开关） | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `EditorialColumn` / `EditorialHairlineRow` / `FlspGlassSurface` | `fl_pkg_widget` | 极简杂志感专栏骨架、细线悬停滑移行与轻量半透明表面 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `FadeSlideEntrance` | `fl_pkg_widget` | 显式 `AnimationController` 交错入场动效容器 | [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) |
| `ResponsiveContainer` / `ResponsiveGrid` | `fl_pkg_widget` | 基于 `LayoutBuilder` 的容器级响应式限宽盒与自适应多列栅格 | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `FloatingCapsuleNavbar` | `fl_pkg_widget` | 顶部悬浮毛玻璃胶囊导航栏（1px 渐变描边 + 章节平滑滑行跳转） | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `ResumeTimelineOverlay` | `fl_pkg_widget` | Stage 2 居中履历时间线浮层（视差漂移 + 聚光灯激活高亮） | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `ScrollytellingViewport` / `InteractiveStylizedAvatarStage` / `FrameSequenceAvatarStage` | `fl_pkg_widget` | 滚轮捕获壳 + 7 层矢量 2.5D 动态舞台 + 离线序列帧正倒放引擎 | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `FlspApp` / `PortfolioShellPage` / `ProjectDetailRouteOverlay` | `fl_app_client_{bloc,cubit,riverpod}` | 各前端应用的极薄胶水外壳（把各自状态层与路由连到共享 `PortfolioShellView`） | [`fl_app_client_riverpod/.../portfolio_shell_page.dart`](../fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart) |

---

## 六、常用开发与全栈验收命令速查

```bash
# 1. 后端 10 个模块全量测试（含 JPA + MyBatis + 事务 + Resilience4j + Spring 7 + Security + HTMX + AOT）
./gradlew test --no-daemon

# 2. 启动本地基础设施与按需并行启动对照微服务（端口互不冲突）
docker compose up -d
./gradlew :sp_svc_resume_jpa:bootRun      # 8081  ｜  ./gradlew :sp_svc_resume_mybatis:bootRun   # 8181
./gradlew :sp_svc_visitor_jpa:bootRun     # 8082  ｜  ./gradlew :sp_svc_visitor_mybatis:bootRun  # 8182
./gradlew :sp_svc_twin_r4j:bootRun        # 8083  ｜  ./gradlew :sp_svc_twin_vt:bootRun          # 8183
./gradlew :sp_svc_admin_vendor:bootRun    # 8084  ｜  ./gradlew :sp_svc_admin_vanilla:bootRun    # 8184

# 3. 前端 5 包依赖、代码生成、零告警分析、测试与 3 套 Web 生产构建
flutter pub get
(cd da_pkg_common && dart run build_runner build && dart test)
(cd fl_pkg_widget && flutter test)
(cd fl_app_client_bloc && dart run build_runner build && flutter test && flutter build web --release)
(cd fl_app_client_cubit && dart run build_runner build && flutter test && flutter build web --release)
(cd fl_app_client_riverpod && dart run build_runner build && flutter test && flutter build web --release)
dart analyze da_pkg_common fl_pkg_widget fl_app_client_bloc fl_app_client_cubit fl_app_client_riverpod
```
