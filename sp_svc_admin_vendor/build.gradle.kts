// ==============================================================================
// 【L1 文件定位】现代 SSR 管理后台微服务构建脚本（sp_svc_admin_vendor，默认端口 8084）
// ------------------------------------------------------------------------------
// - 职责：构建采用「Tailwind CSS v4 Standalone CLI + 本地静态化 HTMX + Alpine.js」路线的
//   服务端渲染（Thymeleaf SSR）管理后台，负责编辑个人档案、管理精选项目与审核访客留言。
// - 核心教学对照点：
//   1) 静态资产生产路线对照：本模块演示「零 Node.js + 零 WebJars + 本地 Vendor 静态脚本 + Tailwind v4
//      独立二进制编译产物」的现代 SSR 方案，与兄弟模块 sp_svc_admin_vanilla（纯原生模块化 CSS + 原生 ES JS）
//      形成 100% 同功能双路线并排对照；
//   2) 线程模型对照（方案 A）：低频内部管理后台保持默认平台线程池，与 sp_svc_visitor / sp_svc_twin 的虚拟线程形成对照；
//   3) 容错韧性对照（方案 A）：使用 Spring Framework 7 原生零外部依赖的 `@EnableResilientMethods` + `@Retryable`
//      自动重试幂等 GET 下游 RPC，与 sp_svc_twin 的 Resilience4j `@CircuitBreaker` 形成对照；
//   4) 安全防线：Spring Security 7 表单登录 + BCrypt 密码哈希 + Cookie/Session 自动 CSRF 防护（同时适配 HTMX 请求头）。
// - 上下游引用：
//   * 依赖版本全部继承自根目录 gradle/libs.versions.toml 与根 build.gradle.kts；
//   * 下方 `buildTailwindCss` 任务负责把 src/main/tailwind/input.css 编译为
//     src/main/resources/static/css/vendor/tailwind.css，供 templates/common/head.html 直接引入。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 1. Web MVC 与表单参数校验（支撑 @Controller SSR、HTMX 局部视图与 @HttpExchange 客户端）
    // --------------------------------------------------------------------------
    // Spring Boot 4 Web MVC（同时提供 Tomcat 服务端渲染管线、HTMX 请求头路由分发与 RestClient 客户端）
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta Bean Validation（激活 ProfileForm 与 ProjectForm 上的 @NotBlank / @Email / @Pattern / @Size 校验规则）
    implementation(libs.spring.boot.starter.validation)

    // --------------------------------------------------------------------------
    // 2. Thymeleaf 服务端模板渲染生态（零 WebJars、零运行时前端打包工具）
    // --------------------------------------------------------------------------
    // Thymeleaf 核心视图解析器（负责将 Controller 返回的逻辑视图名与局部碎片名解析为 classpath:/templates/*.html）
    implementation(libs.spring.boot.starter.thymeleaf)
    // Thymeleaf Layout Dialect（激活 layout:decorate="~{common/layout}" 母版继承与 layout:fragment="content" 内容槽位）
    implementation(libs.thymeleaf.layout.dialect)
    // Thymeleaf Spring Security 方言（激活模板中的 sec:authorize="isAuthenticated()" 与 sec:authentication="name"）
    implementation(libs.thymeleaf.extras.springsecurity)

    // --------------------------------------------------------------------------
    // 3. Spring Security 7 鉴权与 CSRF 防线
    // --------------------------------------------------------------------------
    // 激活 AdminSecurityConfig 过滤链（表单登录、BCrypt 密码校验、Session/Cookie CSRF 令牌校验与静态资源白名单）
    implementation(libs.spring.boot.starter.security)

    // --------------------------------------------------------------------------
    // 4. 自动化测试切片依赖（验证鉴权、RBAC、CSRF、HTMX 局部碎片返回与 Spring 7 @Retryable）
    // --------------------------------------------------------------------------
    // Web MVC 测试基础设施（提供 MockMvcBuilders 与 HTML/碎片内容断言能力）
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // Spring Security 测试扩展（提供 @WithMockUser、springSecurity() 过滤链挂载与 .with(csrf()) 令牌注入）
    testImplementation(libs.spring.security.test)
}

// ==============================================================================
// 【L2 Tailwind CSS v4 Standalone CLI 零 Node.js 按需编译任务】
// ------------------------------------------------------------------------------
// - 为什么选择 Tailwind CSS v4 Standalone CLI 而不是 npm/Node.js 或 Play CDN？
//   1) 零 Node.js 生态负担：Tailwind 官方直接发布基于 Rust/Oxide 引擎的单个平台二进制文件（tailwindcss），
//      后端仓库完全不需要维护 package.json、node_modules 与构建脚手架；
//   2) 为什么不能像 HTMX/Alpine 一样直接下载一份全量静态 tailwind.css？
//      因为 Tailwind 原子类的组合空间几乎是无限的（含任意值语法如 bg-[#080b12]、响应式与状态变体），
//      如果输出全量 CSS 会膨胀到几十 MB；必须由 CLI 在编译期扫描 templates/**/*.html，只抽出页面真正用到的类并压缩；
//   3) 为什么默认不挂到 `processResources` 构建阶段？
//      因为我们已经把编译好的最小化产物提交在 src/main/resources/static/css/vendor/tailwind.css 中，
//      这样离线环境、新克隆仓库的开发者或标准 CI 执行 `./gradlew test` 时，不需要本机预先安装 tailwindcss 二进制也能直接通过构建；
//      只有当你修改了 HTML 中的 Tailwind 类名时，才按需运行：
//      `./gradlew :sp_svc_admin_vendor:buildTailwindCss -PtailwindcssBin=/path/to/tailwindcss`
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
        // 确保目标目录存在，避免首次编译或清理后因目录缺失报错
        tailwindOutputFile.asFile.parentFile.mkdirs()
    }

    commandLine(
        tailwindcssBin,
        "-i", tailwindInputFile.asFile.absolutePath,
        "-o", tailwindOutputFile.asFile.absolutePath,
        "--minify"
    )
}
