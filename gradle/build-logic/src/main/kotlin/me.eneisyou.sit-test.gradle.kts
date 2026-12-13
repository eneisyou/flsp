// ==============================================================================
// 【文件定位】功能卡 3：真容器与浏览器集成测试套件约定插件（me.eneisyou.sit-test.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层（`gradle/build-logic` 5 张功能卡之一，对应 V 字模型 SIT 阶段 ITa & ITb 能力）。
// - 【作用与原理】
//   基于 Gradle 9 内置 `jvm-test-suite` 插件，把「零 Docker 快速单测（`src/test/java`）」与
//   「真实 PostgreSQL 17 / Redis 7 / Playwright Chromium 集成测试（`src/integrationTest/java`）」物理隔离：
//   1. 自动引入全后端公共契约库 `:ja_lib_common`、公共自动装配库 `:sp_lib_config` 与 `spring-boot-starter-test`；
//   2. 注册独立的 `integrationTest` 测试套件，继承 `src/test` 的通用依赖与编译输出（便于复用各模块 `*TestApplication` 引导类），
//      但反向绝不污染轻量的 `src/test/java` 编译类路径；
//   3. 仅透传模块化单体联调所需的 5 个精简环境变量（`APP_URL`、`ADMIN_USERNAME`、`ADMIN_PASSWORD`、`PLAYWRIGHT_*`），
//      彻底清理旧微服务时代的 `ADMIN_URL` / `*_API_URL` 残留；
//   4. 配合 `mustRunAfter` 确保离线单测报告不被强行拉起 Docker，而完整 `check` 执行时又能合并覆盖率。
// - 【调用链路】
//   - 领取模块：8 个 `sp_svc_*` 业务域库 + 2 个 `sp_app_flsp_*` 单体入口（2 个公共基础库不领本卡）；
//   - 提供任务：`compileIntegrationTestJava`、`integrationTest`（由 `.github/workflows/sit.yaml` 调用）。
// ==============================================================================

import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.plugins.jvm.JvmTestSuite
import org.gradle.testing.base.TestingExtension
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    `jvm-test-suite`
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

plugins.withId("java") {
    dependencies {
        // 【依赖来源】在 Monorepo 内通过 `project(...)` 源码直连两个公共库；外部消费已发布 JAR 时改为对应 Maven 坐标即可
        "implementation"(project(":ja_lib_common"))
        "implementation"(project(":sp_lib_config"))
        "testImplementation"(libs.findLibrary("spring-boot-starter-test").get())
    }

    // --------------------------------------------------------------------------
    // 【分区】Gradle 9 `jvm-test-suite` 独立集成测试分层（src/integrationTest/java）
    // --------------------------------------------------------------------------
    extensions.configure<TestingExtension> {
        suites {
            register<JvmTestSuite>("integrationTest") {
                useJUnitJupiter()
                dependencies {
                    implementation(project())
                }
                targets {
                    all {
                        testTask.configure {
                            shouldRunAfter(tasks.named("test"))
                            // 【作用与原理】透传模块化单体唯一入口地址 `APP_URL` 及管理台/Playwright 控制变量，
                            //   让 `Admin*PlaywrightIT` 既可在 SIT ITa 独立随机端口起跑，也能在 SIT E2E 直连真实单体容器。
                            listOf(
                                "APP_URL",
                                "ADMIN_USERNAME",
                                "ADMIN_PASSWORD",
                                "PLAYWRIGHT_HEADLESS",
                                "PLAYWRIGHT_BROWSERS_PATH"
                            ).forEach { envKey ->
                                System.getenv(envKey)?.let { environment(envKey, it) }
                            }
                        }
                    }
                }
            }
        }
    }

    // 让 `integrationTest` 继承主代码和 `test` 的通用依赖与编译输出（发现各模块独立 `*TestApplication` 引导类）
    configurations.named("integrationTestImplementation") {
        extendsFrom(configurations.named("implementation").get())
        extendsFrom(configurations.named("testImplementation").get())
    }
    configurations.named("integrationTestRuntimeOnly") {
        extendsFrom(configurations.named("runtimeOnly").get())
        extendsFrom(configurations.named("testRuntimeOnly").get())
    }
    configurations.named("integrationTestCompileOnly") {
        extendsFrom(configurations.named("testCompileOnly").get())
    }
    configurations.named("integrationTestAnnotationProcessor") {
        extendsFrom(configurations.named("testAnnotationProcessor").get())
    }

    val testSourceSetOutput = extensions.getByType<JavaPluginExtension>().sourceSets.named("test").get().output
    dependencies {
        "integrationTestImplementation"(testSourceSetOutput)
    }

    tasks.named("check") {
        dependsOn(tasks.named("integrationTest"))
    }

    // 【避坑提醒】使用 mustRunAfter 而非 dependsOn：
    //   1. 本地或 `put.yaml` 离线跑 `./gradlew test jacocoTestCoverageVerification` 时绝不拉起 Docker；
    //   2. 完整跑 `./gradlew check` 时强制等 `integrationTest` 写完执行数据再生成覆盖率报告。
    plugins.withId("jacoco") {
        tasks.named<JacocoReport>("jacocoTestReport") {
            mustRunAfter(tasks.named("integrationTest"))
        }
        tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
            mustRunAfter(tasks.named("integrationTest"))
        }
    }
}
