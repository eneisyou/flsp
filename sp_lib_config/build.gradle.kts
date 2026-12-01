// ==============================================================================
// 【L1 文件定位】Spring Boot 4 公共自动配置库构建脚本（sp_lib_config）
// ------------------------------------------------------------------------------
// - 职责：模仿 Spring Boot 官方 Starter 设计模式，通过多个独立的 `@AutoConfiguration`
//   按需为下游 4 个微服务自动注入公共横切能力：
//   1) AuditAopAutoConfiguration -> 审计日志切面（@AuditLog）
//   2) WebCommonAutoConfiguration -> 全局异常处理器、Flutter Web CORS 规则、GraalVM Native 资源提示
// - 上下游引用：
//   * 依赖 ja_lib_common（纯 Java 契约与 @AuditLog）；
//   * 在根 build.gradle.kts 中自动注入给全部 `sp_svc_*` 微服务；
//   * 启动发现机制：META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 【L2 向下游传递公开的核心依赖（api 作用域）】
    // --------------------------------------------------------------------------
    // 【作用】`api` 传递暴露纯 Java 契约库、Spring Boot 自动配置元注解与 Micrometer 观测 API。
    // 【原理】下游微服务引用 sp_lib_config 后即可直接获得 ApiResponse / @AuditLog 与观测埋点接口。
    api(project(":ja_lib_common"))
    api(libs.spring.boot.autoconfigure)
    api(libs.micrometer.observation)

    // --------------------------------------------------------------------------
    // 【L2 可选编译期依赖（compileOnly 作用域 —— Starter 条件装配核心技巧）】
    // --------------------------------------------------------------------------
    // 【作用】核心 Starter 设计技巧 —— 使用 `compileOnly`（对应 Maven `<optional>true</optional>`）！
    // 【原理/原因】为什么不用 `implementation`？
    //   假设未来某个非 Web 的定时批处理服务引入了 `sp_lib_config`，若这里用了 `implementation`，
    //   就会强行把 Tomcat/Spring MVC 拖进批处理服务！用 `compileOnly` 后，只有下游微服务自己引入了
    //   `spring-boot-starter-webmvc` 或 `spring-boot-starter-aspectj` 时，对应的
    //   `@ConditionalOnWebApplication` / `@ConditionalOnClass(Aspect.class)` 才会自动生效。
    // 【性质】[Spring Boot Starter 开发最佳实践]
    compileOnly(libs.spring.boot.starter.webmvc)
    compileOnly(libs.spring.boot.starter.validation)
    compileOnly(libs.spring.boot.starter.aspectj)
    compileOnly(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 【L2 自动配置条件测试依赖（testImplementation 作用域）】
    // --------------------------------------------------------------------------
    // 【作用】测试阶段（AutoConfigurationTest）需要实际加载 WebMvc 与 AspectJ 类才能通过
    //         ApplicationContextRunner / WebApplicationContextRunner 验证条件装配开关。
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.starter.webmvc)
    testImplementation(libs.spring.boot.starter.aspectj)
}
