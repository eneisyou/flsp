# 后端（Spring）05 系统集成测试（システム結合・総合テスト / SIT）

> **【文件定位】**
> - **所属技术线与工程阶段**：Spring 后端 10 模块 → 日本 IT 瀑布开发第 5 阶段：**系统集成测试（システム結合・総合テスト / SIT：System Integration Testing）**，位于 V 字模型右侧中上层，直接验收集成形态下的 [后端基本设计文档（sp_02_bdd.md）](./sp_02_bdd.md) 外部契约与非功能指标。
> - **上游输入（インプット）**：通过单测门禁的代码产物（[sp_04_put.md](./sp_04_put.md)）、基本设计里的接口/表/共通方针（[sp_02_bdd.md](./sp_02_bdd.md)）。
> - **下游输出（アウトプット）**：**結合テスト計画書**、**結合テスト仕様書兼成績書**、全部高危缺陷归零的 **障害管理票（バグ票）** 与自动化真实容器集成测试证据，放行进入最终阶段 [后端受入测试（sp_06_uat.md）](./sp_06_uat.md)。
> - **跨端同阶段协同文档**：前台真实 Chrome 联调见 [Flutter Web 系统集成测试（fl_05_sit.md）](./fl_05_sit.md)，管理后台 Playwright 浏览器联调见 [Thymeleaf 系统集成测试（th_05_sit.md）](./th_05_sit.md)。

---

## 一、阶段定位与大白话理解：为什么单测全绿了，系统连起来还是会炸？

**【作用与原理】**
在上一阶段 `04_put` 中，我们为了追求毫秒级反馈，把数据库换成了内存 H2、把下游服务换成了 Mockito 替身。但现实生产环境远比内存 Mock 残酷：
- H2 里能跑过的 SQL，放到真实 **PostgreSQL 17** 里可能因为方言差异、Schema 权限、唯一索引冲突或 Liquibase `logicalFilePath` 校验和直接启动报错！
- 内存 `ConcurrentHashMap` 里没问题的会话，连上真实 **Redis 7** 后可能因为 Jackson 3 序列化格式不对、或者 TTL 没生效把内存撑爆！
- 单个服务自己测都没问题，一旦 `sp_svc_twin` 通过 `@HttpExchange` 调 `sp_svc_resume`，或者 `sp_svc_admin` 发 `PATCH` 调 `sp_svc_visitor`，可能因为少了 `JdkClientHttpRequestFactory`、请求头丢失、或者端口/域名配错当场报 500！

因此，日本 IT 业界把 **SIT（系统集成测试）** 按“由内向外、从小到大”严密拆成 **3 层递进**（直接融合了传统瀑布的 IT 与 ST）：

```plantuml
@startuml
title 后端 SIT 三层递进推进战略（ITa → ITb → ST）
skinparam shadowing false

package "第 1 层：ITa（内部結合テスト · 单服务 + 真实中间件）" #EBF5FB {
  [Gradle `integrationTest` 套件\nTestcontainers 真实 PostgreSQL 17\n+ Liquibase 实跑 + 真实 Redis 7] as ITa
}

package "第 2 层：ITb（外部結合テスト · 跨微服务 & 跨云事件）" #E8F8F5 {
  [Docker Compose / CD Stage 3 容器栈\nAdmin -> Resume/Visitor (@HttpExchange)\nTwin -> Resume/Visitor + CloudEvents HTTP Push] as ITb
}

package "第 3 层：ST（システムテスト / 総合テスト · 异常/并发/安全/非功能）" #FEF9E7 {
  [乐观锁并发 409 · 滑动窗口限流 429\n下游宕机熔断降级 · 事件重放幂等\nGraalVM Native 镜像冒烟与探活] as ST
}

ITa -right-> ITb : 单服务真库/真Redis 100% 绿灯
ITb -right-> ST : 跨服务全链路数据一致打通
@enduml
```

- **【避坑提醒】严禁「无 Docker 静默跳过（假绿）」反模式！**
  - 本仓库在根 [build.gradle.kts](../../build.gradle.kts#L324-L326) 中把 `src/integrationTest/java` 通过 Gradle 9 内置 `jvm-test-suite` 与 `src/test/java` 物理隔离，并**严禁在 `@Testcontainers` 上写 `disabledWithoutDocker = true`**！一旦 CI 或本地没开 Docker 就直接标红暴露问题，绝不允许“跳过了所有真库测试还显示 BUILD SUCCESSFUL”的假绿事故！

---

## 二、【現場用語】系统集成测试阶段高频日文术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **ITa（内部結合） / ITb（外部結合）** | 内部结合 / 外部结合 | ITa 测“本系统/本服务内部连真数据库和缓存”；ITb 测“多个子系统/微服务/外部 API 之间真正连线调通”。 |
| **ST（システムテスト / 総合テスト）** | 系统综合测试 | 模拟真实生产全栈拓扑，重点折腾并发冲突、异常宕机、安全攻击、性能吞吐和跨日运行。 |
| **障害管理票（バグ票 / インシデント票）** | 缺陷单 / Bug 追踪票 | 测出 Bug 后不是口头喊一声“你改一下”，必须正式起票记录复现步骤、重要度、**根本原因分類**，最关键的是要做**横展開チェック（排查别的模块有没有犯同样的错！）**。 |
| **横展開（よこてんかい）** | 横向排查同类问题 | 日本现场极其看重的好习惯！比如在 `sp_svc_resume_jpa` 发现一个 Liquibase 校验和坑，立刻横展开检查 `resume_mybatis`、`visitor_jpa`、`visitor_mybatis` 四个模块是不是也有同样隐患！ |
| **デグレード（Degrade / 先祖返り）** | 回归退化（改出老 Bug） | 修好一个新 Bug 后，把之前已经测通的旧功能给改坏了！通过每次合入都跑全量 CI/CD 自动化回归来根治。 |
| **信頼性成長曲線（バグ収束曲線）** | Bug 收敛曲线（可靠性增长曲线） | 横轴是测试天数/消化用例数，纵轴是累计发现的 Bug 数。只有曲线末端拉平（连续几天新发现 Bug 趋近于 0 且重大残件清零），日本 PM 才敢宣布 SIT 收口！ |
| **消化率（しょうかりつ）** | 测试用例执行进度 | `已执行用例数 / 计划总用例数 × 100%`；日本每天朝会（早会）必报消化率与残バグ数。 |
| **スモークテスト（Smoke Test）** | 冒烟测试 | 镜像刚打出来先跑最核心的启动、健康探针 `/actuator/health` 和主接口查询，连烟都冒不起来就没必要浪费时间跑后续重型 E2E（对应本仓 `cd.yaml` Stage 2！）。 |

---

## 三、【成果物范本】基于 `flsp` 项目的后端系统集成测试实战

### 3.1 結合テスト計画書（环境拓扑、测试数据与开始/结束基准）

- **测试执行命令（本仓真实可跑）**：
  - 本地/CI 真容器 ITa：`./gradlew integrationTest --no-daemon`（依赖 Docker / Colima；macOS Colima 需配置 `DOCKER_HOST` 与 `TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE`）。
  - 全栈容器 ITb / ST：本地可通过 `docker compose up -d` 拉起 PostgreSQL 17 + Redis 7 并行启动各微服务联调；合并 `main` 时由 [.github/workflows/cd.yaml](../../.github/workflows/cd.yaml) Stage 2 & Stage 3 自动构建真实 `linux/amd64` 原生/JVM 容器栈并执行全栈 E2E。
- **開始基準（Entry Criteria）**：`sp_04_put` 全部零 Docker 单测、Spotless、SpotBugs、JaCoCo 门禁 100% 通过。
- **終了基準（Exit Criteria）**：① SIT 用例消化率 100%、合格率 100%；② 重要度「高（致命/阻塞）」与「中（功能缺陷）」残存 Bug 为 **0 件**；③ 所有新建/修改的容器镜像通过 Stage 2 冒烟与 Stage 3 全栈容器 E2E。

---

### 3.2 結合テスト仕様書兼成績書范本（全 6 个业务微服务平等分块映射）

#### 块 A：简历服务真库集成测试（`sp_svc_resume_jpa` ∥ `sp_svc_resume_mybatis`）

| SIT ID | 层次 | 路线 | 对应真实 IT 类 / 链路 | テストシナリオ（前提与操作） | 期待結果（验证点） | 判定 |
| :--- | :---: | :---: | :--- | :--- | :--- | :---: |
| `SIT-SP-001` | **ITa** | **JPA** | [ResumeJpaSystemIntegrationTest.java](../../sp_svc_resume_jpa/src/integrationTest/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaSystemIntegrationTest.java) | `@Testcontainers` 拉起真实 PostgreSQL 17 容器 + `@ServiceConnection` 自动注入数据源 → 执行 Liquibase 001/002/003 → 跑完整 CRUD、JPQL `GROUP BY` 报表与乐观锁更新 | Liquibase 在真实 PG 17 成功建表与种数据；过旧 `expectedVersion` 触发真实 DB 乐观锁返回 409；新增/更新后刷新列表一致 | OK |
| `SIT-SP-002` | **ITa** | **MyBatis** | [ResumeMybatisSystemIntegrationTest.java](../../sp_svc_resume_mybatis/src/integrationTest/java/me/eneisyou/sp_svc_resume_mybatis/ResumeMybatisSystemIntegrationTest.java) | 真实 PostgreSQL 17 容器 + 同源 Liquibase `logicalFilePath` → 验证 `<script>` 动态筛选、手写 CAS SQL `WHERE version = #{version}` 并发冲突与原生 `GROUP BY` | 真实 PG 下 CAS 冲突精准返回 409；动态 SQL 与聚合统计结果和 JPA 版逐字段一致 | OK |

#### 块 B：访客服务真库与事务全景集成测试（`sp_svc_visitor_jpa` ∥ `sp_svc_visitor_mybatis`）

| SIT ID | 层次 | 路线 | 对应真实 IT 类 / 链路 | テストシナリオ（前提与操作） | 期待結果（验证点） | 判定 |
| :--- | :---: | :---: | :--- | :--- | :--- | :---: |
| `SIT-SP-003` | **ITa / ST** | **JPA** | [VisitorJpaSystemIntegrationTest.java](../../sp_svc_visitor_jpa/src/integrationTest/java/me/eneisyou/sp_svc_visitor_jpa/VisitorJpaSystemIntegrationTest.java) | 真实 PostgreSQL 17 容器下验证：① 留言提交→默认未审核不可公开→`PATCH /approve` 后公开→删除消失；② 超限触发 429 主事务回滚但 `t_visitor_audit_log` 独立提交落库；③ 作品原子点赞与浏览递增；④ `/internal/events/visitor` 令牌鉴权与 `eventId` 幂等防重 | 真 PG 行锁下原子递增不丢赞；回滚后真库中无幽灵留言但审计表确有 `RATE_LIMITED` 记录；重放相同 `eventId` 幂等跳过 | OK |
| `SIT-SP-004` | **ITa / ST** | **MyBatis** | [VisitorMybatisSystemIntegrationTest.java](../../sp_svc_visitor_mybatis/src/integrationTest/java/me/eneisyou/sp_svc_visitor_mybatis/VisitorMybatisSystemIntegrationTest.java) | 真实 PostgreSQL 17 容器下执行与 `SIT-SP-003` 100% 对称的全套测试（覆盖 MyBatis `DataSourceTransactionManager` + 原子 SQL + `REQUIRES_NEW` + HTTP Push） | 纯 MyBatis 在真实 PG 17 上各项行为、事务隔离与审计留痕与 JPA 100% 等价 | OK |

#### 块 C：AI 数字分身真 Redis 集成测试（`sp_svc_twin_r4j` ∥ `sp_svc_twin_vt`）

| SIT ID | 层次 | 路线 | 对应真实 IT 类 / 链路 | テストシナリオ（前提与操作） | 期待結果（验证点） | 判定 |
| :--- | :---: | :---: | :--- | :--- | :--- | :---: |
| `SIT-SP-005` | **ITa** | **R4j** | [TwinR4jRedisIntegrationTest.java](../../sp_svc_twin_r4j/src/integrationTest/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jRedisIntegrationTest.java) | `@Testcontainers` 拉起真实 Redis 7 容器，开启 `redis-enabled=true`，连续发起多轮对话并直接用 `StringRedisTemplate` 检查 Redis 物理键与 TTL | 真实 Redis 中存在规范明文 JSON 键 `twin:session:<id>`（无多余幽灵索引键），`turnCount` 递增且剩余 TTL 处于 30 分钟窗口内 | OK |
| `SIT-SP-006` | **ITa** | **VT** | [TwinVtRedisIntegrationTest.java](../../sp_svc_twin_vt/src/integrationTest/java/me/eneisyou/sp_svc_twin_vt/TwinVtRedisIntegrationTest.java) | 真实 Redis 7 容器下执行对称验证，并额外带 `X-Trace-Id` 请求头验证 `ScopedValue` 无参透传到 Redis JSON 快照 | 真实 Redis JSON 中的 `lastTraceId` 与入站请求头完全一致；虚拟线程退出后无上下文串号 | OK |

#### 块 D：跨微服务外部结合与全栈容器冒烟（ITb / ST）

| SIT ID | 层次 | 参与模块 | テストシナリオ（CD Stage 2 & Stage 3 真实容器栈） | 期待結果（验证点） | 判定 |
| :--- | :---: | :--- | :--- | :--- | :---: |
| `SIT-SP-007` | **ITb** | `sp_svc_twin_*` → `sp_svc_resume_*` & `sp_svc_visitor_*` | 真实容器启动 8081/8082/8083，前端或 curl 提问“请介绍双云架构” | 真实触发 `@HttpExchange` 调用 `resume/bundle`，返回 `degraded=false` 且 `tools_used` 包含 `resume_http_client.get_bundle` | OK |
| `SIT-SP-008` | **ITb / ST** | `sp_svc_admin_*` → `sp_svc_visitor_*` & `sp_svc_resume_*` | 详见 [th_05_sit.md](./th_05_sit.md) 全栈模式：先调真实 `POST /api/v1/visitor/messages` 种入待审核留言，经 Admin 审核通过后反向查询 `GET /api/v1/visitor/messages` | 跨服务状态实时一致；审核前公开接口查不到，审核后查得到，删除后彻底消失 | OK |
| `SIT-SP-009` | **ST** | 全部 8 个原生/JVM 镜像 | [.github/workflows/cd.yaml](../../.github/workflows/cd.yaml) Stage 2 临时拉起 PG 17 + 启动刚编出的 `linux/amd64` 镜像 | 探针 `/actuator/health` 报 `UP`，核心业务接口返回 200，验证 GraalVM Native 零缺反射提示 | OK |

---

### 3.3 障害管理票（バグ票）实战范本与ライフサイクル状態図

```plantuml
@startuml
title 障害管理票（バグ票）ライフサイクル状態図
skinparam shadowing false
[*] --> 起票_新規 : テスター起票（再現手順・ログ添付）
起票_新規 --> 調査中 : 開発担当へアサイン
調査中 --> 修正中 : 根本原因特定 ＆ 横展開チェック
修正中 --> 確認待ち : コード修正・UT追加・PRマージ
確認待ち --> クローズ : テスター再テスト合格（エビデンス添付）
確認待ち --> 差戻し : 現象再発 または デグレード検出
差戻し --> 調査中 : 再調査
クローズ --> [*]
@enduml
```

下面用**本仓库开发与架构演进中真实踩过的 2 个经典坑**做成标准日本现场《障害管理票》范本，让小白看清日本大厂是怎么复盘 Bug 的：

| 項目 | 障害票 #1：`BUG-SP-001` | 障害票 #2：`BUG-SP-002` |
| :--- | :--- | :--- |
| **件名（标题）** | 混合容错模式下 Spring 7 `@Retryable` 在下游报错时一次都不重试 | 使用默认 `RestClient` 代理调用下游 `PATCH /approve` 报协议不支持异常 |
| **重要度 / 発見工程** | **高（機能障害）** / SIT（容错联调） | **高（結合不能）** / SIT（ITb 跨服务联调） |
| **再現手順** | 让 `ResumeHttpClient` 第 1 次抛出临时网络超时、第 2 次正常返回，调用 `TwinKnowledgeService#loadResumeBundle()`。 | 从 `sp_svc_admin` 点击「审核通过」，经 `VisitorAdminClient` 向下游 `sp_svc_visitor` 发起 `@PatchExchange`。 |
| **根本原因** | Spring 7 内置 `RetryAnnotationBeanPostProcessor` 默认 `beforeExistingAdvisors=true`，把重试套在了 R4j `@CircuitBreaker` 外面；第 1 次失败即被内层 `fallbackMethod` 吞掉，外层重试看不到异常。 | JDK 底层老 `HttpURLConnection`（`SimpleClientHttpRequestFactory`）不支持标准 HTTP `PATCH` 动词。 |
| **恒久対策（修复）** | 新增 [TwinResilienceConfig.java](../../sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/config/TwinResilienceConfig.java) 静态 `BeanFactoryPostProcessor`，将 `beforeExistingAdvisors` 改为 `false`，确保“外熔断→内重试”。 | 在 `AdminHttpClientConfig` 中显式为 `RestClient` 切换 **`JdkClientHttpRequestFactory`**（基于现代 `java.net.http.HttpClient`）。 |
| **横展開チェック（横向排查）** | 检查传统路线 `sp_svc_twin_r4j`：确认其 `application.yaml` 中 `circuit-breaker-aspect-order` 与 `retry-aspect-order` 顺序正确，并补充双路自动化集成测试锁死。 | 横向检查 `sp_svc_admin_vendor`、`sp_svc_admin_vanilla` 与 `sp_svc_twin_*` 全部 `HttpClientConfig`，确保所有需 `PATCH` 客户端统一使用 `JdkClientHttpRequestFactory`。 |
| **ステータス** | **クローズ（自动化回归锁死）** | **クローズ（Playwright IT 锁死）** |

---

## 四、日本 SIer 系统集成测试阶段常见但「本项目未用到」的测试与交付物大白话科普

1. **性能テスト・負荷テスト・ロングランテスト（性能/压测/耐力测试）**
   - **大白话**：用 **JMeter / k6 / Gatling** 模拟“双十一峰值 2 倍流量（例如 500 并发连续轰炸 30 分钟）”看 TPS 和 P95/P99 响应时间达不达标；**ロングランテスト（长稳耐力测试）**则是用日常流量连续跑 **24~72 小时**，紧盯 JVM 堆内存和 GC 曲线，专抓平时测 5 分钟根本发现不了的**慢速内存泄漏（Memory Leak）**！
2. **障害テスト・フェイルオーバー訓練（故障切换演练）**
   - **大白话**：真刀真枪在预发环境搞破坏——直接停掉主数据库看从库能不能在 RTO 内自动升主、强杀一台后端容器看负载均衡会不会丢请求、把数据库删了按《リカバリ手順書》从备份里完整还原一遍并计时。
3. **セキュリティ脆弱性診断（ペネトレーションテスト / 第三方渗透测试）**
   - **大白话**：大企业或面向公网的金融系统上线前，会花钱请外部安全白帽公司或用 **OWASP ZAP** 对整套系统做黑盒渗透攻击（SQL 注入、越权访问 IDOR、CSRF、SSRF、响应头安全配置），出具正式的《脆弱性診断報告書》，所有「高/中」风险漏洞必须全部修完复测通过才放行上线。
4. **移行リハーサル（本番想定データ移行予行演習）**
   - **大白话**：如果涉及老系统替换，必须拿一份脱敏后的生产全量数据，严格按照上线停机窗口（比如“周六晚 22:00 ~ 周日早 06:00”）真实演练 2~3 遍数据导出、洗数、导入、建索引、对账全流程，拿秒表掐时间，确保上线那天不会超时导致周一银行开不了门！
5. **バッチ夜間ジョブネット通しテスト（批处理跨日连跑测试）**
   - **大白话**：把系统时间拨到“月末 31 日、闰年 2 月 29 日、年末 12 月 31 日”，把几十个批处理按 JP1 作业网顺序全跑一遍，检查日期翻转和跨年汇总账单有没有出乱子。
6. **信頼性成長曲線（バグ収束曲線）判读常识**
   - **大白话**：如果 SIT 都进入最后一周了，每天还能新测出十几个严重 Bug，曲线还在陡峭往上冲，日本 PM 绝对不会放行进 UAT——这说明代码质量还没收敛，必须延长 SIT 或返工治理，绝不能把半成品硬塞给客户验货！

---

## 五、【レビュー観点】日本现场 SIT 评审要点与阶段出口门禁

1. **真环境真实性核查**：集成测试有没有偷偷回退成内存 H2 或 Mock 导致“假绿”？
2. **异常与障害系占比**：测试用例里不能 90% 都是“顺利返回 200”，异常系（400/401/404/409/429）、下游宕机降级和幂等重放是否充分覆盖？
3. **横展開执行到位**：每一个已关闭的障害票，是否都检查了平行模块（JPA ∥ MyBatis、R4j ∥ VT）不存在同一隐患？
4. **CI/CD 流水线门禁一致**：本地能跑的测试，是否全部接进了 [.github/workflows/ci.yaml](../../.github/workflows/ci.yaml) 与 [.github/workflows/cd.yaml](../../.github/workflows/cd.yaml)？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] `./gradlew integrationTest --no-daemon`（真实 PG 17 + Redis 7）100% 通过；
- [x] `cd.yaml` Stage 2（镜像构建冒烟）与 Stage 3（全栈容器 E2E）全部绿灯；
- [x] 高/中重要度障害管理票归零且完成横展开检查，正式放行进入最终阶段：[后端受入测试（sp_06_uat.md）](./sp_06_uat.md)。
