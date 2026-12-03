// ==============================================================================
// 【L1 文件定位】纯 MyBatis 4.0.1 版简历微服务构建脚本（sp_svc_resume_mybatis，默认监听端口 8181）
// ------------------------------------------------------------------------------
// - 职责：本服务是全站个人简历与作品集内容中枢的「纯 MyBatis 4.0.1 实现版本」，与同级的
//   sp_svc_resume_jpa（默认端口 8081）构成 100% 控制变量的双持久化教学对照实验：
//   1) 本模块彻底移除了 spring-boot-starter-data-jpa 与 spring-boot-starter-data-jpa-test，
//      4 张业务表（t_profile / t_experience / t_project / t_skill）全部交由纯 MyBatis 4.0.1
//      的 POJO 实体与 4 个 @Mapper 接口手写显式 SQL 接管；
//   2) 在 ProjectMapper 中手写带版本号条件的 CAS SQL（WHERE id = #{id} AND version = #{version}）
//      实现显式乐观锁，当影响行数为 0 时在 Service 层抛出 409 乐观锁冲突异常，与 JPA 的 @Version
//      自动乐观锁形成一对一硬核对照；
//   3) 保留完全相同的 Spring Cache 声明式缓存（ResumeCacheConfig + ResumeCacheManager）、
//      RabbitMQ 事件广播（ResumeEventPublisher）、平台线程池以及 100% 一致的 REST 接口契约；
//   4) 配备完整自动化测试套件：MyBatis 业务集成测试 + MockMvc 接口测试 + Testcontainers 真库测试。
// - 上下游引用：
//   * 根目录 build.gradle.kts 已按 sp_svc_ 前缀自动为其注入 ja_lib_common、sp_lib_config、
//     Actuator 健康探针、Spring Boot 打包插件与 GraalVM 原生镜像插件；
//   * 对外暴露的 /api/v1/resume/* 契约与 sp_svc_resume_jpa 100% 相同，下游无感切换。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 【L2 Web 接口、参数校验与切面审计依赖】
    // --------------------------------------------------------------------------
    // 引入 Spring Boot 4 模块化 WebMVC 启动器，提供内嵌 Tomcat 容器与 REST 路由分发能力
    implementation(libs.spring.boot.starter.webmvc)
    // 引入参数校验启动器，让 Controller 上的 @Valid 能够触发 Hibernate Validator 拦截非法输入
    implementation(libs.spring.boot.starter.validation)
    // 引入 AspectJ 切面启动器，激活 sp_lib_config 自动装配的 @AuditLog 耗时统计与操作日志拦截
    implementation(libs.spring.boot.starter.aspectj)

    // --------------------------------------------------------------------------
    // 【L2 纯 MyBatis 4.0.1 持久层引擎（本模块严禁引入任何 JPA / Hibernate 依赖）】
    // --------------------------------------------------------------------------
    // 引入 MyBatis Spring Boot 4 官方启动器（自动包含 HikariCP 数据源与 JDBC 事务管理器），
    // 全权负责 4 张简历表的显式 SQL 增删改查、主键回填、<script> 动态条件与 GROUP BY 统计报表
    implementation(libs.mybatis.spring.boot.starter)

    // --------------------------------------------------------------------------
    // 【L2 数据库版本迁移、声明式缓存、消息队列与在线接口文档】
    // --------------------------------------------------------------------------
    // 引入 Liquibase 迁移启动器，并与 sp_svc_resume_jpa 使用完全一致的脚本和 logicalFilePath，
    // 确保两个服务连接同一个 PostgreSQL resume Schema 时数据库校验和 100% 幂等零冲突
    implementation(libs.spring.boot.starter.liquibase)

    // 引入声明式缓存与 Redis 驱动，供 ResumeCacheManager 的 @Cacheable/@CacheEvict 统一缓存简历聚合包
    implementation(libs.spring.boot.starter.cache)
    implementation(libs.spring.boot.starter.data.redis)

    // 引入 RabbitMQ 客户端启动器，供 ResumeEventPublisher 在数据变更后向消息队列广播刷新通知
    implementation(libs.spring.boot.starter.rabbitmq)

    // 引入 OpenAPI 3 与 Swagger UI，启动后访问 http://localhost:8181/swagger-ui.html 即可在线调试
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 【L2 数据库 JDBC 驱动（仅在运行期加载，不在编译期产生硬耦合）】
    // --------------------------------------------------------------------------
    // 生产与本地 Docker Compose 环境运行期加载 PostgreSQL 17 官方 JDBC 驱动
    runtimeOnly(libs.postgresql)
    // 自动化测试运行期加载 H2 内存数据库驱动（启用 PostgreSQL 语法兼容模式）
    testRuntimeOnly(libs.h2)

    // --------------------------------------------------------------------------
    // 【L2 自动化测试依赖（Web MockMvc + Testcontainers 真实 PostgreSQL 17）】
    // --------------------------------------------------------------------------
    // 提供 Spring Boot 4 独立拆分的 MockMvc 自动配置注解（AutoConfigureMockMvc）
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // 提供 @ServiceConnection 自动向数据源注入 Testcontainers 动态连接参数
    testImplementation(libs.spring.boot.testcontainers)
    // 提供 JUnit 5 的 @Testcontainers 与 @Container 生命周期管理扩展
    testImplementation(libs.testcontainers.junit.jupiter)
    // 提供真实 PostgreSQL 17 容器封装，用于验证原生 SQL 与 GROUP BY 报表在真实数据库上的表现
    testImplementation(libs.testcontainers.postgresql)
}
