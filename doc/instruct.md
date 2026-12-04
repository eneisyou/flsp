# `flsp` 全局学习导航与前后端分层架构手册

> **怎么读这个项目最轻松？**
> 本仓库按 **「代码即教材（Code-as-Textbook）」** 的思路编写：你不需要一边翻代码一边到处查资料，几乎每一份源码、数据库迁移脚本和配置文件里，都已经用**通俗完整的大白话**写清了“它处于哪一层、依赖对象是从哪创建并注入进来的、谁调用了这里、数据一步步流向哪里、注解和 Widget 底层干了什么，以及哪些坑千万不能踩”。
>
> 本文档负责把全仓 15 个模块串成一张清晰的地图：**先认识统一注释标签，再看清 15 模块和前后端分层调用流程，最后按对照表、阅读路线和全量速查表逐个击破**。视觉配色规范与 3D 动效资产替换指南请看同目录的 [vision.md](./vision.md)。

---

## 一、读代码前先认路标 —— 全仓统一 11 个 `【标签】` 汇总说明表

为了避免注释里出现五花八门的写法，全仓 332 个手写文件统一只使用下面 **5 大类共 11 个标准中文方括号标签**。每个标签只负责讲清楚一件事，阅读任意文件时看到标签就知道这一段在回答什么问题：

| 分类 | 标准标签 | 固定职责（每个标签专门回答什么问题） | 常见出现位置与示例 |
| :--- | :--- | :--- | :--- |
| **1. 结构导航** | **`【文件定位】`** | 写在每个文件最顶部：说清这个文件处于前后端哪一层、承担什么业务职责、和哪些文件配合。 | 所有 Java、Dart、Gradle、YAML、HTML、CSS、JS 文件顶部 |
| | **`【分区】`** | 写在文件内部的区块分隔线上：把长文件切成“字段区 / 构造区 / 查询区 / 写操作区 / 测试区”等清晰块。 | 控制器、服务类、状态机、配置文件的各个段落开头 |
| **2. 语法与界面** | **`【注解】`** | 写在每一个 Java 或 Dart 注解的正上方：讲清这个注解是干嘛的、框架在编译期或运行期对它做了什么，以及它和哪个配置类、切面或代码生成器配合。 | `@Transactional`、`@CircuitBreaker`、`@freezed`、`@Riverpod` 等 |
| | **`【Widget】`** | 写在 Flutter 界面树里每一个官方组件、第三方组件和自定义组件上方：讲清它画出什么界面、父子尺寸约束怎么传递、为什么选它而不是别的组件。 | `Stack`、`Expanded`、`BackdropFilter`、`PortfolioShellView` 等 |
| **3. 原理与规则** | **`【作用与原理】`** | 用日常大白话解释类、方法、SQL、配置项或关键代码行“做了什么”以及“为什么要这样写、底层怎么运转”。 | 各类核心业务逻辑、SQL 语句、YAML 配置项 |
| | **`【规则级别】`** | 明确标出某条写法属于哪一档，防止把习惯当死规定或把死规定当可选：<br>• **`[框架强制]`**：不这么写编译或启动直接报错（如 `-parameters`、`@Retention(RUNTIME)`）；<br>• **`[工程规范]`**：不写也能跑，但为了防错、好维护而形成的行业好习惯；<br>• **`[架构取舍]`**：有多种都能落地的方案，说明本项目为什么选当前这一种。 | 配置前缀禁止下划线、分页 `size` 封顶 100、为什么用 `StringRedisTemplate` 等 |
| **4. 关联与数据流** | **`【依赖来源】`** | **专讲依赖注入的来龙去脉**：只要代码里出现构造器注入、`@Bean`、`@Autowired`、`get_it` / `@Named` 或 `@Riverpod`，就必须写清：① 这个类型定义在哪个文件；② 它的具体运行实例在哪个类的哪一行创建并放进容器；③ 容器是怎么把它送到当前类的。 | 各微服务 Service/Controller、`injection.dart`、`data_providers.dart` |
| | **`【调用链路】`** | 把孤立的文件连成网：讲清“谁调用了当前类或方法 → 它内部又依次调用了谁 → 返回结果交给了谁”。 | 跨层调用（Controller → Service → Manager/Repository）与跨微服务调用 |
| | **`【数据流向】`** | 一步步追踪数据的形态变化：从用户输入或 HTTP 请求出发，经过校验、转换、查库/缓存或断网切本地数据，最终变成界面画面或 JSON 响应。 | 表单提交、乐观点赞、AI 多轮对话、缓存读写与离线降级 |
| **5. 对照与避坑** | **`【对比学习】`** | 横向对比本项目的控制变量模块或同类技术：讲清两种生产写法各自好在哪里、适合什么团队。 | JPA vs MyBatis、Java 25 `record` vs 旧版 Lombok `@Value`、Bloc vs Cubit vs Riverpod |
| | **`【避坑提醒】`** | 直接点出真实项目里最容易踩的坑和背后原因，帮初学者提前绕开。 | JPA 实体禁贴 `@Data`、Spring AOP 同类自调用失效、Resilience4j 切面顺序、WebJars 遇 GraalVM 坑等 |

---

## 二、15 模块整体架构与端口设计

本仓库采用**根目录只放总配置、全部 15 个模块（10 个后端模块 + 5 个前端包）平铺在根目录**的结构。这样做有两个直接好处：Gradle 和 Flutter 的命令路径极短（如 `./gradlew :sp_svc_resume_jpa:bootRun`），而且以后想把任意模块拆成独立 Git 仓库时，直接整文件夹拷走即可。

全仓的 Java 包名（`me.eneisyou.<module>`）、Spring 配置前缀（`me.eneisyou.*`）、RabbitMQ 队列名以及 Docker 容器镜像名，都刻意**不写死仓库名 `flsp`**，确保各个公共库与微服务可以跨项目复用。

### 2.1 前后端 15 模块全景对照表

| 架构层次 | 后端（Java 25 + Spring Boot 4.2 + Gradle 9.9） | 前端（Dart 3.14 + Flutter `material_ui` + Pub Workspaces） | 共同设计思路 |
| :--- | :--- | :--- | :--- |
| **纯语言公共库** | [`ja_lib_common/`](../ja_lib_common/build.gradle.kts)<br>（不依赖 Spring） | [`da_pkg_common/`](../da_pkg_common/pubspec.yaml)<br>（不依赖 Flutter） | 存放不可变业务数据模型、统一返回结构 `ApiResponse` 与异常类；前端在此同时存放数据访问层的远程客户端、本地演示数据和仓储类。 |
| **框架公共库** | [`sp_lib_config/`](../sp_lib_config/build.gradle.kts)<br>（多 `@AutoConfiguration` 自动配置） | [`fl_pkg_widget/`](../fl_pkg_widget/pubspec.yaml)<br>（主题、动效、3D 舞台与全部 6 个纯展示界面） | 后端抽离所有微服务共用的审计切面、全局异常处理、跨域配置与原生镜像资源白名单；前端抽离全部纯展示界面组件，不掺杂任何状态管理库依赖。 |
| **控制变量业务模块** | **4 组共 8 个独立微服务**：<br>• 简历：[`sp_svc_resume_jpa`](../sp_svc_resume_jpa/build.gradle.kts) (`8081`) / [`sp_svc_resume_mybatis`](../sp_svc_resume_mybatis/build.gradle.kts) (`8181`)<br>• 访客：[`sp_svc_visitor_jpa`](../sp_svc_visitor_jpa/build.gradle.kts) (`8082`) / [`sp_svc_visitor_mybatis`](../sp_svc_visitor_mybatis/build.gradle.kts) (`8182`)<br>• AI 分身：[`sp_svc_twin_r4j`](../sp_svc_twin_r4j/build.gradle.kts) (`8083`) / [`sp_svc_twin_vt`](../sp_svc_twin_vt/build.gradle.kts) (`8183`)<br>• 管理后台：[`sp_svc_admin_vendor`](../sp_svc_admin_vendor/build.gradle.kts) (`8084`) / [`sp_svc_admin_vanilla`](../sp_svc_admin_vanilla/build.gradle.kts) (`8184`) | **3 个独立 Flutter Web 前端应用**：<br>• [`fl_app_client_bloc/`](../fl_app_client_bloc/pubspec.yaml)（纯 `Bloc`）<br>• [`fl_app_client_cubit/`](../fl_app_client_cubit/pubspec.yaml)（纯 `Cubit`）<br>• [`fl_app_client_riverpod/`](../fl_app_client_riverpod/pubspec.yaml)（纯 `Riverpod`，默认发布主线） | 每组对照模块承担完全相同的业务功能，并且每一种写法都是生产环境里真实在用的规范写法，方便左右分屏学习技术差异。 |

### 2.2 端口分配规则（为什么第二条路线用 `818x` 而不是 `809x`？）

* **第 1 条技术路线**：统一使用 `8081`（简历 JPA）、`8082`（访客 JPA）、`8083`（AI 分身 Resilience4j）、`8084`（管理后台 Vendor）；
* **第 2 条技术路线**：把百位数字加 1，统一使用 `8181`（简历 MyBatis）、`8182`（访客 MyBatis）、`8183`（AI 分身虚拟线程）、`8184`（管理后台 Vanilla）；
* **扩展优势**：以后哪怕为同一业务新增第 3、第 4 条技术路线，只需顺延 `828x`、`838x`，不会像 `809x` 那样到了第 3 条路线就溢出成 5 位数的 `8010x`；而且所有微服务的 `application.yaml` 都写了 `server.port: ${PORT:xxxx}`，部署到云平台时会自动服从云端分配的 `PORT` 环境变量。

---

## 三、前后端标准分层设计与箭头调用流程图

> 本章把 Spring Boot 后端和 Flutter 前端各自的标准分层、**每一个层级对应的目录名（包括本项目当前尚未用到、但真实企业项目常见的目录）**，以及完整的箭头调用流程一次讲透。

### 3.1 Spring Boot 后端 4 层分层设计（顶层平铺目录规范）

本后端采用企业实战中最清晰、最通用的 **4 层分层结构**：控制层 → 服务层 → 通用能力与外部集成层 → 数据持久化层。所有目录直接平铺在各自微服务根包 `me.eneisyou.<module>/` 下面，既不用套多层深目录，又能一眼看清每个类的职责边界。

#### 后端请求调用箭头流程图（从外到内，逐层协作）

```text
外部客户端请求（Flutter Web REST JSON / 浏览器 HTML 表单 / HTMX 局部刷新 / 原生 fetch）
  │
  ▼
[第 1 层 · 控制层]  controller/  ◀── 使用 ──▶  dto/（接收请求参数、表单对象、触发 @Valid 校验）
  │  只负责接请求、校验输入、把处理结果包装成 ApiResponse JSON 或 Thymeleaf 页面返回，不直接操作数据库
  ▼
[第 2 层 · 服务层]  service/（承载核心业务规则、划定 @Transactional 数据库事务边界、发出业务事件）
  │  若开启虚拟线程追踪，通过 context/ 里的 Java 25 ScopedValue 在整条调用链里安全传递 traceId
  ▼
[第 3 层 · 通用能力与外部集成层（按各微服务实际需要存在）]
  ├──▶ manager/（操作 Redis 缓存与会话、承载独立 REQUIRES_NEW 审计事务，避开同类自调用代理失效）
  ├──▶ client/（用 Spring 7 @HttpExchange + RestClient 调用其他后端微服务的 HTTP 接口）
  ├──▶ mq/（向 RabbitMQ 发送跨服务消息、监听消费队列与处理死信队列）
  └──▶ ai/（封装 Spring AI 2.0 @Tool 工具函数，供大模型按需回调业务能力）
  │
  ▼
[第 4 层 · 数据持久化层（JPA 与 MyBatis 二选一，绝不混写）]
  ├── JPA 路线微服务：    repository/（继承 JpaRepository 与写 JPQL） ◀── 操作 ──▶ entity/（贴 @Entity 的实体）
  └── MyBatis 路线微服务：mapper/（贴 @Mapper 与显式 SQL / 动态 SQL）◀── 操作 ──▶ entity/（普通 Java POJO）
  │
  ▼
底层存储与中间件：PostgreSQL 17（表结构由 resources/db/changelog/ Liquibase 统一管理） / Redis 7 / RabbitMQ 4
```

#### 后端标准分层目录全清单

| 所属层次 | 目录位置（`me.eneisyou.<module>/` 或 `src/main/resources/`） | 这层目录用来放什么代码？ | 本项目是否已建立及所在模块 |
| :--- | :--- | :--- | :--- |
| **全局配置与公共能力** | `config/` | 放 `@Configuration` 配置类（Redis 缓存开关、Spring Security 7 登录和 CSRF 规则、`RestClient` 代理工厂、Spring 7 韧性切面顺序调整等）。 | 已建立（全部 8 个微服务） |
| **全局配置与公共能力** | `context/` | 放单次请求范围内的上下文工具类（如 Java 25 `ScopedValue` 保存本次请求的 `traceId`）。 | 已建立（`sp_svc_visitor_*`、`sp_svc_twin_vt`） |
| **全局配置与公共能力** | `annotation/`、`exception/`、`model/` | 放纯 Java 公共注解（`@AuditLog`）、统一错误码与业务异常（`ErrorCode` / `BusinessException`）以及统一响应与分页模型（`ApiResponse` / `PageQuery`）。 | 已建立（集中放在纯 Java 公共库 `ja_lib_common`） |
| **全局配置与公共能力** | `aspect/`、`autoconfigure/`、`properties/`、`aot/`、`web/` | 放公共自动配置库的 AOP 审计切面、`@AutoConfiguration` 条件装配类、强类型配置属性类、GraalVM 原生镜像资源白名单以及全局 REST 异常处理器（`GlobalExceptionHandler`）。 | 已建立（集中放在自动配置库 `sp_lib_config`） |
| **全局配置与公共能力** | `scheduler/` 或 `batch/` | 放定时轮询任务（`@Scheduled`）或批量离线任务入口，与 `controller/` 同属“外部触发入口”。 | **本项目目前没有定时任务需求，因此暂未建此目录**（将来有需求时直接建在根包下即可） |
| **第 1 层 · 控制层** | `controller/` | 接收外部 HTTP 请求：`@RestController` 返回 JSON（简历、访客、AI 分身），`@Controller` 返回 Thymeleaf HTML 模板或页面碎片（管理后台）。 | 已建立（全部 8 个微服务） |
| **第 1 层 · 控制层** | `dto/` | 放每个服务私有的请求入参（Java 25 `record`）和后台表单对象；它与 `controller/` 平级而不是塞在 `controller/` 里面，是因为 `controller` 和 `service` 都会共同引用它。 | 已建立（全部 8 个微服务；跨服务共用的响应 DTO 统一放在 `ja_lib_common/dto/`） |
| **第 2 层 · 服务层** | `service/` | 写核心业务判断、划定 `@Transactional` 数据库事务范围、在写库成功后触发缓存失效和事件通知。 | 已建立（全部 8 个微服务） |
| **第 3 层 · 通用能力层** | `manager/` | 封装 Redis 缓存/会话操作，以及必须放在独立 Spring Bean 里才能生效的子事务方法（如 `REQUIRES_NEW` 审计日志，避免同一个类内部调用导致事务和缓存代理失效）。 | 已建立（`sp_svc_resume_*`、`sp_svc_visitor_*`、`sp_svc_twin_*`） |
| **第 3 层 · 远程调用层** | `client/` | 放基于 Spring 7 `@HttpExchange` 的声明式 HTTP 客户端接口，专门用于当前微服务去调用别的微服务。 | 已建立（`sp_svc_twin_*`、`sp_svc_admin_*`） |
| **第 3 层 · 消息队列层** | `mq/` | 放跨服务消息事件对象、RabbitMQ 消息发送器以及 `@RabbitListener` 消息消费者（含死信队列消费）。 | 已建立（`sp_svc_resume_*`、`sp_svc_visitor_*`、`sp_svc_twin_*`） |
| **第 3 层 · AI 工具层** | `ai/` | 放 Spring AI 2.0 `@Tool` 工具类，把后端查询与提交邀约能力暴露给大模型调用。 | 已建立（`sp_svc_twin_*`） |
| **第 4 层 · 持久化层** | `repository/` | Spring Data JPA 的数据库访问接口（继承 `JpaRepository`，通过方法名派生查询或 `@Query` 写 JPQL）。 | 已建立（仅 JPA 路线：`sp_svc_resume_jpa`、`sp_svc_visitor_jpa`） |
| **第 4 层 · 持久化层** | `mapper/` | MyBatis 4.0.1 的数据库访问接口（贴 `@Mapper` 并直接编写显式 SQL 与 `<script>` 动态 SQL）。 | 已建立（仅 MyBatis 路线：`sp_svc_resume_mybatis`、`sp_svc_visitor_mybatis`） |
| **第 4 层 · 持久化层** | `entity/` | 与数据库表字段一一对应的实体类（JPA 版带 `@Entity` 且严禁贴 `@Data`；MyBatis 版是不带数据库注解的普通 Java 类）。 | 已建立（`sp_svc_resume_*`、`sp_svc_visitor_*`） |
| **资源 · 数据库脚本** | `resources/db/changelog/` | 存放 Liquibase YAML 建表与初始化数据脚本（同一业务域的 JPA 版和 MyBatis 版共享完全相同的 `logicalFilePath`）。 | 已建立（`sp_svc_resume_*`、`sp_svc_visitor_*`） |
| **资源 · 网页模板碎片** | `resources/templates/{common,auth,dashboard,projects,visitors}/` | 按业务模块拆分的 Thymeleaf 页面和可复用碎片（不把所有碎片混放进一个笼统的 `fragments/` 目录）。 | 已建立（`sp_svc_admin_vendor`、`sp_svc_admin_vanilla`） |
| **资源 · 静态脚本样式** | `resources/static/{css,js}/`（含 `vendor/`）与 `src/main/tailwind/` | 放浏览器加载的样式表和脚本（`vendor` 版由 `src/main/tailwind/input.css` 经 Tailwind v4 CLI 编译到 `static/css/vendor/tailwind.css`，并把下载到本地的 HTMX/Alpine 放进 `static/js/vendor/`；`vanilla` 版放纯手写原生 CSS/JS）。 | 已建立（`sp_svc_admin_vendor`、`sp_svc_admin_vanilla`） |

---

### 3.2 Flutter 前端标准分层设计（MVVM + 单向数据流 UDF）

Flutter 官方架构指南（`docs.flutter.dev/app-architecture`）把前端代码清楚地划成 **UI 层**、**Domain 业务用例层** 和 **Data 数据层** 三大块。把它放到大家熟悉的 **MVVM** 概念里来理解也非常直白：

* **V（View，视图层）**：只管画界面和把用户的点击、输入回调出去，就是共享包 `fl_pkg_widget` 里的界面组件 + 每个应用里极薄的 `pages/portfolio_shell_page.dart`；
* **VM（ViewModel，状态管理层）**：保存当前页面处于“加载中 / 已就绪 / 提交中 / 离线演示”哪种状态，并决定收到用户操作后怎么更新状态，就是 `fl_app_client_bloc` 的 **Bloc**、`fl_app_client_cubit` 的 **Cubit**、以及 `fl_app_client_riverpod` 的 **Riverpod Notifier**；
* **M（Model，模型与数据层）**：代表“纯业务规则 + 不可变数据结构 + 去哪里拿数据”，也就是各应用里的 **`domain/usecases/`（Domain 层）** 和纯 Dart 共享包 **`da_pkg_common`（Data 层：`model/` + `repository/` + `client/` + `local/`）**。

#### 前端单向数据流（Unidirectional Data Flow）箭头流程图

```text
【上半程：用户操作向上发出意图，逐层执行业务规则与取数】
浏览器地址栏 / 用户点击、输入表单、滚动滚轮
  │
  ▼
[UI 层 · 路由]         fl_app_client_*/lib/router/（go_router + ShellRoute，决定展示主画布还是右侧项目详情）
  │
  ▼
[UI 层 · 视图 V]       fl_pkg_widget/lib/src/views/（纯展示界面）+ 各应用 lib/pages/（把状态和回调接进视图）
  │  ── 向上发送用户意图（Bloc: add(Event) ｜ Cubit/Riverpod: 调用方法）──▶
  ▼
[UI 层 · 状态 VM]      fl_app_client_*/lib/features/<域>/{bloc | cubit | provider}/（管理界面状态切换）
  │
  ▼
[Domain 层 · 业务用例] fl_app_client_*/lib/domain/usecases/（5 个对称业务用例：排序、筛选、表单校验、乐观点赞、构建对话）
  │
  ▼
[Data 层 · 仓储 M]     da_pkg_common/lib/src/repository/（统一调度远程请求与断网自动切换本地演示数据）
  │
  ├──▶ 在线正常时：da_pkg_common/lib/src/client/（FlspApiClient + Dio 发 HTTP 请求到后端 8081 / 8082 / 8083）
  └──▶ 后端离线时：da_pkg_common/lib/src/local/（DemoResumeData 本地常量演示数据，保障打开即体验完整 3D 页面）

【下半程：全新不可变状态向下流动，自动驱动界面局部重绘】
后端 JSON（或本地 Demo 数据）
  ──▶ model/ 转为不可变 Freezed DTO
  ──▶ repository/ 组装在线或离线结果
  ──▶ domain/usecases/ 完成排序、过滤或格式化
  ──▶ 状态层产出全新不可变 State
  ──▶ 经由 BlocBuilder / BlocSelector / BlocConsumer 或 ref.watch / ref.select 向下通知 View 自动重绘
```

#### 为什么 Data 层（`da_pkg_common`）里有 4 个子目录？为什么 `domain/usecases/` 放在 3 个应用各自里面？

* **`da_pkg_common/lib/src/` 的 4 个目录各司其职**：
  1. `model/`（数据模型）：用 Freezed 3 定义的不可变数据类（字段结构与后端 `ja_lib_common` 返回的 JSON 一一对应），只描述“数据长什么样”，不含任何网络请求或业务流程；
  2. `client/`（远程请求层）：`FlspApiClient` 封装 Dio，只管向云端/本机后端发 HTTP 请求、设超时、解包 JSON 并把网络报错翻译成中文 `ApiException`；
  3. `local/`（本地数据源）：`DemoResumeData` 专门存放离线演示常量数据，与远程的 `client/` 形成直观的“远程 `client/` ↔ 本地 `local/`”对照；
  4. `repository/`（数据仓储层）：站在 `client/` 和 `local/` 上面统筹调度——先调 `client/` 发远程请求（如并发拉取简历包和统计报表），万一连不上后端就自动改用 `local/` 的演示数据并带上离线提示语，让上层业务用例和界面层完全不用写一堆 `try/catch`。
* **为什么 `domain/usecases/` 放在 3 个前端应用各自内部，而不放进 `da_pkg_common`？**
  在真实的多包工程中，`da_pkg_common` 是底层数据共享包，如果把某个具体 App 的业务用例和状态/注入注解塞进共享包，很快会让底层公共包膨胀成“什么都往里装的垃圾桶”，还会反向迫使纯 Dart 包依赖具体应用的注入框架（如 `injectable` 或 `riverpod_annotation`）。
  因此本项目把完全相同的 **5 个真实业务用例** 分别落在 3 个前端应用的 `lib/domain/usecases/` 下，业务代码 100% 对称重复，只有依赖注入方式不同（`bloc`/`cubit` 贴 `@injectable` 进 `get_it`，`riverpod` 通过 `@Riverpod(keepAlive: true)` 原生注入），让你一眼就能对比清楚两种依赖注入与 Domain 层的配合方式！

#### 前端标准分层目录全清单

| 所属大层 | 具体目录位置 | 职责说明 | 本项目是否存在及分布 |
| :--- | :--- | :--- | :--- |
| **UI 层 · 入口与装配** | `fl_app_client_*/lib/main.dart`<br>`di/`（Bloc/Cubit）或 `providers/`（Riverpod） | 应用启动入口与依赖注入装配：Bloc 与 Cubit 用 `get_it` + `injectable` 注册单例和工厂；Riverpod 直接用 `@Riverpod` 省掉 `get_it`。 | 已建立（全部 3 个前端应用） |
| **UI 层 · 路由层** | `fl_app_client_*/lib/router/` | `go_router` 路由表与 `ShellRoute` 持久化外壳：从 `/` 进入 `/projects/:slug` 详情页时只切换右侧面板，左侧 3D 舞台不重建。 | 已建立（全部 3 个前端应用） |
| **UI 层 · 视图层（V）** | `fl_pkg_widget/lib/src/{theme,layout,animation,components,navbar,stage,views}/`<br>+ `fl_app_client_*/lib/pages/` | 主题样式、3D 叙事舞台和全部 6 个纯展示业务视图全部放进 `fl_pkg_widget` 共享；各应用的 `pages/portfolio_shell_page.dart` 只做极薄的状态连接。 | 已建立（三套应用共享同一套 UI） |
| **UI 层 · 状态管理层（VM）** | `fl_app_client_bloc/lib/features/*/bloc/`<br>`fl_app_client_cubit/lib/features/*/cubit/`<br>`fl_app_client_riverpod/lib/features/*/provider/` | 各自用纯 `Bloc`、纯 `Cubit`、纯 `Riverpod` 实现相同的简历、访客、AI 分身状态流转。 | 已建立（3 套 1:1 控制变量对照） |
| **Domain 层 · 业务用例层** | `fl_app_client_{bloc,cubit,riverpod}/lib/domain/usecases/` | 落地 5 个独立可测的真实业务用例：`LoadResumeOverviewUseCase`（拉取并整理简历排序与技能分类清单）、`FilterSkillsByCategoryUseCase`（按分类筛选并稳定排序技能）、`SubmitVisitorInquiryUseCase`（清理空白、规范类型、先校验再提交留言）、`ToggleProjectLikeUseCase`（先算本地 +1 乐观计数再同步后端）、`AskDigitalTwinUseCase`（校验构建用户气泡并获取 AI 回复）。 | **已建立（全部 3 个前端应用均完整落地并配有独立单元测试）** |
| **Data 层 · 模型（M）** | `da_pkg_common/lib/src/model/` | 不可变 Freezed 3 业务数据类、`ApiResponse<T>` 与 `ApiException`（字段结构与后端 `ja_lib_common` 返回的 JSON 一一对应）。 | 已建立（`da_pkg_common`） |
| **Data 层 · 仓储（M）** | `da_pkg_common/lib/src/repository/` | `ResumeRepository`、`VisitorRepository`、`TwinRepository`，统筹远程调用、数据合并与断网自动切换本地演示数据。 | 已建立（`da_pkg_common`） |
| **Data 层 · 本地源（M）** | `da_pkg_common/lib/src/local/` | 离线演示常量数据 `DemoResumeData`（与远程 `client/` 形成对称对照）。 | 已建立（`da_pkg_common`） |
| **Data 层 · 请求层（M）** | `da_pkg_common/lib/src/client/` | 无状态 `FlspApiClient`（封装 Dio 超时设置、JSON 解析与统一中文异常翻译）。 | 已建立（`da_pkg_common`） |
| **Web 宿主目录** | `fl_app_client_*/web/` | Flutter Web 网页宿主 `index.html`、`manifest.json` 和图标（需要移动端或桌面端时随时可运行 `flutter create --platforms=ios,android,macos .` 补回）。 | 已建立（全部 3 个前端应用） |

---

## 四、全仓控制变量对照学习地图

建议在 IDE 里**左右分屏**并排打开下面任意一组对照模块。同一组对照模块的业务功能和对外接口 100% 一致，你看到的差异全部来自技术选型本身：

| 对照维度 | 路线 A（真实生产写法） | 路线 B / C（真实生产写法） |
| :--- | :--- | :--- |
| **简历服务持久层** | **`sp_svc_resume_jpa`** (`8081`)：纯 Spring Data JPA + Hibernate `@Version` 自动乐观锁 + JPQL 聚合统计（[`ResumeJpaService.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java)） | **`sp_svc_resume_mybatis`** (`8181`)：纯 MyBatis 4.0.1 + 手写 `WHERE version = #{version}` 乐观锁 + `<script>` 动态 SQL（[`ResumeMybatisService.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/service/ResumeMybatisService.java)） |
| **访客服务持久层 + 事务全景** | **`sp_svc_visitor_jpa`** (`8082`)：纯 JPA + 虚拟线程 + `ScopedValue` + `@Transactional`（`readOnly`/`REQUIRES_NEW`/`AFTER_COMMIT`）+ `@Modifying` 原子点赞（[`VisitorService.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/service/VisitorService.java)） | **`sp_svc_visitor_mybatis`** (`8182`)：纯 MyBatis + 虚拟线程 + `ScopedValue` + 等价事务全景 + 原子 SQL 点赞（[`VisitorService.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/service/VisitorService.java)） |
| **并发模型与容错方案** | **`sp_svc_twin_r4j`** (`8083`)：传统平台线程池 + **Resilience4j 完整四件套**（`@CircuitBreaker`/`@Retry`/`@RateLimiter`/`@Bulkhead`）+ `StringRedisTemplate`（[`TwinKnowledgeService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinKnowledgeService.java)） | **`sp_svc_twin_vt`** (`8183`)：**Java 25 虚拟线程 + `ScopedValue`** + **Spring 7 `@Retryable`/`@ConcurrencyLimit`** + **官方推荐混搭 Resilience4j `@CircuitBreaker`** + `StringRedisTemplate`（[`TwinResilienceConfig.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/config/TwinResilienceConfig.java)） |
| **Redis 两种主流生产用法** | **声明式 Spring Cache**：`sp_svc_resume_*` 里的 [`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java)（`@Cacheable`/`@CacheEvict` 缓存整包简历） | **命令式 `StringRedisTemplate`**：`sp_svc_twin_*` 里的 [`TwinSessionManager.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/manager/TwinSessionManager.java)（规范键 `twin:session:<id>` + Jackson 3 可读 JSON + 30 分钟滑动过期） |
| **Thymeleaf SSR 后台前端** | **`sp_svc_admin_vendor`** (`8084`)：按业务拆分的模板碎片 + **Tailwind v4 独立 CLI（`static/css/vendor/tailwind.css`）+ 本地 `static/js/vendor/{htmx,alpine}.min.js`**（不用 Play CDN、也不用对 GraalVM 不友好的 WebJars，原因详写于 [`common/head.html`](../sp_svc_admin_vendor/src/main/resources/templates/common/head.html) 与 [`build.gradle.kts`](../sp_svc_admin_vendor/build.gradle.kts)） | **`sp_svc_admin_vanilla`** (`8184`)：完全对称的业务模板碎片 + **纯原生模块化 `static/css/` + 原生 ES `static/js/`**（`fetch` + CSRF Header + 原生 `<dialog>` 弹窗 + 无 JS 表单回退，见 [`common/head.html`](../sp_svc_admin_vanilla/src/main/resources/templates/common/head.html)） |
| **Flutter 状态管理、DI 与 Domain 层** | **`fl_app_client_bloc`**：5 个 `@injectable` UseCase + 纯 `Bloc` 事件驱动 + `get_it/injectable`（[`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart)、[`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart)） | **`fl_app_client_cubit`**：5 个相同 `@injectable` UseCase + 纯 `Cubit` 方法驱动 + `get_it/injectable`（[`portfolio_shell_page.dart`](../fl_app_client_cubit/lib/pages/portfolio_shell_page.dart)）<br>**`fl_app_client_riverpod`**：5 个纯 Dart UseCase + **`@Riverpod` 代码生成原生 DI + `AsyncNotifier` + `family` + `ProviderContainer` 测试**（[`data_providers.dart`](../fl_app_client_riverpod/lib/providers/data_providers.dart)、[`portfolio_shell_page.dart`](../fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart)） |
| **Java 25 新语法 vs Lombok** | **Java 25 已原生替代**：`record` 替代 `@Value`、`final var`/`var` 替代 `val`、`try-with-resources` 替代 `@Cleanup`（[`ResumeContracts.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java)） | **Lombok 依然好用的主力注解**：`@RequiredArgsConstructor`、`@Slf4j`、以及 JPA 实体专用的 `@Getter`/`@Setter`/`@EqualsAndHashCode(onlyExplicitlyIncluded = true)`/`@ToString(exclude = ...)`（[`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java)） |
| **原生容器打包 & Flutter 动画** | Buildpacks 根 [`build.gradle.kts`](../build.gradle.kts) + [`.github/workflows/cd.yaml`](../.github/workflows/cd.yaml) ｜ 隐式动画 [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) | 多阶段 [`docker/native.Dockerfile`](../docker/native.Dockerfile) ｜ 显式动画 [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) & [`narrative_scroll_controller.dart`](../fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart) |

---

## 五、从 0 到全栈贯通的源码阅读路线图

如果你是第一次打开本仓库，推荐按下面 **6 站顺序** 阅读，每站都能直接串联前面学到的知识：

1. **第 1 站 · 工程总控与公共库**：[`gradle/libs.versions.toml`](../gradle/libs.versions.toml) → [`settings.gradle.kts`](../settings.gradle.kts) → [`build.gradle.kts`](../build.gradle.kts) → [`docker-compose.yaml`](../docker-compose.yaml) → [`.github/workflows/ci.yaml`](../.github/workflows/ci.yaml) & [`.github/workflows/cd.yaml`](../.github/workflows/cd.yaml) → [`ResumeContracts.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java) → [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) → [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java)
2. **第 2 站 · 持久层 1:1 对比（简历双服务）**：左右分屏打开 [`sp_svc_resume_jpa/.../ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) & [`SkillRepository.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/repository/SkillRepository.java) 对比 [`sp_svc_resume_mybatis/.../ProjectMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/ProjectMapper.java) & [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java)
3. **第 3 站 · 虚拟线程、事务全景与死信队列（访客双服务）**：[`VisitorTraceContext.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/context/VisitorTraceContext.java) → [`VisitorAuditManager.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/manager/VisitorAuditManager.java)（独立 `REQUIRES_NEW` 事务）→ [`VisitorService.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/service/VisitorService.java) → [`VisitorEventPublisher.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventPublisher.java)（`AFTER_COMMIT` 防假消息）→ 对比 [`sp_svc_visitor_mybatis/.../ProjectStatsMapper.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/mapper/ProjectStatsMapper.java)
4. **第 4 站 · 容错切面顺序与 `StringRedisTemplate`（AI 分身双服务）**：左右分屏对比 [`sp_svc_twin_r4j/.../TwinChatService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinChatService.java) & [`TwinKnowledgeService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinKnowledgeService.java) vs [`sp_svc_twin_vt/.../TwinResilienceConfig.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/config/TwinResilienceConfig.java) & [`TwinSessionManager.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/manager/TwinSessionManager.java)
5. **第 5 站 · Thymeleaf 业务模板与 SSR 双路线（管理后台双服务）**：对比 [`sp_svc_admin_vendor/build.gradle.kts`](../sp_svc_admin_vendor/build.gradle.kts) + [`common/head.html`](../sp_svc_admin_vendor/src/main/resources/templates/common/head.html) + [`visitors/visitor-row.html`](../sp_svc_admin_vendor/src/main/resources/templates/visitors/visitor-row.html) vs [`sp_svc_admin_vanilla/.../visitor-actions.js`](../sp_svc_admin_vanilla/src/main/resources/static/js/visitor-actions.js) & [`confirm-dialog.js`](../sp_svc_admin_vanilla/src/main/resources/static/js/confirm-dialog.js)
6. **第 6 站 · 前端 Data 层、Domain 5 用例、共享 3D 视图与三方状态对照**：[`demo_resume_data.dart`](../da_pkg_common/lib/src/local/demo_resume_data.dart) → [`resume_repository.dart`](../da_pkg_common/lib/src/repository/resume_repository.dart) → [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) → [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) → 并排打开三套前端的 [`load_resume_overview_use_case.dart`](../fl_app_client_riverpod/lib/domain/usecases/load_resume_overview_use_case.dart) 以及 [`resume_bloc.dart`](../fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart)、[`resume_cubit.dart`](../fl_app_client_cubit/lib/features/resume/cubit/resume_cubit.dart) 和 [`resume_providers.dart`](../fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart)

---

## 六、全仓 100% 全量 `【注解】` 与 `【Widget】` 速查索引表

> 本章由全仓实际代码精确核对整理，按出现频次从高到低排列，**每一个注解和每一个 Widget 都可直接点进源码查看最详尽的大白话说明**。

### 6.1 Java 25 / Spring Boot 4 / 生态全量注解索引（共 121 个不重复注解）

| 注解 | 频次 | 核心作用（大白话速览） | 源码直达 |
| :--- | :---: | :--- | :--- |
| `@Size` | 82 | 检查字符串长度或集合元素个数必须落在允许的最小和最大范围内 | [`ProfileForm.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/dto/ProfileForm.java) |
| `@Test` | 80 | JUnit 5 标记一个可以独立运行的自动化测试方法 | [`ApiResponseTest.java`](../ja_lib_common/src/test/java/me/eneisyou/ja_lib_common/ApiResponseTest.java) |
| `@DisplayName` | 80 | 给测试用例起一句通俗的中文标题，在 IDE 和测试报告里一眼看懂测了什么 | [`ApiResponseTest.java`](../ja_lib_common/src/test/java/me/eneisyou/ja_lib_common/ApiResponseTest.java) |
| `@Column` | 53 | 指定 JPA 实体字段对应数据库里的哪一列、是否允许为空、最大长度或列类型 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@Transactional` | 51 | 为方法划定数据库事务范围（支持只读优化、异常回滚以及 `REQUIRES_NEW` 独立子事务） | [`VisitorService.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/service/VisitorService.java) |
| `@Operation` | 48 | OpenAPI / Swagger 写明单个接口的用途摘要，自动生成可在线调试的文档 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@NotBlank` | 38 | 检查字符串不能为 `null`、空串或纯空格 | [`UpsertProfileRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertProfileRequest.java) |
| `@PathVariable` | 38 | 把网址路径中的动态占位符（如 `{slug}`、`{id}`）取出来传给方法参数 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@GetMapping` | 34 | 让该方法专门处理指定路径的 HTTP GET 只读查询请求 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@AuditLog` | 32 | 本项目自定义的审计注解，由 `sp_lib_config` 切面自动记录业务耗时与成功/失败状态 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@Autowired` | 30 | 让 Spring 从容器里按类型注入所需对象（业务代码首选构造器注入，此注解主要用于测试类与多构造器指定主构造器） | [`TwinSessionManager.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/manager/TwinSessionManager.java) |
| `@Param` | 29 | 给 SQL 里的命名参数起名字（注意区分 MyBatis 与 Spring Data JPA 两个不同导包） | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) / [`ProjectRepository.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/repository/ProjectRepository.java) |
| `@JsonProperty` | 28 | 指定 Jackson 读写 JSON 时的精确字段名（把 Java 驼峰名对应成蛇形键名与前端 Dart 对齐） | [`ResumeContracts.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java) |
| `@PostMapping` | 28 | 让该方法专门处理指定路径的 HTTP POST 新增或表单提交请求 | [`VisitorController.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/controller/VisitorController.java) |
| `@Slf4j` | 24 | Lombok 编译期自动生成 SLF4J 日志字段 `log`，省去每次手写 `LoggerFactory.getLogger(...)` | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@RequiredArgsConstructor` | 24 | Lombok 为所有 `final` 字段生成构造器，配合 Spring 实现推荐的不可变构造器注入 | [`ResumeJpaService.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java) |
| `@Value` | 24 | 从 `application.yaml` 或环境变量读取配置值并填进参数或字段（支持冒号写默认值） | [`AdminHttpClientConfig.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminHttpClientConfig.java) |
| `@Select` | 24 | MyBatis 在 Mapper 接口方法上直接写查询 SQL（支持 `<script>` 动态条件拼接） | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@RequestBody` | 20 | 让 Spring 用 Jackson 3 把 HTTP 请求体里的 JSON 自动反序列化成 Java 对象 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@Bean` | 18 | 在配置类里把方法返回的对象注册进 Spring 容器供其他类注入使用 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@Valid` | 18 | 在参数进入方法前自动触发对象上的全部校验注解，不通过则拦截返回 400 或写入 `BindingResult` | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@Component` | 16 | 把普通辅助类（缓存管理、消息收发、AI 工具）注册为 Spring 容器管理的组件 | [`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java) |
| `@SpringBootTest` | 14 | 在测试中启动完整 Spring Boot 容器，用来验证真实代理切面、事务与完整链路 | [`TwinVtResilienceIntegrationTest.java`](../sp_svc_twin_vt/src/test/java/me/eneisyou/sp_svc_twin_vt/TwinVtResilienceIntegrationTest.java) |
| `@Getter` | 13 | Lombok 自动生成全部字段的读取方法（JPA 实体和枚举类的安全首选） | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@Configuration` | 13 | 声明一个 Spring Java 配置类，集中定义内部 `@Bean` 与全局开关 | [`AdminSecurityConfig.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminSecurityConfig.java) |
| `@RequestMapping` | 12 | 给整个 Controller 类统一加上 URL 路径前缀 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@GetExchange` | 12 | Spring 7 声明式 HTTP 客户端发起 GET 请求调用下游微服务 | [`ResumeHttpClient.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/client/ResumeHttpClient.java) |
| `@Setter` | 11 | Lombok 为可变字段生成修改方法（用于 JPA 实体和 Thymeleaf 表单对象） | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@WithMockUser` | 11 | 在安全测试中直接模拟一个已登录账号与角色，不必每次先走表单登录 | [`AdminVendorSecurityTest.java`](../sp_svc_admin_vendor/src/test/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorSecurityTest.java) |
| `@Service` | 10 | 标记核心业务服务层组件并交给 Spring 容器管理与代理增强 | [`ResumeJpaService.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java) |
| `@ToolParam` | 10 | Spring AI 2.0 为大模型工具参数补充中文含义说明，自动生成函数调用 JSON Schema | [`TwinResumeAiTools.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/ai/TwinResumeAiTools.java) |
| `@HttpExchange` | 10 | 声明一个由 Spring 7 自动生成动态代理的跨服务 HTTP 客户端接口 | [`ResumeHttpClient.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/client/ResumeHttpClient.java) |
| `@Retryable` | 10 | Spring Framework 7 原生免第三方依赖自动重试（指数退避加随机抖动，只用于幂等只读请求） | [`AdminGatewayService.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/service/AdminGatewayService.java) |
| `@ActiveProfiles` | 9 | 让测试类强制启用 `test` 环境配置（切到独立 H2 内存数据库，不碰本机真实库） | [`VisitorServiceTest.java`](../sp_svc_visitor_jpa/src/test/java/me/eneisyou/sp_svc_visitor_jpa/VisitorServiceTest.java) |
| `@Data` | 8 | Lombok 一键生成 Getter/Setter/equals/hashCode/toString（仅用于纯 POJO、MyBatis 实体或表单，严禁贴在 JPA `@Entity` 上） | [`SkillEntity.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/entity/SkillEntity.java) |
| `@Builder` | 8 | Lombok 生成链式建造者 API，避免多字段构造器传错参数顺序 | [`PageQuery.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/PageQuery.java) |
| `@NoArgsConstructor` | 8 | Lombok 生成无参构造器，供框架通过反射创建对象后逐个填值 | [`SkillEntity.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/entity/SkillEntity.java) |
| `@AllArgsConstructor` | 8 | Lombok 生成全参构造器，常与 `@Builder` 和 `@NoArgsConstructor` 配合使用 | [`SkillEntity.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/entity/SkillEntity.java) |
| `@SpringBootApplication` | 8 | 标记 Spring Boot 启动入口类，自动开启组件扫描与自动配置 | [`ResumeJpaApplication.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaApplication.java) |
| `@ToString` | 8 | Lombok 自动生成便于排查日志的字符串输出，可用 `exclude` 屏蔽手机号或邮箱等隐私字段 | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@Controller` | 8 | 声明服务端网页控制器，返回逻辑模板名交给 Thymeleaf 渲染 HTML | [`VisitorAdminController.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/controller/VisitorAdminController.java) |
| `@Builder.Default` | 7 | 让 Lombok `@Builder` 保留字段上写的默认初始值，不会被重置成 `0` 或 `null` | [`PageQuery.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/PageQuery.java) |
| `@EqualsAndHashCode` | 7 | 搭配 `onlyExplicitlyIncluded = true` 让 JPA 实体只按主键判断相等，避免集合里找不到对象 | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@Entity` | 7 | 标记该类是交给 Hibernate 管理的 JPA 数据库表实体 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@Table` | 7 | 明确指定 JPA 实体对应的物理数据库表名 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@Id` | 7 | 声明 JPA 实体对应的数据库主键列 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@GeneratedValue` | 7 | 声明主键由数据库自增列（`IDENTITY`）自动分配 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@EqualsAndHashCode.Include` | 7 | 把主键 `id` 单独加入 `equals`/`hashCode` 比较白名单 | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@Mapper` | 7 | 告诉 MyBatis 扫描该接口并在启动时自动生成执行 SQL 的代理实现 | [`ProjectMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/ProjectMapper.java) |
| `@Insert` | 7 | MyBatis 在接口方法上直接声明插入数据的 `INSERT` 语句 | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@Options` | 7 | 让 MyBatis 在插入完成后把数据库生成的自增主键自动填回实体对象的 `id` 字段 | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@RestController` | 6 | 组合了 `@Controller` 与 `@ResponseBody`，方法返回值直接转成 JSON 写回响应体 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@Tag` | 6 | 在 Swagger UI 文档里把同一个 Controller 下的接口归入一个分组标题 | [`VisitorController.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/controller/VisitorController.java) |
| `@PutMapping` | 6 | 处理 HTTP PUT 幂等全量更新请求 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@RequestParam` | 6 | 读取网址问号后面的查询参数（例如 `?category=Backend`） | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@DeleteMapping` | 6 | 处理 HTTP DELETE 删除资源请求 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@Update` | 6 | MyBatis 在接口方法上直接写修改数据的 `UPDATE` 语句（含手写乐观锁与原子点赞） | [`ProjectMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/ProjectMapper.java) |
| `@JsonAlias` | 6 | 让 Jackson 反序列化时同时兼容蛇形与驼峰多个输入字段名 | [`CreateVisitorMessageRequest.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/dto/CreateVisitorMessageRequest.java) |
| `@RabbitListener` | 6 | 让方法持续监听指定 RabbitMQ 队列，收到消息自动触发回调消费 | [`VisitorEventConsumer.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventConsumer.java) |
| `@QueueBinding` | 6 | 在消费者注解里一次性声明队列、交换机和路由键之间的对应关系 | [`VisitorEventConsumer.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventConsumer.java) |
| `@Queue` | 6 | 声明 RabbitMQ 持久化队列名称和附加参数 | [`VisitorEventConsumer.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventConsumer.java) |
| `@Exchange` | 6 | 声明 RabbitMQ 交换机名称与类型（如 Topic） | [`TwinResumeSyncListener.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/mq/TwinResumeSyncListener.java) |
| `@BeforeEach` | 6 | JUnit 5 在每条测试方法开跑前执行前置准备或状态清理 | [`AdminVendorSecurityTest.java`](../sp_svc_admin_vendor/src/test/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorSecurityTest.java) |
| `@MockitoBean` | 6 | Spring Boot 4 官方测试替换容器 Bean 的 Mock 注解（取代旧版 `@MockBean`） | [`TwinR4jResilienceIntegrationTest.java`](../sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jResilienceIntegrationTest.java) |
| `@Tool` | 6 | Spring AI 2.0 把普通 Java 方法暴露给大模型作为可自主调用的工具函数 | [`TwinResumeAiTools.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/ai/TwinResumeAiTools.java) |
| `@ConditionalOnProperty` | 5 | 只有配置文件里指定开关等于目标值时，才把该组件注册进容器（例如本地默认关闭 MQ） | [`VisitorEventConsumer.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventConsumer.java) |
| `@Query` | 5 | 在 JPA Repository 上手写 JPQL 语句实现复杂模糊检索、分组统计或原子更新 | [`SkillRepository.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/repository/SkillRepository.java) |
| `@EnableResilientMethods` | 5 | 开启 Spring Framework 7 原生容错注解（`@Retryable` / `@ConcurrencyLimit`）拦截支持 | [`TwinResilienceConfig.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/config/TwinResilienceConfig.java) |
| `@ResponseBody` | 5 | 在普通网页 `@Controller` 里让个别方法直接输出 JSON 或空响应体（供原生 `fetch` 或 HTMX 删除使用） | [`VisitorAdminController.java`](../sp_svc_admin_vanilla/src/main/java/me/eneisyou/sp_svc_admin_vanilla/controller/VisitorAdminController.java) |
| `@Min` | 4 | 检查数值字段不能小于指定下限 | [`UpsertSkillRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertSkillRequest.java) |
| `@ExceptionHandler` | 4 | 告诉全局异常处理器专门接住哪一种异常并转成统一错误响应 | [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java) |
| `@AutoConfigureMockMvc` | 4 | 自动装配 `MockMvc`，不用开真实端口就能模拟完整 HTTP 请求与安全过滤链 | [`ResumeJpaControllerTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaControllerTest.java) |
| `@Pattern` | 4 | 用正则表达式检查字符串格式（例如项目短标识 `slug` 只允许小写字母、数字和短横线） | [`UpsertProjectRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertProjectRequest.java) |
| `@Email` | 4 | 检查字符串必须符合合法电子邮箱格式 | [`UpsertProfileRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertProfileRequest.java) |
| `@Delete` | 4 | MyBatis 在接口方法上直接声明删除数据的 `DELETE` 语句 | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@Argument` | 4 | 给 RabbitMQ 队列传入扩展参数（如 `x-dead-letter-exchange` 指定死信队列去向） | [`VisitorEventConsumer.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventConsumer.java) |
| `@Mock` | 4 | Mockito 为纯单元测试创建隔离替身对象，不启动 Spring 容器 | [`TwinR4jChatServiceTest.java`](../sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jChatServiceTest.java) |
| `@PostExchange` | 4 | Spring 7 声明式 HTTP 客户端发起 POST 请求 | [`ResumeAdminClient.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/client/ResumeAdminClient.java) |
| `@ModelAttribute` | 4 | 把 HTML 表单提交的一组字段自动组装进 Java 表单对象 | [`ResumeAdminController.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/controller/ResumeAdminController.java) |
| `@DeleteExchange` | 4 | Spring 7 声明式 HTTP 客户端发起 DELETE 请求 | [`VisitorAdminClient.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/client/VisitorAdminClient.java) |
| `@ConcurrencyLimit` | 4 | Spring 7 原生并发限流，配合 Java 25 虚拟线程防止海量并发瞬间打满下游数据库连接池 | [`TwinChatService.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/service/TwinChatService.java) |
| `@Max` | 3 | 检查数值字段不能大于指定上限 | [`UpsertSkillRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertSkillRequest.java) |
| `@ConditionalOnMissingBean` | 3 | 只有业务微服务自己没提供同类 Bean 时，公共自动配置库才注册默认兜底实现 | [`AuditAopAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/AuditAopAutoConfiguration.java) |
| `@AutoConfiguration` | 2 | Spring Boot 4 自动配置类标记（登记在 `AutoConfiguration.imports` 清单中自动加载） | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@Override` | 2 | 让 Java 编译器核对当前方法确实准确覆写了父类或接口里的方法 | [`SpLibConfigRuntimeHints.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aot/SpLibConfigRuntimeHints.java) |
| `@Testcontainers` | 2 | JUnit 5 自动管理测试用 Docker 容器启停（本机无 Docker 时自动跳过不报错） | [`ResumeJpaSystemIntegrationTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaSystemIntegrationTest.java) |
| `@Container` | 2 | 声明需要由 Testcontainers 自动拉起和清理的真实 PostgreSQL 17 测试容器 | [`ResumeJpaSystemIntegrationTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaSystemIntegrationTest.java) |
| `@ServiceConnection` | 2 | Spring Boot 4 自动把测试容器随机端口和账号密码注入数据源，不用手写测试数据库地址 | [`ResumeJpaSystemIntegrationTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaSystemIntegrationTest.java) |
| `@EnableCaching` | 2 | 启用 Spring Cache 缓存拦截（单独拆出配置类，避免影响 `@DataJpaTest` 切片测试） | [`ResumeCacheConfig.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/config/ResumeCacheConfig.java) |
| `@Cacheable` | 2 | 执行方法前先查缓存，命中就直接返回，未命中再查数据库并回写缓存 | [`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java) |
| `@CacheEvict` | 2 | 数据更新成功后自动清空旧缓存，确保后续查询读到最新结果 | [`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java) |
| `@Modifying` | 2 | 告诉 Spring Data JPA 这条 `@Query` 是改数据的 UPDATE/DELETE，并清理一级缓存防止读到旧值 | [`ProjectStatsRepository.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/repository/ProjectStatsRepository.java) |
| `@EnableAsync` | 2 | 开启 Spring 异步执行支持（虚拟线程开启时会自动交给虚拟线程运行） | [`VisitorResilienceConfig.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/config/VisitorResilienceConfig.java) |
| `@PatchMapping` | 2 | 处理 HTTP PATCH 局部状态修改请求（如后台审核通过访客留言） | [`VisitorController.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/controller/VisitorController.java) |
| `@Async` | 2 | 把发通知等耗时副操作放到后台线程异步执行，不拖慢主接口响应时间 | [`VisitorEventPublisher.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventPublisher.java) |
| `@TransactionalEventListener` | 2 | 等外层数据库事务真正提交成功（`AFTER_COMMIT`）后再执行事件回调，杜绝事务回滚却发出假消息 | [`VisitorEventPublisher.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/mq/VisitorEventPublisher.java) |
| `@ExtendWith` | 2 | 为 JUnit 5 启用 Mockito 扩展，自动初始化测试类里的 `@Mock` 字段 | [`TwinR4jChatServiceTest.java`](../sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jChatServiceTest.java) |
| `@SuppressWarnings` | 2 | 在已确认类型安全的单元测试泛型 Mock 处屏蔽编译器冗余告警 | [`TwinR4jChatServiceTest.java`](../sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jChatServiceTest.java) |
| `@CircuitBreaker` | 2 | Resilience4j 2.4.0 断路器：下游连续报错达阈值时自动跳闸快速失败并改走降级方法 | [`TwinKnowledgeService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinKnowledgeService.java) |
| `@EnableWebSecurity` | 2 | 启用 Spring Security 7 Web 安全过滤链以生效自定义登录与 CSRF 防护规则 | [`AdminSecurityConfig.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminSecurityConfig.java) |
| `@EnableMethodSecurity` | 2 | 启用方法级别的权限检查注解能力（例如 `@PreAuthorize`） | [`AdminSecurityConfig.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminSecurityConfig.java) |
| `@PutExchange` | 2 | Spring 7 声明式 HTTP 客户端发起 PUT 全量更新请求 | [`ResumeAdminClient.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/client/ResumeAdminClient.java) |
| `@PatchExchange` | 2 | Spring 7 声明式 HTTP 客户端发起 PATCH 局部更新请求（需配 JDK `HttpClient`） | [`VisitorAdminClient.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/client/VisitorAdminClient.java) |
| `@Target` | 1 | Java 元注解，限定自定义注解只能贴在方法等指定位置上 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@Retention` | 1 | Java 元注解，设为 `RUNTIME` 让程序运行起来后 AOP 切面依然能读到注解信息 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@Documented` | 1 | Java 元注解，让自定义注解随 Javadoc 文档一并展示出来 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@JsonInclude` | 1 | 让 Jackson 输出 JSON 时跳过值为 `null` 的字段，缩小网络响应体积 | [`ApiResponse.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java) |
| `@JsonFormat` | 1 | 强制日期时间字段输出为标准 ISO-8601 字符串格式，防止前端解析失败 | [`ApiResponse.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java) |
| `@RestControllerAdvice` | 1 | 全局拦截所有 `@RestController` 抛出的异常，统一包装成标准 JSON 错误返回 | [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java) |
| `@ConfigurationProperties` | 1 | 把配置文件中指定前缀下的一整组配置项自动读进不可变 Java Record | [`SpLibConfigProperties.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/properties/SpLibConfigProperties.java) |
| `@Aspect` | 1 | 声明一个 AOP 切面类，集中封装日志审计等公共横切逻辑 | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@Around` | 1 | AOP 环绕通知：在目标方法执行前后自动包上一层计时与异常记录逻辑 | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@ConditionalOnClass` | 1 | 只有微服务真的引入了 AspectJ 类时，才装配审计切面配置 | [`AuditAopAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/AuditAopAutoConfiguration.java) |
| `@ConditionalOnWebApplication` | 1 | 仅在 Servlet Web 应用下生效，防止纯命令行批处理程序误加载 Web 异常处理器 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@EnableConfigurationProperties` | 1 | 显式启用指定强类型配置属性类并注册进 Spring 容器 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@ImportRuntimeHints` | 1 | 提前向 GraalVM 原生编译报备需要打进二进制的模板和 YAML 资源白名单 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@DataJpaTest` | 1 | Spring Boot 4.2 JPA 切片测试：只加载持久层和内存数据库，快速验证 Repository 与 SQL | [`ResumeJpaRepositorySliceTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaRepositorySliceTest.java) |
| `@Version` | 1 | JPA 自动乐观锁版本号列：更新记录时自动核对版本，防止多人并发修改互相覆盖 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@Retry` | 1 | Resilience4j 重试注解：下游出现短暂网络抖动时自动按指数退避重发请求 | [`TwinKnowledgeService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinKnowledgeService.java) |
| `@RateLimiter` | 1 | Resilience4j 限流注解：控制单位时间内进入 AI 对话接口的最大次数，保护大模型预算 | [`TwinChatService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinChatService.java) |
| `@Bulkhead` | 1 | Resilience4j 信号量并发舱壁：限制同时执行 AI 对话的平台线程数，防止慢调用拖垮整台服务 | [`TwinChatService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinChatService.java) |

---

### 6.2 Dart 3.14 / Freezed 3 / Injectable 3 / Riverpod 4 / `package:meta` 全量注解索引（共 17 个不重复注解）

| 注解 | 频次 | 核心作用（大白话速览） | 源码直达 |
| :--- | :---: | :--- | :--- |
| `@override` | 135 | 让 Dart 编译器确认当前方法确实覆写了父类或接口的方法，防止拼写出错 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@Default` | 69 | 给 Freezed 不可变类的可选参数指定安全默认值（例如空列表、`'全部'` 或 `false`） | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@JsonKey` | 29 | 告诉代码生成器把后端蛇形 JSON 键名（例如 `trace_id`、`full_name`）对应到 Dart 驼峰属性 | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@freezed` | 22 | 编译期自动生成不可变数据类、`copyWith`、按值比较的 `==` 以及配合 `sealed` 的穷尽匹配 | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@immutable` | 18 | 来自 `package:meta`，提醒编译器和开发者该类及子类的所有字段都必须是 `final` 不可变 | [`load_resume_overview_use_case.dart`](../fl_app_client_riverpod/lib/domain/usecases/load_resume_overview_use_case.dart) |
| `@Named` | 18 | 当 `get_it` 容器里有多个同类型对象（如 3 个后端网址 `String`）时贴上名字标签，防止注入张冠李戴 | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@Riverpod` | 16 | Riverpod 4 代码生成配置注解，配合 `keepAlive: true` 让客户端、仓储、5 个 UseCase 与核心状态常驻不销毁 | [`data_providers.dart`](../fl_app_client_riverpod/lib/providers/data_providers.dart) |
| `@injectable` | 16 | 注册为每次获取新建实例的工厂依赖，专供 Bloc、Cubit 以及它们的 5 个业务用例使用 | [`load_resume_overview_use_case.dart`](../fl_app_client_bloc/lib/domain/usecases/load_resume_overview_use_case.dart) |
| `@lazySingleton` | 8 | 首次真正使用时才创建唯一实例并全应用复用（如 `FlspApiClient` 和三大数据仓储） | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@dev` | 6 | 仅在开发环境初始化容器时生效（连接本机 `localhost:8081/8082/8083`） | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@prod` | 6 | 仅在生产环境打包时生效（连接 `--dart-define` 指定的线上云网关域名） | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@riverpod` | 2 | Riverpod 默认自动销毁（autoDispose）注解，适合轻量派生计算和按项目标识查询的 Family Provider | [`resume_providers.dart`](../fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart) |
| `@InjectableInit` | 2 | 标记 `injectable_generator` 的扫描起点，自动生成 `injection.config.dart` 装配清单 | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@module` | 2 | 声明外部类注册工厂，把来自纯 Dart 包 `da_pkg_common` 的客户端和仓储统一放进 `get_it` | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@visibleForTesting` | 1 | 限定测试辅助构造器或方法只能在 `test/` 里调用，在正式业务代码里误用会标黄提醒 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@useResult` | 1 | 提醒调用方必须接收处理方法返回值，不要顺手丢弃导致遗漏 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@JsonSerializable` | 1 | 编译期生成零反射 `fromJson`/`toJson`（开启 `genericArgumentFactories` 支持泛型 `ApiResponse<T>`） | [`api_response.dart`](../da_pkg_common/lib/src/model/api_response.dart) |

---

### 6.3 Flutter 官方与生态全量 `【Widget】` 索引

| Widget 名称 | 频次 | 核心作用（大白话速览） | 源码直达 |
| :--- | :---: | :--- | :--- |
| `SizedBox`（含 `.shrink` / `.expand`） | 87 | 极轻量的固定留白、精确尺寸盒子、零尺寸隐藏占位或铺满父容器 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `Text` | 70 | 显示文字并读取主题字号、字重与黑青橙配色变量 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `Container` | 34 | 同时需要背景色、圆角、边框、阴影和内外边距时使用的多合一盒子 | [`projects_section_view.dart`](../fl_pkg_widget/lib/src/views/projects_section_view.dart) |
| `Row` | 30 | 从左到右水平排布多个子组件 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `Column` | 25 | 从上到下垂直排布多个子组件 | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |
| `MouseRegion` | 18 | 桌面和 Web 端监听鼠标移入移出、切换手型光标以及内滚区域的滚轮锁 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `GestureDetector` | 18 | 监听自定义点击与手势事件（用于无水波纹的玻璃卡片和胶囊按钮） | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `Expanded` | 16 | 在 `Row`/`Column` 里占满剩余空间并给内部 `ListView` 明确高度，防止无限高度报错 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `Icon` | 15 | 渲染矢量图标（Web 发行打包时自动裁剪掉没用到的图标字形） | [`scoped_project_detail_view.dart`](../fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart) |
| `AnimatedContainer` | 9 | 隐式动画主力：颜色、边框、阴影或尺寸变动时自动平滑过渡 | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `Padding` | 8 | 只负责加内边距的轻量单子盒，不需要背景装饰时比 `Container` 更省性能 | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `Align` | 8 | 把子组件对齐到父容器的指定角落或居中（例如聊天气泡左右分边） | [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) |
| `Wrap` | 8 | 流式自动换行排布，防止技能标签和筛选胶囊在窄屏右侧超出边界 | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |
| `BlocBuilder` | 8 | `flutter_bloc` 订阅状态变化并只局部重绘包裹的那一块界面 | [`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart) |
| `MaterialApp` / `MaterialApp.router` | 7 | 应用根容器（`.router` 接管 `GoRouter`、浏览器前进后退历史与黑青橙主题） | [`main.dart`](../fl_app_client_riverpod/lib/main.dart) |
| `Positioned` | 6 | 在 `Stack` 内按四边距离精确摆放悬浮顶栏、右侧面板与状态角标 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `SnackBar` | 6 | 底部非阻塞悬浮轻提示条（用来展示提交反馈、离线演示提示与复制邮箱成功） | [`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart) |
| `BlocProvider` | 6 | 向子树提供 Bloc 或 Cubit 实例并在界面销毁时自动关闭释放内存 | [`main.dart`](../fl_app_client_bloc/lib/main.dart) |
| `NoTransitionPage` | 6 | `go_router` 关闭默认整页转场动画，把过渡效果交给外壳里的 `AnimatedSwitcher` 精细控制 | [`app_router.dart`](../fl_app_client_bloc/lib/router/app_router.dart) |
| `ConstrainedBox` | 5 | 对子组件加上最大或最小宽高限制（如顶栏最大宽度、气泡最大宽度） | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `IgnorePointer` | 5 | 让纯装饰层或全透明浮层放行鼠标和滚轮事件，不挡住下层交互 | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `RepaintBoundary` | 4 | 划分独立 GPU 绘制缓存层，把 60fps 3D 画布重绘隔离起来不拖慢周围文字 | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `Transform.translate` | 4 | 在 GPU 合成层直接平移画面，不触发布局重算即可实现视差漂移和专栏滑入滑出 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `TextFormField` | 4 | 搭配 `Form` 做统一规则校验与中文错误提示的表单输入框 | [`visitor_section_view.dart`](../fl_pkg_widget/lib/src/views/visitor_section_view.dart) |
| `Scaffold` | 3 | 页面顶级视觉框架，提供深黑底色与底部 `SnackBar` 承载区域 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `Spacer` | 3 | 在 `Row`/`Column` 里自动撑开弹性空白，把两侧元素推向两端 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `LayoutBuilder` | 3 | 读取父容器真实可用宽度来做容器级自适应排版（比全局屏宽更可靠） | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `Stack` | 3 | 前后多层叠放画布（用来叠加 3D 舞台背景、履历浮层、右侧专栏与顶部导航栏） | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `ShellRoute` | 3 | `go_router` 持久化外壳路由：切到 `/projects/:slug` 时左侧 3D 舞台原地保活不重建 | [`app_router.dart`](../fl_app_client_riverpod/lib/router/app_router.dart) |
| `MediaQuery.sizeOf` | 3 | 只精准订阅屏幕宽高变化，避免系统字体或键盘状态变动触发无谓全树重绘 | [`flsp_theme.dart`](../fl_pkg_widget/lib/src/theme/flsp_theme.dart) |
| `ClipRRect` | 2 | 圆角裁剪，把毛玻璃模糊效果牢牢关在圆角框里不溢满全屏 | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `BackdropFilter` | 2 | 对底层像素做高斯模糊，呈现电影感毛玻璃悬浮效果 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `SingleChildScrollView` | 2 | 单个长内容块的滚动视口（如详情页纵向滚动、窄屏顶栏横向滚动防溢出） | [`scoped_project_detail_view.dart`](../fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart) |
| `Tooltip` | 2 | 鼠标悬停时弹出简短说明气泡，提升桌面端可用性 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `Center` | 2 | 快速把单个子组件放到父容器正中央 | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `Opacity` | 2 | 按滚轮进度同步控制浮层透明度，实现精确锁步淡入淡出 | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `CustomPaint` | 2 | 直接在 Skia/Impeller 画布上绘制 7 层 2.5D 角色舞台和 `.webp` 序列帧 | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `CircularProgressIndicator` | 2 | 异步提交留言或 AI 思考等待时的旋转加载指示器 | [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) |
| `ListView.separated` | 2 | 懒加载长列表并自动在相邻条目之间插入固定间距 | [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) |
| `AnimatedSwitcher` | 2 | 通过 `ValueKey` 识别新旧组件切换，自动播放交叉淡入淡出过渡 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `KeyedSubtree` | 2 | 给已有子界面挂上明确的身份 `Key`，配合 `AnimatedSwitcher` 准确触发过渡 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `DecoratedBox` | 2 | 只画背景渐变与边框，比 `Container` 更轻量 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `MultiBlocProvider` | 2 | 把多个顶层 `BlocProvider` 拍平写在一个列表里，避免一层套一层难以阅读 | [`main.dart`](../fl_app_client_bloc/lib/main.dart) |
| `BlocListener` | 2 | 只在状态满足条件变化时执行一次副作用（如打日志、弹提示），绝不重绘子界面 | [`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart) |
| `BlocConsumer` | 2 | 把 `BlocListener`（弹反馈提示条）和 `BlocBuilder`（刷新页面数据）合二为一 | [`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart) |
| `BlocSelector` | 2 | 只盯住状态里的单个字段（如 `isThinking`），其他字段怎么变都不会重绘当前子树 | [`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart) |
| `ProviderScope` | 2 | `flutter_riverpod` 应用根容器，托管所有 `@riverpod` Provider 状态并支持测试局部替换 | [`main.dart`](../fl_app_client_riverpod/lib/main.dart) |
| `SafeArea` | 1 | 自动避开移动端刘海屏、灵动岛和底部手势条 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `Flexible` | 1 | 允许子组件在剩余空间里按需收缩，防止水平行溢出 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `InkWell` | 1 | 提供标准点击热区与键盘焦点支持 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `FadeTransition` | 1 | 显式透明度动画组件，直接听命于 `AnimationController` 驱动，不触发 `build` 重算 | [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) |
| `SlideTransition` | 1 | 显式位移动画组件，与 `FadeTransition` 配合实现卡片依次滑入 | [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) |
| `AnimatedOpacity` | 1 | 隐式透明度渐变（用于离散履历节点的聚光灯高亮切换） | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `AnimatedScale` | 1 | 隐式微缩放动效（鼠标移上卡片时轻微浮起） | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `AnimatedSlide` | 1 | 隐式位移微动效（鼠标移上杂志条目时轻滑右移） | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `Theme` | 1 | 向下广播深色配色方案与自定义 `FlspThemeTokens` 设计变量 | [`flsp_theme.dart`](../fl_pkg_widget/lib/src/theme/flsp_theme.dart) |
| `Listener` | 1 | 直接监听底层指针和鼠标滚轮事件 `PointerScrollEvent`（`GestureDetector` 抓不到滚轮） | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `AnimatedBuilder` | 1 | 订阅动画控制器并只重绘内部单棵动画子树 | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `Form` | 1 | 配合 `GlobalKey<FormState>` 一次性检查访客留言表单全部输入框的合法性 | [`visitor_section_view.dart`](../fl_pkg_widget/lib/src/views/visitor_section_view.dart) |
| `ListenableBuilder` | 1 | 监听 `NarrativeScrollController` 滚轮进度变化并只刷新舞台相关区域 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `LinearProgressIndicator` | 1 | 顶部 2px 极细非阻塞异步加载进度条 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `ClipRect` | 1 | 矩形裁切视口，配合 `OverflowBox` 防止专栏滑入滑出瞬间出现黄黑溢出警告条 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `OverflowBox` | 1 | 允许子专栏在进出场动画期间保持目标宽度，再由外层 `ClipRect` 整齐裁边 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `TextField` | 1 | 轻量单行输入框（AI 数字分身回车即发场景，无需整套 `Form` 表单校验） | [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) |
| `ListView` | 1 | 适合把筛选胶囊、统计摘要和技能卡片拼在一起的纵向滚动容器 | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |
| `ListView.builder` | 1 | 按需懒构建同结构长列表（用于作品集目录列表） | [`projects_section_view.dart`](../fl_pkg_widget/lib/src/views/projects_section_view.dart) |
| `TweenAnimationBuilder` | 1 | 不用手动创建 `AnimationController` 就能实现的一次性插值动画（技能熟练度进度条） | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |
| `FractionallySizedBox` | 1 | 按父容器宽度的百分比（`0.0` ~ `1.0`）绘制技能熟练度填充条 | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |

---

### 6.4 本项目公开自定义 `【Widget】` 组件索引

| 自定义组件名称 | 所属包 | 职责说明 | 源码直达 |
| :--- | :---: | :--- | :--- |
| `PortfolioShellView` | `fl_pkg_widget` | 不依赖状态管理框架的 5 层 3D 滚轮叙事主舞台视图（被 3 套前端应用共享） | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
| `ProjectsSectionView` | `fl_pkg_widget` | 纯展示作品集目录专栏（含悬停预览横幅与实时点赞按钮） | [`projects_section_view.dart`](../fl_pkg_widget/lib/src/views/projects_section_view.dart) |
| `ScopedProjectDetailView` | `fl_pkg_widget` | 右侧 72% 局域项目详情纯展示视图（含“问问 AI 分身”一键追问按钮） | [`scoped_project_detail_view.dart`](../fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart) |
| `SkillsSectionView` | `fl_pkg_widget` | 纯展示技能矩阵、分类筛选条与统计摘要看板专栏 | [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) |
| `VisitorSectionView` | `fl_pkg_widget` | 纯展示访客留言表单与审核通过留言墙专栏 | [`visitor_section_view.dart`](../fl_pkg_widget/lib/src/views/visitor_section_view.dart) |
| `TwinChatSectionView` | `fl_pkg_widget` | 纯展示 AI 数字分身多轮对话与快捷提问胶囊专栏 | [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) |
| `GlassCard` | `fl_pkg_widget` | 带悬停隐式动效的毛玻璃卡片（提供 `enableBlur` 开关平衡 Web 帧率） | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `EditorialColumn` / `EditorialHairlineRow` / `FlspGlassSurface` | `fl_pkg_widget` | 杂志感专栏容器、细线悬停滑移行与轻量半透明表面 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `FadeSlideEntrance` | `fl_pkg_widget` | 基于显式 `AnimationController` 的交错入场动效容器 | [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) |
| `ResponsiveContainer` / `ResponsiveGrid` | `fl_pkg_widget` | 基于 `LayoutBuilder` 的容器级响应式限宽盒与自适应多列网格 | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `FloatingCapsuleNavbar` | `fl_pkg_widget` | 顶部常驻悬浮毛玻璃胶囊导航栏（1px 渐变描边 + 章节平滑跳转） | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `ResumeTimelineOverlay` | `fl_pkg_widget` | Stage 2 居中履历时间线浮层（视差漂移 + 当前节点聚光灯高亮） | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `ScrollytellingViewport` / `InteractiveStylizedAvatarStage` / `FrameSequenceAvatarStage` | `fl_pkg_widget` | 滚轮捕获视口 + 7 层矢量 2.5D 动态舞台 + 离线 `.webp` 序列帧正倒放渲染器 | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `FlspApp` / `PortfolioShellPage` / `ProjectDetailRouteOverlay` | `fl_app_client_{bloc,cubit,riverpod}` | 各前端应用的极薄连接页（把各自的状态层与路由接到共享 `PortfolioShellView`） | [`fl_app_client_riverpod/.../portfolio_shell_page.dart`](../fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart) |

---

## 七、常用本地运行与全栈验收命令速查

```bash
# 1. 一次性跑完全部 10 个后端模块测试（含 JPA、MyBatis、事务、Resilience4j、Spring 7、Security、HTMX 与 AOT 编译）
./gradlew test --no-daemon

# 2. 启动本地基础设施，并按需并行拉起对照微服务（端口互不冲突，可左右对比）
docker compose up -d
./gradlew :sp_svc_resume_jpa:bootRun      # 8081  ｜  ./gradlew :sp_svc_resume_mybatis:bootRun   # 8181
./gradlew :sp_svc_visitor_jpa:bootRun     # 8082  ｜  ./gradlew :sp_svc_visitor_mybatis:bootRun  # 8182
./gradlew :sp_svc_twin_r4j:bootRun        # 8083  ｜  ./gradlew :sp_svc_twin_vt:bootRun          # 8183
./gradlew :sp_svc_admin_vendor:bootRun    # 8084  ｜  ./gradlew :sp_svc_admin_vanilla:bootRun    # 8184

# 3. 前端 5 包依赖安装、代码生成、零告警静态分析、全部单元测试与 3 套 Web 生产发行构建
flutter pub get
(cd da_pkg_common && dart run build_runner build && dart test)
(cd fl_pkg_widget && flutter test)
(cd fl_app_client_bloc && dart run build_runner build && flutter test && flutter build web --release)
(cd fl_app_client_cubit && dart run build_runner build && flutter test && flutter build web --release)
(cd fl_app_client_riverpod && dart run build_runner build && flutter test && flutter build web --release)
dart analyze da_pkg_common fl_pkg_widget fl_app_client_bloc fl_app_client_cubit fl_app_client_riverpod
```
