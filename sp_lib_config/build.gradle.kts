// ==============================================================================
// 【文件定位】Spring Boot 4 公共自动配置库构建脚本（sp_lib_config/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端基础设施公共库（模仿官方 Spring Boot Starter 编写的公共配置模块）。
// - 【作用与原理】
//   本模块通过三个互相独立的 `@AutoConfiguration` 自动配置类，为全部 8 个后端微服务自动装配通用能力：
//   1. `AuditAopAutoConfiguration`：按条件自动注册 `AuditAspect`，负责拦截 `@AuditLog` 并打印方法耗时日志；
//   2. `WebCommonAutoConfiguration`：按条件自动注册 `GlobalExceptionHandler`（统一异常转 JSON）、
//      `WebMvcConfigurer`（统一配置 Flutter Web 跨域白名单）以及 `SpLibConfigRuntimeHints`（GraalVM 原生镜像静态资源白名单）；
//   3. `CloudMessagingAutoConfiguration`：基于六边形架构按 `MESSAGING_PROVIDER`（`local` / `gcp-pubsub` / `aliyun-eventbridge`）
//      自动装配 CNCF CloudEvents 1.0 事件发布适配器、多云 HTTP Push 解码器与令牌幂等守卫。
// - 【调用链路】
//   * 依赖上游：依赖纯 Java 公共库 `ja_lib_common`；
//   * 启动发现入口：`src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`；
//   * 下游消费方：根目录 `build.gradle.kts` 自动把本模块加入全部 8 个 `sp_svc_*` 微服务的依赖列表。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 【分区】向下游公开传递的核心依赖（api 作用域）
    // --------------------------------------------------------------------------
    // 【作用与原理】使用 `api(...)` 把 `ja_lib_common`、Spring Boot 自动配置包和 Micrometer 观测 API
    //   传递给下游微服务，让业务服务引入 `sp_lib_config` 后就能直接使用 `ApiResponse`、`@AuditLog` 和观测注解。
    api(project(":ja_lib_common"))
    api(libs.spring.boot.autoconfigure)
    api(libs.micrometer.observation)

    // --------------------------------------------------------------------------
    // 【分区】仅在编译本模块时可见的可选依赖（compileOnly 作用域）
    // --------------------------------------------------------------------------
    // 【作用与原理】编写 Spring Boot 自动配置库时，第三方起步依赖要优先用 `compileOnly`（等价于 Maven 的 `<optional>true</optional>`），
    //   而不要用 `implementation`。假如以后新增一个纯命令行批处理服务也引入了 `sp_lib_config`，
    //   如果这里用了 `implementation`，就会强行把 Tomcat 和 Spring MVC 一起拖进那个命令行服务里。
    //   改成 `compileOnly` 后，只有下游服务自己引入了 `spring-boot-starter-webmvc` 或 `spring-boot-starter-aspectj`，
    //   对应的 `@ConditionalOnWebApplication` 与 `@ConditionalOnClass(Aspect.class)` 才会自动生效。
    // 【规则级别】[工程规范] 开发自定义 Spring Boot Starter 时必须把可选框架依赖声明为 `compileOnly`。
    compileOnly(libs.spring.boot.starter.webmvc)
    compileOnly(libs.spring.boot.starter.validation)
    compileOnly(libs.spring.boot.starter.aspectj)
    compileOnly(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 【分区】自动配置单元测试依赖（testImplementation 作用域）
    // --------------------------------------------------------------------------
    // 【作用与原理】运行 `AutoConfigurationTest` 时，测试进程需要真正加载 Spring MVC 和 AspectJ 的类，
    //   才能通过 `ApplicationContextRunner` 与 `WebApplicationContextRunner` 检验各种条件开关是否生效。
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.starter.webmvc)
    testImplementation(libs.spring.boot.starter.aspectj)
}
