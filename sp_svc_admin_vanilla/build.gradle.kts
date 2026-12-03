// ==============================================================================
// 【L1 文件定位】纯原生 SSR 管理后台微服务构建脚本（sp_svc_admin_vanilla，默认端口 8184）
// ------------------------------------------------------------------------------
// - 职责：构建采用「纯原生模块化 CSS + 原生现代 ES JS（零第三方前端框架、零编译步骤）」路线的
//   服务端渲染（Thymeleaf SSR）管理后台，功能与 sp_svc_admin_vendor 100% 对称。
// - 核心教学对照点：
//   1) 静态资产零框架路线对照：本模块彻底不引入 Tailwind、HTMX、Alpine.js 或任何 WebJars，
//      所有视觉样式均由 static/css/{base,layout,components}.css 分层书写，
//      所有交互均由 static/js/{admin-csrf,confirm-dialog,visitor-actions}.js 基于浏览器原生 Web 标准
//      （<dialog>、fetch()、Custom Properties）完成，且在禁用 JS 时 100% 优雅降级为传统表单 PRG；
//   2) 线程模型对照（方案 A）：低频内部后台保持默认平台线程池，与 sp_svc_visitor / sp_svc_twin 的虚拟线程形成对照；
//   3) 容错韧性对照（方案 A）：使用 Spring Framework 7 原生零依赖 `@EnableResilientMethods` + `@Retryable`；
//   4) 安全防线：Spring Security 7 表单登录 + BCrypt 密码哈希 + Cookie/Session 自动 CSRF 防护（兼容原生 fetch() 请求头）。
// - 上下游引用：
//   * 依赖版本全部继承自根目录 gradle/libs.versions.toml 与根 build.gradle.kts。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 1. Web MVC 与表单参数校验（支撑 @Controller SSR、原生 fetch JSON 分支与 @HttpExchange 客户端）
    // --------------------------------------------------------------------------
    // Spring Boot 4 Web MVC（同时提供 Tomcat 服务端渲染管线与下游 RestClient 声明式代理）
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta Bean Validation（激活 ProfileForm 与 ProjectForm 上的 @NotBlank / @Email / @Pattern / @Size）
    implementation(libs.spring.boot.starter.validation)

    // --------------------------------------------------------------------------
    // 2. Thymeleaf 服务端模板渲染生态（纯原生 HTML/CSS/JS，零前端打包与构建链）
    // --------------------------------------------------------------------------
    // Thymeleaf 核心视图解析器（将 Controller 返回的逻辑视图名映射到 classpath:/templates/*.html）
    implementation(libs.spring.boot.starter.thymeleaf)
    // Thymeleaf Layout Dialect（激活 layout:decorate="~{common/layout}" 母版继承与 layout:fragment="content" 插槽）
    implementation(libs.thymeleaf.layout.dialect)
    // Thymeleaf Spring Security 方言（激活模板中的 sec:authorize 与 sec:authentication 身份展示）
    implementation(libs.thymeleaf.extras.springsecurity)

    // --------------------------------------------------------------------------
    // 3. Spring Security 7 鉴权与 CSRF 防线
    // --------------------------------------------------------------------------
    // 激活 AdminSecurityConfig 过滤链（表单登录、BCrypt 哈希、Session/Cookie CSRF 校验与静态资源白名单）
    implementation(libs.spring.boot.starter.security)

    // --------------------------------------------------------------------------
    // 4. 自动化测试切片依赖（验证鉴权、RBAC、CSRF、静态 CSS/JS 可达性与 Spring 7 @Retryable）
    // --------------------------------------------------------------------------
    // Web MVC 测试基础设施（提供 MockMvcBuilders 与页面/静态资源响应断言）
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // Spring Security 测试扩展（提供 @WithMockUser、springSecurity() 过滤链挂载与 .with(csrf())）
    testImplementation(libs.spring.security.test)
}
