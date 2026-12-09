// ==============================================================================
// 【文件定位】Gradle 9 多模块工程初始化入口（settings.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：仓库根目录 -> 后端构建初始化阶段（在 Gradle 解析任何 build.gradle.kts 之前率先执行）。
// - 【作用与原理】
//   负责决定整个后端多模块工程的 4 件核心事情：
//   1. 声明根工程逻辑名称；
//   2. 指定 Gradle 插件（`pluginManagement`）从哪些仓库下载；
//   3. 统一管控全部 10 个后端子模块的第三方与私有依赖（`dependencyResolutionManagement`）从哪些仓库拉取；
//   4. 登记平铺在根目录下的全部 10 个后端子模块（`include(...)`）。
// - 【调用链路】
//   * 自动关联 `gradle/libs.versions.toml`（Gradle 会按固定路径自动加载统一版本目录）；
//   * 决定根目录 `build.gradle.kts` 中 `subprojects { ... }` 与 `sp_svc_*` 过滤器作用于哪 10 个后端模块；
//   * 与前端根目录 `pubspec.yaml`（Dart Pub Workspaces）职责完全对应，共同组成“根目录不放业务代码 + 15 模块平铺”的双栈 Monorepo。
// ==============================================================================

// 【作用与原理】定义整个多模块工程的逻辑名称（全仓唯一保留仓库名 `"flsp"` 的配置文件）。
//   业务 Java 包名（`me.eneisyou.<module>`）、Spring 配置前缀以及容器镜像名都与仓库名解耦，
//   在长期坚持 Monorepo 多模块开发的同时，也确保通用模块需要对外单独发布或跨项目复用时完全不用改名。
// 【规则级别】[工程规范] 如果不显式写明，Gradle 默认拿文件夹名当工程名；CI 临时目录名变动时会破坏构建缓存。
rootProject.name = "flsp"

// ==============================================================================
// 【分区】阶段一：Gradle 插件下载仓库配置（pluginManagement）
// ------------------------------------------------------------------------------
// 【作用与原理】配置 Gradle 插件（如 Spring Boot、GraalVM Native 以及未来自研私有插件）的来源。
// 【规则级别】[框架强制] `pluginManagement` 必须写在 `settings.gradle.kts` 顶部（仅次于 `rootProject.name`）。
//
// 【对比学习】自研私有 Gradle 插件（`sp_plg_xxx` / `ja_plg_xxx`）如何接入 GitHub Packages (Maven)？
// 1. 哪些模块适合单独发布到 GitHub Packages (Maven) 供跨项目复用？
//    - Java / Spring 共享类库（`ja_lib_common`、`sp_lib_config`）和自定义 Gradle 插件（`ja_plg_xxx`、`sp_plg_xxx`）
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
//    - GitHub Actions CI：无需手动填个人令牌，直接读取系统自动提供的 `GITHUB_ACTOR` 与 `GITHUB_TOKEN`。
// ==============================================================================
pluginManagement {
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
// 【分区】阶段二：全部 10 个子模块的依赖下载源统一管控（dependencyResolutionManagement）
// ------------------------------------------------------------------------------
// 【作用与原理】在这里统一声明所有后端子模块允许使用的 Maven 仓库；
//   `FAIL_ON_PROJECT_REPOS` 强制禁止任意子模块在自己的 `build.gradle.kts` 里私自加 `repositories {}`，
//   保证依赖来源清晰可控、符合企业供应链安全要求。
// 【规则级别】[工程规范] 多模块仓库一律在根目录集中声明依赖源。
//
// 【对比学习】Monorepo 内部源码直连 vs 从 GitHub Packages 引入已发布私有库的标准写法对照：
// - 本仓库长期坚持 Monorepo + 多模块协同开发（适配统一 GitHub Actions CI/CD 流水线）：
//   `ja_lib_common` 和 `sp_lib_config` 直接作为平铺子模块通过下方 `include(...)` 纳入构建，
//   8 个微服务用 `implementation(project(":ja_lib_common"))` 源码直连，改一行 DTO 立刻生效，无需反复发版；
//   因此下方两个 GitHub Packages 仓库块默认保持注释参考态。
// - 当需要将 `ja_lib_common` / `sp_lib_config` 单独发布到 GitHub Packages 供外部项目复用，或在本仓库接入外部私有库时：
//   1. 启用 `build.gradle.kts` 中的 `maven-publish` 发布对应公共库 JAR 到 GitHub Packages
//      （注意：GitHub Packages 里的正式版如 `0.1.0` 发布后不可覆盖，开发期可用 `0.1.0-SNAPSHOT` 允许覆盖）；
//   2. 在消费方项目的 `settings.gradle.kts` 中配置下方对应 `maven { ... }` 块并精准限定 `includeModule(...)`；
//   3. 消费方依赖写法为 `implementation("me.eneisyou:ja_lib_common:0.1.0")`；
//   4. 切记：`sp_svc_*` 微服务最终打包成容器镜像推到 GHCR 或云镜像仓，不作为 Maven 库被其他项目依赖。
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
// 【分区】阶段三：注册平铺在根目录下的全部 10 个后端子模块（include）
// ------------------------------------------------------------------------------
// 【作用与原理】命名按「技术栈前缀 + 角色前缀 + 业务与路线名」统一规范（ja_=纯Java，sp_=Spring，lib_=公共库，svc_=微服务）。
//   不套 `backend/` 中间目录，既让 Gradle 命令极短（如 `:sp_svc_resume_jpa:bootRun`），又让模块名和目录名完全一致。
// 【规则级别】[框架强制] 只有写进 `include(...)` 的目录才会被 Gradle 识别为子工程并应用根目录 `build.gradle.kts` 的规则。
// ==============================================================================
include(
    "ja_lib_common",          // 纯 Java 25 公共数据模型与异常库（不依赖 Spring，与前端 da_pkg_common 对称）
    "sp_lib_config",          // Spring Boot 4 多 @AutoConfiguration 自动配置公共库
    "sp_svc_resume_jpa",      // 简历与作品集服务 · 纯 Spring Data JPA 路线（端口 ${PORT:8081}，@Version 乐观锁 + JPQL 聚合 + Spring Cache）
    "sp_svc_resume_mybatis",  // 简历与作品集服务 · 纯 MyBatis 4.0.1 路线（端口 ${PORT:8181}，手写 CAS SQL 乐观锁 + 动态 SQL + Spring Cache）
    "sp_svc_visitor_jpa",     // 访客互动服务 · 纯 JPA + Java 25 虚拟线程 + 事务全景路线（端口 ${PORT:8082}，REQUIRES_NEW + AFTER_COMMIT + CloudEvents HTTP Push）
    "sp_svc_visitor_mybatis", // 访客互动服务 · 纯 MyBatis + Java 25 虚拟线程 + 事务全景路线（端口 ${PORT:8182}，原子点赞 SQL + REQUIRES_NEW + CloudEvents HTTP Push）
    "sp_svc_twin_r4j",        // AI 数字分身服务 · 传统稳健 Resilience4j 全套路线（端口 ${PORT:8083}，平台线程 + StringRedisTemplate + Spring AI 2.0）
    "sp_svc_twin_vt",         // AI 数字分身服务 · Java 25 虚拟线程 + Spring 7 推荐路线（端口 ${PORT:8183}，ScopedValue + @Retryable/@ConcurrencyLimit + Resilience4j 熔断）
    "sp_svc_admin_vendor",    // 个人管理后台 · Tailwind v4 独立 CLI + 本地静态 HTMX/Alpine 路线（端口 ${PORT:8084}，按业务拆分模板 + Spring Security 7）
    "sp_svc_admin_vanilla"    // 个人管理后台 · 纯原生模块化 CSS + 原生 ES JS 路线（端口 ${PORT:8184}，对称业务模板 + Spring Security 7）
)
