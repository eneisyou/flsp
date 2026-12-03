// ==============================================================================
// 【L1 文件定位】访客互动与统计微服务构建脚本（纯 Spring Data JPA 对照组，默认端口 8082）
// ------------------------------------------------------------------------------
// - 职责：本模块是原 sp_svc_visitor 拆分后的「纯 Spring Data JPA 对照组」，与端口 8182 的
//   sp_svc_visitor_mybatis 对外暴露 100% 一致的 REST 接口、业务规则和数据库表结构，只把
//   持久层实现控制为纯 JPA/Hibernate，方便读者横向对比两种持久层技术栈的真实差异。
// - 核心教学主题：
//   1) 纯 Spring Data JPA + Hibernate ORM 实体映射、原子 UPDATE 注解与 Lombok 实体防踩坑；
//   2) Java 25 虚拟线程 + 正式转正的 ScopedValue 全链路追踪码传递（取代易泄漏的 ThreadLocal）；
//   3) Spring Framework 7 原生零外部依赖的 @EnableResilientMethods + @ConcurrencyLimit(20)；
//   4) Spring @Transactional 全景实战：只读查询优化、全异常回滚、独立 REQUIRES_NEW 审计子事务
//      以及 AFTER_COMMIT + 虚拟线程异步事件解耦；
//   5) RabbitMQ 主题交换机 + 死信交换机（DLX）与死信队列（DLQ）+ 无服务场景条件开关。
// - 上下游引用：
//   * 根 build.gradle.kts 按 sp_svc_* 命名约定自动注入 ja_lib_common、sp_lib_config、
//     Actuator 健康检查和 GraalVM Native 插件，所以本文件无需重复声明这些公共依赖；
//   * 供前端 fl_app_client（访客留言与点赞）、sp_svc_twin（代发邀约）和 sp_svc_admin（后台审核）调用。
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
    // 2. 纯 Spring Data JPA 数据持久化与 Liquibase 数据库版本演进（刻意不引入 MyBatis）
    // --------------------------------------------------------------------------
    // 引入 Spring Data JPA 与 Hibernate ORM，负责把 visitor 模式下的三张业务表映射为实体对象并管理事务。
    implementation(libs.spring.boot.starter.data.jpa)
    // 引入 Liquibase 数据库迁移引擎，启动时按主清单顺序建表、建索引并导入开发环境种子数据，所有建表语句只归它管。
    implementation(libs.spring.boot.starter.liquibase)

    // --------------------------------------------------------------------------
    // 3. 异步消息队列（RabbitMQ AMQP 0-9-1 协议）
    // --------------------------------------------------------------------------
    // 引入经典 RabbitMQ 启动器（Spring Boot 4 已把经典协议拆分为 -rabbitmq），平时靠 MQ_ENABLED=false 优雅静默。
    implementation(libs.spring.boot.starter.rabbitmq)

    // --------------------------------------------------------------------------
    // 4. 在线接口文档（OpenAPI 3 与 Swagger UI）
    // --------------------------------------------------------------------------
    // 自动扫描控制器与注解生成在线接口调试页，本地启动后打开 http://localhost:8082/swagger-ui.html 即可联调。
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 5. 数据库 JDBC 驱动（生产走 PostgreSQL，测试走 H2 内存库，互不干扰）
    // --------------------------------------------------------------------------
    // 仅在运行期加载 PostgreSQL 官方驱动，避免业务 Java 代码在编译期意外写死数据库厂商私有类。
    runtimeOnly(libs.postgresql)
    // 仅在测试运行期加载 H2 内存库驱动，配合 application-test.yaml 的 PostgreSQL 兼容模式实现零外部依赖快速单测。
    testRuntimeOnly(libs.h2)

    // --------------------------------------------------------------------------
    // 6. 自动化测试依赖（Spring Boot 4 按功能切片拆分的测试启动器）
    // --------------------------------------------------------------------------
    // 提供 MockMvc 等 Web 层测试基础设施，用来在不占真实端口的情况下端到端验证接口契约与全局异常处理。
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // 提供 JPA 持久层测试支持，方便验证事务回滚、原子更新与仓储层查询行为。
    testImplementation(libs.spring.boot.starter.data.jpa.test)
}
