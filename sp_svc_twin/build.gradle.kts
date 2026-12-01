// ==============================================================================
// 【L1 文件定位】AI 数字分身微服务构建脚本（sp_svc_twin，默认端口 8083）
// ------------------------------------------------------------------------------
// - 职责：面向面试官提供实时简历问答、项目对比与代发面试邀约，并承载四项核心教学对照：
//   1) 线程模型（方案 B）：开启 Java 25 虚拟线程（最适合跨服务 HTTP + LLM 慢 I/O 阻塞场景）；
//   2) 容错韧性（方案 B）：Resilience4j 2.4.0 原生 Boot 4 Starter（@CircuitBreaker 断路器状态机），
//      与 sp_svc_visitor(@ConcurrencyLimit) / sp_svc_admin(@Retryable) 的 Spring 7 原生韧性形成对照；
//   3) Redis 用法（方案 B）：Spring Data Redis @RedisHash 会话实体映射（与 sp_svc_resume Spring Cache 对照）；
//   4) AI 工程化：Spring AI 2.0.3 @Tool / @ToolParam 函数调用工具集 + 可选 ChatClient 无缝升级。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 1. 版本物料清单（BOM）仲裁
    // --------------------------------------------------------------------------
    // 引入 Spring AI 2.0.3 正式版 BOM，集中仲裁旗下全部 Spring AI 模块版本（原生适配 Spring Boot 4 + Jackson 3）
    implementation(platform(libs.spring.ai.bom))

    // --------------------------------------------------------------------------
    // 2. Web MVC、参数校验、AOP 审计、消息队列与 OpenAPI 文档
    // --------------------------------------------------------------------------
    // Spring Boot 4 Web MVC（同时提供 RestClient / @HttpExchange 客户端能力与 Tomcat 虚拟线程服务端）
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta Bean Validation（激活 TwinChatRequest 上的 @NotBlank / @Size 与 @Valid）
    implementation(libs.spring.boot.starter.validation)
    // AspectJ AOP 织入引擎（同时驱动 @AuditLog 审计切面与 Resilience4j @CircuitBreaker 熔断切面）
    implementation(libs.spring.boot.starter.aspectj)
    // RabbitMQ AMQP 客户端（驱动 TwinResumeSyncListener 监听 resume.updated 失效本地知识快照）
    implementation(libs.spring.boot.starter.rabbitmq)
    // OpenAPI 3 / Swagger UI（本地启动后访问 http://localhost:8083/swagger-ui.html）
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 3. Redis 对象实体映射（与 sp_svc_resume 的 Spring Cache 形成对照教学）
    // --------------------------------------------------------------------------
    // Spring Data Redis 启动器（驱动 TwinSessionRedisEntity 的 @RedisHash + @TimeToLive 与 CrudRepository）
    implementation(libs.spring.boot.starter.data.redis)

    // --------------------------------------------------------------------------
    // 4. 容错断路器（与 sp_svc_visitor/@ConcurrencyLimit、sp_svc_admin/@Retryable 对照教学）
    // --------------------------------------------------------------------------
    // Resilience4j 2.4.0 Spring Boot 4 原生 Starter（驱动 TwinKnowledgeService 上的 @CircuitBreaker 三态状态机）
    implementation(libs.resilience4j.spring.boot4)

    // --------------------------------------------------------------------------
    // 5. AI 工程化核心契约（厂商无关，有 Key 自动走 LLM，无 Key 自动降级规则引擎）
    // --------------------------------------------------------------------------
    // Spring AI 2.0 ChatClient 与 @Tool / @ToolParam 函数调用核心依赖（按需叠加 Gemini/OpenAI Starter 即可无缝接入）
    implementation(libs.spring.ai.client.chat)

    // --------------------------------------------------------------------------
    // 6. 测试切片依赖
    // --------------------------------------------------------------------------
    // Web MVC 测试基础设施（配合 TwinChatServiceTest 纯单测与 TwinResilienceIntegrationTest 集成测试）
    testImplementation(libs.spring.boot.starter.webmvc.test)
}
