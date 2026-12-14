// ==============================================================================
// 【文件定位】Resilience4j 容错四件套路线 AI 数字分身业务域构建脚本（sp_svc_twin_r4j/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端业务域实现库（属于 8 个 sp_svc_* 业务域库之一，使用 java-library 插件，绝不单独打包 Docker 镜像）。
// - 【作用与原理】
//   本模块是 AI 数字分身域两条对照技术路线中的“经典 Resilience4j 完整容错四件套路线”（对照模块为 sp_svc_twin_vt）：
//   1. 启用 3 个本地约定插件，自动继承 JDK 25、Lombok、Spotless、SpotBugs、JaCoCo、项目公共底座（:ja_lib_common、:sp_lib_config）以及独立的 integrationTest 套件；
//   2. 显式声明本模块独有的运行期与测试期依赖：Spring AI 2.0 BOM 与 ChatClient/@Tool 核心库、Spring MVC、参数校验、AspectJ、
//      OpenAPI 纯注解包、Spring Data Redis（供 TwinSessionManager 操作 StringRedisTemplate）、
//      Resilience4j 2.4.0（用于完整容错四件套：@CircuitBreaker、@Retry、@RateLimiter、@Bulkhead）
//      以及 Testcontainers（供 integrationTest 拉起真实 Redis 7 容器）；
//   3. 本模块不直接引入任何数据库驱动、JPA 或 MyBatis，跨模块读取简历与提交访客面试邀约全部通过 :ja_lib_common 中的 Java 接口在同进程内直接调用。
// - 【多对多关联文件】
//   * 注册入口：settings.gradle.kts（include("sp_svc_twin_r4j")）
//   * 版本坐标来源：gradle/libs.versions.toml（spring-ai-bom、spring-ai-client-chat、resilience4j-spring-boot4 等）
//   * 约定的 3 个插件定义：
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.put-tool.gradle.kts
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.put-lint.gradle.kts
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.sit-test.gradle.kts（自动注入 :ja_lib_common、:sp_lib_config 与 spring-boot-starter-test）
//   * 静态总装使用方：sp_app_flsp_jpa/build.gradle.kts（通过 implementation(project(":sp_svc_twin_r4j")) 装入 JPA 路线单体镜像）
//   * 流水线调度方：.github/workflows/put.yaml（单测与编译检查）、.github/workflows/sit.yaml（ITa 真 Redis 容器集成测试）
// ==============================================================================

// 作用：声明本业务域库启用的 Gradle 插件。
// 效果：按 PUT / SIT 分层领取对应的本地约定插件；故意不启用 me.eneisyou.sit-build（避免本库产出独立 bootJar 或 Docker 镜像）。
// 等效写法说明：plugins { id("...") } 是 Gradle 9 推荐的声明式语法，与旧写法 apply(plugin = "...") 效果等效，但支持类型安全 DSL 与配置缓存。
plugins {
    // 启用 Java 25 编译工具链、java-library、Spring Boot 4.2 BOM、Lombok 注解处理、-parameters 与 JUnit 5（定义见 gradle/build-logic/.../me.eneisyou.put-tool.gradle.kts）
    id("me.eneisyou.put-tool")
    // 启用 Spotless 格式检查、SpotBugs 静态缺陷扫描与 JaCoCo 行覆盖率底线检查（>= 50%）（定义见 gradle/build-logic/.../me.eneisyou.put-lint.gradle.kts）
    id("me.eneisyou.put-lint")
    // 注入 :ja_lib_common、:sp_lib_config、spring-boot-starter-test，并注册独立 src/integrationTest 套件（定义见 gradle/build-logic/.../me.eneisyou.sit-test.gradle.kts）
    id("me.eneisyou.sit-test")
}

// 作用：声明本模块专属的第三方依赖清单（所有坐标均由 gradle/libs.versions.toml 统一管理版本号，严禁在此硬编码版本）。
dependencies {
    // --------------------------------------------------------------------------
    // 【分区】一、Spring AI 2.0.3 版本清单（BOM）
    // --------------------------------------------------------------------------
    // 作用：通过 platform(...) 导入 Spring AI 2.0.3 官方版本仲裁清单（坐标见 gradle/libs.versions.toml [libraries].spring-ai-bom）。
    // 效果：只提供版本号对齐规则，不把无关大模型 Starter 打入类路径，供下方 libs.spring.ai.client.chat 自动继承版本 2.0.3。
    // 为什么选 implementation 而不是 api：Spring AI 类型（ChatClient、@Tool）仅在本模块内部使用，不需要对外暴露给依赖本模块的调用方。
    implementation(platform(libs.spring.ai.bom))

    // --------------------------------------------------------------------------
    // 【分区】二、Web 接口、入参校验、AOP 切面与轻量 OpenAPI 注解
    // --------------------------------------------------------------------------
    // 作用：引入 Spring MVC 核心包（含 @RestController、Jackson 3 JsonMapper 等），供 controller/TwinController.java 与 manager/TwinSessionManager.java 使用。
    implementation(libs.spring.boot.starter.webmvc)
    // 作用：引入 Hibernate Validator 参数校验运行时，驱动 controller/TwinController.java 入参 @Valid 与 dto/TwinChatRequest.java 上的 @NotBlank / @Size 生效。
    implementation(libs.spring.boot.starter.validation)
    // 作用：引入 AspectJ AOP 切面引擎，使 sp_lib_config/.../aspect/AuditAspect.java 的 @AuditLog 切面以及 Resilience4j 四件套切面得以生效。
    implementation(libs.spring.boot.starter.aspectj)
    // 作用：仅引入 OpenAPI 3 纯注解包（@Tag、@Operation，零网页资源依赖），供 controller/TwinController.java 标注接口文档；
    //   完整的 Swagger UI 页面仅由总装入口 sp_app_flsp_jpa 通过 me.eneisyou.sit-build 统一装配，避免业务库重复携带静态页面。
    implementation(libs.swagger.annotations.jakarta)

    // --------------------------------------------------------------------------
    // 【分区】三、Redis 会话存储依赖
    // --------------------------------------------------------------------------
    // 作用：引入 Spring Data Redis 客户端（含 StringRedisTemplate 与 Lettuce 连接池），
    //   供 manager/TwinSessionManager.java 将 TwinSessionSnapshot 序列化为 UTF-8 JSON 写入键 twin:session:<sessionId> 并设置 30 分钟 TTL。
    implementation(libs.spring.boot.starter.data.redis)

    // --------------------------------------------------------------------------
    // 【分区】四、Resilience4j 2.4.0 容错四件套与 Spring AI 2.0 工具调用核心库
    // --------------------------------------------------------------------------
    // 作用：引入 Resilience4j 2.4.0 Spring Boot 4 适配包，为本模块提供完整容错四件套：
    //   1. service/TwinKnowledgeService.java 上的 @CircuitBreaker 与 @Retry；
    //   2. service/TwinChatService.java 上的 @RateLimiter 与 @Bulkhead(SEMAPHORE)。
    implementation(libs.resilience4j.spring.boot4)
    // 作用：引入 Spring AI 2.0 对话客户端抽象与工具注解包（版本号由上方 spring-ai-bom 托管），
    //   提供 ChatClient.Builder（供 service/TwinChatService.java 可选注入）及 @Tool / @ToolParam（供 ai/TwinResumeAiTools.java 声明函数调用工具）。
    implementation(libs.spring.ai.client.chat)

    // --------------------------------------------------------------------------
    // 【分区】五、分层测试辅助依赖（src/test 零容器离线测试 <-> src/integrationTest 真实 Redis 7 容器）
    // --------------------------------------------------------------------------
    // 作用：引入 Spring Boot 4 拆分的 Web MVC 测试支持包（供 Web 层测试扩展使用，保持与 sp_svc_twin_vt 依赖对称）。
    testImplementation(libs.spring.boot.starter.webmvc.test)

    // 作用：仅向 integrationTest 套件引入 Testcontainers 核心库（GenericContainer 与 DockerImageName），
    //   供 src/integrationTest/.../TwinR4jRedisIntegrationTest.java 拉起真实 redis:7-alpine 容器；不污染 src/test 类路径。
    "integrationTestImplementation"(libs.testcontainers.core)
    // 作用：仅向 integrationTest 套件引入 Testcontainers 的 JUnit 5 扩展（提供 @Testcontainers 与 @Container 自动管理容器启停生命周期）。
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
}
