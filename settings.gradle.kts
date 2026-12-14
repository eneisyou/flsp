// ==============================================================================
// 【文件定位】Gradle 9 多模块工程初始化配置文件（settings.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：仓库根目录 -> Gradle 构建立项初始化阶段（在解析任何 build.gradle.kts 之前率先执行）。
// - 【作用与原理】
//   本文件在 Gradle 启动后最先运行，专门决定整个后端工程的 4 项基础边界：
//   1. 指定根工程的固定名称（rootProject.name = "flsp"）；
//   2. 通过 pluginManagement 挂载本地约定插件工程 gradle/build-logic，并配置外部 Gradle 插件下载仓库；
//   3. 通过 dependencyResolutionManagement 集中管控全部 12 个后端子模块的第三方依赖下载仓库，禁止子模块私自添加仓库；
//   4. 通过 include(...) 注册平铺在仓库根目录下的全部 12 个后端子模块（2 个公共库 + 8 个业务域库 + 2 个静态单体启动入口）。
// - 【多对多关联文件】
//   * 自动配套读取：
//     - gradle.properties（Gradle 引擎内存、并行与缓存参数，在读取本文件前先由 Gradle 启动器加载）
//     - gradle/libs.versions.toml（全后端统一版本目录，Gradle 按固定路径自动发现，无需在本文件手动声明）
//   * 向下挂载的本地插件工程：
//     - gradle/build-logic/settings.gradle.kts 与 gradle/build-logic/build.gradle.kts
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.{put-tool,put-lint,sit-test,sit-build,uat-tool}.gradle.kts
//   * 向下驱动的根构建脚本与 12 个子模块构建脚本：
//     - build.gradle.kts（根工程）以及下方 include(...) 列出的 12 个目录内的 build.gradle.kts
//   * 与另外两条技术栈根配置的对称关系：
//     - 前端工作区入口：pubspec.yaml（管理 5 个 Dart/Flutter 包）
//     - Python 工作区入口：pyproject.toml（管理 3 个 uv Python 子项目）
//     三份根文件共同构成「根目录不放业务源码、20 个子模块平铺在根目录」的三栈 Monorepo 结构。
// ==============================================================================

// 作用：显式指定整个 Gradle 工程的逻辑名称为 "flsp"。
// 目的与原因：如果不写这行，Gradle 默认把当前所在文件夹的名字当作工程名；在 GitHub Actions 或不同开发者的电脑上，
// 如果克隆目录不叫 flsp，工程名变化会导致 Gradle 本地/远程构建缓存键失效。
// 注意：全仓只有本文件保留仓库名 "flsp"；Java 包名（me.eneisyou.*）、插件 ID（me.eneisyou.*）和容器镜像名均不绑定仓库名。
// 【规则级别】《工程规范》
rootProject.name = "flsp"

// ==============================================================================
// 【分区】一、本地约定插件工程与外部 Gradle 插件仓库配置（pluginManagement）
// ------------------------------------------------------------------------------
// 【作用与原理】
//   pluginManagement 块专门告诉 Gradle：当任意 build.gradle.kts 的 plugins { id("...") } 声明插件时，
//   应该去哪里查找和编译这些插件代码。
// 【规则级别】《框架强制》 pluginManagement 块必须写在 settings.gradle.kts 文件顶部（只允许排在 rootProject.name 之后），
//   否则 Gradle Kotlin DSL 编译直接报错。
//
// 【对比学习】如果需要把通用插件或公共 Java 库单独发布到 GitHub Packages (Maven) 供外部项目复用：
//   1. Java / Spring 公共类库（ja_lib_common、sp_lib_config）和自定义 Gradle 插件（gradle/build-logic）
//      打包产物本质都是标准 Maven JAR + POM 文件，即使本仓库长期采用 Monorepo，也可按需单独发布到 GitHub Packages；
//   2. Dart / Flutter 包（da_pkg_common、fl_pkg_widget）不能发布到 GitHub Packages，因为 GitHub Packages 尚未支持 Dart Pub 协议；
//      如需对外分发私有 Dart 包，使用「Git URL + 固定 Git Tag（可配合 path 指定子目录）」，参考 fl_pkg_widget/pubspec.yaml；
//   3. GitHub Packages 按仓库隔离地址（https://maven.pkg.github.com/<OWNER>/<REPOSITORY>），因此每接入一个外部仓库
//      都需要单独写一个 maven {} 块，并加 content { includeGroup(...) } 限定只查询本组织坐标，避免把公共插件请求误发过去报 401；
//   4. 即使目标是公开仓库，从 GitHub Packages 拉取也必须提供认证 Token（本地放 ~/.gradle/gradle.properties 的 gpr.user/gpr.key，
//      不要提交到 Git；GitHub Actions 直接读取环境变量 GITHUB_ACTOR 与 GITHUB_TOKEN）。
// ==============================================================================
pluginManagement {
    // 作用：把本地子工程 gradle/build-logic 作为 Gradle 9 复合构建（Composite Build）纳入插件解析链。
    // 效果：根目录 build.gradle.kts 和 12 个后端子模块的 build.gradle.kts 可以直接在 plugins {} 里写
    //   id("me.eneisyou.put-tool")、id("me.eneisyou.put-lint")、id("me.eneisyou.sit-test")、
    //   id("me.eneisyou.sit-build")、id("me.eneisyou.uat-tool")，且修改某张插件只令使用它的模块失效缓存。
    // 指向文件：gradle/build-logic/settings.gradle.kts、gradle/build-logic/build.gradle.kts
    includeBuild("gradle/build-logic")

    // 作用：声明查找外部 Gradle 插件（如 Spring Boot、Spotless、SpotBugs、GraalVM 插件）的远程仓库列表，按先后顺序尝试。
    repositories {
        // 作用：启用 Gradle 官方插件门户（https://plugins.gradle.org），大多数社区与官方 Gradle 插件托管于此。
        // 读取方：gradle/build-logic/build.gradle.kts 解析 gradle/libs.versions.toml 中 [plugins] 定义的插件 JAR 时会访问此仓库。
        gradlePluginPortal()
        // 作用：补充启用 Maven Central 中央仓库，兜底拉取只发布在 Maven Central 的企业插件及其传递依赖。
        mavenCentral()

        // ----------------------------------------------------------------------
        // 【分区】注释态参考模板：外部私有 Spring 约定插件仓 sp_plg_xxx（需要接入外部已发布插件时取消注释）
        // 使用方式：替换 URL 末尾仓库名 -> 在 ~/.gradle/gradle.properties 配好 gpr.user/gpr.key -> 取消注释即可引用。
        // ----------------------------------------------------------------------
        /*
        maven {
            name = "GitHubPackagesPluginSp"
            url = uri("https://maven.pkg.github.com/eneisyou/sp_plg_xxx")
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            }
            content {
                includeGroup("me.eneisyou")
            }
        }
        */

        // ----------------------------------------------------------------------
        // 【分区】注释态参考模板：外部私有纯 Java 规范插件仓 ja_plg_xxx（需要接入外部已发布插件时取消注释）
        // ----------------------------------------------------------------------
        /*
        maven {
            name = "GitHubPackagesPluginJa"
            url = uri("https://maven.pkg.github.com/eneisyou/ja_plg_xxx")
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            }
            content {
                includeGroup("me.eneisyou")
            }
        }
        */
    }
}

// ==============================================================================
// 【分区】二、全部 12 个后端子模块的依赖下载仓库统一管控（dependencyResolutionManagement）
// ------------------------------------------------------------------------------
// 【作用与原理】
//   集中定义全部 12 个后端子模块（及 gradle/libs.versions.toml 中的全部第三方依赖）允许从哪些仓库下载 JAR 包。
//   与 pluginManagement 的区别：
//   - pluginManagement 管的是“构建插件本身”从哪下；
//   - dependencyResolutionManagement 管的是“业务代码与测试代码用到的依赖库”从哪下。
//
// 【对比学习】Monorepo 源码直连 vs 从 GitHub Packages 引入已发布私有库：
//   - 当前仓库采用 Monorepo + 双静态模块化单体：ja_lib_common 与 sp_lib_config 通过下方 include(...) 纳入同一工程，
//     下游模块使用 implementation(project(":ja_lib_common")) 直接编译源码，修改 DTO 或契约接口立即生效；
//   - 若未来需要把 ja_lib_common / sp_lib_config 发布到 GitHub Packages 供外部项目复用，先取消 build.gradle.kts 中
//     maven-publish 模板注释发布制品，再在消费方工程取消下方 maven {} 注释并改为 implementation("me.eneisyou:ja_lib_common:0.1.0")。
// ==============================================================================
dependencyResolutionManagement {
    // 作用：设置仓库模式为 FAIL_ON_PROJECT_REPOS，强制禁止任意子模块在自己的 build.gradle.kts 中单独写 repositories {}。
    // 目的：避免不同子模块各自偷偷引入不受控的第三方仓库，确保依赖来源统一审计、减少重复网络查询。
    // 【规则级别】《工程规范》
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)

    // 作用：配置全部 12 个后端子模块共享的依赖下载源列表，按声明顺序查找。
    repositories {
        // 作用：优先查找本机 ~/.m2/repository 本地 Maven 仓库，方便调试执行 ./gradlew publishToMavenLocal 后产出的本地测试包。
        mavenLocal()
        // 作用：主依赖仓库 Maven Central，提供 Spring Boot 4.2、Spring AI 2.0.3、MyBatis 4.0.1、Resilience4j 2.4、PostgreSQL 驱动等正式版依赖。
        mavenCentral()
        // 作用：补充配置 Spring 官方里程碑仓库，用于在需要验证 Spring 生态前瞻里程碑版本时解析依赖。
        maven {
            // 仓库逻辑名称，用于 Gradle 构建日志和依赖解析报告中标识来源。
            name = "SpringMilestones"
            // 仓库 HTTPS 根地址，通过 uri(...) 转为 java.net.URI 对象。
            url = uri("https://repo.spring.io/milestone")
        }

        // ----------------------------------------------------------------------
        // 【分区】注释态参考模板：从 GitHub Packages 引入外部已发布的 ja_lib_common 制品
        // ----------------------------------------------------------------------
        /*
        maven {
            name = "GitHubPackagesJaLibCommon"
            url = uri("https://maven.pkg.github.com/eneisyou/ja_lib_common")
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            }
            content {
                includeModule("me.eneisyou", "ja_lib_common")
            }
        }
        */

        // ----------------------------------------------------------------------
        // 【分区】注释态参考模板：从 GitHub Packages 引入外部已发布的 sp_lib_config 制品
        // ----------------------------------------------------------------------
        /*
        maven {
            name = "GitHubPackagesSpLibConfig"
            url = uri("https://maven.pkg.github.com/eneisyou/sp_lib_config")
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            }
            content {
                includeModule("me.eneisyou", "sp_lib_config")
            }
        }
        */
    }
}

// ==============================================================================
// 【分区】三、注册仓库根目录平铺的全部 12 个后端子模块（include）
// ------------------------------------------------------------------------------
// 【作用与原理】
//   Gradle 只会编译和测试显式写进 include(...) 里的子目录。
//   全部 12 个模块按「技术栈前缀 + 角色前缀 + 业务与技术路线」命名：
//   - ja_lib_* / sp_lib_*（2 个）：公共契约与 Spring 自动装配底座；
//   - sp_svc_*（8 个）：4 个业务域 × 2 条对照路线，全部是 java-library 库，各自独立跑 UT/ITa，不单独产出镜像；
//   - sp_app_flsp_mybatis / sp_app_flsp_jpa（2 个）：双静态模块化单体可执行入口，由 .github/workflows/sit.yaml 构建并验证镜像，
//     由 .github/workflows/uat.yaml 分别部署到 GCP Cloud Run 与阿里云 FC 3.0。
// 【规则级别】《框架强制》 目录名必须与仓库根目录下的实际文件夹名完全一致。
// ==============================================================================
include(
    // 纯 Java 25 公共契约库（零 Spring 依赖）：见 ja_lib_common/build.gradle.kts
    "ja_lib_common",
    // Spring Boot 4.2 自动装配公共基座：见 sp_lib_config/build.gradle.kts
    "sp_lib_config",
    // 简历域实现库（纯 Spring Data JPA 路线，装入 sp_app_flsp_jpa）：见 sp_svc_resume_jpa/build.gradle.kts
    "sp_svc_resume_jpa",
    // 简历域实现库（纯 MyBatis 4.0.1 路线，装入 sp_app_flsp_mybatis）：见 sp_svc_resume_mybatis/build.gradle.kts
    "sp_svc_resume_mybatis",
    // 访客互动域实现库（纯 Spring Data JPA 路线，装入 sp_app_flsp_jpa）：见 sp_svc_visitor_jpa/build.gradle.kts
    "sp_svc_visitor_jpa",
    // 访客互动域实现库（纯 MyBatis 4.0.1 路线，装入 sp_app_flsp_mybatis）：见 sp_svc_visitor_mybatis/build.gradle.kts
    "sp_svc_visitor_mybatis",
    // AI 数字分身域实现库（Resilience4j 四件套路线，装入 sp_app_flsp_jpa）：见 sp_svc_twin_r4j/build.gradle.kts
    "sp_svc_twin_r4j",
    // AI 数字分身域实现库（Java 25 虚拟线程 + Spring 7 原生容错路线，装入 sp_app_flsp_mybatis）：见 sp_svc_twin_vt/build.gradle.kts
    "sp_svc_twin_vt",
    // 管理台 SSR 域实现库（Tailwind v4 + 本地 HTMX/Alpine 路线，装入 sp_app_flsp_mybatis）：见 sp_svc_admin_vendor/build.gradle.kts
    "sp_svc_admin_vendor",
    // 管理台 SSR 域实现库（纯原生 CSS/ES JS 路线，装入 sp_app_flsp_jpa）：见 sp_svc_admin_vanilla/build.gradle.kts
    "sp_svc_admin_vanilla",
    // MyBatis 路线静态模块化单体启动入口（部署 GCP Cloud Run）：见 sp_app_flsp_mybatis/build.gradle.kts
    "sp_app_flsp_mybatis",
    // JPA 路线静态模块化单体启动入口（部署阿里云 FC 3.0）：见 sp_app_flsp_jpa/build.gradle.kts
    "sp_app_flsp_jpa"
)
