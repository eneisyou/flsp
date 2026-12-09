# 后端（Spring）02 基本设计文档（基本設計書 / BDD / 外部設計）

> **【文件定位】**
> - **所属技术线与工程阶段**：Spring 后端 10 模块 → 日本 IT 瀑布开发第 2 阶段：**基本设计文档（基本設計書 / BD / BDD：Basic Design Document，日本现场也常称「外部設計」）**。
> - **上游输入（インプット）**：已冻结的 [后端需求定义文档（sp_01_rdd.md）](./sp_01_rdd.md)（`BR-*`、`FR-SP-*`、`NFR-*`）。
> - **下游输出（アウトプット）**：本《基本設計書》把“做什么”转化为外部可见的“系统架构、技术方式、全部 REST/事件接口契约、全部物理数据库表与 Redis 键、安全与容错共通方针”，直接输入给 [后端详细设计文档（sp_03_ddd.md）](./sp_03_ddd.md)，并在 V 字模型右侧与 [后端系统集成测试（sp_05_sit.md）](./sp_05_sit.md) 一一对应验证。
> - **跨端同阶段协同文档**：前台接口消费与画面规范见 [Flutter Web 基本设计文档（fl_02_bdd.md）](./fl_02_bdd.md)，管理后台网关对接见 [Thymeleaf 基本设计文档（th_02_bdd.md）](./th_02_bdd.md)。
> - **全仓共享全景大图出口**：[15 模块双云架构全景（flsp_system_architecture.puml）](./uml/flsp_system_architecture.puml) · [7 张物理表 ER 全景（flsp_database_er.puml）](./uml/flsp_database_er.puml)。

---

## 一、阶段定位与大白话理解：基本设计（外部設計）到底画到多细？

**【作用与原理】**
新手最常问的问题就是：“**基本設計（BD）和詳細設計（DD）到底有什么区别？老是分不清！**”
用盖房子打个大白话比方就秒懂了：
- **要件定義（RD）**：业主说“我要三室两厅、采光好、能抗 8 级地震”。
- **基本設計（BD / 外部設計）**：建筑师画出**户型平面图、大门朝向、水电煤气对外接口位置、地基用哪种钢筋水泥方案**——这是**给客户和跨团队（前端、运维、测试）一起看的“外部契约”**。哪怕你是前端工程师，拿到后端的《基本設計書》就能知道所有 API 路径、JSON 字段名、错误码和数据库结构，可以立刻并行开工！
- **詳細設計（DD / 内部設計）**：施工图，细到“卫生间水管拐弯用几个 90 度弯头、每块砖怎么铺、每个 Java 类写几个方法、每条 SQL 怎么写 `WHERE` 条件”——那是给写代码的程序员（PG）看的内部实现蓝图。

**【规则级别】`[業界標準]`**：基本设计一旦定稿（**基本設計凍結**），**对外 API 路径、JSON 字段名、错误码枚举、物理表核心字段**就不允许随意改动，否则会导致前台 Flutter、后台 Thymeleaf 和测试团队大面积联动返工。

---

## 二、【現場用語】基本设计阶段日本现场高频术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **外部設計（がいぶせっけい）** | 外部设计（基本设计的别称） | 强调站在“系统外部视角”设计所有看得到的接口、画面、文件格式和数据结构，不纠结内部类怎么拆分。 |
| **方式設計（ほうしきせっけい） / 方式比較検討** | 技术架构选型 / 方案对比评审 | 在画具体表和接口前，先把“用 JPA 还是 MyBatis、缓存用哪套、消息队列用哪家”列出利弊对比表拍板定案。 |
| **外部インターフェース仕様書（外部 I/F）** | 外部接口规格书 | 精确规定 REST API、消息事件（CloudEvents）或文件交互的 URL、HTTP 方法、请求头、字段类型、必填、最大长度和异常返回。 |
| **ER 図 / テーブル定義書** | 实体关系图 / 物理建表定义书 | 后端基本设计的镇山之宝！一张 ER 图看清表与表的关系，一份テーブル定義書把每张表的列名、物理型、桁数、PK/FK/UK、NULL 许可和默认值写死。 |
| **CRUD マトリクス（CRUD 図）** | 功能 × 数据表 增删改查矩阵 | 行是功能/接口，列是数据表，格子里填 `C/R/U/D`。日本老 SE 审基本设计必看这张表——如果某张表只有 `R` 没有 `C`（或只有 `C` 没人 `R`），立刻抓出重大设计遗漏！ |
| **排他制御（はいたせいぎょ）** | 并发排他控制（锁机制） | 防止两个人同时改同一条数据把对方覆盖掉。基本设计阶段要拍板用**楽観ロック（乐观锁）**还是**悲観ロック（悲观锁）**。 |
| **冪等性（べきとうせい）** | 幂等性 | 同一个请求或异步事件因为网络超时被重发 2 次、10 次，结果和发 1 次完全一样，绝不会多扣钱或多写重复数据。 |
| **フォールバック（Fallback） / 縮退運転** | 降级兜底运行 | 下游服务或 Redis 挂了时，系统不直接崩溃报错，而是自动切换成兜底数据或降级功能继续提供基本服务。 |
| **共通方針（きょうつうほうしん）** | 跨模块统一规约 | 提前把异常怎么返、日志怎么打、事务怎么管、字符集和时区怎么统一写成规约，防止 5 个程序员写出 5 种风格。 |

---

## 三、【成果物范本】基于 `flsp` 项目的后端基本设计文档实战

### 3.1 システム構成図与端口分配规范

本系统全仓 15 模块平铺拓扑与双云（GCP 海外 / 阿里云国内）部署全景见共享大图：[flsp_system_architecture.puml](./uml/flsp_system_architecture.puml)。

为了支撑本仓库「长期 Monorepo + 控制变量平行对照」目标，后端 8 个独立微服务采用**百位递增对称端口设计**（源码核对见各服务 `src/main/resources/application.yaml`）：

| 业务域 | 路线 A（端口 `808x`） | 路线 B（端口 `818x`） | 共享数据 Schema / 存储 | 云端端口适配 |
| :--- | :--- | :--- | :--- | :---: |
| **简历与作品域** | `sp_svc_resume_jpa` (`8081`) | `sp_svc_resume_mybatis` (`8181`) | PostgreSQL `resume` Schema + Redis Spring Cache | `${PORT:xxxx}` |
| **访客互动域** | `sp_svc_visitor_jpa` (`8082`) | `sp_svc_visitor_mybatis` (`8182`) | PostgreSQL `visitor` Schema | `${PORT:xxxx}` |
| **AI 数字分身域** | `sp_svc_twin_r4j` (`8083`) | `sp_svc_twin_vt` (`8183`) | Redis `StringRedisTemplate`（预留 `twin` Schema） | `${PORT:xxxx}` |
| **管理后台域（详见 `th_`）** | `sp_svc_admin_vendor` (`8084`) | `sp_svc_admin_vanilla` (`8184`) | 无独立库，经 `@HttpExchange` 代理前两域 | `${PORT:xxxx}` |

---

### 3.2 方式設計（方式比較検討表 — 技术选型与平等对照设计）

**【对比学习】**
在真实日本企业项目里，架构师会做下面这张**方式比較検討表**，经评审会拍板选出**唯一方案**进入详细设计。而在 `flsp` 这套全栈实战教材里，我们不仅示范如何做客观选型对比，还把所有主流生产路线**平等落地为等价平行模块**（对外 REST 契约 100% 一致，可随时按需切换学习）：

| 検討维度 | 路线 A（真实生产方案） | 路线 B（真实生产方案） | 日本现场选型倾向 & 本项目落地说明 |
| :--- | :--- | :--- | :--- |
| **1. 持久层框架**<br>（Resume & Visitor） | **纯 Spring Data JPA + Hibernate**<br>优点：CRUD 零手写 SQL、`@Version` 自动乐观锁、对象图映射顺滑；<br>缺点：复杂 SQL 调优门槛高、需严防 N+1 与一级缓存陈旧。 | **纯 MyBatis 4.0.1 显式 SQL**<br>优点：SQL 100% 肉眼可控、动态 `<script>` 灵活、无隐式脏检查、易于 DBA 审查执行计划；<br>缺点：样板 SQL 略多、乐观锁需手写 CAS 条件。 | 日本传统金融/基幹/SIer 现场 **MyBatis 占比极高**（方便 DBA 审 SQL）；现代 SaaS/海外团队 **JPA 更流行**。本项目双线 100% 对称落地。 |
| **2. 并发模型与容错框架**<br>（Digital Twin） | **平台线程池 + Resilience4j 全家桶**（`sp_svc_twin_r4j`）<br>组件：`@CircuitBreaker` + `@Retry` + `@RateLimiter` + `@Bulkhead`；<br>优点：成熟稳健、切面顺序在 YAML 配置直观、全套指标齐备。 | **Java 25 虚拟线程 + `ScopedValue` + Spring 7 原生 + R4j 熔断**（`sp_svc_twin_vt`）<br>组件：`@ConcurrencyLimit` + `@Retryable` + R4j `@CircuitBreaker`；<br>优点：阻塞 IO 零线程浪费、消除 `ThreadLocal` 泄漏、轻量化依赖。 | 存量 JDK 17/21 稳健项目首选 **R4j 全套**；2026 新建 JDK 25 + Boot 4 项目官方推荐 **虚拟线程 + Spring 7 混搭 R4j 熔断**。本项目双线平等实现。 |
| **3. Redis 访问方式** | **声明式 Spring Cache**（`sp_svc_resume_*`）<br>`@Cacheable` / `@CacheEvict` 缓存整包简历，代码零侵入。 | **命令式 `StringRedisTemplate` + Jackson 3 JSON**（`sp_svc_twin_*`）<br>精确掌控键名 `twin:session:<id>`、明文 JSON 易运维排查、原子写 TTL，杜绝 `@RedisHash` 幽灵索引键。 | 静态读多写少读缓存用 **Spring Cache**；有状态会话/滑动过期/需精细控键用 **`StringRedisTemplate`**。本项目按场景各取所长。 |
| **4. 跨服务异步事件** | **六边形端口 `DomainEventPublisher` + CNCF CloudEvents 1.0 HTTP Push**（`sp_lib_config`）<br>同一镜像凭环境变量 `MESSAGING_PROVIDER` 在 `local` / `gcp-pubsub` / `aliyun-eventbridge` 间切换。 | 对比传统常驻 Kafka / RabbitMQ 集群：免去高昂常驻 Broker 运维费，天然契合 Cloud Run / FC 3.0 缩容到 0 的 Serverless 架构。 | 云原生低成本 Serverless 场景首选 **HTTP Push + 幂等守卫**。 |

---

### 3.3 物理テーブル定義書（全 7 张表精确定义）与 Redis キー設計書

> **说明**：完整 ER 关系见 [flsp_database_er.puml](./uml/flsp_database_er.puml)。以下物理定义 100% 核对自 Liquibase 迁移脚本 [001-init-resume-schema.yaml](../../sp_svc_resume_jpa/src/main/resources/db/changelog/changes/001-init-resume-schema.yaml)、[003-add-project-version-column.yaml](../../sp_svc_resume_jpa/src/main/resources/db/changelog/changes/003-add-project-version-column.yaml)、[001-init-visitor-schema.yaml](../../sp_svc_visitor_jpa/src/main/resources/db/changelog/changes/001-init-visitor-schema.yaml) 与 [003-add-visitor-audit-log.yaml](../../sp_svc_visitor_jpa/src/main/resources/db/changelog/changes/003-add-visitor-audit-log.yaml)。

#### （1）`resume` Schema（4 张表：`sp_svc_resume_jpa` 与 `sp_svc_resume_mybatis` 共享）

- **`TBL-RS-001`：`resume.t_profile`（个人档案主表）**

| 列名（物理名） | 論理名 | データ型 | PK/UK | NULL | 初期値 | 業務備考 |
| :--- | :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | 主键 ID | `BIGINT` | PK | NO | AUTO | 自增主键 |
| `full_name` | 姓名 | `VARCHAR(64)` | - | NO | - | 站主姓名，对应 JSON `full_name` |
| `headline` | 职业定位标题 | `VARCHAR(200)` | - | NO | - | 一句话核心定位 |
| `bio` | 个人简介 | `TEXT` | - | NO | - | 首屏与 AI 知识源详细简介 |
| `location` | 所在城市 | `VARCHAR(80)` | - | YES | - | 例：`Tokyo / Remote` |
| `email` | 联系邮箱 | `VARCHAR(120)` | - | YES | - | 公开联系邮箱 |
| `github_url` | GitHub 链接 | `VARCHAR(255)` | - | YES | - | 顶栏跳转链接 |
| `avatar_model_url` | 3D 模型地址 | `VARCHAR(255)` | - | YES | - | 预留 `.glb` 远程资源地址 |
| `open_to_work` | 求职开放标志 | `BOOLEAN` | - | NO | `true` | 控制前台求职徽章显隐 |
| `updated_at` | 更新时间 | `TIMESTAMP` | - | YES | `CURRENT_TIMESTAMP` | 每次更新刷新 UTC 时间 |

- **`TBL-RS-002`：`resume.t_experience`（成长履历时间线表）**

| 列名（物理名） | 論理名 | データ型 | PK/UK | NULL | 初期値 | 業務備考 |
| :--- | :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | 主键 ID | `BIGINT` | PK | NO | AUTO | 自增主键 |
| `period` | 时间区间 | `VARCHAR(40)` | - | NO | - | 例：`2024 - 至今` |
| `organization` | 公司/院校 | `VARCHAR(120)` | - | NO | - | 所属机构名称 |
| `role` | 担任角色 | `VARCHAR(120)` | - | NO | - | 岗位或专业方向 |
| `icon` | 图标代号 | `VARCHAR(64)` | - | YES | - | 前端匹配图标名 |
| `highlights_csv` | 核心亮点文本 | `TEXT` | - | YES | - | 以竖线 `\|` 拼接，Service 层拆为 `List<String>` |
| `camera_preset` | 3D 机位预设 | `VARCHAR(40)` | - | YES | `'orbit_left'` | 滚动激活该节点时驱动 3D 舞台切换镜头角度 |
| `display_order` | 排序权重 | `INT` | - | NO | `0` | 升序排列 |

- **`TBL-RS-003`：`resume.t_skill`（技能矩阵表）**

| 列名（物理名） | 論理名 | データ型 | PK/UK | NULL | 初期値 | 業務備考 |
| :--- | :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | 主键 ID | `BIGINT` | PK | NO | AUTO | 自增主键 |
| `category` | 技能分类 | `VARCHAR(60)` | - | NO | - | 分组维度（如 `Java / Spring`），用于 `GROUP BY` 聚合 |
| `name` | 技能名称 | `VARCHAR(80)` | - | NO | - | 单项技术名 |
| `proficiency` | 熟练度分数 | `INT` | - | NO | `85` | 业务约束 `0 ~ 100` |
| `summary` | 经验简述 | `VARCHAR(255)` | - | YES | - | 简短亮点说明 |
| `display_order` | 排序权重 | `INT` | - | NO | `0` | 升序排列 |

- **`TBL-RS-004`：`resume.t_project`（精选项目作品表）** — 索引：`idx_project_display_order (display_order)`

| 列名（物理名） | 論理名 | データ型 | PK/UK | NULL | 初期値 | 業務備考 |
| :--- | :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | 主键 ID | `BIGINT` | PK | NO | AUTO | 自增主键 |
| `slug` | URL 唯一短标识 | `VARCHAR(80)` | **UK** | NO | - | 仅允许 `^[a-z0-9-]+$`，对应路由 `/projects/:slug` |
| `title` | 项目主标题 | `VARCHAR(120)` | - | NO | - | 卡片与详情页主标题 |
| `subtitle` | 副标题 | `VARCHAR(180)` | - | YES | - | 可选副标题 |
| `category` | 领域分类 | `VARCHAR(60)` | - | NO | - | 列表标签分类 |
| `summary` | 卡片摘要 | `VARCHAR(400)` | - | NO | - | 列表页一句话简介 |
| `content` | 详情长正文 | `TEXT` | - | YES | - | 详情页架构说明 |
| `cover_url` | 封面图地址 | `VARCHAR(255)` | - | YES | - | 悬停预览图链接 |
| `tech_stack_csv` | 技术栈标签 | `VARCHAR(400)` | - | YES | - | 逗号 `,` 分隔，Service 拆为 `List<String>` |
| `repo_url` / `demo_url` | 仓库/演示链接 | `VARCHAR(255)` | - | YES | - | 详情页外链按钮 |
| `highlight` | 精选置顶标志 | `BOOLEAN` | - | NO | `false` | 计入统计报表 `highlighted_projects` |
| `display_order` | 排序权重 | `INT` | IDX | NO | `0` | 升序排列 |
| `created_at` | 创建时间 | `TIMESTAMP` | - | YES | `CURRENT_TIMESTAMP` | 创建时间戳 |
| `version` | **乐观锁版本号** | `BIGINT` | - | NO | `0` | 003 增量迁移加入；JPA `@Version` ∥ MyBatis CAS SQL 共用 |

#### （2）`visitor` Schema（3 张表：`sp_svc_visitor_jpa` 与 `sp_svc_visitor_mybatis` 共享）

- **`TBL-VS-001`：`visitor.t_visitor_message`（访客留言与面试邀约表）** — 联合索引：`idx_visitor_message_approved_created (approved, created_at)`
  - 核心列：`id` (PK), `visitor_name` (`VARCHAR(64)`, NOT NULL), `company` (`VARCHAR(120)`), `role` (`VARCHAR(80)`), `contact` (`VARCHAR(120)`，日志脱敏), `message_type` (`VARCHAR(32)`, 默认 `'GUESTBOOK'`), `content` (`TEXT`, NOT NULL), `approved` (`BOOLEAN`, 默认 `false`), `created_at` (`TIMESTAMP`)。
- **`TBL-VS-002`：`visitor.t_project_stats`（项目点赞与浏览统计表）**
  - 核心列：`id` (PK), `project_slug` (`VARCHAR(80)`, **UK**, NOT NULL，与 `t_project.slug` 逻辑松耦合), `like_count` (`BIGINT`, 默认 `0`, 原子递增), `view_count` (`BIGINT`, 默认 `0`, 原子递增), `updated_at` (`TIMESTAMP`)。
- **`TBL-VS-003`：`visitor.t_visitor_audit_log`（独立子事务审计流水表）** — 联合索引：`idx_visitor_audit_log_trace_created (trace_id, created_at)`
  - 核心列：`id` (PK), `action` (`VARCHAR(64)`, NOT NULL), `outcome` (`VARCHAR(32)`, NOT NULL), `client_key` (`VARCHAR(120)`), `trace_id` (`VARCHAR(64)`), `detail` (`VARCHAR(500)`, 严禁存联系方式), `created_at` (`TIMESTAMP`, NOT NULL)。

#### （3）Redis キー設計書（`RDS-*`）

| 键 ID | 所属服务 | Key 命名模式 | Value 格式 | TTL 策略 | 故障降级策略 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`RDS-001`** | `sp_svc_resume_*` | `resumeBundle::default` | Spring Cache 序列化 `ResumeBundleDto` | 写操作 `@CacheEvict(allEntries = true)` 立即失效 | 未启用 Redis 时降级为进程内默认 Cache |
| **`RDS-002`** | `sp_svc_twin_*` | `twin:session:<sessionId>` | 明文 UTF-8 Jackson 3 JSON（`TwinSessionSnapshot`） | **30 分钟滑动过期**（`set(key, json, 30m)` 原子写入） | Redis 离线或异常自动切换 `ConcurrentHashMap` |

---

### 3.4 CRUD マトリクス（日本基本设计必查神器：功能 × 数据表整合性检查）

**【作用与原理】**
把全部后端功能放左边、全部数据表和 Redis 键放顶上，逐格标出 `C`（Create 新增）、`R`（Read 读取）、`U`（Update 更新）、`D`（Delete 删除）。审查规则很简单：**每张业务表都必须既有写入（C/U）又有读取（R）**；若某张表只有 `R`（如 `t_experience`），必须明确其初始化来源（Liquibase 种子数据），绝不能出现没人管的数据孤岛！

| 機能要件 / 接口域 | `t_profile` | `t_experience` | `t_skill` | `t_project` | `t_visitor_message` | `t_project_stats` | `t_visitor_audit_log` | Redis (`RDS-001/002`) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| `FR-SP-001` 首屏简历聚合包 | R | R | R | R | - | - | - | **R / C** (`RDS-001`) |
| `FR-SP-002` 个人档案与项目 CRUD | R / U | - | - | **C / R / U / D** | - | - | - | **D** (Evict `RDS-001`) |
| `FR-SP-003` 技能检索与 CRUD | - | - | **C / R / U / D** | - | - | - | - | **D** (Evict `RDS-001`) |
| `FR-SP-004` 简历聚合统计报表 | - | - | R (`GROUP BY`) | R (`COUNT`) | - | - | - | - |
| `FR-SP-005` 访客留言提交（含限流审计） | - | - | - | - | **C** | - | **C** (`REQUIRES_NEW`) | - |
| `FR-SP-006` 公开留言墙查询 | - | - | - | - | R (`approved=true`) | - | - | - |
| `FR-SP-007` 作品点赞与浏览统计 | - | - | - | - | - | **C / R / U** (原子+1) | - | - |
| `FR-SP-008` 后台全量/审核/删除留言 | - | - | - | - | **R / U / D** | - | - | - |
| `FR-SP-009/010` AI 数字分身对话与会话 | *(HTTP R)* | *(HTTP R)* | *(HTTP R)* | *(HTTP R)* | *(HTTP C)* | - | - | **C / R / U** (`RDS-002`) |
| *Liquibase 002 种子脚本（初始化）* | C | C | C | C | C | C | - | - |

> **整合性核验结论**：`t_experience` 由 Liquibase 002 负责初始化写入、由 `FR-SP-001` 读取，符合 `01_rdd` 声明的 Phase 1 范围；`t_visitor_audit_log` 由 `FR-SP-005` 独立写入、供运维/排查通过 `trace_id` 索引读取；其余 5 张表均具备完整生命周期，无孤表或死表！

---

### 3.5 外部インターフェース仕様書（REST API 全清单 + CloudEvents 1.0 契约）

#### （1）统一响应信封与エラーコード体系（源码：[ApiResponse.java](../../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java)、[ErrorCode.java](../../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/exception/ErrorCode.java)）

全部后端 REST 接口统一返回 `ApiResponse<T>` JSON（日期采用 ISO-8601，空字段 `@JsonInclude(NON_NULL)` 省略）：
```json
{
  "code": 200,
  "message": "OK",
  "data": { "...业务 DTO（统一蛇形键名，如 full_name / project_slug）..." },
  "trace_id": "tr-9f12ab34",
  "timestamp": "2026-12-10T06:00:00Z"
}
```

| `ErrorCode` 枚举 | HTTP 状态码 / `code` | 默认中文提示（`defaultMessage`） | 典型触发场景 |
| :--- | :---: | :--- | :--- |
| `BAD_REQUEST` | `400` | 请求参数校验失败 | `@Valid` 校验不通过、新增项目 `slug` 已存在 |
| `UNAUTHORIZED` | `401` | 未登录或凭证已失效 | 内部事件 Push 令牌不匹配、未认证访问受保护端点 |
| `FORBIDDEN` | `403` | 无权限访问该资源 | 缺少角色权限或 CSRF 校验失败 |
| `NOT_FOUND` | `404` | 目标资源不存在 | 按 `id` / `slug` 找不到项目、技能或留言 |
| `CONFLICT` | `409` | 数据已被其他请求修改，请刷新页面后重试 | 更新 `t_project` 时 JPA `@Version` 或 MyBatis CAS 乐观锁冲突 |
| `TOO_MANY_REQUESTS` | `429` | 请求过于频繁，请稍后再试 | 访客 1 分钟内提交留言超过滑动窗口阈值 |
| `DOWNSTREAM_UNAVAILABLE` | `503` | 下游微服务暂时不可用，已触发降级 | 下游简历/访客服务宕机且未走软降级兜底 |
| `INTERNAL_ERROR` | `500` | 服务器内部异常 | 未预料系统异常（屏蔽内部堆栈，不向外部泄露细节） |

#### （2）全量 REST API 一覧（对照 [ResumeController.java](../../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/controller/ResumeController.java)、[VisitorController.java](../../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/controller/VisitorController.java)、[TwinController.java](../../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/controller/TwinController.java)）

| API ID | 关联需求 | HTTP 方法 & URL 路径 | 所属服务 | 核心入参 / 响应 DTO（定义于 [ResumeContracts.java](../../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java)） | 消费方 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `API-RS-001` | `FR-SP-001` | `GET /api/v1/resume/bundle` | `resume_*` | 无参 → `ResumeBundleDto`（走缓存） | Flutter / Twin / Admin |
| `API-RS-002` | `FR-SP-002` | `GET /api/v1/resume/profile` | `resume_*` | 无参 → `ProfileDto` | Admin / 调试 |
| `API-RS-003` | `FR-SP-002` | `PUT /api/v1/resume/profile` | `resume_*` | `UpsertProfileRequest` (`@Valid`) → `ProfileDto`（清缓存+发事件） | Admin |
| `API-RS-004` | `FR-SP-002` | `GET /api/v1/resume/projects` | `resume_*` | 无参 → `List<ProjectDto>` | Admin / Flutter |
| `API-RS-005` | `FR-SP-002` | `GET /api/v1/resume/projects/{slug}` | `resume_*` | 路径 `slug` → `ProjectDto`（无则 404） | Flutter 详情页 |
| `API-RS-006` | `FR-SP-002` | `POST /api/v1/resume/projects` | `resume_*` | `UpsertProjectRequest` (`@Valid`) → `ProjectDto`（`slug` 重复 400） | Admin |
| `API-RS-007` | `FR-SP-002` | `PUT /api/v1/resume/projects/{id}` | `resume_*` | 路径 `id` + 可选 `?expectedVersion=` + Body → `ProjectDto`（冲突 409） | Admin / API |
| `API-RS-008` | `FR-SP-002` | `DELETE /api/v1/resume/projects/{id}` | `resume_*` | 路径 `id` → `Void`（无则 404，清缓存） | Admin |
| `API-RS-009` | `FR-SP-003` | `GET /api/v1/resume/skills` | `resume_*` | 可选 `?category=&minProficiency=` → `List<SkillDto>` | Flutter / API |
| `API-RS-010` | `FR-SP-003` | `GET/POST/PUT/DELETE /api/v1/resume/skills[/{id}]` | `resume_*` | `UpsertSkillRequest`（`proficiency` 0~100）→ `SkillDto` / `Void` | API 维护 |
| `API-RS-011` | `FR-SP-004` | `GET /api/v1/resume/analytics` | `resume_*` | 无参 → `ResumeAnalyticsDto`（含 `category_stats`） | Flutter 技能看板 |
| `API-VS-001` | `FR-SP-006` | `GET /api/v1/visitor/messages` | `visitor_*` | 无参 → `List<VisitorMessageDto>`（仅 `approved=true`） | Flutter 留言墙 |
| `API-VS-002` | `FR-SP-005` | `POST /api/v1/visitor/messages` | `visitor_*` | `CreateVisitorMessageRequest`（兼容蛇形/驼峰）+ `X-Trace-Id` → `VisitorMessageDto`（限流 429） | Flutter / Twin |
| `API-VS-003` | `FR-SP-008` | `GET /api/v1/visitor/messages/all` | `visitor_*` | 无参 → `List<VisitorMessageDto>`（含未审核） | Admin |
| `API-VS-004` | `FR-SP-008` | `PATCH /api/v1/visitor/messages/{id}/approve` | `visitor_*` | 路径 `id` → `VisitorMessageDto`（`approved=true`） | Admin |
| `API-VS-005` | `FR-SP-008` | `DELETE /api/v1/visitor/messages/{id}` | `visitor_*` | 路径 `id` → `Void`（无则 404） | Admin |
| `API-VS-006` | `FR-SP-007` | `GET /api/v1/visitor/stats` | `visitor_*` | 无参 → `List<ProjectLikeStatsDto>`（按点赞降序） | Flutter / Admin |
| `API-VS-007` | `FR-SP-007` | `POST /api/v1/visitor/stats/{slug}/like` | `visitor_*` | 路径 `slug` → `ProjectLikeStatsDto`（原子 +1） | Flutter 点赞 |
| `API-VS-008` | `FR-SP-007` | `POST /api/v1/visitor/stats/{slug}/view` | `visitor_*` | 路径 `slug` → `ProjectLikeStatsDto`（原子 +1） | Flutter 进详情 |
| `API-TW-001` | `FR-SP-009` | `POST /api/v1/twin/chat` | `twin_*` | `TwinChatRequest`（`sessionId`、`question`）+ `X-Trace-Id` → `TwinChatResponseDto` | Flutter AI 专栏 |
| `API-TW-002` | `FR-SP-009` | `GET /api/v1/twin/suggestions` | `twin_*` | 无参 → `List<String>` | Flutter 快捷提问 |

#### （3）CloudEvents 1.0 异步事件 I/F 仕様（`EVT-*`）

| 事件 ID | CloudEvent `type` | 发布方 | 消费入站端点 | 鉴权与幂等机制 |
| :--- | :--- | :--- | :--- | :--- |
| **`EVT-001`** | `me.eneisyou.resume.updated` | `sp_svc_resume_*` | `POST /internal/events/resume`（`sp_svc_twin_*`） | `EventPushGuard` 校验共享 Token + 内存 LRU 按 `eventId` 幂等去重；触发分身知识缓存感知。 |
| **`EVT-002`** | `me.eneisyou.visitor.message.submitted` | `sp_svc_visitor_*`（`AFTER_COMMIT`） | `POST /internal/events/visitor`（`sp_svc_visitor_*`） | 同上；解耦访客提交主流程与后续异步通知/扩展消费。 |

---

### 3.6 共通方針（安全、事务、缓存、日志与双云部署）

```plantuml
@startuml
title 后端共通横切保护链（从入口到持久化）
skinparam shadowing false
rectangle "外部 HTTP 请求" as Req
rectangle "1. CORS 白名单\n(WebCommonAutoConfiguration)" as Cors
rectangle "2. @Valid 入参校验\n(Java 25 record DTO)" as Valid
rectangle "3. ScopedValue 追踪作用域\n(X-Trace-Id)" as Trace
rectangle "4. @AuditLog AOP 切面\n(记录耗时与成败)" as Audit
rectangle "5. 容错与并发保护\n(CircuitBreaker / Retry / ConcurrencyLimit)" as Resil
rectangle "6. @Transactional 事务边界\n(readOnly / rollbackFor / REQUIRES_NEW)" as Tx
rectangle "7. 异常统一收口\n(GlobalExceptionHandler -> ApiResponse)" as Ex

Req -> Cors -> Valid -> Trace -> Audit -> Resil -> Tx
Valid ..> Ex : 400
Resil ..> Ex : 429 / 503
Tx ..> Ex : 404 / 409 / 500
@enduml
```

- **事务共通方针**：所有只读查询贴 `@Transactional(readOnly = true)`；所有写方法贴 `@Transactional(rollbackFor = Exception.class)`；审计留痕必须跨 Bean 走 `Propagation.REQUIRES_NEW`；发外部消息必须绑定 `@TransactionalEventListener(phase = AFTER_COMMIT)`。
- **双云部署与 IaC 协作方针**：Terraform（`infra/gcp/`、`infra/aliyun/`）负责“盖房子”（Cloud Run / FC 3.0 骨架、数据库/Redis/VPC、Pub/Sub/EventBridge、密钥与存储桶），并通过 `lifecycle { ignore_changes }` 忽略容器镜像地址；GitHub Actions `cd.yaml` 负责“换家具”（仅滚动替换镜像标签，绝不覆盖 Terraform 环境变量）。

---

## 四、日本 SIer 基本设计阶段常见但「本项目未用到」的交付物大白话科普

真实日本大型企业项目在基本设计阶段还会产出以下 **6 份核心文档**，虽然 `flsp` 不需要，但你进了日本现场一定会天天打交道：

1. **バッチ基本設計書 & ジョブネット構成図（定时批处理基本设计与作业网图）**
   - **大白话**：用 **JP1**（日立，日本大企市占率第一）或 **Hinemos** 编排夜间几十上百个定时任务的先后依赖图（例如：先等 A 任务导完订单文件 → 再并发跑 B 算佣金和 C 算库存 → 两个都成功才跑 D 出日报）。基本设计必须写清每个 Job 几点跑、超时怎么办、**挂在半路怎么重跑（リラン / リカバリ方針）**。
2. **帳票レイアウト設計書（PDF/Excel 单据版面设计书）**
   - **大白话**：用 Excel 画格子或用 **SVF（ウイングアーク，日本压倒性主流报表引擎）/ JasperReports** 画单据模板，标清楚表头（ヘッダ）、明细行最多印几行自动换页（改頁条件）、合计数印在哪、超长公司名是缩小字号还是自动折行。
3. **ファイル連携 I/F 仕様書（批文件对接规格书）**
   - **大白话**：日本很多银行、物流、零售总部的老系统不提供 REST JSON，而是半夜通过 **SFTP** 扔一个 **CSV** 或**固定长度文本文件（固定長ファイル）**过来。基本设计必须精确写清：编码是 **Shift-JIS（MS932）** 还是 **UTF-8（有无 BOM）**、换行符是 Windows 的 `CRLF` 还是 Linux 的 `LF`、有没有双引号包围、第 1 行是不是标题行、最后一行有没有件数校验尾行（トレーラレコード）！
4. **コード定義書（区分値マスタ / 全局字典编码表）**
   - **大白话**：大企业系统里状态通常不存英文长单词，而是存定长代码（如 `01: 仮登録`、`02: 本登録`、`09: 退会済`），并由一份全系统统一的《コード定義書》集中管理，防止 A 模块把 `1` 当启用、B 模块把 `1` 当禁用。
5. **データ移行基本設計書（老系统数据迁移基本设计）**
   - **大白话**：画出“旧库 A 表的 X 列 → 经过什么清洗转换规则 → 落到新库 B 表的 Y 列”的映射大表（マッピング表），以及异常数据（比如旧库里的非法日期 `9999/99/99`）怎么退避处理。
6. **バックアップ・リカバリ・DR 設計（灾备恢复）与監視設計書（监控告警设计）**
   - **大白话**：定量定下两个关键指标——**RPO（能容忍最多丢几分钟数据）** 与 **RTO（地震/机房挂了之后必须在几小时内恢复营业）**；监控设计书则写明 CPU 超过 80% 或日志出现 `ERROR` 时，发邮件还是半夜打电话叫值班人员起床（エスカレーション）。

---

## 五、【レビュー観点】日本现场《基本設計書》评审挑刺清单与阶段出口门禁

1. **CRUD マトリクス完整性**：有没有任何一张表没被创建（无 `C`）或永远没人读（无 `R`）？
2. **字段长度与校验对齐**：API 入参的 `@Size(max = ...)` 与物理表的 `VARCHAR(...)` 是否 100% 一致？（防应用层放行、入库时报 SQL 截断！）
3. **跨服务边界与解耦检查**：是否存在跨微服务 Schema 建物理外键、或者直接跨库查对方私表的架构违规？
4. **前后端字段命名对齐**：后端 `@JsonProperty` 蛇形键名（如 `visitor_name`、`tech_stack`）与前端 [fl_02_bdd.md](./fl_02_bdd.md) 的 Freezed `@JsonKey` 是否逐字完全一致？
5. **异常与边界兜底检查**：400/401/403/404/409/429/503/500 每种错误码是否都分配了明确触发条件？下游挂了有没有明确降级路径？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] 系统架构、方式比较、7 张物理表 + 2 类 Redis 键、CRUD 矩阵、全部 21 组 REST 端点与 2 类 CloudEvents I/F 仕様均已定稿；
- [x] 与 [fl_02_bdd.md](./fl_02_bdd.md)、[th_02_bdd.md](./th_02_bdd.md) 完成跨端接口字段与错误码一致性核对（**整合性チェック**）；
- [x] 基本设计评审通过，正式放行进入下一阶段：[后端详细设计文档（sp_03_ddd.md）](./sp_03_ddd.md)。
