# `flsp` 全局学习导航与三栈分层架构手册

> **怎么读这个项目最轻松？**
> 本仓库按 **「代码即教材（Code-as-Textbook）」** 的思路编写：你不需要一边翻代码一边到处查资料，几乎每一份源码、数据库迁移脚本和配置文件里，都已经用**通俗完整的大白话**写清了“它处于哪一层、依赖对象是从哪创建并注入进来的、谁调用了这里、数据一步步流向哪里、注解和 Widget 底层干了什么，以及哪些坑千万不能踩”。
>
> 本文档负责把全仓 **20 个平铺子模块（12 后端 + 5 前端 + 3 Python）** 与 **`gradle/build-logic/` 5 张约定插件卡**串成一张清晰的地图：**先认路标，再看懂双静态模块化单体架构与三栈分层，再按控制变量对照表、阅读路线、全量索引与命令速查逐个击破**。视觉配色规范、3D 滚轮节奏与资产替换指南见 [vision.md](./vision.md)；仓库硬规范与 AI 协作准则见根目录 [agents.md](../agents.md)。

---

## 一、全仓统一 14 个标签与注释语法约定

### 1.1 14 个中文和日企标准标签汇总

为了避免源码注释与工程设计文档里出现五花八门的写法，全仓统一使用下面 **6 大类共 14 个标准方括号标签**（前 5 大类共 11 个用于全部手写源码、配置文件与 Terraform 脚本；第 6 大类共 3 个专门用于 `doc/design/` 日本瀑布工程文档）。看到标签就能一眼知道这段话在回答什么问题：

| 分类 | 标准标签 | 固定职责（大白话说明这段在回答什么问题） | 常见出现位置与示例 |
| :--- | :--- | :--- | :--- |
| **1. 结构导航** | **`【文件定位】`** | 写在每个文件最顶部：说清这个文件处于哪一层、负责什么业务、和哪些文件配合。 | 所有 Java、Dart、Python、Gradle、YAML、Terraform、HTML、CSS、JS 文件顶部 |
| | **`【分区】`** | 写在文件内部的区块分隔线上：把长文件切成“字段区 / 构造区 / 查询区 / 写操作区 / 测试区”等清晰块。 | 控制器、服务类、状态机、配置文件的各个段落开头 |
| **2. 语法与界面** | **`【注解】`** | 写在每一个 Java 或 Dart 注解的正上方：讲清这个注解干嘛用、框架编译期或运行期对它做了什么，以及它和哪个配置类/切面/代码生成器配合。 | `@Transactional`、`@CircuitBreaker`、`@freezed`、`@Riverpod` 等 |
| | **`【Widget】`** | 写在 Flutter 界面树里每一个官方组件、第三方组件和自定义组件上方：讲清它画出什么界面、父子尺寸约束怎么传递、为什么选它而不是别的组件。 | `Stack`、`Expanded`、`BackdropFilter`、`PortfolioShellView` 等 |
| **3. 原理与规则** | **`【作用与原理】`** | 用日常大白话解释类、方法、SQL、配置项或关键代码行“做了什么”以及“为什么要这样写、底层怎么运转”。 | 各类核心业务逻辑、SQL 语句、YAML 配置项、Python 训练脚本 |
| | **`【规则级别】`** | 标明某条写法属于哪一档，防止把个人习惯当成死规定：<br>• **《框架强制》**：不这么写编译或启动直接报错（如 `-parameters`、`@Retention(RUNTIME)`）；<br>• **《工程规范》**：不写也能跑，但为了防错、好维护形成的行业好习惯；<br>• **《架构取舍》**：多种方案都能跑，说明本项目为什么选当前这一种。 | 配置前缀禁下划线、分页 `size` 封顶 100、为何用模块化单体等 |
| **4. 关联与数据流** | **`【依赖来源】`** | **专讲依赖注入的来龙去脉**：只要代码里出现构造器注入、`@Bean`、`@Autowired`、`get_it`/`@Named` 或 `@Riverpod`，就必须写清：① 类型定义在哪个文件；② 实例在哪个类的哪一行创建并放进容器；③ 容器怎么把它送到当前类。 | 各模块 Service/Controller、`injection.dart`、`data_providers.dart` |
| | **`【调用链路】`** | 把孤立的文件连成网：讲清“谁调用了当前类或方法 → 它内部依次调用了谁 → 返回结果交给了谁”。 | 跨层调用、进程内跨模块直调（`ResumeModuleApi`）、云端事件回调 |
| | **`【数据流向】`** | 一步步追踪数据的形态变化：从用户输入或 HTTP 请求出发，经过校验、转换、查库/缓存或断网切本地数据，最终变成界面画面或 JSON 响应。 | 表单提交、乐观点赞、AI 多轮对话、缓存读写与离线降级 |
| **5. 对照与避坑** | **`【对比学习】`** | 横向对比本项目的控制变量模块或同类技术：讲清两种生产写法各自好在哪里、适合什么团队。 | MyBatis vs JPA、双单体对比、Java 25 `record` vs Lombok、Bloc vs Cubit vs Riverpod |
| | **`【避坑提醒】`** | 直接点出真实项目里最容易踩的坑和背后原因，帮初学者提前绕开。 | JPA 实体禁贴 `@Data`、AOP 同类自调用失效、WebJars 遇 GraalVM 坑等 |
| **6. 工程文档专用**<br>（`doc/design/`） | **`【現場用語】`** | 专用于 `doc/design/` 瀑布开发教材：用大白话拆解本阶段高频日文 IT 专业术语、缩写与现场口语（如 `RFP`、`請負/準委任`、`手戻り`、`エビデンス`、`デグレード`、`申送り`、`切り分け`）。 | 全部 6 篇 `doc/design/01~06_*.md` |
| | **`【成果物范本】`** | 清晰标明后面紧跟的是基于统一虚构企业级案例（NexaSales ERP）的**标准日系工程交付物范本**，与前后原理解释清楚区隔。 | 要件一覧、テーブル定義書、画面項目定義書、決定表、テスト仕様書、障害管理票、RTM 追踪矩阵等 |
| | **`【レビュー観点】`** | 站在日本现场 PL / 上級 SE / 客户视角，列出评审会（デザインレビュー / テストレビュー）最常挑刺的检查清单与阶段准出条件（Exit Criteria）。 | 每篇 `doc/design/*.md` 末尾评审把关与准出章节 |

### 1.2 全仓统一注释语法与深度标准

全项目**彻底弃用老旧的 `/** ... */` 块注释**，并按不同语言的语法特点统一如下：

| 注释用途 | 统一语法 | 适用文件类型与大白话说明 |
| :--- | :--- | :--- |
| **Java / Dart 文档注释** | `///`（原生 Markdown） | **Java 25（JEP 467）** 与 **Dart** 统一用 `///` 写类/接口/方法/字段文档注释，善用 Markdown 语法（反引号 `` `code` ``、`**加粗**`、列表、代码块）。注意两点：① 空白 `///` 行尾不留空格（配合 Spotless）；② Java `///` 里规则级别徽标一律用双书名号 **`《框架强制》` / `《工程规范》` / `《架构取舍》`**，严禁裸写 `[中文]`，否则 JDK 25 `javadoc` 会把它误认成 `{@link}` 链接而报错。 |
| **普通行注释** | `//`（单行 / 多行） | **Java、Dart、Kotlin/Gradle（`.kts`，Kotlin 不支持 `///` 故统一用 `//`）、JavaScript、Terraform（`.tf` / `.tfvars.example`，HCL2 原生支持 `//`，`infra/` 下严禁出现 `#` 注释）** 的分区头与行内说明一律用 `//`。 |
| **内嵌 PlantUML 图** | `/*` + `@startuml` ... `@enduml` + `*/` | 在 Java / Dart / Kotlin / Terraform 源码里内嵌架构图或时序图时，统一用**无行前缀的普通块注释 `/* ... */`**（不要在图内每行前加 `//` 或 `*`），保证 VS Code `PlantUMLServer`（端口 `18080`）按 `Alt+D` / `Option+D` 直接渲染零报错。 |
| **Python 注释与文档** | `#` 与 `"""..."""` | **Python 3.13**（`py_lib_common`、`py_model_blend`、`py_algo_duckrl`）遵循 PEP 8 / PEP 257，文件头和行内用 `#`，类/函数文档用 `"""..."""`（同样沿用 11 个 `【标签】` 与 `《规则级别》`；根目录 `pyproject.toml` 已忽略 `RUF001~003` 以支持中文全角标点）。 |
| **其他语法受限文件** | `#` / `/* ... */` / `<!--/* ... */-->` | **YAML**（`.yaml`/`.yml`）、**`.properties`** 与 **Dockerfile** 因语言规范仅支持 `#`；**CSS** 用 `/* ... */`；**Thymeleaf** 局部碎片用服务端剥离注释 `<!--/* ... */-->`。 |

#### 1.2.1 源码与配置注释的 5 条核心质量标准

1. **以真实代码逻辑为唯一事实来源**：每次修改注释前先完整读懂所属模块及其上下游调用关系，遇到过时、与现行代码不符的旧注释必须先纠正再补充，严禁使用脚本做机械替换。
2. **逐行作用与函数全参数注释**：关键业务语句、配置项以及每一个函数/方法/构造器/记录类的**全部参数**都必须解释清楚「代表什么含义、来自哪个上游文件或调用方、起什么作用」，避免句子残缺或模棱两可。
3. **注解与装饰器三段式说明**：凡出现 Java / Dart 注解或 Python 装饰器，说明三点：① 写上后在编译期或运行期获得的实际效果；② 是否存在等效替代写法以及为何等效或不等效；③ 本项目采用当前写法的原因。
4. **多对多可跳转路径**：跨文件引用统一采用「仓库根目录相对路径 + 类/方法/配置键」（不写易失效的硬编码行号），清晰覆盖多对多上游来源与下游消费方。
5. **无隐喻大白话表述**：使用通俗、直白、句子成分完整的中文说明（保留日企现场与框架标准专有名词），不依赖比喻或类比，避免初学者误解底层机制。

### 1.3 日本 IT 业界最佳实践瀑布开发实战教材（6 篇通用体系）

本套 `doc/design/` **6 篇阶段贯通型教材**与本仓库自身业务完全解耦，采用通用化方式——以一个虚构的日本 BtoB 企业级受発注・在庫・販売管理系统 **「NexaSales ERP（Java 25 + Spring Boot 4 + MyBatis モジュラーモノリス / GCP Cloud Run + Cloud SQL + Memorystore）」** 贯穿瀑布 V 字模型全部 6 大阶段，用统一追溯编号（`PRB/BR/FR/NFR ↔ SCR/API/TBL/BAT/IF ↔ CLS/SQL/PRM/RUN ↔ UT ↔ ITA/ITB/ST ↔ UAT/OT`）首尾闭环。

- **各技术线横向贯通**：每一篇文档的第五章均在同一阶段下并行拆解 **Spring Boot 模块化单体后端**、**3 套假设前端方案（React 18 + TypeScript / Spring MVC + Thymeleaf / Flutter Web，各自独立拆分为「社内管理画面」与「顧客向けポータル」并附横向对比表）**、**Python 移行与算法工具**、**GCP 基盤インフラ**、**CI/CD 运维保守** 与 **共通 PM 管理**。
- **图表全内嵌**：全套 6 篇共内嵌 **29 张 PlantUML 图**（全部直接写在各 `.md` 的 ```` ```plantuml ```` 代码块中，无需外部 `.puml` 依赖）；在根目录跑 `./gradlew startPlantumlServer` 即可在 VS Code（端口 `18080`）按 `Alt+D` / `Option+D` 实时渲染预览。

| 瀑布阶段（V 字模型） | 文档路径 | 核心任务、代表交付物与 V 字对应关系 |
| :--- | :--- | :--- |
| **01. 需求定义文档（要件定義 / RDD）** | [01_rdd.md](./design/01_rdd.md) | 現行業務分析（As-Is / To-Be）、スコープ定義、業務/機能/非機能要件（IPA 6 大分類）、移行・運用・教育要件、総合テスト計画骨子与 RTM 初版（对应 `06_uat`） |
| **02. 基本设计文档（基本設計 / BDD）** | [02_bdd.md](./design/02_bdd.md) | 方式設計、システム/ソフトウェア構成図、画面遷移・ワイヤーフレーム・画面項目、帳票・バッチ・外部 IF/API、論理 ER・CRUD・コード定義、共通仕様、GCP 基盤/運用/移行基本設計与結合テスト計画（对应 `05_sit`） |
| **03. 详细设计文档（詳細設計 / DDD）** | [03_ddd.md](./design/03_ddd.md) | パッケージ/クラス図、3 种前端受注シーケンス図、状態遷移表・決定表・IPO 処理仕様、物理 DDL・MyBatis SQL・悲観/楽観排他設計、フロント部品設計、バッチ/IF 細部、GCP パラメータシート、Runbook 初稿与単体テスト計画（对应 `04_put`） |
| **04. 实装与单元测试（製造・単体テスト / PUT）** | [04_put.md](./design/04_put.md) | コーディング規約、ブランチ/PR 構成管理、ビルド手順、コードレビュー記録、静的解析（SpotBugs/Checkstyle/ArchUnit/ESLint/dart analyze/ruff）、UT 仕様・成績書・C0/C1 カバレッジ、UT 障害流派与 UCL/LCL 品質分析（对应 `03_ddd`） |
| **05. 系统集成测试（結合・総合テスト / SIT）** | [05_sit.md](./design/05_sit.md) | ITa 内部結合、ITb 外部 4 社対向試験、ST 総合テスト（E2E 業務シナリオ・バッチ通し・負荷/ロングラン/限界性能・脆弱性診断・HA/PITR 障害復旧・端末互換・開発側運用/移行テスト）、障害管理票・なぜなぜ分析・信頼度成長曲線与 `RC-1` 凍結（对应 `02_bdd`） |
| **06. 受入与运维交接（受入テスト・移行・検収 / UAT）** | [06_uat.md](./design/06_uat.md) | 顧客主体 UAT、顧客情シス OT、本番前 2 回移行リハ与本番 0 円突合、ユーザー教育、稼働判定会（Go/No-Go）、週末 58 時間切替与日曜 18:00 切り戻し計画、検収書・納品物一覧、運用引継ぎ・申送り・Runbook/SLA、初期流動管理、契約不適合責任与 RTM 最終閉環（对应 `01_rdd`） |

---

## 二、20 模块整体架构与双静态模块化单体设计

本仓库采用 **扁平 Monorepo + 多模块开发**：根目录不放任何业务源码，只放三栈总配置（[`settings.gradle.kts`](../settings.gradle.kts)、[`pubspec.yaml`](../pubspec.yaml)、[`pyproject.toml`](../pyproject.toml)），全部 **20 个子模块（12 后端 + 5 前端 + 3 Python）** 直接平铺在根目录，不再额外套 `backend/`、`frontend/`、`python/` 中间层目录。Gradle 的公共构建插件也整齐收纳在 [`gradle/build-logic/`](../gradle/build-logic/) 中，不占用根目录。

全仓的 Java 包名（`me.eneisyou.<module>`）、Spring 配置前缀（`me.eneisyou.*`）、CloudEvents 事件类型（`me.eneisyou.*`）及容器镜像名都刻意**不写死仓库名 `flsp`**，确保各个公共库和业务域库高内聚、低耦合，随时可以通过保留在配置里的模板发布到 GitHub Packages 或私有 Git Tag 跨项目复用。

### 2.1 三栈 20 模块与 Gradle 约定插件全景表

#### 1. 后端 12 个 Gradle 模块（Java 25 + Spring Boot 4.2 + Gradle 9.9.2）

> 后端全部构建、检查、测试与打包规矩抽离在 [`gradle/build-logic/`](../gradle/build-logic/) 的 **5 张约定插件卡（Composite Build）**中，各模块按需“领卡”即可，根 [`build.gradle.kts`](../build.gradle.kts) 极简干净：
> - **`me.eneisyou.put-tool`**：Java 25 工具链、`java-library`、BOM、Lombok、`-parameters`、JUnit 5；
> - **`me.eneisyou.put-lint`**：Spotless 格式、SpotBugs 静态缺陷、JaCoCo（行覆盖率 ≥ 50%）；
> - **`me.eneisyou.sit-test`**：Gradle 9 `jvm-test-suite` 独立 `integrationTest` 套件 + 精简 `APP_URL` 透传；
> - **`me.eneisyou.sit-build`**：Spring Boot、GraalVM Native、Actuator、Swagger UI、`bootBuildImage`（仅 2 个总装入口领取）；
> - **`me.eneisyou.uat-tool`**：仅根工程领取（12 模块 JaCoCo 聚合报告 `testCodeCoverageReport`、全局唯一 `:installPlaywrightChromium`、PlantUML 容器启停）。

| 层次分类 | 模块目录 | 职责定位与核心技术路线 |
| :--- | :--- | :--- |
| **公共底座（2 个）** | [`ja_lib_common`](../ja_lib_common/build.gradle.kts) | 纯 Java 25 公共契约库（**零 Spring 依赖**）：放跨模块同步直调接口（`ResumeModuleApi`、`VisitorModuleApi`）、不可变 DTO、统一包装 `ApiResponse`、业务异常、`@AuditLog`、进程内本地事件 `ResumeUpdatedLocalEvent` 与 `CloudEventEnvelope` 信封。 |
| | [`sp_lib_config`](../sp_lib_config/build.gradle.kts) | Spring Boot 4.2 自动装配基座：CORS 跨域、`GlobalExceptionHandler` 全局异常、`@AuditLog` 审计切面、双云 CloudEvents HTTP Push 发布器与令牌守卫、GraalVM AOT 白名单，以及按需开启的 `@Order(1)` 单体 API 安全链 `MonolithApiSecurityAutoConfiguration`。 |
| **业务域实现库（8 个 `java-library`，各自独立跑 UT/IT，不单独打镜像）** | [`sp_svc_resume_mybatis`](../sp_svc_resume_mybatis/build.gradle.kts) | 简历与作品集域 · **纯 MyBatis 4.0.1 路线**（手写 `WHERE version = #{version}` 乐观锁 + `<script>` 动态 SQL + Spring Cache + Liquibase `resume` Schema）。 |
| | [`sp_svc_resume_jpa`](../sp_svc_resume_jpa/build.gradle.kts) | 简历与作品集域 · **纯 Spring Data JPA 路线**（`@Version` 自动乐观锁 + JPQL 聚合 + Spring Cache + 共享 Liquibase 脚本）。 |
| | [`sp_svc_visitor_mybatis`](../sp_svc_visitor_mybatis/build.gradle.kts) | 访客互动域 · **纯 MyBatis 4.0.1 + 虚拟线程 + `ScopedValue`** + `@Transactional` 全景（`readOnly`/`REQUIRES_NEW`/`AFTER_COMMIT`）+ 原子 SQL 点赞 + CloudEvents 幂等消费。 |
| | [`sp_svc_visitor_jpa`](../sp_svc_visitor_jpa/build.gradle.kts) | 访客互动域 · **纯 JPA + 虚拟线程 + `ScopedValue`** + 等价事务全景 + `@Modifying` 原子点赞 + CloudEvents 幂等消费。 |
| | [`sp_svc_twin_vt`](../sp_svc_twin_vt/build.gradle.kts) | AI 数字分身域 · **Java 25 虚拟线程路线**（`ScopedValue` + Spring 7 `@Retryable`/`@ConcurrencyLimit` + Resilience4j `@CircuitBreaker` + `StringRedisTemplate` + Spring AI 2.0 `@Tool`）。 |
| | [`sp_svc_twin_r4j`](../sp_svc_twin_r4j/build.gradle.kts) | AI 数字分身域 · **Resilience4j 全套路线**（平台线程 + `@CircuitBreaker`/`@Retry`/`@RateLimiter`/`@Bulkhead` + `StringRedisTemplate` + Spring AI 2.0 `@Tool`）。 |
| | [`sp_svc_admin_vendor`](../sp_svc_admin_vendor/build.gradle.kts) | 管理后台 SSR 域 · **Tailwind v4 独立 CLI + 本地 HTMX/Alpine.js（零 WebJars）** + Thymeleaf 业务碎片 + Spring Security 7（`@Order(2)` `/admin/**`）。 |
| | [`sp_svc_admin_vanilla`](../sp_svc_admin_vanilla/build.gradle.kts) | 管理后台 SSR 域 · **纯原生模块化 CSS + 原生 ES JS（零第三方库）** + 完全对称的 Thymeleaf 碎片 + Spring Security 7。 |
| **静态可执行模块化单体入口（2 个，真正产出 OCI 镜像）** | [`sp_app_flsp_mybatis`](../sp_app_flsp_mybatis/build.gradle.kts) | **MyBatis 路线总装入口**（`FlspMybatisApplication`）：静态装配 `resume_mybatis + visitor_mybatis + twin_vt + admin_vendor` → 产出无状态镜像 **`sp-app-flsp-mybatis`** → 部署 **GCP Cloud Run**（服务名同名）。 |
| | [`sp_app_flsp_jpa`](../sp_app_flsp_jpa/build.gradle.kts) | **JPA 路线总装入口**（`FlspJpaApplication`）：静态装配 `resume_jpa + visitor_jpa + twin_r4j + admin_vanilla` → 产出无状态镜像 **`sp-app-flsp-jpa`** → 部署 **阿里云 FC 3.0**（函数名同名）。 |

#### 2. 前端 5 个 Dart/Flutter 包（Dart 3.14 + Flutter Web + Pub Workspaces）

| 层次分类 | 包 / 应用目录 | 职责定位与技术路线 |
| :--- | :--- | :--- |
| **共享数据层（纯 Dart）** | [`da_pkg_common`](../da_pkg_common/pubspec.yaml) | 不依赖 Flutter：放 Freezed 3 不可变模型（`model/`）、Dio 远程客户端（`client/`）、离线演示数据（`local/`）与统筹断网降级的数据仓储（`repository/`）。 |
| **共享视图层（纯 UI）** | [`fl_pkg_widget`](../fl_pkg_widget/pubspec.yaml) | 不依赖任何状态管理框架：放黑·青·橙主题、动效、响应式容器、悬浮胶囊顶栏、3D 滚轮舞台与全部 6 个纯展示业务视图。 |
| **3 套控制变量 Web 客户端** | [`fl_app_client_riverpod`](../fl_app_client_riverpod/pubspec.yaml) | 5 个纯 Dart 业务用例（`domain/usecases/`）+ **纯 Riverpod**（`@Riverpod` 代码生成与原生 DI、`AsyncNotifier`、`family`、`ProviderContainer` 测试）。 |
| | [`fl_app_client_bloc`](../fl_app_client_bloc/pubspec.yaml) | 完全对称的 5 个业务用例 + **纯 Bloc** 事件驱动状态层 + `get_it`/`injectable` 编译期 DI + `go_router` `ShellRoute` + `bloc_test`。 |
| | [`fl_app_client_cubit`](../fl_app_client_cubit/pubspec.yaml) | 完全对称的 5 个业务用例 + **纯 Cubit** 方法驱动状态层 + `get_it`/`injectable` 编译期 DI + `go_router` `ShellRoute` + `bloc_test`。 |

#### 3. Python 3 个 `uv` Workspace 子项目（Python 3.13 + Ruff + Pytest）

| 子项目目录 | 职责定位与核心能力 | 运行环境与算力分工 |
| :--- | :--- | :--- |
| [`py_lib_common`](../py_lib_common/pyproject.toml) | **纯 Python 公共底座**（零重型框架依赖）：15-DoF MicroDuck 机器人单一事实来源（`microduck_spec.py`）、`(w,x,y,z)` 四元数与 3D 数学（`math3d.py`）、跨环境路径自动探测（`paths.py`）、SHA-256 资产清单与结构化日志。 | 全环境共享（本机 / CI / Colab） |
| [`py_model_blend`](../py_model_blend/pyproject.toml) | **Blender `bpy` 3D 资产工厂**：① 个人 3D 肖像自动精修 + 黑·青·橙 Cycles Metal GPU 光棚 + 96 帧 `.webp` 导出（直供前端 `FrameSequenceAvatarStage`）；② MicroDuck 15-DoF 外部网格二次加工、凸包碰撞体与 MuJoCo MJCF（`duck.xml`/`scene.xml`）自动生成。 | 本机 Apple Silicon macOS（Metal GPU） |
| [`py_algo_duckrl`](../py_algo_duckrl/pyproject.toml) | **MuJoCo + `rsl_rl` 双足强化学习工坊**：非对称 Actor-Critic `VecEnv`、50Hz 步态与表情奖励、ONNX / 脱敏假模型 / ESP32 `weights.bin` 三合一导出，以及 `google-colab-cli` 一键瘦身打包上云 GPU 训练。 | 本机 CPU 验证 + Google Colab GPU |

### 2.2 为什么采用双静态模块化单体架构

本项目面向对象包括日本 SIer 现场实战开发者。相比一上来就拆成 4～8 个独立微服务容器，**模块化单体（モジュラーモノリス / Modular Monolith）**才是中小团队和日本 SIer 现代项目最稳健的主流最佳实践：

1. **开发时“像微服务一样清清楚楚分家”**：8 个 `sp_svc_*` 业务库按领域隔离、各跑各的单测与集成测试、数据库按业务域严格划分独立 Schema（`resume.t_*`、`visitor.t_*`、`twin` 保留 Schema），**严禁跨 Schema 直接 `JOIN`**，保留随时拆服务的退路。
2. **部署时“装进一个无状态容器省钱又快”**：`sp_app_flsp_mybatis` 和 `sp_app_flsp_jpa` 各自把 4 个对应路线的业务库静态装进**单个 JVM 25 无状态镜像**，部署到 GCP Cloud Run 和阿里云 FC 3.0：
   - **同进程零网络损耗**：管理后台和 AI 数字分身调简历/访客数据时，直接调用 `ja_lib_common` 里的 Java 接口（[`ResumeModuleApi`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/api/ResumeModuleApi.java) / [`VisitorModuleApi`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/api/VisitorModuleApi.java)），绝不自己调自己走回环 HTTP！
   - **数据存储绝不塞进 Serverless 容器**：Cloud Run 和 FC 3.0 会自动缩到 0 实例，也会高并发弹出多个实例，所以生产环境直连双云**托管 PostgreSQL 17** 与**托管 Redis**（Redis 统一扛三件事：简历业务缓存、AI 数字分身对话历史、Spring Session 多实例共享管理台登录态），彻底避免丢数据和长连接断线。
   - **只把真正慢的外部异步通知交给云事件总线**：进程内联动（如简历改完清 AI 分身缓存）直接走 Spring 内存事件 [`ResumeUpdatedLocalEvent`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/event/ResumeUpdatedLocalEvent.java)；只有访客邀约通知（`me.eneisyou.visitor.invite.created`）保留 GCP Pub/Sub / 阿里云 EventBridge 的异步 HTTP Push 回调（`/internal/events/visitor-invite`），演示标准的 Serverless 异步解耦。

### 2.3 端口分配与单入口访问规则

- **后端统一单入口**：两个总装单体（`sp_app_flsp_mybatis` 与 `sp_app_flsp_jpa`）的 `application.yaml` 默认都监听 `${PORT:8080}`——同一进程内同时提供全部 REST 接口（`/api/v1/resume/**`、`/api/v1/visitor/**`、`/api/v1/twin/**`）、云事件回调（`/internal/events/**`）、Swagger UI（`/swagger-ui.html`）以及 Thymeleaf 管理后台（`/admin/**`）。
  - 如果想在本机同时拉起两套单体左右对比，直接给第二套传环境变量 `PORT=8081` 即可，互不冲突；上线云端时自动读取 Cloud Run / FC 3.0 注入的 `PORT`。
- **前端统一单入口**：3 套 Flutter Web 应用统一只认一个编译期参数 **`--dart-define=API_BASE_URL`**（本地开发默认 `http://localhost:8080`，生产构建时由 `uat.yaml` 分别注入 GCP Cloud Run 或阿里云 FC 3.0 的入口地址；同时保留 `RESUME_API_BASE_URL` / `VISITOR_API_BASE_URL` / `TWIN_API_BASE_URL` 供分域独立调试向下兼容）。

### 2.4 跨模块多对多依赖与协作关系总览

| 上游来源 / 契约层 | 直接依赖或调用它的下游模块（多对多） | 协作机制与边界说明 |
| :--- | :--- | :--- |
| **`ja_lib_common`**（纯 Java 契约） | `sp_lib_config`、全部 8 个 `sp_svc_*`、全部 2 个 `sp_app_flsp_*` | 提供跨模块直调接口 `ResumeModuleApi` / `VisitorModuleApi`、不可变 DTO、`ApiResponse`、`ResumeUpdatedLocalEvent` 与 `CloudEventEnvelope`（零 Spring 依赖）。 |
| **`sp_lib_config`**（自动装配基座） | 全部 8 个 `sp_svc_*`、全部 2 个 `sp_app_flsp_*` | 通过 `AutoConfiguration.imports` 按条件自动注入全局异常处理、CORS、`@AuditLog` 切面、三档 CloudEvents 适配器、入站令牌守卫与 `@Order(1)` API 安全链。 |
| **`sp_svc_resume_{mybatis,jpa}`** | 同路线 `sp_svc_twin_{vt,r4j}`、`sp_svc_admin_{vendor,vanilla}`、`sp_app_flsp_{mybatis,jpa}` | 实现 `ResumeModuleApi` 供同进程零网络直调；写库后清 Redis 缓存并发布进程内 `ResumeUpdatedLocalEvent` 通知数字分身刷新本地知识快照。 |
| **`sp_svc_visitor_{mybatis,jpa}`** | 同路线 `sp_svc_twin_{vt,r4j}`、`sp_svc_admin_{vendor,vanilla}`、`sp_app_flsp_{mybatis,jpa}` | 实现 `VisitorModuleApi` 供同进程直调；写库事务提交后（`AFTER_COMMIT`）经 `DomainEventPublisher` 推送访客邀约事件，并暴露 `/internal/events/visitor-invite` 幂等回调端点。 |
| **`da_pkg_common` + `fl_pkg_widget`** | `fl_app_client_riverpod`、`fl_app_client_bloc`、`fl_app_client_cubit` | `da_pkg_common` 负责远程 HTTP 与离线演示数据降级；`fl_pkg_widget` 负责全部纯展示界面与 3D 舞台；三套客户端各自仅切换状态管理与 DI 实现。 |
| **`py_lib_common`** | `py_model_blend`、`py_algo_duckrl` | 统一提供 15-DoF MicroDuck 关节顺序、限位、观测切片、3D 四元数数学与跨环境目录解析；`py_model_blend` 产出的 96 帧 `.webp` 供前端 `FrameSequenceAvatarStage` 消费，产出的 `duck.xml`/`scene.xml` 供 `py_algo_duckrl` 仿真与训练。 |
| **`infra/{gcp,aliyun}` + `.github/workflows/{put,sit,uat}.yaml`** | `sp_app_flsp_mybatis`（GCP）、`sp_app_flsp_jpa`（阿里云）、3 套 Flutter Web 前端 | Terraform 声明式创建双云托管底座并输出变量清单；`sit.yaml` 构建并推送验真单体镜像（`:tree-<12>`）；`uat.yaml` 零构建同步至双云并执行 UAT-0 探活与失败自动回退。 |

---

## 三、三栈标准分层设计与调用流程图

### 3.1 Spring Boot 后端分层设计与进程内协作流程

后端采用最清晰、最通用的 **「总装入口 + 4 层业务分层」** 结构。每个业务库的目录直接平铺在根包 `me.eneisyou.<module>/` 下，不用套五六层深目录，一眼就能看清职责边界：

```text
外部客户端请求（Flutter Web REST JSON / 管理员浏览器 HTML / HTMX / 原生 fetch / 云事件 Push）
  │
  ▼
[总装入口与双安全链]  sp_app_flsp_{mybatis,jpa}（FlspMybatisApplication / FlspJpaApplication）
  ├── @Order(1) MonolithApiSecurityAutoConfiguration（放行 /api/**、/actuator/**、/internal/events/**，处理 CORS）
  └── @Order(2) AdminSecurityConfig（守护 /admin/** 登录认证、CSRF 防护、Redis Spring Session）
  │
  ▼
[第 1 层 · 控制层]  controller/  ◀── 使用 ──▶  dto/（接收参数/表单、触发 @Valid 校验）
  │  只负责接请求、校验输入、把结果包装成 ApiResponse JSON 或 Thymeleaf HTML 返回，绝不直接碰数据库
  ▼
[第 2 层 · 服务层]  service/（承载核心业务规则、划定 @Transactional 事务边界、发内存/云事件）
  │  虚拟线程环境下经 context/ 的 Java 25 ScopedValue 传递 traceId；
  │  跨模块同步协作（如 admin / twin 读简历或写访客）直接调 ja_lib_common/api/ 的 Java 接口，零 HTTP 开销！
  ▼
[第 3 层 · 通用能力与集成层（按各业务库实际需要存在）]
  ├──▶ manager/（操作 Redis 缓存与会话、承载独立 REQUIRES_NEW 审计事务，避开同类自调用代理失效）
  ├──▶ event/（事务提交后发 ResumeUpdatedLocalEvent 内存联动，或经 DomainEventPublisher 推双云 CloudEvents）
  └──▶ ai/（封装 Spring AI 2.0 @Tool 工具函数，供大模型按需回调简历与邀约业务）
  │
  ▼
[第 4 层 · 数据持久化层（JPA 与 MyBatis 严格分路线，绝不混写）]
  ├── MyBatis 路线单体：mapper/（@Mapper + 显式 SQL / <script> 动态 SQL）◀──▶ entity/（普通 Java POJO）
  └── JPA 路线单体：    repository/（JpaRepository + JPQL）              ◀──▶ entity/（@Entity 实体）
  │
  ▼
底层云托管设施：PostgreSQL 17（resume / visitor / twin 独立 Schema，统一由 db.changelog-master.yaml 迁移）
              / Redis 7（业务缓存 + AI 会话 + Spring Session）
              / 双云 Serverless 事件总线（local ↔ GCP Pub/Sub Push ↔ 阿里云 EventBridge）
```

#### 后端标准目录与文件分工全清单

| 所属层次 | 目录位置（`me.eneisyou.<module>/` 或 `src/main/resources/`） | 这层用来放什么代码？ | 所在模块 |
| :--- | :--- | :--- | :--- |
| **总装入口层** | `FlspMybatisApplication.java` / `FlspJpaApplication.java` + `resources/application.yaml` + `resources/db/changelog/db.changelog-master.yaml` | 把 4 个对应路线的 `sp_svc_*` 库装进同一个无状态可执行进程，集中配置连接池、Redis、Liquibase 总清册并开启单体 API 安全链。 | `sp_app_flsp_mybatis`、`sp_app_flsp_jpa` |
| **纯 Java 公共契约** | `api/`、`dto/`、`event/`、`annotation/`、`exception/`、`model/` | 放跨模块直调接口（`ResumeModuleApi`、`VisitorModuleApi`）、共享不可变 DTO、`ResumeUpdatedLocalEvent`、`CloudEventEnvelope`、`@AuditLog`、`ErrorCode`、`ApiResponse`。 | `ja_lib_common` |
| **Spring 自动装配基座** | `autoconfigure/`、`aspect/`、`messaging/`、`properties/`、`aot/`、`web/` | 放 4 组 `@AutoConfiguration`（审计切面、Web/CORS/全局异常、双云 CloudEvents 适配器与入站守卫、按需开启的单体 `@Order(1)` API 安全链）与 GraalVM 白名单。 | `sp_lib_config` |
| **业务库局部配置与上下文** | `config/`、`context/` | 放各自业务域所需的配置类（缓存、Spring Security `@Order(2)` 管理台规则、Spring 7 容错切面顺序）与 Java 25 `ScopedValue` 请求追踪上下文。 | 8 个 `sp_svc_*` 业务库 |
| **定时 / 批处理入口** | `scheduler/` 或 `batch/` | 放 `@Scheduled` 定时任务或批量任务入口，与 `controller/` 同属“外部触发入口”。 | **本项目暂无需定时任务，预留规范位** |
| **第 1 层 · 控制层** | `controller/`、`dto/` | `@RestController` 返回 JSON，`@Controller` 返回 Thymeleaf 页面或碎片；`dto/` 与 `controller/` 平级，方便控制层和服务层共同引用。 | 8 个 `sp_svc_*` 业务库 |
| **第 2 层 · 服务层** | `service/` | 写核心业务判断、划定 `@Transactional` 事务范围、实现 `ResumeModuleApi`/`VisitorModuleApi` 供同进程其他模块直调。 | 8 个 `sp_svc_*` 业务库 |
| **第 3 层 · 能力与集成层** | `manager/`、`event/`、`ai/` | Redis 缓存与会话管理、独立 `REQUIRES_NEW` 审计子事务、事务提交后事件发布与 `/internal/events/**` 入站消费、Spring AI `@Tool` 工具。 | `sp_svc_resume_*`、`sp_svc_visitor_*`、`sp_svc_twin_*` |
| **第 4 层 · 持久化层** | `mapper/`（MyBatis）或 `repository/`（JPA）+ `entity/` | MyBatis 写显式 SQL；JPA 继承 `JpaRepository` 与 JPQL（JPA `@Entity` 严禁贴 `@Data`）。 | `sp_svc_resume_*`、`sp_svc_visitor_*` |
| **资源 · 数据库迁移** | `resources/db/changelog/` | 各业务域的 Liquibase YAML 建表与种子脚本（同域 JPA/MyBatis 共享完全一致的 `logicalFilePath`，由启动入口 `db.changelog-master.yaml` 统一汇总执行）。 | `sp_svc_resume_*`、`sp_svc_visitor_*` |
| **资源 · SSR 模板与静态文件** | `resources/templates/{common,auth,dashboard,projects,visitors}/` + `resources/static/{css,js}/` | 按业务拆分的 Thymeleaf 页面与碎片；`vendor` 版用 Tailwind v4 独立 CLI 编译 + 本地 HTMX/Alpine.js（零 WebJars），`vanilla` 版用纯原生 CSS/ES JS。 | `sp_svc_admin_vendor`、`sp_svc_admin_vanilla` |

### 3.2 Flutter 前端标准分层设计（MVVM + 单向数据流 UDF）

Flutter 官方架构指南（`docs.flutter.dev/app-architecture`）把前端代码清楚地划分为 **UI 层**、**Domain 业务用例层** 和 **Data 数据层** 三大块。对应到大家熟悉的 **MVVM** 分层同样非常直白：

- **V（View，视图层）**：只负责画界面和把用户的点击、输入回调出去，由共享包 `fl_pkg_widget` 里的纯展示视图与每个应用里极薄的 `pages/portfolio_shell_page.dart` 组成；
- **VM（ViewModel，状态管理层）**：保存当前页面处于“加载中 / 已就绪 / 提交中 / 离线演示”哪种状态，并决定收到用户操作后如何产出新状态，对应 `fl_app_client_bloc` 的 **Bloc**、`fl_app_client_cubit` 的 **Cubit** 以及 `fl_app_client_riverpod` 的 **Riverpod Notifier**；
- **M（Model，模型与数据层）**：代表“纯业务规则 + 不可变数据结构 + 数据读写调度”，对应各应用里的 **`domain/usecases/`（Domain 层）** 和纯 Dart 共享包 **`da_pkg_common`（Data 层：`model/` + `repository/` + `client/` + `local/`）**。

#### 前端单向数据流（Unidirectional Data Flow）箭头流程图

```text
【上半程：用户操作向上发出意图，逐层执行业务规则与取数】
浏览器地址栏 / 用户点击、输入表单、滚动滚轮
  │
  ▼
[UI 层 · 路由]         fl_app_client_*/lib/router/（go_router + ShellRoute，切右侧详情时左侧 3D 舞台原地保活）
  │
  ▼
[UI 层 · 视图 V]       fl_pkg_widget/lib/src/views/（纯展示界面）+ 各应用 lib/pages/（薄胶水连接）
  │  ── 向上发送意图（Bloc: add(Event) ｜ Cubit / Riverpod: 直接调方法）──▶
  ▼
[UI 层 · 状态 VM]      fl_app_client_*/lib/features/<域>/{bloc | cubit | provider}/（驱动加载/就绪/提交/离线状态）
  │
  ▼
[Domain 层 · 业务用例] fl_app_client_*/lib/domain/usecases/（5 个完全对称的业务用例：排序、筛选、校验、乐观点赞、AI 对话）
  │
  ▼
[Data 层 · 仓储 M]     da_pkg_common/lib/src/repository/（统筹远程并发拉取 + 断网自动切换本地演示数据）
  │
  ├──▶ 在线正常时：da_pkg_common/lib/src/client/（FlspApiClient + Dio 请求单体统一入口 API_BASE_URL，默认 http://localhost:8080）
  └──▶ 后端离线时：da_pkg_common/lib/src/local/（DemoResumeData 本地常量数据，不启动后端也能丝滑体验完整 3D 页面）

【下半程：全新不可变状态向下流动，精准驱动界面局部重绘】
后端 JSON（或本地 Demo）──▶ model/（Freezed 不可变 DTO）──▶ repository/ ──▶ domain/usecases/
  ──▶ 状态层产出全新不可变 State ──▶ BlocBuilder/Selector/Consumer 或 ref.watch/select 通知 View 自动重绘
```

#### 为什么 Data 层（`da_pkg_common`）拆 4 个目录？为什么 `domain/usecases/` 放在 3 个应用各自内部？

- **`da_pkg_common/lib/src/` 的 4 个目录各司其职**：
  1. `model/`（数据模型）：用 Freezed 3 定义不可变数据类（字段与后端 `ja_lib_common` 返回 JSON 精确对应），只描述数据结构，不含网络请求或业务流程；
  2. `client/`（远程请求层）：`FlspApiClient` 封装 Dio，负责向本机或云端单体后端发 HTTP 请求、设超时、解包 `ApiResponse` JSON 并把网络报错翻译成中文 `ApiException`；
  3. `local/`（本地数据源）：`DemoResumeData` 存放离线演示常量数据，与远程 `client/` 形成清晰的“远程 `client/` ↔ 本地 `local/`”对照；
  4. `repository/`（数据仓储层）：站在 `client/` 和 `local/` 之上统一调度——先并发请求远程后端，网络不可达时自动无缝切换本地演示数据并携带离线提示语，让上层业务用例和界面层彻底告别满屏 `try/catch`。
- **为什么 5 个 `domain/usecases/` 放在 3 个前端应用各自内部，不塞进 `da_pkg_common`？**
  `da_pkg_common` 是零应用耦合的纯 Dart 数据共享包；如果把具体 App 的依赖注入注解（`@injectable` 或 `@Riverpod`）塞进底层数据共享包，会污染所有消费方。三套应用各自保留 100% 对称的 5 个业务用例，仅切换依赖注入写法，正好形成最直观的对照学习教材。

#### 前端标准分层目录全清单

| 所属大层 | 具体目录位置 | 职责说明 | 本项目分布 |
| :--- | :--- | :--- | :--- |
| **UI 层 · 入口与装配** | `fl_app_client_*/lib/main.dart`<br>`di/`（Bloc/Cubit）或 `providers/`（Riverpod） | 应用启动入口、开启无 `#` 路径路由（`usePathUrlStrategy()`）与依赖注入装配：Bloc 与 Cubit 用 `get_it` + `injectable` 注册单例和工厂；Riverpod 直接用 `@Riverpod` 完成原生 DI。 | 全部 3 个前端客户端 |
| **UI 层 · 路由层** | `fl_app_client_*/lib/router/` | `go_router` 路由表与 `ShellRoute` 持久化外壳：在 `/` 与 `/projects/:slug` 间切换时只替换右侧 72% 面板内容，左侧 28% 3D 舞台原地保活。 | 全部 3 个前端客户端 |
| **UI 层 · 状态管理 VM** | `fl_app_client_*/lib/features/{resume,visitor,twin}/{bloc,cubit,provider}/` | 按业务域划分的页面状态机，持有 Freezed 不可变 State，接收视图事件/方法调用并委托 Domain 用例更新状态。 | 全部 3 个前端客户端 |
| **UI 层 · 薄连接页** | `fl_app_client_*/lib/pages/` | 把各客户端自身的状态订阅组件（`BlocBuilder`/`BlocConsumer`/`BlocSelector` 或 `ConsumerWidget`）接到共享纯展示壳子 `PortfolioShellView`。 | 全部 3 个前端客户端 |
| **UI 层 · 共享纯展示组件** | `fl_pkg_widget/lib/src/{theme,animation,layout,navbar,components,stage,views,testing}/` | 零状态管理依赖的共享界面层：黑·青·橙主题、显式/隐式动效、容器级响应式布局、悬浮胶囊顶栏、单轴 3D 滚轮控制器与舞台、6 个业务纯展示视图、以及跨端测试键 `FlspTestKeys`。 | `fl_pkg_widget` |
| **Domain 层 · 业务用例** | `fl_app_client_*/lib/domain/usecases/` | 5 个完全对称的纯 Dart 业务用例：简历加载排序、技能分类筛选统计、访客表单校验提交、项目乐观点赞回滚、AI 数字分身对话编排。 | 全部 3 个前端客户端 |
| **Data 层 · 纯 Dart 数据底座** | `da_pkg_common/lib/src/{model,client,local,repository}/` | 零 Flutter 依赖的共享数据层：Freezed 不可变 DTO、Dio 统一单体请求客户端、本地离线 3D 演示数据、以及优先连网/断网降级的数据仓储。 | `da_pkg_common` |
| **自动化测试与 E2E** | `*/test/`、`fl_app_client_*/integration_test/`、`fl_app_client_*/test_driver/` | 单元测试、Widget 交互测试、Bloc/Cubit/Riverpod 状态机测试，以及基于官方 `integration_test` 驱动真实 Chrome 的端到端测试。 | 全部 5 个前端包 |

### 3.3 Python 3D 资产工厂与双足强化学习分层

Python 工作区（[`pyproject.toml`](../pyproject.toml)）与 Java/Flutter 一样采用清晰的三包分层，并通过可选依赖分组（`[blender]`、`[train]`、`[colab]`、`--group ci`）解决「本机 macOS Metal GPU ∥ Google Colab Linux GPU ∥ GitHub Actions 轻量 CI」的依赖隔离：

```text
py_lib_common（纯 Python 底座：15-DoF MicroDuck 规格 + 3D 四元数数学 + 跨环境路径自动探测 + SHA-256 清单）
  ├──▶ py_model_blend（本机 macOS Metal GPU，基于 Blender bpy）
  │      ├── core/      ：通用 Cycles Metal 渲染与几何辅助底座
  │      ├── avatar/    ：个人 3D 肖像精修 + 黑·青·橙光棚 + 96 帧 .webp 渲染 → 供给 Flutter FrameSequenceAvatarStage
  │      └── microduck/ ：15-DoF 外部网格加工 + 凸包碰撞体 + 原生 MuJoCo MJCF（duck.xml / scene.xml）导出
  └──▶ py_algo_duckrl（本机 CPU 体检 + Google Colab GPU 并行训练）
         ├── sim/       ：MuJoCo 物理体检（check-model）、非对称 Actor-Critic VecEnv、50Hz 步态与表情奖励、回放
         └── training/  ：rsl_rl PPO 训练、ONNX / 脱敏假模型 / ESP32 weights.bin 三合一导出、Colab CLI 一键上云
```

#### Python 标准分层目录全清单

| 所属子项目 | 目录位置 | 职责说明 | 对应依赖分组与运行环境 |
| :--- | :--- | :--- | :--- |
| **`py_lib_common`** | `src/py_lib_common/` | 15-DoF MicroDuck 机器人唯一规格定义（`microduck_spec.py`）、`(w,x,y,z)` 四元数与重力投影（`math3d.py`）、跨环境目录自动探测（`paths.py`）、SHA-256 资产校验清单（`manifest.py`）与结构化日志（`logging_utils.py`）。 | 基础核心依赖（全环境通用） |
| **`py_model_blend`** | `src/py_model_blend/{core,avatar,microduck}/` + `cli.py` | 封装 Blender `bpy` 场景重置与 Cycles Metal GPU 渲染配置（`core/`）、个人 3D 胸像清理/布光/96 帧 `.webp` 渲染流水线（`avatar/`）、MicroDuck 网格加工与原生 MuJoCo MJCF 导出（`microduck/`），统一通过 `py-model-blend` CLI 调用。 | `--extra blender`（本机 Apple Silicon macOS） |
| **`py_algo_duckrl`** | `src/py_algo_duckrl/{sim,training}/` + `cli.py` + `assets/microduck/` | 封装 MuJoCo 物理模型体检与轨迹回放、非对称 Actor-Critic `VecEnv` 与 9 项步态/表情奖励（`sim/`），以及 `rsl_rl` PPO 训练循环、ONNX / 脱敏假模型 / ESP32 `weights.bin` 三合一导出与 Google Colab GPU 一键打包提交（`training/`）。 | `--group ci`（CPU 体检） / `--extra train`（PPO 训练与导出） / Colab CLI |

---

## 四、控制变量对照地图与工程治理速查

### 4.1 同业务多技术路线对照学习表

建议在 IDE 里**左右分屏**打开下面任意一组对照模块——同一组模块的业务功能和对外契约 100% 一致，你看到的差异全部来自技术选型本身：

| 对照维度 | 路线 A（真实生产写法） | 路线 B / C（真实生产写法） |
| :--- | :--- | :--- |
| **模块化单体总装与双云部署** | **`sp_app_flsp_mybatis`**（[`FlspMybatisApplication.java`](../sp_app_flsp_mybatis/src/main/java/me/eneisyou/sp_app_flsp_mybatis/FlspMybatisApplication.java)）：装配 `resume_mybatis + visitor_mybatis + twin_vt + admin_vendor` → 镜像 `sp-app-flsp-mybatis` → **GCP Cloud Run** | **`sp_app_flsp_jpa`**（[`FlspJpaApplication.java`](../sp_app_flsp_jpa/src/main/java/me/eneisyou/sp_app_flsp_jpa/FlspJpaApplication.java)）：装配 `resume_jpa + visitor_jpa + twin_r4j + admin_vanilla` → 镜像 `sp-app-flsp-jpa` → **阿里云 FC 3.0** |
| **简历域持久层** | **`sp_svc_resume_mybatis`**：纯 MyBatis 4.0.1 + 手写 `WHERE version = #{version}` 乐观锁 + `<script>` 动态 SQL（[`ResumeMybatisService.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/service/ResumeMybatisService.java)） | **`sp_svc_resume_jpa`**：纯 Spring Data JPA + Hibernate `@Version` 自动乐观锁 + JPQL 聚合统计（[`ResumeJpaService.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java)） |
| **访客域持久层 + 事务全景** | **`sp_svc_visitor_mybatis`**：纯 MyBatis + 虚拟线程 + `ScopedValue` + `@Transactional` 全景 + 原子 SQL 点赞（[`VisitorService.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/service/VisitorService.java)） | **`sp_svc_visitor_jpa`**：纯 JPA + 虚拟线程 + `ScopedValue` + 等价事务全景 + `@Modifying` 原子点赞（[`VisitorService.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/service/VisitorService.java)） |
| **并发模型与容错方案** | **`sp_svc_twin_vt`**：**Java 25 虚拟线程 + `ScopedValue`** + **Spring 7 `@Retryable`/`@ConcurrencyLimit`** + Resilience4j `@CircuitBreaker`（[`TwinResilienceConfig.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/config/TwinResilienceConfig.java)） | **`sp_svc_twin_r4j`**：平台线程池 + **Resilience4j 完整四件套**（`@CircuitBreaker`/`@Retry`/`@RateLimiter`/`@Bulkhead`）（[`TwinKnowledgeService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinKnowledgeService.java)） |
| **Redis 两种主流生产用法** | **声明式 Spring Cache**：[`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java)（`@Cacheable`/`@CacheEvict` 缓存整包简历） | **命令式 `StringRedisTemplate`**：[`TwinSessionManager.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/manager/TwinSessionManager.java)（规范键 `twin:session:<id>` + Jackson 3 可读 JSON + 30 分钟滑动过期）；另有 Spring Session 共享管理台登录态 |
| **Thymeleaf SSR 后台前端** | **`sp_svc_admin_vendor`**：Tailwind v4 独立 CLI + 本地 `static/js/vendor/{htmx,alpine}.min.js`（零 WebJars，见 [`common/head.html`](../sp_svc_admin_vendor/src/main/resources/templates/common/head.html)） | **`sp_svc_admin_vanilla`**：完全对称的模板碎片 + 纯原生模块化 CSS + 原生 ES JS（`fetch` + CSRF Header + `<dialog>`，见 [`common/head.html`](../sp_svc_admin_vanilla/src/main/resources/templates/common/head.html)） |
| **Flutter 状态管理、DI 与 Domain 层** | **`fl_app_client_riverpod`**：5 个纯 Dart UseCase + **`@Riverpod` 代码生成原生 DI + `AsyncNotifier`/`family`**（[`data_providers.dart`](../fl_app_client_riverpod/lib/providers/data_providers.dart)） | **`fl_app_client_bloc`**（事件驱动 + `get_it`/`injectable`，[`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart)）<br>**`fl_app_client_cubit`**（方法驱动 + `get_it`/`injectable`，[`portfolio_shell_page.dart`](../fl_app_client_cubit/lib/pages/portfolio_shell_page.dart)） |
| **Java 25 新语法 vs Lombok** | **Java 25 原生替代**：`record` 替代 `@Value`、`final var`/`var` 替代 `val`、`try-with-resources` 替代 `@Cleanup`（[`ResumeContracts.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java)） | **Lombok 依然好用的主力**：`@RequiredArgsConstructor`、`@Slf4j`、JPA 专用 `@Getter`/`@Setter`/`@EqualsAndHashCode(onlyExplicitlyIncluded = true)`/`@ToString(exclude = ...)`（[`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java)） |
| **容器镜像构建 & Flutter 动画** | **Buildpacks 默认方案**：[`me.eneisyou.sit-build.gradle.kts`](../gradle/build-logic/src/main/kotlin/me.eneisyou.sit-build.gradle.kts)（默认精简 JVM 25，`-PnativeImage=true` 可切原生）+ [`sit.yaml`](../.github/workflows/sit.yaml) ｜ 隐式动画 [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) | **备选多阶段 Dockerfile**：[`docker/Dockerfile.jvm`](../docker/Dockerfile.jvm) & [`docker/Dockerfile.native`](../docker/Dockerfile.native) ｜ 显式动画 [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) & [`narrative_scroll_controller.dart`](../fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart) |

### 4.2 工程治理、双云事件、Terraform IaC 与三流水线 CICD 速查

> **DRY 文档原则**：本节用大白话讲清全局机制和协作边界，每个配置项的逐行原理解释都在对应源码和脚本里，点链接就能直接看。

| 工程专题 | 核心设计机制（大白话速览） | 源码 / 配置注释直达 |
| :--- | :--- | :--- |
| **Gradle 9 约定插件工程**<br>（`gradle/build-logic/` 5 张卡） | 把原本 400 多行臃肿的根构建脚本拆成 5 张标准功能卡（`put-tool` / `put-lint` / `sit-test` / `sit-build` / `uat-tool`），版本目录统一读 [`gradle/libs.versions.toml`](../gradle/libs.versions.toml)；根目录 [`gradle.properties`](../gradle.properties) 只留纯 Gradle 9 引擎调优参数。 | 插件清单：[`gradle/build-logic/build.gradle.kts`](../gradle/build-logic/build.gradle.kts)<br>5 张卡：[`put-tool`](../gradle/build-logic/src/main/kotlin/me.eneisyou.put-tool.gradle.kts) · [`put-lint`](../gradle/build-logic/src/main/kotlin/me.eneisyou.put-lint.gradle.kts) · [`sit-test`](../gradle/build-logic/src/main/kotlin/me.eneisyou.sit-test.gradle.kts) · [`sit-build`](../gradle/build-logic/src/main/kotlin/me.eneisyou.sit-build.gradle.kts) · [`uat-tool`](../gradle/build-logic/src/main/kotlin/me.eneisyou.uat-tool.gradle.kts) |
| **双云 Serverless 异步事件**<br>（六边形端口 + CloudEvents 1.0） | 进程内同步调用全走 Java 接口直调；仅访客邀约慢异步事件（`me.eneisyou.visitor.invite.created`）保留云事件总线。同一份镜像零改代码，靠环境变量 `MESSAGING_PROVIDER` 在 `local` / `gcp-pubsub` / `aliyun-eventbridge` 间切换，入站走 `/internal/events/visitor-invite`（`EventPushGuard` 令牌验真 + `eventId` 幂等防重）。 | 端口：[`DomainEventPublisher.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/event/DomainEventPublisher.java)<br>装配：[`CloudMessagingAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/CloudMessagingAutoConfiguration.java)<br>适配器：[`LocalDomainEventPublisher.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/messaging/LocalDomainEventPublisher.java) / [`GcpPubSubRestEventPublisher.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/messaging/GcpPubSubRestEventPublisher.java) / [`AliyunEventBridgeHttpEventPublisher.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/messaging/AliyunEventBridgeHttpEventPublisher.java)<br>入站解码：[`CloudEventPushDecoder.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/messaging/CloudEventPushDecoder.java) |
| **双分支 × 三对称流水线**<br>（`dev → PR main`，`dev` 长期复用） | • **`put.yaml`**（`dev` push/PR）：**0 Docker 容器**极速纯 PUT（20 模块静态检查 + 单测 + 覆盖率 + 双单体 AOT + 前端预编译 + Terraform 语法）→ 盖 **`PUT Gate`**；<br>• **`sit.yaml`**（`dev → main` PR）：**完整 SIT**（ITa + ITb + 双并行真容器 E2E：`mybatis` 配 `vendor`/`bloc`/`riverpod`，`jpa` 配 `vanilla`/`cubit`/`riverpod`）→ 全绿后**仅推 2 个单体镜像**（`:tree-<12>` & `:sha-<7>`，绝不推测试辅助镜像、绝不动 `:latest`）至 GHCR → 盖 **`SIT Gate`**；<br>• **`uat.yaml`**（PR Merge 合入 `main`，**零构建**）：原子预检 `:tree-<12>`（缺则立刻报错退出）→ 补挂 `:sha-<main7>` → 双云 1:1 部署 + UAT-0 探活 → 失败自动秒切旧版/占位镜像并**仅在正常发版失败时清理双云与 GHCR 坏镜像**（`workflow_dispatch` 手动回滚/前进绝不删任何已上传镜像）→ 全绿后推进 `:latest` 并盖 **`UAT Gate`**；版本 Release 由站主在 GitHub 网页纯手工发布。 | PUT 门禁：[`.github/workflows/put.yaml`](../.github/workflows/put.yaml)<br>SIT 集成与推镜像：[`.github/workflows/sit.yaml`](../.github/workflows/sit.yaml)<br>UAT 晋升发布与自动回退：[`.github/workflows/uat.yaml`](../.github/workflows/uat.yaml) |
| **双云 Terraform IaC 编排**<br>（GCP Cloud Run ↔ 阿里云 FC 3.0） | `infra/gcp/` 与 `infra/aliyun/` 独立 State 互不阻塞，声明式创建 GAR/ACR、单容器 `sp-app-flsp-mybatis` / `sp-app-flsp-jpa`、托管 PostgreSQL/Redis 开关、Pub/Sub / EventBridge、GCS/OSS + CDN 与 OIDC/IAM（含 GCP 仓库级 `repoAdmin` 支持正常发版失败清理坏镜像）；靠 `lifecycle { ignore_changes }` 与 `uat.yaml` 零冲突协作，`outputs.tf` 一键输出 GitHub Variables 清单。 | 谷歌云：[`infra/gcp/services.tf`](../infra/gcp/services.tf) / [`network_and_data.tf`](../infra/gcp/network_and_data.tf) / [`messaging.tf`](../infra/gcp/messaging.tf) / [`frontend_cdn.tf`](../infra/gcp/frontend_cdn.tf) / [`outputs.tf`](../infra/gcp/outputs.tf)<br>阿里云：[`infra/aliyun/services.tf`](../infra/aliyun/services.tf) / [`network_and_data.tf`](../infra/aliyun/network_and_data.tf) / [`messaging.tf`](../infra/aliyun/messaging.tf) / [`frontend_cdn.tf`](../infra/aliyun/frontend_cdn.tf) / [`outputs.tf`](../infra/aliyun/outputs.tf) |
| **Flutter Web 双云源站与 3 档 CDN 缓存**<br>（GCS/OSS 源站 ↔ Cloud/Aliyun CDN） | 静态构建产物由 `uat.yaml` 按三档 `Cache-Control`（通用资源 `max-age=60, s-maxage=31536000`、`canvaskit`/`icons` 30 天缓存、入口 `index.html`/`flutter_bootstrap.js`/`version.json` 禁用缓存）、显式 `application/wasm` MIME 与零中断顺序同步到 GCS / OSS（阿里云使用 `ossutil v2` 环境变量鉴权），再刷新双云 CDN；`usePathUrlStrategy()` 所需的 SPA 404 回退到 `index.html` 已由双云 Terraform 配好。 | 同步脚本：[`.github/workflows/uat.yaml`](../.github/workflows/uat.yaml)（`deploy-frontend-gcp` / `deploy-frontend-aliyun`）<br>源站与 SPA 回退 IaC：[`infra/gcp/frontend_cdn.tf`](../infra/gcp/frontend_cdn.tf) / [`infra/aliyun/frontend_cdn.tf`](../infra/aliyun/frontend_cdn.tf) |
| **后端与前端测试金字塔**<br>（UT ↔ ITa/ITb ↔ 真容器 E2E） | • **后端**：`src/test` 零 Docker 秒级单测；`src/integrationTest`（Testcontainers 真 PG 17 / Redis 7 + 零 Node.js Playwright Chromium）分单域 ITa 与双单体全栈 ITb；`docker-compose.yaml`（`flsp-net` + `docker/postgres/init-schemas.sql`）仅用于 SIT 真容器 E2E 与按需本地预览，生产绝不自建数据库容器。<br>• **前端**：`FlspTestKeys`（`ValueKey<String>`）与页面文案解耦；`put.yaml` 校验格式化、`build_runner` 防漂移、`dart analyze`、单元测试与 Web 预编译；`sit.yaml` 跑官方 `integration_test` 真 Chrome 在线 E2E（严格断言禁止离线假绿）。 | 后端双单体全栈 ITb：[`MybatisMonolithFullStackIT.java`](../sp_app_flsp_mybatis/src/integrationTest/java/me/eneisyou/sp_app_flsp_mybatis/MybatisMonolithFullStackIT.java) / [`JpaMonolithFullStackIT.java`](../sp_app_flsp_jpa/src/integrationTest/java/me/eneisyou/sp_app_flsp_jpa/JpaMonolithFullStackIT.java)<br>Playwright IT：[`AdminVendorPlaywrightIT.java`](../sp_svc_admin_vendor/src/integrationTest/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorPlaywrightIT.java) / [`AdminVanillaPlaywrightIT.java`](../sp_svc_admin_vanilla/src/integrationTest/java/me/eneisyou/sp_svc_admin_vanilla/AdminVanillaPlaywrightIT.java)<br>本地与 SIT 容器编排：[`docker-compose.yaml`](../docker-compose.yaml) / [`init-schemas.sql`](../docker/postgres/init-schemas.sql)<br>前端测试键与 E2E：[`flsp_test_keys.dart`](../fl_pkg_widget/lib/src/testing/flsp_test_keys.dart) / [`app_e2e_test.dart`](../fl_app_client_riverpod/integration_test/app_e2e_test.dart) |

---

## 五、从零贯通全栈的源码阅读路线图

如果你是第一次打开本仓库，推荐按下面 **7 站顺序** 阅读，每一站都和上一站环环相扣：

1. **第 1 站 · 工程总控、约定插件、双云基建与公共底座**：[`gradle/libs.versions.toml`](../gradle/libs.versions.toml) → [`settings.gradle.kts`](../settings.gradle.kts) → [`gradle/build-logic/build.gradle.kts`](../gradle/build-logic/build.gradle.kts) → [`FlspMybatisApplication.java`](../sp_app_flsp_mybatis/src/main/java/me/eneisyou/sp_app_flsp_mybatis/FlspMybatisApplication.java) & [`FlspJpaApplication.java`](../sp_app_flsp_jpa/src/main/java/me/eneisyou/sp_app_flsp_jpa/FlspJpaApplication.java) → [`ResumeModuleApi.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/api/ResumeModuleApi.java) & [`VisitorModuleApi.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/api/VisitorModuleApi.java) → [`MonolithApiSecurityAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java) → [`CloudMessagingAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/CloudMessagingAutoConfiguration.java) → [`.github/workflows/put.yaml`](../.github/workflows/put.yaml) / [`sit.yaml`](../.github/workflows/sit.yaml) / [`uat.yaml`](../.github/workflows/uat.yaml)
2. **第 2 站 · 持久层 1:1 对比（简历双域库）**：左右分屏打开 [`sp_svc_resume_mybatis/.../ProjectMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/ProjectMapper.java) & [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) 对比 [`sp_svc_resume_jpa/.../ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) & [`SkillRepository.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/repository/SkillRepository.java)
3. **第 3 站 · 虚拟线程、事务全景与双云 CloudEvents（访客双域库）**：[`VisitorTraceContext.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/context/VisitorTraceContext.java) → [`VisitorAuditManager.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/manager/VisitorAuditManager.java)（独立 `REQUIRES_NEW` 事务）→ [`VisitorService.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/service/VisitorService.java) → [`VisitorEventPublisher.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/event/VisitorEventPublisher.java)（`AFTER_COMMIT` 防假消息）→ [`VisitorEventPushController.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/event/VisitorEventPushController.java)（HTTP Push 幂等消费）→ 对比 [`sp_svc_visitor_jpa/.../ProjectStatsRepository.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/repository/ProjectStatsRepository.java)
4. **第 4 站 · 容错切面顺序与 `StringRedisTemplate`（AI 分身双域库）**：左右分屏对比 [`sp_svc_twin_vt/.../TwinResilienceConfig.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/config/TwinResilienceConfig.java) & [`TwinSessionManager.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/manager/TwinSessionManager.java) vs [`sp_svc_twin_r4j/.../TwinChatService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinChatService.java) & [`TwinKnowledgeService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinKnowledgeService.java)
5. **第 5 站 · Thymeleaf SSR 双路线与 Playwright 浏览器验收（管理后台双域库）**：对比 [`sp_svc_admin_vendor/build.gradle.kts`](../sp_svc_admin_vendor/build.gradle.kts) + [`visitors/visitor-row.html`](../sp_svc_admin_vendor/src/main/resources/templates/visitors/visitor-row.html) + [`AdminVendorPlaywrightIT.java`](../sp_svc_admin_vendor/src/integrationTest/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorPlaywrightIT.java) vs [`sp_svc_admin_vanilla/.../visitor-actions.js`](../sp_svc_admin_vanilla/src/main/resources/static/js/visitor-actions.js) + [`AdminVanillaPlaywrightIT.java`](../sp_svc_admin_vanilla/src/integrationTest/java/me/eneisyou/sp_svc_admin_vanilla/AdminVanillaPlaywrightIT.java)
6. **第 6 站 · 前端 Data 层、Domain 5 用例、共享 3D 舞台与三方状态对照**：[`demo_resume_data.dart`](../da_pkg_common/lib/src/local/demo_resume_data.dart) → [`resume_repository.dart`](../da_pkg_common/lib/src/repository/resume_repository.dart) → [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) → 并排打开三套前端的 [`load_resume_overview_use_case.dart`](../fl_app_client_riverpod/lib/domain/usecases/load_resume_overview_use_case.dart)、[`resume_providers.dart`](../fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart)、[`resume_bloc.dart`](../fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart)、[`resume_cubit.dart`](../fl_app_client_cubit/lib/features/resume/cubit/resume_cubit.dart) 与 [`app_e2e_test.dart`](../fl_app_client_riverpod/integration_test/app_e2e_test.dart)
7. **第 7 站 · Python 3D 资产工厂与双足强化学习工坊**：[`pyproject.toml`](../pyproject.toml) → [`paths.py`](../py_lib_common/src/py_lib_common/paths.py) & [`microduck_spec.py`](../py_lib_common/src/py_lib_common/microduck_spec.py) → [`avatar/pipeline.py`](../py_model_blend/src/py_model_blend/avatar/pipeline.py) & [`microduck/mjcf.py`](../py_model_blend/src/py_model_blend/microduck/mjcf.py) → [`sim/vec_env.py`](../py_algo_duckrl/src/py_algo_duckrl/sim/vec_env.py) & [`training/export.py`](../py_algo_duckrl/src/py_algo_duckrl/training/export.py)

---

## 六、全仓注解与 Widget 速查索引

> 本章按全仓实际源码精确扫描核对，按出现频次从高到低排列，**每一个注解和 Widget 都可直接点进真实源码阅读详细大白话说明**。

### 6.1 Java 25 与 Spring Boot 4 全量注解索引（共 119 个不重复注解）

| 注解 | 频次 | 核心作用（大白话速览） | 源码直达 |
| :--- | :---: | :--- | :--- |
| `@Test` | 118 | JUnit 5 标记一个可以独立运行的自动化测试方法 | [`ApiResponseTest.java`](../ja_lib_common/src/test/java/me/eneisyou/ja_lib_common/ApiResponseTest.java) |
| `@DisplayName` | 118 | 给测试用例起一句通俗的中文标题，报告里一眼看懂测了什么 | [`ApiResponseTest.java`](../ja_lib_common/src/test/java/me/eneisyou/ja_lib_common/ApiResponseTest.java) |
| `@Size` | 82 | 检查字符串长度或集合元素个数落在允许的最小和最大范围内 | [`ProfileForm.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/dto/ProfileForm.java) |
| `@Transactional` | 57 | 为方法划定数据库事务范围（支持 `readOnly`、`rollbackFor` 与 `REQUIRES_NEW` 独立子事务） | [`VisitorService.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/service/VisitorService.java) |
| `@Column` | 53 | 指定 JPA 实体字段对应数据库里的哪一列、是否允许为空及最大长度 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@Autowired` | 50 | 让 Spring 从容器里按类型注入所需对象（业务代码首选构造器注入，本注解主要用于测试类与多构造器指定主入口） | [`TwinSessionManager.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/manager/TwinSessionManager.java) |
| `@Operation` | 48 | OpenAPI / Swagger 写明单个接口的用途摘要，供双总装启动后自动生成在线调试文档 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@NotBlank` | 38 | 检查字符串不能为 `null`、空串或纯空格 | [`UpsertProfileRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertProfileRequest.java) |
| `@AuditLog` | 38 | 本项目自定义审计注解，由 `sp_lib_config` 切面自动记录业务耗时与成功/失败状态 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@GetMapping` | 34 | 处理指定路径的 HTTP GET 只读查询请求 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@PathVariable` | 32 | 把网址路径里的动态占位符（如 `{slug}`、`{id}`）取出来传给方法参数 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@PostMapping` | 30 | 处理指定路径的 HTTP POST 新增或表单提交请求 | [`VisitorController.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/controller/VisitorController.java) |
| `@Override` | 30 | 让编译器核对当前方法准确实现了父接口（如 `ResumeModuleApi`）或覆写了父类方法 | [`ResumeJpaService.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java) |
| `@Param` | 29 | 给 SQL 里的命名参数起名字（注意区分 MyBatis 与 Spring Data JPA 两个不同导包） | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) / [`ProjectRepository.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/repository/ProjectRepository.java) |
| `@JsonProperty` | 29 | 指定 Jackson 读写 JSON 的精确键名（把 Java 驼峰名对齐前端蛇形键名） | [`ResumeContracts.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java) |
| `@RequiredArgsConstructor` | 26 | Lombok 为所有 `final` 字段生成构造器，配合 Spring 实现推荐的不可变构造器注入 | [`ResumeJpaService.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java) |
| `@SpringBootTest` | 24 | 在测试中启动完整 Spring Boot 容器，验证真实代理切面、事务与模块化单体装配 | [`MybatisMonolithWiringTest.java`](../sp_app_flsp_mybatis/src/test/java/me/eneisyou/sp_app_flsp_mybatis/MybatisMonolithWiringTest.java) |
| `@Select` | 24 | MyBatis 在 Mapper 接口方法上直接写查询 SQL（支持 `<script>` 动态条件拼接） | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@Slf4j` | 23 | Lombok 编译期自动生成 SLF4J 日志字段 `log`，省去手写 `LoggerFactory.getLogger(...)` | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@Valid` | 18 | 参数进入方法前自动触发全部校验注解，不通过则拦截返回 400 或写入 `BindingResult` | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@RequestBody` | 16 | 用 Jackson 3 把 HTTP 请求体里的 JSON 自动反序列化成 Java 对象 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@MockitoBean` | 16 | Spring Boot 4 官方测试替换容器 Bean 的 Mock 注解（取代旧版 `@MockBean`） | [`AdminVendorSecurityTest.java`](../sp_svc_admin_vendor/src/test/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorSecurityTest.java) |
| `@Bean` | 16 | 在配置类里把方法返回的对象注册进 Spring 容器供其他类注入使用 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@WithMockUser` | 15 | 在安全测试中直接模拟已登录账号与角色，不必每次先走表单登录 | [`AdminVendorSecurityTest.java`](../sp_svc_admin_vendor/src/test/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorSecurityTest.java) |
| `@RequestMapping` | 14 | 给整个 Controller 类统一加上 URL 路径前缀 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@Getter` | 13 | Lombok 自动生成全部字段的读取方法（JPA 实体和枚举类的安全首选） | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@BeforeEach` | 12 | JUnit 5 在每条测试方法开跑前执行前置准备或状态清理 | [`AdminVendorSecurityTest.java`](../sp_svc_admin_vendor/src/test/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorSecurityTest.java) |
| `@ActiveProfiles` | 11 | 让测试类强制启用 `test` 配置（如切换到 H2 内存数据库，不碰真实库） | [`VisitorServiceTest.java`](../sp_svc_visitor_jpa/src/test/java/me/eneisyou/sp_svc_visitor_jpa/VisitorServiceTest.java) |
| `@Setter` | 11 | Lombok 为可变字段生成修改方法（用于 JPA 实体和 Thymeleaf 表单对象） | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@SpringBootApplication` | 10 | 标记模块化单体启动入口类（`FlspMybatisApplication`、`FlspJpaApplication`）及各业务库独立测试启动类 | [`FlspMybatisApplication.java`](../sp_app_flsp_mybatis/src/main/java/me/eneisyou/sp_app_flsp_mybatis/FlspMybatisApplication.java) |
| `@Container` | 10 | 声明需要由 Testcontainers 自动启停的真实 PostgreSQL 17 或 Redis 7 容器 | [`MybatisMonolithFullStackIT.java`](../sp_app_flsp_mybatis/src/integrationTest/java/me/eneisyou/sp_app_flsp_mybatis/MybatisMonolithFullStackIT.java) |
| `@Configuration` | 10 | 声明一个 Spring Java 配置类，集中定义内部 `@Bean` 与开关 | [`AdminSecurityConfig.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminSecurityConfig.java) |
| `@Component` | 10 | 把辅助组件（缓存管理、事件发布器、AI 工具）注册为 Spring Bean | [`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java) |
| `@Service` | 10 | 标记核心业务服务层组件并交给 Spring 容器管理与代理增强 | [`ResumeJpaService.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java) |
| `@ToolParam` | 10 | Spring AI 2.0 为大模型工具参数补充中文含义，自动生成函数调用 JSON Schema | [`TwinResumeAiTools.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/ai/TwinResumeAiTools.java) |
| `@Retryable` | 9 | Spring Framework 7 原生免第三方依赖自动重试（指数退避加抖动，只用于幂等读操作） | [`AdminGatewayService.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/service/AdminGatewayService.java) |
| `@ConditionalOnMissingBean` | 9 | 只有应用自己没提供同类 Bean 时，公共自动配置库才注册默认兜底实现 | [`AuditAopAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/AuditAopAutoConfiguration.java) |
| `@Testcontainers` | 8 | JUnit 5 在 `src/integrationTest/java` 中强制拉起并清理真实 Docker 容器（确保 CI 永不静默假绿） | [`ResumeJpaSystemIntegrationTest.java`](../sp_svc_resume_jpa/src/integrationTest/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaSystemIntegrationTest.java) |
| `@ToString` | 8 | Lombok 生成日志输出方法，可用 `exclude` 屏蔽手机号、邮箱等隐私字段 | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@RestController` | 8 | 组合了 `@Controller` 与 `@ResponseBody`，返回值直接序列化为 JSON 写回响应体 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@RequestParam` | 8 | 读取网址问号后面的查询参数（例如 `?category=Backend`） | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@Data` | 8 | Lombok 一键生成 Getter/Setter/equals/hashCode/toString（仅用于纯 POJO、MyBatis 实体或表单，严禁贴在 JPA `@Entity` 上） | [`SkillEntity.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/entity/SkillEntity.java) |
| `@Builder` | 8 | Lombok 生成链式建造者 API，避免多字段构造器传错参数顺序 | [`PageQuery.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/PageQuery.java) |
| `@NoArgsConstructor` | 8 | Lombok 生成无参构造器，供框架通过反射实例化后逐个填值 | [`SkillEntity.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/entity/SkillEntity.java) |
| `@AllArgsConstructor` | 8 | Lombok 生成全参构造器，常与 `@Builder` 和 `@NoArgsConstructor` 配合使用 | [`SkillEntity.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/entity/SkillEntity.java) |
| `@Value` | 8 | 从 `application.yaml` 或环境变量读取配置值并填进参数或字段（支持冒号写默认值） | [`VisitorService.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/service/VisitorService.java) |
| `@Controller` | 8 | 声明服务端网页控制器，返回逻辑模板名交给 Thymeleaf 渲染 HTML | [`VisitorAdminController.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/controller/VisitorAdminController.java) |
| `@EqualsAndHashCode` | 7 | 搭配 `onlyExplicitlyIncluded = true` 让 JPA 实体只按主键判断相等 | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@Entity` | 7 | 标记该类是交给 Hibernate 管理的 JPA 数据库表实体 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@Table` | 7 | 明确指定 JPA 实体对应的物理表名与所属 Schema（如 `schema = "resume"`） | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@Id` | 7 | 声明 JPA 实体对应的数据库主键列 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@GeneratedValue` | 7 | 声明主键由数据库自增列（`IDENTITY`）自动分配 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@EqualsAndHashCode.Include` | 7 | 把主键 `id` 单独加入 `equals`/`hashCode` 比较白名单 | [`VisitorMessageEntity.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) |
| `@Mapper` | 7 | 告诉 MyBatis 扫描该接口并在启动时自动生成执行 SQL 的代理实现 | [`ProjectMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/ProjectMapper.java) |
| `@Insert` | 7 | MyBatis 在接口方法上直接声明插入数据的 `INSERT` 语句 | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@Options` | 7 | 让 MyBatis 插入完成后把数据库生成的自增主键自动填回实体 `id` 字段 | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@Builder.Default` | 7 | 让 Lombok `@Builder` 保留字段上写的默认初始值，不被重置成 `0` 或 `null` | [`PageQuery.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/PageQuery.java) |
| `@SuppressWarnings` | 7 | 在已确认类型安全的泛型解码或测试 Mock 处屏蔽编译器冗余告警 | [`CloudEventPushDecoder.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/messaging/CloudEventPushDecoder.java) |
| `@AutoConfigureMockMvc` | 6 | 自动装配 `MockMvc`，不用开真实端口就能模拟完整 HTTP 请求与安全过滤链 | [`ResumeJpaControllerTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaControllerTest.java) |
| `@ServiceConnection` | 6 | Spring Boot 4 自动把测试容器的随机端口与账号密码注入数据源，免手写测试库地址 | [`ResumeJpaSystemIntegrationTest.java`](../sp_svc_resume_jpa/src/integrationTest/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaSystemIntegrationTest.java) |
| `@Tag` | 6 | 在 Swagger UI 文档里把同一个 Controller 下的接口归入一个分组标题 | [`VisitorController.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/controller/VisitorController.java) |
| `@PutMapping` | 6 | 处理 HTTP PUT 幂等全量更新请求 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@DeleteMapping` | 6 | 处理 HTTP DELETE 删除资源请求 | [`ResumeController.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java) |
| `@Update` | 6 | MyBatis 在接口方法上直接写修改数据的 `UPDATE` 语句（含手写乐观锁与原子点赞） | [`ProjectMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/ProjectMapper.java) |
| `@JsonAlias` | 6 | 让 Jackson 反序列化时同时兼容蛇形与驼峰多个输入字段名 | [`CreateVisitorMessageRequest.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/dto/CreateVisitorMessageRequest.java) |
| `@Tool` | 6 | Spring AI 2.0 把普通 Java 方法暴露给大模型作为可自主调用的工具函数 | [`TwinResumeAiTools.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/ai/TwinResumeAiTools.java) |
| `@Query` | 5 | 在 JPA Repository 上手写 JPQL 实现复杂模糊检索、分组统计或原子更新 | [`SkillRepository.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/repository/SkillRepository.java) |
| `@EnableResilientMethods` | 5 | 开启 Spring Framework 7 原生容错注解（`@Retryable`/`@ConcurrencyLimit`）拦截支持 | [`TwinResilienceConfig.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/config/TwinResilienceConfig.java) |
| `@ConcurrencyLimit` | 5 | Spring 7 原生并发限流，配合虚拟线程防止高并发瞬间打满下游数据库连接池 | [`TwinChatService.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/service/TwinChatService.java) |
| `@ResponseBody` | 5 | 在网页 `@Controller` 里让个别方法直接输出 JSON 或空响应体（供原生 `fetch` 或 HTMX 使用） | [`VisitorAdminController.java`](../sp_svc_admin_vanilla/src/main/java/me/eneisyou/sp_svc_admin_vanilla/controller/VisitorAdminController.java) |
| `@ConditionalOnProperty` | 5 | 按配置开关条件装配实现 Bean（如 `MESSAGING_PROVIDER` 切双云、`monolith-security.enabled` 启安全链） | [`CloudMessagingAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/CloudMessagingAutoConfiguration.java) |
| `@Email` | 4 | 检查字符串必须符合合法电子邮箱格式 | [`UpsertProfileRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertProfileRequest.java) |
| `@Pattern` | 4 | 用正则表达式检查字符串格式（如项目短标识 `slug` 只允许小写字母、数字和短横线） | [`UpsertProjectRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertProjectRequest.java) |
| `@Min` | 4 | 检查数值字段不能小于指定下限 | [`UpsertSkillRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertSkillRequest.java) |
| `@Delete` | 4 | MyBatis 在接口方法上直接声明删除数据的 `DELETE` 语句 | [`SkillMapper.java`](../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/SkillMapper.java) |
| `@ModelAttribute` | 4 | 把 HTML 表单提交的一组字段自动组装进 Java 表单对象 | [`ResumeAdminController.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/controller/ResumeAdminController.java) |
| `@ExceptionHandler` | 4 | 告诉全局异常处理器专门接住哪一种异常并转成统一错误响应 | [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java) |
| `@AutoConfiguration` | 4 | Spring Boot 4 自动配置类标记（登记在 `AutoConfiguration.imports` 中自动加载） | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@Mock` | 4 | Mockito 为纯单元测试创建隔离替身对象，不启动 Spring 容器 | [`TwinR4jChatServiceTest.java`](../sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jChatServiceTest.java) |
| `@DynamicPropertySource` | 4 | 在集成测试启动前动态把 Testcontainers 随机分配的 Redis 地址等属性注入 Spring 环境 | [`TwinVtRedisIntegrationTest.java`](../sp_svc_twin_vt/src/integrationTest/java/me/eneisyou/sp_svc_twin_vt/TwinVtRedisIntegrationTest.java) |
| `@Max` | 3 | 检查数值字段不能大于指定上限 | [`UpsertSkillRequest.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertSkillRequest.java) |
| `@EnableWebSecurity` | 3 | 启用 Spring Security 7 Web 安全过滤链以生效自定义登录与 CSRF 防护规则 | [`AdminSecurityConfig.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminSecurityConfig.java) |
| `@Order` | 3 | 排定多条 Spring Security `SecurityFilterChain` 的匹配优先级（`@Order(1)` 管 API，`@Order(2)` 管管理台） | [`MonolithApiSecurityAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java) |
| `@ConditionalOnClass` | 3 | 只有 classpath 里真的引入了对应框架类（如 AspectJ / Security）时才激活自动配置 | [`AuditAopAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/AuditAopAutoConfiguration.java) |
| `@EnableConfigurationProperties` | 3 | 显式启用强类型配置属性类并注册进 Spring 容器 | [`CloudMessagingAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/CloudMessagingAutoConfiguration.java) |
| `@EnableCaching` | 2 | 启用 Spring Cache 缓存拦截（单独拆出配置类，避免干扰 `@DataJpaTest` 切片测试） | [`ResumeCacheConfig.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/config/ResumeCacheConfig.java) |
| `@Cacheable` | 2 | 执行方法前先查缓存，命中直接返回，未命中再查库并回写缓存 | [`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java) |
| `@CacheEvict` | 2 | 写库成功后自动清空旧缓存，保证后续读到最新数据 | [`ResumeCacheManager.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/manager/ResumeCacheManager.java) |
| `@EnableAsync` | 2 | 开启 Spring 异步执行支持（虚拟线程开启时自动交给虚拟线程运行） | [`VisitorResilienceConfig.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/config/VisitorResilienceConfig.java) |
| `@PatchMapping` | 2 | 处理 HTTP PATCH 局部状态修改请求（如后台审核通过访客留言） | [`VisitorController.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/controller/VisitorController.java) |
| `@Async` | 2 | 把发通知等耗时副操作放到后台线程异步执行，不拖慢主接口响应 | [`VisitorEventPublisher.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/event/VisitorEventPublisher.java) |
| `@TransactionalEventListener` | 2 | 等外层数据库事务真正提交成功（`AFTER_COMMIT`）后再执行事件回调，杜绝假消息 | [`VisitorEventPublisher.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/event/VisitorEventPublisher.java) |
| `@RequestHeader` | 2 | 从 HTTP 请求头读取校验信息（如双云事件回调校验令牌 `X-Event-Token`） | [`VisitorEventPushController.java`](../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/event/VisitorEventPushController.java) |
| `@LocalServerPort` | 2 | 在集成测试中注入 Spring Boot 随机监听的本地端口号供 Playwright 访问 | [`AdminVendorPlaywrightIT.java`](../sp_svc_admin_vendor/src/integrationTest/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorPlaywrightIT.java) |
| `@BeforeAll` | 2 | JUnit 5 在整个测试类开跑前只执行一次初始化（如启动 Playwright Chromium 浏览器） | [`AdminVendorPlaywrightIT.java`](../sp_svc_admin_vendor/src/integrationTest/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorPlaywrightIT.java) |
| `@AfterAll` | 2 | JUnit 5 在整个测试类结束后执行一次资源清理（如关闭 Chromium 进程） | [`AdminVendorPlaywrightIT.java`](../sp_svc_admin_vendor/src/integrationTest/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorPlaywrightIT.java) |
| `@EnableMethodSecurity` | 2 | 启用方法级权限检查注解能力（例如 `@PreAuthorize`） | [`AdminSecurityConfig.java`](../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminSecurityConfig.java) |
| `@Modifying` | 2 | 告诉 Spring Data JPA 这条 `@Query` 是改数据的 UPDATE/DELETE，并清理一级缓存 | [`ProjectStatsRepository.java`](../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/repository/ProjectStatsRepository.java) |
| `@ConditionalOnWebApplication` | 2 | 仅在 Servlet Web 应用下生效，防止纯命令行程序误加载 Web 组件 | [`MonolithApiSecurityAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java) |
| `@ExtendWith` | 2 | 为 JUnit 5 启用 Mockito 扩展，自动初始化测试类里的 `@Mock` 字段 | [`TwinVtChatServiceTest.java`](../sp_svc_twin_vt/src/test/java/me/eneisyou/sp_svc_twin_vt/TwinVtChatServiceTest.java) |
| `@CircuitBreaker` | 2 | Resilience4j 2.4.0 断路器：下游连续报错达阈值时自动跳闸快速失败并改走降级方法 | [`TwinKnowledgeService.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/service/TwinKnowledgeService.java) |
| `@EventListener` | 2 | 监听同进程内 Spring 应用事件（如收到 `ResumeUpdatedLocalEvent` 后刷新数字分身知识快照） | [`TwinKnowledgeService.java`](../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/service/TwinKnowledgeService.java) |
| `@AutoConfigurationPackage` | 2 | 在模块化单体启动类上把自动配置根包扩到 `me.eneisyou`，让跨模块 JPA `@Entity` 与 MyBatis `@Mapper` 被顺利扫描 | [`FlspMybatisApplication.java`](../sp_app_flsp_mybatis/src/main/java/me/eneisyou/sp_app_flsp_mybatis/FlspMybatisApplication.java) |
| `@JsonInclude` | 2 | 让 Jackson 输出 JSON 时跳过值为 `null` 的字段，缩小网络响应体积 | [`ApiResponse.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java) |
| `@JsonFormat` | 2 | 强制日期时间字段输出为标准 ISO-8601 字符串格式，防止前端解析失败 | [`ApiResponse.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java) |
| `@DataJpaTest` | 1 | Spring Boot 4.2 JPA 切片测试：只加载持久层与内存库，毫秒级验证 Repository 与 SQL | [`ResumeJpaRepositorySliceTest.java`](../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaRepositorySliceTest.java) |
| `@Version` | 1 | JPA 自动乐观锁版本号列：更新记录时自动核对版本，防止多人并发修改互相覆盖 | [`ProjectEntity.java`](../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java) |
| `@EnableWebMvc` | 1 | 在轻量级自动配置单元测试中启用 Spring MVC 基础设施（如 CORS 映射注册） | [`AutoConfigurationTest.java`](../sp_lib_config/src/test/java/me/eneisyou/sp_lib_config/AutoConfigurationTest.java) |
| `@RestControllerAdvice` | 1 | 全局拦截所有 `@RestController` 抛出的异常，统一包装成标准 JSON 错误返回 | [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java) |
| `@ConfigurationProperties` | 1 | 把配置文件指定前缀下的一整组配置项自动读进不可变 Java Record | [`SpLibConfigProperties.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/properties/SpLibConfigProperties.java) |
| `@Aspect` | 1 | 声明一个 AOP 切面类，集中封装日志审计等公共横切逻辑 | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@Around` | 1 | AOP 环绕通知：在目标方法执行前后自动包上一层计时与异常记录逻辑 | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@ImportRuntimeHints` | 1 | 提前向 GraalVM 原生编译报备需要打进二进制的模板与 YAML 资源白名单 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@RateLimiter` | 1 | Resilience4j 限流注解：控制单位时间内进入 AI 对话接口的最大次数，保护模型预算 | [`TwinChatService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinChatService.java) |
| `@Bulkhead` | 1 | Resilience4j 信号量并发舱壁：限制同时执行 AI 对话的线程数，防止慢调用拖垮整台服务 | [`TwinChatService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinChatService.java) |
| `@Retry` | 1 | Resilience4j 重试注解：下游出现短暂抖动时自动按指数退避重发请求 | [`TwinKnowledgeService.java`](../sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinKnowledgeService.java) |
| `@Target` | 1 | Java 元注解，限定自定义注解只能贴在方法等指定位置上 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@Retention` | 1 | Java 元注解，设为 `RUNTIME` 让程序运行起来后 AOP 切面依然能读到注解信息 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@Documented` | 1 | Java 元注解，让自定义注解随 Javadoc 文档一并展示出来 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |

### 6.2 Dart 与 Flutter 生态全量注解索引（共 17 个业务注解）

| 注解 | 频次 | 核心作用（大白话速览） | 源码直达 |
| :--- | :---: | :--- | :--- |
| `@override` | 225 | 让 Dart 编译器确认当前方法准确覆写了父类或接口方法，防止拼写出错 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@Default` | 69 | 给 Freezed 不可变类的可选参数指定安全默认值（如空列表、`'全部'` 或 `false`） | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@JsonKey` | 29 | 告诉代码生成器把后端蛇形 JSON 键名（如 `trace_id`、`full_name`）映射为 Dart 驼峰属性 | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@freezed` | 22 | 编译期自动生成不可变数据类、`copyWith`、按值比较的 `==` 以及 `sealed` 穷尽匹配 | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@immutable` | 18 | 来自 `package:meta`，提醒编译器和开发者该类及子类的字段都必须 `final` 不可变 | [`load_resume_overview_use_case.dart`](../fl_app_client_riverpod/lib/domain/usecases/load_resume_overview_use_case.dart) |
| `@Named` | 18 | 在 `get_it` 容器里给同类型对象（如按域区分的后端根地址 `String`）贴上名字标签，默认共同指向单体 `API_BASE_URL` | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@Riverpod` | 17 | Riverpod 代码生成配置注解，配合 `keepAlive: true` 让地址、客户端、仓储、5 个 UseCase 与核心状态常驻不销毁 | [`data_providers.dart`](../fl_app_client_riverpod/lib/providers/data_providers.dart) |
| `@injectable` | 16 | 注册为每次获取新建实例的工厂依赖，专供 Bloc、Cubit 及其 5 个业务用例使用 | [`load_resume_overview_use_case.dart`](../fl_app_client_bloc/lib/domain/usecases/load_resume_overview_use_case.dart) |
| `@lazySingleton` | 8 | 首次真正使用时才创建唯一实例并全应用复用（如 `FlspApiClient` 和三大数据仓储） | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@visibleForTesting` | 6 | 限定测试辅助构造器或方法只能在 `test/` 中调用，在正式业务代码里误用会标黄提醒 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@dev` | 6 | 仅在开发环境初始化容器时生效（默认连本地单体 `http://localhost:8080`，也支持 `--dart-define=API_BASE_URL` 覆盖） | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@prod` | 6 | 仅在生产环境打包时生效（连 `--dart-define=API_BASE_URL` 指定的线上云入口，缺省 `https://api.eneisyou.me`） | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@riverpod` | 2 | Riverpod 默认自动销毁（autoDispose）注解，适合轻量派生计算和按项目标识查询的 Family Provider | [`resume_providers.dart`](../fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart) |
| `@InjectableInit` | 2 | 标记 `injectable_generator` 的扫描起点，自动生成 `injection.config.dart` 装配清单 | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@module` | 2 | 声明外部类注册工厂，把纯 Dart 共享包 `da_pkg_common` 里的客户端和仓储统一放进 `get_it` | [`injection.dart`](../fl_app_client_bloc/lib/di/injection.dart) |
| `@useResult` | 1 | 提醒调用方必须接收处理方法返回值，不要顺手丢弃导致遗漏 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@JsonSerializable` | 1 | 编译期生成零反射 `fromJson`/`toJson`（开启 `genericArgumentFactories` 支持泛型 `ApiResponse<T>`） | [`api_response.dart`](../da_pkg_common/lib/src/model/api_response.dart) |

### 6.3 Flutter 官方与生态全量 Widget 索引

| Widget 名称 | 频次 | 核心作用（大白话速览） | 源码直达 |
| :--- | :---: | :--- | :--- |
| `SizedBox`（含 `.shrink`/`.expand`） | 87 | 极轻量的固定留白、精确尺寸盒子、零尺寸隐藏占位或铺满父容器 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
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
| `Stack` | 3 | 前后多层叠放画布（叠加 3D 舞台背景、履历浮层、右侧专栏与顶部导航栏） | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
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

### 6.4 本项目公开自定义 Widget 索引

| 自定义组件名称 | 所属包 | 职责说明 | 源码直达 |
| :--- | :---: | :--- | :--- |
| `PortfolioShellView` | `fl_pkg_widget` | 不依赖状态管理框架的 5 层 3D 滚轮叙事主舞台视图（3 套前端共享） | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) |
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
| `FlspApp` / `PortfolioShellPage` / `ProjectDetailRouteOverlay` | `fl_app_client_{bloc,cubit,riverpod}` | 各前端应用的薄胶水页（把各自状态层与路由接到共享 `PortfolioShellView`） | [`fl_app_client_riverpod/.../portfolio_shell_page.dart`](../fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart) |

---

## 七、分层本地验证、启动与发布命令速查

> 日常代码改动通常推 `dev` 交由 GitHub Actions 自动跑门禁；本地如需提前体检、拉起页面预览或用 `gh` CLI 触发远端流水线，直接复制对应块即可。

```bash
# ==============================================================================
# 1. 后端 12 模块零 Docker 快速 PUT 检查（与 put.yaml 同款门禁）
# ==============================================================================
./gradlew spotlessApply                                                             # 一键自动修缩进、行尾空格、无用 import
./gradlew spotlessCheck spotbugsMain test javadoc compileIntegrationTestJava \
  jacocoTestCoverageVerification testCodeCoverageReport \
  :sp_app_flsp_mybatis:processAot :sp_app_flsp_jpa:processAot --no-daemon

# ==============================================================================
# 2. 后端真容器 ITa / ITb & 真实 Chromium 集成测试（需启动 Docker / Colima）
# ==============================================================================
# macOS + Colima 建议写入 ~/.zshrc，让 Testcontainers 自动找到 Docker 引擎：
#   export DOCKER_HOST="unix://${HOME}/.colima/default/docker.sock"
#   export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE="/var/run/docker.sock"
./gradlew installPlaywrightChromium --no-daemon                                     # 仅首次执行（零 Node.js，根目录统一任务）
./gradlew integrationTest --no-daemon                                               # 跑全量单域 ITa + 双单体全栈 ITb

# ==============================================================================
# 3. 按需本地预览双静态模块化单体（端口默认 8080；同时跑两套时给第二套传 PORT=8081）
# ==============================================================================
docker compose up -d                                                                # 启动临时 PostgreSQL 17（自动建 3 Schema）+ Redis 7
./gradlew :sp_app_flsp_mybatis:bootRun                                              # MyBatis + VT + Vendor 单体（默认 8080，管理台 /admin 账号 admin/admin2026）
PORT=8081 ./gradlew :sp_app_flsp_jpa:bootRun                                        # JPA + R4j + Vanilla 单体（并行对比时用 8081）

# ==============================================================================
# 4. 前端 5 包代码生成、格式、静态分析、测试、Web 预编译与本地浏览器预览
# ==============================================================================
flutter pub get
(cd da_pkg_common && dart run build_runner build && dart test --coverage=coverage)
(cd fl_pkg_widget && flutter test --coverage)
(cd fl_app_client_bloc && dart run build_runner build && flutter test --coverage && flutter build web --release)
(cd fl_app_client_cubit && dart run build_runner build && flutter test --coverage && flutter build web --release)
(cd fl_app_client_riverpod && dart run build_runner build && flutter test --coverage && flutter build web --release)
dart format --output=none --set-exit-if-changed da_pkg_common fl_pkg_widget fl_app_client_bloc fl_app_client_cubit fl_app_client_riverpod
dart analyze da_pkg_common fl_pkg_widget fl_app_client_bloc fl_app_client_cubit fl_app_client_riverpod

# 任选一套状态管理实现启动浏览器预览（不启后端也会自动切到本地 3D 演示数据）
(cd fl_app_client_riverpod && flutter run -d chrome)
(cd fl_app_client_bloc && flutter run -d chrome)
(cd fl_app_client_cubit && flutter run -d chrome)

# 本地运行 Flutter 官方跨端 integration_test（需先拉起单体 8080 与 chromedriver --port=4444）
(cd fl_app_client_riverpod && flutter drive \
  --driver=test_driver/integration_test.dart \
  --target=integration_test/app_e2e_test.dart \
  -d web-server --browser-name=chrome --headless \
  --dart-define=API_BASE_URL=http://localhost:8080)

# ==============================================================================
# 5. Python 3.13 uv Workspace（Blender 3D 资产工厂 + MuJoCo / rsl_rl + Colab CLI）
# ==============================================================================
uv sync --all-packages --extra blender --extra train                                # 本机 macOS 全量安装
uv tool install google-colab-cli                                                    # 安装 Google Colab CLI

uv run --no-sync ruff format --check py_lib_common py_model_blend py_algo_duckrl    # 格式门禁（--no-sync 支持完全离线校验）
uv run --no-sync ruff check py_lib_common py_model_blend py_algo_duckrl             # 静态检查
uv run --no-sync pytest -m "not bpy and not train and not gpu"                      # 与 put.yaml 同款轻量单测（含真实 CPU MuJoCo）
uv run pytest                                                                       # 本机全量测试（含 bpy 渲染 + PPO 冒烟）

uv run py-model-blend avatar --frames 96 --samples 32                               # 渲染个人 3D 肖像 96 帧 .webp（就绪后加 --input-glb）
uv run py-model-blend microduck && uv run py-algo-duckrl check-model                # 导出 MicroDuck MJCF 并做物理体检
uv run py-algo-duckrl colab-launch --gpu L4 --preset l4 --dry-run                   # 预览 Colab GPU 远端训练打包（确认后改 --execute）

# ==============================================================================
# 6. 双云 Terraform IaC 离线体检、一键建基建与销毁省钱（GCP & 阿里云 FC 3.0）
# ==============================================================================
terraform fmt -recursive infra/                                                     # 一键自动修复 .tf 缩进对齐
terraform fmt -check -recursive -diff infra/                                        # 模拟 CI 格式门禁（只检查不改文件）

# 以谷歌云为例（阿里云把 infra/gcp 换成 infra/aliyun，并先 export ALICLOUD_ACCESS_KEY / ALICLOUD_SECRET_KEY）
(cd infra/gcp && cp terraform.tfvars.example terraform.tfvars)                      # 仅首次：填写项目 ID、密码与开关（已被 git 忽略）
(cd infra/gcp && terraform init -backend=false && terraform validate)               # 离线体检语法（注意别提交 .terraform.lock.hcl）
(cd infra/gcp && terraform plan)                                                    # 预览变更清单（只看不改）
(cd infra/gcp && terraform apply)                                                   # 一键建齐双云底座（Cloud Run / FC 3.0 + 事件总线 + 桶/CDN）
(cd infra/gcp && terraform output)                                                  # 打印 GitHub Secrets / Variables 填表清单
# 若启用了全新的云托管 PostgreSQL，需对目标库执行一次 Schema 初始化：
#   psql "<你的云数据库连接串>" -f docker/postgres/init-schemas.sql
(cd infra/gcp && terraform destroy)                                                 # 长期不演示时一键拆光收费底座防超支

# ==============================================================================
# 7. 双分支三流水线手动触发与安全回滚（基于 GitHub CLI `gh`）
# ==============================================================================
# 正常发版路径：在 dev 修改并 push（跑 put.yaml）→ 提 dev -> main PR（跑 sit.yaml 并推镜像）→ 点 Merge（跑 uat.yaml 上线）
gh workflow run sit.yaml -f image_mode=native                                       # 可选：手动触发 SIT 构建 GraalVM 原生镜像
gh workflow run uat.yaml -f module=sp_app_flsp_mybatis -f target=gcp-gar -f image_tag=sha-a1b2c3d  # 秒级安全回滚 GCP Cloud Run（绝不删任何已上传镜像）
gh workflow run uat.yaml -f module=sp_app_flsp_jpa -f target=ali-acr -f image_tag=sha-a1b2c3d      # 秒级安全回滚阿里云 FC 3.0（绝不删任何已上传镜像）
gh workflow run uat.yaml -f module=fl_app_client_riverpod -f target=ali-oss         # 单独发布某套前端静态站到阿里云 OSS + CDN
gh run watch                                                                        # 本地终端实时追踪云端流水线进度

# ==============================================================================
# 8. 本地 PlantUML 渲染服务器（供 VS Code 预览 doc/design/ 6 篇瀑布工程文档与源码内嵌图）
# ==============================================================================
./gradlew startPlantumlServer --no-daemon                                           # 后台启动 plantuml-server (http://localhost:18080)
./gradlew stopPlantumlServer --no-daemon                                            # 停止并清理容器
```
