// ==============================================================================
// 【L1 文件定位】现代虚拟线程与原生韧性路线数字分身微服务构建脚本（sp_svc_twin_vt，默认端口 8183）
// ------------------------------------------------------------------------------
// - 模块定位：本模块代表 2026 年 Spring Boot 4.2 + Java 25 官方主推的现代云原生生产架构，
//   与传统存量路线姐妹模块 sp_svc_twin_r4j（默认端口 8083）对外保持 100% 相同的 REST 接口契约，
//   专供团队直观对比“虚拟线程 + ScopedValue + Spring 7 原生韧性混搭熔断”的新一代工程范式。
// - 本模块承载的四项核心生产技术栈：
//   1) Java 25 虚拟线程与 ScopedValue 链路上下文：开启 spring.threads.virtual.enabled=true，
//      并以正式转正的 ScopedValue 替代老式 ThreadLocal，在百万级轻量虚拟线程下零内存泄漏地透传 traceId；
//   2) Spring Boot 4 官方推荐的混合韧性策略：用 Spring Framework 7 零额外依赖的原生 @Retryable 与
//      @ConcurrencyLimit(16) 承担重试与虚拟线程并发闸门，同时按官方指南由 Resilience4j 2.4.0
//      的 @CircuitBreaker 精准补齐分布式断路器三态熔断能力，绝不为了差异化而牺牲生产熔断；
//   3) 生产主流 Redis 会话管理：统一采用 StringRedisTemplate 配合 Spring Boot 4.2 默认 Jackson 3
//      （JsonMapper），将不可变会话记录以人类可读 JSON 写入规范键 twin:session:<id> 并刷新 30 分钟 TTL；
//   4) AI 工程化能力：保留完整的 Spring AI 2.0.3 @Tool / @ToolParam 函数调用工具集与可选 ChatClient。
// - 上下游引用：
//   * 继承根 build.gradle.kts 的 Java 25 工具链、Spring Boot 4.2 BOM、ja_lib_common 与 sp_lib_config；
//   * 所有第三方版本均引用自 gradle/libs.versions.toml，确保全仓构建一致性。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 1. 版本物料清单（BOM）仲裁：集中锁定 Spring AI 2.0.3 与 Spring Boot 4.2 兼容矩阵
    // --------------------------------------------------------------------------
    implementation(platform(libs.spring.ai.bom))

    // --------------------------------------------------------------------------
    // 2. Web MVC（虚拟线程 Tomcat + RestClient）、参数校验、AOP、消息队列与 OpenAPI 文档
    // --------------------------------------------------------------------------
    // Spring Boot 4 模块化 Web MVC 启动器，在 spring.threads.virtual.enabled=true 下自动为每个 HTTP 请求派生独立虚拟线程
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta Bean Validation 启动器，激活 TwinChatRequest 上的 @NotBlank 与 @Size 校验拦截非法报文
    implementation(libs.spring.boot.starter.validation)
    // AspectJ AOP 切面引擎，负责驱动 @AuditLog 业务审计切面以及 Resilience4j @CircuitBreaker 断路器切面
    implementation(libs.spring.boot.starter.aspectj)
    // RabbitMQ 客户端启动器，开启 MQ 开关后驱动 TwinResumeSyncListener 监听 resume.updated 广播失效本地快照
    implementation(libs.spring.boot.starter.rabbitmq)
    // OpenAPI 3 / Swagger UI 文档界面，启动后可访问 http://localhost:8183/swagger-ui.html 查看交互式文档
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 3. Redis 客户端基础设施（生产主流路线：StringRedisTemplate + Jackson 3 JSON）
    // --------------------------------------------------------------------------
    // 提供自动装配的 StringRedisTemplate，供 TwinSessionManager 以规范键与显式 Duration TTL 读写 JSON 会话快照
    implementation(libs.spring.boot.starter.data.redis)

    // --------------------------------------------------------------------------
    // 4. Resilience4j 2.4.0 断路器补位（配合 Spring 7 原生 @Retryable 与 @ConcurrencyLimit 混搭）
    // --------------------------------------------------------------------------
    // Spring 7 官方原生韧性目前聚焦重试与并发限流，本依赖专门负责补齐分布式微服务必备的 @CircuitBreaker 三态状态机熔断能力
    implementation(libs.resilience4j.spring.boot4)

    // --------------------------------------------------------------------------
    // 5. Spring AI 2.0 厂商无关对话与工具调用契约
    // --------------------------------------------------------------------------
    // 提供 ChatClient 与 @Tool / @ToolParam 核心契约，有大模型密钥时走智能编排，无密钥时自动走内置确定性引擎
    implementation(libs.spring.ai.client.chat)

    // --------------------------------------------------------------------------
    // 6. 自动化测试依赖（支撑纯 Mockito 单元测试与端到端 MockMvc + 韧性集成测试）
    // --------------------------------------------------------------------------
    // 引入 Web MVC 测试支持（MockMvc 等），便于验证 Controller 入口把追踪编号挂进 ScopedValue 后，能顺畅传到 Service 与 Manager
    testImplementation(libs.spring.boot.starter.webmvc.test)
}
