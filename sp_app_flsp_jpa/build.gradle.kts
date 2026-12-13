// ==============================================================================
// 【文件定位】JPA 路线模块化单体静态总装入口构建脚本（sp_app_flsp_jpa/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端模块化单体总装层（双可执行入口之一，负责构建镜像 `sp-app-flsp-jpa` 并部署至阿里云 FC 3.0）。
// - 【作用与原理】
//   以 100% 显式、静态的方式锁定 4 个对照路线业务域实现库，与 `sp_app_flsp_mybatis` 形成完整 1:1 生产对照：
//   1. `sp_svc_resume_jpa`（简历域 · 纯 Spring Data JPA / Hibernate 7 + `@Version` 乐观锁）；
//   2. `sp_svc_visitor_jpa`（访客域 · 纯 Spring Data JPA + 原子更新 + `REQUIRES_NEW` 审计）；
//   3. `sp_svc_twin_r4j`（AI 数字分身域 · Resilience4j 2.4.0 完整容错四件套 + Spring AI 2.0）；
//   4. `sp_svc_admin_vanilla`（后台管理域 · 零第三方前端框架，纯原生 CSS + 原生 ES JS `fetch()` + `<dialog>`）。
// - 【依赖来源】
//   * 顶部显式领取全部 4 张子模块功能卡（`put-tool`、`put-lint`、`sit-test`、`sit-build`），自动获得
//     Spring Boot、GraalVM Native、Actuator、Swagger UI 与 `bootBuildImage` 能力；
//   * 共享 `@Order(1)` REST API 安全过滤链由 `sp_lib_config` 中的 `MonolithApiSecurityAutoConfiguration`
//     根据 `application.yaml` 里的 `me.eneisyou.sp-lib-config.monolith-security.enabled: true` 自动装配。
// ==============================================================================

plugins {
    id("me.eneisyou.put-tool")
    id("me.eneisyou.put-lint")
    id("me.eneisyou.sit-test")
    id("me.eneisyou.sit-build")
}

dependencies {
    // ==========================================================================
    // 【分区】一、静态装配 4 个 JPA / Resilience4j / Vanilla 业务域库
    // ==========================================================================
    implementation(project(":sp_svc_resume_jpa"))
    implementation(project(":sp_svc_visitor_jpa"))
    implementation(project(":sp_svc_twin_r4j"))
    implementation(project(":sp_svc_admin_vanilla"))

    // ==========================================================================
    // 【分区】二、Web MVC、Spring Security 7 与云托管 Redis（缓存 + AI 会话 + 分布式 Session）
    // ==========================================================================
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.security)
    implementation(libs.spring.boot.starter.data.redis)
    implementation(libs.spring.session.data.redis)

    // ==========================================================================
    // 【分区】三、数据库 JDBC 驱动（生产用 PostgreSQL 17，零容器离线单测用 H2）
    // ==========================================================================
    runtimeOnly(libs.postgresql)
    testRuntimeOnly(libs.h2)

    // ==========================================================================
    // 【分区】四、分层自动化测试依赖（PUT 零容器单测 ↔ SIT ITb 真容器全栈测试）
    // ==========================================================================
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.security.test)

    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    "integrationTestImplementation"(libs.testcontainers.core)
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
}
