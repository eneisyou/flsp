// ==============================================================================
// 【文件定位】纯原生 SSR 管理后台业务域模块构建脚本（sp_svc_admin_vanilla/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端管理后台 SSR 域实现库（静态装入 `sp_app_flsp_jpa`，不单独产出 Docker 镜像）。
// - 【作用与原理】
//   声明本模块编译与独立测试所需的全部 Spring Boot 4 / Thymeleaf / Spring Security 7 依赖：
//   不引入任何第三方前端框架或前端打包工具，基于原生 CSS 自定义属性、原生 ES JS `fetch()` 与 HTML5 `<dialog>` 实现后台交互，
//   通过同进程 `ResumeModuleApi` 与 `VisitorModuleApi` 读写业务数据。
// - 【依赖来源】
//   * 顶部显式领取 `me.eneisyou.put-tool`、`me.eneisyou.put-lint` 与 `me.eneisyou.sit-test`；
//   * 原先重复写在本文件的 `installPlaywrightChromium` 任务已统一收口至根目录 `:installPlaywrightChromium`（`me.eneisyou.uat-tool`）；
//   * 由 `sp_app_flsp_jpa/build.gradle.kts` 静态装入 JPA 路线单体镜像（部署至阿里云 FC 3.0）。
// ==============================================================================

plugins {
    id("me.eneisyou.put-tool")
    id("me.eneisyou.put-lint")
    id("me.eneisyou.sit-test")
}

dependencies {
    // ==========================================================================
    // 【分区】一、Web MVC 与表单参数校验依赖
    // ==========================================================================
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.validation)

    // ==========================================================================
    // 【分区】二、Thymeleaf 服务端模板渲染生态（纯原生 HTML/CSS/JS，零前端构建步骤）
    // ==========================================================================
    implementation(libs.spring.boot.starter.thymeleaf)
    implementation(libs.thymeleaf.layout.dialect)
    implementation(libs.thymeleaf.extras.springsecurity)

    // ==========================================================================
    // 【分区】三、Spring Security 7 身份认证与 CSRF 防护
    // ==========================================================================
    implementation(libs.spring.boot.starter.security)

    // ==========================================================================
    // 【分区】四、分层自动化测试依赖（src/test 安全切片 ↔ src/integrationTest Playwright 真实浏览器）
    // ==========================================================================
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.security.test)

    // 仅在 `src/integrationTest/java` 引入 Playwright for Java（安装浏览器统一执行 `./gradlew installPlaywrightChromium`）
    "integrationTestImplementation"(libs.playwright)
}
