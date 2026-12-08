// ==============================================================================
// 【文件定位】现代虚拟线程与原生容错路线 AI 数字分身微服务构建脚本（sp_svc_twin_vt/build.gradle.kts，默认端口 8183）
// ------------------------------------------------------------------------------
// - 所属层级：后端业务微服务构建配置（代表 2026 年 Spring Boot 4.2 + Java 25 现代生产路线）。
// - 【作用与原理】
//   声明本微服务所需的全部依赖：Spring MVC（开启虚拟线程的 Tomcat 与同步 `RestClient`）、参数校验、
//   AspectJ 切面引擎、OpenAPI 接口文档、Spring Data Redis（`StringRedisTemplate`）、
//   Resilience4j 2.4.0 断路器补位依赖，以及 Spring AI 2.0.3 的 `ChatClient` 与 `@Tool` 工具调用接口。
// - 【对比学习】
//   本模块（端口 `8183`）与传统路线姐妹模块 `sp_svc_twin_r4j`（端口 `8083`）对外提供 100% 一致的 HTTP 接口和 JSON 格式：
//   * 本模块开启 Java 25 虚拟线程（`spring.threads.virtual.enabled=true`）与 `ScopedValue` 请求链路追踪，
//     采用 Spring Framework 7 零额外依赖的 `@Retryable` 与 `@ConcurrencyLimit(16)`，再配合 Resilience4j `@CircuitBreaker` 补齐熔断；
//   * `sp_svc_twin_r4j` 关闭虚拟线程，沿用传统 Tomcat 平台线程池，由 Resilience4j 完整四件套承担全部容错能力。
// - 【依赖来源】
//   * 本脚本继承根目录 `build.gradle.kts` 统一注入的 Java 25 工具链、Spring Boot 4.2 版本清单、`ja_lib_common` 和 `sp_lib_config`；
//   * 下方所有 `libs.*` 版本号均统一引用自根目录 `gradle/libs.versions.toml` 版本目录。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 【分区】一、Spring AI 2.0.3 版本清单（BOM）
    // --------------------------------------------------------------------------
    // 【作用与原理】导入 Spring AI 官方 BOM，统一锁定下方 Spring AI 各组件的兼容版本，避免手动写版本号引发冲突。
    implementation(platform(libs.spring.ai.bom))

    // --------------------------------------------------------------------------
    // 【分区】二、Web 接口（虚拟线程 Tomcat 与 RestClient）、参数校验、AOP 与接口文档
    // --------------------------------------------------------------------------
    // Spring Boot 4 Web MVC 起步依赖：在 `spring.threads.virtual.enabled=true` 下自动为每个 HTTP 请求分配独立虚拟线程，并提供同步 `RestClient` 与 `@HttpExchange` 能力
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta 参数校验起步依赖：让 `TwinChatRequest` 上的 `@NotBlank` 与 `@Size` 在进入控制器时自动生效，拦截非法请求
    implementation(libs.spring.boot.starter.validation)
    // AspectJ 切面引擎：负责驱动公共库的 `@AuditLog` 审计切面，以及 Resilience4j `@CircuitBreaker` 断路器切面
    implementation(libs.spring.boot.starter.aspectj)
    // OpenAPI 3 / Swagger UI 文档界面：启动服务后访问 http://localhost:8183/swagger-ui.html 即可在线调试数字分身接口
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 【分区】三、Redis 会话存储依赖（StringRedisTemplate + Jackson 3 JSON）
    // --------------------------------------------------------------------------
    // 【作用与原理】引入 Spring Data Redis 后，容器会自动创建 `StringRedisTemplate` Bean，
    //   供 `TwinSessionManager` 配合 Jackson 3 `JsonMapper` 以规范键 `twin:session:<id>` 写入可读 JSON 并附带 30 分钟过期时间。
    implementation(libs.spring.boot.starter.data.redis)

    // --------------------------------------------------------------------------
    // 【分区】四、Resilience4j 2.4.0 断路器补位（与 Spring 7 原生 @Retryable / @ConcurrencyLimit 混搭）
    // --------------------------------------------------------------------------
    // 【避坑提醒】Spring Framework 7 核心库只提供 `@Retryable`（重试）与 `@ConcurrencyLimit`（并发上限），
    //   刻意没有内置分布式断路器状态机；因此官方推荐在需要防级联雪崩的跨服务调用上引入 Resilience4j `@CircuitBreaker` 补齐三态熔断能力。
    implementation(libs.resilience4j.spring.boot4)

    // --------------------------------------------------------------------------
    // 【分区】五、Spring AI 2.0 对话客户端与 @Tool 工具声明接口
    // --------------------------------------------------------------------------
    // 引入厂商无关的 `ChatClient` 与 `@Tool` / `@ToolParam` 接口：环境配好大模型密钥时由大模型结合工具作答，未配密钥时自动切换内置规则引擎
    implementation(libs.spring.ai.client.chat)

    // --------------------------------------------------------------------------
    // 【分区】六、分层测试辅助依赖（src/test 离线单测 ↔ src/integrationTest 真实 Redis 7 容器）
    // --------------------------------------------------------------------------
    // 提供 MockMvc 等 Web 测试工具，配合根目录注入的 `spring-boot-starter-test` 运行纯 Mockito 单元测试与容错/ScopedValue 端到端集成测试
    testImplementation(libs.spring.boot.starter.webmvc.test)

    // 【作用与原理】仅在 `src/integrationTest/java` 引入 Testcontainers（GenericContainer），拉起真实 `redis:7-alpine` 容器，
    //   真实验证虚拟线程模式下的 `StringRedisTemplate` 会话持久化、TTL 以及 CloudEvents HTTP Push 缓存驱逐。
    "integrationTestImplementation"(libs.testcontainers.core)
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
}
