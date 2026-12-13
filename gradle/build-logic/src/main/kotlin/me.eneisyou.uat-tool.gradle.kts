// ==============================================================================
// 【文件定位】功能卡 5：仓库根目录总管家工具约定插件（me.eneisyou.uat-tool.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层（`gradle/build-logic` 5 张功能卡之一，仅由最外层根 `build.gradle.kts` 领取）。
// - 【作用与原理】
//   收编全仓库只需要“一份”的 3 项根级全局工具能力，彻底消灭重复脚本与跨模块类路径耦合：
//   1. 全后端 12 模块 JaCoCo 覆盖率总成绩单（`testCodeCoverageReport`，汇总输出到 `build/reports/jacoco/`）；
//   2. 统一纯 Java 零 Node.js 安装 Playwright 无头 Chromium 任务（`:installPlaywrightChromium`，
//      使用根项目独立的 `playwrightCli` 配置直接从 `libs.playwright` 拉取 CLI，不再在两个 admin 模块里各抄一遍）；
//   3. 本地 PlantUML 渲染服务器启停任务（`:startPlantumlServer` / `:stopPlantumlServer`，
//      收编原散落在 `gradle/plantuml.gradle.kts` 的本地 18080 端口预览容器脚本）。
// - 【调用链路】
//   - 领取模块：仅仓库根目录 `build.gradle.kts`（`plugins { id("me.eneisyou.uat-tool") }`）；
//   - 提供任务：`testCodeCoverageReport`、`installPlaywrightChromium`、`startPlantumlServer`、`stopPlantumlServer`。
// ==============================================================================

import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.reporting.ReportingExtension
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.JavaExec
import org.gradle.testing.jacoco.plugins.JacocoCoverageReport
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension

plugins {
    `jacoco-report-aggregation`
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val jacocoToolVersion = libs.findVersion("jacoco").get().requiredVersion

// ------------------------------------------------------------------------------
// 【分区】一、全后端 12 模块 JaCoCo 聚合覆盖率报告（./gradlew testCodeCoverageReport）
// ------------------------------------------------------------------------------
extensions.configure<JacocoPluginExtension> {
    toolVersion = jacocoToolVersion
}

dependencies {
    subprojects.forEach { sub ->
        "jacocoAggregation"(sub)
    }
}

extensions.configure<ReportingExtension> {
    reports {
        register<JacocoCoverageReport>("testCodeCoverageReport") {
            testSuiteName.set("test")
        }
    }
}

// ------------------------------------------------------------------------------
// 【分区】二、统一纯 Java 零 Node.js 安装 Playwright Chromium（./gradlew installPlaywrightChromium）
// 【作用与原理】在根工程声明独立的 `playwrightCli` 配置直接引用 `libs.playwright`，
//   既避免在 `sp_svc_admin_vendor` / `sp_svc_admin_vanilla` 重复注册任务，又不耦合任何子模块类路径。
// ------------------------------------------------------------------------------
val playwrightCli by configurations.creating {
    description = "纯 Java Playwright CLI 独立类路径，专供根目录 installPlaywrightChromium 任务使用"
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    playwrightCli(libs.findLibrary("playwright").get())
}

tasks.register<JavaExec>("installPlaywrightChromium") {
    group = "verification"
    description = "使用纯 Java Playwright CLI 安装 Chromium 无头浏览器内核（零 Node.js，主要供 sit.yaml 使用）"
    classpath = playwrightCli
    mainClass.set("com.microsoft.playwright.CLI")
    val withDeps = providers.gradleProperty("playwrightWithDeps").orNull == "true"
    args = if (withDeps) listOf("install", "--with-deps", "chromium") else listOf("install", "chromium")
}

// ------------------------------------------------------------------------------
// 【分区】三、本地 PlantUML 渲染服务器启停（./gradlew startPlantumlServer / stopPlantumlServer）
// 【作用与原理】在本地 18080 端口启停官方 Jetty 版 PlantUML 服务器，供 VS Code PlantUML 插件实时预览架构图。
// ------------------------------------------------------------------------------
tasks.register<Exec>("stopPlantumlServer") {
    group = "documentation"
    description = "停止并删除本地的 plantuml-server Docker 容器"
    isIgnoreExitValue = true
    commandLine("docker", "rm", "-f", "plantuml-server")
}

tasks.register<Exec>("startPlantumlServer") {
    group = "documentation"
    description = "在后台启动本地 plantuml-server (Jetty) 容器，监听端口 18080"
    dependsOn("stopPlantumlServer")
    commandLine(
        "docker",
        "run",
        "-d",
        "--name",
        "plantuml-server",
        "-p",
        "18080:8080",
        "plantuml/plantuml-server:jetty"
    )
}
