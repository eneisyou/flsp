// ==============================================================================
// 【文件定位】约定插件 2：代码格式、字节码缺陷与覆盖率检查（gradle/build-logic/src/main/kotlin/me.eneisyou.put-lint.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层 -> 对应 V 字模型 PUT 阶段的静态质量检查与覆盖率底线门禁。
// - 【作用与原理】
//   本插件专职配置 3 项代码质量检查工具，不重复引入基础编译或打包插件：
//   1. Spotless：做温和格式校验与自动修复（删无用 import、统一 4 空格缩进、清行尾空格、确保末尾换行），
//      刻意不启用会强制 80/100 列断行的 googleJavaFormat，保护全仓中文大白话注释和内嵌 PlantUML 图不被折断；
//   2. SpotBugs：基于 Java 25 字节码做静态缺陷扫描（拦截潜在空指针、未关闭流、错误 equals 等），仅对生产代码 spotbugsMain 启用；
//   3. JaCoCo：统计单元测试行覆盖率，在排除无业务逻辑的纯 DTO/实体/启动类/Spring AOT 生成类后，强制核心业务行覆盖率 >= 50%。
// - 【多对多关联文件】
//   * 工具版本与插件来源：gradle/libs.versions.toml（spotless、spotbugsPlugin、spotbugsEngine、jacoco）与 gradle/build-logic/build.gradle.kts
//   * SpotBugs 排除规则文件：config/spotbugs/exclude.xml
//   * Lombok 排除配合文件：lombok.config（addLombokGeneratedAnnotation = true 使 JaCoCo/SpotBugs 自动忽略 Lombok 生成代码）
//   * 启用本插件的全部 12 个后端子模块：ja_lib_common、sp_lib_config、8 个 sp_svc_*、sp_app_flsp_mybatis、sp_app_flsp_jpa
//   * 流水线调用方：.github/workflows/put.yaml（执行 spotlessCheck、spotbugsMain、jacocoTestCoverageVerification）
// ==============================================================================

// 导入 SpotBugs 告警置信度枚举（HIGH / MEDIUM / LOW），用于过滤低置信度误报
import com.github.spotbugs.snom.Confidence
// 导入 SpotBugs 分析深度枚举（MIN / DEFAULT / MAX），平衡分析精度与扫描耗时
import com.github.spotbugs.snom.Effort
// 导入 SpotBugs Gradle 任务类型，用于统一配置 spotbugsMain 与其他测试集任务的开关及报告格式
import com.github.spotbugs.snom.SpotBugsTask
// 导入版本目录扩展接口，用于读取 gradle/libs.versions.toml 中的工具版本号
import org.gradle.api.artifacts.VersionCatalogsExtension
// 导入 JaCoCo 覆盖率底线校验任务类型（jacocoTestCoverageVerification）
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
// 导入 JaCoCo 覆盖率报告生成任务类型（jacocoTestReport）
import org.gradle.testing.jacoco.tasks.JacocoReport

// 作用：启用本插件所需的 3 个外部/内置质量检查插件。
plugins {
    // 启用 Gradle 内置 JaCoCo 覆盖率插件（等效于 id("jacoco")），自动为 java 工程注册 jacocoTestReport 与 jacocoTestCoverageVerification 任务
    jacoco
    // 启用 Spotless 代码格式插件（JAR 来自 gradle/build-logic/build.gradle.kts），提供 spotlessCheck 与 spotlessApply 任务
    id("com.diffplug.spotless")
    // 启用 SpotBugs 静态缺陷扫描插件（JAR 来自 gradle/build-logic/build.gradle.kts），提供 spotbugsMain 任务
    id("com.github.spotbugs")
}

// 作用：获取外层 gradle/libs.versions.toml 版本目录并读取 JaCoCo 与 SpotBugs 核心引擎版本号。
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
// 读取 [versions].jacoco（0.8.16，原生支持 Java 25 字节码）
val jacocoToolVersion = libs.findVersion("jacoco").get().requiredVersion
// 读取 [versions].spotbugsEngine（4.10.5，支持 Java 25 class file major version 69）
val spotbugsToolVersion = libs.findVersion("spotbugsEngine").get().requiredVersion

// 作用：定义不计入 JaCoCo 业务覆盖率统计的字节码文件路径匹配规则（Ant 风格通配符）。
// 目的：纯启动入口类、数据载体 DTO、数据库实体、表单对象、配置属性类和 Spring AOT 编译期生成类本身几乎没有业务分支，
//   排除它们后，50% 行覆盖率底线能够真实反映 Service、Controller、Manager、Event、AI Tool 等核心业务代码的测试充分度。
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
// 【分区】一、Spotless Java 代码格式检查与自动修复配置
// ------------------------------------------------------------------------------
spotless {
    // 作用：配置针对 Java 源码的格式规则；执行 ./gradlew spotlessCheck 仅检查报错，执行 ./gradlew spotlessApply 自动修复。
    java {
        // 作用：扫描模块内所有源码集（src/main/java、src/test/java、src/integrationTest/java）下的全部 .java 文件。
        target("src/*/java/**/*.java")
        // 作用：自动检测并移除未被引用的 import 语句，保持导入区整洁。
        removeUnusedImports()
        // 作用：把行首的 Tab 制表符统一转换为 4 个空格，确保不同编辑器打开缩进一致。
        leadingTabsToSpaces(4)
        // 作用：清除每行末尾多余的空白字符（包含空白 `///` 文档注释行尾空格），减少无意义的 Git diff。
        trimTrailingWhitespace()
        // 作用：强制每个文件末尾保留单个换行符（POSIX 文本文件标准）。
        endWithNewline()
    }
}

// ------------------------------------------------------------------------------
// 【分区】二、SpotBugs Java 25 字节码静态缺陷扫描配置
// ------------------------------------------------------------------------------
spotbugs {
    // 作用：显式指定支持 Java 25 字节码的 SpotBugs 分析核心引擎版本（防止插件自带旧版引擎无法读取 JDK 25 class 文件）。
    toolVersion.set(spotbugsToolVersion)
    // 作用：设为 false 表示只要发现未排除的字节码缺陷就直接让构建失败，起到硬门禁作用。
    ignoreFailures.set(false)
    // 作用：采用默认分析深度，在发现常见缺陷与控制扫描时间之间取得平衡。
    effort.set(Effort.DEFAULT)
    // 作用：只报告中等（MEDIUM）及以上置信度的缺陷，过滤容易误报的低置信度提示。
    reportLevel.set(Confidence.MEDIUM)
    // 作用：加载仓库根目录统一的误报规则过滤清单，见 config/spotbugs/exclude.xml（如允许 Spring 构造器注入内部引用等）。
    excludeFilter.set(rootProject.file("config/spotbugs/exclude.xml"))
}

// 作用：配置每个 SpotBugsTask 任务（Gradle 会为 main、test、integrationTest 各生成一个任务）。
tasks.withType<SpotBugsTask>().configureEach {
    // 作用：只开启生产主代码扫描任务 spotbugsMain，关闭 spotbugsTest 与 spotbugsIntegrationTest。
    // 原因：测试代码大量使用 Mockito mock 对象、Testcontainers 静态字段与链式断言，开启扫描会产生大量无意义的测试误报。
    enabled = (name == "spotbugsMain")
    // 作用：同时生成人类可读的 HTML 报告（build/reports/spotbugs/main.html）与供 CI 工具解析的 XML 报告。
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
// 【分区】三、JaCoCo 代码覆盖率统计与最低底线校验（LINE >= 50%）
// ------------------------------------------------------------------------------
jacoco {
    // 作用：锁定支持 Java 25 字节码插桩的 JaCoCo 工具版本（来自 gradle/libs.versions.toml [versions].jacoco）。
    toolVersion = jacocoToolVersion
}

// 作用：使用 plugins.withId("java") 确保只有当目标模块同时启用了 java/java-library 插件（来自 me.eneisyou.put-tool）后，
//   才去查找和定制 jacocoTestReport、jacocoTestCoverageVerification 与 check 任务，避免因插件声明顺序不同而报错。
plugins.withId("java") {
    // 作用：配置单模块覆盖率报告生成任务（./gradlew :<模块>:jacocoTestReport）。
    tasks.named<JacocoReport>("jacocoTestReport") {
        // 声明依赖关系：生成报告前必须先执行完单元测试 test 任务以产出执行数据。
        dependsOn(tasks.named("test"))
        // 作用：收集 build/jacoco/ 目录下所有 *.exec 覆盖率执行数据文件（单测产出 test.exec，如跑了集成测试也会合并 integrationTest.exec）。
        executionData.setFrom(
            fileTree(layout.buildDirectory) {
                include("jacoco/*.exec")
            }
        )
        // 作用：过滤待统计的编译产物目录，剔除上方 jacocoExcludedPatterns 中列出的无业务逻辑纯样板类。
        classDirectories.setFrom(
            files(
                classDirectories.files.map { dir ->
                    fileTree(dir) {
                        exclude(jacocoExcludedPatterns)
                    }
                }
            )
        )
        // 作用：同时产出 XML（供根模块 testCodeCoverageReport 聚合与 CI 分析）和 HTML（供开发者本地浏览器查看每行红绿覆盖情况）。
        reports {
            xml.required.set(true)
            html.required.set(true)
        }
    }

    // 作用：配置单模块覆盖率底线卡点校验任务（./gradlew :<模块>:jacocoTestCoverageVerification）。
    tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
        // 声明依赖关系：先产出覆盖率报告再做底线校验。
        dependsOn(tasks.named("jacocoTestReport"))
        // 使用与 jacocoTestReport 完全一致的执行数据与类目录排除清单，确保报告数字与门禁判定口径一致。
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
        // 作用：定义覆盖率失败条件规则（任一规则未达标即导致构建失败）。
        violationRules {
            rule {
                // 【规则级别】《工程规范》 排除纯 DTO/实体/启动类/AOT 生成类后，模块内核心业务代码的行覆盖率必须 >= 50%。
                limit {
                    // 按源代码“行（LINE）”维度统计覆盖率
                    counter = "LINE"
                    // 计算“已覆盖比例（COVEREDRATIO）”，取值范围 0.00 ~ 1.00
                    value = "COVEREDRATIO"
                    // 设定最低合格线为 0.50（即 50%）
                    minimum = "0.50".toBigDecimal()
                }
            }
        }
    }

    // 作用：将覆盖率底线校验挂载到 Gradle 标准聚合检验任务 check 上，使 ./gradlew check 自动包含覆盖率卡点。
    tasks.named("check") {
        dependsOn(tasks.named("jacocoTestCoverageVerification"))
    }
}
