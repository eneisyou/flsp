# 后端（Spring）01 需求定义文档（要件定義書 / RDD）

> **【文件定位】**
> - **所属技术线与工程阶段**：Spring 后端 10 模块（`ja_lib_common`、`sp_lib_config`、`sp_svc_resume_{jpa,mybatis}`、`sp_svc_visitor_{jpa,mybatis}`、`sp_svc_twin_{r4j,vt}`）→ 日本 IT 瀑布开发第 1 阶段：**需求定义文档（要件定義書 / RDD：Requirements Definition Document）**。
> - **上游输入（インプット）**：客户/业务方提出的 **RFP（提案依頼書）**、开发方提交的 **提案書**、项目范围与预算契约（**見積書・請負/準委任契約書**）以及启动会决议（**キックオフ議事録**）。
> - **下游输出（アウトプット）**：经客户签字确认（**合意形成・サインオフ**）的本《要件定義書》，直接作为下一阶段 [后端基本设计文档（sp_02_bdd.md）](./sp_02_bdd.md) 的设计依据，并跨过整个 V 字模型与最后一阶段 [后端受入测试（sp_06_uat.md）](./sp_06_uat.md) 一一对应验货（全景 V 字闭环见 [flsp_v_model_lifecycle.puml](./uml/flsp_v_model_lifecycle.puml)）。
> - **跨端同阶段协同文档**：前台展示站需求见 [Flutter Web 需求定义文档（fl_01_rdd.md）](./fl_01_rdd.md)，管理后台需求见 [Thymeleaf 需求定义文档（th_01_rdd.md）](./th_01_rdd.md)。

---

## 一、阶段定位与来龙去脉：需求定义之前发生了什么？为什么这步决定项目生死？

**【作用与原理】**
很多刚入行的新手一上来就直接写代码、建数据库表，结果写到一半被甲方一句“我当初以为这里能自动导出 Excel”或者“我以为留言不用审核直接显示”直接打翻重来。在日本 IT 业界（尤其是大型 SIer、金融与企业级系统开发），**要件定義（RD）** 的本质不是“写技术方案”，而是**开发方（ベンダー / SE）与需求方（ユーザー / 発注者）之间把“到底做什么、做到什么程度、以及明确不做什么”白纸黑字钉死的法律级与工程级契约**。

为了让小白彻底搞懂要件定義的**来龙去脉**，必须先看清在“要件定義”开始之前，日本 IT 项目是怎么一步步立项的：

```plantuml
@startuml
title 日本 IT プロジェクト立項から要件定義（RD）までの流れ
skinparam shadowing false
start
:① 発注者（顧客）提出 **RFP（提案依頼書）**\n（想解决什么业务痛点、大概预算和希望上线日期）;
:② 開発側（SIer）提交 **提案書** 与 **概算見積書**\n（技术方向、工期人月、报价方案）;
:③ 商談与 **契約締結**\n（分清 **請負契約** 交付成果物责任 vs **準委任契約/SES** 投入工时责任）;
:④ **キックオフ（Kickoff 启动会）**\n（双方体制图、会议节奏、沟通渠道、課題管理规则对齐）;
:⑤ **要件定義（RD / 本阶段）**\n（通过ヒアリング访谈把模糊愿望变成精确的業務要件・機能要件・非機能要件）;
:⑥ **要件定義レビュー & 承認（サインオフ）**\n（双方签字冻结基线，此后新增需求必须走変更管理追加费用/工期！）;
stop
@enduml
```

- **【规则级别】`[業界標準]`**：日本瀑布开发中有一条铁律——**要件定義阶段改一个字的成本是 1，到了基本设计阶段改是 10，到了系统集成测试（SIT）甚至上线前才发现需求理解错了，返工成本（手戻りコスト）是 100 倍**。因此本阶段绝不能用“大概”“差不多”“尽量快一点”这类模糊词，所有业务边界和性能指标都要写清楚。

---

## 二、【現場用語】本阶段日本 IT 现场高频术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **要件定義（RD / RDD）** | 需求定义 / 需求定义书 | 把客户口头模糊的“要求（ようきゅう）”，经 SE 专业梳理并确认可行后，落盘为系统必须实现的“要件（ようけん）”。 |
| **要求（ようきゅう） vs 要件（ようけん）** | 客户愿望 vs 系统正式需求 | 客户说“我想网站炫酷又能防刷”叫**要求**；SE 把它翻译成“访客提交接口单 IP 每分钟限流 10 次，超限返回 HTTP 429 并独立落审计表”才叫**要件**。 |
| **ヒアリング（Hearing）** | 需求调研访谈 | 上流 SE 拿着问题清单去和业务部门负责人面对面问业务流程、异常分支和现行痛点的过程。 |
| **スコープ（Scope） / 対象外** | 范围 / 明确不做清单 | 日本现场防扯皮第一神器！不仅要写清“我们要做什么（対象範囲）”，更要白纸黑字写清“本次绝不做什么（対象外 / Out of Scope）”。 |
| **As-Is（現状） / To-Be（あるべき姿）** | 现状业务 / 目标业务 | 先把没做系统前人工怎么干（As-Is）画出来，再画系统上线后怎么跑（To-Be），两张图一对比，系统价值立竿见影。 |
| **非機能要件（NFR） / 非機能要求グレード** | 非功能需求 / IPA 6 大分级 | 除了“能干什么业务”之外，系统得有多稳、多快、多安全、好不好运维。日本业界通用政府机构 **IPA（情報処理推進機構）** 发布的 6 大类标准。 |
| **請負（うけおい） vs 準委任（じゅんいにん）** | 成果交付合同 vs 工时委任合同 | 请负合同要求开发方对最终可运行成果负责且通常带瑕疵担保责任；准委任只对专业作业过程负责，不包最终结果。 |
| **手戻り（てもどり）** | 返工 / 倒退重做 | 下游写代码或测到一半，发现上游需求漏了或写错了，被迫退回去改文档改代码，是日本 PM 最深恶痛绝的事故。 |
| **トレーサビリティ（Traceability）** | 需求可追溯性 | 给每条需求发固定身份证号（如 `FR-SP-001`），保证后面设计、编码、测试、验收每一环都能顺着编号追回源头。 |
| **懸案事項 / オープンイシュー（Open Issue）** | 待决事项 / 悬而未决的问题 | 调研时客户一时拍不了板的细节（例如“是否要接入付费大模型 Key”），不能假装忘了，必须记进课题管理表规定谁在几号前给答案。 |
| **サインオフ（Sign-off） / 検印** | 正式签字冻结基线 | 客户负责人确认《要件定義書》没问题后签字盖章，标志着需求冻结，之后再提新功能需走**変更管理（Change Request）**。 |

---

## 三、【成果物范本】基于 `flsp` 项目的后端需求定义文档实战

下面我们完全代入“为个人站主（発注者：Eneisyou）构建**个人动态 3D 叙事简历展示站与后台管理全栈系统（`flsp`）**”的真实场景，按日本 SIer 正规格式逐项输出后端侧的全部需求定义成果物。

### 3.1 プロジェクト概要・目的（项目背景与目标）与業務要件（BR）

- **项目名称**：个人动态 3D 叙事简历网站后端微服务群（`flsp` Backend Services）
- **开发形态**：长期坚持 **Monorepo + 15 模块平铺多模块开发**（由统一 GitHub Actions 流水线做增量 CI 与自动 CD），同时承载**真实生产展示与全栈技术对照教材**双重目标。
- **核心業務要件一覧（`BR-*`，全仓三端共享的顶层业务目标）**：

| 業務要件 ID | 業務要件名 | 具体业务目标说明（为什么要做这件事） | 关联端 |
| :--- | :--- | :--- | :--- |
| **`BR-001`** | 个人品牌与履历立体展示 | 访客/面试官打开网址即可流畅浏览站主个人名片、成长履历时间线、技术栈熟练度统计与精选项目作品，且后端响应足够快。 | `sp_` + `fl_` |
| **`BR-002`** | 访客留言、面试邀约与先审后发 | 面试官或技术同行可提交公开留言或私密面试邀约，并能给喜欢的作品点赞；留言默认不公开，必须经站主审核通过后才对外展示，防止垃圾广告污染主页。 | `sp_` + `fl_` + `th_` |
| **`BR-003`** | 7×24 小时 AI 数字分身技术问答 | 当站主不在线时，由 AI 数字分身基于站主实时真实简历数据回答面试官关于架构、项目与经历的追问，并可代为登记面试邀约；哪怕下游波动也能优雅降级回答。 | `sp_` + `fl_` |
| **`BR-004`** | 站主自助维护简历与审核互动 | 站主无需改代码或直连数据库，通过受安全认证保护的后台即可实时更新个人名片、新增/删除精选作品、审核放行或删除访客留言，变更实时同步前台。 | `sp_` + `th_` |
| **`BR-005`** | 低成本双云弹性部署与技术对照教学 | 同一套后端代码可通过环境变量零改造运行在本地、谷歌云海外（Cloud Run）与阿里云国内（FC 3.0）；同时按控制变量保留 JPA/MyBatis、Resilience4j/虚拟线程等平行生产实现供对照学习。 | `sp_` + `fl_` + `th_` |

---

### 3.2 スコープ定義（システム化範囲：対象範囲 vs 対象外）

**【避坑提醒】**
日本现场做要件定義，**「対象外（Out of Scope）」写得越清楚，上线前扯皮就越少**！本表严格对照 `flsp` 真实代码边界编写，绝不夸大或虚构未实现功能：

| 范围分类 | 包含条目 | 边界说明与理由 |
| :--- | :--- | :--- |
| **対象範囲（本次 Phase 1 必做）** | 1. 简历域完整 CRUD + 首屏聚合缓存包 + 技能分类聚合统计 + 作品乐观锁更新 | 由 `sp_svc_resume_jpa`（8081）与 `sp_svc_resume_mybatis`（8181）平行实现。 |
| | 2. 访客域公开留言查询、提交（含滑动窗口限流、`REQUIRES_NEW` 审计、`AFTER_COMMIT` 事件）、后台全量查询/审核/删除、作品原子点赞与浏览计数 | 由 `sp_svc_visitor_jpa`（8082）与 `sp_svc_visitor_mybatis`（8182）平行实现。 |
| | 3. AI 数字分身多轮对话、快捷提问清单、Spring AI 2.0 `@Tool` 工具集、Redis 30 分钟滑动会话、熔断重试限流降级 | 由 `sp_svc_twin_r4j`（8083）与 `sp_svc_twin_vt`（8183）平行实现。 |
| | 4. 双云 Serverless 异步事件（CloudEvents 1.0 HTTP Push + 令牌鉴权 + `eventId` 幂等防重）与统一公共异常处理/审计切面 | 由 `ja_lib_common` 与 `sp_lib_config` 统一承载，通过 `MESSAGING_PROVIDER` 切换。 |
| | 5. 自动化质量门禁、双云 Terraform IaC 基础设施编排与 GitHub Actions CI/CD 流水线 | 覆盖本地 Docker Compose、GCP 与阿里云。 |
| **対象外（本次不做 / 列入 Phase 2 规划）** | 1. **多租户/多站主用户注册与复杂 RBAC 权限表** | 本系统面向单站主个人展示站，管理台采用单管理员内存认证（`InMemoryUserDetailsManager`），不在数据库额外建用户权限表。 |
| | 2. **履历（`t_experience`）的后台在线增删改接口** | 履历节点变更极低频，Phase 1 通过 Liquibase 迁移脚本维护；仅提供随 `/bundle` 下发的只读查询。 |
| | 3. **定时批处理任务（`@Scheduled` / Spring Batch）与 PDF/Excel 报表导出** | 当前无日终结账或印刷单据需求，不建 `scheduler/` 或 `batch/` 目录。 |
| | 4. **基于向量数据库（pgvector）的 RAG 文档切片检索** | 数据库中先预留 `twin` Schema（见 [init-schemas.sql](../../docker/postgres/init-schemas.sql)），Phase 1 直接通过 `@HttpExchange` 实时拉取结构化简历包 + `@Tool` 检索。 |
| | 5. **多副本分布式 Redis Lua 限流** | Phase 1 访客防刷采用单实例内存滑动窗口（`ConcurrentHashMap`）；多实例集群扩容时再平滑升级为 Redis Lua。 |

---

### 3.3 システム化範囲図（コンテキスト図）、ユースケース図与業務フロー図

#### （1）システム化範囲図（コンテキスト図 / Context Diagram）
**【作用与原理】** 在动笔设计内部表和代码之前，先用一张最外层的“黑盒边界图”把**我们的系统管什么、谁来调用我们、我们要依赖哪些外部系统**画清楚，防止团队内部对边界理解不一致。

```plantuml
@startuml
title 后端システム化範囲図（コンテキスト図）
skinparam shadowing false
skinparam rectangle {
  roundcorner 10
}

actor "訪客 / 面接官" as Visitor
actor "站主管理者" as Admin

rectangle "外部フロント・クライアント層" #E8F8F5 {
  [Flutter Web 3D 展示站\n(fl_app_client_*)] as FlutterApp
  [Thymeleaf 管理后台\n(sp_svc_admin_*)] as AdminSSR
}

rectangle "【本設計対象】flsp バックエンドマイクロサービス群" as System #EBF5FB {
  [简历与作品服务\nsp_svc_resume_*] as SvcResume
  [访客互动服务\nsp_svc_visitor_*] as SvcVisitor
  [AI 数字分身服务\nsp_svc_twin_*] as SvcTwin
}

cloud "外部連携・クラウド基盤" #FEF9E7 {
  [PostgreSQL 17\n(resume / visitor Schema)] as PG
  [Redis 7\n(Cache / Session)] as Redis
  [Serverless イベントバス\n(Local / GCP Pub/Sub / Aliyun EB)] as Bus
  [LLM API プロバイダ\n(Spring AI 2.0 経由)] as LLM
}

Visitor --> FlutterApp : 閲覧・いいね・投稿・AI質問
Admin --> AdminSSR : ログイン・編集・承認・削除

FlutterApp --> SvcResume : HTTPS REST JSON
FlutterApp --> SvcVisitor : HTTPS REST JSON
FlutterApp --> SvcTwin : HTTPS REST JSON

AdminSSR --> SvcResume : @HttpExchange 内部連携
AdminSSR --> SvcVisitor : @HttpExchange 内部連携

SvcResume --> PG : JDBC
SvcResume --> Redis : Spring Cache
SvcResume --> Bus : CloudEvents 発行
SvcVisitor --> PG : JDBC
SvcVisitor --> Bus : AFTER_COMMIT 発行
Bus --> SvcVisitor : HTTP Push (/internal/events/**)
Bus --> SvcTwin : HTTP Push (/internal/events/**)
SvcTwin --> Redis : StringRedisTemplate
SvcTwin --> LLM : ChatClient + @Tool
@enduml
```

#### （2）ユースケース図（用例图）与機能構成図（WBS）
**【作用与原理】** 用例图回答“每个角色能对后端干哪几件事”；`@startwbs` 機能構成図则像一棵大树，把庞杂的后端需求切成一块块清晰可估工时、可分派开发的功能模块。

```plantuml
@startuml
title バックエンド ユースケース図（Use Case Diagram）
left to right direction
skinparam shadowing false

actor "訪客 / 面接官\n(via Flutter Web)" as Visitor
actor "站主管理者\n(via Thymeleaf Admin)" as Admin
actor "クラウドイベント基盤\n(Pub/Sub / EventBridge)" as CloudBus

rectangle "flsp バックエンド API 群" {
  usecase "UC-01 首屏简历聚合包与报表查询\n(FR-SP-001, FR-SP-004)" as UC1
  usecase "UC-02 项目详情查询与技能筛选\n(FR-SP-002, FR-SP-003)" as UC2
  usecase "UC-03 作品原子点赞与浏览计数\n(FR-SP-007)" as UC3
  usecase "UC-04 公开留言查询与留言/邀约提交\n(FR-SP-005, FR-SP-006)" as UC4
  usecase "UC-05 AI 数字分身多轮问答与推荐提问\n(FR-SP-009, FR-SP-010)" as UC5
  usecase "UC-06 个人档案维护与作品/技能 CRUD\n(FR-SP-002, FR-SP-003)" as UC6
  usecase "UC-07 全量留言检索、审核放行与删除\n(FR-SP-008)" as UC7
  usecase "UC-08 Serverless 异步事件幂等消费\n(FR-SP-011)" as UC8
}

Visitor --> UC1
Visitor --> UC2
Visitor --> UC3
Visitor --> UC4
Visitor --> UC5

Admin --> UC1
Admin --> UC6
Admin --> UC7

CloudBus --> UC8
@enduml
```

```plantuml
@startwbs
title バックエンド機能構成図（機能階層 WBS）
* flsp バックエンドシステム
** 1. 简历与作品域（sp_svc_resume_jpa / mybatis）
*** 1.1 首屏全量聚合包（含 Redis 缓存）
*** 1.2 个人档案查询与更新
*** 1.3 精选作品 CRUD + 乐观锁并发防覆盖
*** 1.4 技能条件检索 CRUD + 分类聚合统计报表
*** 1.5 简历更新领域事件发布
** 2. 访客互动域（sp_svc_visitor_jpa / mybatis）
*** 2.1 公开已审核留言墙查询
*** 2.2 访客留言/面试邀约提交（防刷限流 + ScopedValue 追踪）
*** 2.3 REQUIRES_NEW 独立子事务审计留痕
*** 2.4 AFTER_COMMIT 异步事件发布 + HTTP Push 幂等消费
*** 2.5 管理台全量查询、审核通过（PATCH）与删除
*** 2.6 作品高并发数据库级原子点赞与浏览递增
** 3. AI 数字分身域（sp_svc_twin_r4j / vt）
*** 3.1 多轮对话接口 + 快捷推荐提问清单
*** 3.2 Spring AI 2.0 @Tool 实时查询简历/搜项目/代提邀约
*** 3.3 跨服务容错保护（熔断 + 重试 + 限流/并发闸门 + 降级）
*** 3.4 Redis 30分钟滑动会话持久化 + 故障切本地内存兜底
** 4. 横切公共与双云基础设施（ja_lib_common / sp_lib_config）
*** 4.1 统一 ApiResponse 响应信封与 ErrorCode 全局异常映射
*** 4.2 @AuditLog AOP 耗时审计与脱敏日志
*** 4.3 双云 CloudEvents 1.0 六边形适配器与入站守卫
*** 4.4 CORS 白名单、Actuator 健康探针与 GraalVM RuntimeHints
@endwbs
```

#### （3）業務フロー図（To-Be 泳道活动图 — 访客提交到审核公开核心闭环）
**【作用与原理】** 泳道图把不同角色/系统的职责用竖道隔开，客户一眼就能确认“谁在什么时候干了什么、如果超限或未审核会走到哪条支路”。

```plantuml
@startuml
title 業務フロー図（To-Be）：訪客メッセージ投稿 → 管理者承認 → 公開表示
skinparam shadowing false

|訪客 (Flutter Web)|
start
:填写姓名、公司、类型、正文并点击提交;

|访客微服务 (sp_svc_visitor_*)|
:校验参数（@Valid）并开启 ScopedValue traceId;
if (1分钟内同客户端超限?) then (超过阈值)
  :REQUIRES_NEW 独立子事务写入审计表\n(outcome = RATE_LIMITED);
  :外层主事务回滚并抛出 429 异常;
  |訪客 (Flutter Web)|
  :提示「请求过于频繁，请稍后再试」;
  stop
else (未超限)
  |访客微服务 (sp_svc_visitor_*)|
  :写入 t_visitor_message\n(默认 approved = false 不公开);
  :REQUIRES_NEW 独立子事务写入审计表\n(outcome = ACCEPTED);
  :主事务提交成功后（AFTER_COMMIT）\n异步发送 CloudEvent 通知;
endif

|訪客 (Flutter Web)|
:收到「提交成功，审核后公开」反馈;

|站主管理者 (Thymeleaf Admin)|
:登录后台进入「访客审核」页面查看待审核列表;
if (审核决策?) then (审核通过)
  |访客微服务 (sp_svc_visitor_*)|
  :PATCH 更新 approved = true;
  |訪客 (Flutter Web)|
  :刷新公开留言墙，该条留言正式对外可见;
  stop
else (删除垃圾留言)
  |访客微服务 (sp_svc_visitor_*)|
  :DELETE 删除该条记录;
  stop
endif
@enduml
```

---

### 3.4 機能要件一覧（后端功能需求总表 — 含全仓追溯 ID）

> **说明**：優先度采用日本和国际通用的 **MoSCoW 法则**：`Must`（一期必须上线，缺一不可）、`Should`（重要且强烈建议一期完成）、`Could`（锦上添花）。每一条 `FR-SP-*` 都会在 [sp_02_bdd.md](./sp_02_bdd.md) 对应具体 API/数据表，并在 [sp_06_uat.md](./sp_06_uat.md) 逐条验货。

| 機能要件 ID | 关联業務要件 | 所属微服务域 | 機能要件概要（做什么、关键业务规则） | 優先度 | 平行实现模块（同等重要） |
| :--- | :---: | :--- | :--- | :---: | :--- |
| **`FR-SP-001`** | `BR-001` | 简历域 | **首屏全量简历聚合包查询**：一次请求返回个人名片、有序履历、全部技能与项目列表，避免前端串行发 4 次请求；结果经缓存加速，任何写操作自动清空缓存防脏读。 | Must | `sp_svc_resume_jpa` ∥ `sp_svc_resume_mybatis` |
| **`FR-SP-002`** | `BR-001`, `BR-004` | 简历域 | **个人档案读写与精选项目 CRUD（含乐观锁）**：支持读取/更新个人名片；支持项目列表查询、按唯一短标识 `slug` 查详情、新增（`slug` 查重防重复）、按 ID 更新（可选传 `expectedVersion` 触发乐观锁防并发覆盖，冲突返回 409）与删除。 | Must | `sp_svc_resume_jpa` ∥ `sp_svc_resume_mybatis` |
| **`FR-SP-003`** | `BR-001`, `BR-004` | 简历域 | **技能矩阵条件检索与 CRUD**：支持按分类 `category` 和最低熟练度 `minProficiency`（0~100）可选组合动态筛选技能，并支持单条查询与增删改。 | Must | `sp_svc_resume_jpa` ∥ `sp_svc_resume_mybatis` |
| **`FR-SP-004`** | `BR-001` | 简历域 | **技能分类聚合与项目全局统计报表**：在数据库层按 `category` 分组计算每类技能数、平均熟练度、最高熟练度，并汇总总技能数、总项目数与精选置顶项目数。 | Should | `sp_svc_resume_jpa` ∥ `sp_svc_resume_mybatis` |
| **`FR-SP-005`** | `BR-002` | 访客域 | **访客留言与面试邀约提交（防刷限流 + 独立审计 + 防假消息）**：接收前台与 AI 分身代发请求，支持 `GUESTBOOK` / `INTERVIEW_INVITE`；新记录默认 `approved=false`；单客户端 1 分钟超限拒收并返回 429，且审计日志必须通过独立子事务留存；主事务提交成功后才发异步事件。 | Must | `sp_svc_visitor_jpa` ∥ `sp_svc_visitor_mybatis` |
| **`FR-SP-006`** | `BR-002` | 访客域 | **公开已审核留言墙查询**：仅返回 `approved=true` 的留言按创建时间倒序排列，严禁泄露未审核记录。 | Must | `sp_svc_visitor_jpa` ∥ `sp_svc_visitor_mybatis` |
| **`FR-SP-007`** | `BR-002` | 访客域 | **作品高并发原子点赞与浏览计数**：按 `project_slug` 返回热度榜单；点赞与浏览递增必须在数据库行锁内原子完成（防并发丢赞），首次互动自动初始化统计行。 | Must | `sp_svc_visitor_jpa` ∥ `sp_svc_visitor_mybatis` |
| **`FR-SP-008`** | `BR-002`, `BR-004` | 访客域 | **管理后台全量留言查看、审核放行与删除**：提供含未审核记录在内的全量列表；支持局部状态更新（`PATCH` 审核通过）与物理删除（目标不存在返回 404）。 | Must | `sp_svc_visitor_jpa` ∥ `sp_svc_visitor_mybatis` |
| **`FR-SP-009`** | `BR-003` | AI 分身域 | **AI 数字分身多轮问答与推荐提问**：接收 `sessionId` 和问题，借助 Spring AI 2.0 `@Tool` 实时拉取简历/搜项目/代发面试邀约；返回中文答复、`tools_used` 列表与 `degraded` 降级标记；提供快捷推荐问题清单。 | Must | `sp_svc_twin_r4j` ∥ `sp_svc_twin_vt` |
| **`FR-SP-010`** | `BR-003` | AI 分身域 | **多轮会话持久化与下游容错降级**：在 Redis 中按 `twin:session:<id>` 存可读 JSON 并每次续期 30 分钟（Redis 故障切本地内存）；调用简历服务具备重试、熔断与限流/并发保护，下游宕机时走降级兜底回答绝不直接吐 500。 | Must | `sp_svc_twin_r4j` ∥ `sp_svc_twin_vt` |
| **`FR-SP-011`** | `BR-005` | 公共与事件域 | **双云 Serverless CloudEvents 1.0 事件收发与幂等防重**：统一出站端口按 `MESSAGING_PROVIDER` 切换 `local` / `gcp-pubsub` / `aliyun-eventbridge`；入站 `/internal/events/**` 强制校验共享令牌并按 `eventId` 幂等去重，防云端重试造成重复消费。 | Should | `ja_lib_common` + `sp_lib_config` + 各业务微服务 |
| **`FR-SP-012`** | `BR-005` | 公共横切域 | **统一 API 响应、错误码、AOP 审计与跨域白名单**：全后端 REST 接口统一包裹 `ApiResponse<T>`（含 `code`、`message`、`data`、`trace_id`、`timestamp`）；统一全局异常处理映射 8 种 `ErrorCode`；`@AuditLog` 记录方法耗时；可配置 Flutter Web CORS 白名单。 | Must | `ja_lib_common` + `sp_lib_config` |

---

### 3.5 非機能要件定義表（严格对标日本 IPA「非機能要求グレード」6 大类）

**【作用与原理】**
在日本 SIer 现场，写非功能需求绝不能自己瞎编几个条目，标准动作是直接搬出日本独立行政法人 **IPA（情報処理推進機構）** 制定的**「非機能要求グレード 6 大分類」**逐项打分和量化。下面把这 6 大类全部落实到 `flsp` 后端的真实指标上：

| IPA 分类 | 非機能要件 ID | 细分项 | 本项目量化目标与实现基准（可验证！） |
| :--- | :--- | :--- | :--- |
| **1. 可用性**<br>（Availability） | `NFR-AV-001` | 稼働率・耐障害性 | 单一业务服务短时不可达时，AI 数字分身与管理后台必须通过熔断/重试/降级保持局部可用，绝不触发级联雪崩。 |
| | `NFR-AV-002` | ヘルスチェック・自動復旧 | 全部 8 个微服务暴露 `/actuator/health`，供 Cloud Run / 阿里云 FC 3.0 探活与异常实例自动替换。 |
| **2. 性能・拡張性**<br>（Performance & Scalability） | `NFR-PF-001` | レスポンスタイム | 首屏简历聚合包缓存命中时 P95 < 50ms；常规数据库 CRUD 接口 P95 < 200ms；AI 数字分身非 LLM 本地模式 < 300ms。 |
| | `NFR-PF-002` | 同時接続・並列制御 | 访客提交接口配置并发上限 `@ConcurrencyLimit(20)`；AI 对话接口配置并发闸门（`vt` 路 `@ConcurrencyLimit(16)` / `r4j` 路 `@Bulkhead` + `@RateLimiter`），保护数据库连接池与 LLM 预算。 |
| | `NFR-PF-003` | コールドスタート（Serverless 扩展） | 支持通过 Buildpacks / 多阶段 Dockerfile 编译 **GraalVM 原生镜像（Native Image）**，实现百毫秒级冷启动，适配按需缩容到 0 的 Serverless 平台。 |
| **3. 運用・保守性**<br>（Operability & Maintainability） | `NFR-OP-001` | 監視・トレース性 | 所有写操作与 AI 请求通过 `X-Trace-Id` 与 Java 25 `ScopedValue` 贯通日志、`t_visitor_audit_log` 及 Redis 会话快照，单凭一个 `trace_id` 可串联排障。 |
| | `NFR-OP-002` | 構成管理・コード品質 | 强制接入 Spotless（格式）、SpotBugs（Java 25 字节码缺陷扫描）、JaCoCo（排除 DTO/实体后业务代码行覆盖率 **≥ 50%**）与 `processAot` 预检。 |
| | `NFR-OP-003` | DB スキーマ版数管理 | 严禁手工上库改表！所有表结构与种子数据通过 Liquibase YAML 迁移脚本版本化管理，且每条变更集附带可回滚的 `rollback` 声明。 |
| **4. 移行性**<br>（Migration） | `NFR-MG-001` | 環境間可搬性・デュアルクラウド | 同一份容器镜像不改一行代码，仅靠环境变量（`PORT`、`SPRING_DATASOURCE_*`、`MESSAGING_PROVIDER`）即可在本地 Docker、GCP Cloud Run 与阿里云 FC 3.0 间迁移运行。 |
| | `NFR-MG-002` | インフラ再現性（IaC） | 双云基础设施全部由 `infra/gcp/` 与 `infra/aliyun/` 的 Terraform 声明式管理，随时可 `apply` 一键重建或 `destroy` 销毁省钱。 |
| **5. セキュリティ**<br>（Security） | `NFR-SC-001` | 入力検証・SQLi 対策 | 所有 REST 入参强制使用不可变 `record` DTO + Jakarta Validation（`@Valid`），严禁将 JPA/MyBatis 实体直接暴露为请求入参防批量赋值漏洞；所有 SQL 严禁字符串拼接（MyBatis 仅用 `#{}` 禁用 `${}`）。 |
| | `NFR-SC-002` | 個人情報マスキング（脱敏） | 访客隐私字段 `contact` 在实体 `@ToString(exclude = "contact")` 与 `t_visitor_audit_log` 中严禁明文落盘打印。 |
| | `NFR-SC-003` | 内部イベント認証・CORS 制御 | 入站 `/internal/events/**` 强制由 `EventPushGuard` 校验共享密钥令牌；跨域白名单通过配置属性精确控制，严禁生产盲开全放行。 |
| **6. システム環境**<br>（Environment） | `NFR-EN-001` | 標準技術スタック | 锁定 JDK 25、Spring Boot 4.2、Gradle 9.9、PostgreSQL 17、Redis 7、UTF-8 编码、编译必开 `-parameters`。 |

---

### 3.6 前提条件・制約条件、用語集与懸案事項管理表

- **前提条件（Assumptions）**：
  1. 本系统单站主定位，简历档案表 `t_profile` 默认维护 1 条主档案记录；
  2. 开发与测试依赖本机 Docker / Colima 运行 PostgreSQL 17、Redis 7 及 Testcontainers；
  3. 线上双云部署遵循“Terraform 管底座、GitHub Actions `cd.yaml` 仅滚镜像”的协作边界。
- **制約条件（Constraints）**：
  1. 全仓长期坚持 **Monorepo + 15 模块平铺结构**，以匹配现行 GitHub Actions 增量 CI/CD；
  2. 同一业务域的两套持久层实现（如 `sp_svc_resume_jpa` 与 `sp_svc_resume_mybatis`）共用同一个 PostgreSQL Schema，因此两者的 Liquibase 变更集必须显式固定完全一致的 `logicalFilePath` 以防校验和冲突。
- **懸案事項管理表（オープンイシュー管理表范本）**：

| 課題 ID | 発生日 | 懸案内容（还没敲定的事） | 担当 | 回答期限 | ステータス | 決定内容 / 対処方針 |
| :--- | :---: | :--- | :---: | :---: | :---: | :--- |
| `ISS-RD-001` | Phase 1 | 生产环境若暂未配置外部付费 LLM API Key，AI 数字分身如何验收？ | SE | RD 完了前 | **クローズ** | 无 LLM Key 时启用内置结构化知识回复引擎，完整保留 `@Tool` 工具能力与降级验证路径。 |
| `ISS-RD-002` | Phase 1 | 同一业务域的 JPA 和 MyBatis 路线能否同时在本机启动方便对比学习？ | SE | RD 完了前 | **クローズ** | 约定端口对称规则：第 1 路线 `8081~8084`，第 2 路线百位加 1 为 `8181~8184`，云端读 `${PORT}`。 |
| `ISS-RD-003` | Phase 1 | 访客表 `t_project_stats` 是否对 `t_project` 建数据库物理外键？ | SE | BD 開始前 | **クローズ** | 禁止跨微服务 Schema 建物理外键，改为通过不可变短标识 `project_slug` 松耦合关联。 |

---

## 四、日本 SIer 要件定義阶段常见但「本项目未用到」的交付物大白话科普

**【对比学习】**
`flsp` 是一个互联网风格的个人简历微服务系统，所以很多传统日本大企业（银行、保险、物流、政务、零售）在要件定義阶段**必交、占一大半篇幅**的交付物本项目用不到。但如果你以后去日本 IT 现场工作，下面这 **5 类交付物** 几乎逃不掉，必须提前认识它们的来龙去脉：

1. **帳票一覧・帳票要件（ちょうひょうようけん — 报表/单据需求）**
   - **大白话是什么**：系统要打印或导出的正式纸质/PDF/Excel 单据清单，比如**請求書（请款单/发票）**、**納品書（送货单）**、**見積書（报价单）**、月度财务汇总表。
   - **日本现场为什么极度重视**：日本企业极其看重格式规范（甚至精确到毫米位置、印章框、折纸后刚好露出收件人地址的信封开窗位置！），所以需求阶段就得定好有哪些单据、是 PDF 还是 Excel、A4 竖排还是横排、用什么纸打印。
   - **为什么本项目没有**：`flsp` 是纯网页展示与在线互动，不需要打印发票或导出财务报表。
2. **バッチ処理一覧（Batch — 夜间/定时批处理需求）**
   - **大白话是什么**：不需要人点按钮、每天凌晨 2 点或每月底由调度器自动跑起来的后台批量任务（比如银行凌晨 0 点算利息、电商凌晨 3 点把昨天订单汇总成财务流水）。
   - **为什么需求阶段就要定**：因为要和客户确认**“跑批时间窗口（夜間バッチ処理時間）”**——比如“凌晨 2:00~4:00 跑批期间，前台网站要不要暂停下单（オンライン停止）？如果跑一半挂了，早上 8 点上班前能不能重跑完？”
   - **为什么本项目没有**：本项目所有点赞、留言、缓存刷新和事件推送都是实时在线触发的，暂无定时轮询或日终汇总需求（[doc/instruct.md](../instruct.md) 里也特别注明了暂未建 `scheduler/` / `batch/` 目录）。
3. **データ移行要件（Data Migration — 老系统数据迁移需求）**
   - **大白话是什么**：真实企业很少从零开始，绝大多数项目是“把用了 15 年的旧 COBOL/旧 Oracle 系统替换成新的 Spring Boot 系统”。旧库里几百万条客户和历史账单怎么洗干净、转码（比如日本老系统常见的 **Shift-JIS / EUC-JP** 转 **UTF-8**，外字/旧汉字怎么处理）、分几批搬进新库，这就是データ移行要件。
   - **大坑警告**：很多项目系统本身写好了，最后栽在数据迁移上（旧库里充满脏数据、手机号格式五花八门、重复客户一大堆），所以日本大项目甚至会给“データ移行”单独配一个小组！
   - **为什么本项目没有**：`flsp` 是全新绿地项目（グリーンフィールド），只需通过 Liquibase 初始化干净的种子数据即可。
4. **既存システム廃止・業務切替要件（旧系统下线与业务切换）**
   - **大白话是什么**：新系统上线那天，全国几百个门店的营业员怎么从旧系统切到新系统？是一夜之间全切（**一斉切替**），还是先挑 3 个试点分店试跑（**段階切替**），旧服务器的数据按法律要封存几年才允许销毁？
5. **法対応・コンプライアンス要件（法律法规与行业合规要件）**
   - **大白话是什么**：日本特定行业的硬性法律红线，比如处理客户姓名住址要符合**個人情報保護法**、开电子发票要符合**インボイス制度（適格請求書）**与**電子帳簿保存法**、做银行系统必须遵守 **FISC 安全対策基準**。本项目虽非企业财务系统，但我们依然在 `NFR-SC-002` 中主动落实了访客联系方式 `contact` 脱敏防日志泄露的良好隐私习惯。

---

## 五、【レビュー観点】日本现场《要件定義書》评审挑刺清单与阶段出口门禁

在把这份《要件定義書》拿去和客户/PM 开 **要件定義レビュー（需求评审会）** 之前，日本老 SE 一定会拿下面这张清单逐条挑刺：

1. **模糊词清零检查（曖昧表現の排除）**：全文搜一遍“なるべく早く（尽量快）”“適切に（合适地）”“など（等等）”——凡是无法客观测试验证的形容词必须改成具体数字或明确枚举！
2. **対象外（Out of Scope）明确性检查**：有没有把客户可能“默认以为包含”的功能（如多用户权限、履历后台编辑、PDF 导出）明确写进“対象外”并请客户当面点头确认？
3. **异常与边界业务覆盖检查**：不仅写了“访客提交留言成功”，有没有写清楚“1 分钟连发 20 条垃圾广告怎么办”“下游微服务断网怎么办”“两个人同时改同一个作品怎么办”？
4. **非功能指标可落地性检查**：`NFR-*` 里的每一条是否都有技术手段兜底、且和预算匹配？（例如不要在个人免费额度云项目里乱写“可用性 99.999% 异地多活”这种花大钱却落不了地的指标。）
5. **ID 唯一性与跨端一致性检查**：本篇的 `BR-*`、`FR-SP-*` 与 [fl_01_rdd.md](./fl_01_rdd.md)、[th_01_rdd.md](./th_01_rdd.md) 里的需求是否存在矛盾（例如前台要求匿名可看全部留言，后端却规定未审核不返回——必须保持口径 100% 一致）？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] 全部業務要件（`BR-001`~`005`）、后端機能要件（`FR-SP-001`~`012`）与 IPA 6 大类非機能要件均已发号定稿；
- [x] `対象範囲` 与 `対象外` 边界清晰，无高风险未决懸案事項（Open Issue）；
- [x] 発注者（站主）与开发负责人完成 **サインオフ（签字冻结）**，正式放行进入下一阶段：[后端基本设计文档（sp_02_bdd.md）](./sp_02_bdd.md)。
