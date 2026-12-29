// ==============================================================================
// 【文件定位】纯 Spring Data JPA 版简历业务域模块构建脚本（sp_svc_resume_jpa/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端简历业务域实现库（纯 `java-library` JAR，静态装入
//   `sp_app_flsp_jpa/build.gradle.kts`，本模块绝不单独产出可执行 Boot JAR 或 Docker 镜像）。
// - 【作用与原理】
//   声明本模块编译、离线单元测试（`src/test`，含 `@DataJpaTest` 切片）与真实 PostgreSQL 17 容器集成测试
//   （`src/integrationTest`）所需的精简依赖：
//   1. 刻意不引入任何 MyBatis 依赖，4 张简历表（`resume.t_profile`、`resume.t_experience`、
//      `resume.t_skill`、`resume.t_project`）全部由 JPA `@Entity` 实体和 4 个 `JpaRepository` 接口操作；
//   2. 使用 Hibernate `@Version` 自动乐观锁、JPQL `@Query` 可选多条件筛选以及闭式接口投影 `GROUP BY` 聚合统计；
//   3. 业务核心类 `sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java`
//      实现 `ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/api/ResumeModuleApi.java` 契约，
//      供同进程 `sp_svc_admin_vanilla` 和 `sp_svc_twin_r4j` 通过 Java 接口直接调用；
//   4. 仅依赖 Spring Cache 抽象与轻量 OpenAPI 注解包，具体 Redis 客户端、PostgreSQL 生产驱动和 Swagger UI
//      均由总装入口 `sp_app_flsp_jpa` 统一提供。
// - 【依赖来源】
//   - 约定插件定义在 `gradle/build-logic/src/main/kotlin/`；
//   - 所有 `libs.*` 依赖坐标与版本号统一定义在 `gradle/libs.versions.toml`；
//   - `ja_lib_common` 和 `sp_lib_config` 已由 `me.eneisyou.sit-test` 插件自动注入，本文件无需重复声明。
// - 【对比学习】
//   与 `sp_svc_resume_mybatis/build.gradle.kts` 对外暴露完全一致的 `ResumeModuleApi` 与 `/api/v1/resume/**` 契约；
//   本模块额外多引入 `spring-boot-starter-data-jpa-test` 支撑轻量 `@DataJpaTest` 持久层切片测试。
// - 【规则级别】《工程规范》 本模块严禁引入 `mybatis-spring-boot-starter` 等 MyBatis 依赖，保持纯 JPA 对照线纯净。
// ==============================================================================

// 声明本模块应用的 3 张 Gradle 约定插件卡（定义于 gradle/build-logic/src/main/kotlin/）
plugins {
    // 领取 Java 25 工具链、`java-library` 插件、Spring Boot 4 BOM、Lombok、`-parameters` 编译参数与 JUnit 5 基础配置
    // 来源：gradle/build-logic/src/main/kotlin/me.eneisyou.put-tool.gradle.kts
    id("me.eneisyou.put-tool")
    // 领取 Spotless 代码格式检查、SpotBugs 静态缺陷扫描与 JaCoCo 行覆盖率门禁（最低 50%）
    // 来源：gradle/build-logic/src/main/kotlin/me.eneisyou.put-lint.gradle.kts
    id("me.eneisyou.put-lint")
    // 领取公共底座依赖（ja_lib_common + sp_lib_config）以及独立的 `src/integrationTest` 测试套件配置
    // 来源：gradle/build-logic/src/main/kotlin/me.eneisyou.sit-test.gradle.kts
    id("me.eneisyou.sit-test")
}

// 声明本模块编译期、测试期和集成测试期各自需要的依赖项
dependencies {
    // ==========================================================================
    // 【分区】一、Web 接口、入参校验与切面审计依赖（编译与运行期均生效）
    // ==========================================================================

    // Spring Boot 4 WebMVC 启动器：提供 @RestController、@GetMapping/@PostMapping/@PutMapping/@DeleteMapping 与 Jackson JSON 序列化
    // 坐标定义见 gradle/libs.versions.toml 的 spring-boot-starter-webmvc；主要供 ResumeController.java 使用
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta Bean Validation 参数校验启动器：使 @Valid、@NotBlank、@Size、@Email、@Pattern、@Min、@Max 在进入 Controller 前自动生效
    // 坐标定义见 gradle/libs.versions.toml 的 spring-boot-starter-validation；供 dto/ 下 3 个请求 record 与 ResumeController.java 使用
    implementation(libs.spring.boot.starter.validation)
    // AspectJ AOP 切面支持启动器：保证 sp_lib_config 中 AuditAspect 能拦截 ResumeJpaService 上的 @AuditLog 注解
    // 坐标定义见 gradle/libs.versions.toml 的 spring-boot-starter-aspectj
    implementation(libs.spring.boot.starter.aspectj)

    // ==========================================================================
    // 【分区】二、纯 Spring Data JPA 持久层与 Liquibase 数据库版本迁移依赖
    // ==========================================================================

    // Spring Data JPA + Hibernate 启动器：提供 @Entity/@Table/@Id/@Version 映射、JpaRepository 动态代理与 JPQL 解析引擎
    // 坐标定义见 gradle/libs.versions.toml 的 spring-boot-starter-data-jpa；供 entity/ 与 repository/ 使用
    implementation(libs.spring.boot.starter.data.jpa)
    // Liquibase 数据库版本迁移启动器：启动时按顺序执行 src/main/resources/db/changelog/resume/ 下的建表、种子数据与加列脚本
    // 坐标定义见 gradle/libs.versions.toml 的 spring-boot-starter-liquibase
    implementation(libs.spring.boot.starter.liquibase)

    // ==========================================================================
    // 【分区】三、声明式缓存抽象与轻量 OpenAPI 注解依赖
    // ==========================================================================

    // 仅引入 Spring Cache 抽象（@EnableCaching / @Cacheable / @CacheEvict），不直接耦合 Redis 客户端
    // 生产底层 Redis 连接由总装应用 sp_app_flsp_jpa/build.gradle.kts 提供；供 ResumeCacheConfig.java 与 ResumeCacheManager.java 使用
    implementation(libs.spring.boot.starter.cache)
    // 仅引入 Swagger OpenAPI 3 纯注解包（@Tag / @Operation），完整 Swagger UI 由总装应用（me.eneisyou.sit-build）统一挂载
    implementation(libs.swagger.annotations.jakarta)

    // ==========================================================================
    // 【分区】四、分层测试数据库驱动、切片测试与真容器集成测试依赖
    // ==========================================================================

    // `src/test` 零容器离线测试运行期数据库驱动：H2 内存库（PostgreSQL 语法兼容模式），配合 application-test.yaml 使用
    testRuntimeOnly(libs.h2)
    // Spring Boot 4 WebMVC 测试启动器：提供 @AutoConfigureMockMvc 与 MockMvc，供 ResumeJpaControllerTest.java 模拟 HTTP 请求
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // Spring Boot 4 Data JPA 切片测试启动器：提供 @DataJpaTest 注解，供 ResumeJpaRepositorySliceTest.java 独立验证 Repository 与 @Version
    testImplementation(libs.spring.boot.starter.data.jpa.test)

    // 以下 4 项仅绑定到 `integrationTest` 独立配置（由 me.eneisyou.sit-test 创建），只在运行 `./gradlew integrationTest` 时加载
    // PostgreSQL 17 JDBC 驱动（运行期）：供 ResumeJpaSystemIntegrationTest.java 连接 Testcontainers 拉起的真实 PostgreSQL 17 容器
    // 生产运行期的 PostgreSQL 驱动由 sp_app_flsp_jpa/build.gradle.kts 统一声明
    "integrationTestRuntimeOnly"(libs.postgresql)
    // Spring Boot Testcontainers 集成包：提供 @ServiceConnection，自动将动态分配的容器 JDBC 连接注入数据源
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    // Testcontainers JUnit 5 扩展包：提供 @Testcontainers 与 @Container 管理测试容器启停生命周期
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
    // Testcontainers PostgreSQL 模块：提供 PostgreSQLContainer 类以启动 postgres:17-alpine 真实数据库容器
    "integrationTestImplementation"(libs.testcontainers.postgresql)
}
