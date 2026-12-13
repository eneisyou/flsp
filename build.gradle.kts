// ==============================================================================
// 【文件定位】后端根目录极简构建入口（build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：仓库根目录 -> 全仓后端顶层协调入口（本身不写任何 Java 业务代码）。
// - 【作用与原理】
//   原 457 行的根脚本已按 Gradle 9 官方主推模式拆解为 `gradle/build-logic/` 下的 5 张职责单一功能卡，
//   彻底告别 `subprojects {}` 隐式注入：
//   - 本文件只领取 1 张根级总管家卡 `me.eneisyou.uat-tool`（自动提供 12 模块 JaCoCo 聚合覆盖率
//     `testCodeCoverageReport`、统一纯 Java 浏览器安装 `installPlaywrightChromium` 与 PlantUML 启停任务）；
//   - 2 个公共库（`ja_lib_common`、`sp_lib_config`）各自显式领取 `put-tool` + `put-lint`；
//   - 8 个业务库（`sp_svc_*`）各自显式领取 `put-tool` + `put-lint` + `sit-test`；
//   - 2 个静态单体入口（`sp_app_flsp_mybatis`、`sp_app_flsp_jpa`）各自显式领取 `put-tool` + `put-lint` + `sit-test` + `sit-build`。
// - 【调用链路】
//   根 `settings.gradle.kts` (`includeBuild("gradle/build-logic")`) → 本文件领取 `me.eneisyou.uat-tool`
//   → 供本地开发与 `.github/workflows/{put,sit,uat}.yaml` 流水线直接调用。
// ==============================================================================
// ==============================================================================

plugins {
    id("me.eneisyou.uat-tool")
}

// ==============================================================================
// 【分区】共享类库模块（ja_lib_common / sp_lib_config）的 GitHub Packages Maven 发布模板（注释态）
// ------------------------------------------------------------------------------
// 【对比学习】为什么类库模块发布的是 Maven JAR，而不是 Docker / GraalVM 容器镜像？
//   1. `ja_lib_common` 和 `sp_lib_config` 没有 `@SpringBootApplication` 启动类和 `main()` 入口，不能作为独立进程运行；
//   2. 本仓库长期坚持 Monorepo + 双模块化单体开发，8 个 `sp_svc_*` 业务库与 2 个总装模块直接通过源码依赖编译打包这两个公共库；
//   3. 当需要把本仓库内的公共类库单独发布到 GitHub Packages 供外部其他项目直接引用（例如
//      `implementation("me.eneisyou:ja_lib_common:0.1.0")`）时，可取消下方注释启用标准 Maven JAR 发布。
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
