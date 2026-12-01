// ==============================================================================
// 【L1 文件定位】简历与作品集核心微服务构建脚本（sp_svc_resume，默认端口 8081）
// ------------------------------------------------------------------------------
// - 职责：本服务是全站内容中枢，并在持久化层承载核心教学对照：
//   1) Spring Data JPA 独立完成 Profile / Experience / Project 全套 CRUD + @Version 乐观锁；
//   2) MyBatis 4.0.1 独立完成 Skill 技能树全套 CRUD（动态 SQL + 主键回填）与分类聚合统计；
//   3) 独立 ResumeCacheManager 演示声明式 Spring Cache（Redis / Simple 切换）；
//   4) Liquibase YAML 负责 Schema 版本化建表、增量演进（003 乐观锁列）与 dev 种子数据；
//   5) 完整四层测试金字塔：单元测试 + MockMvc + @DataJpaTest + Testcontainers 真实 PostgreSQL。
// - 上下游引用：
//   * 根 build.gradle.kts 已自动为其注入 ja_lib_common、sp_lib_config、actuator 与 GraalVM 插件；
//   * 被前端 fl_app_client（经 FlspApiClient）、sp_svc_twin（@HttpExchange）和 sp_svc_admin 调用。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 【L2 Web 接口、参数校验与 AOP 审计依赖】
    // --------------------------------------------------------------------------
    // Web MVC + 参数校验 + AspectJ 切面（激活 sp_lib_config 的 @AuditLog 拦截与 GlobalExceptionHandler）
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.aspectj)

    // --------------------------------------------------------------------------
    // 【L2 对照教学 · 双持久化引擎并存（JPA vs MyBatis 4.0.1）】
    // --------------------------------------------------------------------------
    // 方案 A：Spring Data JPA（负责 t_profile / t_experience / t_project 的 ORM 对象映射与 @Version 乐观锁）
    implementation(libs.spring.boot.starter.data.jpa)
    // 方案 B：MyBatis 4.0.1（独立负责 t_skill 全套增删改查、动态 SQL 与 GROUP BY 报表，共享同一 DataSource 与事务管理器）
    implementation(libs.mybatis.spring.boot.starter)

    // --------------------------------------------------------------------------
    // 【L2 数据库迁移、缓存、消息队列与 API 文档】
    // --------------------------------------------------------------------------
    // 数据库版本化迁移（生产严禁 Hibernate ddl-auto=update，全部交由 Liquibase YAML 管控）
    implementation(libs.spring.boot.starter.liquibase)

    // 声明式缓存（@Cacheable / @CacheEvict，由 ResumeCacheConfig 启用、ResumeCacheManager 统一封装）与 Redis 驱动
    implementation(libs.spring.boot.starter.cache)
    implementation(libs.spring.boot.starter.data.redis)

    // RabbitMQ 发布端（简历更新后经 ResumeEventPublisher 广播 resume.updated 事件通知 sp_svc_twin 刷新知识库）
    implementation(libs.spring.boot.starter.rabbitmq)

    // OpenAPI 3 / Swagger UI（启动后访问 http://localhost:8081/swagger-ui.html 在线调试接口）
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 【L2 JDBC 运行期驱动（runtimeOnly / testRuntimeOnly）】
    // --------------------------------------------------------------------------
    // 【性质】[Gradle 作用域规范] JDBC 驱动仅在运行时通过 SPI 加载，不参与编译期耦合，故用 runtimeOnly
    runtimeOnly(libs.postgresql)
    testRuntimeOnly(libs.h2)

    // --------------------------------------------------------------------------
    // 【L2 测试金字塔专项依赖（Web 切片 + JPA 切片 + Testcontainers 真实 PostgreSQL）】
    // --------------------------------------------------------------------------
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.boot.starter.data.jpa.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.testcontainers.junit.jupiter)
    testImplementation(libs.testcontainers.postgresql)
}
