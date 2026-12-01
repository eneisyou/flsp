# `flsp` 全局学习导航手册（Code-as-Textbook 索引）

> **阅读方式**：本项目遵循 **「Code as Text（代码即教材）」** 原则——所有注解原理、官方 Widget 选型理由、框架强制 vs 工程规范、跨端引用关系，以及私有仓库 / CI-CD 配置指南，均已采用高密度四层结构化注释直接沉淀在真实可运行的源码与配置文件中。
> 本文件作为**全局地图、源码阅读路线图与全量 `【注解】` / `【Widget】` 速查索引表**，点击任意路径即可直达对应代码沉浸式学习；视觉与 3D 动效蓝图见 [vision.md](./vision.md)。

---

## 一、双栈对称平铺架构全景

根目录本身为空壳总管（[settings.gradle.kts](../settings.gradle.kts) + [pubspec.yaml](../pubspec.yaml)），全部 9 个模块平铺在根目录，业务包名、配置前缀与镜像名均与仓库名 `flsp` 解耦，可独立复用于多项目：

| 层次               | 后端（Java 25 + Spring Boot 4.2 + Gradle 9.9）                                                  | 前端（Dart 3.14 + Flutter `material_ui` + Pub Workspaces）                | 对称职责                                                                       |
| :----------------- | :---------------------------------------------------------------------------------------------- | :------------------------------------------------------------------------ | :----------------------------------------------------------------------------- |
| **纯语言公共契约** | [`ja_lib_common/`](../ja_lib_common/build.gradle.kts)（零 Spring）                              | [`da_pkg_common/`](../da_pkg_common/pubspec.yaml)（零 Flutter）           | 不可变 DTO、统一响应信封 `ApiResponse`、业务异常、`@AuditLog` / `package:meta` |
| **框架公共基座**   | [`sp_lib_config/`](../sp_lib_config/build.gradle.kts)（多 `@AutoConfiguration`）                | [`fl_pkg_widget/`](../fl_pkg_widget/pubspec.yaml)（黑·青·橙 3D 设计系统） | 跨服务横切能力（AOP/全局异常/CORS/AOT） ↔ 跨页面 UI/动效/滚轮引擎/3D 舞台      |
| **业务应用层**     | `sp_svc_resume` (8081) / `sp_svc_visitor` (8082) / `sp_svc_twin` (8083) / `sp_svc_admin` (8084) | [`fl_app_client/`](../fl_app_client/pubspec.yaml)（一期 Flutter Web SPA） | 领域微服务闭环 + Thymeleaf SSR 后台 ↔ DI + Bloc/Cubit + `go_router` 局域路由   |

---

## 二、同类技术「独立完整流程」教学对照表

为了避免把同类框架混杂在同一段代码里造成混淆，本项目为每组核心对比技术分别分配了**互不重叠的独立业务闭环**，推荐成对打开并排阅读：

| 对比维度             | 方案 A（完整独立流程）                                                                                                                                                                                                                                                                                               | 方案 B（完整独立流程）                                                                                                                                                                                                                                                                                                                                                                  |
| :------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **持久化全套 CRUD**  | **Spring Data JPA**：[`ProjectEntity.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/entity/ProjectEntity.java) + [`ProjectRepository.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/repository/ProjectRepository.java)（含 `@Version` 乐观锁与 JPQL）                              | **MyBatis 4.0.1**：[`SkillRecord.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillRecord.java) + [`SkillMapper.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillMapper.java)（`t_skill` 全套增删改查、主键回填、`<script>` 动态 SQL、`GROUP BY` 聚合）                                                                            |
| **并发线程模型**     | **经典平台线程池**：[`sp_svc_resume/application.yaml`](../sp_svc_resume/src/main/resources/application.yaml) & [`sp_svc_admin/application.yaml`](../sp_svc_admin/src/main/resources/application.yaml)（`virtual.enabled: false`）                                                                                    | **Java 25 虚拟线程 + `ScopedValue`**：[`sp_svc_visitor/application.yaml`](../sp_svc_visitor/src/main/resources/application.yaml) + [`VisitorTraceContext.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/context/VisitorTraceContext.java) + [`VisitorEventPublisher.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/mq/VisitorEventPublisher.java) |
| **微服务容错韧性**   | **Spring Framework 7 原生零依赖韧性**：[`VisitorService.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/service/VisitorService.java)（`@ConcurrencyLimit`）+ [`AdminGatewayService.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/service/AdminGatewayService.java)（`@Retryable`） | **Resilience4j 2.4.0 断路器状态机**：[`TwinKnowledgeService.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/service/TwinKnowledgeService.java)（`@CircuitBreaker` + `fallbackMethod`）+ [`sp_svc_twin/application.yaml`](../sp_svc_twin/src/main/resources/application.yaml)                                                                                                |
| **Redis 用法**       | **声明式 Spring Cache**：[`ResumeCacheManager.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/manager/ResumeCacheManager.java)（`@Cacheable` / `@CacheEvict`，独立 Manager 防自调用坑）                                                                                                              | **Spring Data Redis `@RedisHash`**：[`TwinSessionRedisEntity.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/redis/TwinSessionRedisEntity.java) + [`TwinSessionStore.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/redis/TwinSessionStore.java)（对象级 Hash + `@TimeToLive`）                                                                                |
| **前端渲染形态**     | **服务端渲染（Thymeleaf SSR）**：[`sp_svc_admin/templates/`](../sp_svc_admin/src/main/resources/templates/layout.html) + [`ResumeAdminController.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/controller/ResumeAdminController.java)（PRG + CSRF）                                                  | **客户端 SPA（Flutter Web）**：[`PortfolioShellPage`](../fl_app_client/lib/pages/portfolio_shell_page.dart) + [`app_router.dart`](../fl_app_client/lib/router/app_router.dart)（`ShellRoute` 局域路由）                                                                                                                                                                                 |
| **Native 容器打包**  | **Gradle `bootBuildImage`（Buildpacks）**：根目录 [`build.gradle.kts`](../build.gradle.kts) + [`.github/workflows/cd.yaml`](../.github/workflows/cd.yaml)                                                                                                                                                            | **自定义多阶段 Dockerfile**：[`docker/native.Dockerfile`](../docker/native.Dockerfile)（GraalVM JDK 25 + Distroless nonroot）                                                                                                                                                                                                                                                           |
| **Flutter 状态管理** | **事件驱动 `Bloc`**：[`resume_bloc.dart`](../fl_app_client/lib/features/resume/bloc/resume_bloc.dart) & [`twin_chat_bloc.dart`](../fl_app_client/lib/features/twin/bloc/twin_chat_bloc.dart)                                                                                                                         | **方法驱动 `Cubit`**：[`visitor_cubit.dart`](../fl_app_client/lib/features/visitor/cubit/visitor_cubit.dart)（零 Event 样板 + 乐观更新）                                                                                                                                                                                                                                                |
| **Flutter 动画体系** | **隐式动画**：[`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) & [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart)（`AnimatedContainer` / `AnimatedScale`）                                                                                     | **显式动画**：[`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart)（`AnimationController`）& [`narrative_scroll_controller.dart`](../fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart)（`Ticker` 帧循环）                                                                                                                              |

---

## 三、前后端概念横向速查表

| 工程关注点     | Java 25 / Spring Boot 4 实现                                                                                                                    | Dart 3.14 / Flutter 实现                                                                                                                                   |
| :------------- | :---------------------------------------------------------------------------------------------------------------------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 多模块工作区   | [`settings.gradle.kts`](../settings.gradle.kts) + [`gradle/libs.versions.toml`](../gradle/libs.versions.toml)                                   | [`pubspec.yaml`](../pubspec.yaml)（Pub Workspaces）                                                                                                        |
| 不可变数据模型 | Java 25 `record`（[`ResumeContracts.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java)）                 | `@freezed abstract class`（[`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart)）                                                     |
| JSON 序列化    | Jackson 3 + `@JsonProperty` / `@JsonAlias`                                                                                                      | `json_serializable` + `@JsonKey`（零反射代码生成）                                                                                                         |
| 依赖注入 IoC   | `@Service` + `@RequiredArgsConstructor` + `@AutoConfiguration`                                                                                  | `get_it` 9 + `injectable` 3（[`injection.dart`](../fl_app_client/lib/di/injection.dart)）                                                                  |
| 异常统一治理   | `BusinessException` + [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java) | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) + [`flsp_api_client.dart`](../da_pkg_common/lib/src/client/flsp_api_client.dart) |
| 静态契约保护   | Jakarta Bean Validation (`@NotBlank`/`@Pattern`)                                                                                                | `package:meta` (`@immutable`/`@useResult`/`@visibleForTesting`)                                                                                            |
| 测试金字塔     | JUnit 5 -> `ApplicationContextRunner` -> `MockMvc` / `@DataJpaTest` -> Testcontainers                                                           | `dart test` -> `flutter test` + `bloc_test`/`mocktail` -> Widget 冒烟测试                                                                                  |

---

## 四、推荐源码阅读路线图（从 0 到全栈贯通）

### 路线 A：工程骨架与公共基座（第 1 站）

1. 根构建与基础设施：[`gradle/libs.versions.toml`](../gradle/libs.versions.toml) → [`settings.gradle.kts`](../settings.gradle.kts) → [`build.gradle.kts`](../build.gradle.kts) → [`docker-compose.yml`](../docker-compose.yml) → [`.github/workflows/ci.yaml`](../.github/workflows/ci.yaml) & [`.github/workflows/cd.yaml`](../.github/workflows/cd.yaml)
2. 纯 Java 契约：[`ApiResponse.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java) → [`ResumeContracts.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java) → [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java)
3. 自定义 Starter 自动配置：[`AutoConfiguration.imports`](../sp_lib_config/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports) → [`AuditAopAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/AuditAopAutoConfiguration.java) → [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) → [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java) → [`SpLibConfigRuntimeHints.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aot/SpLibConfigRuntimeHints.java)

### 路线 B：后端 4 大微服务（按业务链路推进）

1. **`sp_svc_resume`（内容中枢）**：Liquibase [`db.changelog-master.yaml`](../sp_svc_resume/src/main/resources/db/changelog/db.changelog-master.yaml)（含 `003` 增量加列）→ 并排对比 [`ProjectRepository.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/repository/ProjectRepository.java) 与 [`SkillMapper.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillMapper.java) → [`ResumeCacheManager.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/manager/ResumeCacheManager.java) → [`ResumeService.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/service/ResumeService.java) → 四层测试 [`ResumeRepositorySliceTest.java`](../sp_svc_resume/src/test/java/me/eneisyou/sp_svc_resume/ResumeRepositorySliceTest.java) & [`ResumeSystemIntegrationTest.java`](../sp_svc_resume/src/test/java/me/eneisyou/sp_svc_resume/ResumeSystemIntegrationTest.java)
2. **`sp_svc_visitor`（高并发异步互动）**：[`VisitorTraceContext.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/context/VisitorTraceContext.java) → [`VisitorController.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/controller/VisitorController.java) → [`VisitorService.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/service/VisitorService.java) → [`VisitorEventPublisher.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/mq/VisitorEventPublisher.java) → [`VisitorEventConsumer.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/mq/VisitorEventConsumer.java)
3. **`sp_svc_twin`（AI 与韧性编排）**：[`ResumeHttpClient.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/client/ResumeHttpClient.java) → [`TwinKnowledgeService.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/service/TwinKnowledgeService.java) → [`TwinResumeAiTools.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/ai/TwinResumeAiTools.java) → [`TwinSessionStore.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/redis/TwinSessionStore.java) → [`TwinResilienceIntegrationTest.java`](../sp_svc_twin/src/test/java/me/eneisyou/sp_svc_twin/TwinResilienceIntegrationTest.java)
4. **`sp_svc_admin`（SSR 与安全防线）**：[`AdminSecurityConfig.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/config/AdminSecurityConfig.java) → [`AdminHttpClientConfig.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/config/AdminHttpClientConfig.java) → [`AdminGatewayService.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/service/AdminGatewayService.java) → [`ResumeAdminController.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/controller/ResumeAdminController.java) → [`layout.html`](../sp_svc_admin/src/main/resources/templates/layout.html)

### 路线 C：前端 Dart / Flutter 3D 叙事展示站

1. 纯 Dart 契约层：[`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) → [`api_response.dart`](../da_pkg_common/lib/src/model/api_response.dart) → [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) → [`flsp_api_client.dart`](../da_pkg_common/lib/src/client/flsp_api_client.dart)
2. 设计系统与 3D 舞台：[`flsp_theme.dart`](../fl_pkg_widget/lib/src/theme/flsp_theme.dart) → [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) → [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) ↔ [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) → [`narrative_scroll_controller.dart`](../fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart) → [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart)
3. 主应用组装：[`main.dart`](../fl_app_client/lib/main.dart) → [`injection.dart`](../fl_app_client/lib/di/injection.dart) → [`app_router.dart`](../fl_app_client/lib/router/app_router.dart) → 并排对比 [`resume_bloc.dart`](../fl_app_client/lib/features/resume/bloc/resume_bloc.dart) 与 [`visitor_cubit.dart`](../fl_app_client/lib/features/visitor/cubit/visitor_cubit.dart) → [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart)（观察 `BlocListener`/`BlocBuilder`/`BlocSelector`）→ [`visitor_column_view.dart`](../fl_app_client/lib/pages/widgets/visitor_column_view.dart)（观察 `BlocConsumer`）

---

## 五、全仓全量 `【注解】` 与 `【Widget】` 速查索引表

> 下表完整列出本仓库源码中**实际使用的 100% Java 注解、Dart 注解与 Flutter 组件**，严格按**全仓出现频次从高到低**排序（高频核心在上、低频专项在下）；点击右侧链接可直达该项最详尽的 `【注解】` / `【Widget】` 教学注释源码处。

### 5.1 Java 25 / Spring Boot 4 / 生态全量注解索引（共 114 个不重复注解）

| 注解 | 频次 | 核心作用（一句话定位） | 最详注释源码 |
| :--- | :---: | :--- | :--- |
| `@Column` | 42 | JPA 字段到数据库列的映射，定义列名、非空、唯一与长度约束 | [`ProjectEntity.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/entity/ProjectEntity.java) |
| `@Size` | 41 | Jakarta Validation 限制字符串长度或集合大小区间 | [`UpsertProjectRequest.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/dto/UpsertProjectRequest.java) |
| `@Test` | 32 | JUnit 5 标记可执行测试方法 | [`ResumeServiceTest.java`](../sp_svc_resume/src/test/java/me/eneisyou/sp_svc_resume/ResumeServiceTest.java) |
| `@DisplayName` | 32 | JUnit 5 为测试用例赋予中文业务语义可读标题 | [`ApiResponseTest.java`](../ja_lib_common/src/test/java/me/eneisyou/ja_lib_common/ApiResponseTest.java) |
| `@JsonProperty` | 28 | Jackson 显式指定 JSON 序列化/反序列化键名（对齐前端蛇形契约） | [`ResumeContracts.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java) |
| `@Operation` | 23 | OpenAPI 3 / Springdoc 描述接口摘要与业务用途（生成 Swagger UI） | [`ResumeController.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/controller/ResumeController.java) |
| `@Transactional` | 21 | Spring 声明式事务边界控制（`readOnly = true` 优化只读快照） | [`ResumeService.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/service/ResumeService.java) |
| `@NotBlank` | 19 | Jakarta Validation 校验字符串非 null 且去除空白后非空 | [`UpsertProfileRequest.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/dto/UpsertProfileRequest.java) |
| `@GetMapping` | 17 | 映射 HTTP GET 只读查询请求到 Controller 处理方法 | [`ResumeController.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/controller/ResumeController.java) |
| `@PathVariable` | 15 | 绑定 URL 路径模板变量（如 `/projects/{slug}`），需 `-parameters` | [`ResumeController.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/controller/ResumeController.java) |
| `@AuditLog` | 15 | 本项目自定义审计注解，由 `sp_lib_config` AOP 切面无侵入记录耗时与操作 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@Slf4j` | 12 | Lombok 编译期生成 `private static final Logger log` 日志字段 | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@Value` | 12 | Spring 读取配置文件或环境变量属性（支持 `${KEY:default}` 默认值） | [`ResumeEventPublisher.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mq/ResumeEventPublisher.java) |
| `@RequiredArgsConstructor` | 11 | Lombok 为所有 `final` 字段生成构造器，配合 Spring 实现推荐的构造器注入 | [`ResumeService.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/service/ResumeService.java) |
| `@PostMapping` | 11 | 映射 HTTP POST 新增/提交请求到 Controller 方法 | [`VisitorController.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/controller/VisitorController.java) |
| `@Bean` | 10 | 在 `@Configuration` / `@AutoConfiguration` 中将方法返回值注册为 Spring Bean | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@Getter` | 9 | Lombok 编译期生成所有字段的 getter（实体/枚举首选，避免 `@Data` 陷阱） | [`BusinessException.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/exception/BusinessException.java) |
| `@RequestBody` | 9 | 通过 Jackson 将 HTTP JSON 请求体反序列化为方法参数对象 | [`ResumeController.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/controller/ResumeController.java) |
| `@Valid` | 8 | 触发参数对象的 Jakarta Bean Validation 递归校验，失败进全局异常或 `BindingResult` | [`ResumeController.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/controller/ResumeController.java) |
| `@Autowired` | 7 | 指示 Spring 按类型注入依赖（本项目仅用于测试类字段注入，生产代码一律构造器注入） | [`ResumeControllerTest.java`](../sp_svc_resume/src/test/java/me/eneisyou/sp_svc_resume/ResumeControllerTest.java) |
| `@Setter` | 7 | Lombok 生成可变字段 setter（用于 JPA 实体与 Thymeleaf 表单绑定对象） | [`ProjectEntity.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/entity/ProjectEntity.java) |
| `@Component` | 7 | 通用 Spring 容器托管组件标记（Manager / MQ Publisher / AI Tools 等） | [`ResumeCacheManager.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/manager/ResumeCacheManager.java) |
| `@SpringBootTest` | 6 | 启动完整 Spring Boot 应用上下文执行端到端/AOP 集成测试 | [`TwinResilienceIntegrationTest.java`](../sp_svc_twin/src/test/java/me/eneisyou/sp_svc_twin/TwinResilienceIntegrationTest.java) |
| `@Configuration` | 6 | 声明 Spring Java 配置类（CGLIB 代理保证内部 `@Bean` 单例语义） | [`AdminSecurityConfig.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/config/AdminSecurityConfig.java) |
| `@Id` | 6 | 声明实体主键（注意区分 `jakarta.persistence.Id` 与 Redis 用的 `org.springframework.data.annotation.Id`） | [`ProjectEntity.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/entity/ProjectEntity.java) / [`TwinSessionRedisEntity.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/redis/TwinSessionRedisEntity.java) |
| `@RequestMapping` | 6 | 为 Controller 类定义统一的 URL 路径前缀 | [`ResumeController.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/controller/ResumeController.java) |
| `@GetExchange` | 6 | Spring 7 声明式 HTTP 接口客户端发起 GET 请求 | [`ResumeHttpClient.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/client/ResumeHttpClient.java) |
| `@Param` | 5 | 绑定 SQL 命名参数（注意区分 MyBatis `org.apache.ibatis.annotations.Param` 与 Spring Data `...query.Param`） | [`SkillMapper.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillMapper.java) / [`ProjectRepository.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/repository/ProjectRepository.java) |
| `@Entity` | 5 | 标记类为 JPA 持久化实体，与数据库表建立 ORM 映射 | [`ProjectEntity.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/entity/ProjectEntity.java) |
| `@Table` | 5 | 指定 JPA 实体对应的数据库物理表名（如 `t_project`） | [`ProjectEntity.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/entity/ProjectEntity.java) |
| `@GeneratedValue` | 5 | 指定 JPA 主键生成策略（`IDENTITY` 委派数据库自增序列） | [`ProjectEntity.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/entity/ProjectEntity.java) |
| `@Select` | 5 | MyBatis 注解式查询 SQL（支持 `<script>` 动态条件与 `GROUP BY` 聚合） | [`SkillMapper.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillMapper.java) |
| `@Service` | 5 | 标注领域业务编排层 Bean（语义细化版的 `@Component`） | [`VisitorService.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/service/VisitorService.java) |
| `@ToolParam` | 5 | Spring AI 2.0 描述工具方法参数语义，自动生成大模型 Function Calling JSON Schema | [`TwinResumeAiTools.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/ai/TwinResumeAiTools.java) |
| `@ExceptionHandler` | 4 | 指定全局异常处理器拦截并转换的特定异常类型 | [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java) |
| `@ActiveProfiles` | 4 | 在测试类上强制激活 `test` Profile（加载 `application-test.yaml` 独立内存库） | [`ResumeServiceTest.java`](../sp_svc_resume/src/test/java/me/eneisyou/sp_svc_resume/ResumeServiceTest.java) |
| `@SpringBootApplication` | 4 | Spring Boot 组合入口注解（配置类 + 自动装配 + 组件扫描） | [`ResumeApplication.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/ResumeApplication.java) |
| `@HttpExchange` | 4 | Spring 7 声明式 HTTP 接口客户端基础路径标记（配合 `RestClient` 代理） | [`ResumeHttpClient.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/client/ResumeHttpClient.java) |
| `@WithMockUser` | 4 | Spring Security Test 模拟已认证用户与角色，绕过真实表单登录测试鉴权逻辑 | [`AdminSecurityTest.java`](../sp_svc_admin/src/test/java/me/eneisyou/sp_svc_admin/AdminSecurityTest.java) |
| `@Controller` | 4 | Spring MVC 服务端视图控制器（返回逻辑视图名交由 Thymeleaf 渲染 HTML） | [`ResumeAdminController.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/controller/ResumeAdminController.java) |
| `@Retryable` | 4 | Spring Framework 7 原生零依赖自动重试（`maxRetries` + 指数退避 + `jitter`，仅限幂等读） | [`AdminGatewayService.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/service/AdminGatewayService.java) |
| `@Data` | 3 | Lombok 组合生成 Getter/Setter/equals/hashCode/toString（仅用于纯值/MyBatis/Redis 对象，避开 JPA 实体） | [`SkillRecord.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillRecord.java) |
| `@Builder` | 3 | Lombok 编译期生成建造者模式 API，简化多字段对象构建 | [`PageQuery.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/PageQuery.java) |
| `@NoArgsConstructor` | 3 | Lombok 生成无参构造器（供框架反序列化或反射实例化） | [`SkillRecord.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillRecord.java) |
| `@AllArgsConstructor` | 3 | Lombok 生成全参构造器（配合 `@Builder` 使用） | [`SkillRecord.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillRecord.java) |
| `@Min` | 3 | Jakarta Validation 限制数值字段下界 | [`UpsertSkillRequest.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/dto/UpsertSkillRequest.java) |
| `@ConditionalOnProperty` | 3 | 仅当指定配置属性匹配目标值时才激活 Bean（实现 Serverless 按需关闭 MQ/审计） | [`VisitorEventConsumer.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/mq/VisitorEventConsumer.java) |
| `@ConditionalOnMissingBean` | 3 | 仅当业务服务未自定义同类 Bean 时才注册默认实现（Starter 可覆盖基石） | [`AuditAopAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/AuditAopAutoConfiguration.java) |
| `@RestController` | 3 | `@Controller` + `@ResponseBody` 组合，直接将返回值序列化为 JSON | [`ResumeController.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/controller/ResumeController.java) |
| `@Tag` | 3 | OpenAPI 3 为 Controller 下的一组接口声明文档分组标签 | [`VisitorController.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/controller/VisitorController.java) |
| `@DeleteMapping` | 3 | 映射 HTTP DELETE 删除请求到 Controller 方法 | [`ResumeController.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/controller/ResumeController.java) |
| `@JsonAlias` | 3 | Jackson 反序列化兼容多个输入键名（同时兼容蛇形与驼峰请求体） | [`CreateVisitorMessageRequest.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/dto/CreateVisitorMessageRequest.java) |
| `@RabbitListener` | 3 | 声明 RabbitMQ 消息队列监听消费者方法 | [`VisitorEventConsumer.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/mq/VisitorEventConsumer.java) |
| `@QueueBinding` | 3 | 在 `@RabbitListener` 内声明式绑定 Queue、Exchange 与 Routing Key | [`VisitorEventConsumer.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/mq/VisitorEventConsumer.java) |
| `@Queue` | 3 | 声明 RabbitMQ 持久化队列属性及死信路由参数 | [`VisitorEventConsumer.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/mq/VisitorEventConsumer.java) |
| `@Exchange` | 3 | 声明 RabbitMQ Topic/Direct 交换机及其持久化配置 | [`TwinResumeSyncListener.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/mq/TwinResumeSyncListener.java) |
| `@MockitoBean` | 3 | Spring Boot 4 / Framework 7 新一代测试替换容器 Bean 的 Mock 注解（取代已废弃 `@MockBean`） | [`TwinResilienceIntegrationTest.java`](../sp_svc_twin/src/test/java/me/eneisyou/sp_svc_twin/TwinResilienceIntegrationTest.java) |
| `@Tool` | 3 | Spring AI 2.0 将 Java 方法暴露为大模型可自主调用的工具（Function Calling） | [`TwinResumeAiTools.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/ai/TwinResumeAiTools.java) |
| `@Builder.Default` | 2 | 保留字段初始默认值不被 Lombok `@Builder` 覆盖为 `0` / `null` | [`PageQuery.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/PageQuery.java) |
| `@Max` | 2 | Jakarta Validation 限制数值字段上界 | [`UpsertSkillRequest.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/dto/UpsertSkillRequest.java) |
| `@AutoConfiguration` | 2 | Spring Boot 4 自定义 Starter 自动配置类标记（注册于 `AutoConfiguration.imports`） | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@Override` | 2 | 编译器校验方法签名严格覆写父类或接口方法，防止拼写静默失效 | [`SpLibConfigRuntimeHints.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aot/SpLibConfigRuntimeHints.java) |
| `@Pattern` | 2 | Jakarta Validation 按正则表达式校验字符串格式（如 slug 仅限小写字母与短横线） | [`UpsertProjectRequest.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/dto/UpsertProjectRequest.java) |
| `@Email` | 2 | Jakarta Validation 校验字符串符合电子邮箱格式 | [`UpsertProfileRequest.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/dto/UpsertProfileRequest.java) |
| `@PutMapping` | 2 | 映射 HTTP PUT 幂等全量更新请求 | [`ResumeController.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/controller/ResumeController.java) |
| `@RequestParam` | 2 | 绑定 URL 查询参数（如 `?category=Backend&minProficiency=85`） | [`ResumeController.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/controller/ResumeController.java) |
| `@EnableResilientMethods` | 2 | 启用 Spring Framework 7 原生韧性注解（`@Retryable` / `@ConcurrencyLimit`）拦截器 | [`VisitorResilienceConfig.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/config/VisitorResilienceConfig.java) |
| `@Argument` | 2 | 为 RabbitMQ 队列传入扩展参数（如 `x-dead-letter-exchange` 绑定死信队列） | [`VisitorEventConsumer.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/mq/VisitorEventConsumer.java) |
| `@Mock` | 2 | Mockito 创建纯单元测试隔离替身（零 Spring 容器毫秒级启动） | [`TwinChatServiceTest.java`](../sp_svc_twin/src/test/java/me/eneisyou/sp_svc_twin/TwinChatServiceTest.java) |
| `@BeforeEach` | 2 | JUnit 5 在每个 `@Test` 执行前重置测试前置状态 | [`AdminSecurityTest.java`](../sp_svc_admin/src/test/java/me/eneisyou/sp_svc_admin/AdminSecurityTest.java) |
| `@PostExchange` | 2 | Spring 7 声明式 HTTP 接口客户端发起 POST 请求 | [`ResumeAdminClient.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/client/ResumeAdminClient.java) |
| `@ModelAttribute` | 2 | 将 Thymeleaf HTML 表单提交字段绑定到 Java 表单对象 | [`ResumeAdminController.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/controller/ResumeAdminController.java) |
| `@DeleteExchange` | 2 | Spring 7 声明式 HTTP 接口客户端发起 DELETE 请求 | [`VisitorAdminClient.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/client/VisitorAdminClient.java) |
| `@Target` | 1 | Java 元注解，限定自定义注解可标注的语法位置（如 `METHOD`） | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@Retention` | 1 | Java 元注解，保留策略为 `RUNTIME` 以便 Spring AOP 运行期读取 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@Documented` | 1 | Java 元注解，令自定义注解自动收录到 Javadoc 输出中 | [`AuditLog.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/annotation/AuditLog.java) |
| `@JsonInclude` | 1 | Jackson 控制序列化忽略规则（`NON_NULL` 省去空字段减少载荷体积） | [`ApiResponse.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java) |
| `@JsonFormat` | 1 | Jackson 指定日期时间序列化格式（如 ISO-8601 字符串） | [`ApiResponse.java`](../ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java) |
| `@RestControllerAdvice` | 1 | 全局 Controller 切面，统一拦截全站异常并返回标准 JSON `ApiResponse` | [`GlobalExceptionHandler.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java) |
| `@ConfigurationProperties` | 1 | 将 `application.yaml` 前缀下的配置强类型绑定到不可变 Java Record | [`SpLibConfigProperties.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/properties/SpLibConfigProperties.java) |
| `@Aspect` | 1 | AspectJ / Spring AOP 切面类标记，封装横切关注点逻辑 | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@Around` | 1 | AOP 环绕通知，可完整包裹目标方法前后执行计时、审计与异常捕获 | [`AuditAspect.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java) |
| `@ConditionalOnClass` | 1 | 仅当类路径存在指定类（如 `ProceedingJoinPoint`）时才装配配置类 | [`AuditAopAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/AuditAopAutoConfiguration.java) |
| `@ConditionalOnWebApplication` | 1 | 仅在 Servlet Web 应用环境下生效，避免非 Web/CLI 工程装配冲突 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@EnableConfigurationProperties` | 1 | 显式激活指定 `@ConfigurationProperties` 类并注册为 Bean | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@ImportRuntimeHints` | 1 | 向 Spring Boot 4 AOT / GraalVM Native 编译期注册资源与反射提示白名单 | [`WebCommonAutoConfiguration.java`](../sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java) |
| `@Testcontainers` | 1 | JUnit 5 自动管理测试容器生命周期（`disabledWithoutDocker = true` 优雅降级） | [`ResumeSystemIntegrationTest.java`](../sp_svc_resume/src/test/java/me/eneisyou/sp_svc_resume/ResumeSystemIntegrationTest.java) |
| `@Container` | 1 | 标记需由 Testcontainers 托管启停的 Docker 容器字段（如 PostgreSQL 17） | [`ResumeSystemIntegrationTest.java`](../sp_svc_resume/src/test/java/me/eneisyou/sp_svc_resume/ResumeSystemIntegrationTest.java) |
| `@ServiceConnection` | 1 | Spring Boot 4 自动将容器动态端口与凭据注入 `DataSource`（零硬编码 URL） | [`ResumeSystemIntegrationTest.java`](../sp_svc_resume/src/test/java/me/eneisyou/sp_svc_resume/ResumeSystemIntegrationTest.java) |
| `@DataJpaTest` | 1 | Spring Boot 4.2 JPA 切片测试注解，仅加载持久层与事务回滚，加速验证 | [`ResumeRepositorySliceTest.java`](../sp_svc_resume/src/test/java/me/eneisyou/sp_svc_resume/ResumeRepositorySliceTest.java) |
| `@AutoConfigureMockMvc` | 1 | 自动装配 `MockMvc`，无需启动真实端口即可全链路模拟 HTTP 请求 | [`ResumeControllerTest.java`](../sp_svc_resume/src/test/java/me/eneisyou/sp_svc_resume/ResumeControllerTest.java) |
| `@Query` | 1 | Spring Data JPA 编写显式 JPQL/原生 SQL 查询以替代长方法名推导 | [`ProjectRepository.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/repository/ProjectRepository.java) |
| `@EnableCaching` | 1 | 启用 Spring Cache 代理拦截（独立配置类隔离，避免破坏 `@DataJpaTest`） | [`ResumeCacheConfig.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/config/ResumeCacheConfig.java) |
| `@Version` | 1 | JPA 乐观锁版本号字段，防并发覆盖写并在冲突时抛 `OptimisticLockException` | [`ProjectEntity.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/entity/ProjectEntity.java) |
| `@Mapper` | 1 | MyBatis 4.0.1 声明 SQL 映射器接口并交由 Spring 自动扫描生成代理 | [`SkillMapper.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillMapper.java) |
| `@Insert` | 1 | MyBatis 注解式插入 SQL 语句 | [`SkillMapper.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillMapper.java) |
| `@Options` | 1 | MyBatis 声明自增主键回填（`useGeneratedKeys = true, keyProperty = "id"`） | [`SkillMapper.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillMapper.java) |
| `@Update` | 1 | MyBatis 注解式更新 SQL 语句 | [`SkillMapper.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillMapper.java) |
| `@Delete` | 1 | MyBatis 注解式删除 SQL 语句 | [`SkillMapper.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/mapper/SkillMapper.java) |
| `@Cacheable` | 1 | Spring Cache 读穿透缓存：命中直接返回，未命中查库并回填 | [`ResumeCacheManager.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/manager/ResumeCacheManager.java) |
| `@CacheEvict` | 1 | Spring Cache 写后清理缓存，维护数据库与缓存最终一致性 | [`ResumeCacheManager.java`](../sp_svc_resume/src/main/java/me/eneisyou/sp_svc_resume/manager/ResumeCacheManager.java) |
| `@EnableAsync` | 1 | 启用 Spring 异步方法执行（在虚拟线程模式下自动由虚拟线程调度） | [`VisitorResilienceConfig.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/config/VisitorResilienceConfig.java) |
| `@PatchMapping` | 1 | 映射 HTTP PATCH 局部状态变更请求（如标记留言已读） | [`VisitorController.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/controller/VisitorController.java) |
| `@Async` | 1 | 将事件发送等非核心链路异步抛出主请求线程，缩短接口响应延迟 | [`VisitorEventPublisher.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/mq/VisitorEventPublisher.java) |
| `@TransactionalEventListener` | 1 | 绑定事务阶段（`AFTER_COMMIT`）触发监听，杜绝回滚后发出幽灵 MQ 消息 | [`VisitorEventPublisher.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/mq/VisitorEventPublisher.java) |
| `@ConcurrencyLimit` | 1 | Spring Framework 7 原生并发舱壁限流，保护虚拟线程下游数据库连接池 | [`VisitorService.java`](../sp_svc_visitor/src/main/java/me/eneisyou/sp_svc_visitor/service/VisitorService.java) |
| `@ExtendWith` | 1 | JUnit 5 挂载扩展（如 `MockitoExtension.class` 自动初始化 `@Mock`） | [`TwinChatServiceTest.java`](../sp_svc_twin/src/test/java/me/eneisyou/sp_svc_twin/TwinChatServiceTest.java) |
| `@RedisHash` | 1 | Spring Data Redis 将对象映射为 Redis Hash 结构（对比 Spring Cache 整包缓存） | [`TwinSessionRedisEntity.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/redis/TwinSessionRedisEntity.java) |
| `@TimeToLive` | 1 | 指定 Redis Hash 对象的动态过期秒数（TTL），实现会话自动淘汰 | [`TwinSessionRedisEntity.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/redis/TwinSessionRedisEntity.java) |
| `@CircuitBreaker` | 1 | Resilience4j 2.4.0 断路器状态机，下游连续失败时快速熔断并走 `fallbackMethod` | [`TwinKnowledgeService.java`](../sp_svc_twin/src/main/java/me/eneisyou/sp_svc_twin/service/TwinKnowledgeService.java) |
| `@EnableWebSecurity` | 1 | 启用 Spring Security 7 Web 安全过滤器链与自定义 `SecurityFilterChain` | [`AdminSecurityConfig.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/config/AdminSecurityConfig.java) |
| `@EnableMethodSecurity` | 1 | 启用方法级细粒度权限注解支持（如 `@PreAuthorize`） | [`AdminSecurityConfig.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/config/AdminSecurityConfig.java) |
| `@PutExchange` | 1 | Spring 7 声明式 HTTP 接口客户端发起 PUT 更新请求 | [`ResumeAdminClient.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/client/ResumeAdminClient.java) |
| `@PatchExchange` | 1 | Spring 7 声明式 HTTP 接口客户端发起 PATCH 请求（配合 JDK HttpClient） | [`VisitorAdminClient.java`](../sp_svc_admin/src/main/java/me/eneisyou/sp_svc_admin/client/VisitorAdminClient.java) |

---

### 5.2 Dart 3.14 / Freezed 3 / Injectable 3 / `package:meta` 全量注解索引（共 15 个不重复注解）

| 注解 | 频次 | 核心作用（一句话定位） | 最详注释源码 |
| :--- | :---: | :--- | :--- |
| `@override` | 70 | Dart 内置静态检查注解，确保子类成员严格覆写父类或接口契约 | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `@Default` | 45 | Freezed 3 为可选命名参数提供编译期安全默认值（如空列表 / `false`） | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@JsonKey` | 29 | `json_serializable` 将后端蛇形字段（如 `trace_id`）映射为 Dart 驼峰属性 | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@freezed` | 17 | Freezed 3 编译期生成不可变数据类、`copyWith`、值相等与 `sealed` 模式匹配 | [`resume_models.dart`](../da_pkg_common/lib/src/model/resume_models.dart) |
| `@Named` | 9 | `injectable` 3 按名称区分同类型依赖（如 3 个微服务的 `String` BaseURL，对标 `@Qualifier`） | [`injection.dart`](../fl_app_client/lib/di/injection.dart) |
| `@immutable` | 4 | `package:meta` 强制类及子类字段全部 `final`，保障值对象与 `const` Widget 树安全 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@dev` | 3 | `injectable` 3 环境隔离标记，仅在开发环境注册本机 `localhost:808x` 地址（对标 `@Profile("dev")`） | [`injection.dart`](../fl_app_client/lib/di/injection.dart) |
| `@prod` | 3 | `injectable` 3 环境隔离标记，生产环境读取 `--dart-define` 云端地址（对标 `@Profile("prod")`） | [`injection.dart`](../fl_app_client/lib/di/injection.dart) |
| `@injectable` | 3 | `injectable` 3 注册多例工厂（每次获取新实例，专供 Bloc/Cubit，对标 `@Scope("prototype")`） | [`resume_bloc.dart`](../fl_app_client/lib/features/resume/bloc/resume_bloc.dart) |
| `@JsonSerializable` | 1 | 编译期生成零反射 `fromJson`/`toJson`（`genericArgumentFactories: true` 支撑泛型信封） | [`api_response.dart`](../da_pkg_common/lib/src/model/api_response.dart) |
| `@useResult` | 1 | `package:meta` 提醒调用方不得丢弃方法返回值，防止遗漏错误处理 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@visibleForTesting` | 1 | `package:meta` 限定测试专用构造器仅允许在 `test/` 中调用，生产调用触发告警 | [`api_exception.dart`](../da_pkg_common/lib/src/model/api_exception.dart) |
| `@InjectableInit` | 1 | `injectable` 3 DI 扫描入口，触发 `build_runner` 生成 `injection.config.dart` | [`injection.dart`](../fl_app_client/lib/di/injection.dart) |
| `@module` | 1 | 声明第三方或手动构建对象的提供者模块（对标 Spring `@Configuration` + `@Bean`） | [`injection.dart`](../fl_app_client/lib/di/injection.dart) |
| `@lazySingleton` | 1 | 首次访问时延迟初始化并全局复用单一实例（如 `FlspApiClient` 复用 Dio 连接池） | [`injection.dart`](../fl_app_client/lib/di/injection.dart) |

---

### 5.3 Flutter 全量官方与生态 `【Widget】` 索引（含 `child` / `children` 布局语义）

| Widget / 布局原语 | 频次 | 核心作用与选型理由 | 最详注释源码 |
| :--- | :---: | :--- | :--- |
| `child` / `children` | 99 | Flutter 组合优于继承的核心骨架：单子向下传递 `BoxConstraints`，多子按主/交叉轴排版 | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `SizedBox`（含 `.shrink` / `.expand`） | 82 | 零额外渲染开销的固定留白、精确尺寸约束、零占位裁剪或铺满父容器 | [`projects_column_view.dart`](../fl_app_client/lib/pages/widgets/projects_column_view.dart) |
| `Text` | 64 | 基础文本渲染组件，承接 `Theme.of(context).textTheme` 与 `FlspThemeTokens` 字色 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `Container` | 30 | 组合装饰、内外边距与尺寸的多合一便捷盒（纯装饰场景优选更轻的 `DecoratedBox`） | [`projects_column_view.dart`](../fl_app_client/lib/pages/widgets/projects_column_view.dart) |
| `Row` | 28 | 水平主轴多子弹性排列，配合 `Expanded`/`Flexible`/`Spacer` 防止窄屏溢出 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `Column` | 25 | 垂直主轴多子排列，内嵌滚动列表时必须由 `Expanded` 赋予有界高度 | [`skills_column_view.dart`](../fl_app_client/lib/pages/widgets/skills_column_view.dart) |
| `MouseRegion` | 17 | 桌面/Web 指针悬停监听、光标形态切换与内滚区域滚轮锁定拦截 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `GestureDetector` | 17 | 非 Material 涟漪风格的自定义点击、拖拽手势识别（`HitTestBehavior.opaque` 扩大热区） | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `Expanded` | 16 | 强制占满 `Row`/`Column` 剩余主轴空间并下发紧约束（防文本与 `ListView` 溢出） | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `Icon` | 14 | 矢量图标字体渲染（Flutter Web 构建自动执行图标 Tree-Shaking） | [`scoped_project_detail_view.dart`](../fl_app_client/lib/pages/widgets/scoped_project_detail_view.dart) |
| `AnimatedContainer` | 9 | 隐式动画主力：自动对背景色、边框、圆角、阴影、内边距平滑插值，零控制器样板 | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `Padding` | 8 | 仅增加内边距的极轻量单子盒（无需背景装饰时比 `Container` 更省树节点） | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `Align` | 8 | 将子组件对齐至父容器指定方位（聊天气泡左右分边、大屏居中限宽） | [`twin_chat_column_view.dart`](../fl_app_client/lib/pages/widgets/twin_chat_column_view.dart) |
| `Wrap` | 8 | 流式自动换行布局，专治技术标签胶囊与筛选 Chip 在窄栏水平溢出 | [`skills_column_view.dart`](../fl_app_client/lib/pages/widgets/skills_column_view.dart) |
| `ConstrainedBox` | 5 | 对子组件施加最小/最大宽高硬约束（如顶栏最大宽、聊天气泡最大占比） | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `BlocBuilder` | 5 | `flutter_bloc` 状态驱动 UI 局部重建组件（仅在状态变化时重绘子树） | [`projects_column_view.dart`](../fl_app_client/lib/pages/widgets/projects_column_view.dart) |
| `RepaintBoundary` | 4 | 强制独立 GPU 光栅缓存层，隔离 60fps 3D 画布或毛玻璃重绘不波及周边文字 | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `IgnorePointer` | 4 | 让透明退场覆盖层穿透鼠标与滚轮事件，避免“隐形墙”阻挡下方 3D 交互 | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `Transform.translate` | 4 | 在合成层做 GPU 零重排位移动画（驱动视差漂移与 72% 专栏滑入滑出） | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `Positioned` | 4 | 在 `Stack` 内按四边绝对定位悬浮顶栏、右侧栏与阶段引导浮层 | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `TextFormField` | 4 | 接入 `Form` 校验体系的输入框（内置 `validator` 错误态与主题聚焦边框） | [`visitor_column_view.dart`](../fl_app_client/lib/pages/widgets/visitor_column_view.dart) |
| `Scaffold` | 3 | 页面顶级视觉框架，承载深黑底色与 `ScaffoldMessenger` 全局 SnackBar 宿主 | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `Spacer` | 3 | 基于 `Expanded(child: SizedBox.shrink())` 的弹性留白，把首尾元素撑开至两端 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `LayoutBuilder` | 3 | 获取父级真实可用宽度做容器级响应式布局（优于全局 `MediaQuery`） | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `Stack` | 3 | Z 轴多层叠放画布（实现 3D 舞台背景 + 时间线浮层 + 右侧栏 + 悬浮胶囊顶栏 5 层叠置） | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `BlocProvider` | 3 | 向子树注入 Bloc / Cubit 实例并自动在卸载时调用 `close()` 防内存泄漏 | [`main.dart`](../fl_app_client/lib/main.dart) |
| `SnackBar` | 3 | 底部非阻塞轻量反馈条（提示离线演示模式、点赞/留言结果与复制邮箱） | [`visitor_column_view.dart`](../fl_app_client/lib/pages/widgets/visitor_column_view.dart) |
| `ClipRRect` | 2 | 圆角裁剪容器，强制约束 `BackdropFilter` 毛玻璃模糊半径不溢出到全屏 | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `BackdropFilter` | 2 | 对下层像素执行 `ImageFilter.blur` 高斯模糊，打造电影级玻璃拟态质感 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `SingleChildScrollView` | 2 | 轻量单子滚动视口（用于平板顶栏横滑防溢出与项目详情页纵向滚动） | [`scoped_project_detail_view.dart`](../fl_app_client/lib/pages/widgets/scoped_project_detail_view.dart) |
| `Center` | 2 | `Align(alignment: Alignment.center)` 语法糖，快速居中单子元素 | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `Opacity` | 2 | 同步透明度控制（滚轮进度锁步淡入淡出专用，避免 `AnimatedOpacity` 双重阻尼延迟） | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `MediaQuery` / `MediaQuery.sizeOf` | 2 | 精准订阅视口尺寸（`sizeOf` 避免键盘弹出/文字缩放等无关属性引发整树无效重建） | [`flsp_theme.dart`](../fl_pkg_widget/lib/src/theme/flsp_theme.dart) |
| `CustomPaint` | 2 | 直接调用 Skia/Impeller `Canvas` 绘制 7 层 2.5D 角色舞台与序列帧动画 | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `AnimatedSwitcher` | 2 | 依赖 `ValueKey` 在新旧子组件切换时自动执行淡入淡出过渡（切换 4 大专栏与项目预览） | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `KeyedSubtree` | 2 | 为已存在子组件显式附加 `Key`，帮助 `AnimatedSwitcher` 准确识别新旧面板身份 | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `DecoratedBox` | 2 | 专职绘制背景渐变/边框/阴影，比 `Container` 少一层多余布局包装 | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `CircularProgressIndicator` | 2 | 轻量异步提交/AI 思考中的加载旋转指示器 | [`twin_chat_column_view.dart`](../fl_app_client/lib/pages/widgets/twin_chat_column_view.dart) |
| `ListView.separated` | 2 | 懒加载虚拟滚动列表并自动在相邻项间插入固定间距分隔器（留言板、对话流） | [`twin_chat_column_view.dart`](../fl_app_client/lib/pages/widgets/twin_chat_column_view.dart) |
| `NoTransitionPage` | 2 | `go_router` 零转场页封装，将切换动效完全交由壳层 `AnimatedSwitcher` 掌控 | [`app_router.dart`](../fl_app_client/lib/router/app_router.dart) |
| `MaterialApp` / `MaterialApp.router` | 3 | 应用根容器（`.router` 原生接入 `GoRouter`、Web 浏览器历史栈与 `FlspTheme`） | [`main.dart`](../fl_app_client/lib/main.dart) |
| `SafeArea` | 1 | 自动避让移动端刘海屏/灵动岛安全区（顶栏设置 `bottom: false` 仅避顶部） | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `Flexible` | 1 | 允许子组件在剩余空间内弹性收缩而不强制撑满（保障平板顶栏居中且不溢出） | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `Tooltip` | 1 | 鼠标悬停或长按显示无障碍语义提示文本 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `InkWell` | 1 | 提供标准键盘焦点与交互反馈热区 | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `FadeTransition` | 1 | 显式透明度动画过渡，直接绑定 `Animation<double>` 在合成层零 `build` 开销渲染 | [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) |
| `SlideTransition` | 1 | 显式位移动画过渡，直接绑定 `Animation<Offset>` 与 `FadeTransition` 组成入场交错动效 | [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) |
| `AnimatedOpacity` | 1 | 隐式透明度渐变（用于离散焦点状态切换，如时间线里程碑高亮） | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `AnimatedScale` | 1 | 隐式缩放微动效（卡片悬停轻微浮起 `1.015x`） | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `AnimatedSlide` | 1 | 隐式相对位移（编辑列表行悬停右推 18% 营造杂志感交互） | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `Theme` / `Theme.of` | 1 | 通过 `InheritedWidget` 向下广播深色主题与自定义 `FlspThemeTokens` | [`flsp_theme.dart`](../fl_pkg_widget/lib/src/theme/flsp_theme.dart) |
| `Listener` | 1 | 底层指针原始事件监听，捕获 `PointerScrollEvent` 滚轮增量（`GestureDetector` 无法捕滚轮） | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `AnimatedBuilder` | 1 | 订阅 `Animation`/`Listenable` 精准驱动单棵动画子树局部重绘 | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `MultiBlocProvider` | 1 | 扁平化合并多个顶层 `BlocProvider`，避免嵌套回调地狱 | [`main.dart`](../fl_app_client/lib/main.dart) |
| `BlocListener` | 1 | 仅响应状态变化触发一次性副作用（如弹出离线提示 SnackBar），绝不触发 UI 重建 | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `BlocSelector` | 1 | 精确投影单一布尔字段（如 `isThinking`），状态其余字段变化时完全跳过重绘 | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `BlocConsumer` | 1 | 将 `BlocListener`（成功/错误 SnackBar）与 `BlocBuilder`（表单+列表）合二为一 | [`visitor_column_view.dart`](../fl_app_client/lib/pages/widgets/visitor_column_view.dart) |
| `ListenableBuilder` | 1 | Flutter 3 现代轻量监听组件，订阅 `NarrativeScrollController` 仅重绘受滚轮影响的舞台层 | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `ClipRect` | 1 | 矩形裁切视口，配合 `OverflowBox` 防止专栏在极窄过渡宽度时爆出黄黑溢出条纹 | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `OverflowBox` | 1 | 允许子专栏保持目标设计宽度平稳滑出，再由外层 `ClipRect` 优雅裁切边缘 | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `Form` | 1 | 配合 `GlobalKey<FormState>` 统一编排多个 `TextFormField` 的声明式表单校验 | [`visitor_column_view.dart`](../fl_app_client/lib/pages/widgets/visitor_column_view.dart) |
| `ListView` | 1 | 有限异构子项的纵向滚动列表（技能页组合筛选区、聚合报表卡片与技能矩阵） | [`skills_column_view.dart`](../fl_app_client/lib/pages/widgets/skills_column_view.dart) |
| `ListView.builder` | 1 | 按需惰性构建超长同构列表项（项目作品集目录） | [`projects_column_view.dart`](../fl_app_client/lib/pages/widgets/projects_column_view.dart) |
| `TweenAnimationBuilder` | 1 | 零 `AnimationController` 的一次性声明式插值动画（技能熟练度条加载增长动画） | [`skills_column_view.dart`](../fl_app_client/lib/pages/widgets/skills_column_view.dart) |
| `FractionallySizedBox` | 1 | 按父容器宽度百分比（`widthFactor: 0.0~1.0`）自适应渲染熟练度进度填充条 | [`skills_column_view.dart`](../fl_app_client/lib/pages/widgets/skills_column_view.dart) |
| `TextField` | 1 | 轻量非表单单框输入（AI 数字分身回车即发场景，无需 `Form` 校验框架） | [`twin_chat_column_view.dart`](../fl_app_client/lib/pages/widgets/twin_chat_column_view.dart) |
| `ShellRoute` | 1 | `go_router` 持久化壳层路由：路由跳转 `/projects/:slug` 时左侧 3D 舞台与顶栏零销毁保活 | [`app_router.dart`](../fl_app_client/lib/router/app_router.dart) |

---

### 5.4 本项目公开自定义 `【Widget】` 组件索引（`fl_pkg_widget` & `fl_app_client`）

| 自定义组件 | 所属包 | 职责与核心设计模式 | 源码位置 |
| :--- | :---: | :--- | :--- |
| `GlassCard` | `fl_pkg_widget` | 隐式动画玻璃拟态卡片（`enableBlur` Web 60fps 开关 + 悬停微缩放 + 青光描边） | [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) |
| `EditorialColumn` | `fl_pkg_widget` | 极简杂志感专栏容器（`1px` 竖向分割线 + 章节编号头 + 有界高度内容区） | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `EditorialHairlineRow` | `fl_pkg_widget` | 水平细线交互行（悬停高亮 + `AnimatedSlide` 右推 18% 动效） | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `FlspGlassSurface` | `fl_pkg_widget` | 轻量静态半透明面板（无昂贵模糊滤镜，用于高频滚动表单与消息气泡） | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) |
| `FadeSlideEntrance` | `fl_pkg_widget` | 显式动画交错入场容器（`AnimationController` + `FadeTransition` + `SlideTransition`） | [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) |
| `ResponsiveContainer` | `fl_pkg_widget` | 容器级响应式居中限宽盒（基于 `LayoutBuilder` 而非全屏宽度） | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `ResponsiveGrid` | `fl_pkg_widget` | 容器级自适应多列栅格（`LayoutBuilder` + `Wrap`，嵌套滚动列表零冲突） | [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| `FloatingCapsuleNavbar` | `fl_pkg_widget` | 顶部悬浮毛玻璃胶囊导航栏（1px 渐变描边 + 章节平滑滑行跳转 + AI 分身 CTA） | [`floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `ResumeTimelineOverlay` | `fl_pkg_widget` | Stage 2 居中履历时间线浮层（滚轮同步视差漂移 + 聚光灯激活高亮） | [`resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `ScrollytellingViewport` | `fl_pkg_widget` | 全屏滚轮与鼠标归一化捕获壳（阻尼驱动 4 阶段时间轴与 3D 视差偏移） | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `InteractiveStylizedAvatarStage` | `fl_pkg_widget` | 引擎 A：7 层 `CustomPaint` 2.5D 电影级矢量动态角色舞台（零外部素材依赖） | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `FrameSequenceAvatarStage` | `fl_pkg_widget` | 引擎 B：高质量离线渲染序列帧 `O(1)` 随帧索引正倒放适配器（无损热切换） | [`avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `FlspApp` | `fl_app_client` | 根应用组装入口（`MultiBlocProvider` + `MaterialApp.router` + `FlspTheme`） | [`main.dart`](../fl_app_client/lib/main.dart) |
| `PortfolioShellPage` | `fl_app_client` | 全站 5 层 Z 轴 3D 叙事主壳层（联动 `BlocListener`/`BlocBuilder`/`BlocSelector`） | [`portfolio_shell_page.dart`](../fl_app_client/lib/pages/portfolio_shell_page.dart) |
| `ProjectsColumnView` | `fl_app_client` | 作品集目录栏（消费 `ResumeBloc` + `VisitorCubit` 实时点赞计数 + 悬停预览） | [`projects_column_view.dart`](../fl_app_client/lib/pages/widgets/projects_column_view.dart) |
| `ScopedProjectDetailView` | `fl_app_client` | 右侧 72% 局域路由项目详情页（`/projects/:slug` 深度解析 + 架构亮点 + 乐观点赞） | [`scoped_project_detail_view.dart`](../fl_app_client/lib/pages/widgets/scoped_project_detail_view.dart) |
| `SkillsColumnView` | `fl_app_client` | 技能雷达与聚合看板栏（消费 MyBatis `/analytics` 报表 + 分类筛选 + 熟练度动画条） | [`skills_column_view.dart`](../fl_app_client/lib/pages/widgets/skills_column_view.dart) |
| `VisitorColumnView` | `fl_app_client` | 访客留言与面试邀约栏（`BlocConsumer` + `Form` 声明式校验 + 列表实时回显） | [`visitor_column_view.dart`](../fl_app_client/lib/pages/widgets/visitor_column_view.dart) |
| `TwinChatColumnView` | `fl_app_client` | AI 数字分身对话栏（消费 `TwinChatBloc` + 快捷提问胶囊 + 思考态联动 3D 光环） | [`twin_chat_column_view.dart`](../fl_app_client/lib/pages/widgets/twin_chat_column_view.dart) |

---

## 六、常用开发与验收命令速查

```bash
# 1. 后端 6 个模块全量测试（含 JPA + MyBatis + Security + Resilience4j + Spring Boot 4.2 AOT 编译）
./gradlew test --no-daemon

# 2. 启动本地基础设施（macOS Colima）与 4 个微服务
docker compose up -d
./gradlew :sp_svc_resume:bootRun    # http://localhost:8081/swagger-ui.html
./gradlew :sp_svc_visitor:bootRun   # http://localhost:8082/swagger-ui.html
./gradlew :sp_svc_twin:bootRun      # http://localhost:8083/swagger-ui.html
./gradlew :sp_svc_admin:bootRun     # http://localhost:8084/admin (admin / admin2026)

# 3. 前端 Workspace 依赖、代码生成、零告警静态分析、测试与 Web 生产构建
flutter pub get
(cd da_pkg_common && dart run build_runner build && dart test)
(cd fl_pkg_widget && flutter test)
(cd fl_app_client && dart run build_runner build && flutter test)
dart analyze da_pkg_common fl_pkg_widget fl_app_client
(cd fl_app_client && flutter build web --release)
```
