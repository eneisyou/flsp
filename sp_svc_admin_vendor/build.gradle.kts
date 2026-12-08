// ==============================================================================
// 【文件定位】现代服务端渲染管理后台微服务构建脚本（sp_svc_admin_vendor/build.gradle.kts，默认端口 8084）
// ------------------------------------------------------------------------------
// - 所属层级：后台管理子模块构建配置层。
// - 【作用与原理】
//   本脚本负责装配采用「Tailwind CSS v4 Standalone CLI + 本地静态化 HTMX + Alpine.js」方案的
//   Thymeleaf 服务端渲染（SSR）管理后台，用来编辑个人档案、管理精选作品集与审核访客留言。
// - 【依赖来源】
//   1. 所有第三方库的版本号均统一定义在仓库根目录的 gradle/libs.versions.toml，公共插件与编译参数继承自根 build.gradle.kts；
//   2. 下方注册的 buildTailwindCss 任务把 src/main/tailwind/input.css 编译为
//      src/main/resources/static/css/vendor/tailwind.css，再由 templates/common/head.html 直接引用。
// - 【对比学习】
//   1. 前端静态资源路线对照：本模块演示「零 Node.js + 零 WebJars + 本地 static/*/vendor/ 静态脚本 + Tailwind v4
//      独立二进制编译产物」的现代 SSR 路线，与兄弟模块 sp_svc_admin_vanilla（默认端口 8184，纯原生模块化 CSS + 原生 ES JS）
//      提供完全相同的业务功能，方便开发者并排比较两种方案的维护成本与开发体验；
//   2. 线程模型对照（方案 A）：低频内部管理后台保持默认平台线程池，与 sp_svc_visitor / sp_svc_twin 开启 Java 25 虚拟线程形成对照；
//   3. 容错重试对照（方案 A）：本模块使用 Spring Framework 7 原生零外部依赖的 @EnableResilientMethods + @Retryable
//      自动重试幂等 GET 下游请求，与 sp_svc_twin_r4j 的 Resilience4j @CircuitBreaker 断路器形成对照；
//   4. 安全防线：采用 Spring Security 7 表单登录 + BCrypt 密码哈希 + Cookie/Session 自动 CSRF 防护（同时适配 HTMX 请求头）。
// ==============================================================================

dependencies {
    // ==========================================================================
    // 【分区】一、Web MVC 与表单参数校验依赖
    // ==========================================================================
    // 【作用与原理】引入 Spring Boot 4 Web MVC，同时提供 Tomcat 服务端页面渲染、按 HX-Request 请求头分流以及 RestClient 下游调用能力。
    implementation(libs.spring.boot.starter.webmvc)
    // 【作用与原理】引入 Jakarta Bean Validation，激活 ProfileForm 与 ProjectForm 字段上的 @NotBlank / @Email / @Pattern / @Size 校验注解。
    implementation(libs.spring.boot.starter.validation)

    // ==========================================================================
    // 【分区】二、Thymeleaf 服务端模板渲染生态（零 WebJars、零运行时前端打包工具）
    // ==========================================================================
    // 【作用与原理】引入 Thymeleaf 核心视图解析器，负责把 Controller 返回的逻辑视图名与局部碎片名解析为 classpath:/templates/*.html。
    implementation(libs.spring.boot.starter.thymeleaf)
    // 【作用与原理】引入 Thymeleaf Layout Dialect，激活 layout:decorate="~{common/layout}" 页面母版继承与 layout:fragment="content" 内容插槽。
    implementation(libs.thymeleaf.layout.dialect)
    // 【作用与原理】引入 Thymeleaf Spring Security 方言，激活模板里的 sec:authorize="isAuthenticated()" 与 sec:authentication="name" 标签。
    implementation(libs.thymeleaf.extras.springsecurity)

    // ==========================================================================
    // 【分区】三、Spring Security 7 表单鉴权与 CSRF 防护依赖
    // ==========================================================================
    // 【作用与原理】激活 AdminSecurityConfig 安全过滤链，提供表单登录、BCrypt 口令比对、Session/Cookie CSRF 令牌校验与静态资源白名单。
    implementation(libs.spring.boot.starter.security)

    // ==========================================================================
    // 【分区】四、分层自动化测试依赖（src/test 安全切片 ↔ src/integrationTest Playwright 真实浏览器）
    // ==========================================================================
    // 【作用与原理】引入 Web MVC 测试工具包，为 AdminVendorSecurityTest 提供 MockMvcBuilders 与 HTML/碎片内容断言能力。
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // 【作用与原理】引入 Spring Security 测试扩展，提供 @WithMockUser 模拟身份、springSecurity() 过滤链挂载与 .with(csrf()) 令牌注入。
    testImplementation(libs.spring.security.test)

    // 【作用与原理】仅在 `src/integrationTest/java` 引入微软官方 Playwright for Java：
    //   100% 纯 Java / JUnit 5 驱动真实无头 Chromium 浏览器验证登录鉴权、CSRF、Alpine 二次确认与 HTMX 无刷新交互，零 Node.js 依赖。
    "integrationTestImplementation"(libs.playwright)
}

// ==============================================================================
// 【分区】四点五、纯 Java 零 Node.js 下载 Playwright Chromium 浏览器任务
// ------------------------------------------------------------------------------
// 【作用与原理】直接调用 Maven 仓库下载的 `com.microsoft.playwright.CLI` 主类安装 Chromium 内核，
//   本地或 CI 无需安装 Node.js / npm / npx。在 Linux CI 上可通过 `-PplaywrightWithDeps=true` 一并安装系统依赖。
// ==============================================================================
tasks.register<JavaExec>("installPlaywrightChromium") {
    group = "verification"
    description = "使用纯 Java Playwright CLI 安装 Chromium 无头浏览器内核（零 Node.js）"
    classpath = configurations.named("integrationTestRuntimeClasspath").get()
    mainClass.set("com.microsoft.playwright.CLI")
    val withDeps = providers.gradleProperty("playwrightWithDeps").orNull == "true"
    args = if (withDeps) listOf("install", "--with-deps", "chromium") else listOf("install", "chromium")
}

// ==============================================================================
// 【分区】五、Tailwind CSS v4 Standalone CLI 零 Node.js 按需编译任务
// ------------------------------------------------------------------------------
// - 【对比学习】为什么选择 Tailwind CSS v4 Standalone CLI 而不是 npm/Node.js、WebJars 或 Play CDN？
//   1. 零 Node.js 生态负担：Tailwind 官方直接发布基于 Rust/Oxide 引擎的单个平台可执行文件（tailwindcss），
//      后端仓库完全不需要维护 package.json、node_modules 与前端打包脚手架；
//   2. 为什么不能像 HTMX/Alpine 一样直接下载一份全量静态 tailwind.css？
//      因为 Tailwind 原子类的组合空间几乎是无限的（包含任意色值语法如 bg-[#080b12]、响应式断点与状态变体），
//      如果输出全量 CSS 会膨胀到几十 MB；必须由 CLI 在编译期扫描 templates/**/*.html，只提取页面实际用到的类并压缩；
//   3. 为什么不用 WebJars？
//      WebJars 依赖运行期动态扫描类路径下的 META-INF/resources/webjars/**，在 GraalVM Native Image 闭世界提前编译模式下
//      极易因为漏配 RuntimeHints 而出现静态文件 404，而且社区打包版本往往滞后于上游安全修复；
// - 【避坑提醒】为什么默认不把本任务挂到 processResources 自动执行阶段？
//   因为我们已经把编译好的最小化产物提交在 src/main/resources/static/css/vendor/tailwind.css 中，
//   这样离线环境、新克隆仓库的开发者或标准 CI 执行 `./gradlew test` 时，不需要本机预先安装 tailwindcss 二进制也能顺利构建；
//   只有在修改了 HTML 模板里的 Tailwind 类名后，才按需手动执行：
//   `./gradlew :sp_svc_admin_vendor:buildTailwindCss -PtailwindcssBin=/path/to/tailwindcss`
// ==============================================================================
val tailwindInputFile = layout.projectDirectory.file("src/main/tailwind/input.css")
val tailwindOutputFile = layout.projectDirectory.file("src/main/resources/static/css/vendor/tailwind.css")

tasks.register<Exec>("buildTailwindCss") {
    group = "frontend"
    description = "使用 Tailwind CSS v4 Standalone CLI 扫描 Thymeleaf 模板并编译生成压缩版 static/css/vendor/tailwind.css"

    // 优先读取 Gradle 参数 `-PtailwindcssBin=...`，其次读取环境变量 `TAILWINDCSS_BIN`，最后回退到系统 PATH 中的 `tailwindcss`
    val tailwindcssBin = providers.gradleProperty("tailwindcssBin").orNull
        ?: System.getenv("TAILWINDCSS_BIN")
        ?: "tailwindcss"

    inputs.file(tailwindInputFile)
    inputs.dir(layout.projectDirectory.dir("src/main/resources/templates"))
    outputs.file(tailwindOutputFile)

    doFirst {
        // 确保目标输出目录已经存在，避免首次编译或清理目录后因父目录缺失报错
        tailwindOutputFile.asFile.parentFile.mkdirs()
    }

    commandLine(
        tailwindcssBin,
        "-i", tailwindInputFile.asFile.absolutePath,
        "-o", tailwindOutputFile.asFile.absolutePath,
        "--minify"
    )
}
