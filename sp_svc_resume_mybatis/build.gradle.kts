// ==============================================================================
// 【文件定位】纯 MyBatis 4.0.1 版简历业务域模块构建脚本（sp_svc_resume_mybatis/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端简历业务域实现库（静态装入 `sp_app_flsp_mybatis`，不单独产出 Docker 镜像）。
// - 【作用与原理】
//   声明本业务模块编译与独立自动化测试所需的精简依赖，刻意不含任何 JPA / Hibernate 或多余的 Redis 客户端依赖：
//   4 张简历表（`resume.t_profile` / `t_experience` / `t_project` / `t_skill`）全部由纯 MyBatis 4.0.1 的实体类与 4 个
//   `@Mapper` 接口通过显式 SQL 完成读写与统计，并实现公共契约 `ResumeModuleApi` 供同进程模块直调，
//   同时配套 Spring Cache 声明式缓存抽象（生产底层 Redis 客户端由 `sp_app_flsp_mybatis` 提供）与进程内刷新事件。
// - 【依赖来源】
//   * 顶部显式领取 `me.eneisyou.put-tool`（Java 25 + `-parameters` + Lombok + JUnit）、
//     `me.eneisyou.put-lint`（Spotless/SpotBugs/JaCoCo）与 `me.eneisyou.sit-test`（`ja_lib_common`、`sp_lib_config` 与 `integrationTest` 套件）；
//   * 所有 `libs.*` 版本号统一定义在根目录 `gradle/libs.versions.toml`。
// - 【对比学习】
//   本模块（装入 `sp_app_flsp_mybatis` → GCP Cloud Run）与对照组 `sp_svc_resume_jpa`（装入 `sp_app_flsp_jpa` → 阿里云 FC 3.0）
//   实现 100% 相同的 `ResumeModuleApi` 与 `/api/v1/resume/*` 契约，唯一变量是持久层采用 MyBatis 4.0.1 显式 SQL 与手写
//   `WHERE version = #{version}` CAS 乐观锁。
// - 【规则级别】《工程规范》 本模块禁止引入任何 `spring-boot-starter-data-jpa` 或 Hibernate 依赖，确保双持久层对照纯粹。
// ==============================================================================

plugins {
    id("me.eneisyou.put-tool")
    id("me.eneisyou.put-lint")
    id("me.eneisyou.sit-test")
}

dependencies {
    // ==========================================================================
    // 【分区】一、Web 接口、参数校验与切面日志依赖
    // ==========================================================================
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.aspectj)

    // ==========================================================================
    // 【分区】二、纯 MyBatis 4.0.1 持久层与 Liquibase 迁移
    // ==========================================================================
    implementation(libs.mybatis.spring.boot.starter)
    implementation(libs.spring.boot.starter.liquibase)

    // ==========================================================================
    // 【分区】三、声明式缓存抽象与轻量 OpenAPI 注解
    // ==========================================================================
    // 仅依赖 Spring Cache 抽象（`@Cacheable` / `@CacheEvict`）；具体 Redis 实现由总装应用 `sp_app_flsp_mybatis` 注入
    implementation(libs.spring.boot.starter.cache)
    // 仅依赖轻量 `@Tag` / `@Operation` 纯注解包；完整 Swagger UI 由总装应用（`me.eneisyou.sit-build`）统一暴露
    implementation(libs.swagger.annotations.jakarta)

    // ==========================================================================
    // 【分区】四、分层测试数据库驱动与真容器集成测试依赖
    // ==========================================================================
    // `src/test` 零容器离线单测使用 H2 内存库（PostgreSQL 兼容模式）
    testRuntimeOnly(libs.h2)
    testImplementation(libs.spring.boot.starter.webmvc.test)

    // `src/integrationTest` 真库 ITa 才加载 PostgreSQL 17 驱动与 Testcontainers（生产驱动由 `sp_app_flsp_mybatis` 统一声明）
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
}
