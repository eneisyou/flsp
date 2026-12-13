// ==============================================================================
// 【文件定位】MyBatis 路线模块化单体静态总装入口构建脚本（sp_app_flsp_mybatis/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端模块化单体总装层（双可执行入口之一，负责构建镜像 `sp-app-flsp-mybatis` 并部署至 GCP Cloud Run）。
// - 【作用与原理】
//   彻底抛弃早期的 `gradle.properties` 动态条件拼装，以 100% 显式、静态的方式锁定 4 个主线业务域实现库：
//   1. `sp_svc_resume_mybatis`（简历域 · 纯 MyBatis 4.0.1 显式 SQL + CAS 乐观锁）；
//   2. `sp_svc_visitor_mybatis`（访客域 · 纯 MyBatis 4.0.1 原子 SQL + REQUIRES_NEW 审计）；
//   3. `sp_svc_twin_vt`（AI 数字分身域 · Java 25 虚拟线程 + ScopedValue + Spring 7 原生容错）；
//   4. `sp_svc_admin_vendor`（后台管理域 · Thymeleaf + Tailwind v4 + HTMX + Alpine.js）。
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
    // 【分区】一、静态装配 4 个 MyBatis / VT / Vendor 业务域库
    // ==========================================================================
    implementation(project(":sp_svc_resume_mybatis"))
    implementation(project(":sp_svc_visitor_mybatis"))
    implementation(project(":sp_svc_twin_vt"))
    implementation(project(":sp_svc_admin_vendor"))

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
