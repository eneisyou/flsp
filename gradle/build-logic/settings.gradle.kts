// ==============================================================================
// 【文件定位】Gradle 9 约定插件工程初始化配置（gradle/build-logic/settings.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层（Composite Build：`includeBuild("gradle/build-logic")`）。
// - 【作用与原理】
//   本文件专门解决多模块工程“构建逻辑拆分后版本号写两遍”的经典痛点：
//   1. 为 `gradle/build-logic/` 自身配置插件门户与 Maven Central 依赖源；
//   2. 通过 `versionCatalogs { create("libs") { from(files("../libs.versions.toml")) } }`
//      直接挂载仓库根目录唯一的版本清单 `gradle/libs.versions.toml`；
//   3. 让下面的 `build.gradle.kts` 与全部 5 张功能卡（`me.eneisyou.*`）与 12 个主业务模块共享同一份版本号，
//      日后升级 Java / Spring Boot / Spotless / SpotBugs / JaCoCo 版本永远只改 `gradle/libs.versions.toml` 一处！
// - 【调用链路】
//   根 `settings.gradle.kts` 的 `pluginManagement { includeBuild("gradle/build-logic") }`
//   → Gradle 自动初始化本工程并编译 `src/main/kotlin/*.gradle.kts` 为一等插件。
// ==============================================================================

dependencyResolutionManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            // 【依赖来源】直接复用外层唯一版本目录，杜绝构建脚本与业务模块版本漂移
            from(files("../libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
