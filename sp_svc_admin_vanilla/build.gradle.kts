// ==============================================================================
// 【文件定位】纯原生 SSR 管理后台业务域模块构建脚本（sp_svc_admin_vanilla/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端管理后台 SSR 域实现库（采用 java-library 插件，静态装入
//   sp_app_flsp_jpa/build.gradle.kts 产出的单体镜像，本模块绝不单独打包或推送 Docker 镜像）。
// - 【作用与原理】
//   声明本模块编译与独立测试所需的全部 Spring Boot 4 / Thymeleaf / Spring Security 7 依赖：
//   不引入任何第三方前端框架（无 Tailwind / HTMX / Alpine）与前端构建步骤，完全依托浏览器原生的
//   CSS 自定义属性（base.css / layout.css / components.css）、原生 ES JavaScript fetch()
//   与 HTML5 <dialog> 弹窗完成管理台页面与交互；所有业务数据读写一律通过同进程接口
//   ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/api/ResumeModuleApi.java 与
//   ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/api/VisitorModuleApi.java 直接调用，
//   不发回环 HTTP 请求。
// - 【依赖来源】
//   * 根目录 settings.gradle.kts 通过 include("sp_svc_admin_vanilla") 把本脚本注册为 Gradle 子工程；
//   * 版本目录全部定义在 gradle/libs.versions.toml，通过类型安全访问器 libs.* 引用；
//   * 三个约定插件定义在 gradle/build-logic/src/main/kotlin/me.eneisyou.{put-tool,put-lint,sit-test}.gradle.kts；
//   * 由总装入口 sp_app_flsp_jpa/build.gradle.kts 通过 implementation(project(":sp_svc_admin_vanilla"))
//     装入 JPA 路线无状态单体镜像 sp-app-flsp-jpa（部署至阿里云函数计算 FC 3.0）。
// - 【对比学习】
//   对比 sp_svc_admin_vendor/build.gradle.kts（装入 sp_app_flsp_mybatis），两边声明的 Java 依赖完全一致，
//   唯一区别在前端静态资产路线：Vendor 路线在构建期或离线使用 Tailwind Standalone CLI 预编译
//   tailwind.css 并本地内置 htmx.min.js / alpine.min.js；本模块彻底保持纯原生零编译。
// ==============================================================================

// 领取后端业务库标配的 3 张 Gradle 约定插件卡（因为本模块不单独出镜像，所以不领取 me.eneisyou.sit-build）
plugins {
    // 领取 gradle/build-logic/src/main/kotlin/me.eneisyou.put-tool.gradle.kts：
    // 自动配置 Java 25 工具链、java-library 插件、Spring Boot BOM、Lombok、-parameters 编译选项、
    // 默认引入 :ja_lib_common 与 :sp_lib_config 以及 JUnit 5 测试平台
    id("me.eneisyou.put-tool")
    // 领取 gradle/build-logic/src/main/kotlin/me.eneisyou.put-lint.gradle.kts：
    // 自动配置 Spotless 代码格式校验、SpotBugs 静态缺陷扫描（排除规则在 config/spotbugs/exclude.xml）
    // 以及 JaCoCo 覆盖率统计（行覆盖率下限 50%）
    id("me.eneisyou.put-lint")
    // 领取 gradle/build-logic/src/main/kotlin/me.eneisyou.sit-test.gradle.kts：
    // 基于 Gradle 9 jvm-test-suite 注册独立的 integrationTest 源码集与任务，并透传 APP_URL 环境变量
    // 供 src/integrationTest/java/.../AdminVanillaPlaywrightIT.java 访问运行中的真实容器
    id("me.eneisyou.sit-test")
}

// 声明本模块除 put-tool 默认提供的基础依赖外额外需要的 Web / 模板 / 安全 / 测试依赖
dependencies {
    // ==========================================================================
    // 【分区】一、Web MVC 与表单参数校验依赖
    // ==========================================================================
    // 引入 Spring Boot 4 传统 Servlet Web MVC 启动器（内含 DispatcherServlet、@Controller、视图解析器等），
    // 为本模块 4 个管理台控制器（controller/*.java）提供 HTTP 路由与模型绑定能力
    implementation(libs.spring.boot.starter.webmvc)
    // 引入 Jakarta Bean Validation（Hibernate Validator 实现），
    // 让 dto/ProfileForm.java 与 dto/ProjectForm.java 上的 @NotBlank / @Size / @Pattern / @Email 生效
    implementation(libs.spring.boot.starter.validation)

    // ==========================================================================
    // 【分区】二、Thymeleaf 服务端模板渲染生态（纯原生 HTML/CSS/JS，零前端构建步骤）
    // ==========================================================================
    // 引入 Thymeleaf 3 服务端模板引擎与 Spring MVC 视图解析自动装配，
    // 负责渲染 src/main/resources/templates/** 下 13 份 HTML 模板，并在 th:action 表单内自动写入隐藏 _csrf 字段
    implementation(libs.spring.boot.starter.thymeleaf)
    // 引入 Thymeleaf Layout Dialect 布局方言，支持 templates/common/layout.html 作为全站母版，
    // 让各业务子页用 layout:decorate="~{common/layout}" 与 layout:fragment="content" 复用导航与原生 <dialog>
    implementation(libs.thymeleaf.layout.dialect)
    // 引入 Thymeleaf Spring Security 扩展方言（xmlns:sec），
    // 让 templates/common/navbar.html 能使用 sec:authorize="isAuthenticated()" 与 sec:authentication="name"
    implementation(libs.thymeleaf.extras.springsecurity)

    // ==========================================================================
    // 【分区】三、Spring Security 7 身份认证与 CSRF 防护
    // ==========================================================================
    // 引入 Spring Security 7 完整过滤器链与认证授权框架，
    // 支撑 config/AdminSecurityConfig.java 注册 @Order(2) 管理台安全过滤链、BCrypt 哈希与表单登录退出流程
    implementation(libs.spring.boot.starter.security)

    // ==========================================================================
    // 【分区】四、分层自动化测试依赖（src/test 安全切片 ↔ src/integrationTest Playwright 真实浏览器）
    // ==========================================================================
    // 引入 Spring Boot 4 拆分出的独立 WebMVC 测试支持包（含 MockMvc 与 @WebMvcTest 相关支撑），
    // 供 src/test/java/.../AdminVanillaSecurityTest.java 在不启动真实网络端口的情况下测试控制层与模板渲染
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // 引入 Spring Security 测试扩展（提供 SecurityMockMvcRequestPostProcessors.csrf() 与 @WithMockUser），
    // 供 AdminVanillaSecurityTest 模拟匿名访客、普通 USER 角色、ADMIN 角色及 CSRF 合法/缺失场景
    testImplementation(libs.spring.security.test)

    // 仅在 integrationTest 源码集（src/integrationTest/java）引入 Playwright for Java 驱动，
    // 不污染生产编译类路径与单元测试类路径；Chromium 浏览器二进制由根目录任务
    // ./gradlew :installPlaywrightChromium（定义在 gradle/build-logic/.../me.eneisyou.uat-tool.gradle.kts）统一安装
    "integrationTestImplementation"(libs.playwright)
}
