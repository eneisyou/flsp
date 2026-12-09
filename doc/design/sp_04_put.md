# 后端（Spring）04 实装单体测试（実装・単体テスト / PUT / PG・UT）

> **【文件定位】**
> - **所属技术线与工程阶段**：Spring 后端 10 模块 → 日本 IT 瀑布开发第 4 阶段：**实装单体测试（実装・単体テスト / PG・UT / PUT：Programming & Unit Testing）**，处于整个 V 字模型的最底部。
> - **上游输入（インプット）**：已冻结的 [后端详细设计文档（sp_03_ddd.md）](./sp_03_ddd.md)（类职责、时序分支、决定表、精确 SQL 与事务边界）。
> - **下游输出（アウトプット）**：符合编码规约与静态门禁的生产源码、零 Docker 快速反馈的 `src/test/java` 自动化单测套件、**単体テスト仕様書兼成績書**与 **エビデンス（覆盖率与测试报告）**，验收合格后交付给下一阶段 [后端系统集成测试（sp_05_sit.md）](./sp_05_sit.md)。
> - **跨端同阶段协同文档**：前台编码与三套状态管理单测见 [Flutter Web 实装单体测试（fl_04_put.md）](./fl_04_put.md)，后台安全与模板单测见 [Thymeleaf 实装单体测试（th_04_put.md）](./th_04_put.md)。

---

## 一、阶段定位与大白话理解：写完代码就算完了吗？日本现场怎么定义“单体测试合格”？

**【作用与原理】**
新手写代码经常觉得“我本地把服务跑起来，用 Postman 点了一次接口返回 200，编码就结束了！”。但在日本 IT 现场，**「代码写完（PG / 実装）」只算干了一半活，必须把「単体テスト（UT）」全部设计、执行、留下证据（エビデンス）并过完代码评审，才算本阶段真正完工**！

单体测试的核心思路非常朴素：**把每一个类、每一个方法孤立出来“单独体检”**——不连真 PostgreSQL、不连真 Redis、不发真跨服务网络请求（那些全部留给下一阶段的 `sp_05_sit.md`），用极快的毫秒级速度，把详细设计里画出来的每一个 `if/else`、边界值和异常抛出全部打透，让 Bug 死在离开程序员电脑之前！

```plantuml
@startuml
title 后端 PUT 阶段：编码 -> 静态门禁 -> 零 Docker 单体测试 -> 覆盖率准出流
skinparam shadowing false
start
:① 依据 sp_03_ddd.md 编码（遵守 Java 25 / Spring Boot 4 コーディング規約）;
:② 运行 `./gradlew spotlessApply` 自动修复缩进/行尾空白/无用 import;
:③ 静态质量双门禁：\n`spotlessCheck`（格式零漂移）+ `spotbugsMain`（Java 25 字节码缺陷扫描）;
:④ 编写并执行零 Docker 单测 `./gradlew test`（`src/test/java`）;
:⑤ 校验覆盖率底线 `./gradlew jacocoTestCoverageVerification`（业务行覆盖 >= 50%）;
:⑥ 验证提前编译 `./gradlew processAot`（确保 GraalVM Native 反射/代理无隐藏坑）;
:⑦ 提交 PR 进行ソースコードレビュー（CR）并保存测试报告エビデンス;
stop
@enduml
```

---

## 二、【現場用語】实装与单体测试阶段高频日文术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **製造（せいぞう） / PG / 実装** | 编码实现 | 日本传统 SIer 常把写代码叫「製造工程」或「PG（プログラミング）」，把代码当成按详细设计蓝图精准生产的零件。 |
| **コーディング規約（きやく）** | 编码规范 | 规定命名、注解禁区、日志脱敏、格式缩进的硬规矩，由 Spotless / SpotBugs 自动化强制兜底。 |
| **ブラックボックステスト** | 黑盒测试（同値分割・境界値分析） | 不管内部怎么写，只看规格书里的输入输出范围来挑测试数据。比如技能熟练度允许 `0~100`，**同値分割**选有效值 `85`、无效负数 `-1`、超大数 `101`；**境界値分析**专挑最容易写错 `<` 和 `<=` 的边界点 `-1, 0, 1, 99, 100, 101`！ |
| **ホワイトボックステスト（C0 / C1 / C2 網羅）** | 白盒测试（代码覆盖率级别） | 看着代码内部逻辑来测：**C0（命令網羅）**要求每行语句至少跑 1 次；**C1（分岐網羅）**要求每个 `if` 的真和假两条路都至少走 1 次（**日本现场 UT 最低硬要求通常是 C1！**）；**C2（条件網羅）**要求复合条件 `A && B` 里每个子条件的真假组合都覆盖。 |
| **モック（Mock）/ スタブ（Stub）/ ドライバ（Driver）** | 模拟替身 / 桩代码 / 驱动器 | 测 `Service` 时不想真连数据库，用 Mockito 造一个“假 Repository”返回预定数据，这叫 **Stub/Mock**；如果上层 Controller 还没写完，测试类直接充当调用方去调用 Service，这叫 **Driver**。 |
| **カバレッジ（Coverage）** | 测试覆盖率 | 由 JaCoCo 统计执行了多少比例的业务代码行和分支；本项目统一排除无逻辑的 DTO/实体/启动类后卡死 **LINE ≥ 50%** 底线。 |
| **エビデンス（証跡 / しょうせき）** | 测试证据留档 | 日本现场铁律：“你说你测过了没用，把证据拿出来！”自动化时代包含 JUnit XML/HTML 报告、JaCoCo 覆盖率 HTML 报告与 CI 绿灯记录。 |
| **デッドコード / 静的解析** | 死代码 / 静态代码扫描 | 不运行程序直接扫描源码或字节码发现空指针、未关闭流、错误 `equals` 等隐患（本项目用 **SpotBugs**）。 |

---

## 三、【成果物范本】基于 `flsp` 项目的后端编码规约、评审清单与单体测试实战

### 3.1 Java 25 + Spring Boot 4.2 コーディング規約（核心铁律摘录）

| 规约编号 | 规约条款（大白话说明） | 【规则级别】 | 对应反例与正确源码 |
| :--- | :--- | :---: | :--- |
| `CODE-SP-01` | **编译必开 `-parameters`**：根 [build.gradle.kts](../../build.gradle.kts) 强制开启，防止 Spring 7 `@PathVariable` / `@RequestParam`、MyBatis 参数、Spring AI `@ToolParam` 运行时找不到形参名。 | `[框架强制]` | 见根 [build.gradle.kts](../../build.gradle.kts#L138-L142) |
| `CODE-SP-02` | **Java 25 原生替代旧版 Lombok**：不可变 DTO 统一用 `record`（禁用 `@Value`）、局部变量用 `final var`/`var`（禁用 `val`）、流关闭用 `try-with-resources`（禁用 `@Cleanup`）。 | `[工程規範]` | 见 [ResumeContracts.java](../../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java) |
| `CODE-SP-03` | **JPA `@Entity` 与 `enum` 严禁贴 `@Data`**：JPA 实体只贴 `@Getter`/`@Setter`/`@EqualsAndHashCode(onlyExplicitlyIncluded = true)`/`@ToString(exclude = ...)`；枚举最多只贴 `@Getter`。 | `[工程規範]` | 见 [VisitorMessageEntity.java](../../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/entity/VisitorMessageEntity.java) 与 [ErrorCode.java](../../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/exception/ErrorCode.java) |
| `CODE-SP-04` | **全员构造器注入，拒绝字段 `@Autowired`**：业务代码统一用 `private final` + `@RequiredArgsConstructor`；仅在多构造器类（如 `TwinSessionManager`）与测试类中显式标注 `@Autowired`。 | `[工程規範]` | 见 [ResumeJpaService.java](../../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java) |
| `CODE-SP-05` | **外部入参 DTO 与数据库 Entity 彻底隔离**：Controller 严禁直接把 `@Entity` 当 `@RequestBody`，杜绝外部 JSON 篡改主键或乐观锁 `version`（批量赋值漏洞）。 | `[業界標準]` | 见 [UpsertProjectRequest.java](../../sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/dto/UpsertProjectRequest.java) |
| `CODE-SP-06` | **隐私字段脱敏与零 `${}` SQL**：`contact` 必须从 `toString()` 与审计表排除；MyBatis 一律用 `#{}` 预编译占位符严禁 `${}` 拼接。 | `[業界標準]` | 见 [ProjectMapper.java](../../sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/ProjectMapper.java#L95-L96) |
| `CODE-SP-07` | **Boot 4 测试 Mock 规范**：需要替换 Spring 容器 Bean 时一律用官方 **`@MockitoBean`**，严禁再使用已废弃移除的旧版 `@MockBean`。 | `[框架强制]` | 见 [TwinVtResilienceIntegrationTest.java](../../sp_svc_twin_vt/src/test/java/me/eneisyou/sp_svc_twin_vt/TwinVtResilienceIntegrationTest.java) |
| `CODE-SP-08` | **全仓统一 `///` Markdown 文档注释（Java 25 JEP 467）**：类/方法文档注释统一用 `///` + 原生 Markdown（彻底弃用 `/** ... */` 与 HTML 标签），普通解释统一用 `//`，源码内嵌 PlantUML 图统一用无行前缀普通块注释 `/* @startuml ... @enduml */`（Gradle `.kts` 与 Terraform `.tf` 亦统一用 `//`）。 | `[工程規範]` | 见 [ApiResponse.java](../../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java) 与 [VisitorService.java](../../sp_svc_visitor_jpa/src/main/java/me/eneisyou/sp_svc_visitor_jpa/service/VisitorService.java) |

---

### 3.2 C0（命令網羅）vs C1（分岐網羅）大白话原理图

很多小白写单测只测了“正常保存成功”，觉得代码行覆盖了 80% 就稳了——其实如果 `else` 报错分支没测到，C1（分支覆盖）就是不合格的！下面用 `ProjectMapper#updateWithOptimisticLock` 返回影响行数的判断直观演示：

```plantuml
@startuml
title C0（命令網羅）vs C1（分岐網羅）控制流示意：乐观锁更新
skinparam shadowing false
start
:调用 updateWithOptimisticLock(entity);
if (updatedRows == 0 ?) then (True · 分支1：冲突!)
  :抛出 BusinessException(CONFLICT 409);
  stop
else (False · 分支2：成功!)
  :清空缓存 + 发布事件 + 返回最新 ProjectDto;
  stop
endif
@enduml
```
- 如果你只写 1 条“正常更新成功”的用例：只走了 `False` 分支，**C0 和 C1 都没达标**，一旦 409 异常逻辑写错直接漏到线上！
- 只有同时写齐 **“版本一致返回 200（`False`）” + “版本过旧返回 409（`True`）”** 两条用例，才真正达到 **C1 分岐網羅 100%**！

---

### 3.3 ソースコードレビューチェックリスト（PR 代码评审检查表）

- [ ] 是否严格按 [sp_03_ddd.md](./sp_03_ddd.md) 实现，没有私自更改对外 API 路径或 JSON 蛇形字段名？
- [ ] `src/test/java` 下的测试是否 100% **零 Docker 依赖**（绝不能把 Testcontainers 混进 `src/test`，拖慢日常秒级反馈）？
- [ ] `@Transactional(REQUIRES_NEW)`、`@Cacheable`、`@Retryable` 是否全部通过**跨 Bean 代理**调用，无同类自调用？
- [ ] 是否所有新增/改动代码都贴齐中文教学注释、通过 `./gradlew spotlessCheck spotbugsMain test jacocoTestCoverageVerification processAot --no-daemon`？
- [ ] Liquibase 若有新变更，是否只新增编号文件（绝不修改历史已上线脚本）且固定了 `logicalFilePath` 与 `rollback`？

---

### 3.4 単体テスト仕様書兼成績書范本（全仓 8 个后端非 Admin 模块平等分块映射）

> **【调用链路】** 以下每一行测试均对应本仓库 `src/test/java` 中可一键运行的真实 JUnit 5 测试类（运行命令：`./gradlew test jacocoTestCoverageVerification --no-daemon`）。

#### 块 A：纯 Java 与自动配置公共库（`ja_lib_common` & `sp_lib_config`）

| テスト ID | 对应真实测试类 | 测试类型 / 技法 | テスト観点（前提・输入） | 期待結果（断言） | 判定 |
| :--- | :--- | :--- | :--- | :--- | :---: |
| `UT-SP-001` | [ApiResponseTest.java](../../ja_lib_common/src/test/java/me/eneisyou/ja_lib_common/ApiResponseTest.java) | 纯单测 / 境界値 | `ApiResponse.ok` / `error` 构造；`PageQuery` 传入 `page=-1`、`size=0`、`size=999` 边界值 | `code`/`traceId`/`timestamp` 正确；`size` 被自动封顶在 `100`、页码归正防拖库 | OK |
| `UT-SP-002` | [CloudEventEnvelopeTest.java](../../ja_lib_common/src/test/java/me/eneisyou/ja_lib_common/CloudEventEnvelopeTest.java) | 纯单测 / 正常・異常 | 构造 CNCF CloudEvents 1.0 标准信封并校验必填属性 | `specversion=1.0`、唯一 `id`、`type`、`source` 完整生成 | OK |
| `UT-SP-003` | [AutoConfigurationTest.java](../../sp_lib_config/src/test/java/me/eneisyou/sp_lib_config/AutoConfigurationTest.java) | `ApplicationContextRunner` | 切换 `messaging.provider` 为缺省/`local`/`gcp-pubsub`/`aliyun-eventbridge`；重放同一 `eventId`；传入错误 Push Token | 精准装配唯一 `DomainEventPublisher`；错误 Token 拒收（401）；重复 `eventId` 幂等跳过 | OK |

#### 块 B：简历与作品微服务平等对照（`sp_svc_resume_jpa` ∥ `sp_svc_resume_mybatis`）

| テスト ID | 路线 | 对应真实测试类 | 测试类型 / 技法 | テスト観点（前提・输入） | 期待結果（断言） | 判定 |
| :--- | :---: | :--- | :--- | :--- | :--- | :---: |
| `UT-SP-004` | **JPA** | [ResumeJpaRepositorySliceTest.java](../../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaRepositorySliceTest.java) | `@DataJpaTest` (H2) | 验证 JPQL `GROUP BY` 聚合、动态条件过滤与 `@Version` 乐观锁字段递增 | 分类统计均分/最高分精确；版本自增符合预期 | OK |
| `UT-SP-005` | **JPA** | [ResumeJpaServiceTest.java](../../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaServiceTest.java) | Service 事务+缓存 (H2) | 首屏缓存命中、新增重复 `slug`、传错 `expectedVersion` 更新、删除不存在 ID | 重复 `slug` 抛 400；版本冲突抛 409；不存在抛 404；写后缓存清空 | OK |
| `UT-SP-006` | **JPA** | [ResumeJpaControllerTest.java](../../sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaControllerTest.java) | `MockMvc` Web 切片 | 提交非法 `slug`（含大写/空格）、超界 `proficiency=105`、合法查询 | `@Valid` 拦截返回标准 400 JSON；合法请求返回 200 蛇形 JSON | OK |
| `UT-SP-007` | **MyBatis** | [ResumeMybatisServiceTest.java](../../sp_svc_resume_mybatis/src/test/java/me/eneisyou/sp_svc_resume_mybatis/ResumeMybatisServiceTest.java) | MyBatis Mapper + Service (H2) | `<script>` 动态条件查询、手写 `WHERE version = #{version}` CAS 冲突、原生 `GROUP BY` 报表 | CAS 影响 0 行准确抛 409；动态 SQL 组合查询结果与 JPA 100% 一致 | OK |
| `UT-SP-008` | **MyBatis** | [ResumeMybatisControllerTest.java](../../sp_svc_resume_mybatis/src/test/java/me/eneisyou/sp_svc_resume_mybatis/ResumeMybatisControllerTest.java) | `MockMvc` Web 切片 | 对称校验全部 `/api/v1/resume/**` 路径、400 校验错误与 409 冲突映射 | 与 JPA 版对外 JSON 契约 100% 等价 | OK |

#### 块 C：访客互动微服务平等对照（`sp_svc_visitor_jpa` ∥ `sp_svc_visitor_mybatis`）

| テスト ID | 路线 | 对应真实测试类 | 测试类型 / 技法 | テスト観点（前提・输入） | 期待結果（断言） | 判定 |
| :--- | :---: | :--- | :--- | :--- | :--- | :---: |
| `UT-SP-009` | **JPA** | [VisitorServiceTest.java](../../sp_svc_visitor_jpa/src/test/java/me/eneisyou/sp_svc_visitor_jpa/VisitorServiceTest.java) | 事务全景 (H2) | 连续提交触发 429 限流（`test` 阈值为 3）；审核通过与删除；原子点赞递增 | 触发 429 后主表回滚不留记录，但 `t_visitor_audit_log` 中 `RATE_LIMITED` 审计仍独立提交留存；未审核留言不出现在公开列表；点赞递增后立即可读最新值 | OK |
| `UT-SP-010` | **JPA** | [VisitorControllerTest.java](../../sp_svc_visitor_jpa/src/test/java/me/eneisyou/sp_svc_visitor_jpa/VisitorControllerTest.java) | `MockMvc` Web 切片 | 分别传蛇形 `visitor_name` 与驼峰 `visitorName`；空正文提交；`X-Trace-Id` 透传 | `@JsonAlias` 双命名皆通；空正文返 400；响应携带相同 `trace_id` | OK |
| `UT-SP-011` | **MyBatis** | [VisitorServiceTest.java](../../sp_svc_visitor_mybatis/src/test/java/me/eneisyou/sp_svc_visitor_mybatis/VisitorServiceTest.java) | 事务全景 (H2) | 同上全量场景在纯 MyBatis + `DataSourceTransactionManager` 下等价验证 | 限流回滚但独立审计留存、原子 SQL 点赞与首行初始化全部精确通过 | OK |
| `UT-SP-012` | **MyBatis** | [VisitorControllerTest.java](../../sp_svc_visitor_mybatis/src/test/java/me/eneisyou/sp_svc_visitor_mybatis/VisitorControllerTest.java) | `MockMvc` Web 切片 | 对称校验全部 8 个 `/api/v1/visitor/**` 接口契约与 `ScopedValue` 追踪返回 | 与 JPA 版行为与 JSON 100% 等价 | OK |

#### 块 D：AI 数字分身微服务平等对照（`sp_svc_twin_r4j` ∥ `sp_svc_twin_vt`）

| テスト ID | 路线 | 对应真实测试类 | 测试类型 / 技法 | テスト観点（前提・输入） | 期待結果（断言） | 判定 |
| :--- | :---: | :--- | :--- | :--- | :--- | :---: |
| `UT-SP-013` | **R4j** | [TwinR4jChatServiceTest.java](../../sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jChatServiceTest.java) | 纯 Mockito (`@ExtendWith`) | 模拟 `TwinKnowledgeService` 正常与降级返回、验证 `@Tool` 调用与内存会话回退 | 正常返 `degraded=false` 与 `tools_used`；Redis 关闭时会话仍平滑记录 | OK |
| `UT-SP-014` | **R4j** | [TwinR4jResilienceIntegrationTest.java](../../sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jResilienceIntegrationTest.java) | `@SpringBootTest` + `@MockitoBean` | 模拟下游 `ResumeHttpClient` 前 2 次超时第 3 次成功；持续失败触发断路器跳闸 | 内层重试成功吸收抖动；连续失败后断路器进入 `OPEN` 直接走降级不再打下游 | OK |
| `UT-SP-015` | **VT** | [TwinVtChatServiceTest.java](../../sp_svc_twin_vt/src/test/java/me/eneisyou/sp_svc_twin_vt/TwinVtChatServiceTest.java) | 纯 Mockito (`@ExtendWith`) | 虚拟线程 + `ScopedValue` 绑定 `traceId` 对话与 `@Tool` 工具检索验证 | 会话快照正确捕获 `lastTraceId` 且退出作用域后自动释放 | OK |
| `UT-SP-016` | **VT** | [TwinVtResilienceIntegrationTest.java](../../sp_svc_twin_vt/src/test/java/me/eneisyou/sp_svc_twin_vt/TwinVtResilienceIntegrationTest.java) | `@SpringBootTest` + `@MockitoBean` | 验证 `TwinResilienceConfig` 切面顺序修正生效：外层 R4j `@CircuitBreaker` 包裹内层 Spring 7 `@Retryable` | 失败前 2 次确实触发了内层重试（证明未被内层降级吞异常）；全败后才计入外层熔断并降级 | OK |

### 3.5 エビデンス（测试证迹）采集与聚合报告命令

```bash
# 一键跑完 10 模块格式、字节码缺陷扫描、零 Docker 单测、覆盖率门禁、全仓聚合报告与 AOT 预检
./gradlew spotlessCheck spotbugsMain test jacocoTestCoverageVerification testCodeCoverageReport processAot --no-daemon

# 聚合覆盖率 HTML 证据路径（打开即可作为日本现场 UT エビデンス归档）：
# build/reports/jacoco/testCodeCoverageReport/html/index.html
```

---

## 四、日本 SIer 实装与单体测试阶段常见但「本项目未用到」的交付物大白话科普

1. **バッチ単体テスト（批处理单体测试）**：
   - **大白话**：专门测夜间批处理任务的边界条件——必测 **0 件（空文件不崩）、1 件、Chunk 提交阈值边界（如每 100 条提交一次，必测 99 / 100 / 101 条！）**，以及跑到第 50 条故意抛异常中断后，再次执行（**リラン**）是否幂等、不会把前 50 条重复入库。
2. **帳票単体テスト（报表打印单体测试）**：
   - **大白话**：把程序生成的 PDF/Excel 真打出来或者打开肉眼逐项检查——字段塞满最大字符数会不会挤破边框（文字溢れ）、遇到罕见汉字/全角半角/负数 `-1,234` / 零值 `0` 格式对不对、明细超过 1 页时第 2 页有没有正确重印表头并把页码印成 `2 / 3`。
3. **日本现场传统「Excel 贴图式エビデンス文化」与现代自动化的对比**：
   - **大白话**：在很多日本老牌 SIer 现场，哪怕跑了 JUnit，上级还会要求你建一个叫 `UTエビデンス_機能名.xlsx` 的 Excel，按 **「① 测试前数据库表截图 → ② 执行命令/画面红框截图 → ③ 测试后数据库表变化截图」** 逐条粘图留档（俗称「エクセル方眼紙エビデンス」）。这样做虽然费时，但初衷是为了给金融审计或甲方留下不可抵赖的视觉铁证；现代工程（如本项目）则通过 **CI 自动化测试日志 + JaCoCo HTML 覆盖率报告 + 不可篡改的 GitHub Actions 运行记录** 来高效替代手工贴图！
4. **ソースステップ数（LOC / KLOC）とバグ摘出密度管理**：
   - **大白话**：日本大型项目的 PM 会统计你写了多少千行有效代码（**KLOC**），以及在 UT 阶段自己测出了多少个 Bug（**バグ摘出密度 = Bug 数 / KLOC**）。经验区间比如“每 1 KLOC 测出 5~15 个 UT Bug 算正常”。如果你的代码 1000 行但 UT Bug 数是 `0`，老练的日本 PM 不会夸你是天才，反而会怀疑你**“测试写得太敷衍，Bug 全漏到后面去了”**！当然也要警惕反模式——千万别为了迎合指标故意写烂代码凑 Bug 数或写无意义的 Getter 单测刷 100% 覆盖率（本仓库根 [build.gradle.kts](../../build.gradle.kts#L202) 也特别写了这条避坑提醒！）。

---

## 五、【レビュー観点】日本现场 PUT 阶段评审要点与准出门禁

1. **假测试防线**：测试代码里有没有写了 `assertNotNull(result)` 这种糊弄人的弱断言，而没真正核对字段值、状态码或数据库落库结果？
2. **覆盖率排除合理性**：JaCoCo 是否只排除无逻辑的 DTO/实体/启动类，核心 `Service` / `Manager` / `Aspect` 的异常和分支是否真被测透？
3. **测试隔离与幂等**：把 `./gradlew test` 连续跑两遍，会不会因为测试互相污染数据或依赖执行顺序导致第二遍失败？
4. **静态扫描零忽略**：SpotBugs 报出的每一个告警是否都真正修复（仅经团队评审确认的误报才允许登记进 [config/spotbugs/exclude.xml](../../config/spotbugs/exclude.xml)）？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] 全后端 10 模块完成编码与 PR 代码评审，无未解决严重评审指摘；
- [x] `./gradlew spotlessCheck spotbugsMain test jacocoTestCoverageVerification processAot --no-daemon` 100% 绿灯；
- [x] 单体测试仕様书与覆盖率报告已留档，正式放行进入下一阶段：[后端系统集成测试（sp_05_sit.md）](./sp_05_sit.md)。
