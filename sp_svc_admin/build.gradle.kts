// ==============================================================================
// 【L1 文件定位】个人管理后台微服务构建脚本（sp_svc_admin，默认端口 8084）
// ------------------------------------------------------------------------------
// - 职责：提供服务端渲染（Thymeleaf SSR）可视化后台，用于编辑简历、增删作品与审核访客留言。
// - 核心教学对照点：
//   1) 渲染形态对照：服务端渲染 Thymeleaf SSR（@Controller 返回视图名），与前台 Flutter Web SPA 形成对照；
//   2) 线程模型对照（方案 A）：低频内部后台保持默认平台线程池（与 visitor/twin 虚拟线程对照）；
//   3) 容错韧性对照（方案 A）：使用 Spring Framework 7 原生零依赖 `@EnableResilientMethods` + `@Retryable`
//      自动重试幂等 GET 下游 RPC，与 sp_svc_twin 的 Resilience4j `@CircuitBreaker` 形成对照；
//   4) 安全防线：Spring Security 7 表单登录 + BCrypt 哈希 + 自动 CSRF 令牌防护 + 方法级鉴权。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 1. Web MVC 与表单参数校验（支撑 @Controller SSR + RestClient/@HttpExchange 客户端）
    // --------------------------------------------------------------------------
    // Spring Boot 4 Web MVC（同时提供 Tomcat 服务端渲染管线与下游 HTTP 客户端工厂）
    implementation(libs.spring.boot.starter.webmvc)
    // Jakarta Bean Validation（激活 ProfileForm / ProjectForm 上的 @NotBlank / @Email / @Pattern / @Size）
    implementation(libs.spring.boot.starter.validation)

    // --------------------------------------------------------------------------
    // 2. Thymeleaf 服务端模板渲染生态（零 Node/Webpack 前端构建的经典 SSR 方案）
    // --------------------------------------------------------------------------
    // Thymeleaf 核心视图解析器（自动将 Controller 返回的逻辑视图名映射到 classpath:/templates/*.html）
    implementation(libs.spring.boot.starter.thymeleaf)
    // Thymeleaf Layout Dialect（激活 layout:decorate="~{layout}" 与 layout:fragment="content" 母版继承）
    implementation(libs.thymeleaf.layout.dialect)
    // Thymeleaf Spring Security 方言（激活模板中的 sec:authorize="isAuthenticated()" 与 sec:authentication="name"）
    implementation(libs.thymeleaf.extras.springsecurity)

    // --------------------------------------------------------------------------
    // 3. Spring Security 7 鉴权与 CSRF 防线
    // --------------------------------------------------------------------------
    // 激活 AdminSecurityConfig 过滤链（表单登录、BCrypt 哈希、Cookie+Session 自动 CSRF 校验）
    implementation(libs.spring.boot.starter.security)

    // --------------------------------------------------------------------------
    // 4. 测试切片依赖（验证鉴权、RBAC 角色隔离、CSRF 与 Spring 7 @Retryable）
    // --------------------------------------------------------------------------
    // Web MVC 测试基础设施（提供 MockMvcBuilders 与视图内容断言）
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // Spring Security 测试扩展（提供 @WithMockUser、springSecurity() 过滤链挂载与 .with(csrf())）
    testImplementation(libs.spring.security.test)
}
