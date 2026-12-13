// ==============================================================================
// 【文件定位】功能卡 2：代码格式、字节码缺陷与覆盖率质检约定插件（me.eneisyou.put-lint.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层（`gradle/build-logic` 5 张功能卡之一，对应 V 字模型 PUT 阶段静态质量与覆盖率门禁）。
// - 【作用与原理】
//   只引入并配置 3 位企业级代码质检员，不重复引入基础 Java 或打包插件：
//   1. Spotless（温和代码格式检查）：清理无用 import、统一 4 空格缩进、清理行尾空白、保证文件末尾换行；
//      刻意不开启强制 80/100 列折行的 googleJavaFormat，完整保护中文 11 标签教学注释与内嵌 PlantUML 图；
//   2. SpotBugs（Java 25 字节码级缺陷扫描）：仅对主源码集 `spotbugsMain` 启用严格门禁（配合根目录
//      `config/spotbugs/exclude.xml`），拦截空指针、资源泄漏与错误等值比较，避免测试代码误报；
//   3. JaCoCo（测试覆盖率统计与底线门禁）：排除纯样板启动类/DTO/实体/AOT 生成类后，卡死核心业务代码
//      行覆盖率 LINE >= 50%，并挂入标准 `./gradlew check` 入口。
// - 【调用链路】
//   - 领取模块：全部 12 个后端子模块在顶部 `plugins { id("me.eneisyou.put-lint") }` 显式领取；
//   - 提供任务：`spotlessCheck`、`spotlessApply`、`spotbugsMain`、`jacocoTestReport`、`jacocoTestCoverageVerification`。
// ==============================================================================

import com.github.spotbugs.snom.Confidence
import com.github.spotbugs.snom.Effort
import com.github.spotbugs.snom.SpotBugsTask
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    jacoco
    id("com.diffplug.spotless")
    id("com.github.spotbugs")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val jacocoToolVersion = libs.findVersion("jacoco").get().requiredVersion
val spotbugsToolVersion = libs.findVersion("spotbugsEngine").get().requiredVersion

// 【作用与原理】统一排除无业务逻辑的纯启动类、DTO、实体与 Spring AOT 生成类，让覆盖率数字真实反映核心业务分支
val jacocoExcludedPatterns = listOf(
    "**/*Application.class",
    "**/dto/**",
    "**/entity/**",
    "**/form/**",
    "**/properties/**",
    "**/model/**",
    "**/exception/**",
    "**/*__BeanDefinitions*.class",
    "**/*__Autowiring*.class",
    "**/*__ApplicationContextInitializer*.class"
)

// ------------------------------------------------------------------------------
// 【分区】一、Spotless 温和格式守门员（兼顾教学注释与零格式漂移）
// ------------------------------------------------------------------------------
spotless {
    java {
        target("src/*/java/**/*.java")
        removeUnusedImports()
        leadingTabsToSpaces(4)
        trimTrailingWhitespace()
        endWithNewline()
    }
}

// ------------------------------------------------------------------------------
// 【分区】二、SpotBugs Java 25 字节码级静态缺陷扫描
// ------------------------------------------------------------------------------
spotbugs {
    toolVersion.set(spotbugsToolVersion)
    ignoreFailures.set(false)
    effort.set(Effort.DEFAULT)
    reportLevel.set(Confidence.MEDIUM)
    excludeFilter.set(rootProject.file("config/spotbugs/exclude.xml"))
}

tasks.withType<SpotBugsTask>().configureEach {
    // 仅对生产主代码启用静态缺陷门禁，关闭测试源码集扫描以防 Mockito/Testcontainers 误报
    enabled = (name == "spotbugsMain")
    reports {
        create("html") {
            required.set(true)
        }
        create("xml") {
            required.set(true)
        }
    }
}

// ------------------------------------------------------------------------------
// 【分区】三、JaCoCo 覆盖率统计与最低底线校验（LINE >= 50%）
// ------------------------------------------------------------------------------
jacoco {
    toolVersion = jacocoToolVersion
}

plugins.withId("java") {
    tasks.named<JacocoReport>("jacocoTestReport") {
        dependsOn(tasks.named("test"))
        executionData.setFrom(
            fileTree(layout.buildDirectory) {
                include("jacoco/*.exec")
            }
        )
        classDirectories.setFrom(
            files(
                classDirectories.files.map { dir ->
                    fileTree(dir) {
                        exclude(jacocoExcludedPatterns)
                    }
                }
            )
        )
        reports {
            xml.required.set(true)
            html.required.set(true)
        }
    }

    tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
        dependsOn(tasks.named("jacocoTestReport"))
        executionData.setFrom(
            fileTree(layout.buildDirectory) {
                include("jacoco/*.exec")
            }
        )
        classDirectories.setFrom(
            files(
                classDirectories.files.map { dir ->
                    fileTree(dir) {
                        exclude(jacocoExcludedPatterns)
                    }
                }
            )
        )
        violationRules {
            rule {
                // 【规则级别】《工程规范》 兜底防线：排除纯 DTO/实体/启动类后，业务代码行覆盖率不得低于 50%
                limit {
                    counter = "LINE"
                    value = "COVEREDRATIO"
                    minimum = "0.50".toBigDecimal()
                }
            }
        }
    }

    // 把覆盖率底线统一收口到标准 `./gradlew check` 入口
    tasks.named("check") {
        dependsOn(tasks.named("jacocoTestCoverageVerification"))
    }
}
