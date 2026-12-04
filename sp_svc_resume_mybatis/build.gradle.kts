// ==============================================================================
// 【文件定位】纯 MyBatis 4.0.1 版简历微服务构建脚本（sp_svc_resume_mybatis/build.gradle.kts）
//
// - 所属层级：简历业务微服务（纯 MyBatis 实现，默认监听 8181 端口） -> Gradle 子模块构建配置层。
// - 【作用与原理】
//   声明本微服务编译、运行与自动化测试所需的全部第三方依赖，不包含任何 JPA 或 Hibernate 组件。
//   4 张业务表（t_profile / t_experience / t_project / t_skill）全部由纯 MyBatis 4.0.1 的实体类与 4 个
//   `@Mapper` 接口通过手写 SQL 完成读写操作，同时保留 Spring Cache 声明式缓存、RabbitMQ 事件通知和 OpenAPI 文档。
// - 【依赖来源】
//   根目录 `build.gradle.kts` 会自动给所有 `sp_svc_` 前缀模块加上 `ja_lib_common`、`sp_lib_config`、
//   Actuator 健康检查、Spring Boot 打包插件、GraalVM 原生构建插件以及 `-parameters` 编译参数（让 MyBatis 在
//   不写 `@Param` 时也能按源码形参名读取参数值）；版本目录 `libs.*` 定义在 `gradle/libs.versions.toml`。
// - 【对比学习】
//   本模块与同级的 `sp_svc_resume_jpa`（默认端口 8081）对外提供完全一致的 `/api/v1/resume/*` 接口格式，
//   唯一的核心区别在于本模块把 `spring-boot-starter-data-jpa` 替换成了 `mybatis-spring-boot-starter`，
//   便于直接对照 JPA ORM 自动生成 SQL 与 MyBatis 手写 SQL（含手写 `WHERE version = #{version}` 乐观锁）的差异。
// - 【规则级别】[工程规范] 本模块禁止引入任何 `spring-boot-starter-data-jpa` 或 Hibernate 依赖，确保双方案对照纯粹。
// ==============================================================================

dependencies {
    // ==========================================================================
    // 【分区】一、Web 接口、参数校验与切面日志依赖
    // ==========================================================================
    // 引入 Spring Boot 4 Web MVC 启动器，提供内嵌 Tomcat 容器与 REST 路由分发能力
    implementation(libs.spring.boot.starter.webmvc)
    // 引入参数校验启动器，让 Controller 上的 `@Valid` 可以触发字段规则检查并拦截非法入参
    implementation(libs.spring.boot.starter.validation)
    // 引入 AspectJ 切面启动器，激活 `sp_lib_config` 自动注册的 `@AuditLog` 耗时统计与操作日志拦截
    implementation(libs.spring.boot.starter.aspectj)

    // ==========================================================================
    // 【分区】二、纯 MyBatis 4.0.1 持久层依赖
    // ==========================================================================
    // 引入 MyBatis Spring Boot 4 官方启动器（自动带入 HikariCP 连接池与 JDBC 事务管理器），
    // 自动把 `@Mapper` 接口生成 JDK 动态代理并注册进 Spring 容器，负责 4 张简历表的显式 SQL 读写与聚合统计
    implementation(libs.mybatis.spring.boot.starter)

    // ==========================================================================
    // 【分区】三、数据库迁移、声明式缓存、消息队列与在线接口文档
    // ==========================================================================
    // 引入 Liquibase 迁移启动器，并与 `sp_svc_resume_jpa` 共用相同结构和相同 `logicalFilePath` 的脚本，
    // 确保两个服务同时连接同一个 PostgreSQL `resume` Schema 时校验和完全一致，不会发生启动冲突
    implementation(libs.spring.boot.starter.liquibase)

    // 引入声明式缓存与 Redis 客户端，供 `ResumeCacheManager` 上的 `@Cacheable` / `@CacheEvict` 缓存完整简历数据
    implementation(libs.spring.boot.starter.cache)
    implementation(libs.spring.boot.starter.data.redis)

    // 引入 RabbitMQ 客户端启动器，供 `ResumeEventPublisher` 在简历数据更新后向消息队列发送刷新通知
    implementation(libs.spring.boot.starter.rabbitmq)

    // 引入 OpenAPI 3 与 Swagger UI，本地启动后打开 `http://localhost:8181/swagger-ui.html` 即可在线调试接口
    implementation(libs.springdoc.openapi.webmvc)

    // ==========================================================================
    // 【分区】四、数据库 JDBC 驱动（仅运行期加载）
    // ==========================================================================
    // 生产和本地 Docker Compose 运行期加载 PostgreSQL 17 官方 JDBC 驱动
    runtimeOnly(libs.postgresql)
    // 自动化单元测试和切片测试运行期加载 H2 内存数据库驱动（启用 PostgreSQL 语法兼容模式）
    testRuntimeOnly(libs.h2)

    // ==========================================================================
    // 【分区】五、自动化测试依赖（MockMvc 与 Testcontainers 真实数据库）
    // ==========================================================================
    // 提供 Spring Boot 4 独立拆分的 MockMvc 测试自动配置注解（`@AutoConfigureMockMvc`）
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // 提供 `@ServiceConnection`，自动把 Testcontainers 容器的连接地址注入 Spring 数据源
    testImplementation(libs.spring.boot.testcontainers)
    // 提供 JUnit 5 的 `@Testcontainers` 与 `@Container` 容器生命周期管理扩展
    testImplementation(libs.testcontainers.junit.jupiter)
    // 提供真实 PostgreSQL 17 容器封装，用于验证原生 SQL 与 `GROUP BY` 统计报表在真实数据库中的执行结果
    testImplementation(libs.testcontainers.postgresql)
}
