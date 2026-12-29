// ==============================================================================
// 【文件定位】仓库根目录极简 Gradle 构建脚本（build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：仓库根目录 -> 全仓后端顶层协调脚本（根目录本身不包含任何 Java 业务源码）。
// - 【作用与原理】
//   本仓库遵循 Gradle 9 官方推荐的约定插件（Convention Plugins）模式，不再在根脚本里用 subprojects {}
//   隐式给所有子模块注入插件和任务，而是把全部后端构建规则拆分为 gradle/build-logic/ 下的 5 个独立插件：
//   1. 本根脚本只启用 me.eneisyou.uat-tool，提供全仓库只需要有一份的 3 项根级全局任务：
//      - ./gradlew testCodeCoverageReport（汇总全部 12 个后端子模块的 JaCoCo 覆盖率报告）
//      - ./gradlew installPlaywrightChromium（纯 Java 零 Node.js 安装 Chromium，供 Playwright 集成测试使用）
//      - ./gradlew startPlantumlServer / stopPlantumlServer（启停本地 18080 端口 PlantUML 渲染容器）
//   2. 其余 4 个面向 Java 编译、质量检查、集成测试和容器打包的插件，由 12 个子模块按各自需要显式声明：
//      - 2 个公共库（ja_lib_common、sp_lib_config）：启用 put-tool + put-lint；
//      - 8 个业务域库（sp_svc_*）：启用 put-tool + put-lint + sit-test；
//      - 2 个静态模块化单体入口（sp_app_flsp_mybatis、sp_app_flsp_jpa）：启用 put-tool + put-lint + sit-test + sit-build。
// - 【多对多关联文件】
//   * 插件注册入口：settings.gradle.kts 中的 pluginManagement.includeBuild("gradle/build-logic")
//   * 插件实际定义：gradle/build-logic/src/main/kotlin/me.eneisyou.uat-tool.gradle.kts
//   * 流水线调用方：
//     - .github/workflows/put.yaml（调用 testCodeCoverageReport）
//     - .github/workflows/sit.yaml（调用 installPlaywrightChromium）
// ==============================================================================

// 作用：声明本根工程启用的 Gradle 插件块。
// 效果：启用本地约定插件 me.eneisyou.uat-tool，使根目录具备聚合覆盖率报告、安装 Playwright 浏览器与启停 PlantUML 容器的能力。
// 等效写法说明：plugins { id("...") } 是 Gradle 推荐的声明式插件应用语法，底层与旧写法 apply(plugin = "me.eneisyou.uat-tool")
// 效果相同，但 plugins {} 在脚本编译前就能让 Kotlin DSL 生成类型安全的访问器，且兼容 Gradle 9 配置缓存，因此优先使用 plugins {}。
plugins {
    // 指向插件源码：gradle/build-logic/src/main/kotlin/me.eneisyou.uat-tool.gradle.kts
    id("me.eneisyou.uat-tool")
}

// ==============================================================================
// 【分区】公共类库模块（ja_lib_common / sp_lib_config）的 GitHub Packages Maven 发布参考模板（注释态）
// ------------------------------------------------------------------------------
// 【作用与原理】
//   1. ja_lib_common 与 sp_lib_config 没有 @SpringBootApplication 启动类，不产出容器镜像，而是标准 Maven JAR 类库；
//   2. 当前仓库内全部模块通过源码直连（project(":ja_lib_common") / project(":sp_lib_config")）编译引用，无需发版；
//   3. 当需要把这两个公共类库单独发布到 GitHub Packages 供外部其他仓库直接引用时，可取消下方注释启用 maven-publish，
//      并在消费方仓库的 settings.gradle.kts 中配置对应的 GitHub Packages 仓库地址（参考本仓 settings.gradle.kts 注释模板）。
// ==============================================================================
/*
configure(subprojects.filter { it.name.contains("_lib_") }) {
    apply(plugin = "maven-publish")

    extensions.configure<PublishingExtension> {
        publications {
            create<MavenPublication>("gpr") {
                from(components["java"])
            }
        }
        repositories {
            maven {
                name = "GitHubPackages"
                url = uri("https://maven.pkg.github.com/eneisyou/${project.name}")
                credentials {
                    username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                    password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
                }
            }
        }
    }
}
*/
