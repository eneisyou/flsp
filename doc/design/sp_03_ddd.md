# 后端（Spring）03 详细设计文档（詳細設計書 / DDD / 内部設計）

> **【文件定位】**
> - **所属技术线与工程阶段**：Spring 后端 10 模块 → 日本 IT 瀑布开发第 3 阶段：**详细设计文档（詳細設計書 / DD / DDD：Detailed Design Document，日本现场也常称「内部設計」）**。
> - **上游输入（インプット）**：已冻结的 [后端基本设计文档（sp_02_bdd.md）](./sp_02_bdd.md)（架构、方式、7 张物理表、全部 REST/事件 I/F 与共通方针）。
> - **下游输出（アウトプット）**：直接指导程序员敲代码（PG）与写单元测试（UT）的“施工级蓝图”，输入给 [后端实装单体测试（sp_04_put.md）](./sp_04_put.md)，且每一个方法分支和状态转换都将在 `sp_04_put.md` 中通过 C0/C1 单体测试逐条验证。
> - **跨端同阶段协同文档**：前台内部架构与三套状态管理设计见 [Flutter Web 详细设计文档（fl_03_ddd.md）](./fl_03_ddd.md)，后台模板与双路线交互设计见 [Thymeleaf 详细设计文档（th_03_ddd.md）](./th_03_ddd.md)。

---

## 一、阶段定位与大白话理解：详细设计要写到什么程度才算合格？

**【作用与原理】**
在日本瀑布开发中，衡量一份《詳細設計書》合不合格有一个极其实用的黄金标准：**“把这份文档交给一个没参与过前面讨论的普通程序员（PG），他不需要天天跑来问你‘这里报错该抛 400 还是 409’、‘这里事务要不要回滚’、‘这条 SQL 怎么防注入’，照着文档就能老老实实把代码和单元测试全部写出来！”**

也就是说，详细设计把基本设计里的“黑盒”彻底打开，细化到 **6 样核心蓝图**：
1. **包结构与类职责（パッケージ・クラス設計）**；
2. **核心业务的精确时序图（シーケンス図：必须含异常和回滚分支！）**；
3. **状态迁移图 & 状态迁移表（状態遷移図・状態遷移表）**；
4. **多条件组合决定表（ディシジョンテーブル — 日本详细设计王牌工具！）**；
5. **具体方法处理步骤（メソッド処理仕様書）**；
6. **精确 SQL / JPQL 与数据库迁移设计（SQL 設計書 + Liquibase）**。

---

## 二、【現場用語】详细设计阶段日本现场高频术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **内部設計（ないぶせっけい）** | 内部设计（详细设计的别称） | 站在程序内部视角，细化类、方法、事务边界、锁机制、SQL 语句和异常分支。 |
| **クラス図 / シーケンス図** | 类图 / 时序图 | 类图看静态结构（谁依赖谁），时序图看动态顺序（从上到下谁先调谁、异常时走哪条 `alt` 分支）。 |
| **状態遷移図・状態遷移表** | 状态迁移图与状态迁移表 | 图用来直观理解，表（行=当前状态、列=触发事件、格=目标状态与动作）用来**100% 穷举防漏**，连“非法状态收到事件该报什么错”都能查出来！ |
| **ディシジョンテーブル（決定表）** | 决策表 / 条件组合矩阵 | 当一个方法有 3~4 个 `if` 条件互相组合时，写文字能把人绕晕；画成上面条件 `Y/N`、下面动作 `○/×` 的表格，逻辑一目了然，还能直接转成单元测试用例！ |
| **処理フロー（フローチャート / アクティビティ図）** | 处理流程图 | 把单个方法内部的校验、循环、分支和异常抛出一步步串出来。 |
| **SQL 設計書 / クエリ仕様書** | SQL 设计书 | 写出核心查询、更新、分组聚合的精确 SQL/JPQL、绑定参数、排序规则与索引命中预期。 |
| **共通部品（きょうつうぶひん）** | 公共基础组件 | 全系统复用的基础库（本项目的 `ja_lib_common` 和 `sp_lib_config`），必须在详细设计里定好契约和条件装配规则，避免各业务组重复造轮子。 |
| **AOP / プロキシ自己呼出（Self-Invocation）** | 代理同类自调用陷阱 | Spring 里同一个类内 `this.methodB()` 不会经过代理，导致 `@Transactional(REQUIRES_NEW)` 或 `@Cacheable` 静默失效，详细设计拆出 `manager/` 独立 Bean 正是为了从设计期根治这个坑！ |

---

## 三、【成果物范本】基于 `flsp` 项目的后端详细设计文档实战

### 3.1 バックエンド 4 層パッケージ構成与クラス図（JPA ∥ MyBatis 平行对照）

本后端 6 个业务微服务全部遵循**顶层平铺 4 层架构**（控制器 → 服务层 → 通用能力/外部集成层 → 持久化层），所有平行模块对外契约一致，内部仅在持久层（`repository/` ∥ `mapper/`）或容错模型（`r4j` ∥ `vt`）处分叉：

```plantuml
@startuml
title バックエンド 4 層クラス構成図（JPA 路線 ∥ MyBatis 路線 対照）
skinparam shadowing false
skinparam classAttributeIconSize 0

package "共通ライブラリ（全サービス自動適用）" #F4ECF7 {
  class "ApiResponse<T>" as ApiResp
  class "BusinessException / ErrorCode" as BizEx
  interface "DomainEventPublisher" as EventPort
  class "GlobalExceptionHandler" as ExHandler
  class "AuditAspect (@AuditLog)" as AuditAop
}

package "第1層：Web 接入層 (controller / dto)" #EBF5FB {
  class ResumeController {
    +getBundle(): ApiResponse<ResumeBundleDto>
    +updateProject(id, expectedVersion, req): ApiResponse<ProjectDto>
    +listSkills(category, minProficiency): ApiResponse<List<SkillDto>>
  }
  class UpsertProjectRequest <<record>>
}

package "第2層：業務サービス層 (service / context)" #E8F8F5 {
  class ResumeJpaService <<JPA 路線>> {
    +@Transactional(readOnly=true) getBundle()
    +@Transactional(rollbackFor=Exception) updateProject(...)
  }
  class ResumeMybatisService <<MyBatis 路線>> {
    +@Transactional(readOnly=true) getBundle()
    +@Transactional(rollbackFor=Exception) updateProject(...)
  }
}

package "第3層：汎用能力・イベント層 (manager / event)" #FEF9E7 {
  class ResumeCacheManager {
    +@Cacheable("resumeBundle") loadBundle(Supplier)
    +@CacheEvict(allEntries=true) evictAll()
  }
  class ResumeEventPublisher {
    +publishResumeUpdated(action, target)
  }
}

package "第4層：データ永続化層（二選一・混在禁止）" #FDEDEC {
  interface "ProjectRepository\n(extends JpaRepository)" as JpaRepo <<JPA 路線>>
  class "ProjectEntity\n(@Entity + @Version)" as JpaEntity <<JPA 路線>>
  interface "ProjectMapper\n(@Mapper + CAS SQL)" as MbMapper <<MyBatis 路線>>
  class "ProjectEntity\n(純 POJO + version)" as MbEntity <<MyBatis 路線>>
}

ResumeController --> UpsertProjectRequest
ResumeController --> ResumeJpaService : 8081
ResumeController --> ResumeMybatisService : 8181

ResumeJpaService --> ResumeCacheManager
ResumeJpaService --> ResumeEventPublisher
ResumeJpaService --> JpaRepo
JpaRepo --> JpaEntity

ResumeMybatisService --> ResumeCacheManager
ResumeMybatisService --> ResumeEventPublisher
ResumeMybatisService --> MbMapper
MbMapper --> MbEntity

ResumeEventPublisher --> EventPort
ResumeController ..> ApiResp
ExHandler ..> BizEx
@enduml
```

---

### 3.2 三大核心业务场景シーケンス図（含正常系与異常系分支）

#### 场景 1：简历首屏缓存读 + 乐观锁并发防覆盖更新（`sp_svc_resume_jpa` ∥ `sp_svc_resume_mybatis`）

```plantuml
@startuml
title シーケンス図 1：作品更新（楽観ロック衝突 409 ＆ キャッシュ無効化）
skinparam shadowing false

actor "Admin / API 呼出元" as Caller
participant "ResumeController" as Ctrl
participant "ResumeJpaService /\nResumeMybatisService" as Svc
participant "ResumeCacheManager\n(@CacheEvict)" as Cache
participant "ProjectRepository (JPA) /\nProjectMapper (MyBatis)" as Dao
participant "ResumeEventPublisher" as Pub

Caller -> Ctrl : PUT /api/v1/resume/projects/{id}?expectedVersion=0\nBody: UpsertProjectRequest
Ctrl -> Ctrl : @Valid 校验 slug 正则、必填、最大长度
Ctrl -> Svc : updateProject(id, req, expectedVersion=0)
activate Svc

Svc -> Dao : findById(id)
alt 记录不存在
  Dao --> Svc : Optional.empty()
  Svc --> Caller : 抛 BusinessException(NOT_FOUND 404)
else 记录存在（当前库内 version = 1，已被他人改过）
  Dao --> Svc : ProjectEntity(version = 1)
  group 路线块 A：JPA（sp_svc_resume_jpa）
    Svc -> Svc : 检查 expectedVersion(0) != entity.version(1)\n（或提交时 Hibernate WHERE version=0 影响0行抛 OptimisticLockingFailureException）
    Svc --> Caller : 抛 BusinessException(CONFLICT 409)
  end
  group 路线块 B：MyBatis（sp_svc_resume_mybatis）
    Svc -> Dao : updateWithOptimisticLock(entity with version=0)\nSQL: SET ..., version=version+1 WHERE id=#{id} AND version=#{version}
    Dao --> Svc : 受影响行数 = 0
    Svc --> Caller : 抛 BusinessException(CONFLICT 409)
  end
else 版本号一致（version = 0，正常更新）
  Svc -> Dao : 执行更新（version 0 -> 1）
  Dao --> Svc : 更新成功
  Svc -> Cache : evictAll() 清空 resumeBundle::default
  Svc -> Pub : publishResumeUpdated("PROJECT_UPDATED", slug)
  Svc --> Ctrl : 返回最新 ProjectDto
  Ctrl --> Caller : 200 OK ApiResponse<ProjectDto>
end
deactivate Svc
@enduml
```

#### 场景 2：访客留言提交事务全景 + CloudEvents 幂等消费（`sp_svc_visitor_jpa` ∥ `sp_svc_visitor_mybatis`）
> **【调用链路】** 源码注释内亦已内嵌核心子图，见 [VisitorService.java (MyBatis)](../../sp_svc_visitor_mybatis/src/main/java/me/eneisyou/sp_svc_visitor_mybatis/service/VisitorService.java) 与 [VisitorService.java (JPA)](../../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/service/VisitorService.java)。

```plantuml
@startuml
title シーケンス図 2：訪客メッセージ投稿（Tx全景）＆ Serverless HTTP Push 冪等消費
skinparam shadowing false

actor "訪客 (Flutter)" as User
participant "VisitorController\n(ScopedValue)" as Ctrl
participant "VisitorService\n(主Tx A · rollbackFor)" as Svc
participant "VisitorAuditManager\n(子Tx B · REQUIRES_NEW)" as Audit
participant "VisitorEventPublisher\n(AFTER_COMMIT + @Async)" as Pub
participant "EventPushGuard +\nCloudEventPushDecoder" as Guard
participant "VisitorEventPushController" as InCtrl

User -> Ctrl : POST /api/v1/visitor/messages (Header: X-Trace-Id)
Ctrl -> Ctrl : ScopedValue.where(TRACE_ID, traceId).call(...)
Ctrl -> Svc : submitMessage(req, clientKey)
activate Svc
note over Svc : 依次穿过 @AuditLog -> @ConcurrencyLimit(20) -> @Transactional(主Tx A)

alt 滑动窗口 1分钟提交次数 > maxSubmissionsPerMinute
  Svc -> Audit : recordAudit("SUBMIT_MESSAGE", "RATE_LIMITED", clientKey, detail)
  activate Audit #FEF9E7
  Audit -> Audit : 开启独立子Tx B -> INSERT t_visitor_audit_log -> COMMIT B!
  deactivate Audit
  Svc --> Ctrl : 抛 BusinessException(TOO_MANY_REQUESTS 429)\n主Tx A 回滚（ROLLBACK A）
  note right of Pub : 主Tx A 回滚 -> AFTER_COMMIT 监听器静默丢弃，绝不发假事件！
  Ctrl --> User : 429 Too Many Requests
else 校验与限流通过
  Svc -> Svc : 写入 t_visitor_message (approved=false)\n[JPA: save() ∥ MyBatis: insert()]
  Svc -> Audit : recordAudit("SUBMIT_MESSAGE", "ACCEPTED", clientKey, detail)
  activate Audit #FEF9E7
  Audit -> Audit : 独立子Tx B 提交审计记录（严禁含 contact 隐私）
  deactivate Audit
  Svc -> Pub : ApplicationEventPublisher.publishEvent(event)
  Svc --> Ctrl : 主Tx A 正式 COMMIT 成功
  Ctrl --> User : 200 OK ApiResponse<VisitorMessageDto>(trace_id)

  Pub -> Pub : 虚拟线程异步触发 -> DomainEventPublisher.publish(CloudEventEnvelope)
  Pub -> InCtrl : Cloud HTTP Push -> POST /internal/events/visitor
  InCtrl -> Guard : verifyToken() + tryAcquireIdempotency(eventId)
  alt 令牌无效
    Guard --> InCtrl : 401 Unauthorized
  else 重复投递（eventId 已消费）
    Guard --> InCtrl : 200 OK (skipped=true，幂等防重)
  else 首次合法投递
    InCtrl -> InCtrl : 解码信封并完成下游异步处理 -> 200 OK
  end
end
deactivate Svc
@enduml
```

#### 场景 3：AI 数字分身容错切面顺序 + `@Tool` + Redis 会话（`sp_svc_twin_r4j` ∥ `sp_svc_twin_vt`）
> **【避坑提醒】** 关于为何必须把 Spring 7 的 `beforeExistingAdvisors` 改为 `false`，同时见源码内嵌对比图：[TwinResilienceConfig.java](../../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/config/TwinResilienceConfig.java)。

```plantuml
@startuml
title シーケンス図 3：AI デジタルツイン対話（容錯切面順序・@Tool・Redis 30分セッション）
skinparam shadowing false

actor "面接官 (Flutter)" as User
participant "TwinController" as Ctrl
participant "TwinChatService" as ChatSvc
participant "TwinKnowledgeService\n(外:CircuitBreaker -> 内:Retry)" as KnowSvc
participant "ResumeHttpClient\n(@HttpExchange)" as ResumeCli
participant "TwinResumeAiTools\n(Spring AI @Tool)" as Tools
participant "TwinSessionManager\n(StringRedisTemplate)" as Session

User -> Ctrl : POST /api/v1/twin/chat {session_id, question}
note over Ctrl : [VT 路线] 额外通过 ScopedValue 绑定 traceId
Ctrl -> ChatSvc : chat(req)
note over ChatSvc
  并发保护平等分块：
  [R4j 路线] 平台线程 + @RateLimiter + @Bulkhead
  [VT 路线] 虚拟线程 + Spring 7 @ConcurrencyLimit(16)
end note

ChatSvc -> KnowSvc : loadResumeBundle()
activate KnowSvc
alt 断路器 CLOSED（正常通路）
  KnowSvc -> ResumeCli : GET /api/v1/resume/bundle（失败时内层指数退避重试最多 3 次）
  alt 重试内恢复成功
    ResumeCli --> KnowSvc : ResumeBundleDto (degraded = false)
  else 3 次全失败
    KnowSvc -> KnowSvc : 计入断路器失败率 -> 触发 fallbackMethod 返回本地缓存/兜底数据 (degraded = true)
  end
else 断路器 OPEN（已跳闸保护）
  KnowSvc -> KnowSvc : 直接快速失败，不发任何下游 HTTP 请求，秒走 fallbackMethod (degraded = true)
end
deactivate KnowSvc

ChatSvc -> Tools : 按需调用 @Tool（queryResumeProfileSummary / searchPortfolioProjects / submitInterviewInvite）
ChatSvc -> Session : recordTurn(sessionId, question, answer)
alt redis-enabled=true 且 Redis 正常
  Session -> Session : StringRedisTemplate.opsForValue().set("twin:session:"+id, json, 30m)
else 未开启或 Redis 闪断
  Session -> Session : 自动切入 fallbackMemoryStore (ConcurrentHashMap)，打印告警不报错
end

ChatSvc --> Ctrl : TwinChatResponseDto(answer, tools_used, degraded)
Ctrl --> User : 200 OK ApiResponse<TwinChatResponseDto>
@enduml
```

---

### 3.3 状態遷移図 & 状態遷移表（断路器状态机 & 访客留言生命周期）

```plantuml
@startuml
title 状態遷移図：Resilience4j 断路器（CircuitBreaker）三態遷移
skinparam shadowing false
[*] --> CLOSED
CLOSED --> OPEN : 滑动窗口内失败率 >= 阈值\n(自动跳闸止损)
OPEN --> HALF_OPEN : 等待冷却时长结束\n(waitDurationInOpenState)
HALF_OPEN --> CLOSED : 放行少量探针请求全部成功\n(下游恢复健康)
HALF_OPEN --> OPEN : 探针请求仍然失败\n(重新进入冷却)
@enduml
```

**状態遷移表（访客留言 `t_visitor_message` 生命周期）**：

| 当前状态 \ 触发事件 | 访客提交（未超限） | 访客提交（超限 429） | 站主审核通过（`PATCH /approve`） | 站主删除（`DELETE`） | 前台公开查询（`GET /messages`） |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **不存在（初期）** | → **待审核 (`approved=false`)**<br>+ 审计 `ACCEPTED` + 发事件 | → **保持不存在（回滚）**<br>+ 审计 `RATE_LIMITED` | 报 **404 NOT_FOUND** | 报 **404 NOT_FOUND** | 不返回 |
| **待审核 (`approved=false`)** | *(新记录)* | *(新记录)* | → **已公开 (`approved=true`)** | → **已物理删除** | 过滤不可见（保障安全） |
| **已公开 (`approved=true`)** | *(新记录)* | *(新记录)* | 保持 **已公开**（幂等返回 200） | → **已物理删除** | 正常返回展示 |

---

### 3.4 ディシジョンテーブル（決定表 — 日本详细设计多条件排错王牌）

#### 決定表 A：项目更新乐观锁校验逻辑（`ResumeJpaService` ∥ `ResumeMybatisService`）

| 条件 / 动作 | 规则 1 | 规则 2 | 规则 3 | 规则 4 | 规则 5 |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **C1**: 目标 `id` 在 `t_project` 中存在？ | N | Y | Y | Y | Y |
| **C2**: 请求修改后的新 `slug` 与其他记录冲突？ | - | Y | N | N | N |
| **C3**: 调用方传入了 `expectedVersion`？ | - | - | Y | Y | N |
| **C4**: 版本号与当前数据库一致（或并发更新影响 1 行）？ | - | - | N | Y | Y |
| **A1**: 抛出 `404 NOT_FOUND` | ○ | | | | |
| **A2**: 抛出 `400 BAD_REQUEST`（slug 重复） | | ○ | | | |
| **A3**: 抛出 `409 CONFLICT`（乐观锁冲突） | | | ○ | | |
| **A4**: 执行更新（`version + 1`）、清空缓存、发事件并返回 `200` | | | | ○ | ○ |

#### 決定表 B：双云 CloudEvents 适配器装配与入站守卫（[CloudMessagingAutoConfiguration.java](../../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/CloudMessagingAutoConfiguration.java)）

| 条件 / 动作 | 规则 1 | 规则 2 | 规则 3 | 规则 4 |
| :--- | :---: | :---: | :---: | :---: |
| **C1**: `MESSAGING_PROVIDER` 配置值 | 缺省 / `local` | `gcp-pubsub` | `aliyun-eventbridge` | 容器已有自定义 `DomainEventPublisher` Bean |
| **A1**: 装配 `LocalDomainEventPublisher` | ○ | | | |
| **A2**: 装配 `GcpPubSubRestEventPublisher` | | ○ | | |
| **A3**: 装配 `AliyunEventBridgeHttpEventPublisher` | | | ○ | |
| **A4**: 自动配置退让（`@ConditionalOnMissingBean`） | | | | ○ |

---

### 3.5 SQL 設計書（平等分块对比：JPA 路线 ∥ MyBatis 路线）

#### 块 A：纯 Spring Data JPA 路线（`sp_svc_resume_jpa` & `sp_svc_visitor_jpa`）

| 业务操作 | Repository 方法 | 实际 JPQL / JPA 机制 | 关键防坑设计 |
| :--- | :--- | :--- | :--- |
| 技能分类聚合 | `SkillRepository#aggregateByCategory()` | `SELECT new ...SkillCategoryStatDto(s.category, COUNT(s), AVG(s.proficiency), MAX(s.proficiency)) FROM SkillEntity s GROUP BY s.category ORDER BY COUNT(s) DESC` | 用 JPQL 构造器表达式直接投影到不可变 `record`，避免返回 `Object[]` 强转出错。 |
| 技能动态筛选 | `SkillRepository#findByFilters(category, minProficiency)` | `WHERE (:category IS NULL OR LOWER(s.category) = LOWER(:category)) AND (:minProficiency IS NULL OR s.proficiency >= :minProficiency)` | 同一条 JPQL 支持单条件、双条件或全空查询。 |
| 作品乐观锁更新 | `ProjectEntity.version` 标注 `@Version` | Hibernate 提交时自动生成 `UPDATE t_project SET ..., version=? WHERE id=? AND version=?` | 实体严禁贴 Lombok `@Data`，仅用 `@Getter`/`@Setter`/`@EqualsAndHashCode(onlyExplicitlyIncluded = true)`。 |
| 作品原子点赞 | `ProjectStatsRepository#incrementLikeCountAtomically` | `@Modifying(clearAutomatically = true, flushAutomatically = true)` + `@Query("UPDATE ProjectStatsEntity p SET p.likeCount = p.likeCount + 1, p.updatedAt = :now WHERE p.projectSlug = :slug")` | 必须配 `clearAutomatically = true`，否则紧接着查同一行会从 Hibernate 一级缓存读到旧点赞数！ |

#### 块 B：纯 MyBatis 4.0.1 路线（`sp_svc_resume_mybatis` & `sp_svc_visitor_mybatis`）

| 业务操作 | Mapper 方法 | 实际 SQL 语句（严格预编译 `#{}`，禁 `${}`） | 关键防坑设计 |
| :--- | :--- | :--- | :--- |
| 技能分类聚合 | `SkillMapper#aggregateByCategory()` | `SELECT category, COUNT(*) AS skill_count, AVG(proficiency) AS avg_proficiency, MAX(proficiency) AS max_proficiency FROM t_skill GROUP BY category ORDER BY skill_count DESC, category ASC` | 列别名配合全局驼峰映射，直接落入 DTO，执行计划 100% 透明。 |
| 技能动态筛选 | `SkillMapper#findByFilters` | `@Select("<script>SELECT ... FROM t_skill <where><if test='category != null and category != \"\"'>AND LOWER(category) = LOWER(#{category})</if><if test='minProficiency != null'>AND proficiency &gt;= #{minProficiency}</if></where> ORDER BY display_order ASC, id ASC</script>")` | XML 转义 `&gt;=` 防止解析报错；`<where>` 自动去掉多余 `AND`。 |
| 作品 CAS 乐观锁 | `ProjectMapper#updateWithOptimisticLock` | `UPDATE t_project SET ..., version = version + 1 WHERE id = #{id} AND version = #{version}` | 单条 SQL 具备行级原子性，返回 `0` 立即由 Service 抛 409。 |
| 作品原子点赞 | `ProjectStatsMapper#incrementLikeCountAtomically` | `UPDATE t_project_stats SET like_count = like_count + 1, updated_at = #{now} WHERE project_slug = #{slug}` | MyBatis 执行 `@Update` 默认清会话一级缓存，紧接着查天然拿到最新计数；返回 `0` 时调用 `insert` 初始化首行。 |

- **Liquibase 双线共享防冲突设计**：每份迁移脚本均显式固定 `logicalFilePath`（例如 `db/changelog/changes/001-init-resume-schema.yaml`）+ `preConditions (onFail: MARK_RAN)` + 逆序 `rollback` 块，保证 JPA 版与 MyBatis 版连同一个 PostgreSQL Schema 时 `DATABASECHANGELOG` 校验和完全一致。

---

### 3.6 共通部品設計（`ja_lib_common` & `sp_lib_config`）

- **`ja_lib_common`（纯 Java 25 零 Spring 依赖）**：`ApiResponse<T>`、`PageQuery`（`size` 封顶 100 防拖库）、`BusinessException` + `ErrorCode`、`@AuditLog`、`ResumeContracts`（10 个 `record`）、`DomainEventPublisher` + `CloudEventEnvelope`。
- **`sp_lib_config`（Spring Boot 4 `@AutoConfiguration`）**：通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册 3 个独立自动配置类：
  1. `WebCommonAutoConfiguration`（`GlobalExceptionHandler` 仅拦截 `@RestController`、CORS 白名单、`SpLibConfigRuntimeHints` 向 GraalVM 报备反射与资源）；
  2. `AuditAopAutoConfiguration`（`@ConditionalOnClass(Aspect.class)` 按需挂载 `AuditAspect`）；
  3. `CloudMessagingAutoConfiguration`（见上文决定表 B，以及源码内嵌架构图）。

---

## 四、日本 SIer 详细设计阶段常见但「本项目未用到」的交付物大白话科普

1. **バッチ詳細設計書（Spring Batch 作业详细设计）**：
   - **大白话**：写清楚一个批处理拆成几个 `Step`、每多少条提交一次事务（**コミット間隔 / Chunk サイズ**，比如每 1,000 条提交一次防内存溢出）、遇到单条格式坏数据是跳过记错误文件（**スキップ**）还是整批中止、以及跑到第 50 万条断电后明天怎么从断点续跑（**リスタート設計**）。
2. **帳票詳細設計書（报表详细设计）**：
   - **大白话**：写出报表专用的复杂汇总 SQL、动态换页触发条件（比如按“客户编号”换页，换页时打印小计并重置页码为 `1/N`）、以及没有数据时是“不出文件”还是“打印一行 `対象データなし`”。
3. **データ移行詳細設計 & ETL スクリプト仕様（迁移转换脚本详细设计）**：
   - **大白话**：精确到字段级清洗函数（去全角空格、日期 `令和08年` 转 `2026-xx-xx`、非法编码替换），并配套编写**件数突合 SQL**（旧库 100 万条 = 新库成功 99.98 万 + 异常退避 200 条）与**金額突合 SQL**（迁移前后总金额一分钱不能差！）。
4. **ストアドプロシージャ / トリガ / ビュー設計書（存储过程/触发器/视图设计）**：
   - **大白话**：日本老派银行或保险核心系统常把复杂算账逻辑直接用 PL/SQL 写在 Oracle 数据库里，详细设计里会有专门的存储过程参数表和游标（カーソル）处理流程图。现代微服务倾向把业务逻辑留在 Java Service 层以便单测和水平扩展。
5. **悲観ロック（悲观锁）详细设计与防死锁（デッドロック防止）規約**：
   - **大白话**：本项目并发冲突概率低，用**楽観ロック（`version`）**和**原子 SQL**就够了；但在银行转账、秒杀扣库存等高冲突场景，日本详细设计会用**悲観ロック（`SELECT ... FOR UPDATE`）**先锁住行再算账。此时详细设计**必须白纸黑字规定全系统统一的加锁顺序**（例如：先锁 `t_account` 按 `account_id` 升序锁，绝不允许交易 A 先锁账号 1 再锁账号 2、交易 B 先锁账号 2 再锁账号 1），否则上线必爆数据库死锁！

---

## 五、【レビュー観点】日本现场《詳細設計書》评审挑刺清单与阶段出口门禁

1. **Spring 代理自调用检查**：所有 `@Transactional(REQUIRES_NEW)`、`@Cacheable`、`@Async`、`@Retryable` 方法是否都拆在独立 Bean 中跨 Bean 调用（绝无 `this.` 同类自调用）？
2. **切面执行顺序检查**：同一个方法叠加多个切面（如 `@CircuitBreaker` + `@Retryable`）时，是否明确写清了内外层包裹顺序？（参见 `TwinResilienceConfig`！）
3. **异常回滚覆盖面检查**：`@Transactional` 是否显式写了 `rollbackFor = Exception.class`？有没有在事务里把异常 `try-catch` 吞掉导致事务不回滚？
4. **SQL 注入与 N+1 检查**：MyBatis 是否 100% 使用 `#{}` 杜绝 `${}`？JPA 查询是否存在循环内发 SQL 的 N+1 隐患？
5. **决定表与分支完备性**：所有 `if/else` 和 `alt` 异常路径是否都有明确错误码与返回结构，不留悬空分支？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] 全部核心类职责、3 大核心时序图、状态迁移图/表、决定表、JPA ∥ MyBatis 精确 SQL 与共通组件设计定稿；
- [x] 开发团队（SE/PG）完成 **詳細設計レビュー**，确认无歧义、可直接落地编码与编写单测；
- [x] 正式放行进入下一阶段：[后端实装单体测试（sp_04_put.md）](./sp_04_put.md)。
