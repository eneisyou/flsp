// ==============================================================================
// 【文件定位】纯原生 SSR 管理后台微服务的 Gradle 构建脚本（sp_svc_admin_vanilla/build.gradle.kts，默认端口 8184）
// ------------------------------------------------------------------------------
// - 所属层级：后台服务模块构建配置层。
// - 【作用与原理】
//   声明本模块运行和自动化测试所需的全部 Spring Boot 4 / Thymeleaf / Spring Security 7 依赖。
//   本模块是一套不引入任何第三方前端框架、也不需要前端打包工具的服务端渲染（SSR）管理后台，
//   功能与兄弟模块 sp_svc_admin_vendor（默认端口 8084）完全一致。
// - 【对比学习】
//   1. 前端路线对比（Vanilla 纯原生 vs Vendor 生态组合）：
//      本脚本刻意不引入 Tailwind、HTMX、Alpine.js 或任何 WebJars 依赖；
//      页面样式全部写在 static/css/{base,layout,components}.css 中，基于浏览器原生 CSS 自定义属性维护；
//      页面交互全部写在 static/js/{admin-csrf,confirm-dialog,visitor-actions}.js 中，直接调用浏览器原生
//      fetch() API 和 HTML5 <dialog> 弹窗，并且在浏览器禁用 JavaScript 时可以完全退回普通表单提交；
//   2. 线程模型对比（方案 A）：
//      内部管理后台访问频率低，继续使用传统平台线程池，与外部高并发入口 sp_svc_visitor / sp_svc_twin 开启虚拟线程形成对比；
//   3. 容错重试对比（方案 A）：
//      不引入外部容错库，直接启用 Spring Framework 7 内置的 @EnableResilientMethods 与 @Retryable；
//   4. 安全防护：
//      使用 Spring Security 7 提供表单登录、BCrypt 密码哈希和 Session 级别的 CSRF 防护，同时兼容原生 fetch() 请求头。
// - 【依赖来源】
//   下方所有 libs.* 依赖别名和具体版本号全部集中定义在仓库根目录的 gradle/libs.versions.toml，
//   公共插件与基础依赖（如 sp_lib_config、ja_lib_common、Lombok）由根目录 build.gradle.kts 统一注入。
// ==============================================================================

dependencies {
    // ==========================================================================
    // 【分区】一、Web MVC 与表单参数校验（支撑 @Controller 页面渲染、fetch() JSON 分支与下游 HTTP 客户端）
    // ==========================================================================
    // Spring Boot 4 Web MVC 起步依赖，同时提供内嵌 Tomcat Servlet 引擎与调用下游微服务的 RestClient 声明式代理能力
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta Bean Validation 起步依赖，激活 ProfileForm 与 ProjectForm 字段上的 @NotBlank、@Email、@Pattern、@Size 校验规则
    implementation(libs.spring.boot.starter.validation)

    // ==========================================================================
    // 【分区】二、Thymeleaf 服务端模板渲染生态（纯原生 HTML/CSS/JS，无前端构建步骤）
    // ==========================================================================
    // Thymeleaf 核心视图解析器，负责把控制器返回的逻辑视图名（如 "dashboard/index"）解析到 classpath:/templates/ 下的 HTML 文件
    implementation(libs.spring.boot.starter.thymeleaf)
    // Thymeleaf 布局方言，启用 layout:decorate="~{common/layout}" 公共母版继承与 layout:fragment="content" 内容插槽替换
    implementation(libs.thymeleaf.layout.dialect)
    // Thymeleaf 与 Spring Security 整合方言，支持在 HTML 模板中使用 sec:authorize 和 sec:authentication 显示当前管理员身份
    implementation(libs.thymeleaf.extras.springsecurity)

    // ==========================================================================
    // 【分区】三、Spring Security 7 身份认证与 CSRF 防护
    // ==========================================================================
    // 引入 Spring Security 7 过滤器链，支撑 AdminSecurityConfig 中的表单登录、角色权限校验、BCrypt 哈希与 CSRF 防护
    implementation(libs.spring.boot.starter.security)

    // ==========================================================================
    // 【分区】四、分层自动化测试依赖（src/test 安全切片 ↔ src/integrationTest Playwright 真实浏览器）
    // ==========================================================================
    // Web MVC 测试基础设施，提供 MockMvcBuilders 用于在不启动真实外部下游服务时验证控制器与静态资源响应
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // Spring Security 测试扩展，提供 @WithMockUser、springSecurity() 过滤链装配与 .with(csrf()) 测试令牌工具
    testImplementation(libs.spring.security.test)

    // 仅在 `src/integrationTest/java` 引入 Playwright for Java，驱动真实 Chromium 验证原生 CSS/ES JS、
    // fetch() CSRF 异步审核以及 HTML5 原生 <dialog> 二次确认弹窗，与 Vendor 路线形成 1:1 浏览器验收对照
    "integrationTestImplementation"(libs.playwright)
}

// ==============================================================================
// 【分区】五、纯 Java 零 Node.js 下载 Playwright Chromium 浏览器任务
// ==============================================================================
tasks.register<JavaExec>("installPlaywrightChromium") {
    group = "verification"
    description = "使用纯 Java Playwright CLI 安装 Chromium 无头浏览器内核（零 Node.js）"
    classpath = configurations.named("integrationTestRuntimeClasspath").get()
    mainClass.set("com.microsoft.playwright.CLI")
    val withDeps = providers.gradleProperty("playwrightWithDeps").orNull == "true"
    args = if (withDeps) listOf("install", "--with-deps", "chromium") else listOf("install", "chromium")
}
