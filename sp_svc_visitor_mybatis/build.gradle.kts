// ==============================================================================
// 【L1 文件定位】访客互动与统计微服务构建脚本（纯 MyBatis 4.0.1 对照组，默认端口 8182）
// ------------------------------------------------------------------------------
// - 职责：本模块是原 sp_svc_visitor 拆分后的「100% 纯 MyBatis 对照组」，刻意彻底移除
//   Spring Data JPA 与 Hibernate 全部依赖，只使用 MyBatis 4.0.1 + Spring JDBC 事务管理器，
//   并与端口 8082 的 sp_svc_visitor_jpa 保持 100% 一致的 REST 接口契约、表结构与业务能力。
// - 核心教学主题：
//   1) 纯 MyBatis 4.0.1 注解式 SQL 映射、主键自动回填、原子 UPDATE 防高并发丢赞以及纯 POJO 的 Lombok 用法；
//   2) Java 25 虚拟线程 + 正式转正的 ScopedValue 全链路追踪码传递（取代易泄漏的 ThreadLocal）；
//   3) Spring Framework 7 原生零外部依赖的 @EnableResilientMethods + @ConcurrencyLimit(20)；
//   4) Spring @Transactional 全景实战（在无 JPA 的纯 JDBC DataSourceTransactionManager 下同样全套生效）：
//      只读查询优化、全异常回滚、独立 REQUIRES_NEW 审计子事务以及 AFTER_COMMIT + 虚拟线程异步事件解耦；
//   5) RabbitMQ 主题交换机 + 死信交换机（DLX）与死信队列（DLQ）+ 无服务场景条件开关。
// - 上下游引用：
//   * 根 build.gradle.kts 按 sp_svc_* 命名约定自动注入 ja_lib_common、sp_lib_config、
//     Actuator 健康检查和 GraalVM Native 插件；
//   * 供前端 fl_app_client、sp_svc_twin 和 sp_svc_admin 与 8082 的 JPA 版无缝互换联调。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 1. Web 接口层、请求参数校验与横切面审计日志依赖
    // --------------------------------------------------------------------------
    // 引入 Spring Boot 4 模块化 Web MVC 启动器，用来提供内嵌 Tomcat 容器、请求分发器与 JSON 编解码能力。
    implementation(libs.spring.boot.starter.webmvc)
    // 引入 Jakarta 参数校验引擎，用来激活请求 DTO 上的 @NotBlank、@Size 以及控制器形参上的 @Valid。
    implementation(libs.spring.boot.starter.validation)
    // 引入 AspectJ 切面支持，用来激活公共配置库 sp_lib_config 里的 @AuditLog 审计环绕拦截器。
    implementation(libs.spring.boot.starter.aspectj)

    // --------------------------------------------------------------------------
    // 2. 纯 MyBatis 4.0.1 数据持久化与 Liquibase 数据库版本演进（零 JPA / 零 Hibernate 依赖）
    // --------------------------------------------------------------------------
    // 引入 MyBatis 4.0.1 官方 Spring Boot 4 启动器，底层自带 Spring JDBC 与 DataSourceTransactionManager 事务管理器。
    implementation(libs.mybatis.spring.boot.starter)
    // 引入 Liquibase 数据库迁移引擎，启动时按与 JPA 版完全一致的 logicalFilePath 建表与初始化数据，支持双服务共享同一模式。
    implementation(libs.spring.boot.starter.liquibase)

    // --------------------------------------------------------------------------
    // 3. 异步消息队列（RabbitMQ AMQP 0-9-1 协议）
    // --------------------------------------------------------------------------
    // 引入经典 RabbitMQ 启动器（Spring Boot 4 已拆分为 -rabbitmq），默认靠 MQ_ENABLED=false 安全静默关闭。
    implementation(libs.spring.boot.starter.rabbitmq)

    // --------------------------------------------------------------------------
    // 4. 在线接口文档（OpenAPI 3 与 Swagger UI）
    // --------------------------------------------------------------------------
    // 自动扫描控制器生成在线接口文档，本地启动后访问 http://localhost:8182/swagger-ui.html 即可与 8082 逐项对照测试。
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 5. 数据库 JDBC 驱动（生产走 PostgreSQL，测试走 H2 内存库，互不干扰）
    // --------------------------------------------------------------------------
    // 仅在运行期加载 PostgreSQL 官方驱动，防止业务代码在编译期误依赖厂商私有类。
    runtimeOnly(libs.postgresql)
    // 仅在测试运行期加载 H2 内存库驱动，配合 application-test.yaml 的 PostgreSQL 兼容模式实现离线秒级单测。
    testRuntimeOnly(libs.h2)

    // --------------------------------------------------------------------------
    // 6. 自动化测试依赖（纯 Web 测试切片，绝不引入任何 JPA 测试启动器）
    // --------------------------------------------------------------------------
    // 提供 MockMvc 等 Web 层测试基础设施，用来在不占真实端口的情况下端到端验证全部 REST 端点与全局异常处理。
    testImplementation(libs.spring.boot.starter.webmvc.test)
}
