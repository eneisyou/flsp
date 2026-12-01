// ==============================================================================
// 【L1 文件定位】访客互动与统计微服务构建脚本（sp_svc_visitor，默认端口 8082）
// ------------------------------------------------------------------------------
// - 职责：负责公开留言墙、面试邀约写入、项目点赞/浏览统计，并承载以下独立教学主题：
//   1) 线程模型对照（方案 B）：开启 Java 25 虚拟线程 + JDK 25 正式转正 `ScopedValue` 链路传递；
//   2) 容错韧性对照（方案 A）：Spring Framework 7 原生零依赖 `@EnableResilientMethods` + `@ConcurrencyLimit`；
//   3) 事务事件解耦：`@TransactionalEventListener(AFTER_COMMIT)` + `@Async` 杜绝事务回滚幽灵消息；
//   4) RabbitMQ 可靠投递：Topic 交换机 + 死信交换机（DLX）与死信队列（DLQ）+ Serverless 条件开关。
// - 上下游引用：
//   * 根 build.gradle.kts 自动注入 ja_lib_common、sp_lib_config、actuator 与 GraalVM 插件；
//   * 被前端 fl_app_client（Stage 4「03 访客互动」）、sp_svc_twin（代发邀约）和 sp_svc_admin（后台审核）调用。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 1. Web API 与横切面基础设施
    // --------------------------------------------------------------------------
    // Spring Boot 4 模块化 Web MVC 启动器（提供 Tomcat 容器、DispatcherServlet 与 REST JSON 序列化）
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta Bean Validation 引擎（激活 DTO 上的 @NotBlank / @Size 与控制器入参 @Valid）
    implementation(libs.spring.boot.starter.validation)
    // Spring AOP / AspectJ 织入支持（激活公共库 ja_lib_common 的 @AuditLog 审计日志切面）
    implementation(libs.spring.boot.starter.aspectj)

    // --------------------------------------------------------------------------
    // 2. 数据持久化与数据库版本演进（纯 Spring Data JPA，与 sp_svc_resume 的 JPA+MyBatis 双轨对照）
    // --------------------------------------------------------------------------
    // Spring Data JPA + Hibernate ORM（映射 PostgreSQL visitor Schema 中的 t_visitor_message 与 t_project_stats）
    implementation(libs.spring.boot.starter.data.jpa)
    // Liquibase 数据库迁移引擎（启动时按 db.changelog-master.yaml 顺序建表、建索引并写入 dev 种子）
    implementation(libs.spring.boot.starter.liquibase)

    // --------------------------------------------------------------------------
    // 3. 异步消息队列（RabbitMQ AMQP 0-9-1）
    // --------------------------------------------------------------------------
    // 经典 RabbitMQ 客户端（[强制] Spring Boot 4 必须选 -rabbitmq 而非已拆分的 -amqp；由 MQ_ENABLED 开关控制消费端装配）
    implementation(libs.spring.boot.starter.rabbitmq)

    // --------------------------------------------------------------------------
    // 4. 在线接口文档（OpenAPI 3 / Swagger UI）
    // --------------------------------------------------------------------------
    // 自动扫描 @RestController / @Tag / @Operation，本地运行后访问 http://localhost:8082/swagger-ui.html
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 5. 数据库驱动（生产 PostgreSQL / 测试 H2 内存库隔离）
    // --------------------------------------------------------------------------
    // 运行期 JDBC 驱动（runtimeOnly 防止业务代码意外硬编码 PostgreSQL 私有驱动类）
    runtimeOnly(libs.postgresql)
    // 测试期内存数据库（配合 application-test.yaml 的 MODE=PostgreSQL 实现零外部依赖毫秒级单测）
    testRuntimeOnly(libs.h2)

    // --------------------------------------------------------------------------
    // 6. 测试切片依赖（Spring Boot 4 按模块拆分测试启动器）
    // --------------------------------------------------------------------------
    // Web MVC 测试基础设施（提供 MockMvc 等控制器测试支持）
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // JPA 持久层测试基础设施（支持事务回滚与仓储层集成断言）
    testImplementation(libs.spring.boot.starter.data.jpa.test)
}
