// ==============================================================================
// 【文件定位】传统 Resilience4j 路线 AI 数字分身微服务构建脚本（sp_svc_twin_r4j/build.gradle.kts，默认端口 8083）
// ------------------------------------------------------------------------------
// - 所属层级：后端业务微服务构建配置（代表传统稳定生产路线）。
// - 【作用与原理】
//   声明本微服务所需的全部依赖：Spring MVC 与声明式 `@HttpExchange` 客户端、参数校验、AspectJ 切面引擎、
//   OpenAPI 接口文档、Spring Data Redis（`StringRedisTemplate`）、Resilience4j 2.4.0 容错四件套、
//   以及 Spring AI 2.0.3 的 `@Tool` 工具调用接口（Serverless HTTP Push 缓存刷新由 `sp_lib_config` 统一支持）。
// - 【对比学习】
//   本模块（端口 `8083`）与姐妹模块 `sp_svc_twin_vt`（端口 `8183`）对外提供 100% 一致的 HTTP 接口和 JSON 格式：
//   * 本模块关闭虚拟线程，沿用传统 Tomcat 平台线程池，使用 Resilience4j 完整四件套（熔断 + 重试 + 限流 + 信号量舱壁）；
//   * `sp_svc_twin_vt` 开启 Java 25 虚拟线程与 `ScopedValue`，使用 Spring 7 原生 `@Retryable` / `@ConcurrencyLimit` 配合 Resilience4j `@CircuitBreaker`。
// - 【依赖来源】
//   * 本脚本继承根目录 `build.gradle.kts` 统一注入的 Java 25 工具链、Spring Boot 4.2 版本清单、`ja_lib_common` 和 `sp_lib_config`；
//   * 下方 `libs.*` 全部来自根目录 `gradle/libs.versions.toml` 集中版本目录。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 【分区】一、Spring AI 2.0.3 版本清单（BOM）
    // --------------------------------------------------------------------------
    // 【作用与原理】导入 Spring AI 官方 BOM，统一锁定下方 Spring AI 各组件的兼容版本，避免手动写版本号引发冲突。
    implementation(platform(libs.spring.ai.bom))

    // --------------------------------------------------------------------------
    // 【分区】二、Web 接口、入参校验、AOP 切面与接口文档
    // --------------------------------------------------------------------------
    // Spring Boot 4 Web MVC 起步依赖：提供 Tomcat 服务端，以及调用下游微服务的同步 `RestClient` 与 `@HttpExchange` 能力
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta 参数校验起步依赖：让 `TwinChatRequest` 上的 `@NotBlank` 和 `@Size` 在进入控制器时生效
    implementation(libs.spring.boot.starter.validation)
    // AspectJ 切面引擎：为业务类生成动态代理，是 Resilience4j 四个容错注解和 `@AuditLog` 审计注解能够生效的必备前提
    implementation(libs.spring.boot.starter.aspectj)
    // OpenAPI 3 / Swagger UI 文档界面：启动服务后访问 http://localhost:8083/swagger-ui.html 即可在线调试对话接口
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 【分区】三、Redis 会话存储依赖（StringRedisTemplate + Jackson 3 JSON）
    // --------------------------------------------------------------------------
    // 【作用与原理】引入 Spring Data Redis 后，容器会自动创建 `StringRedisTemplate` Bean，
    //   供 `TwinSessionManager` 按规范键 `twin:session:<id>` 写入可读 JSON 并附带 30 分钟过期时间。
    implementation(libs.spring.boot.starter.data.redis)

    // --------------------------------------------------------------------------
    // 【分区】四、Resilience4j 2.4.0 容错四件套（熔断 + 重试 + 限流 + 信号量舱壁）
    // --------------------------------------------------------------------------
    // Spring Boot 4 适配版 Resilience4j 起步依赖：提供 `@CircuitBreaker`、`@Retry`、`@RateLimiter`、`@Bulkhead` 及 Actuator 监控端点
    implementation(libs.resilience4j.spring.boot4)

    // --------------------------------------------------------------------------
    // 【分区】五、Spring AI 2.0 对话客户端与 @Tool 工具声明接口
    // --------------------------------------------------------------------------
    // 引入 `ChatClient` 与 `@Tool` / `@ToolParam` API：环境配好大模型密钥时自动调用大模型，未配密钥时自动使用内置规则引擎
    implementation(libs.spring.ai.client.chat)

    // --------------------------------------------------------------------------
    // 【分区】六、分层测试辅助依赖（src/test 离线单测 ↔ src/integrationTest 真实 Redis 7 容器）
    // --------------------------------------------------------------------------
    // 提供 MockMvc 等 Web 测试工具，配合根目录注入的 `spring-boot-starter-test` 运行单元测试与容错集成测试
    testImplementation(libs.spring.boot.starter.webmvc.test)

    // 【作用与原理】仅在 `src/integrationTest/java` 引入 Testcontainers（GenericContainer），拉起真实 `redis:7-alpine` 容器，
    //   真实验证 `StringRedisTemplate` 会话 JSON 持久化、30 分钟 TTL 与 `/internal/events/resume-updated` HTTP Push 缓存刷新。
    "integrationTestImplementation"(libs.testcontainers.core)
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
}
