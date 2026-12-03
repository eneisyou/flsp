// ==============================================================================
// 【L1 文件定位】传统 Resilience4j 路线数字分身微服务构建脚本（sp_svc_twin_r4j，默认端口 8083）
// ------------------------------------------------------------------------------
// - 模块定位：本模块代表日本与全球大量存量企业级 Java 项目的主流维护架构路线，与新世代虚拟线程
//   姐妹模块 sp_svc_twin_vt（默认端口 8183）对外暴露 100% 完全一致的 REST 契约，方便一线工程师
//   逐行对比两种真实可投产方案的架构取舍。
// - 本模块承载的四项核心生产技术栈：
//   1) 经典平台线程模型：显式保持 spring.threads.virtual.enabled=false，沿用成熟的 Tomcat
//      平台线程池，兼容仍未完成虚拟线程改造的老旧第三方驱动与监控探针；
//   2) Resilience4j 2.4.0 完整容错四件套：引入 resilience4j-spring-boot4 与 spring-boot-starter-aspectj，
//      完整落地 @CircuitBreaker（断路器熔断）、@Retry（瞬态重试）、@RateLimiter（接口限流）
//      与 @Bulkhead（信号量舱壁隔离）；
//   3) 生产主流 Redis 方案：弃用容易产生隐藏索引键的 @RedisHash，改用 StringRedisTemplate 配合
//      Spring Boot 4.2 默认装配的 Jackson 3（JsonMapper）显式读写规范 JSON 键与独立 TTL；
//   4) AI 工程化能力：集成 Spring AI 2.0.3 @Tool / @ToolParam 函数调用工具集，并支持可选 ChatClient。
// - 上下游引用：
//   * 继承根目录 build.gradle.kts 注入的 Java 25 工具链、Spring Boot 4.2 BOM、ja_lib_common 与 sp_lib_config；
//   * 所有版本号均从 gradle/libs.versions.toml 统一读取，彻底杜绝多模块依赖版本漂移。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 1. 版本物料清单（BOM）仲裁：统一托管 Spring AI 2.0.3 旗下所有依赖的兼容版本
    // --------------------------------------------------------------------------
    implementation(platform(libs.spring.ai.bom))

    // --------------------------------------------------------------------------
    // 2. Web MVC、参数校验、AspectJ AOP 切面引擎、消息队列与 OpenAPI 接口文档
    // --------------------------------------------------------------------------
    // Spring Boot 4 模块化 Web MVC 启动器，既提供经典 Tomcat 服务端，也内置现代同步 RestClient 与 @HttpExchange 客户端能力
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta Bean Validation 校验启动器，用于激活 TwinChatRequest 入参上的 @NotBlank 与 @Size 规则校验
    implementation(libs.spring.boot.starter.validation)
    // AspectJ AOP 切面代理引擎，负责在方法执行前后自动包上一层保护逻辑，这是 Resilience4j 注解（@CircuitBreaker/@Retry/@RateLimiter/@Bulkhead）与 @AuditLog 生效的必备底座
    implementation(libs.spring.boot.starter.aspectj)
    // RabbitMQ 经典协议启动器，用于在开启 MQ 开关时驱动 TwinResumeSyncListener 监听简历更新事件并清理陈旧快照
    implementation(libs.spring.boot.starter.rabbitmq)
    // OpenAPI 3 / Swagger UI 文档组件，服务启动后可直接访问 http://localhost:8083/swagger-ui.html 在线调试接口
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 3. Redis 客户端基础设施（生产主流路线：StringRedisTemplate + Jackson 3 JSON）
    // --------------------------------------------------------------------------
    // 引入 Spring Data Redis 启动器后，容器会自动装配 StringRedisTemplate，供 TwinSessionManager 按规范键 twin:session:<id> 读写 JSON
    implementation(libs.spring.boot.starter.data.redis)

    // --------------------------------------------------------------------------
    // 4. Resilience4j 2.4.0 完整容错四件套（断路器 + 重试 + 限流器 + 信号量舱壁）
    // --------------------------------------------------------------------------
    // Spring Boot 4 原生适配版 Resilience4j Starter，一次性提供熔断、重试、限流、舱壁四大容错组件及 Actuator 健康指标集成
    implementation(libs.resilience4j.spring.boot4)

    // --------------------------------------------------------------------------
    // 5. Spring AI 2.0 厂商无关对话与工具调用契约
    // --------------------------------------------------------------------------
    // 引入 ChatClient 与 @Tool / @ToolParam 核心 API，部署环境接入真实模型厂商时自动走大模型，未配密钥时无缝回落内置规则引擎
    implementation(libs.spring.ai.client.chat)

    // --------------------------------------------------------------------------
    // 6. 自动化测试依赖（支撑纯 Mockito 单元测试与完整 Spring 容器容错集成测试）
    // --------------------------------------------------------------------------
    // 提供 MockMvc 等 Web 层测试工具，配合根目录注入的 spring-boot-starter-test 与 JUnit 5 运行全套测试
    testImplementation(libs.spring.boot.starter.webmvc.test)
}
