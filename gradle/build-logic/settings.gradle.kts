// ==============================================================================
// 【文件定位】Gradle 9 本地约定插件工程初始化配置（gradle/build-logic/settings.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层 -> 复合构建子工程 gradle/build-logic 的立项入口。
// - 【作用与原理】
//   gradle/build-logic 是一个独立于主工程之外的小型 Gradle 工程，专门用来编译 src/main/kotlin/ 下的
//   5 个本地约定插件。因为它是独立工程，默认看不到外层的 gradle/libs.versions.toml；
//   本文件通过 versionCatalogs 显式挂载外层同一份 ../libs.versions.toml，使插件工程与全部 12 个后端子模块
//   共用唯一版本清单，彻底避免版本号写两遍导致的漂移。
// - 【多对多关联文件】
//   * 上游挂载方：settings.gradle.kts 中的 pluginManagement.includeBuild("gradle/build-logic")
//   * 共享版本目录：gradle/libs.versions.toml
//   * 向下生效文件：
//     - gradle/build-logic/build.gradle.kts
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.{put-tool,put-lint,sit-test,sit-build,uat-tool}.gradle.kts
// ==============================================================================

// 作用：配置 gradle/build-logic 工程自身解析依赖时的下载源与版本目录。
dependencyResolutionManagement {
    // 作用：声明下载外部 Gradle 插件 JAR（Spotless、SpotBugs、Spring Boot、GraalVM Native）所需的仓库。
    repositories {
        // Gradle 官方插件门户，优先查找官方与社区 Gradle 插件
        gradlePluginPortal()
        // Maven Central 仓库，补充下载插件所需的传递依赖库
        mavenCentral()
    }
    // 作用：为 build-logic 工程手工注册名为 libs 的版本目录（主工程自动识别 gradle/libs.versions.toml，
    //   但嵌套在 gradle/build-logic/ 内的子构建不会自动向上查找，因此这里必须显式指向 ../libs.versions.toml）。
    versionCatalogs {
        create("libs") {
            // 指向仓库唯一的版本清单文件：gradle/libs.versions.toml
            from(files("../libs.versions.toml"))
        }
    }
}

// 作用：显式指定本复合构建工程的逻辑名称为 "build-logic"，保持构建日志与缓存键稳定。
rootProject.name = "build-logic"
