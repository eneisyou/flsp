// ==============================================================================
// 【文件定位】纯 Spring Data JPA 版访客互动与统计业务域模块构建脚本（sp_svc_visitor_jpa/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端访客互动域实现库（纯 `java-library` JAR，静态装入
//   `sp_app_flsp_jpa/build.gradle.kts`，本模块绝不单独产出可执行 Boot JAR 或 Docker 镜像）。
// - 【作用与原理】
//   声明本模块编译、离线单元测试（`src/test`）与真实 PostgreSQL 17 容器集成测试（`src/integrationTest`）
//   所需的精简依赖，保持持久层 100% 基于 Spring Data JPA + Hibernate 运行（零 MyBatis 依赖）：
//   1. 通过 JPA `@Entity`、3 个 `JpaRepository` 与 `@Modifying(clearAutomatically = true)` 原子 JPQL
//      操作 `visitor` Schema 下的 3 张表（`visitor.t_visitor_message`、`visitor.t_project_stats`、`visitor.t_visitor_audit_log`）；
//   2. 实现 `ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/api/VisitorModuleApi.java` 契约，
//      供同进程 `sp_svc_admin_vanilla` 与 `sp_svc_twin_r4j` 通过 Java 接口直接调用；
//   3. 暴露 `/api/v1/visitor/**` REST 接口与 `/internal/events/visitor-invite` 双云 CloudEvents HTTP Push 回调端点；
//   4. 刻意不引入完整 Swagger UI 与生产数据库驱动（均由总装入口 `sp_app_flsp_jpa` 统一装配）。
// - 【依赖来源】
//   - 约定插件定义于 `gradle/build-logic/src/main/kotlin/`；
//   - 所有 `libs.*` 依赖坐标与版本号集中定义在 `gradle/libs.versions.toml`；
//   - `ja_lib_common` 与 `sp_lib_config` 已由 `me.eneisyou.sit-test` 插件自动注入，本文件无需重复声明。
// - 【对比学习】
//   与对照组 `sp_svc_visitor_mybatis/build.gradle.kts` 对外暴露完全一致的契约与路由；
//   本模块使用 `spring-boot-starter-data-jpa` 与 `JpaTransactionManager`，并额外引入 `spring-boot-starter-data-jpa-test`。
// - 【规则级别】《工程规范》 本模块严禁引入 `mybatis-spring-boot-starter` 等 MyBatis 依赖。
// ==============================================================================

// 声明本模块应用的 3 张 Gradle 约定插件卡（定义于 gradle/build-logic/src/main/kotlin/）
plugins {
    // 领取 Java 25 工具链、`java-library` 插件、Spring Boot 4 BOM、Lombok、`-parameters` 编译参数与 JUnit 5 基础配置
    // 来源：gradle/build-logic/src/main/kotlin/me.eneisyou.put-tool.gradle.kts
    id("me.eneisyou.put-tool")
    // 领取 Spotless 代码格式检查、SpotBugs 缺陷扫描与 JaCoCo 行覆盖率门禁（最低 50%）
    // 来源：gradle/build-logic/src/main/kotlin/me.eneisyou.put-lint.gradle.kts
    id("me.eneisyou.put-lint")
    // 领取公共底座依赖（ja_lib_common + sp_lib_config）以及独立的 `src/integrationTest` 测试套件配置
    // 来源：gradle/build-logic/src/main/kotlin/me.eneisyou.sit-test.gradle.kts
    id("me.eneisyou.sit-test")
}

// 声明本模块编译期、单元测试期与集成测试期各自需要的依赖项
dependencies {
    // ==========================================================================
    // 【分区】一、Web 接口层、请求参数校验与审计切面依赖（编译与运行期生效）
    // ==========================================================================

    // Spring Boot 4 WebMVC 启动器：提供 @RestController、HTTP 路由映射、Servlet API 与 Jackson 3 序列化
    // 坐标定义见 gradle/libs.versions.toml 的 spring-boot-starter-webmvc；供 VisitorController.java 与 VisitorEventPushController.java 使用
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta Bean Validation 参数校验启动器：使 CreateVisitorMessageRequest 上的 @NotBlank/@Size 在入口自动生效
    // 坐标定义见 gradle/libs.versions.toml 的 spring-boot-starter-validation
    implementation(libs.spring.boot.starter.validation)
    // AspectJ AOP 切面支持启动器：确保 sp_lib_config 中的 AuditAspect 能拦截 VisitorService 上的 @AuditLog 注解
    // 坐标定义见 gradle/libs.versions.toml 的 spring-boot-starter-aspectj
    implementation(libs.spring.boot.starter.aspectj)

    // ==========================================================================
    // 【分区】二、纯 Spring Data JPA 持久层与 Liquibase 数据库迁移依赖
    // ==========================================================================

    // Spring Data JPA + Hibernate 启动器：提供实体映射、JpaRepository 动态代理、JpaTransactionManager 与 JPQL 引擎
    // 坐标定义见 gradle/libs.versions.toml 的 spring-boot-starter-data-jpa
    implementation(libs.spring.boot.starter.data.jpa)
    // Liquibase 数据库版本迁移启动器：启动时按顺序执行 src/main/resources/db/changelog/visitor/ 下的 000/001/002/003 脚本
    // 坐标定义见 gradle/libs.versions.toml 的 spring-boot-starter-liquibase
    implementation(libs.spring.boot.starter.liquibase)

    // ==========================================================================
    // 【分区】三、轻量 OpenAPI 3 注解依赖（完整 Swagger UI 由总装应用统一暴露）
    // ==========================================================================

    // 仅引入纯注解包（@Tag / @Operation），避免向业务库引入完整 Swagger UI 资源；供 VisitorController.java 使用
    implementation(libs.swagger.annotations.jakarta)

    // ==========================================================================
    // 【分区】四、分层测试数据库驱动、切片测试与真容器集成测试依赖
    // ==========================================================================

    // `src/test` 零容器离线测试运行期数据库驱动：H2 内存库（PostgreSQL 兼容模式），配合 src/test/resources/application-test.yaml 使用
    testRuntimeOnly(libs.h2)
    // Spring Boot 4 WebMVC 测试启动器：提供 @AutoConfigureMockMvc 与 MockMvc，供 VisitorControllerTest.java 与集成测试模拟 HTTP 请求
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // Spring Boot 4 Data JPA 测试启动器：提供 @DataJpaTest 与持久层测试自动配置支持
    testImplementation(libs.spring.boot.starter.data.jpa.test)

    // 以下 4 项仅绑定到 `integrationTest` 独立配置（由 me.eneisyou.sit-test 创建），只在运行 `./gradlew integrationTest` 时加载
    // PostgreSQL 17 JDBC 驱动（运行期）：供 VisitorJpaSystemIntegrationTest.java 连接 Testcontainers 真实 PostgreSQL 17 容器
    "integrationTestRuntimeOnly"(libs.postgresql)
    // Spring Boot Testcontainers 集成包：提供 @ServiceConnection 自动注入动态分配的容器连接信息
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    // Testcontainers JUnit 5 扩展包：提供 @Testcontainers 与 @Container 托管容器启停生命周期
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
    // Testcontainers PostgreSQL 模块：提供 PostgreSQLContainer 类以拉起 postgres:17-alpine 真实数据库容器
    "integrationTestImplementation"(libs.testcontainers.postgresql)
}
