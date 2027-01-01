# `jaxp` 全局学习导航与四项目分层架构手册

> **怎么读这个项目最轻松？**
> 本仓库按 **「代码即教材（Code-as-Textbook）」** 的思路编写：你不需要一边翻代码一边到处查资料，几乎每一份源码、数据库迁移脚本和配置文件里，都已经用**通俗完整的大白话**写清了“它处于哪一层、依赖对象是从哪创建并注入进来的、谁调用了这里、数据一步步流向哪里、注解和组件底层干了什么，以及哪些坑千万不能踩”。
>
> 本文档负责把全仓 **4 个独立项目根目录、共 20 个工程单元（`spring/` 12 + `react/` 4 + `blend/` 1 + `robot/` 3）** 与 **4 套项目根配置（[`spring/pom.xml`](../spring/pom.xml) Maven / [`react/package.json`](../react/package.json) + [`react/vite.config.js`](../react/vite.config.js) Vite+ npm Workspaces / [`blend/pyproject.toml`](../blend/pyproject.toml) 独立单包 / [`robot/pyproject.toml`](../robot/pyproject.toml) uv Workspace）** 以及 VS Code 五根工作区 [`jaxp.code-workspace`](../jaxp.code-workspace) 串成一张清晰的地图：**先认路标，再看懂双静态模块化单体架构与四项目分层，再按控制变量对照表、阅读路线与命令速查逐个击破**。视觉配色规范、3D 滚轮节奏与资产替换指南见 [vision.md](./vision.md)；仓库硬规范与 AI 协作准则见根目录 [AGENTS.md](../AGENTS.md)。

---

## 一、全仓统一 14 个标签与注释语法约定

### 1.1 14 个中文和日企标准标签汇总

为了避免源码注释与工程设计文档里出现五花八门的写法，全仓统一使用下面 **6 大类共 14 个标准方括号标签**（前 5 大类共 11 个用于全部手写源码、配置文件与 Terraform 脚本；第 6 大类共 3 个专门用于 `doc/design/` 日本瀑布工程文档）。看到标签就能一眼知道这段话在回答什么问题：

| 分类 | 标准标签 | 固定职责（大白话说明这段在回答什么问题） | 常见出现位置与示例 |
| :--- | :--- | :--- | :--- |
| **1. 结构导航** | **`【文件定位】`** | 写在每个文件最顶部：说清这个文件处于哪一层、负责什么业务、和哪些文件配合。 | 所有 Java、JS/JSX、Python、Maven POM、YAML、Terraform、HTML、CSS、JSONC 文件顶部 |
| | **`【分区】`** | 写在文件内部的区块分隔线上：把长文件切成“字段区 / 构造区 / 查询区 / 写操作区 / 测试区”等清晰块。 | 控制器、服务类、状态机、配置文件的各个段落开头 |
| **2. 语法与界面** | **`【注解】`** | 写在 Java 注解、JSDoc 标签或 Python 装饰器的正上方：讲清干嘛用、编译期或运行期做了什么，以及它和哪个配置类/切面配合。 | `@Transactional`、`@CircuitBreaker`、`@param`、`@typedef` 等 |
| | **`【组件】`** | 写在前端共享 UI 组件或视图上方：讲清它画出什么界面、接受哪些 props/回调、为什么这样拆分。 | `ScrollytellingViewport`、`FloatingCapsuleNavbar`、`PortfolioShellView` 等 |
| **3. 原理与规则** | **`【作用与原理】`** | 用日常大白话解释类、方法、SQL、配置项或关键代码行“做了什么”以及“为什么要这样写、底层怎么运转”。 | 各类核心业务逻辑、SQL 语句、YAML 配置项、Python 训练脚本 |
| | **`【规则级别】`** | 标明某条写法属于哪一档，防止把个人习惯当成死规定：<br>• **《框架强制》**：不这么写编译或启动直接报错（如 `-parameters`、`@Retention(RUNTIME)`）；<br>• **《工程规范》**：不写也能跑，但为了防错、好维护形成的行业好习惯；<br>• **《架构取舍》**：多种方案都能跑，说明本项目为什么选当前这一种。 | 配置前缀禁下划线、分页 `size` 封顶 100、为何用模块化单体等 |
| **4. 关联与数据流** | **`【依赖来源】`** | **专讲依赖注入的来龙去脉**：只要代码里出现构造器注入、`@Bean`、`@Autowired` 或 `AppServicesProvider` Context，就必须写清：① 类型定义在哪个文件；② 实例在哪个文件创建并注入；③ 怎么传到当前模块。 | 各模块 Service/Controller、`appServices.jsx` |
| | **`【调用链路】`** | 把孤立的文件连成网：讲清“谁调用了当前类或方法 → 它内部依次调用了谁 → 返回结果交给了谁”。 | 跨层调用、进程内跨模块直调（`ResumeModuleApi`）、云端事件回调 |
| | **`【数据流向】`** | 一步步追踪数据的形态变化：从用户输入或 HTTP 请求出发，经过校验、转换、查库/缓存或断网切本地数据，最终变成界面画面或 JSON 响应。 | 表单提交、乐观点赞、AI 多轮对话、缓存读写与离线降级 |
| **5. 对照与避坑** | **`【对比学习】`** | 横向对比本项目的控制变量模块或同类技术：讲清两种生产写法各自好在哪里、适合什么团队。 | MyBatis vs JPA、双单体对比、Java 25 `record` vs Lombok、TanStack Query + Zustand vs Redux Toolkit + RTK Query |
| | **`【避坑提醒】`** | 直接点出真实项目里最容易踩的坑和背后原因，帮初学者提前绕开。 | JPA 实体禁贴 `@Data`、AOP 同类自调用失效、WebJars 遇 GraalVM 坑等 |
| **6. 工程文档专用**<br>（`doc/design/`） | **`【現場用語】`** | 专用于 `doc/design/` 瀑布开发教材：用大白话拆解本阶段高频日文 IT 专业术语、缩写与现场口语（如 `RFP`、`請負/準委任`、`手戻り`、`エビデンス`、`デグレード`、`申送り`、`切り分け`）。 | 全部 6 篇 `doc/design/01~06_*.md` |
| | **`【成果物范本】`** | 清晰标明后面紧跟的是基于统一虚构企业级案例（NexaSales ERP）的**标准日系工程交付物范本**，与前后原理解释清楚区隔。 | 要件一覧、テーブル定義書、画面項目定義書、決定表、テスト仕様書、障害管理票、RTM 追踪矩阵等 |
| | **`【レビュー観点】`** | 站在日本现场 PL / 上級 SE / 客户视角，列出评审会（デザインレビュー / テストレビュー）最常挑刺的检查清单与阶段准出条件（Exit Criteria）。 | 每篇 `doc/design/*.md` 末尾评审把关与准出章节 |

### 1.2 全仓统一注释语法与深度标准

全项目在支持传统文档注释的语言（Java、JS/JSX）中统一使用 **`/** ... */`**，其余文件优先使用 **`#`**：

| 注释用途 | 统一语法 | 适用文件类型与大白话说明 |
| :--- | :--- | :--- |
| **Java / JS / JSX 文档注释** | `/** ... */`（Javadoc / JSDoc） | **Java 25**（传统标准 HTML Javadoc，使用 `{@code ...}` / `{@link ...}` 并正确转义 `<`/`>`/`&`）与 **JS/JSX**（含前端 4 模块与后端管理台 `static/js/*.js`，由 TypeScript `7.1.2` `checkJs` 严格校验 JSDoc 类型）。空白行尾严禁留空格（配合 Spotless / Oxfmt）。 |
| **普通行注释（Java / JS / JSONC）** | `//`（单行 / 多行） | **Java、JS/JSX、JSONC（`react/tsconfig.json`、`jaxp.code-workspace`、`.vscode/settings.json`、`{blend,robot}/.vscode/settings.json`）** 的分区头与行内说明使用 `//`。 |
| **内嵌 PlantUML 图** | `/*` + `@startuml` ... `@enduml` + `*/` | 在 Java / JS / JSX 源码里内嵌架构图或时序图时，统一用**无行前缀的普通块注释 `/* ... */`**（不要用 `/**` 也不要每行前加 `//` 或 `*`），保证 VS Code `PlantUMLServer`（端口 `18080`）直接渲染零报错。 |
| **Python 注释与文档** | `#` 与 `"""..."""` | **Python 3.13**（`robot/lib_common`、`blend`、`robot/duckrl`）遵循 PEP 8 / PEP 257，文件头和行内用 `#`，类/函数文档用 `"""..."""`（同样沿用 11 个 `【标签】` 与 `《规则级别》`；`blend/pyproject.toml` 与 `robot/pyproject.toml` 均已忽略 `RUF001~003` 以支持中文全角标点）。 |
| **其他语法受限或优先 `#` 的文件** | `#` / `/* ... */` / `<!--/* ... */-->` | **Terraform（`infra/**/*.tf` / `*.tfvars.example`）、YAML（全仓统一 `.yml`）、`.properties`、Dockerfile、`.gitignore`** 统一用 **`#`**（`infra/` 下严禁出现 `//` 注释）；**CSS** 用 `/* ... */`；**Thymeleaf** 局部碎片用 `<!--/* ... */-->`；**`package.json` 与 `.node-version` 严禁写注释**。 |

#### 1.2.1 源码与配置注释的 5 条核心质量标准

1. **以真实代码逻辑为唯一事实来源**：每次修改注释前先完整读懂所属模块及其上下游调用关系，遇到过时、与现行代码不符的旧注释必须先纠正再补充，严禁使用脚本做机械替换。
2. **逐行作用与函数全参数注释**：关键业务语句、配置项以及每一个函数/方法/构造器/记录类的**全部参数**都必须解释清楚「代表什么含义、来自哪个上游文件或调用方、起什么作用」，避免句子残缺或模棱两可。
3. **注解与装饰器三段式说明**：凡出现 Java 注解或 Python 装饰器，说明三点：① 写上后在编译期或运行期获得的实际效果；② 是否存在等效替代写法以及为何等效或不等效；③ 本项目采用当前写法的原因。
4. **多对多可跳转路径**：跨文件引用统一采用「仓库根目录相对路径 + 类/方法/配置键」（不写易失效的硬编码行号），清晰覆盖多对多上游来源与下游消费方。
5. **无隐喻大白话表述**：使用通俗、直白、句子成分完整的中文说明（保留日企现场与框架标准专有名词），不依赖比喻或类比，避免初学者误解底层机制。

### 1.3 日本 IT 业界最佳实践瀑布开发实战教材（6 篇通用体系）

本套 `doc/design/` **6 篇阶段贯通型教材**与本仓库自身业务完全解耦，采用通用化方式——以一个虚构的日本 BtoB 企业级受発注・在庫・販売管理系统 **「NexaSales ERP（Java 25 + Spring Boot 4 + MyBatis モジュラーモノリス / GCP Cloud Run + Cloud SQL + Memorystore）」** 贯穿瀑布 V 字模型全部 6 大阶段，用统一追溯编号（`PRB/BR/FR/NFR ↔ SCR/API/TBL/BAT/IF ↔ CLS/SQL/PRM/RUN ↔ UT ↔ ITA/ITB/ST ↔ UAT/OT`）首尾闭环。

- **各技术线横向贯通**：每一篇文档的第五章均在同一阶段下并行拆解 **Spring Boot 模块化单体后端**、**3 套假设前端方案（React 18 + TypeScript / Spring MVC + Thymeleaf / 移动 Web 方案，各自独立拆分为「社内管理画面」与「顧客向けポータル」并附横向对比表）**、**Python 移行与算法工具**、**GCP 基盤インフラ**、**CI/CD 运维保守** 与 **共通 PM 管理**。
- **图表全内嵌**：全套 6 篇共内嵌 **29 张 PlantUML 图**（全部直接写在各 `.md` 的 ```` ```plantuml ```` 代码块中，无需外部 `.puml` 依赖）；执行 `cd spring && ./mvnw -N docker:start` 即可在 VS Code（端口 `18080`）按 `Alt+D` / `Option+D` 实时渲染预览。

| 瀑布阶段（V 字模型） | 文档路径 | 核心任务、代表交付物与 V 字对应关系 |
| :--- | :--- | :--- |
| **01. 需求定义文档（要件定義 / RDD）** | [01_rdd.md](./design/01_rdd.md) | 現行業務分析（As-Is / To-Be）、スコープ定義、業務/機能/非機能要件（IPA 6 大分類）、移行・運用・教育要件、総合テスト計画骨子与 RTM 初版（对应 `06_uat`） |
| **02. 基本设计文档（基本設計 / BDD）** | [02_bdd.md](./design/02_bdd.md) | 方式設計、システム/ソフトウェア構成図、画面遷移・ワイヤーフレーム・画面項目、帳票・バッチ・外部 IF/API、論理 ER・CRUD・コード定義、共通仕様、GCP 基盤/運用/移行基本設計与結合テスト計画（对应 `05_sit`） |
| **03. 详细设计文档（詳細設計 / DDD）** | [03_ddd.md](./design/03_ddd.md) | パッケージ/クラス図、3 种前端受注シーケンス図、状態遷移表・決定表・IPO 処理仕様、物理 DDL・MyBatis SQL・悲観/楽観排他設計、フロント部品設計、バッチ/IF 細部、GCP パラメータシート、Runbook 初稿与単体テスト計画（对应 `04_put`） |
| **04. 实装与单元测试（製造・単体テスト / PUT）** | [04_put.md](./design/04_put.md) | コーディング規約、ブランチ/PR 構成管理、ビルド手順、コードレビュー記録、静的解析（SpotBugs/Checkstyle/ArchUnit/Oxlint/ruff）、UT 仕様・成績書・C0/C1 カバレッジ、UT 障害流派与 UCL/LCL 品質分析（对应 `03_ddd`） |
| **05. 系统集成测试（結合・総合テスト / SIT）** | [05_sit.md](./design/05_sit.md) | ITa 内部結合、ITb 外部 4 社対向試験、ST 総合テスト（E2E 業務シナリオ・バッチ通し・負荷/ロングラン/限界性能・脆弱性診断・HA/PITR 障害復旧・端末互換・開発側運用/移行テスト）、障害管理票・なぜなぜ分析・信頼度成長曲線与 `RC-1` 凍結（对应 `02_bdd`） |
| **06. 受入与运维交接（受入テスト・移行・検収 / UAT）** | [06_uat.md](./design/06_uat.md) | 顧客主体 UAT、顧客情シス OT、本番前 2 回移行リハ与本番 0 円突合、ユーザー教育、稼働判定会（Go/No-Go）、週末 58 時間切替与日曜 18:00 切り戻し計画、検収書・納品物一覧、運用引継ぎ・申送り・Runbook/SLA、初期流動管理、契約不適合責任与 RTM 最終閉環（对应 `01_rdd`） |

---

## 二、四项目 20 单元整体架构与双静态模块化单体设计

本仓库采用 **四项目分层 Monorepo（`spring/`、`react/`、`blend/`、`robot/`）+ 3 层递归同构 V-Model**：根目录不放任何业务源码，按真实工程边界收拢为 **4 个独立项目根目录、共 20 个工程单元**：`spring/`（12 模块）、`react/`（4 模块）、`blend/`（1 个独立单包：个人 3D 肖像工坊，零机器人依赖）、`robot/`（3 模块 MicroDuck 机器人工作区，零肖像依赖），模块去掉语言前缀并保留 `lib_` / `svc_` / `app_` 分层前缀。全仓 YAML 配置文件统一使用 **`.yml`** 后缀；Maven Wrapper 锁定配置收纳在 [`spring/.mvn/`](../spring/.mvn/) 中。

**VS Code 多根工作区（`W1-b` 零重复隔离）**：日常开发**必须**通过根目录 [`jaxp.code-workspace`](../jaxp.code-workspace) 打开本仓（挂载 `.`、`spring`、`react`、`blend`、`robot` 5 个根）。全部窗口级设置与默认 `"python.testing.pytestEnabled": false` 唯一写在 `jaxp.code-workspace`；根 [`.vscode/settings.json`](../.vscode/settings.json) 仅保留第 1 个根 `.` 的 `files.exclude` / `search.exclude` 防止文件树和全局搜索双份重复；[`blend/.vscode/settings.json`](../blend/.vscode/settings.json) 与 [`robot/.vscode/settings.json`](../robot/.vscode/settings.json) 各自锁定独立 `.venv` 并覆写 `pytestEnabled: true`；不设 `react/.vscode/settings.json`。

后端 Maven 坐标与 Java 根包统一使用 `me.eneisyou.jaxp.<module>`（配置键 `me.eneisyou.jaxp.*`，镜像名 `jaxp-mybatis` / `jaxp-jpa`），前端 npm 包使用 `@eneisyou/jaxp-*`（保留 GitHub Packages 必需的 `@eneisyou` 作用域），避免跨仓库 `~/.m2`、容器仓与 npm 命名冲突，确保各个公共库和业务域库高内聚、低耦合，随时可以通过保留在配置里的模板发布到 GitHub Packages 跨项目复用。

### 2.1 四项目 20 单元与多模块配置全景表

#### 1. 后端 12 个 Maven 模块（Java 25 + Spring Boot 4.2 + Apache Maven 3.10.3）

> 后端全部构建、检查、测试与打包规矩集中托管在`spring/` 根 [`spring/pom.xml`](../spring/pom.xml)（继承 `spring-boot-starter-parent:4.2.0` 的聚合 + 父工程双职责），各子模块 `pom.xml` 只声明自身依赖与架构禁令：
> - **Maven Enforcer**：强制 JDK ≥ 25、Maven ≥ 3.10.0，并用 `bannedDependencies` 拦截越界依赖（`spring/lib_common` 禁 Spring、MyBatis 模块禁 JPA、JPA 模块禁 MyBatis、管理台禁 WebJars）；
> - **PUT 静态与单测**：Compiler `-release 25` + `-parameters` + Lombok、Spotless 格式、SpotBugs `4.10.5` 静态缺陷、Javadoc（标准 `/** ... */`）、Surefire（`*Test.java`）、JaCoCo C0 ≥ 80% / C1 ≥ 70%（`spring/lib_common` 为 90% / 80%，两个零逻辑总装入口豁免）；
> - **SIT 与镜像构建**：Failsafe（`*IT.java`，显式指定 `classesDirectory`）、`spring-boot:build-image`（仅 2 个总装入口启用 `<spring-boot.skip>false</spring-boot.skip>`，`-Pnative` 可切原生镜像）；
> - **根目录专属辅助命令（`<inherited>false</inherited>`）**：`./mvnw -N docker:start` / `docker:stop`（PlantUML 18080 容器）与 `./mvnw -N exec:java`（安装 Playwright Chromium，Linux CI 加 `-Pplaywright-with-deps`）。

| 层次分类 | 模块目录 | 职责定位与核心技术路线 |
| :--- | :--- | :--- |
| **公共底座（2 个）** | [`spring/lib_common`](../spring/lib_common/pom.xml) | 纯 Java 25 公共契约库（**零 Spring 依赖**）：放跨模块同步直调接口（`ResumeModuleApi`、`VisitorModuleApi`）、不可变 DTO、统一包装 `ApiResponse`、业务异常、`@AuditLog`、进程内本地事件 `ResumeUpdatedLocalEvent` 与 `CloudEventEnvelope` 信封。 |
| | [`spring/lib_config`](../spring/lib_config/pom.xml) | Spring Boot 4.2 自动装配基座：CORS 跨域、`GlobalExceptionHandler` 全局异常、`@AuditLog` 审计切面、双云 CloudEvents HTTP Push 发布器与令牌守卫、GraalVM AOT 白名单，以及按需开启的 `@Order(1)` 单体 API 安全链 `MonolithApiSecurityAutoConfiguration`。 |
| **业务域实现库（8 个普通 JAR，各自独立跑 UT/IT，不单独打镜像）** | [`spring/svc_resume_mybatis`](../spring/svc_resume_mybatis/pom.xml) | 简历与作品集域 · **纯 MyBatis 4.0.1 路线**（手写 `WHERE version = #{version}` 乐观锁 + `<script>` 动态 SQL + Spring Cache + Liquibase `resume` Schema）。 |
| | [`spring/svc_resume_jpa`](../spring/svc_resume_jpa/pom.xml) | 简历与作品集域 · **纯 Spring Data JPA 路线**（`@Version` 自动乐观锁 + JPQL 聚合 + Spring Cache + 共享 Liquibase 脚本）。 |
| | [`spring/svc_visitor_mybatis`](../spring/svc_visitor_mybatis/pom.xml) | 访客互动域 · **纯 MyBatis 4.0.1 + 虚拟线程 + `ScopedValue`** + `@Transactional` 全景（`readOnly`/`REQUIRES_NEW`/`AFTER_COMMIT`）+ 原子 SQL 点赞 + CloudEvents 幂等消费。 |
| | [`spring/svc_visitor_jpa`](../spring/svc_visitor_jpa/pom.xml) | 访客互动域 · **纯 JPA + 虚拟线程 + `ScopedValue`** + 等价事务全景 + `@Modifying` 原子点赞 + CloudEvents 幂等消费。 |
| | [`spring/svc_twin_vt`](../spring/svc_twin_vt/pom.xml) | AI 数字分身域 · **Java 25 虚拟线程路线**（`ScopedValue` + Spring 7 `@Retryable`/`@ConcurrencyLimit` + Resilience4j `@CircuitBreaker` + `StringRedisTemplate` + Spring AI 2.0 `@Tool`）。 |
| | [`spring/svc_twin_r4j`](../spring/svc_twin_r4j/pom.xml) | AI 数字分身域 · **Resilience4j 全套路线**（平台线程 + `@CircuitBreaker`/`@Retry`/`@RateLimiter`/`@Bulkhead` + `StringRedisTemplate` + Spring AI 2.0 `@Tool`）。 |
| | [`spring/svc_admin_vendor`](../spring/svc_admin_vendor/pom.xml) | 管理后台 SSR 域 · **Tailwind v4 独立 CLI + 本地 HTMX/Alpine.js（零 WebJars）** + Thymeleaf 业务碎片 + Spring Security 7（`@Order(2)` `/admin/**`）。 |
| | [`spring/svc_admin_vanilla`](../spring/svc_admin_vanilla/pom.xml) | 管理后台 SSR 域 · **纯原生模块化 CSS + 原生 ES JS（零第三方库）** + 完全对称的 Thymeleaf 碎片 + Spring Security 7。 |
| **静态可执行模块化单体入口（2 个，真正产出 OCI 镜像）** | [`spring/app_mybatis`](../spring/app_mybatis/pom.xml) | **MyBatis 路线总装入口**（`JaxpMybatisApplication`）：静态装配 `resume_mybatis + visitor_mybatis + twin_vt + admin_vendor` → 产出无状态镜像 **`jaxp-mybatis`** → 部署 **GCP Cloud Run**（服务名同名）。 |
| | [`spring/app_jpa`](../spring/app_jpa/pom.xml) | **JPA 路线总装入口**（`JaxpJpaApplication`）：静态装配 `resume_jpa + visitor_jpa + twin_r4j + admin_vanilla` → 产出无状态镜像 **`jaxp-jpa`** → 部署 **阿里云 FC 3.0**（函数名同名）。 |

#### 2. 前端 4 个 Vite+ / npm Workspaces 模块（Vite+ `1.12.0` + Node `26.15.1` LTS + React `19.3.1` + 纯 `.js`/`.jsx` + JSDoc）

| 层次分类 | 模块目录 | 职责定位与技术路线 |
| :--- | :--- | :--- |
| **第 1 层 Data + 第 2 层 Domain（纯 JS）** | [`react/lib_common`](../react/lib_common/package.json) | 零界面、零 React 依赖：`src/data/`（原生 `fetch` `JaxpApiClient`、11 个 JSDoc DTO、`demoResumeData`、3 大仓储）与 `src/domain/usecases/`（5 个纯业务用例）；覆盖率门禁 **90% / 80%**。 |
| **第 3 层 UI（纯展示 React 组件库）** | [`react/lib_ui`](../react/lib_ui/package.json) | 零路由、零全局状态库依赖：CSS Modules + `tokens.css`、单轴 3D 滚轮控制器、7 层 `<canvas>` 2.5D 舞台与 `.webp` 序列帧渲染器、悬浮胶囊导航栏、6 个纯展示视图与 `jaxpTestIds.js`；覆盖率门禁 **80% / 70%**。 |
| **第 4 层 Application · 路线 A** | [`react/app_zustand`](../react/app_zustand/package.json) | React Router v8 嵌套布局路由 + **TanStack Query v5 + Zustand v5**（配对 **GCP Cloud Run / `spring/app_mybatis`**），监听 `5173` / 预览 `4173`。 |
| **第 4 层 Application · 路线 B** | [`react/app_rtk`](../react/app_rtk/package.json) | React Router v8 嵌套布局路由 + **Redux Toolkit v2 + RTK Query**（配对 **阿里云 FC 3.0 / `spring/app_jpa`**），监听 `5174` / 预览 `4174`。 |

#### 3. Python 双独立项目（方案 P-A：4 个工程单元，Python 3.13 + Ruff + Pytest）

| 独立项目根 | 模块目录（导入包名） | 职责定位与覆盖率门禁 | 运行环境与算力分工 |
| :--- | :--- | :--- | :--- |
| **`blend/`**（单包独立，零机器人依赖） | [`blend`](../blend/pyproject.toml)（`blend`） | **个人 3D 肖像 Blender `bpy` 自动化渲染工坊**：自带轻量 `blend/src/blend/core/{paths,logging_config,manifest,runtime}.py` 与 `avatar/{pipeline,studio}.py`，输出 96 帧 `.webp` 供给前端 `FrameSequenceAvatarStage`；门禁 **C0 ≥ 80% / C1 ≥ 70%**。 | 本机 Apple Silicon macOS（`--extra blender` Metal GPU）+ 轻量 CI |
| **`robot/`**（`uv` 3 模块工作区，零肖像依赖） | [`robot/lib_common`](../robot/lib_common/pyproject.toml)（`robot_common`） | **纯 Python 机器人公共底座**（零重型框架依赖）：15-DoF MicroDuck 单一事实来源（`microduck_spec.py`）、`(w,x,y,z)` 四元数数学（`math3d.py`）、跨环境路径探测（`paths.py`）、SHA-256 资产清单（`asset_manifest.py`）与结构化日志；门禁 **C0 ≥ 90% / C1 ≥ 80%**。 | 全环境共享（本机 / CI / Colab） |
| | [`robot/model`](../robot/model/pyproject.toml)（`robot_model`） | **MicroDuck 15-DoF 模型加工与 MJCF 编译子项目**：内置延迟导入 `blender_runtime.py`，加工外部 STL/OBJ/GLB 或走占位模式导出 `duck.xml`、`scene.xml` 与 `manifest.json`；门禁 **C0 ≥ 80% / C1 ≥ 70%**。 | 本机可选 `--extra blender` + 轻量 CI |
| | [`robot/duckrl`](../robot/duckrl/pyproject.toml)（`duckrl`） | **MuJoCo + `rsl_rl` 双足强化学习工坊**：非对称 Actor-Critic `VecEnv`、50Hz 步态与表情奖励、ONNX / 脱敏假模型 / ESP32 `weights.bin` 三合一导出，以及 `google-colab-cli` 一键上云训练；门禁 **C0 ≥ 80% / C1 ≥ 70%**。 | 本机 CPU 体检 + Google Colab GPU |

### 2.2 为什么采用双静态模块化单体架构

本项目面向对象包括日本 SIer 现场实战开发者。相比一上来就拆成 4～8 个独立微服务容器，**模块化单体（モジュラーモノリス / Modular Monolith）**才是中小团队和日本 SIer 现代项目最稳健的主流最佳实践：

1. **开发时“像微服务一样清清楚楚分家”**：8 个 `spring/svc_*` 业务库按领域隔离、各跑各的单测与集成测试、数据库按业务域严格划分独立 Schema（`resume.t_*`、`visitor.t_*`、`twin` 保留 Schema），**严禁跨 Schema 直接 `JOIN`**，保留随时拆服务的退路。
2. **部署时“装进一个无状态容器省钱又快”**：`spring/app_mybatis` 和 `spring/app_jpa` 各自把 4 个对应路线的业务库静态装进**单个 JVM 25 无状态镜像**，部署到 GCP Cloud Run 和阿里云 FC 3.0：
   - **同进程零网络损耗**：管理后台和 AI 数字分身调简历/访客数据时，直接调用 `spring/lib_common` 里的 Java 接口（[`ResumeModuleApi`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java) / [`VisitorModuleApi`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java)），绝不自己调自己走回环 HTTP！
   - **数据存储绝不塞进 Serverless 容器**：Cloud Run 和 FC 3.0 会自动缩到 0 实例，也会高并发弹出多个实例，所以生产环境直连双云**托管 PostgreSQL 17** 与**托管 Redis**（Redis 统一扛三件事：简历业务缓存、AI 数字分身对话历史、Spring Session 多实例共享管理台登录态），彻底避免丢数据和长连接断线。
   - **只把真正慢的外部异步通知交给云事件总线**：进程内联动（如简历改完清 AI 分身缓存）直接走 Spring 内存事件 [`ResumeUpdatedLocalEvent`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/ResumeUpdatedLocalEvent.java)；只有访客邀约通知（`me.eneisyou.visitor.invite.created`）保留 GCP Pub/Sub / 阿里云 EventBridge 的异步 HTTP Push 回调（`/internal/events/visitor-invite`），演示标准的 Serverless 异步解耦。

### 2.3 端口分配与单入口访问规则

- **后端统一单入口**：两个总装单体（`spring/app_mybatis` 与 `spring/app_jpa`）的 `application.yml` 默认都监听 `${PORT:8080}`——同一进程内同时提供全部 REST 接口（`/api/v1/resume/**`、`/api/v1/visitor/**`、`/api/v1/twin/**`）、云事件回调（`/internal/events/**`）、Swagger UI（`/swagger-ui.html`）以及 Thymeleaf 管理后台（`/admin/**`）。
  - 如果想在本机同时拉起两套单体左右对比，直接给第二套传环境变量 `PORT=8081` 即可，互不冲突；上线云端时自动读取 Cloud Run / FC 3.0 注入的 `PORT`。
- **前端统一单入口**：2 套 React Web 应用统一只认一个构建期环境变量 **`VITE_API_BASE_URL`**（本地开发默认 `http://localhost:8080`，生产构建时由 `uat.yml` 分别注入 GCP Cloud Run 或阿里云 FC 3.0 的入口地址）。

### 2.4 跨模块多对多依赖与协作关系总览

| 上游来源 / 契约层 | 直接依赖或调用它的下游模块（多对多） | 协作机制与边界说明 |
| :--- | :--- | :--- |
| **`spring/lib_common`**（纯 Java 契约） | `spring/lib_config`、全部 8 个 `spring/svc_*`、全部 2 个 `spring/app_*` | 提供跨模块直调接口 `ResumeModuleApi` / `VisitorModuleApi`、不可变 DTO、`ApiResponse`、`ResumeUpdatedLocalEvent` 与 `CloudEventEnvelope`（零 Spring 依赖）。 |
| **`spring/lib_config`**（自动装配基座） | 全部 8 个 `spring/svc_*`、全部 2 个 `spring/app_*` | 通过 `AutoConfiguration.imports` 按条件自动注入全局异常处理、CORS、`@AuditLog` 切面、三档 CloudEvents 适配器、入站令牌守卫与 `@Order(1)` API 安全链。 |
| **`spring/svc_resume_{mybatis,jpa}`** | 同路线 `spring/svc_twin_{vt,r4j}`、`spring/svc_admin_{vendor,vanilla}`、`spring/app_{mybatis,jpa}` | 实现 `ResumeModuleApi` 供同进程零网络直调；写库后清 Redis 缓存并发布进程内 `ResumeUpdatedLocalEvent` 通知数字分身刷新本地知识快照。 |
| **`spring/svc_visitor_{mybatis,jpa}`** | 同路线 `spring/svc_twin_{vt,r4j}`、`spring/svc_admin_{vendor,vanilla}`、`spring/app_{mybatis,jpa}` | 实现 `VisitorModuleApi` 供同进程直调；写库事务提交后（`AFTER_COMMIT`）经 `DomainEventPublisher` 推送访客邀约事件，并暴露 `/internal/events/visitor-invite` 幂等回调端点。 |
| **`react/lib_common` + `react/lib_ui`** | `react/app_zustand`、`react/app_rtk` | `react/lib_common` 负责远程 `fetch` 请求、离线演示数据降级与 5 个纯业务用例；`react/lib_ui` 负责全部纯展示界面与 3D 舞台；两套客户端各自仅切换状态管理与缓存方案。 |
| **`blend/`**（独立个人 3D 肖像工坊） | `react/app_zustand/public/assets/frames` → `react/lib_ui` `FrameSequenceAvatarStage` | 与 `robot/` 零代码耦合；由 `blend/src/blend/avatar/pipeline.py` 产出 96 帧透明 `.webp` 与 `manifest.json` 供前端 3D 序列帧舞台消费。 |
| **`robot/lib_common`**（`robot_common`） | `robot/model`（`robot_model`）、`robot/duckrl`（`duckrl`） | 统一提供 15-DoF MicroDuck 关节顺序、限位、四元数数学与跨环境目录解析；`robot/model` 产出的 `duck.xml`/`scene.xml` 直写 `robot/duckrl/assets/microduck/` 供仿真与训练。 |
| **`infra/{gcp,aliyun}` + `.github/workflows/{put,sit,uat}.yml`** | `spring/app_mybatis`（GCP）、`spring/app_jpa`（阿里云）、2 套 React Web 前端 | Terraform 声明式创建双云托管底座并输出变量清单；`sit.yml` 构建并推送验真单体镜像（`:tree-<12>`）；`uat.yml` 零构建同步至双云并执行 UAT-0 探活与失败自动回退。 |

---

## 三、四项目标准分层设计与调用流程图

### 3.1 Spring Boot 后端分层设计与进程内协作流程

后端采用最清晰、最通用的 **「总装入口 + 4 层业务分层」** 结构。每个业务库的目录直接平铺在根包 `me.eneisyou.jaxp.<module>/` 下，不用套五六层深目录，一眼就能看清职责边界：

```text
外部客户端请求（React Web REST JSON / 管理员浏览器 HTML / HTMX / 原生 fetch / 云事件 Push）
  │
  ▼
[总装入口与双安全链]  spring/app_{mybatis,jpa}（JaxpMybatisApplication / JaxpJpaApplication）
  ├── @Order(1) MonolithApiSecurityAutoConfiguration（放行 /api/**、/actuator/**、/internal/events/**，处理 CORS）
  └── @Order(2) AdminSecurityConfig（守护 /admin/** 登录认证、CSRF 防护、Redis Spring Session）
  │
  ▼
[第 1 层 · 控制层]  controller/  ◀── 使用 ──▶  dto/（接收参数/表单、触发 @Valid 校验）
  │  只负责接请求、校验输入、把结果包装成 ApiResponse JSON 或 Thymeleaf HTML 返回，绝不直接碰数据库
  ▼
[第 2 层 · 服务层]  service/（承载核心业务规则、划定 @Transactional 事务边界、发内存/云事件）
  │  虚拟线程环境下经 context/ 的 Java 25 ScopedValue 传递 traceId；
  │  跨模块同步协作（如 admin / twin 读简历或写访客）直接调 spring/lib_common/.../api/ 的 Java 接口，零 HTTP 开销！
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
底层云托管设施：PostgreSQL 17（resume / visitor / twin 独立 Schema，统一由 db.changelog-master.yml 迁移）
              / Redis 7（业务缓存 + AI 会话 + Spring Session）
              / 双云 Serverless 事件总线（local ↔ GCP Pub/Sub Push ↔ 阿里云 EventBridge）
```

#### 后端标准目录与文件分工全清单

| 所属层次 | 目录位置（`me.eneisyou.jaxp.<module>/` 或 `src/main/resources/`） | 这层用来放什么代码？ | 所在模块 |
| :--- | :--- | :--- | :--- |
| **总装入口层** | `JaxpMybatisApplication.java` / `JaxpJpaApplication.java` + `resources/application.yml` + `resources/db/changelog/db.changelog-master.yml` | 把 4 个对应路线的 `spring/svc_*` 库装进同一个无状态可执行进程，集中配置连接池、Redis、Liquibase 总清册并开启单体 API 安全链。 | `spring/app_mybatis`、`spring/app_jpa` |
| **纯 Java 公共契约** | `api/`、`dto/`、`event/`、`annotation/`、`exception/`、`model/` | 放跨模块直调接口（`ResumeModuleApi`、`VisitorModuleApi`）、共享不可变 DTO、`ResumeUpdatedLocalEvent`、`CloudEventEnvelope`、`@AuditLog`、`ErrorCode`、`ApiResponse`。 | `spring/lib_common` |
| **Spring 自动装配基座** | `autoconfigure/`、`aspect/`、`messaging/`、`properties/`、`aot/`、`web/` | 放 4 组 `@AutoConfiguration`（审计切面、Web/CORS/全局异常、双云 CloudEvents 适配器与入站守卫、按需开启的单体 `@Order(1)` API 安全链）与 GraalVM 白名单。 | `spring/lib_config` |
| **业务库局部配置与上下文** | `config/`、`context/` | 放各自业务域所需的配置类（缓存、Spring Security `@Order(2)` 管理台规则、Spring 7 容错切面顺序）与 Java 25 `ScopedValue` 请求追踪上下文。 | 8 个 `spring/svc_*` 业务库 |
| **定时 / 批处理入口** | `scheduler/` 或 `batch/` | 放 `@Scheduled` 定时任务或批量任务入口，与 `controller/` 同属“外部触发入口”。 | **本项目暂无需定时任务，预留规范位** |
| **第 1 层 · 控制层** | `controller/`、`dto/` | `@RestController` 返回 JSON，`@Controller` 返回 Thymeleaf 页面或碎片；`dto/` 与 `controller/` 平级，方便控制层和服务层共同引用。 | 8 个 `spring/svc_*` 业务库 |
| **第 2 层 · 服务层** | `service/` | 写核心业务判断、划定 `@Transactional` 事务范围、实现 `ResumeModuleApi`/`VisitorModuleApi` 供同进程其他模块直调。 | 8 个 `spring/svc_*` 业务库 |
| **第 3 层 · 能力与集成层** | `manager/`、`event/`、`ai/` | Redis 缓存与会话管理、独立 `REQUIRES_NEW` 审计子事务、事务提交后事件发布与 `/internal/events/**` 入站消费、Spring AI `@Tool` 工具。 | `spring/svc_resume_*`、`spring/svc_visitor_*`、`spring/svc_twin_*` |
| **第 4 层 · 持久化层** | `mapper/`（MyBatis）或 `repository/`（JPA）+ `entity/` | MyBatis 写显式 SQL；JPA 继承 `JpaRepository` 与 JPQL（JPA `@Entity` 严禁贴 `@Data`）。 | `spring/svc_resume_*`、`spring/svc_visitor_*` |
| **资源 · 数据库迁移** | `resources/db/changelog/` | 各业务域的 Liquibase YAML 建表与种子脚本（同域 JPA/MyBatis 共享完全一致的 `logicalFilePath`，由启动入口 `db.changelog-master.yml` 统一汇总执行）。 | `spring/svc_resume_*`、`spring/svc_visitor_*` |
| **资源 · SSR 模板与静态文件** | `resources/templates/{common,auth,dashboard,projects,visitors}/` + `resources/static/{css,js}/` | 按业务拆分的 Thymeleaf 页面与碎片；`vendor` 版用 Tailwind v4 独立 CLI 编译 + 本地 HTMX/Alpine.js（零 WebJars），`vanilla` 版用纯原生 CSS/ES JS。 | `spring/svc_admin_vendor`、`spring/svc_admin_vanilla` |

### 3.2 React 19 + Vite+ 前端四层架构设计（单向数据流 UDF）

前端严格按 **4 层单向依赖** 组织，并由根目录 [`vite.config.js`](../react/vite.config.js) 的 Oxlint `no-restricted-imports` 规则硬拦截越界依赖（等价于后端 Maven Enforcer `bannedDependencies`）：

- **第 1 层 Data（`react/lib_common/src/data/`）**：`model/`（11 个 JSDoc `@typedef` DTO 与规范化纯函数）、`client/`（原生 `fetch` + `AbortSignal.timeout` `JaxpApiClient`）、`local/`（`demoResumeData.js` 本地离线演示常量）、`repository/`（3 大仓储统筹在线请求与断网降级）。
- **第 2 层 Domain（`react/lib_common/src/domain/usecases/`）**：5 个零框架依赖的纯业务用例（加载简历排序、技能筛选、访客表单校验提交、两阶段乐观点赞、AI 数字分身对话编排）。
- **第 3 层 UI（`react/lib_ui/src/`）**：CSS Modules + `tokens.css`、单轴 3D 滚轮控制器（`NarrativeScrollController`）、7 层 Canvas 2.5D 舞台与 `.webp` 序列帧渲染器、悬浮胶囊导航栏、6 个纯展示视图与测试键常量 `JAXP_TEST_IDS`。
- **第 4 层 Application（`react/app_zustand/` & `react/app_rtk/`）**：React Router v8 嵌套布局路由（`/` 与 `/projects/:slug` 切换时左侧 3D 舞台原地保活），分别示范 **TanStack Query v5 + Zustand v5** 与 **Redux Toolkit v2 + RTK Query** 两种日本 SIer / 现代前端主流状态管理方案。

全仓前端源码 **禁止编写 `.ts`/`.tsx`**，全部使用纯 `.js`/`.jsx` + 标准 JSDoc（`/** ... */`），并由 [`tsconfig.json`](../react/tsconfig.json) 配合 TypeScript `7.1.2`（`allowJs`、`checkJs`、`strict`、`noEmit`）进行严格静态类型校验。

### 3.3 Python 双独立项目分层（方案 P-A：个人肖像与机器人彻底解耦）

为避免 `blend/.venv` 与 `robot/.venv` 互相污染且遵循真实业务边界，Python 侧已拆分为 **2 个零代码耦合的独立项目**：
- **`blend/`**（单包 [`blend/pyproject.toml`](../blend/pyproject.toml)）：只服务于个人 3D 肖像渲染与前端 3D 舞台；
- **`robot/`**（`uv` 3 模块工作区 [`robot/pyproject.toml`](../robot/pyproject.toml)）：只服务于 MicroDuck 15-DoF 机器人规格、模型编译与强化学习训练。

```text
【项目 3 · blend/（独立单包，零 robot/ 依赖）】
  blend/src/blend/core/（paths / logging_config / manifest / runtime）
    └──▶ blend/src/blend/avatar/（pipeline / studio）
           └──▶ 96 帧透明 .webp 序列帧 → react/app_zustand/public/assets/frames → React FrameSequenceAvatarStage

【项目 4 · robot/（uv 3 模块工作区，零 blend/ 依赖）】
  robot/lib_common/src/robot_common/（15-DoF 规格 + 四元数数学 + 跨环境路径 + SHA-256 清单）
    ├──▶ robot/model/src/robot_model/（blender_runtime / mjcf / pipeline / cli）
    │      └──▶ duck.xml + scene.xml + manifest.json → robot/duckrl/assets/microduck/
    └──▶ robot/duckrl/src/duckrl/（sim/ 物理体检·VecEnv·奖励 + training/ PPO·三合一导出·Colab CLI）
```

#### Python 四单元标准分层目录全清单

| 所属项目 / 子项目 | 真实源码目录 | 职责说明 | 对应依赖分组与运行环境 |
| :--- | :--- | :--- | :--- |
| **`blend`**（独立单包） | `blend/src/blend/{core,avatar}/` + `blend/src/blend/cli.py` | 个人 3D 胸像清理、黑·青·橙 Cycles Metal GPU 光棚与 96 帧 `.webp` 渲染流水线（内置轻量 `paths.py` / `logging_config.py` / `manifest.py` / `runtime.py`），通过 `jaxp-blend` CLI 调用。 | `--extra blender`（本机 Apple Silicon macOS） |
| **`robot/lib_common`**（`robot_common`） | `robot/lib_common/src/robot_common/` | 15-DoF MicroDuck 唯一规格定义（`microduck_spec.py`）、`(w,x,y,z)` 四元数与重力投影（`math3d.py`）、跨环境目录自动探测（`paths.py`）、SHA-256 资产清单（`asset_manifest.py`）与结构化日志（`logging_config.py`）。 | 基础核心依赖（全环境通用） |
| **`robot/model`**（`robot_model`） | `robot/model/src/robot_model/` | 延迟导入 `bpy` 的外部网格二次加工与凸包碰撞体生成（`blender_runtime.py`）、原生 MuJoCo MJCF 导出（`mjcf.py` / `pipeline.py`），统一通过 `robot-model` CLI 调用。 | 默认零 `bpy` / 可选 `--extra blender` |
| **`robot/duckrl`**（`duckrl`） | `robot/duckrl/src/duckrl/{sim,training}/` + `cli.py` + `assets/microduck/` | MuJoCo 物理模型体检与回放、非对称 Actor-Critic `VecEnv` 与 9 项步态/表情奖励（`sim/`），`rsl_rl` PPO 训练、ONNX / 脱敏假模型 / ESP32 `weights.bin` 三合一导出与 Colab GPU 一键提交（`training/`）。 | `--group ci`（CPU 体检） / `--extra train` / Colab CLI |

---

## 四、控制变量对照地图与工程治理速查

### 4.1 同业务多技术路线对照学习表

建议在 IDE 里**左右分屏**打开下面任意一组对照模块——同一组模块的业务功能和对外契约 100% 一致，你看到的差异全部来自技术选型本身：

| 对照维度 | 路线 A（真实生产写法） | 路线 B / C（真实生产写法） |
| :--- | :--- | :--- |
| **模块化单体总装与双云部署** | **`spring/app_mybatis`**（[`JaxpMybatisApplication.java`](../spring/app_mybatis/src/main/java/me/eneisyou/jaxp/app_mybatis/JaxpMybatisApplication.java)）：装配 `resume_mybatis + visitor_mybatis + twin_vt + admin_vendor` → 镜像 `jaxp-mybatis` → **GCP Cloud Run** | **`spring/app_jpa`**（[`JaxpJpaApplication.java`](../spring/app_jpa/src/main/java/me/eneisyou/jaxp/app_jpa/JaxpJpaApplication.java)）：装配 `resume_jpa + visitor_jpa + twin_r4j + admin_vanilla` → 镜像 `jaxp-jpa` → **阿里云 FC 3.0** |
| **简历域持久层** | **`spring/svc_resume_mybatis`**：纯 MyBatis 4.0.1 + 手写 `WHERE version = #{version}` 乐观锁 + `<script>` 动态 SQL（[`ResumeMybatisService.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java)） | **`spring/svc_resume_jpa`**：纯 Spring Data JPA + Hibernate `@Version` 自动乐观锁 + JPQL 聚合统计（[`ResumeJpaService.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java)） |
| **访客域持久层 + 事务全景** | **`spring/svc_visitor_mybatis`**：纯 MyBatis + 虚拟线程 + `ScopedValue` + `@Transactional` 全景 + 原子 SQL 点赞（[`VisitorService.java`](../spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java)） | **`spring/svc_visitor_jpa`**：纯 JPA + 虚拟线程 + `ScopedValue` + 等价事务全景 + `@Modifying` 原子点赞（[`VisitorService.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java)） |
| **并发模型与容错方案** | **`spring/svc_twin_vt`**：**Java 25 虚拟线程 + `ScopedValue`** + **Spring 7 `@Retryable`/`@ConcurrencyLimit`** + Resilience4j `@CircuitBreaker`（[`TwinResilienceConfig.java`](../spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/config/TwinResilienceConfig.java)） | **`spring/svc_twin_r4j`**：平台线程池 + **Resilience4j 完整四件套**（`@CircuitBreaker`/`@Retry`/`@RateLimiter`/`@Bulkhead`）（[`TwinKnowledgeService.java`](../spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinKnowledgeService.java)） |
| **Redis 两种主流生产用法** | **声明式 Spring Cache**：[`ResumeCacheManager.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/manager/ResumeCacheManager.java)（`@Cacheable`/`@CacheEvict` 缓存整包简历） | **命令式 `StringRedisTemplate`**：[`TwinSessionManager.java`](../spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/manager/TwinSessionManager.java)（规范键 `twin:session:<id>` + Jackson 3 可读 JSON + 30 分钟滑动过期）；另有 Spring Session 共享管理台登录态 |
| **Thymeleaf SSR 后台前端** | **`spring/svc_admin_vendor`**：Tailwind v4 独立 CLI + 本地 `static/js/vendor/{htmx,alpine}.min.js`（零 WebJars，见 [`common/head.html`](../spring/svc_admin_vendor/src/main/resources/templates/common/head.html)） | **`spring/svc_admin_vanilla`**：完全对称的模板碎片 + 纯原生模块化 CSS + 原生 ES JS（`fetch` + CSRF Header + `<dialog>`，见 [`common/head.html`](../spring/svc_admin_vanilla/src/main/resources/templates/common/head.html)） |
| **React 状态管理与服务端缓存路线** | **`react/app_zustand`**：React Router v8 + **TanStack Query v5 + Zustand v5**（[`portfolioQueries.js`](../react/app_zustand/src/state/queries/portfolioQueries.js)、[`uiStore.js`](../react/app_zustand/src/state/stores/uiStore.js)） | **`react/app_rtk`**：React Router v8 + **Redux Toolkit v2 + RTK Query**（[`jaxpApi.js`](../react/app_rtk/src/state/api/jaxpApi.js)、[`store.js`](../react/app_rtk/src/state/store.js)） |
| **Java 25 新语法 vs Lombok** | **Java 25 原生替代**：`record` 替代 `@Value`、`final var`/`var` 替代 `val`、`try-with-resources` 替代 `@Cleanup`（[`ResumeContracts.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java)） | **Lombok 依然好用的主力**：`@RequiredArgsConstructor`、`@Slf4j`、JPA 专用 `@Getter`/`@Setter`/`@EqualsAndHashCode(onlyExplicitlyIncluded = true)`/`@ToString(exclude = ...)`（[`VisitorMessageEntity.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/entity/VisitorMessageEntity.java)） |
| **容器镜像构建** | **Buildpacks 默认方案**：根 [`pom.xml`](../spring/pom.xml) + `spring/app_{mybatis,jpa}/pom.xml`（`spring-boot:build-image`，默认精简 JVM 25，`-Pnative` 可切原生）+ [`sit.yml`](../.github/workflows/sit.yml) | **备选多阶段 Dockerfile**：[`docker/Dockerfile.jvm`](../docker/Dockerfile.jvm) & [`docker/Dockerfile.native`](../docker/Dockerfile.native) |

### 4.2 工程治理、双云事件、Terraform IaC 与三流水线 CICD 速查

> **DRY 文档原则**：本节用大白话讲清全局机制和协作边界，每个配置项的逐行原理解释都在对应源码和脚本里，点链接就能直接看。

| 工程专题 | 核心设计机制（大白话速览） | 源码 / 配置注释直达 |
| :--- | :--- | :--- |
| **Maven 3.10.3 单一父工程**<br>（根 `pom.xml` + `.mvn/`） | 把原本分散的构建规矩与版本号全部收拢到`spring/` 根 [`spring/pom.xml`](../spring/pom.xml)（继承 `spring-boot-starter-parent:4.2.0`），通过 Maven Wrapper `3.3.4`（`only-script`）锁定 Maven `3.10.3`，[`.mvn/jvm.config`](../spring/.mvn/jvm.config) 调优堆内存与 UTF-8 编码。 | 根聚合/父工程：[`pom.xml`](../spring/pom.xml)<br>Wrapper 配置：[`.mvn/wrapper/maven-wrapper.properties`](../spring/.mvn/wrapper/maven-wrapper.properties)<br>JVM 参数：[`.mvn/jvm.config`](../spring/.mvn/jvm.config) |
| **双云 Serverless 异步事件**<br>（六边形端口 + CloudEvents 1.0） | 进程内同步调用全走 Java 接口直调；仅访客邀约慢异步事件（`me.eneisyou.visitor.invite.created`）保留云事件总线。同一份镜像零改代码，靠环境变量 `MESSAGING_PROVIDER` 在 `local` / `gcp-pubsub` / `aliyun-eventbridge` 间切换，入站走 `/internal/events/visitor-invite`（`EventPushGuard` 令牌验真 + `eventId` 幂等防重）。 | 端口：[`DomainEventPublisher.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/DomainEventPublisher.java)<br>装配：[`CloudMessagingAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java)<br>适配器：[`LocalDomainEventPublisher.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/LocalDomainEventPublisher.java) / [`GcpPubSubRestEventPublisher.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/GcpPubSubRestEventPublisher.java) / [`AliyunEventBridgeHttpEventPublisher.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/AliyunEventBridgeHttpEventPublisher.java)<br>入站解码：[`CloudEventPushDecoder.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/CloudEventPushDecoder.java) |
| **双分支 × 三对称流水线**<br>（`dev → PR main`，`dev` 长期复用） | • **`put.yml`**（`dev` push/PR）：**0 Docker 容器**极速纯 PUT（四项目 20 单元静态检查 + 单测 + 覆盖率 + 双单体 AOT + 前端 Vite+ 检查/TS7/Vitest/构建预检 + 双 Python Ruff/覆盖率 + Terraform 语法）→ 盖 **`PUT Gate`**；<br>• **`sit.yml`**（`dev → main` PR）：**完整 SIT**（ITa + ITb + 双并行真容器 E2E：`mybatis` 配 `vendor`/`react/app_zustand`，`jpa` 配 `vanilla`/`react/app_rtk`）→ 全绿后**仅推 2 个单体镜像**（`:tree-<12>` & `:sha-<7>`，绝不推测试辅助镜像、绝不动 `:latest`）至 GHCR → 盖 **`SIT Gate`**；<br>• **`uat.yml`**（PR Merge 合入 `main`，**零构建**）：原子预检 `:tree-<12>`（缺则立刻报错退出）→ 补挂 `:sha-<main7>` → 双云 1:1 部署 + UAT-0 探活 → 失败自动秒切旧版/占位镜像并**仅在正常发版失败时清理双云与 GHCR 坏镜像**（`workflow_dispatch` 手动回滚/前进绝不删任何已上传镜像）→ 全绿后推进 `:latest` 并盖 **`UAT Gate`**；版本 Release 由站主在 GitHub 网页纯手工发布。 | PUT 门禁：[`.github/workflows/put.yml`](../.github/workflows/put.yml)<br>SIT 集成与推镜像：[`.github/workflows/sit.yml`](../.github/workflows/sit.yml)<br>UAT 晋升发布与自动回退：[`.github/workflows/uat.yml`](../.github/workflows/uat.yml) |
| **双云 Terraform IaC 编排**<br>（GCP Cloud Run ↔ 阿里云 FC 3.0） | `infra/gcp/` 与 `infra/aliyun/` 独立 State 互不阻塞，声明式创建 GAR/ACR、单容器 `jaxp-mybatis` / `jaxp-jpa`、托管 PostgreSQL/Redis 开关、Pub/Sub / EventBridge、GCS/OSS + CDN 与 OIDC/IAM（含 GCP 仓库级 `repoAdmin` 支持正常发版失败清理坏镜像）；靠 `lifecycle { ignore_changes }` 与 `uat.yml` 零冲突协作，`outputs.tf` 一键输出 GitHub Variables 清单。 | 谷歌云：[`infra/gcp/services.tf`](../infra/gcp/services.tf) / [`network_and_data.tf`](../infra/gcp/network_and_data.tf) / [`messaging.tf`](../infra/gcp/messaging.tf) / [`frontend_cdn.tf`](../infra/gcp/frontend_cdn.tf) / [`outputs.tf`](../infra/gcp/outputs.tf)<br>阿里云：[`infra/aliyun/services.tf`](../infra/aliyun/services.tf) / [`network_and_data.tf`](../infra/aliyun/network_and_data.tf) / [`messaging.tf`](../infra/aliyun/messaging.tf) / [`frontend_cdn.tf`](../infra/aliyun/frontend_cdn.tf) / [`outputs.tf`](../infra/aliyun/outputs.tf) |
| **React Web 双云源站与 Vite 3 档 CDN 缓存**<br>（GCS/OSS 源站 ↔ Cloud/Aliyun CDN） | 静态构建产物（`dist/`）由 `uat.yml` 按 Vite 三档 `Cache-Control`（`dist/assets/*` 哈希资源 `max-age=31536000, immutable`、其他静态文件 30 天缓存、入口 `index.html` 禁用缓存）零中断顺序同步到 GCS / OSS，再刷新双云 CDN；React Router SPA 404 回退到 `index.html` 已由双云 Terraform 配好。 | 同步脚本：[`.github/workflows/uat.yml`](../.github/workflows/uat.yml)（`deploy-frontend-gcp` / `deploy-frontend-aliyun`）<br>源站与 SPA 回退 IaC：[`infra/gcp/frontend_cdn.tf`](../infra/gcp/frontend_cdn.tf) / [`infra/aliyun/frontend_cdn.tf`](../infra/aliyun/frontend_cdn.tf) |
| **后端与前端测试金字塔**<br>（UT ↔ ITa/ITb ↔ 真容器 E2E） | • **后端**：`vmodel/d_put/` 与 `vmodel/e_sit/` 下按命名拆分——`*Test.java` 由 Surefire 跑零 Docker 秒级单测，`*IT.java` 由 Failsafe 跑真容器/Playwright 集成测试（分单域 ITa 与双单体全栈 ITb）；`docker-compose.yml`（`jaxp-net` + `docker/postgres/init-schemas.sql`）仅用于 SIT 真容器 E2E 与按需本地预览，生产绝不自建数据库容器。<br>• **前端**：`JAXP_TEST_IDS`（`data-testid`）与页面文案解耦；`put.yml` 校验 `vp check`、`npm run typecheck`、`npm run test:coverage`（Vitest 5 + V8）与 `npm run build`；`sit.yml` 跑 `@playwright/test` 真 Chromium 在线 E2E（严格断言禁止离线假绿）。 | 后端双单体全栈 ITb：[`MybatisMonolithFullStackIT.java`](../spring/app_mybatis/vmodel/e_sit/java/me/eneisyou/jaxp/app_mybatis/MybatisMonolithFullStackIT.java) / [`JpaMonolithFullStackIT.java`](../spring/app_jpa/vmodel/e_sit/java/me/eneisyou/jaxp/app_jpa/JpaMonolithFullStackIT.java)<br>Playwright IT：[`AdminVendorPlaywrightIT.java`](../spring/svc_admin_vendor/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorPlaywrightIT.java) / [`AdminVanillaPlaywrightIT.java`](../spring/svc_admin_vanilla/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vanilla/AdminVanillaPlaywrightIT.java)<br>本地与 SIT 容器编排：[`docker-compose.yml`](../docker-compose.yml) / [`init-schemas.sql`](../docker/postgres/init-schemas.sql)<br>前端测试键与 E2E：[`jaxpTestIds.js`](../react/lib_ui/src/testing/jaxpTestIds.js) / [`portfolio.e2e.spec.js`](../react/app_zustand/vmodel/e_sit/portfolio.e2e.spec.js) |

---

## 五、从零贯通全栈的源码阅读路线图

如果你是第一次打开本仓库，推荐按下面 **7 站顺序** 阅读，每一站都和上一站环环相扣：

1. **第 1 站 · 工程总控、双云基建与公共底座**：[`pom.xml`](../spring/pom.xml) → [`.mvn/wrapper/maven-wrapper.properties`](../spring/.mvn/wrapper/maven-wrapper.properties) → [`JaxpMybatisApplication.java`](../spring/app_mybatis/src/main/java/me/eneisyou/jaxp/app_mybatis/JaxpMybatisApplication.java) & [`JaxpJpaApplication.java`](../spring/app_jpa/src/main/java/me/eneisyou/jaxp/app_jpa/JaxpJpaApplication.java) → [`ResumeModuleApi.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java) & [`VisitorModuleApi.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java) → [`MonolithApiSecurityAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java) → [`CloudMessagingAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java) → [`.github/workflows/put.yml`](../.github/workflows/put.yml) / [`sit.yml`](../.github/workflows/sit.yml) / [`uat.yml`](../.github/workflows/uat.yml)
2. **第 2 站 · 持久层 1:1 对比（简历双域库）**：左右分屏打开 [`spring/svc_resume_mybatis/.../ProjectMapper.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/ProjectMapper.java) & [`SkillMapper.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/SkillMapper.java) 对比 [`spring/svc_resume_jpa/.../ProjectEntity.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProjectEntity.java) & [`SkillRepository.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/repository/SkillRepository.java)
3. **第 3 站 · 虚拟线程、事务全景与双云 CloudEvents（访客双域库）**：[`VisitorTraceContext.java`](../spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/context/VisitorTraceContext.java) → [`VisitorAuditManager.java`](../spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/manager/VisitorAuditManager.java)（独立 `REQUIRES_NEW` 事务）→ [`VisitorService.java`](../spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java) → [`VisitorEventPublisher.java`](../spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPublisher.java)（`AFTER_COMMIT` 防假消息）→ [`VisitorEventPushController.java`](../spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPushController.java)（HTTP Push 幂等消费）→ 对比 [`spring/svc_visitor_jpa/.../ProjectStatsRepository.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/repository/ProjectStatsRepository.java)
4. **第 4 站 · 容错切面顺序与 `StringRedisTemplate`（AI 分身双域库）**：左右分屏对比 [`spring/svc_twin_vt/.../TwinResilienceConfig.java`](../spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/config/TwinResilienceConfig.java) & [`TwinSessionManager.java`](../spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/manager/TwinSessionManager.java) vs [`spring/svc_twin_r4j/.../TwinChatService.java`](../spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java) & [`TwinKnowledgeService.java`](../spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinKnowledgeService.java)
5. **第 5 站 · Thymeleaf SSR 双路线与 Playwright 浏览器验收（管理后台双域库）**：对比 [`spring/svc_admin_vendor/pom.xml`](../spring/svc_admin_vendor/pom.xml) + [`visitors/visitor-row.html`](../spring/svc_admin_vendor/src/main/resources/templates/visitors/visitor-row.html) + [`AdminVendorPlaywrightIT.java`](../spring/svc_admin_vendor/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorPlaywrightIT.java) vs [`spring/svc_admin_vanilla/.../visitor-actions.js`](../spring/svc_admin_vanilla/src/main/resources/static/js/visitor-actions.js) + [`AdminVanillaPlaywrightIT.java`](../spring/svc_admin_vanilla/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vanilla/AdminVanillaPlaywrightIT.java)
6. **第 6 站 · 前端 Data/Domain 层、共享 3D 舞台与双状态方案对照**：[`demoResumeData.js`](../react/lib_common/src/data/local/demoResumeData.js) → [`jaxpApiClient.js`](../react/lib_common/src/data/client/jaxpApiClient.js) → [`PortfolioShellView.jsx`](../react/lib_ui/src/views/PortfolioShellView.jsx) → 并排打开两套应用的 [`portfolioQueries.js`](../react/app_zustand/src/state/queries/portfolioQueries.js) / [`uiStore.js`](../react/app_zustand/src/state/stores/uiStore.js) 与 [`jaxpApi.js`](../react/app_rtk/src/state/api/jaxpApi.js) / [`store.js`](../react/app_rtk/src/state/store.js) 以及 [`portfolio.e2e.spec.js`](../react/app_zustand/vmodel/e_sit/portfolio.e2e.spec.js)
7. **第 7 站 · 双独立 Python 项目（肖像渲染工坊与双足强化学习）**：[`blend/pyproject.toml`](../blend/pyproject.toml) → [`blend/src/blend/core/paths.py`](../blend/src/blend/core/paths.py) & [`blend/src/blend/avatar/pipeline.py`](../blend/src/blend/avatar/pipeline.py)；[`robot/pyproject.toml`](../robot/pyproject.toml) → [`robot/lib_common/src/robot_common/paths.py`](../robot/lib_common/src/robot_common/paths.py) & [`microduck_spec.py`](../robot/lib_common/src/robot_common/microduck_spec.py) → [`robot/model/src/robot_model/mjcf.py`](../robot/model/src/robot_model/mjcf.py) → [`robot/duckrl/src/duckrl/sim/vec_env.py`](../robot/duckrl/src/duckrl/sim/vec_env.py) & [`training/export.py`](../robot/duckrl/src/duckrl/training/export.py)

---

## 六、全仓注解与 React 组件速查索引

> 本章按全仓实际源码精确扫描核对，按出现频次从高到低排列，**每一个注解和组件都可直接点进真实源码阅读详细大白话说明**。

### 6.1 Java 25 与 Spring Boot 4 全量注解索引（共 120 个不重复注解）

| 注解 | 频次 | 核心作用（大白话速览） | 源码直达 |
| :--- | :---: | :--- | :--- |
| `@DisplayName` | 138 | 给测试用例起一句通俗的中文标题，报告里一眼看懂测了什么 | [`ApiResponseTest.java`](../spring/lib_common/vmodel/d_put/java/me/eneisyou/jaxp/lib_common/ApiResponseTest.java) ||
| `@Test` | 138 | JUnit 5 标记一个可以独立运行的自动化测试方法 | [`ApiResponseTest.java`](../spring/lib_common/vmodel/d_put/java/me/eneisyou/jaxp/lib_common/ApiResponseTest.java) ||
| `@Size` | 82 | 检查字符串长度或集合元素个数落在允许的最小和最大范围内 | [`ProfileForm.java`](../spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/dto/ProfileForm.java) ||
| `@Transactional` | 57 | 为方法划定数据库事务范围（支持 `readOnly`、`rollbackFor` 与 `REQUIRES_NEW` 独立子事务） | [`VisitorService.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java) ||
| `@Column` | 53 | 指定 JPA 实体字段对应数据库里的哪一列、是否允许为空及最大长度 | [`ProjectEntity.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProjectEntity.java) ||
| `@Autowired` | 52 | 让 Spring 从容器里按类型注入所需对象（业务代码首选构造器注入，本注解主要用于测试类与多构造器指定主入口） | [`TwinSessionManager.java`](../spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/manager/TwinSessionManager.java) ||
| `@Operation` | 48 | OpenAPI / Swagger 写明单个接口的用途摘要，供双总装启动后自动生成在线调试文档 | [`ResumeController.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java) ||
| `@AuditLog` | 38 | 本项目自定义审计注解，由 `spring/lib_config` 切面自动记录业务耗时与成功/失败状态 | [`AuditLog.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/annotation/AuditLog.java) ||
| `@NotBlank` | 38 | 检查字符串不能为 `null`、空串或纯空格 | [`UpsertProfileRequest.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProfileRequest.java) ||
| `@GetMapping` | 34 | 处理指定路径的 HTTP GET 只读查询请求 | [`ResumeController.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java) ||
| `@PathVariable` | 32 | 把网址路径里的动态占位符（如 `{slug}`、`{id}`）取出来传给方法参数 | [`ResumeController.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java) ||
| `@Override` | 30 | 让编译器核对当前方法准确实现了父接口（如 `ResumeModuleApi`）或覆写了父类方法 | [`ResumeJpaService.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java) ||
| `@PostMapping` | 30 | 处理指定路径的 HTTP POST 新增或表单提交请求 | [`VisitorController.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/controller/VisitorController.java) ||
| `@JsonProperty` | 29 | 指定 Jackson 读写 JSON 的精确键名（把 Java 驼峰名对齐前端蛇形键名） | [`ResumeContracts.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java) ||
| `@Param` | 29 | 给 SQL 里的命名参数起名字（注意区分 MyBatis 与 Spring Data JPA 两个不同导包） | [`SkillMapper.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/SkillMapper.java) / [`ProjectRepository.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/repository/ProjectRepository.java) ||
| `@RequiredArgsConstructor` | 26 | Lombok 为所有 `final` 字段生成构造器，配合 Spring 实现推荐的不可变构造器注入 | [`ResumeJpaService.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java) ||
| `@Select` | 24 | MyBatis 在 Mapper 接口方法上直接写查询 SQL（支持 `<script>` 动态条件拼接） | [`SkillMapper.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/SkillMapper.java) ||
| `@SpringBootTest` | 24 | 在测试中启动完整 Spring Boot 容器，验证真实代理切面、事务与模块化单体装配 | [`MybatisMonolithWiringTest.java`](../spring/app_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/app_mybatis/MybatisMonolithWiringTest.java) ||
| `@Slf4j` | 23 | Lombok 编译期自动生成 SLF4J 日志字段 `log`，省去手写 `LoggerFactory.getLogger(...)` | [`AuditAspect.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java) ||
| `@Valid` | 18 | 参数进入方法前自动触发全部校验注解，不通过则拦截返回 400 或写入 `BindingResult` | [`ResumeController.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java) ||
| `@WithMockUser` | 18 | 在安全测试中直接模拟已登录账号与角色，不必每次先走表单登录 | [`AdminVendorSecurityTest.java`](../spring/svc_admin_vendor/vmodel/d_put/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorSecurityTest.java) ||
| `@Bean` | 16 | 在配置类里把方法返回的对象注册进 Spring 容器供其他类注入使用 | [`WebCommonAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/WebCommonAutoConfiguration.java) ||
| `@MockitoBean` | 16 | Spring Boot 4 官方测试替换容器 Bean 的 Mock 注解（取代旧版 `@MockBean`） | [`AdminVendorSecurityTest.java`](../spring/svc_admin_vendor/vmodel/d_put/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorSecurityTest.java) ||
| `@RequestBody` | 16 | 用 Jackson 3 把 HTTP 请求体里的 JSON 自动反序列化成 Java 对象 | [`ResumeController.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java) ||
| `@RequestMapping` | 14 | 给整个 Controller 类统一加上 URL 路径前缀 | [`ResumeController.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java) ||
| `@Getter` | 13 | Lombok 自动生成全部字段的读取方法（JPA 实体和枚举类的安全首选） | [`VisitorMessageEntity.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/entity/VisitorMessageEntity.java) ||
| `@BeforeEach` | 12 | JUnit 5 在每条测试方法开跑前执行前置准备或状态清理 | [`AdminVendorSecurityTest.java`](../spring/svc_admin_vendor/vmodel/d_put/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorSecurityTest.java) ||
| `@ActiveProfiles` | 11 | 让测试类强制启用 `test` 配置（如切换到 H2 内存数据库，不碰真实库） | [`VisitorServiceTest.java`](../spring/svc_visitor_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_jpa/VisitorServiceTest.java) ||
| `@Setter` | 11 | Lombok 为可变字段生成修改方法（用于 JPA 实体和 Thymeleaf 表单对象） | [`ProjectEntity.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProjectEntity.java) ||
| `@SuppressWarnings` | 11 | 在已确认类型安全的泛型解码或测试 Mock 处屏蔽编译器冗余告警 | [`CloudEventPushDecoder.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/CloudEventPushDecoder.java) ||
| `@Component` | 10 | 把辅助组件（缓存管理、事件发布器、AI 工具）注册为 Spring Bean | [`ResumeCacheManager.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/manager/ResumeCacheManager.java) ||
| `@Configuration` | 10 | 声明一个 Spring Java 配置类，集中定义内部 `@Bean` 与开关 | [`AdminSecurityConfig.java`](../spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/config/AdminSecurityConfig.java) ||
| `@Container` | 10 | 声明需要由 Testcontainers 自动启停的真实 PostgreSQL 17 或 Redis 7 容器 | [`MybatisMonolithFullStackIT.java`](../spring/app_mybatis/vmodel/e_sit/java/me/eneisyou/jaxp/app_mybatis/MybatisMonolithFullStackIT.java) ||
| `@Service` | 10 | 标记核心业务服务层组件并交给 Spring 容器管理与代理增强 | [`ResumeJpaService.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java) ||
| `@SpringBootApplication` | 10 | 标记模块化单体启动入口类（`JaxpMybatisApplication`、`JaxpJpaApplication`）及各业务库独立测试启动类 | [`JaxpMybatisApplication.java`](../spring/app_mybatis/src/main/java/me/eneisyou/jaxp/app_mybatis/JaxpMybatisApplication.java) ||
| `@ToolParam` | 10 | Spring AI 2.0 为大模型工具参数补充中文含义，自动生成函数调用 JSON Schema | [`TwinResumeAiTools.java`](../spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/ai/TwinResumeAiTools.java) ||
| `@ConditionalOnMissingBean` | 9 | 只有应用自己没提供同类 Bean 时，公共自动配置库才注册默认兜底实现 | [`AuditAopAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/AuditAopAutoConfiguration.java) ||
| `@Retryable` | 9 | Spring Framework 7 原生免第三方依赖自动重试（指数退避加抖动，只用于幂等读操作） | [`AdminGatewayService.java`](../spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java) ||
| `@AllArgsConstructor` | 8 | Lombok 生成全参构造器，常与 `@Builder` 和 `@NoArgsConstructor` 配合使用 | [`SkillEntity.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/SkillEntity.java) ||
| `@Builder` | 8 | Lombok 生成链式建造者 API，避免多字段构造器传错参数顺序 | [`PageQuery.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/PageQuery.java) ||
| `@Controller` | 8 | 声明服务端网页控制器，返回逻辑模板名交给 Thymeleaf 渲染 HTML | [`VisitorAdminController.java`](../spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/VisitorAdminController.java) ||
| `@Data` | 8 | Lombok 一键生成 Getter/Setter/equals/hashCode/toString（仅用于纯 POJO、MyBatis 实体或表单，严禁贴在 JPA `@Entity` 上） | [`SkillEntity.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/SkillEntity.java) ||
| `@NoArgsConstructor` | 8 | Lombok 生成无参构造器，供框架通过反射实例化后逐个填值 | [`SkillEntity.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/SkillEntity.java) ||
| `@RequestParam` | 8 | 读取网址问号后面的查询参数（例如 `?category=Backend`） | [`ResumeController.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java) ||
| `@RestController` | 8 | 组合了 `@Controller` 与 `@ResponseBody`，返回值直接序列化为 JSON 写回响应体 | [`ResumeController.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java) ||
| `@Testcontainers` | 8 | JUnit 5 在 `*IT.java` 中强制拉起并清理真实 Docker 容器（确保 CI 永不静默假绿） | [`ResumeJpaSystemIT.java`](../spring/svc_resume_jpa/vmodel/e_sit/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaSystemIT.java) ||
| `@ToString` | 8 | Lombok 生成日志输出方法，可用 `exclude` 屏蔽手机号、邮箱等隐私字段 | [`VisitorMessageEntity.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/entity/VisitorMessageEntity.java) ||
| `@Value` | 8 | 从 `application.yml` 或环境变量读取配置值并填进参数或字段（支持冒号写默认值） | [`VisitorService.java`](../spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java) ||
| `@Builder.Default` | 7 | 让 Lombok `@Builder` 保留字段上写的默认初始值，不被重置成 `0` 或 `null` | [`PageQuery.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/PageQuery.java) ||
| `@Entity` | 7 | 标记该类是交给 Hibernate 管理的 JPA 数据库表实体 | [`ProjectEntity.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProjectEntity.java) ||
| `@EqualsAndHashCode` | 7 | 搭配 `onlyExplicitlyIncluded = true` 让 JPA 实体只按主键判断相等 | [`VisitorMessageEntity.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/entity/VisitorMessageEntity.java) ||
| `@EqualsAndHashCode.Include` | 7 | 把主键 `id` 单独加入 `equals`/`hashCode` 比较白名单 | [`VisitorMessageEntity.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/entity/VisitorMessageEntity.java) ||
| `@GeneratedValue` | 7 | 声明主键由数据库自增列（`IDENTITY`）自动分配 | [`ProjectEntity.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProjectEntity.java) ||
| `@Id` | 7 | 声明 JPA 实体对应的数据库主键列 | [`ProjectEntity.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProjectEntity.java) ||
| `@Insert` | 7 | MyBatis 在接口方法上直接声明插入数据的 `INSERT` 语句 | [`SkillMapper.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/SkillMapper.java) ||
| `@Mapper` | 7 | 告诉 MyBatis 扫描该接口并在启动时自动生成执行 SQL 的代理实现 | [`ProjectMapper.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/ProjectMapper.java) ||
| `@Options` | 7 | 让 MyBatis 插入完成后把数据库生成的自增主键自动填回实体 `id` 字段 | [`SkillMapper.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/SkillMapper.java) ||
| `@Table` | 7 | 明确指定 JPA 实体对应的物理表名与所属 Schema（如 `schema = "resume"`） | [`ProjectEntity.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProjectEntity.java) ||
| `@AutoConfigureMockMvc` | 6 | 自动装配 `MockMvc`，不用开真实端口就能模拟完整 HTTP 请求与安全过滤链 | [`ResumeJpaControllerTest.java`](../spring/svc_resume_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaControllerTest.java) ||
| `@DeleteMapping` | 6 | 处理 HTTP DELETE 删除资源请求 | [`ResumeController.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java) ||
| `@JsonAlias` | 6 | 让 Jackson 反序列化时同时兼容蛇形与驼峰多个输入字段名 | [`CreateVisitorMessageRequest.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/dto/CreateVisitorMessageRequest.java) ||
| `@PutMapping` | 6 | 处理 HTTP PUT 幂等全量更新请求 | [`ResumeController.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java) ||
| `@ServiceConnection` | 6 | Spring Boot 4 自动把测试容器的随机端口与账号密码注入数据源，免手写测试库地址 | [`ResumeJpaSystemIT.java`](../spring/svc_resume_jpa/vmodel/e_sit/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaSystemIT.java) ||
| `@Tag` | 6 | 在 Swagger UI 文档里把同一个 Controller 下的接口归入一个分组标题 | [`VisitorController.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/controller/VisitorController.java) ||
| `@Tool` | 6 | Spring AI 2.0 把普通 Java 方法暴露给大模型作为可自主调用的工具函数 | [`TwinResumeAiTools.java`](../spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/ai/TwinResumeAiTools.java) ||
| `@Update` | 6 | MyBatis 在接口方法上直接写修改数据的 `UPDATE` 语句（含手写乐观锁与原子点赞） | [`ProjectMapper.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/ProjectMapper.java) ||
| `@ConcurrencyLimit` | 5 | Spring 7 原生并发限流，配合虚拟线程防止高并发瞬间打满下游数据库连接池 | [`TwinChatService.java`](../spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinChatService.java) ||
| `@ConditionalOnProperty` | 5 | 按配置开关条件装配实现 Bean（如 `MESSAGING_PROVIDER` 切双云、`monolith-security.enabled` 启安全链） | [`CloudMessagingAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java) ||
| `@EnableResilientMethods` | 5 | 开启 Spring Framework 7 原生容错注解（`@Retryable`/`@ConcurrencyLimit`）拦截支持 | [`TwinResilienceConfig.java`](../spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/config/TwinResilienceConfig.java) ||
| `@Query` | 5 | 在 JPA Repository 上手写 JPQL 实现复杂模糊检索、分组统计或原子更新 | [`SkillRepository.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/repository/SkillRepository.java) ||
| `@ResponseBody` | 5 | 在网页 `@Controller` 里让个别方法直接输出 JSON 或空响应体（供原生 `fetch` 或 HTMX 使用） | [`VisitorAdminController.java`](../spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/VisitorAdminController.java) ||
| `@AutoConfiguration` | 4 | Spring Boot 4 自动配置类标记（登记在 `AutoConfiguration.imports` 中自动加载） | [`WebCommonAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/WebCommonAutoConfiguration.java) ||
| `@Delete` | 4 | MyBatis 在接口方法上直接声明删除数据的 `DELETE` 语句 | [`SkillMapper.java`](../spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/SkillMapper.java) ||
| `@DynamicPropertySource` | 4 | 在集成测试启动前动态把 Testcontainers 随机分配的 Redis 地址等属性注入 Spring 环境 | [`TwinVtRedisIT.java`](../spring/svc_twin_vt/vmodel/e_sit/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtRedisIT.java) ||
| `@Email` | 4 | 检查字符串必须符合合法电子邮箱格式 | [`UpsertProfileRequest.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProfileRequest.java) ||
| `@ExceptionHandler` | 4 | 告诉全局异常处理器专门接住哪一种异常并转成统一错误响应 | [`GlobalExceptionHandler.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java) ||
| `@Min` | 4 | 检查数值字段不能小于指定下限 | [`UpsertSkillRequest.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertSkillRequest.java) ||
| `@Mock` | 4 | Mockito 为纯单元测试创建隔离替身对象，不启动 Spring 容器 | [`TwinR4jChatServiceTest.java`](../spring/svc_twin_r4j/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jChatServiceTest.java) ||
| `@ModelAttribute` | 4 | 把 HTML 表单提交的一组字段自动组装进 Java 表单对象 | [`ResumeAdminController.java`](../spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/ResumeAdminController.java) ||
| `@Pattern` | 4 | 用正则表达式检查字符串格式（如项目短标识 `slug` 只允许小写字母、数字和短横线） | [`UpsertProjectRequest.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProjectRequest.java) ||
| `@ConditionalOnClass` | 3 | 只有 classpath 里真的引入了对应框架类（如 AspectJ / Security）时才激活自动配置 | [`AuditAopAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/AuditAopAutoConfiguration.java) ||
| `@EnableConfigurationProperties` | 3 | 显式启用强类型配置属性类并注册进 Spring 容器 | [`CloudMessagingAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java) ||
| `@EnableWebSecurity` | 3 | 启用 Spring Security 7 Web 安全过滤链以生效自定义登录与 CSRF 防护规则 | [`AdminSecurityConfig.java`](../spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/config/AdminSecurityConfig.java) ||
| `@Max` | 3 | 检查数值字段不能大于指定上限 | [`UpsertSkillRequest.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertSkillRequest.java) ||
| `@Order` | 3 | 排定多条 Spring Security `SecurityFilterChain` 的匹配优先级（`@Order(1)` 管 API，`@Order(2)` 管管理台） | [`MonolithApiSecurityAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java) ||
| `@AfterAll` | 2 | JUnit 5 在整个测试类结束后执行一次资源清理（如关闭 Chromium 进程） | [`AdminVendorPlaywrightIT.java`](../spring/svc_admin_vendor/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorPlaywrightIT.java) ||
| `@Async` | 2 | 把发通知等耗时副操作放到后台线程异步执行，不拖慢主接口响应 | [`VisitorEventPublisher.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPublisher.java) ||
| `@AutoConfigurationPackage` | 2 | 在模块化单体启动类上把自动配置根包扩到 `me.eneisyou`，让跨模块 JPA `@Entity` 与 MyBatis `@Mapper` 被顺利扫描 | [`JaxpMybatisApplication.java`](../spring/app_mybatis/src/main/java/me/eneisyou/jaxp/app_mybatis/JaxpMybatisApplication.java) ||
| `@BeforeAll` | 2 | JUnit 5 在整个测试类开跑前只执行一次初始化（如启动 Playwright Chromium 浏览器） | [`AdminVendorPlaywrightIT.java`](../spring/svc_admin_vendor/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorPlaywrightIT.java) ||
| `@Cacheable` | 2 | 执行方法前先查缓存，命中直接返回，未命中再查库并回写缓存 | [`ResumeCacheManager.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/manager/ResumeCacheManager.java) ||
| `@CacheEvict` | 2 | 写库成功后自动清空旧缓存，保证后续读到最新数据 | [`ResumeCacheManager.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/manager/ResumeCacheManager.java) ||
| `@CircuitBreaker` | 2 | Resilience4j 2.4.0 断路器：下游连续报错达阈值时自动跳闸快速失败并改走降级方法 | [`TwinKnowledgeService.java`](../spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java) ||
| `@ConditionalOnWebApplication` | 2 | 仅在 Servlet Web 应用下生效，防止纯命令行程序误加载 Web 组件 | [`MonolithApiSecurityAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java) ||
| `@EnableAsync` | 2 | 开启 Spring 异步执行支持（虚拟线程开启时自动交给虚拟线程运行） | [`VisitorResilienceConfig.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/config/VisitorResilienceConfig.java) ||
| `@EnableCaching` | 2 | 启用 Spring Cache 缓存拦截（单独拆出配置类，避免干扰 `@DataJpaTest` 切片测试） | [`ResumeCacheConfig.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/config/ResumeCacheConfig.java) ||
| `@EnableMethodSecurity` | 2 | 启用方法级权限检查注解能力（例如 `@PreAuthorize`） | [`AdminSecurityConfig.java`](../spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/config/AdminSecurityConfig.java) ||
| `@EventListener` | 2 | 监听同进程内 Spring 应用事件（如收到 `ResumeUpdatedLocalEvent` 后刷新数字分身知识快照） | [`TwinKnowledgeService.java`](../spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java) ||
| `@ExtendWith` | 2 | 为 JUnit 5 启用 Mockito 扩展，自动初始化测试类里的 `@Mock` 字段 | [`TwinVtChatServiceTest.java`](../spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtChatServiceTest.java) ||
| `@JsonFormat` | 2 | 强制日期时间字段输出为标准 ISO-8601 字符串格式，防止前端解析失败 | [`ApiResponse.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/ApiResponse.java) ||
| `@JsonInclude` | 2 | 让 Jackson 输出 JSON 时跳过值为 `null` 的字段，缩小网络响应体积 | [`ApiResponse.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/ApiResponse.java) ||
| `@LocalServerPort` | 2 | 在集成测试中注入 Spring Boot 随机监听的本地端口号供 Playwright 访问 | [`AdminVendorPlaywrightIT.java`](../spring/svc_admin_vendor/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorPlaywrightIT.java) ||
| `@Modifying` | 2 | 告诉 Spring Data JPA 这条 `@Query` 是改数据的 UPDATE/DELETE，并清理一级缓存 | [`ProjectStatsRepository.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/repository/ProjectStatsRepository.java) ||
| `@PatchMapping` | 2 | 处理 HTTP PATCH 局部状态修改请求（如后台审核通过访客留言） | [`VisitorController.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/controller/VisitorController.java) ||
| `@Qualifier` | 2 | Spring 存在多个同类型 Bean（如多容器或数据源）时，按精确 Bean 名称指定注入目标 | [`JpaMonolithFullStackIT.java`](../spring/app_jpa/vmodel/e_sit/java/me/eneisyou/jaxp/app_jpa/JpaMonolithFullStackIT.java) |
| `@RequestHeader` | 2 | 从 HTTP 请求头读取校验信息（如双云事件回调校验令牌 `X-Event-Token`） | [`VisitorEventPushController.java`](../spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPushController.java) ||
| `@TransactionalEventListener` | 2 | 等外层数据库事务真正提交成功（`AFTER_COMMIT`）后再执行事件回调，杜绝假消息 | [`VisitorEventPublisher.java`](../spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPublisher.java) ||
| `@Around` | 1 | AOP 环绕通知：在目标方法执行前后自动包上一层计时与异常记录逻辑 | [`AuditAspect.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java) ||
| `@Aspect` | 1 | 声明一个 AOP 切面类，集中封装日志审计等公共横切逻辑 | [`AuditAspect.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java) ||
| `@Bulkhead` | 1 | Resilience4j 信号量并发舱壁：限制同时执行 AI 对话的线程数，防止慢调用拖垮整台服务 | [`TwinChatService.java`](../spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java) ||
| `@ConfigurationProperties` | 1 | 把配置文件指定前缀下的一整组配置项自动读进不可变 Java Record | [`JaxpConfigProperties.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java) ||
| `@DataJpaTest` | 1 | Spring Boot 4.2 JPA 切片测试：只加载持久层与内存库，毫秒级验证 Repository 与 SQL | [`ResumeJpaRepositorySliceTest.java`](../spring/svc_resume_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaRepositorySliceTest.java) ||
| `@Documented` | 1 | Java 元注解，让自定义注解随 Javadoc 文档一并展示出来 | [`AuditLog.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/annotation/AuditLog.java) ||
| `@EnableWebMvc` | 1 | 在轻量级自动配置单元测试中启用 Spring MVC 基础设施（如 CORS 映射注册） | [`AutoConfigurationTest.java`](../spring/lib_config/vmodel/d_put/java/me/eneisyou/jaxp/lib_config/AutoConfigurationTest.java) ||
| `@ImportRuntimeHints` | 1 | 提前向 GraalVM 原生编译报备需要打进二进制的模板与 YAML 资源白名单 | [`WebCommonAutoConfiguration.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/WebCommonAutoConfiguration.java) ||
| `@RateLimiter` | 1 | Resilience4j 限流注解：控制单位时间内进入 AI 对话接口的最大次数，保护模型预算 | [`TwinChatService.java`](../spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java) ||
| `@RestControllerAdvice` | 1 | 全局拦截所有 `@RestController` 抛出的异常，统一包装成标准 JSON 错误返回 | [`GlobalExceptionHandler.java`](../spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java) ||
| `@Retention` | 1 | Java 元注解，设为 `RUNTIME` 让程序运行起来后 AOP 切面依然能读到注解信息 | [`AuditLog.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/annotation/AuditLog.java) ||
| `@Retry` | 1 | Resilience4j 重试注解：下游出现短暂抖动时自动按指数退避重发请求 | [`TwinKnowledgeService.java`](../spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinKnowledgeService.java) ||
| `@Target` | 1 | Java 元注解，限定自定义注解只能贴在方法等指定位置上 | [`AuditLog.java`](../spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/annotation/AuditLog.java) ||
| `@Version` | 1 | JPA 自动乐观锁版本号列：更新记录时自动核对版本，防止多人并发修改互相覆盖 | [`ProjectEntity.java`](../spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProjectEntity.java) ||


### 6.2 JSDoc 严格类型标签速查（纯 `.js`/`.jsx` + TypeScript `7.1.2` `checkJs`）

| JSDoc 标签 | 核心作用（大白话速览） | 源码直达 |
| :--- | :--- | :--- |
| `@import { ... }` | 在纯 JS 文件顶部仅导入类型定义（运行期零开销），供函数参数与返回值复用 | [`jaxpApiClient.js`](../react/lib_common/src/data/client/jaxpApiClient.js) |
| `@typedef {Object}` + `@property` | 定义不可变 DTO、状态快照与业务结果对象契约（替代 `.d.ts`） | [`resumeModels.js`](../react/lib_common/src/data/model/resumeModels.js) |
| `@param` / `@returns` | 为全部参数与返回值补充类型与中文业务含义（由 Oxlint `jsdoc/*` 强制校验） | [`apiResponse.js`](../react/lib_common/src/data/model/apiResponse.js) |
| `@template T` | 声明泛型类型参数（如统一后端外层响应信封 `ApiResponse<T>` 与 `_request<T>`） | [`index.js`](../react/lib_common/src/index.js) |
| `@type` | 为局部声明、模拟测试桩或回调形参收窄精确类型，消除隐式 `any` | [`portfolioQueries.js`](../react/app_zustand/src/state/queries/portfolioQueries.js) |
| `@augments {Error}` | 标记自定义异常类继承关系（如 `ApiException` 继承原生 `Error`） | [`apiException.js`](../react/lib_common/src/data/model/apiException.js) |

### 6.3 本项目公开 React 19 组件索引（`react/lib_ui` 与双控制变量客户端）

| 自定义组件名称 | 所属模块 | 职责说明 | 源码直达 |
| :--- | :---: | :--- | :--- |
| `PortfolioShellView` | `react/lib_ui` | 零路由、零全局状态库依赖的 5 层 3D 滚轮叙事主外壳视图（两套 React 客户端共享） | [`PortfolioShellView.jsx`](../react/lib_ui/src/views/PortfolioShellView.jsx) |
| `ProjectsSectionView` | `react/lib_ui` | 纯展示 01 精选项目目录专栏（含悬停预览与实时点赞按钮） | [`ProjectsSectionView.jsx`](../react/lib_ui/src/views/ProjectsSectionView.jsx) |
| `ScopedProjectDetailView` | `react/lib_ui` | 右侧 72% 局域项目详情纯展示视图（含“问问 AI 分身”一键追问按钮） | [`ScopedProjectDetailView.jsx`](../react/lib_ui/src/views/ScopedProjectDetailView.jsx) |
| `SkillsSectionView` | `react/lib_ui` | 纯展示 02 技能矩阵、分类筛选条与熟练度条专栏 | [`SkillsSectionView.jsx`](../react/lib_ui/src/views/SkillsSectionView.jsx) |
| `VisitorSectionView` | `react/lib_ui` | 纯展示 03 访客留言表单与审核通过留言墙专栏 | [`VisitorSectionView.jsx`](../react/lib_ui/src/views/VisitorSectionView.jsx) |
| `TwinChatSectionView` | `react/lib_ui` | 纯展示 04 AI 数字分身多轮对话与 `@Tool` 徽标专栏 | [`TwinChatSectionView.jsx`](../react/lib_ui/src/views/TwinChatSectionView.jsx) |
| `ScrollytellingViewport` | `react/lib_ui` | 非被动 `wheel` 滚轮拦截与归一化鼠标视线追踪容器 | [`ScrollytellingViewport.jsx`](../react/lib_ui/src/stage/ScrollytellingViewport.jsx) |
| `InteractiveStylizedAvatarStage` / `FrameSequenceAvatarStage` | `react/lib_ui` | 7 层 Canvas 电影感 2.5D 动态舞台与 Blender `.webp` 序列帧正倒放渲染器 | [`AvatarStage.jsx`](../react/lib_ui/src/stage/AvatarStage.jsx) |
| `FloatingCapsuleNavbar` | `react/lib_ui` | 顶部常驻悬浮毛玻璃胶囊导航栏（1px 渐变描边 + 章节平滑跳转） | [`FloatingCapsuleNavbar.jsx`](../react/lib_ui/src/components/FloatingCapsuleNavbar.jsx) |
| `ResumeTimelineOverlay` | `react/lib_ui` | Stage 2 无卡片悬浮 `Résumé` 纵向时间线与当前节点聚光灯高亮 | [`ResumeTimelineOverlay.jsx`](../react/lib_ui/src/components/ResumeTimelineOverlay.jsx) |
| `EditorialColumn` / `GlassCard` / `FadeSlideEntrance` | `react/lib_ui` | 杂志专栏框架、悬停毛玻璃卡片与入场动效容器 | [`EditorialColumn.jsx`](../react/lib_ui/src/components/EditorialColumn.jsx) |
| `PortfolioShellPage` / `ProjectDetailRouteOverlay` | `react/app_{zustand,rtk}` | React Router v8 嵌套布局薄连接页（对接各自状态库到 `PortfolioShellView`） | [`react/app_zustand/.../PortfolioShellPage.jsx`](../react/app_zustand/src/pages/PortfolioShellPage.jsx) · [`react/app_rtk/.../PortfolioShellPage.jsx`](../react/app_rtk/src/pages/PortfolioShellPage.jsx) |

---

## 七、分层本地验证、启动与发布命令速查

> 日常代码改动通常推 `dev` 交由 GitHub Actions 自动跑门禁；本地如需提前体检、拉起页面预览或用 `gh` CLI 触发远端流水线，直接复制对应块即可。

```bash
# ==============================================================================
# 1. 后端 12 模块零 Docker 快速 PUT 检查（与 put.yml 同款门禁，必须在 spring/ 目录执行）
# ==============================================================================
cd spring && ./mvnw spotless:apply                                                 # 一键自动修缩进、行尾空格、无用 import
cd spring && ./mvnw test spotless:check spotbugs:check javadoc:javadoc --batch-mode --no-transfer-progress
cd spring && ./mvnw -pl app_mybatis,app_jpa -am prepare-package -Paot \
  -DskipTests -Djacoco.skip=true -Dspotbugs.skip=true -Dspotless.check.skip=true \
  --batch-mode --no-transfer-progress

# ==============================================================================
# 2. 后端真容器 ITa / ITb & 真实 Chromium 集成测试（需启动 Docker / Colima）
# ==============================================================================
# macOS + Colima 建议写入 ~/.zshrc，让 Testcontainers 自动找到 Docker 引擎：
#   export DOCKER_HOST="unix://${HOME}/.colima/default/docker.sock"
#   export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE="/var/run/docker.sock"
cd spring && ./mvnw -N exec:java                                                   # 仅首次执行（零 Node.js 安装 Chromium；Linux CI 加 -Pplaywright-with-deps）
cd spring && ./mvnw verify -DskipUTs=true                                          # 跑全量单域 ITa + 双单体全栈 ITb（仅跑 *IT.java）

# ==============================================================================
# 3. 按需本地预览双静态模块化单体（端口默认 8080；同时跑两套时给第二套传 PORT=8081）
# ==============================================================================
docker compose up -d                                                               # 在仓库根目录启动临时 PostgreSQL 17（自动建 3 Schema）+ Redis 7
cd spring && ./mvnw -pl app_mybatis -am test-compile spring-boot:run -DskipTests   # MyBatis + VT + Vendor 单体（默认 8080，管理台 /admin 账号 admin/admin2026）
cd spring && PORT=8081 ./mvnw -pl app_jpa -am test-compile spring-boot:run -DskipTests  # JPA + R4j + Vanilla 单体（并行对比时用 8081）

# ==============================================================================
# 4. 前端 4 模块 Vite+ 检查、TS7 类型校验、Vitest 覆盖率、构建与 Playwright E2E（在 react/ 目录执行）
# ==============================================================================
cd react && vp install                                                             # 安装 react/ npm Workspaces 全部依赖
cd react && vp check                                                               # Oxfmt 格式 + Oxlint React/JSDoc 与架构禁令
cd react && npm run typecheck                                                      # TypeScript 7.1 严格检查纯 JS/JSX 中的 JSDoc 类型
cd react && npm run test:coverage                                                  # 逐工作区 Vitest 5 单测/组件测试 + 独立 C0/C1 覆盖率门禁
cd react && npm run build                                                          # 生产构建两套 React 应用（dist/）

# 启动本地开发预览（不启后端也会自动切到本地 3D 演示数据）
cd react && npm run dev:zustand                                                    # http://localhost:5173
cd react && npm run dev:rtk                                                        # http://localhost:5174

# 本地运行 Playwright 真 Chromium 全栈 E2E（需先启动单体 8080）
cd react && npm run e2e:zustand                                                    # 等价于 E2E_PROJECT=zustand npx playwright test --project=zustand
cd react && npm run e2e:rtk                                                        # 等价于 E2E_PROJECT=rtk npx playwright test --project=rtk

# ==============================================================================
# 5. Python 3.13 双独立项目（blend/ 肖像渲染工坊 + robot/ MicroDuck 强化学习）
# ==============================================================================
# 5A. 个人 3D 肖像工坊（blend/，独立单包与 .venv）
cd blend && uv sync --frozen                                                       # 轻量开发与 CI 环境同步（如需真实 bpy 渲染加 --extra blender）
cd blend && uv run --no-sync ruff format --check src vmodel                        # 格式门禁
cd blend && uv run --no-sync ruff check src vmodel                                 # 静态检查
cd blend && uv run --no-sync python vmodel/d_put/pytest/check_coverage.py          # 轻量单测 + C0>=80%/C1>=70% 门禁
cd blend && uv run jaxp-blend avatar --frames 96 --samples 32                      # 渲染个人 3D 肖像 96 帧 .webp（就绪后加 --input-glb）

# 5B. MicroDuck 15-DoF 机器人工作区（robot/，uv 3 模块工作区与独立 .venv）
cd robot && uv sync --all-packages --frozen                                        # 轻量开发同步（本机全量可加 --extra blender --extra train）
uv tool install google-colab-cli                                                   # 安装 Google Colab CLI（可选）
cd robot && uv run --no-sync ruff format --check lib_common model duckrl vmodel/d_put/pytest
cd robot && uv run --no-sync ruff check lib_common model duckrl vmodel/d_put/pytest
cd robot && uv run --no-sync python vmodel/d_put/pytest/check_coverage.py          # 三包独立门禁（lib_common 90/80，其余 80/70）
cd robot && uv run pytest                                                          # 本机全量测试（含 bpy 加工 + PPO 冒烟，需已装对应 extras）
cd robot && uv run robot-model microduck && uv run duckrl check-model              # 导出 MicroDuck MJCF 并做物理体检
cd robot && uv run duckrl colab-launch --gpu L4 --preset l4 --dry-run              # 预览 Colab GPU 远端训练打包（确认后改 --execute）

# ==============================================================================
# 6. 双云 Terraform IaC 离线体检、一键建基建与销毁省钱（GCP & 阿里云 FC 3.0）
# ==============================================================================
terraform fmt -recursive infra/                                                    # 一键自动修复 .tf 缩进对齐
terraform fmt -check -recursive -diff infra/                                       # 模拟 CI 格式门禁（只检查不改文件）

# 以谷歌云为例（阿里云把 infra/gcp 换成 infra/aliyun，并先 export ALICLOUD_ACCESS_KEY / ALICLOUD_SECRET_KEY）
(cd infra/gcp && cp terraform.tfvars.example terraform.tfvars)                     # 仅首次：填写项目 ID、密码与开关（已被 git 忽略）
(cd infra/gcp && terraform init -backend=false && terraform validate)              # 离线体检语法（验完立即清理 .terraform/ 与 .terraform.lock.hcl）
(cd infra/gcp && terraform plan)                                                   # 预览变更清单（只看不改）
(cd infra/gcp && terraform apply)                                                  # 一键建齐双云底座（Cloud Run / FC 3.0 + 事件总线 + 桶/CDN）
(cd infra/gcp && terraform output)                                                 # 打印 GitHub Secrets / Variables 填表清单
# 若启用了全新的云托管 PostgreSQL，需对目标库执行一次 Schema 初始化：
#   psql "<你的云数据库连接串>" -f docker/postgres/init-schemas.sql
(cd infra/gcp && terraform destroy)                                                # 长期不演示时一键拆光收费底座防超支

# ==============================================================================
# 7. 双分支三流水线手动触发与安全回滚（基于 GitHub CLI `gh`）
# ==============================================================================
# 正常发版路径：在 dev 修改并 push（跑 put.yml）→ 提 dev -> main PR（跑 sit.yml 并推镜像）→ 点 Merge（跑 uat.yml 上线）
# 注意：uat.yml 的 inputs.module 合法值不带 spring/ 或 react/ 前缀（all / app_mybatis / app_jpa / app_zustand / app_rtk）
gh workflow run sit.yml -f image_mode=native                                       # 可选：手动触发 SIT 构建 GraalVM 原生镜像
gh workflow run uat.yml -f module=app_mybatis -f target=gcp-gar -f image_tag=sha-a1b2c3d  # 秒级安全回滚 GCP Cloud Run（绝不删任何已上传镜像）
gh workflow run uat.yml -f module=app_jpa -f target=ali-acr -f image_tag=sha-a1b2c3d      # 秒级安全回滚阿里云 FC 3.0（绝不删任何已上传镜像）
gh workflow run uat.yml -f module=app_zustand -f target=gcp-gcs                    # 单独发布 Zustand 版前端静态站到 GCP GCS + Cloud CDN
gh workflow run uat.yml -f module=app_rtk -f target=ali-oss                        # 单独发布 RTK 版前端静态站到阿里云 OSS + CDN
gh run watch                                                                       # 本地终端实时追踪云端流水线进度

# ==============================================================================
# 8. 本地 PlantUML 渲染服务器（供 VS Code 预览 doc/design/ 6 篇瀑布工程文档与源码内嵌图）
# ==============================================================================
cd spring && ./mvnw -N docker:start                                                # 后台启动 plantuml-server (http://localhost:18080)
cd spring && ./mvnw -N docker:stop                                                 # 停止并清理容器
```
