// ==============================================================================
// 【L1 文件定位】Gradle 9 多模块工程初始化入口（Initialization Phase）
// ------------------------------------------------------------------------------
// - 职责：在 Gradle 解析任何 build.gradle.kts 之前率先执行，决定：
//   1) 当前仓库的根工程名称；
//   2) Gradle 插件（pluginManagement）从哪些仓库下载；
//   3) 全部子模块的第三方与私有 Maven 依赖（dependencyResolutionManagement）从哪些仓库解析；
//   4) 当前多模块仓库纳管哪些平铺子工程（include）。
// - 上下游引用：
//   * 隐式联动 gradle/libs.versions.toml（Gradle 默认自动加载 Version Catalog）；
//   * 决定根 build.gradle.kts 中 `subprojects { ... }` 与 `sp_svc_*` 过滤器遍历到哪 6 个后端模块；
//   * 与前端根目录 pubspec.yaml（Dart Pub Workspaces）严格对称，共同实现「根目录空壳 +
//     9 模块平铺」的多语言 Monorepo 骨架。
// ==============================================================================

// 【作用】定义整个多模块工程的逻辑名称（全仓唯一保留仓库名 "flsp" 的配置文件）。
// 【原理】业务 Java 包名（me.eneisyou.<module>）、Spring 配置前缀与 Docker 镜像名全部与仓库名解耦，
//         保证任意子模块或微服务容器都可以跨项目独立复用或拆分。
// 【性质】[Gradle 规范] 若不显式设置，Gradle 默认读取当前目录名；在 CI 临时目录名波动时容易导致构建缓存失效。
rootProject.name = "flsp"

// ==============================================================================
// 【L2 阶段一：Gradle 插件解析源（pluginManagement）】
// ------------------------------------------------------------------------------
// 【作用】配置 Gradle 插件（如 Spring Boot、GraalVM Native 以及未来的个人私有 Gradle 插件）的下载源。
// 【性质】[Gradle 强制] pluginManagement 代码块必须写在 settings.gradle.kts 顶部（仅次于 rootProject.name）。
//
// 【教学专栏：sp_plg_xxx / ja_plg_xxx 私有 Gradle 插件如何接入 GitHub Packages (Maven)？】
// 1. 哪些模块可以发到 GitHub Packages (Maven)？
//    - Java / Spring 共享类库（ja_lib_common、sp_lib_config）以及自定义 Gradle 插件（ja_plg_xxx、sp_plg_xxx）
//      产物本质都是标准 Maven JAR + POM（及插件 marker POM），完全原生支持发布到 GitHub Packages (Maven)！
//    - 特别注意：Dart / Flutter 包（da_pkg_common、fl_pkg_widget）不能发到 GitHub Packages，
//      因为 GitHub Packages 尚未支持 Dart Pub 协议；前端私有包采用「独立 GitHub 仓库 + Git Tag」，
//      详见 fl_pkg_widget/pubspec.yaml 与 fl_app_client_{bloc,cubit,riverpod}/pubspec.yaml 中的注释指南。
// 2. 为什么需要为每个独立仓库分别写一个 `maven { ... }` 块？
//    - GitHub Packages (Maven) 的仓库 URL 是按 GitHub 仓库维度隔离的：
//      `https://maven.pkg.github.com/<OWNER>/<REPOSITORY>`。
//    - 未来当每个模块/插件拆分为独立 GitHub 仓库（如 `eneisyou/sp_plg_convention`、`eneisyou/ja_plg_checkstyle`）时，
//      每个目标仓库都需要独立声明一个 `maven {}` 块，并配合 `content { includeGroup(...) }` 精准分流，
//      避免 Gradle 去 GitHub Packages 盲查 Spring/Apache 等公共依赖（既拖慢构建，又容易触发 401）。
// 3. 【踩坑警告】为什么即使是 Public 公开仓库，从 GitHub Packages 下载也必须提供 Token？
//    - 这是 GitHub Packages 平台强制限制（与 Maven Central 不同，不支持匿名拉取）。
//    - 本地开发：在 `~/.gradle/gradle.properties` 中配置（严禁提交到 Git！）：
//        gpr.user=eneisyou
//        gpr.key=ghp_你的PersonalAccessToken（至少勾选 read:packages；若需发布再勾选 write:packages）
//    - GitHub Actions CI：无需手动配置个人 PAT，直接读取系统自动注入的 `GITHUB_ACTOR` 与 `GITHUB_TOKEN`
//      （跨私有仓库拉取时可换用带 `read:packages` 的 Fine-grained PAT / Organization Secret）。
// ==============================================================================
pluginManagement {
    repositories {
        gradlePluginPortal() // 官方 Gradle 插件门户（托管绝大多数社区与官方插件）
        mavenCentral()       // 补充拉取发布在 Maven Central 的企业插件

        // ----------------------------------------------------------------------
        // 【注释态占位：个人 Spring 约定插件仓 sp_plg_xxx（未来拆分独立仓库后取消注释）】
        // 操作步骤：
        //   1) 在 GitHub 创建独立插件仓库（例如 eneisyou/sp_plg_conventions），将下方 URL 末尾替换为其真实仓库名；
        //   2) 在 ~/.gradle/gradle.properties 配好 gpr.user / gpr.key；
        //   3) 取消注释后，即可在 build.gradle.kts 的 plugins {} 中应用 `id("me.eneisyou.sp-conventions") version "0.1.0"`。
        // ----------------------------------------------------------------------
        /*
        maven {
            name = "GitHubPackagesPluginSp"
            url = uri("https://maven.pkg.github.com/eneisyou/sp_plg_xxx")
            credentials {
                // 【作用】优先读本地 ~/.gradle/gradle.properties，CI 环境自动回落到环境变量
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            }
            content {
                // 【性质】[性能与安全规范] 仅 me.eneisyou 组织下的自定义插件才访问该私有仓，其余插件不发送认证请求
                includeGroup("me.eneisyou")
            }
        }
        */

        // ----------------------------------------------------------------------
        // 【注释态占位：个人纯 Java 构建/代码规范插件仓 ja_plg_xxx（未来拆分独立仓库后取消注释）】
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
// 【L2 阶段二：依赖解析源集中管控（dependencyResolutionManagement）】
// ------------------------------------------------------------------------------
// 【作用】集中管控全仓 6 个子模块的依赖下载仓库，杜绝子模块私自引入未知源。
// 【性质】[生产规范] `FAIL_ON_PROJECT_REPOS` 强制禁止任何子模块在自己的 build.gradle.kts 里写 `repositories {}`，
//         保证企业供应链安全（Supply Chain Security）与镜像源治理统一。
//
// 【教学专栏：当前 Monorepo 源码联动 vs 未来拆分独立 GitHub 仓库的无缝切换指南】
// - 当前阶段（Monorepo 单仓开发）：
//   ja_lib_common 与 sp_lib_config 已内置在当前仓库根目录并通过下方 `include(...)` 注册，
//   4 个微服务在 build.gradle.kts 中使用 `implementation(project(":ja_lib_common"))` 直接源码编译联动，
//   改一行公共 DTO 立即生效，无需发版，因此下方 GitHub Packages 仓库块保持注释态。
// - 未来拆仓阶段（一模块一仓库）：
//   1) 为 ja_lib_common、sp_lib_config 分别创建 GitHub 仓库并启用 build.gradle.kts 中的 `maven-publish` 发布 JAR；
//      * 注意：GitHub Packages 中正式版本号（如 0.1.0）一旦发布即不可覆盖（Immutable），重复发布需升级版本号；
//        迭代期可使用 `0.1.0-SNAPSHOT` 允许覆盖。
//   2) 在本文件中取消对应 `maven { ... }` 块的注释，并注释掉下方 `include("ja_lib_common")` / `include("sp_lib_config")`；
//   3) 将微服务里的 `implementation(project(":ja_lib_common"))` 替换为 `implementation("me.eneisyou:ja_lib_common:0.1.0")`；
//   4) 再次确认：`sp_svc_*` 微服务最终构建为容器原生镜像推送到 GHCR / 云镜像仓，绝不作为 Maven 库被依赖。
// ==============================================================================
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenLocal()   // 优先允许本地调试 `./gradlew publishToMavenLocal` 写入 ~/.m2 的预发布包
        mavenCentral() // 生产稳定版统一主源（Spring Boot 4.2、Spring AI 2.0.3、MyBatis 4.0.1、Resilience4j 2.4 均在此）
        maven {
            name = "SpringMilestones"
            url = uri("https://repo.spring.io/milestone") // 兼容 Spring 生态前瞻里程碑版本仓库
        }

        // ----------------------------------------------------------------------
        // 【注释态占位：ja_lib_common 独立仓库的 GitHub Packages Maven 源】
        // 说明：当前 ja_lib_common 已内置于本 Monorepo；未来拆分为独立仓库 eneisyou/ja_lib_common 后取消注释。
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
                // 【作用】精准限定只从该仓库拉取 `me.eneisyou:ja_lib_common`，杜绝跨仓探测 401/404 延迟
                includeModule("me.eneisyou", "ja_lib_common")
            }
        }
        */

        // ----------------------------------------------------------------------
        // 【注释态占位：sp_lib_config 独立仓库的 GitHub Packages Maven 源】
        // 说明：当前 sp_lib_config 已内置于本 Monorepo；未来拆分为独立仓库 eneisyou/sp_lib_config 后取消注释。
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
                // 【作用】精准限定只从该仓库拉取 `me.eneisyou:sp_lib_config`
                includeModule("me.eneisyou", "sp_lib_config")
            }
        }
        */
    }
}

// ==============================================================================
// 【L2 阶段三：多模块目录纳管（Project Tree）】
// ------------------------------------------------------------------------------
// 【作用】注册平铺在根目录下的 10 个 Java/Spring 子模块（前缀规范：ja_=纯Java, sp_=Spring, lib_=类库, svc_=微服务）。
// 【原理】不设中间父目录（如 backend/），保持模块路径极短（`:sp_svc_resume_jpa:bootRun`），且模块名与磁盘目录 1:1 映射。
// 【性质】[Gradle 强制] 只有被 include 的目录才会被 Gradle 识别为子工程并应用根 build.gradle.kts 规则。
// ==============================================================================
include(
    "ja_lib_common",          // 纯 Java 25 公共契约（零 Spring 依赖，与 da_pkg_common 对称；未来可独立发 GitHub Packages Maven）
    "sp_lib_config",          // Spring Boot 4 多 @AutoConfiguration 自动配置库（未来可独立发 GitHub Packages Maven）
    "sp_svc_resume_jpa",      // 简历与作品集服务 · 纯 Spring Data JPA 路线（端口 ${PORT:8081}，@Version 乐观锁 + JPQL 聚合 + Spring Cache）
    "sp_svc_resume_mybatis",  // 简历与作品集服务 · 纯 MyBatis 4.0.1 路线（端口 ${PORT:8181}，手写 CAS SQL 乐观锁 + 动态 SQL + Spring Cache）
    "sp_svc_visitor_jpa",     // 访客互动服务 · 纯 JPA + 虚拟线程 + 事务全景路线（端口 ${PORT:8082}，REQUIRES_NEW + AFTER_COMMIT + RabbitMQ DLQ）
    "sp_svc_visitor_mybatis", // 访客互动服务 · 纯 MyBatis + 虚拟线程 + 事务全景路线（端口 ${PORT:8182}，原子点赞 SQL + REQUIRES_NEW + RabbitMQ DLQ）
    "sp_svc_twin_r4j",        // AI 数字分身服务 · 传统稳健 Resilience4j 全家桶路线（端口 ${PORT:8083}，平台线程 + StringRedisTemplate + Spring AI 2.0）
    "sp_svc_twin_vt",         // AI 数字分身服务 · Java 25 虚拟线程 + Spring 7 官方推荐路线（端口 ${PORT:8183}，ScopedValue + @Retryable/@ConcurrencyLimit + Resilience4j 熔断）
    "sp_svc_admin_vendor",    // 个人管理后台 · Tailwind v4 CLI + 本地静态 HTMX/Alpine 路线（端口 ${PORT:8084}，业务域 Thymeleaf 碎片 + Spring Security 7）
    "sp_svc_admin_vanilla"    // 个人管理后台 · 纯原生模块化 CSS + 原生 ES JS 路线（端口 ${PORT:8184}，业务域 Thymeleaf 碎片 + Spring Security 7）
)
