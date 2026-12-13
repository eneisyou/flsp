// ==============================================================================
// 【文件定位】纯 Spring Data JPA 版访客互动与统计业务域模块构建脚本（sp_svc_visitor_jpa/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端访客互动域实现库（静态装入 `sp_app_flsp_jpa`，不单独产出 Docker 镜像）。
// - 【作用与原理】
//   声明本模块编译与独立测试所需的精简依赖，保持持久层完全基于纯 Spring Data JPA 与 Hibernate 运行，
//   与 `sp_svc_visitor_mybatis` 保持 100% 一致的 HTTP 契约、表结构、防刷限流策略与 `VisitorModuleApi` 接口。
// - 【依赖来源】
//   * 顶部显式领取 `me.eneisyou.put-tool`、`me.eneisyou.put-lint` 与 `me.eneisyou.sit-test`；
//   * 由 `sp_app_flsp_jpa/build.gradle.kts` 静态装入 JPA 路线单体镜像（部署至阿里云 FC 3.0）。
// ==============================================================================

plugins {
    id("me.eneisyou.put-tool")
    id("me.eneisyou.put-lint")
    id("me.eneisyou.sit-test")
}

dependencies {
    // ==========================================================================
    // 【分区】一、Web 接口层、请求参数校验与审计切面依赖
    // ==========================================================================
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.aspectj)

    // ==========================================================================
    // 【分区】二、纯 Spring Data JPA 持久层与 Liquibase 数据库迁移
    // ==========================================================================
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.liquibase)

    // ==========================================================================
    // 【分区】三、轻量 OpenAPI 注解（完整 Swagger UI 由总装应用统一暴露）
    // ==========================================================================
    implementation(libs.swagger.annotations.jakarta)

    // ==========================================================================
    // 【分区】四、分层测试数据库驱动与真容器集成测试依赖
    // ==========================================================================
    testRuntimeOnly(libs.h2)
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.boot.starter.data.jpa.test)

    // `src/integrationTest` 真库 ITa 才加载 PostgreSQL 17 驱动与 Testcontainers
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
}
