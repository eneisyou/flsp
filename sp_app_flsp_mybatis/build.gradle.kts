// ==============================================================================
// 【文件定位】MyBatis 路线模块化单体静态总装入口构建脚本（sp_app_flsp_mybatis/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端模块化单体总装入口层（全仓仅有的 2 个可执行入口之一，负责构建无状态 OCI 镜像
//   sp-app-flsp-mybatis，由 .github/workflows/sit.yaml 推送 GHCR，再由 .github/workflows/uat.yaml
//   同步至 GCP Artifact Registry 并部署到 GCP Cloud Run 同名服务 sp-app-flsp-mybatis）。
// - 【作用与原理】
//   采用 100% 显式、静态的依赖清单固定装配 4 个 MyBatis / 虚拟线程 / Vendor 业务域实现库，
//   在编译期就能确定唯一的 Bean 图谱，便于 Spring AOT 预处理（:sp_app_flsp_mybatis:processAot）与
//   GraalVM Native Image 构建：
//   1. sp_svc_resume_mybatis（简历域 · 纯 MyBatis 4.0.1 显式 SQL + CAS 乐观锁）；
//   2. sp_svc_visitor_mybatis（访客域 · 纯 MyBatis 4.0.1 原子 SQL + REQUIRES_NEW 审计日志）；
//   3. sp_svc_twin_vt（AI 数字分身域 · Java 25 虚拟线程 + ScopedValue + Spring 7 原生容错 + R4J 断路器补位）；
//   4. sp_svc_admin_vendor（管理后台 SSR 域 · Thymeleaf + Tailwind v4 + 本地 HTMX + Alpine.js）。
// - 【依赖来源】
//   * 根目录 settings.gradle.kts 通过 include("sp_app_flsp_mybatis") 注册本模块；
//   * 顶部显式领取 4 张约定插件卡（定义在 gradle/build-logic/src/main/kotlin/me.eneisyou.*.gradle.kts），
//     特别是 me.eneisyou.sit-build 仅为 2 个总装入口领取，负责接入 Spring Boot、GraalVM Native、
//     Actuator、Springdoc Swagger UI 与 bootBuildImage（Cloud Native Buildpacks）；
//   * 共享 @Order(1) REST API 安全过滤链由 sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java
//     根据本模块 src/main/resources/application.yaml 中的 me.eneisyou.sp-lib-config.monolith-security.enabled: true 自动激活；
//   * 全部依赖版本号统一收口在 gradle/libs.versions.toml，通过类型安全访问器 libs.* 引用。
// ==============================================================================

// 领取后端可执行单体总装入口所需的全部 4 张 Gradle 约定插件卡
plugins {
    // 领取 gradle/build-logic/src/main/kotlin/me.eneisyou.put-tool.gradle.kts：
    // 统一设置 Java 25 工具链、Spring Boot BOM、Lombok、-parameters、默认引入 :ja_lib_common 与 :sp_lib_config 以及 JUnit 5
    id("me.eneisyou.put-tool")
    // 领取 gradle/build-logic/src/main/kotlin/me.eneisyou.put-lint.gradle.kts：
    // 统一接入 Spotless 格式校验、SpotBugs 静态缺陷扫描（排除清单 config/spotbugs/exclude.xml）与 JaCoCo（行覆盖率下限 50%）
    id("me.eneisyou.put-lint")
    // 领取 gradle/build-logic/src/main/kotlin/me.eneisyou.sit-test.gradle.kts：
    // 注册独立 integrationTest 套件（运行 src/integrationTest/java/.../MybatisMonolithFullStackIT.java）
    id("me.eneisyou.sit-test")
    // 领取 gradle/build-logic/src/main/kotlin/me.eneisyou.sit-build.gradle.kts（仅 2 个总装入口可用）：
    // 启用 Spring Boot bootJar / bootRun / processAot / bootBuildImage、GraalVM Native 插件、Actuator 与 Springdoc Swagger UI
    id("me.eneisyou.sit-build")
}

// 声明本总装入口装配的 4 个业务域子项目及单体运行期基础设施依赖
dependencies {
    // ==========================================================================
    // 【分区】一、静态装配 4 个 MyBatis / VT / Vendor 业务域库（同进程零 HTTP 回环直调）
    // ==========================================================================
    // 装入简历域 MyBatis 实现库：提供 ResumeModuleApi 实现类 ResumeMybatisService 与 /api/v1/resume/** 控制器
    implementation(project(":sp_svc_resume_mybatis"))
    // 装入访客域 MyBatis 实现库：提供 VisitorModuleApi 实现类 VisitorService、/api/v1/visitor/** 与 /internal/events/visitor-invite
    implementation(project(":sp_svc_visitor_mybatis"))
    // 装入 AI 数字分身域虚拟线程实现库：提供 /api/v1/twin/chat 控制器并同进程直调上述两个契约接口
    implementation(project(":sp_svc_twin_vt"))
    // 装入管理后台 Vendor SSR 实现库：提供 @Order(2) AdminSecurityConfig、/admin/** 控制器与 Tailwind/HTMX/Alpine 模板
    implementation(project(":sp_svc_admin_vendor"))

    // ==========================================================================
    // 【分区】二、Web MVC、Spring Security 7 与云托管 Redis（缓存 + AI 会话 + 分布式 Session）
    // ==========================================================================
    // 显式引入 Servlet Web MVC 启动器（内嵌 Tomcat），承载全部 REST API 与 Thymeleaf SSR 页面
    implementation(libs.spring.boot.starter.webmvc)
    // 显式引入 Spring Security 7，确保 @Order(1) REST 安全链与 @Order(2) 管理台表单安全链共同编排生效
    implementation(libs.spring.boot.starter.security)
    // 引入 Spring Data Redis 客户端（Lettuce），统一支撑简历声明式缓存（flsp:cache:*）与 AI 对话快照（twin:session:*）
    implementation(libs.spring.boot.starter.data.redis)
    // 引入 Spring Session Data Redis，把有状态管理台登录会话托管到云 Redis（flsp:session:*），
    // 使无状态 Cloud Run 多实例扩容或缩容重启后管理员会话不丢失
    implementation(libs.spring.session.data.redis)

    // ==========================================================================
    // 【分区】三、数据库 JDBC 驱动（生产与 ITb 用 PostgreSQL 17，PUT 零容器单测用 H2）
    // ==========================================================================
    // 仅在运行期加载 PostgreSQL JDBC 驱动（生产直连 GCP Cloud SQL PostgreSQL 17；SIT 连临时 PG 17 容器）
    runtimeOnly(libs.postgresql)
    // 仅在单元测试运行期加载 H2 内存库驱动，供 src/test/resources/application-test.yaml 的 PostgreSQL 兼容模式使用
    testRuntimeOnly(libs.h2)

    // ==========================================================================
    // 【分区】四、分层自动化测试依赖（PUT 零容器总装单测 ↔ SIT ITb 真容器全栈测试）
    // ==========================================================================
    // Spring Boot 4 独立 WebMVC 测试包（MockMvc），供 src/test/.../MybatisMonolithWiringTest.java 验证双安全链与路由
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // Spring Security 测试扩展（httpBasic()、@WithMockUser、csrf()），支撑权限与表单登录断言
    testImplementation(libs.spring.security.test)

    // 仅在 integrationTest 源码集引入 Testcontainers 全套依赖，避免污染生产镜像与零容器 PUT 单测：
    // 1. Spring Boot Testcontainers 集成（提供 @ServiceConnection 自动注入容器 JDBC 连接串）
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    // 2. Testcontainers 核心库（供 MybatisMonolithFullStackIT 使用 GenericContainer 拉起 redis:7-alpine）
    "integrationTestImplementation"(libs.testcontainers.core)
    // 3. Testcontainers JUnit 5 扩展（提供 @Testcontainers 与 @Container 生命周期托管）
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
    // 4. Testcontainers PostgreSQL 模块（提供 PostgreSQLContainer 拉起 postgres:17-alpine）
    "integrationTestImplementation"(libs.testcontainers.postgresql)
}
