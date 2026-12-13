// ==============================================================================
// 【文件定位】现代虚拟线程与原生容错路线 AI 数字分身业务域模块构建脚本（sp_svc_twin_vt/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端 AI 数字分身域实现库（静态装入 `sp_app_flsp_mybatis`，不单独产出 Docker 镜像）。
// - 【作用与原理】
//   声明本模块编译与独立测试所需依赖：Spring MVC、参数校验、AspectJ、轻量 OpenAPI 注解、
//   Spring Data Redis（`TwinSessionManager` 直接操作 `StringRedisTemplate`）、Resilience4j `@CircuitBreaker`
//   与 Spring AI 2.0.3 `@Tool`；跨模块读写简历与访客数据一律走同进程 `ResumeModuleApi` / `VisitorModuleApi`。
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
    // --------------------------------------------------------------------------
    // 【分区】一、Spring AI 2.0.3 版本清单（BOM）
    // --------------------------------------------------------------------------
    implementation(platform(libs.spring.ai.bom))

    // --------------------------------------------------------------------------
    // 【分区】二、Web 接口、参数校验、AOP 与轻量 OpenAPI 注解
    // --------------------------------------------------------------------------
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.aspectj)
    implementation(libs.swagger.annotations.jakarta)

    // --------------------------------------------------------------------------
    // 【分区】三、Redis 会话存储依赖（TwinSessionManager 直接使用 StringRedisTemplate）
    // --------------------------------------------------------------------------
    implementation(libs.spring.boot.starter.data.redis)

    // --------------------------------------------------------------------------
    // 【分区】四、Resilience4j 断路器补位 + Spring AI 2.0 对话与 @Tool 接口
    // --------------------------------------------------------------------------
    implementation(libs.resilience4j.spring.boot4)
    implementation(libs.spring.ai.client.chat)

    // --------------------------------------------------------------------------
    // 【分区】五、分层测试辅助依赖（src/test 离线单测 ↔ src/integrationTest 真实 Redis 7 容器）
    // --------------------------------------------------------------------------
    testImplementation(libs.spring.boot.starter.webmvc.test)

    "integrationTestImplementation"(libs.testcontainers.core)
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
}
