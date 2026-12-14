// ==============================================================================
// 【文件定位】约定插件 5：仓库根目录全局聚合与辅助工具任务（gradle/build-logic/src/main/kotlin/me.eneisyou.uat-tool.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层 -> 仅由仓库最外层根目录 build.gradle.kts 唯一启用。
// - 【作用与原理】
//   集中定义整个仓库只需要注册一次的 3 项全局任务，避免在多个业务子模块里重复定义：
//   1. testCodeCoverageReport：利用 Gradle 官方 jacoco-report-aggregation 插件，把全部 12 个后端子模块的
//      单元测试覆盖率汇总成一份跨模块总报告（输出在根目录 build/reports/jacoco/testCodeCoverageReport/）；
//   2. installPlaywrightChromium：在根工程建立独立类路径 playwrightCli 直接拉取 Playwright for Java，
//      执行纯 Java 零 Node.js 命令安装无头 Chromium 浏览器内核；
//   3. startPlantumlServer / stopPlantumlServer：在本地 Docker 18080 端口启停 Jetty 版 PlantUML 渲染服务，
//      供 VS Code PlantUML 插件预览文档与源码中的 @startuml 架构图。
// - 【多对多关联文件】
//   * 唯一启用本插件的文件：build.gradle.kts（仓库根目录）
//   * 版本与库来源：gradle/libs.versions.toml（jacoco、playwright）
//   * 覆盖率聚合数据来源：settings.gradle.kts 注册的全部 12 个后端子模块（各子模块由 me.eneisyou.put-lint.gradle.kts 启用 jacoco）
//   * 使用 Chromium 的集成测试模块：
//     - sp_svc_admin_vendor/src/integrationTest/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorPlaywrightIT.java
//     - sp_svc_admin_vanilla/src/integrationTest/java/me/eneisyou/sp_svc_admin_vanilla/AdminVanillaPlaywrightIT.java
//   * CI 流水线调用方：
//     - .github/workflows/put.yaml（调用 testCodeCoverageReport）
//     - .github/workflows/sit.yaml（调用 installPlaywrightChromium -PplaywrightWithDeps=true）
// ==============================================================================

// 导入版本目录扩展接口，用于读取 gradle/libs.versions.toml
import org.gradle.api.artifacts.VersionCatalogsExtension
// 导入 Gradle 统一报告扩展（ReportingExtension），用于注册聚合覆盖率报告配置块
import org.gradle.api.reporting.ReportingExtension
// 导入命令行执行任务类型 Exec，用于调用本机 docker CLI 启停 PlantUML 容器
import org.gradle.api.tasks.Exec
// 导入 Java 主类执行任务类型 JavaExec，用于以纯 Java 方式运行 com.microsoft.playwright.CLI
import org.gradle.api.tasks.JavaExec
// 导入 JaCoCo 聚合覆盖率报告类型
import org.gradle.testing.jacoco.plugins.JacocoCoverageReport
// 导入 JaCoCo 全局扩展配置类型，用于锁定工具版本
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension

// 作用：启用 Gradle 内置的跨模块 JaCoCo 覆盖率聚合插件。
// 效果：创建 jacocoAggregation 依赖配置与聚合报告能力，允许根工程在不写任何 Java 代码的前提下汇总全部子模块覆盖率。
// 等效写法：`jacoco-report-aggregation` 与 id("jacoco-report-aggregation") 完全等效。
plugins {
    `jacoco-report-aggregation`
}

// 作用：获取外层版本目录 gradle/libs.versions.toml 并读取 JaCoCo 工具版本号（0.8.16）。
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val jacocoToolVersion = libs.findVersion("jacoco").get().requiredVersion

// ------------------------------------------------------------------------------
// 【分区】一、全后端 12 模块 JaCoCo 聚合覆盖率报告（./gradlew testCodeCoverageReport）
// ------------------------------------------------------------------------------
extensions.configure<JacocoPluginExtension> {
    // 作用：让根工程聚合引擎使用与 12 个子模块一致的 JaCoCo 0.8.16 版本（支持解析 Java 25 字节码数据）。
    toolVersion = jacocoToolVersion
}

dependencies {
    // 作用：遍历 settings.gradle.kts 中登记的全部 12 个后端子模块，将其全部加入 jacocoAggregation 聚合依赖配置。
    subprojects.forEach { sub ->
        "jacocoAggregation"(sub)
    }
}

extensions.configure<ReportingExtension> {
    reports {
        // 作用：注册名为 testCodeCoverageReport 的聚合报告任务（输出 HTML 与 XML 到 build/reports/jacoco/testCodeCoverageReport/）。
        register<JacocoCoverageReport>("testCodeCoverageReport") {
            // 作用：指定只汇总各子模块标准单元测试套件 "test" 的覆盖率结果，确保在 put.yaml 零 Docker 模式下直接运行通过。
            testSuiteName.set("test")
        }
    }
}

// ------------------------------------------------------------------------------
// 【分区】二、统一纯 Java 安装 Playwright Chromium 任务（./gradlew installPlaywrightChromium）
// ------------------------------------------------------------------------------
// 作用：在根工程创建一个独立、不对外暴露的专用依赖配置 playwrightCli。
// 目的：只为下面 JavaExec 任务解析 com.microsoft.playwright:playwright 及其依赖，不污染任何子模块的编译类路径。
val playwrightCli by configurations.creating {
    description = "纯 Java Playwright CLI 独立类路径，专供根目录 installPlaywrightChromium 任务使用"
    // 声明此配置不可被其他子项目消费（内部专用）
    isCanBeConsumed = false
    // 声明此配置可由 Gradle 主动解析下载为具体 JAR 文件集合供 classpath 使用
    isCanBeResolved = true
}

dependencies {
    // 从 gradle/libs.versions.toml [libraries].playwright 引入指定版本的 Playwright for Java
    playwrightCli(libs.findLibrary("playwright").get())
}

// 作用：注册根任务 installPlaywrightChromium（使用 tasks.register 延迟注册，只有真正调用时才实例化任务对象）。
tasks.register<JavaExec>("installPlaywrightChromium") {
    // 归入 ./gradlew tasks 的 verification 分类下，便于查找
    group = "verification"
    description = "使用纯 Java Playwright CLI 安装 Chromium 无头浏览器内核（零 Node.js，主要供 sit.yaml 使用）"
    // 将上面独立解析好的 Playwright JAR 集合设为执行类路径
    classpath = playwrightCli
    // 指定 Playwright 官方内置命令行工具入口类，无需安装 Node.js 或 npm
    mainClass.set("com.microsoft.playwright.CLI")
    // 读取可选 Gradle 属性 -PplaywrightWithDeps=true：
    //   - 在 Linux CI（.github/workflows/sit.yaml）中传 true，同时安装 Chromium 所需的系统级共享库（--with-deps）；
    //   - 在 macOS 本地默认 false，仅下载浏览器内核本身，避免 --with-deps 调用 Linux apt 命令。
    val withDeps = providers.gradleProperty("playwrightWithDeps").orNull == "true"
    args = if (withDeps) listOf("install", "--with-deps", "chromium") else listOf("install", "chromium")
}

// ------------------------------------------------------------------------------
// 【分区】三、本地 PlantUML 渲染服务器启停任务（./gradlew startPlantumlServer / stopPlantumlServer）
// ------------------------------------------------------------------------------
// 作用：注册停止并删除残留本地 plantuml-server Docker 容器的任务（作为 startPlantumlServer 的前置清理步骤，也可单独执行）。
tasks.register<Exec>("stopPlantumlServer") {
    // 归入 documentation 文档工具分组
    group = "documentation"
    description = "停止并删除本地的 plantuml-server Docker 容器"
    // 作用：忽略非零退出码；如果本地原本就没有运行同名容器，docker rm -f 会返回非零码，设为 true 可避免构建中断报错。
    isIgnoreExitValue = true
    // 执行命令：强制停止并删除名为 plantuml-server 的容器
    commandLine("docker", "rm", "-f", "plantuml-server")
}

// 作用：注册在后台启动本地 Jetty 版 PlantUML 渲染服务器的任务，监听 http://localhost:18080。
// 用途：配合 VS Code PlantUML 插件配置 "plantuml.server": "http://localhost:18080"，实时渲染 doc/design/ 与源码中的 @startuml 图表。
tasks.register<Exec>("startPlantumlServer") {
    group = "documentation"
    description = "在后台启动本地 plantuml-server (Jetty) 容器，监听端口 18080"
    // 声明硬前置依赖：每次启动前先自动执行 stopPlantumlServer 清理同名旧容器，防止容器名冲突报错
    dependsOn("stopPlantumlServer")
    // 组装并执行 docker run 命令：
    //   -d                               ：后台分离模式运行，命令执行后立即释放终端
    //   --name plantuml-server           ：固定容器名称，便于 stopPlantumlServer 精确清理
    //   -p 18080:8080                    ：把宿主机 18080 端口（避开后端单体默认 8080 端口）映射到容器内 Jetty 8080 端口
    //   plantuml/plantuml-server:jetty   ：使用官方 Jetty 版 PlantUML 服务端镜像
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
