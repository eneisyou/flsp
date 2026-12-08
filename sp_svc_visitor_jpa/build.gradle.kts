// ==============================================================================
// 【文件定位】访客互动与统计微服务的 Gradle 构建脚本（sp_svc_visitor_jpa/build.gradle.kts）
// - 所属层级：后端微服务构建配置层（纯 Spring Data JPA 对照组，默认监听 8082 端口）。
// - 【作用与原理】
//   本脚本只声明 sp_svc_visitor_jpa 模块独有的业务依赖，包括 Web MVC、参数校验、AOP 切面、
//   Spring Data JPA、Liquibase 数据库迁移、OpenAPI 文档以及 H2 测试库。
//   跨云 Serverless 异步事件发布与接收能力由公共库 `sp_lib_config` 通过 CloudEvents 1.0 + Spring 7 `RestClient` 统一提供。
//   本模块刻意不引入 MyBatis，保持持久层完全基于纯 Spring Data JPA 与 Hibernate 运行。
// - 【依赖来源】
//   根目录 build.gradle.kts 会按 `sp_svc_*` 模块命名规则，自动为本模块注入 `ja_lib_common`、
//   `sp_lib_config`、Spring Boot Actuator 以及 GraalVM 原生编译插件，因此这里不需要重复声明。
//   所有 `libs.*` 依赖版本号统一来自根目录 `gradle/libs.versions.toml` 版本目录。
// - 【调用链路】
//   本模块构建产出物供 Flutter 前端 `fl_app_client`（留言墙与项目点赞）、数字分身服务 `sp_svc_twin`
//   （代发面试邀约）以及管理后台 `sp_svc_admin`（审核与删除留言）通过 HTTP 接口调用。
// - 【对比学习】
//   与 8182 端口的 `sp_svc_visitor_mybatis/build.gradle.kts` 相比，两个服务对外提供完全一致的
//   HTTP 接口、业务规则和数据库表结构，核心区别在于本脚本引入 `spring-boot-starter-data-jpa`
//   与 `spring-boot-starter-data-jpa-test`，而 MyBatis 版引入 `mybatis-spring-boot-starter`。
// ==============================================================================

dependencies {
    // ==========================================================================
    // 【分区】一、Web 接口层、请求参数校验与审计切面依赖
    // ==========================================================================
    // 【作用与原理】引入 Spring Boot 4 的 Web MVC 启动器，提供内嵌 Tomcat 容器、HTTP 路由分发与 JSON 序列化能力。
    implementation(libs.spring.boot.starter.webmvc)
    // 【作用与原理】引入 Jakarta 参数校验引擎，让请求体 DTO 上的 `@NotBlank`、`@Size` 以及控制器上的 `@Valid` 真正生效。
    implementation(libs.spring.boot.starter.validation)
    // 【作用与原理】引入 AspectJ 切面支持，用来激活公共库 `sp_lib_config` 里的 `@AuditLog` 审计环绕拦截器。
    // 【规则级别】[框架强制] 如果缺少 AspectJ 依赖，`@AuditLog` 切面将无法创建代理拦截目标方法。
    implementation(libs.spring.boot.starter.aspectj)

    // ==========================================================================
    // 【分区】二、纯 Spring Data JPA 持久层与 Liquibase 数据库迁移
    // ==========================================================================
    // 【作用与原理】引入 Spring Data JPA 与 Hibernate ORM，负责把 PostgreSQL `visitor` 模式下的三张业务表映射为实体对象并管理数据库事务。
    implementation(libs.spring.boot.starter.data.jpa)
    // 【作用与原理】引入 Liquibase 数据库版本迁移引擎，服务启动时按主清单顺序建表、建索引并写入开发环境示例数据。
    // 【规则级别】[工程规范] 所有建表和改表语句统一由 Liquibase 管理，严禁依赖 Hibernate 自动修改生产表结构。
    implementation(libs.spring.boot.starter.liquibase)

    // ==========================================================================
    // 【分区】三、在线接口文档（OpenAPI 3 与 Swagger UI）
    // ==========================================================================
    // 【作用与原理】自动扫描控制器与接口注解生成在线调试文档，本地启动服务后访问 `http://localhost:8082/swagger-ui.html` 即可调试。
    implementation(libs.springdoc.openapi.webmvc)

    // ==========================================================================
    // 【分区】四、数据库 JDBC 驱动（生产用 PostgreSQL，测试用 H2 内存库）
    // ==========================================================================
    // 【作用与原理】仅在运行期加载 PostgreSQL 官方驱动，防止业务代码在编译期意外直接引用 PostgreSQL 私有类。
    runtimeOnly(libs.postgresql)
    // 【作用与原理】仅在测试运行期加载 H2 内存库驱动，配合 `application-test.yaml` 的 PostgreSQL 兼容模式实现无需外部数据库的快速测试。
    testRuntimeOnly(libs.h2)

    // ==========================================================================
    // 【分区】五、分层自动化测试依赖（src/test 零容器单测 ↔ src/integrationTest 真实 PostgreSQL 17 容器）
    // ==========================================================================
    // 【作用与原理】提供 `MockMvc` 等 Web 层测试工具，可以在不占用真实网络端口的情况下端到端验证 HTTP 接口与全局异常处理。
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // 【作用与原理】提供 JPA 持久层测试支持，用于验证数据库事务回滚、原子更新以及仓储层查询结果。
    testImplementation(libs.spring.boot.starter.data.jpa.test)

    // 【作用与原理】仅在 `src/integrationTest/java` 中引入 Testcontainers PostgreSQL 17，用于真实库验证 Liquibase、
    //   原子点赞、`REQUIRES_NEW` 独立审计事务，以及 CloudEvents HTTP Push 接收端点（GCP Pub/Sub & 阿里云 EventBridge）。
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
}
