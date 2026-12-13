// ==============================================================================
// 【文件定位】纯 MyBatis 4.0.1 版访客互动与统计业务域模块构建脚本（sp_svc_visitor_mybatis/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端访客互动域实现库（静态装入 `sp_app_flsp_mybatis`，不单独产出 Docker 镜像）。
// - 【作用与原理】
//   声明本模块编译与独立测试所需的精简依赖，彻底隔离 JPA / Hibernate：
//   仅通过 MyBatis 4.0.1 + Spring JDBC 事务管理器（DataSourceTransactionManager）完成 `visitor.*` 三张表的读写、
//   原子点赞、`REQUIRES_NEW` 独立审计日志与 CloudEvents HTTP Push 回调接收，并实现公共契约 `VisitorModuleApi`。
// - 【依赖来源】
//   * 顶部显式领取 `me.eneisyou.put-tool`、`me.eneisyou.put-lint` 与 `me.eneisyou.sit-test`；
//   * 由 `sp_app_flsp_mybatis/build.gradle.kts` 静态装入 MyBatis 路线单体镜像（部署至 GCP Cloud Run）。
// ==============================================================================

plugins {
    id("me.eneisyou.put-tool")
    id("me.eneisyou.put-lint")
    id("me.eneisyou.sit-test")
}

dependencies {
    // ==========================================================================
    // 【分区】一、Web 接口层、请求参数校验与切面审计日志依赖
    // ==========================================================================
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.aspectj)

    // ==========================================================================
    // 【分区】二、纯 MyBatis 4.0.1 持久层与 Liquibase 数据库迁移
    // ==========================================================================
    implementation(libs.mybatis.spring.boot.starter)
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

    // `src/integrationTest` 真库 ITa 才加载 PostgreSQL 17 驱动与 Testcontainers
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
}
