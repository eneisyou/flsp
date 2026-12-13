// ==============================================================================
// 【文件定位】纯 Java 25 后端公共数据模型与异常库构建脚本（ja_lib_common/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端基础设施公共库（所有后端模块的最底层，不依赖 Spring Framework）。
// - 【作用与原理】
//   本模块专门存放全后端共享的纯 Java 数据模型（`ResumeContracts`、`ApiResponse`、`PageQuery`）、
//   跨模块进程内业务契约接口（`ResumeModuleApi`、`VisitorModuleApi`）、标准错误码与业务异常（`ErrorCode`、`BusinessException`）
//   以及操作审计注解（`@AuditLog`）。
//   它本身只引入最轻量的注解规范包，不引入任何 Spring 依赖，也不引入数据库或网络实现库。
// - 【规则级别】《架构取舍》 严禁在本模块引入 `org.springframework.*`，确保这组契约和异常类
//   可以零负担地被所有业务模块、定时批处理任务或测试工具直接复用。
// - 【对比学习】本模块与前端纯 Dart 共享包 `da_pkg_common`（不依赖 Flutter 界面框架）采用了完全相同的分层思路。
// - 【调用链路】
//   * 顶部显式领取 `me.eneisyou.put-tool`（Java 25 基础）与 `me.eneisyou.put-lint`（Spotless/SpotBugs/JaCoCo）；
//   * 依赖来源：从根目录 `gradle/libs.versions.toml` 版本目录读取依赖版本号；
//   * 被依赖方：`sp_lib_config`、全部 8 个 `sp_svc_*` 业务域实现库以及双总装入口（`sp_app_flsp_mybatis` / `sp_app_flsp_jpa`）都会引入本模块。
// ==============================================================================

plugins {
    id("me.eneisyou.put-tool")
    id("me.eneisyou.put-lint")
}

dependencies {
    // --------------------------------------------------------------------------
    // 【分区】对外公开的编译期依赖（api 作用域）
    // --------------------------------------------------------------------------
    // 【作用与原理】这里使用 `api(...)` 而不是 `implementation(...)`，是因为本模块对外公开的类签名上
    //   直接贴了 `@JsonProperty`、`@JsonInclude`、`@JsonFormat` 和 `@Min`/`@Max` 等注解。
    //   当上游业务模块编译自己的代码并引用本模块的类时，编译器也需要看懂这些注解的类型定义；
    //   `api`（由 `me.eneisyou.put-tool` 启用的 `java-library` 插件提供）会把它们自动传递给所有下游模块的编译期类路径。
    // 【规则级别】《工程规范》 只要公共库对外公开的类、接口或方法签名里出现了第三方库的类型或注解，就应该用 `api` 声明。
    // 1. Jackson 注解定义包（仅包含注解本身，不包含序列化引擎）：用于 `ApiResponse` 与 `ResumeContracts` 声明 JSON 字段名与日期格式。
    api(libs.jackson.annotations)
    // 2. Jakarta 参数校验规范注解包（仅包含 `@Min`/`@Max` 等注解，不包含校验引擎实现）：用于 `PageQuery` 声明分页边界规则。
    api(libs.jakarta.validation.api)

    // --------------------------------------------------------------------------
    // 【分区】仅在单元测试阶段生效的依赖（testImplementation 作用域）
    // --------------------------------------------------------------------------
    // 【作用与原理】引入 JUnit 5 测试框架 API，只用来编写和运行本模块的纯 Java 单元测试，不会被打包进对外发布的主 Jar 包。
    // 【依赖来源】对应的测试启动器 `junit-platform-launcher` 已由 `me.eneisyou.put-tool` 统一配置。
    testImplementation(libs.junit.jupiter)
}
