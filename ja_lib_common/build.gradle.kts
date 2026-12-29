// ==============================================================================
// 【文件定位】纯 Java 25 后端公共契约库构建脚本（ja_lib_common/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端最底层公共库（纯 Java 25，严格零 Spring Framework 运行时依赖）。
// - 【作用与原理】
//   本模块负责沉淀全部 12 个后端模块共享的数据模型、进程内跨模块业务接口、标准事件契约、统一异常与审计注解：
//   - annotation/：@AuditLog 审计标记注解
//   - api/       ：ResumeModuleApi、VisitorModuleApi 跨模块直调接口与不可变 Command
//   - dto/       ：ResumeContracts（10 种前后端与跨模块共享的不可变 Record DTO）
//   - event/     ：CloudEventEnvelope、DomainEventPublisher、ResumeUpdatedLocalEvent
//   - exception/ ：ErrorCode、BusinessException
//   - model/     ：ApiResponse、PageQuery
// - 【规则级别】《架构取舍》 严禁在本文件引入任何 org.springframework.* 依赖，使底层契约模型保持最小体积、
//   不绑定任何具体 Web 或 IoC 框架，可被业务库、独立工具或测试直接复用。
// - 【多对多关联文件】
//   * 依赖版本清单：gradle/libs.versions.toml（jackson-annotations、jakarta-validation-api、junit-jupiter）
//   * 启用的约定插件：
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.put-tool.gradle.kts（JDK 25、java-library、BOM、Lombok、JUnit 5）
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.put-lint.gradle.kts（Spotless、SpotBugs、JaCoCo >= 50%）
//   * 直接依赖本模块的下游模块（共 11 个）：
//     - sp_lib_config/build.gradle.kts（通过 api(project(":ja_lib_common")) 引入并向上透传）
//     - 8 个 sp_svc_* 业务域库与 2 个 sp_app_flsp_{mybatis,jpa} 单体入口（经 me.eneisyou.sit-test.gradle.kts 自动引入）
// ==============================================================================

// 作用：声明本模块启用的本地约定插件（只需编译单测和代码质量检查，不启用 sit-test 容器测试也不启用 sit-build 镜像打包）。
plugins {
    // 启用 Java 25 基础编译、java-library、Spring Boot BOM 对齐、Lombok 与 JUnit 5 配置
    id("me.eneisyou.put-tool")
    // 启用 Spotless 格式检查、SpotBugs 字节码缺陷扫描与 JaCoCo 覆盖率门禁
    id("me.eneisyou.put-lint")
}

// 作用：声明本纯 Java 公共库最小化的编译期注解规范依赖与单元测试依赖。
dependencies {
    // --------------------------------------------------------------------------
    // 【分区】一、对外公开的编译期注解规范依赖（api 作用域）
    // --------------------------------------------------------------------------
    // 为什么用 api(...) 而不是 implementation(...)：
    //   api(...) 由 me.eneisyou.put-tool 启用的 java-library 插件提供；当本模块公开的类和 Record 签名上
    //   直接带有 @JsonProperty / @JsonInclude / @JsonFormat / @Min / @Max 注解时，下游模块编译代码读取这些类
    //   也需要可见对应注解定义，使用 api(...) 可把这两个纯注解规范包自动传递给全部下游模块的编译类路径。
    // 【规则级别】《工程规范》 凡是公共库公开类型签名里用到的第三方类型/注解，必须使用 api(...) 声明。

    // 作用：仅引入 Jackson 注解定义包（不含 ObjectMapper 序列化引擎），供 ApiResponse、ResumeContracts、CloudEventEnvelope 使用。
    // 版本来源：gradle/libs.versions.toml 中的 [libraries].jackson-annotations
    api(libs.jackson.annotations)

    // 作用：仅引入 Jakarta 参数校验规范接口包（不含 Hibernate Validator 实现），供 PageQuery 的 @Min / @Max 使用。
    // 版本来源：gradle/libs.versions.toml 中的 [libraries].jakarta-validation-api
    api(libs.jakarta.validation.api)

    // --------------------------------------------------------------------------
    // 【分区】二、单元测试专用依赖（testImplementation 作用域）
    // --------------------------------------------------------------------------
    // 作用：引入 JUnit 5 Jupiter API（@Test、@DisplayName、Assertions），仅在 src/test/java 生效，不会进入主 JAR 包。
    // 配套运行器：junit-platform-launcher 已由 me.eneisyou.put-tool.gradle.kts 统一加入 testRuntimeOnly。
    // 版本来源：gradle/libs.versions.toml 中的 [libraries].junit-jupiter
    testImplementation(libs.junit.jupiter)
}
