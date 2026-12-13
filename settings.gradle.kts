// ==============================================================================
// 【文件定位】Gradle 9 多模块工程初始化入口（settings.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：仓库根目录 -> 后端构建初始化阶段（在 Gradle 解析任何 build.gradle.kts 之前率先执行）。
// - 【作用与原理】
//   负责决定整个后端多模块工程的 4 件核心事情：
//   1. 声明根工程逻辑名称；
//   2. 挂载本地约定插件工程 `gradle/build-logic`（Gradle 9 官方主推 Composite Build，提供 5 张 `me.eneisyou.*` 功能卡）
//      并配置外部 Gradle 插件下载源（`pluginManagement`）；
//   3. 统一管控全部 12 个后端子模块的第三方与私有依赖（`dependencyResolutionManagement`）从哪些仓库拉取；
//   4. 登记平铺在根目录下的全部 12 个后端子模块（2 个公共库 + 8 个业务域库 + 2 个静态模块化单体入口）。
// - 【调用链路】
//   * 自动关联 `gradle/libs.versions.toml`（全后端唯一版本号清单）与 `gradle.properties`（Gradle 9 引擎调优）；
//   * 通过 `includeBuild("gradle/build-logic")` 把 5 张功能卡提供给根目录与 12 个后端子模块显式领取；
//   * 与前端根目录 `pubspec.yaml`（Dart Pub Workspaces）职责完全对应，共同组成“根目录不放业务代码 + 多模块平铺”的双栈 Monorepo。
// ==============================================================================

// 【作用与原理】定义整个多模块工程的逻辑名称（全仓唯一保留仓库名 `"flsp"` 的配置文件）。
//   业务 Java 包名（`me.eneisyou.<module>`）、Gradle 约定插件前缀（`me.eneisyou.*`）及容器镜像名均与仓库名解耦，
//   在长期坚持 Monorepo 多模块开发的同时，也确保通用模块需要对外单独发布或跨项目复用时完全不用改名。
// 【规则级别】《工程规范》 如果不显式写明，Gradle 默认拿文件夹名当工程名；CI 临时目录名变动时会破坏构建缓存。
rootProject.name = "flsp"

// ==============================================================================
// 【分区】阶段一：本地约定插件工程与外部 Gradle 插件仓库配置（pluginManagement）
// ------------------------------------------------------------------------------
// 【作用与原理】
//   1. `includeBuild("gradle/build-logic")` 收纳 5 张独立功能卡（`me.eneisyou.put-tool`、`put-lint`、
//      `sit-test`、`sit-build`、`uat-tool`），改动某张卡只失效真正领取它的模块缓存，不污染仓库根目录；
//   2. 配置外部官方插件源，并保留注释态 GitHub Packages 私有插件仓库参考模板。
// 【规则级别】《框架强制》 `pluginManagement` 必须写在 `settings.gradle.kts` 顶部（仅次于 `rootProject.name`）。
//
// 【对比学习】自研私有 Gradle 插件（`sp_plg_xxx` / `ja_plg_xxx`）如何接入 GitHub Packages (Maven)？
// 1. 哪些模块适合单独发布到 GitHub Packages (Maven) 供跨项目复用？
//    - Java / Spring 共享类库（`ja_lib_common`、`sp_lib_config`）和自定义 Gradle 插件（`gradle/build-logic` 或 `sp_plg_xxx`）
//      本质都是标准的 Maven JAR + POM 文件，即使项目本身长期采用 Monorepo，也可按需单独发布到 GitHub Packages 供外部项目引用。
//    - 注意：Dart / Flutter 包（`da_pkg_common`、`fl_pkg_widget`）不能发到 GitHub Packages，
//      因为 GitHub Packages 尚未支持 Dart Pub 协议；外部项目若需复用私有 Dart 包，通常采用「Git URL + 固定 Git Tag（可配合 path 指定子目录）」，
//      详见 `fl_pkg_widget/pubspec.yaml` 与三套前端应用的 `pubspec.yaml` 注释说明。
// 2. 为什么接入多个外部 GitHub Packages 仓库时需要分别写 `maven { ... }` 块？
//    - GitHub Packages (Maven) 的仓库地址按 GitHub 仓库隔离：`https://maven.pkg.github.com/<OWNER>/<REPOSITORY>`。
//    - 当本仓库需要引入外部已发布的私有插件或组件库时，每个来源仓库都需要单独声明一个 `maven {}` 块，并配上 `content { includeGroup(...) }` 精确分流，
//      避免 Gradle 跑去 GitHub Packages 盲查 Spring 或 Apache 公共库（既拖慢速度又容易报 401）。
// 3. 【避坑提醒】即使是 Public 公开仓库，从 GitHub Packages 下载也必须带 Token！
//    - 这是 GitHub Packages 平台强制规则（不支持匿名拉取）。
//    - 本地开发：把账号和令牌写进 `~/.gradle/gradle.properties`（千万不要提交到 Git！）：
//        gpr.user=eneisyou
//        gpr.key=ghp_你的PersonalAccessToken（至少勾选 read:packages；如需发布再勾选 write:packages）
//    - GitHub Actions：无需手动填个人令牌，直接读取系统自动提供的 `GITHUB_ACTOR` 与 `GITHUB_TOKEN`。
// ==============================================================================
pluginManagement {
    // 挂载 Gradle 9 官方主推的本地约定插件工程（收纳在 gradle/ 下，不占用仓库根目录）
    includeBuild("gradle/build-logic")

    repositories {
        gradlePluginPortal() // 官方 Gradle 插件门户（托管绝大多数官方和社区插件）
        mavenCentral()       // 补充拉取发布在 Maven Central 的企业插件

        // ----------------------------------------------------------------------
        // 【分区】注释态参考模板：外部私有 Spring 约定插件仓 sp_plg_xxx（需要接入已发布插件时取消注释）
        // 操作步骤：
        //   1. 将下方 URL 末尾替换为目标 GitHub Packages 插件仓库名（例如 eneisyou/sp_plg_conventions）；
        //   2. 在 ~/.gradle/gradle.properties 配好 gpr.user 和 gpr.key；
        //   3. 取消注释后即可在 build.gradle.kts 的 plugins {} 里写 `id("me.eneisyou.sp-conventions") version "0.1.0"`。
        // ----------------------------------------------------------------------
        /*
        maven {
            name = "GitHubPackagesPluginSp"
            url = uri("https://maven.pkg.github.com/eneisyou/sp_plg_xxx")
            credentials {
                // 优先读取本地 ~/.gradle/gradle.properties，在 CI 环境中自动读取环境变量
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            }
            content {
                // 只针对 me.eneisyou 组织下的私有插件访问该仓库，避免向公共插件发多余认证请求
                includeGroup("me.eneisyou")
            }
        }
        */

        // ----------------------------------------------------------------------
        // 【分区】注释态参考模板：外部私有纯 Java 代码规范插件仓 ja_plg_xxx（需要接入已发布插件时取消注释）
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
// 【分区】阶段二：全部 12 个子模块的依赖下载源统一管控（dependencyResolutionManagement）
// ------------------------------------------------------------------------------
// 【作用与原理】在这里统一声明所有后端子模块允许使用的 Maven 仓库；
//   `FAIL_ON_PROJECT_REPOS` 强制禁止任意子模块在自己的 `build.gradle.kts` 里私自加 `repositories {}`，
//   保证依赖来源清晰可控、符合企业供应链安全要求。
// 【规则级别】《工程规范》 多模块仓库一律在根目录集中声明依赖源。
//
// 【对比学习】Monorepo 内部源码直连 vs 从 GitHub Packages 引入已发布私有库的标准写法对照：
// - 本仓库长期坚持 Monorepo + 双模块化单体多模块协同开发：
//   `ja_lib_common` 和 `sp_lib_config` 直接作为平铺子模块通过下方 `include(...)` 纳入构建，
//   8 个业务模块（`sp_svc_*`）和 2 个静态总装入口（`sp_app_flsp_mybatis` / `sp_app_flsp_jpa`）用
//   `implementation(project(":ja_lib_common"))` 源码直连，改一行 DTO 立刻生效，无需反复发版；
//   因此下方两个 GitHub Packages 仓库块默认保持注释参考态。
// - 当需要将 `ja_lib_common` / `sp_lib_config` 单独发布到 GitHub Packages 供外部项目复用，或在本仓库接入外部私有库时：
//   1. 启用 `build.gradle.kts` 中的 `maven-publish` 发布对应公共库 JAR 到 GitHub Packages
//      （注意：GitHub Packages 里的正式版如 `0.1.0` 发布后不可覆盖，开发期可用 `0.1.0-SNAPSHOT` 允许覆盖）；
//   2. 在消费方项目的 `settings.gradle.kts` 中配置下方对应 `maven { ... }` 块并精准限定 `includeModule(...)`；
//   3. 消费方依赖写法为 `implementation("me.eneisyou:ja_lib_common:0.1.0")`；
//   4. 切记：最终由 2 个总装入口各自打包为 1 个容器镜像推到 GHCR / 双云，业务域模块不作为外部 Maven 库发布。
// ==============================================================================
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenLocal()   // 允许本地调试 `./gradlew publishToMavenLocal` 写入 ~/.m2 的测试包
        mavenCentral() // 生产稳定版主仓库（Spring Boot 4.2、Spring AI 2.0.3、MyBatis 4.0.1、Resilience4j 2.4 均在此）
        maven {
            name = "SpringMilestones"
            url = uri("https://repo.spring.io/milestone") // 兼容 Spring 生态前瞻里程碑版本仓库
        }

        // ----------------------------------------------------------------------
        // 【分区】注释态参考模板：通过 GitHub Packages 引入已发布的 `ja_lib_common` 私有库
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
                // 只从该仓库拉取 `me.eneisyou:ja_lib_common`，避免对其他库发起无效请求
                includeModule("me.eneisyou", "ja_lib_common")
            }
        }
        */

        // ----------------------------------------------------------------------
        // 【分区】注释态参考模板：通过 GitHub Packages 引入已发布的 `sp_lib_config` 私有库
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
                // 只从该仓库拉取 `me.eneisyou:sp_lib_config`
                includeModule("me.eneisyou", "sp_lib_config")
            }
        }
        */
    }
}

// ==============================================================================
// 【分区】阶段三：注册平铺在根目录下的全部 12 个后端子模块（include）
// ------------------------------------------------------------------------------
// 【作用与原理】命名按「技术栈前缀 + 角色前缀 + 业务与路线名」统一规范：
//   - `ja_lib_*` / `sp_lib_*`（2 个）：纯 Java 与 Spring 公共基础设施库（含跨模块契约接口与可选单体安全链）；
//   - `sp_svc_*`（8 个）：按 4 个业务域 × 2 条技术对照路线拆分的独立业务库（各自可独立跑 UT/ITa，不单独打镜像）；
//   - `sp_app_flsp_mybatis` & `sp_app_flsp_jpa`（2 个）：双静态模块化单体总装入口，分别静态装配 MyBatis 主线与 JPA 对照线，
//     在 `sit.yaml` 中并行打包并验证 2 个无状态容器镜像，在 `uat.yaml` 中分别零重编部署至 GCP Cloud Run 与阿里云 FC 3.0。
// 【规则级别】《框架强制》 只有写进 `include(...)` 的目录才会被 Gradle 识别为子工程。
// ==============================================================================
include(
    "ja_lib_common",          // 纯 Java 25 公共数据模型、跨模块契约接口（ResumeModuleApi / VisitorModuleApi）与异常库
    "sp_lib_config",          // Spring Boot 4 多 @AutoConfiguration 自动配置公共库（统一异常、CORS、审计切面、双云事件、可选单体安全链）
    "sp_svc_resume_jpa",      // 简历与作品集业务库 · 纯 Spring Data JPA 路线（@Version 乐观锁 + JPQL 聚合 + Spring Cache）
    "sp_svc_resume_mybatis",  // 简历与作品集业务库 · 纯 MyBatis 4.0.1 主线（手写 CAS SQL 乐观锁 + 动态 SQL + Spring Cache）
    "sp_svc_visitor_jpa",     // 访客互动业务库 · 纯 JPA 路线（原子更新 + REQUIRES_NEW + AFTER_COMMIT + CloudEvents HTTP Push）
    "sp_svc_visitor_mybatis", // 访客互动业务库 · 纯 MyBatis 4.0.1 主线（原子点赞 SQL + REQUIRES_NEW + CloudEvents HTTP Push）
    "sp_svc_twin_r4j",        // AI 数字分身业务库 · Resilience4j 四件套对照路线（StringRedisTemplate + Spring AI 2.0）
    "sp_svc_twin_vt",         // AI 数字分身业务库 · Java 25 虚拟线程 + Spring 7 主线（ScopedValue + @Retryable/@ConcurrencyLimit + R4j 熔断）
    "sp_svc_admin_vendor",    // 个人管理后台业务库 · Tailwind v4 + 本地静态 HTMX/Alpine 主线（Spring Security 7 + CSRF）
    "sp_svc_admin_vanilla",   // 个人管理后台业务库 · 纯原生模块化 CSS + 原生 ES JS 对照路线（Spring Security 7 + CSRF）
    "sp_app_flsp_mybatis",    // 静态模块化单体总装入口（MyBatis + MyBatis + VT + Vendor，部署 GCP Cloud Run）
    "sp_app_flsp_jpa"         // 静态模块化单体总装入口（JPA + JPA + R4j + Vanilla，部署阿里云 FC 3.0）
)
