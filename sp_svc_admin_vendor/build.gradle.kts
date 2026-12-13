// ==============================================================================
// 【文件定位】现代服务端渲染管理后台业务域模块构建脚本（sp_svc_admin_vendor/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端管理后台 SSR 域实现库（静态装入 `sp_app_flsp_mybatis`，不单独产出 Docker 镜像）。
// - 【作用与原理】
//   装配采用「Tailwind CSS v4 Standalone CLI + 本地静态化 HTMX + Alpine.js」方案的 Thymeleaf SSR 管理后台，
//   通过同进程 `ResumeModuleApi` 与 `VisitorModuleApi` 编辑个人档案、管理精选作品集与审核访客留言。
// - 【依赖来源】
//   * 顶部显式领取 `me.eneisyou.put-tool`、`me.eneisyou.put-lint` 与 `me.eneisyou.sit-test`；
//   * 原先重复写在本文件的 `installPlaywrightChromium` 任务已统一收口至根目录 `:installPlaywrightChromium`（`me.eneisyou.uat-tool`）；
//   * 本文件仅额外保留专属的 `buildTailwindCss` 按需样式编译任务；
//   * 由 `sp_app_flsp_mybatis/build.gradle.kts` 静态装入 MyBatis 路线单体镜像（部署至 GCP Cloud Run）。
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
    // 【分区】二、Thymeleaf 服务端模板渲染生态（零 WebJars、零运行时前端打包工具）
    // ==========================================================================
    implementation(libs.spring.boot.starter.thymeleaf)
    implementation(libs.thymeleaf.layout.dialect)
    implementation(libs.thymeleaf.extras.springsecurity)

    // ==========================================================================
    // 【分区】三、Spring Security 7 表单鉴权与 CSRF 防护依赖
    // ==========================================================================
    implementation(libs.spring.boot.starter.security)

    // ==========================================================================
    // 【分区】四、分层自动化测试依赖（src/test 安全切片 ↔ src/integrationTest Playwright 真实浏览器）
    // ==========================================================================
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.security.test)

    // 仅在 `src/integrationTest/java` 引入微软官方 Playwright for Java（安装浏览器统一执行 `./gradlew installPlaywrightChromium`）
    "integrationTestImplementation"(libs.playwright)
}

// ==============================================================================
// 【分区】五、Tailwind CSS v4 Standalone CLI 零 Node.js 按需编译任务
// ------------------------------------------------------------------------------
// - 【避坑提醒】默认不挂到 `processResources` 自动执行阶段（编译产物已提交在 `static/css/vendor/tailwind.css`），
//   仅修改 HTML 模板里的 Tailwind 类名后按需执行：
//   `./gradlew :sp_svc_admin_vendor:buildTailwindCss -PtailwindcssBin=/path/to/tailwindcss`
// ==============================================================================
val tailwindInputFile = layout.projectDirectory.file("src/main/tailwind/input.css")
val tailwindOutputFile = layout.projectDirectory.file("src/main/resources/static/css/vendor/tailwind.css")

tasks.register<Exec>("buildTailwindCss") {
    group = "frontend"
    description = "使用 Tailwind CSS v4 Standalone CLI 扫描 Thymeleaf 模板并编译生成压缩版 static/css/vendor/tailwind.css"

    val tailwindcssBin = providers.gradleProperty("tailwindcssBin").orNull
        ?: System.getenv("TAILWINDCSS_BIN")
        ?: "tailwindcss"

    inputs.file(tailwindInputFile)
    inputs.dir(layout.projectDirectory.dir("src/main/resources/templates"))
    outputs.file(tailwindOutputFile)

    doFirst {
        tailwindOutputFile.asFile.parentFile.mkdirs()
    }

    commandLine(
        tailwindcssBin,
        "-i", tailwindInputFile.asFile.absolutePath,
        "-o", tailwindOutputFile.asFile.absolutePath,
        "--minify"
    )
}
