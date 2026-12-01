// ==============================================================================
// 【L1 文件定位】纯 Java 25 公共契约库构建脚本（ja_lib_common）
// ------------------------------------------------------------------------------
// - 职责：定义全后端微服务共享的纯 Java 不可变 DTO（Record）、统一响应包装（ApiResponse）、
//   业务异常（BusinessException）以及操作审计元注解（@AuditLog）。
// - 对称设计：与前端 `da_pkg_common`（纯 Dart、零 Flutter 依赖）严格镜像对称。
// - 上下游引用：
//   * 依赖 gradle/libs.versions.toml 中的纯规范注解包（无 Spring 依赖）；
//   * 被 sp_lib_config 及所有 sp_svc_* 微服务直接依赖。
// - 架构红线：[本项目架构取舍] 严禁引入任何 `org.springframework.*` 依赖，
//   保证契约库极轻量、可独立发布到任意非 Spring Java 项目（如 CLI 工具、批处理任务）。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 【L2 契约编译期公开依赖（api 作用域）】
    // --------------------------------------------------------------------------
    // 【作用】使用 `api(...)` 而非 `implementation(...)` 暴露注解依赖给下游模块。
    // 【原理】下游微服务（如 sp_svc_resume）在编译自己的 DTO 或使用 ResumeContracts 时，
    //         需要直接看到 @JsonProperty、@JsonInclude、@JsonFormat、@Min/@Max 等注解类型，
    //         `api` 会将其加入下游编译期类路径（由根 build.gradle.kts 启用的 java-library 插件提供）。
    // 【性质】[Gradle java-library 规范] 公共契约接口/DTO 签名中暴露的类型必须用 api 声明。
    // 1) Jackson 注解包（仅含注解定义，不含 databind 引擎）：支撑 ApiResponse 与 ResumeContracts 的 JSON 协议映射
    api(libs.jackson.annotations)
    // 2) Jakarta Bean Validation API（仅含规范注解，不含 Hibernate Validator 实现）：支撑 PageQuery 参数校验声明
    api(libs.jakarta.validation.api)

    // --------------------------------------------------------------------------
    // 【L2 纯单元测试依赖（testImplementation 作用域）】
    // --------------------------------------------------------------------------
    // 【作用】仅在测试阶段引入 JUnit 5 Jupiter API，不污染主产物编译与运行时类路径。
    // 【联动】对应的 JUnit Platform Launcher 已在根 build.gradle.kts 统一注入，支撑 ApiResponseTest 毫秒级纯单测。
    testImplementation(libs.junit.jupiter)
}
