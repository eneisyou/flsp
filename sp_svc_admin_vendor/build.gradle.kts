// ==============================================================================
// 【文件定位】现代 SSR 管理后台业务域模块构建脚本（sp_svc_admin_vendor/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端管理后台 SSR 域实现库（属于 8 个 sp_svc_* 业务域库之一，使用 java-library 插件，绝不单独产出 Docker 镜像）。
// - 【作用与原理】
//   本模块是管理后台两条对照技术路线中的“现代轻量前端工具路线”（对照模块为 sp_svc_admin_vanilla）：
//   1. 启用 3 个本地约定插件，自动继承 JDK 25、Lombok、Spotless、SpotBugs、JaCoCo、公共底座（:ja_lib_common、:sp_lib_config）以及独立 integrationTest 套件；
//   2. 显式声明服务端页面渲染与安全防护所需依赖：Spring MVC、参数校验、Thymeleaf、Layout Dialect、Spring Security 7 及安全方言；
//   3. 仅在 src/integrationTest 套件中引入 Playwright for Java，避免拖慢日常零浏览器 PUT 单元测试；
//   4. 额外注册按需手动执行的 buildTailwindCss 任务，调用零 Node.js 的 Tailwind CSS v4 Standalone CLI 重新生成压缩版 static/css/vendor/tailwind.css。
// - 【多对多关联文件】
//   * 注册入口：settings.gradle.kts（include("sp_svc_admin_vendor")）
//   * 版本坐标来源：gradle/libs.versions.toml
//   * 约定的 3 个插件定义：
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.put-tool.gradle.kts
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.put-lint.gradle.kts
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.sit-test.gradle.kts（自动注入 :ja_lib_common、:sp_lib_config、spring-boot-starter-test 并向 integrationTest 透传 APP_URL 等 5 个环境变量）
//   * 浏览器内核安装任务：gradle/build-logic/src/main/kotlin/me.eneisyou.uat-tool.gradle.kts（根目录统一提供 :installPlaywrightChromium）
//   * 静态总装使用方：sp_app_flsp_mybatis/build.gradle.kts（通过 implementation(project(":sp_svc_admin_vendor")) 装入 MyBatis 路线单体镜像）
//   * Tailwind 输入与产物：src/main/tailwind/input.css -> src/main/resources/static/css/vendor/tailwind.css
// ==============================================================================

// 作用：声明本业务域库启用的本地约定插件；不启用 me.eneisyou.sit-build，确保本模块不产出可执行 bootJar 或镜像。
// 等效写法说明：plugins { id("...") } 是 Gradle 9 推荐声明式语法，与旧写法 apply(plugin = "...") 效果等效但支持类型安全访问器与配置缓存。
plugins {
    // 启用 Java 25 编译工具链、java-library、Spring Boot 4.2 BOM、Lombok、-parameters 与 JUnit 5
    id("me.eneisyou.put-tool")
    // 启用 Spotless 格式检查、SpotBugs 缺陷扫描与 JaCoCo 行覆盖率底线检查（>= 50%）
    id("me.eneisyou.put-lint")
    // 注入 :ja_lib_common、:sp_lib_config、spring-boot-starter-test 并注册独立 src/integrationTest 测试套件
    id("me.eneisyou.sit-test")
}

// 作用：声明本模块运行期与测试期专属依赖（版本号全部由 gradle/libs.versions.toml 统一仲裁）。
dependencies {
    // ==========================================================================
    // 【分区】一、Web MVC 与表单参数校验依赖
    // ==========================================================================
    // 作用：引入 Spring MVC 核心包，支持 @Controller、@ModelAttribute、RedirectAttributes Flash 消息与静态资源映射。
    implementation(libs.spring.boot.starter.webmvc)
    // 作用：引入 Hibernate Validator 校验运行时，驱动 dto/ProfileForm.java 与 dto/ProjectForm.java 上的 @NotBlank、@Size、@Email、@Pattern 校验。
    implementation(libs.spring.boot.starter.validation)

    // ==========================================================================
    // 【分区】二、Thymeleaf 服务端模板渲染生态（零 WebJars、零运行期前端构建）
    // ==========================================================================
    // 作用：引入 Thymeleaf 模板引擎自动配置，自动解析 src/main/resources/templates/**/*.html。
    implementation(libs.spring.boot.starter.thymeleaf)
    // 作用：引入 Thymeleaf Layout Dialect 布局继承方言，使子页面可通过 layout:decorate="~{common/layout}" 与 layout:fragment="content" 复用公共母版。
    implementation(libs.thymeleaf.layout.dialect)
    // 作用：引入 Thymeleaf 与 Spring Security 集成方言，在 templates/common/navbar.html 中启用 sec:authorize 与 sec:authentication 表达式。
    implementation(libs.thymeleaf.extras.springsecurity)

    // ==========================================================================
    // 【分区】三、Spring Security 7 表单鉴权与 CSRF 防护依赖
    // ==========================================================================
    // 作用：引入 Spring Security 7 过滤器链、BCryptPasswordEncoder 与 CSRF 令牌生成机制，支撑 config/AdminSecurityConfig.java。
    implementation(libs.spring.boot.starter.security)

    // ==========================================================================
    // 【分区】四、分层自动化测试依赖（src/test 零浏览器安全测试 <-> src/integrationTest Playwright 真实 Chromium）
    // ==========================================================================
    // 作用：引入 Spring Boot 4 Web MVC 测试包（提供 MockMvcBuilders 与 MockMvc），供 src/test/.../AdminVendorSecurityTest.java 使用。
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // 作用：引入 Spring Security 测试辅助包（提供 @WithMockUser、springSecurity() 与 csrf() 请求后置处理器）。
    testImplementation(libs.spring.security.test)

    // 作用：仅向 integrationTest 套件引入 Playwright for Java（供 src/integrationTest/.../AdminVendorPlaywrightIT.java 驱动真实 Chromium）；
    //   首次在干净机器运行前需执行根任务 ./gradlew installPlaywrightChromium 下载浏览器内核。
    "integrationTestImplementation"(libs.playwright)
}

// ==============================================================================
// 【分区】五、Tailwind CSS v4 Standalone CLI 零 Node.js 按需样式编译任务
// ------------------------------------------------------------------------------
// - 【避坑提醒】本任务故意不挂载到 processResources 自动执行：
//   1. 编译压缩后的成品 src/main/resources/static/css/vendor/tailwind.css 已直接纳入 Git 版本控制，确保 CI 与他人机器无需预装 tailwindcss 二进制也能直接编译打包；
//   2. 只有当开发者在 templates/**/*.html 中新增了尚未编入成品的 Tailwind 原子类时，才需要手动运行：
//      ./gradlew :sp_svc_admin_vendor:buildTailwindCss -PtailwindcssBin=/path/to/tailwindcss
// ==============================================================================
// 作用：定位 Tailwind CSS v4 输入源码文件（包含 @import "tailwindcss"、@source 与 @theme 主题色板定义）
val tailwindInputFile = layout.projectDirectory.file("src/main/tailwind/input.css")
// 作用：定位编译输出的压缩静态样式表路径（被 templates/common/head.html 直接以 /css/vendor/tailwind.css 引入）
val tailwindOutputFile = layout.projectDirectory.file("src/main/resources/static/css/vendor/tailwind.css")

// 作用：注册名为 buildTailwindCss 的外部命令行执行任务（Gradle Exec 类型），调用本机 tailwindcss 二进制重新生成样式文件。
tasks.register<Exec>("buildTailwindCss") {
    // 归入 IDE Gradle 面板的 frontend 分组，方便按需手动触发
    group = "frontend"
    // 在 ./gradlew tasks 输出中展示本任务的中文用途说明
    description = "使用 Tailwind CSS v4 Standalone CLI 扫描 Thymeleaf 模板并编译生成压缩版 static/css/vendor/tailwind.css"

    // 解析 tailwindcss 可执行文件路径，优先级：-PtailwindcssBin 命令行参数 > TAILWINDCSS_BIN 环境变量 > 系统 PATH 中的 tailwindcss
    val tailwindcssBin = providers.gradleProperty("tailwindcssBin").orNull
        ?: System.getenv("TAILWINDCSS_BIN")
        ?: "tailwindcss"

    // 向 Gradle 声明增量构建输入文件与输入目录：仅当 input.css 或 templates/ 变更时才重新执行，否则直接标记 UP-TO-DATE
    inputs.file(tailwindInputFile)
    inputs.dir(layout.projectDirectory.dir("src/main/resources/templates"))
    // 向 Gradle 声明增量构建输出文件，便于缓存与变更检测
    outputs.file(tailwindOutputFile)

    // 在执行命令前确保目标输出目录 static/css/vendor/ 存在，防止初次生成时因父目录不存在报错
    doFirst {
        tailwindOutputFile.asFile.parentFile.mkdirs()
    }

    // 组装最终执行的命令行：tailwindcss -i <input.css> -o <tailwind.css> --minify
    commandLine(
        tailwindcssBin,
        "-i", tailwindInputFile.asFile.absolutePath,
        "-o", tailwindOutputFile.asFile.absolutePath,
        "--minify"
    )
}
