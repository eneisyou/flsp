// ==============================================================================
// 【文件定位】Spring Boot 4 公共自动装配基础设施库构建脚本（sp_lib_config/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端基础设施公共库（标准 Spring Boot AutoConfiguration Starter 模块，不直接启动进程）。
// - 【作用与原理】
//   本模块为双静态模块化单体（sp_app_flsp_mybatis / sp_app_flsp_jpa）及全部 8 个 sp_svc_* 业务域库提供
//   4 组互相独立的条件自动配置（全部登记在 src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports）：
//   1. AuditAopAutoConfiguration（审计切面）：按条件注册 AuditAspect，拦截 @AuditLog 并记录耗时；
//   2. WebCommonAutoConfiguration（Web 基础设施）：注册 GlobalExceptionHandler、/api/** 跨域白名单与 GraalVM 资源白名单；
//   3. CloudMessagingAutoConfiguration（双云事件总线）：按 MESSAGING_PROVIDER 在 local / gcp-pubsub / aliyun-eventbridge 间切换发布器，
//      并统一注册多云 HTTP Push 解码器 CloudEventPushDecoder 与鉴权幂等守卫 EventPushGuard；
//   4. MonolithApiSecurityAutoConfiguration（单体 API 安全链）：默认关闭，仅当 me.eneisyou.sp-lib-config.monolith-security.enabled=true 时
//      注册 @Order(1) 无状态 REST API / 探针 / 云事件回调安全过滤链。
// - 【多对多关联文件】
//   * 启用的约定插件：
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.put-tool.gradle.kts（JDK 25、java-library、BOM、Lombok、JUnit 5）
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.put-lint.gradle.kts（Spotless、SpotBugs、JaCoCo >= 50%）
//   * 上游依赖：ja_lib_common/build.gradle.kts、gradle/libs.versions.toml
//   * 下游消费方（10 个模块，由 gradle/build-logic/src/main/kotlin/me.eneisyou.sit-test.gradle.kts 自动引入）：
//     - 8 个 sp_svc_* 业务域库 + sp_app_flsp_mybatis + sp_app_flsp_jpa
// ==============================================================================

// 作用：声明本模块启用的本地约定插件（公共自动装配库只需基础编译单测和代码质量检查，不启容器集成测试与镜像打包）。
plugins {
    id("me.eneisyou.put-tool")
    id("me.eneisyou.put-lint")
}

// 作用：按对外传递依赖（api）、可选编译期依赖（compileOnly）与测试依赖（testImplementation）三层声明依赖边界。
dependencies {
    // --------------------------------------------------------------------------
    // 【分区】一、对外公开传递的必选依赖（api 作用域）
    // --------------------------------------------------------------------------
    // 作用：向下游模块透传纯 Java 公共契约库，使引入 sp_lib_config 的模块自动可见 ApiResponse、@AuditLog、DomainEventPublisher 等类型。
    // 目标模块：ja_lib_common/build.gradle.kts
    api(project(":ja_lib_common"))
    // 作用：引入 Spring Boot 自动配置核心注解（@AutoConfiguration、@ConditionalOn*、@EnableConfigurationProperties）。
    // 版本来源：gradle/libs.versions.toml [libraries].spring-boot-autoconfigure（由 spring-boot-bom 锁定）
    api(libs.spring.boot.autoconfigure)
    // 作用：引入 Micrometer 统一观测 API，供公共基础设施及下游模块扩展链路指标观测使用。
    // 版本来源：gradle/libs.versions.toml [libraries].micrometer-observation
    api(libs.micrometer.observation)

    // --------------------------------------------------------------------------
    // 【分区】二、仅编译期可见的可选框架依赖（compileOnly 作用域）
    // --------------------------------------------------------------------------
    // 为什么用 compileOnly 而不是 implementation：
    //   compileOnly 在 Gradle 中等效于 Maven 的 <optional>true</optional>——仅在编译 sp_lib_config 本身时可见，
    //   不会强制传递给下游模块。这样当某个轻量应用或命令行工具引入 sp_lib_config 但没引入 Spring Security 或 WebMVC 时，
    //   对应的 @AutoConfiguration 会靠 @ConditionalOnClass 安全跳过，不会被强行拉进无关框架 JAR。
    // 【规则级别】《工程规范》 编写自定义 Spring Boot 自动配置库时，可选框架依赖必须用 compileOnly。

    // 供 WebCommonAutoConfiguration、GlobalExceptionHandler、RestClient 事件适配器编译使用
    compileOnly(libs.spring.boot.starter.webmvc)
    // 供 GlobalExceptionHandler 处理 MethodArgumentNotValidException 与 FieldError 编译使用
    compileOnly(libs.spring.boot.starter.validation)
    // 供 AuditAspect（@Aspect / @Around）与 AuditAopAutoConfiguration 编译使用
    compileOnly(libs.spring.boot.starter.aspectj)
    // 供 MonolithApiSecurityAutoConfiguration（HttpSecurity / SecurityFilterChain）编译使用
    compileOnly(libs.spring.boot.starter.security)

    // --------------------------------------------------------------------------
    // 【分区】三、单元测试运行依赖（testImplementation 作用域）
    // --------------------------------------------------------------------------
    // 作用：运行 sp_lib_config/src/test/java/me/eneisyou/sp_lib_config/AutoConfigurationTest.java 时，
    //   测试进程需要真正加载 Spring Boot Test、WebMVC、AspectJ 与 Spring Security 类，才能执行
    //   ApplicationContextRunner / WebApplicationContextRunner 验证全部 4 个自动配置类。
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.starter.webmvc)
    testImplementation(libs.spring.boot.starter.aspectj)
    testImplementation(libs.spring.boot.starter.security)
}
