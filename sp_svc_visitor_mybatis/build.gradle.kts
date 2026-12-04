// ==============================================================================
// 【文件定位】访客互动与统计微服务构建脚本（sp_svc_visitor_mybatis/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：访客互动领域微服务（纯 MyBatis 4.0.1 对照版本，默认端口 8182）-> Gradle 构建配置层。
// - 【作用与原理】
//   声明本微服务编译、运行与测试所需的全部外部依赖，刻意彻底移除 Spring Data JPA 与 Hibernate，
//   仅通过 MyBatis 4.0.1 搭配 Spring JDBC 事务管理器（DataSourceTransactionManager）完成数据读写与事务控制。
// - 【对比学习】
//   本模块与端口 8082 的 sp_svc_visitor_jpa 保持完全一致的 HTTP 路径、请求校验规则、JSON 字段格式、
//   三张数据库表结构以及防刷限流策略，唯一变量就是持久层由 JPA/Hibernate 切换为纯 MyBatis 4.0.1。
// - 【依赖来源】
//   1. 根目录 build.gradle.kts 会按 sp_svc_* 命名约定自动为本模块引入 ja_lib_common、sp_lib_config、
//      Spring Boot Actuator 健康检查以及 GraalVM 原生编译插件；
//   2. 本文件引用的 libs.* 版本目录均集中定义在根目录 gradle/libs.versions.toml；
//   3. 对外可供前端 fl_app_client、数字分身 sp_svc_twin 与管理后台 sp_svc_admin 在 8082 与 8182 之间直接互换联调。
// ==============================================================================

dependencies {
    // ==========================================================================
    // 【分区】一、Web 接口层、请求参数校验与切面审计日志依赖
    // ==========================================================================

    // 【作用与原理】引入 Spring Boot 4 模块化 Web MVC 启动器，提供内嵌 Tomcat 容器、请求分发器与 JSON 序列化能力。
    implementation(libs.spring.boot.starter.webmvc)
    // 【作用与原理】引入 Jakarta 参数校验引擎，使请求 DTO 上的 @NotBlank、@Size 以及控制器参数上的 @Valid 生效。
    implementation(libs.spring.boot.starter.validation)
    // 【作用与原理】引入 AspectJ 切面支持，使公共库 sp_lib_config 中的 @AuditLog 审计日志拦截切面能够正常拦截业务方法。
    implementation(libs.spring.boot.starter.aspectj)

    // ==========================================================================
    // 【分区】二、纯 MyBatis 4.0.1 持久层与 Liquibase 数据库迁移（不含任何 JPA/Hibernate）
    // ==========================================================================

    // 【作用与原理】引入 MyBatis 4.0.1 官方 Spring Boot 4 启动器，自动装配 SqlSessionFactory、@Mapper 代理扫描，
    //   并连带提供 Spring JDBC 与 DataSourceTransactionManager 事务管理器。
    implementation(libs.mybatis.spring.boot.starter)
    // 【作用与原理】引入 Liquibase 数据库版本迁移引擎，启动时按与 JPA 版本完全一致的 logicalFilePath 建表与写入开发演示数据。
    implementation(libs.spring.boot.starter.liquibase)

    // ==========================================================================
    // 【分区】三、异步消息队列（RabbitMQ AMQP 0-9-1 协议）
    // ==========================================================================

    // 【作用与原理】引入 Spring Boot 4 的 RabbitMQ 启动器（已从旧版 amqp 拆分为 rabbitmq），提供 RabbitTemplate 与监听容器；
    //   默认通过 MQ_ENABLED=false 静默关闭，避免无 RabbitMQ 服务时启动失败。
    implementation(libs.spring.boot.starter.rabbitmq)

    // ==========================================================================
    // 【分区】四、在线接口文档（OpenAPI 3 与 Swagger UI）
    // ==========================================================================

    // 【作用与原理】自动扫描控制器生成在线接口文档，本地启动后访问 http://localhost:8182/swagger-ui.html
    //   即可与 8082 端口的 JPA 版本逐项对照调试。
    implementation(libs.springdoc.openapi.webmvc)

    // ==========================================================================
    // 【分区】五、数据库 JDBC 驱动（生产用 PostgreSQL，测试用 H2 内存库）
    // ==========================================================================

    // 【规则级别】[工程规范] 仅在运行期加载 PostgreSQL 驱动，防止业务代码在编译期误依赖厂商私有类。
    runtimeOnly(libs.postgresql)
    // 【作用与原理】仅在测试运行期加载 H2 内存库驱动，配合 application-test.yaml 的 PostgreSQL 兼容模式实现离线快速测试。
    testRuntimeOnly(libs.h2)

    // ==========================================================================
    // 【分区】六、自动化测试依赖（纯 Web MVC 测试切片，绝不引入 JPA 测试启动器）
    // ==========================================================================

    // 【作用与原理】引入 Spring Boot 4 模块化 Web MVC 测试启动器，提供 MockMvc 与 @AutoConfigureMockMvc，
    //   支持在不占用真实网络端口的情况下端到端验证全部 REST 接口与全局异常处理。
    testImplementation(libs.spring.boot.starter.webmvc.test)
}
