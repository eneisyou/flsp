// ==============================================================================
// 【文件定位】后端 10 模块统一构建、质量门禁与测试分层约定脚本（build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：仓库根目录 -> 后端统一构建规则配置（根目录本身不写任何 Java 业务代码）。
// - 【作用与原理】
//   按模块角色分 3 层自动给 `settings.gradle.kts` 注册的全部 10 个后端子模块注入公共构建与质量门禁配置：
//   1. 全体 10 个子模块公共层：
//      - 统一锁定 Java 25 工具链、UTF-8 编码、`-parameters` 编译参数、Spring Boot 4.2 BOM、Lombok 与 JUnit 5；
//      - 统一挂载三大企业级静态与质量门禁：Spotless（温和代码格式检查，不破坏中文教学注释与 ASCII 图）、
//        SpotBugs（Java 25 字节码缺陷扫描，配合 `config/spotbugs/exclude.xml`）以及 JaCoCo（测试覆盖率报告与最低底线校验）；
//      - 根项目启用 `jacoco-report-aggregation`，运行 `./gradlew testCodeCoverageReport` 可一键生成全后端 10 模块聚合覆盖率报告；
//   2. 公共类库层（`ja_lib_common`、`sp_lib_config`）：保持普通库 JAR 打包，并保留
//      GitHub Packages `maven-publish` 发布模板（注释态，便于需要对外发布通用库给其他项目复用时启用）；
//   3. 8 个独立微服务层（全部 `sp_svc_*`）：
//      - 自动启用 Spring Boot、GraalVM 原生编译与 Gradle 9 内置 `jvm-test-suite` 插件；
//      - 严格切分测试金字塔：`src/test/java`（`./gradlew test`）只跑零 Docker 快速单测与内存切片测试；
//        `src/integrationTest/java`（`./gradlew integrationTest`）专门承载真实 Docker Testcontainers 与 Playwright for Java 浏览器集成测试；
//      - 全部校验项统一收口到标准命令 `./gradlew check --no-daemon`（含 Spotless + SpotBugs + UT + IT + JaCoCo 覆盖率校验）。
// - 【调用链路】
//   * 读取 `gradle/libs.versions.toml` 里的依赖与插件版本号，以及 `config/spotbugs/exclude.xml`、`lombok.config`；
//   * 向下作用于 `settings.gradle.kts` 中 `include(...)` 的全部 10 个后端模块；
//   * 被 `.github/workflows/ci.yaml` 与 `.github/workflows/cd.yaml` 直接调用。
// ==============================================================================

import com.diffplug.gradle.spotless.SpotlessExtension
import com.github.spotbugs.snom.Confidence
import com.github.spotbugs.snom.Effort
import com.github.spotbugs.snom.SpotBugsExtension
import com.github.spotbugs.snom.SpotBugsTask
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.plugins.jvm.JvmTestSuite
import org.gradle.api.reporting.ReportingExtension
import org.gradle.testing.base.TestingExtension
import org.gradle.testing.jacoco.plugins.JacocoCoverageReport
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.springframework.boot.gradle.tasks.bundling.BootBuildImage

// 【作用与原理】在根脚本里预先声明外部插件版本号，加上 `apply false` 表示“先下载准备好，但不直接用到空根目录上”，
//   等到下面 `subprojects` / `configure(...)` 里再按需应用给子模块；根目录本身仅开启 `jacoco-report-aggregation`
//   用于把 10 个子模块的覆盖率合并输出为一份总报告。
// 【避坑提醒】Gradle 9 严禁对内置核心插件（如 `java-library`、`jacoco`、`jvm-test-suite`）写 `apply false`，
//   因此内置插件留在下方 `subprojects` 里用 `apply(plugin = ...)` 按需开启。
// 【规则级别】[框架强制] Gradle 9 插件声明规则。
plugins {
    id("jacoco-report-aggregation")
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.graalvm.native) apply false
    alias(libs.plugins.spotless) apply false
    alias(libs.plugins.spotbugs) apply false
}

// 【作用与原理】从 `gradle/libs.versions.toml` 读出唯一的 Java 目标版本号（`"25"`）与工具版本号，供全局复用。
val javaVersion = libs.versions.java.get()
val jacocoToolVersion = libs.versions.jacoco.get()
val spotbugsToolVersion = libs.versions.spotbugsEngine.get()

// 【作用与原理】配置根目录 JaCoCo 聚合覆盖率报告，把全部 10 个后端子模块都加入聚合来源。
//   执行 `./gradlew testCodeCoverageReport --no-daemon` 后可在
//   `build/reports/jacoco/testCodeCoverageReport/html/index.html` 查看全仓后端总覆盖率。
extensions.configure<JacocoPluginExtension> {
    toolVersion = jacocoToolVersion
}

dependencies {
    subprojects.forEach { sub ->
        "jacocoAggregation"(sub)
    }
}

// 【作用与原理】在空根项目上显式注册聚合覆盖率报告任务 `testCodeCoverageReport`，汇总全部 10 个后端子模块的覆盖率数据。
extensions.configure<ReportingExtension> {
    reports {
        register<JacocoCoverageReport>("testCodeCoverageReport") {
            testSuiteName.set("test")
        }
    }
}

// 【作用与原理】统一排除纯框架样板/启动类/数据载体，避免覆盖率数字被“无业务逻辑的纯构造器/DTO/实体”干扰。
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

// ==============================================================================
// 【分区】第一层：全体 10 个 Java/Spring 子模块的共同约定与静态/覆盖率质量门禁
// ==============================================================================
subprojects {
    // 【作用与原理】给所有后端子模块开启 `java-library`、`jacoco`、`spotless` 与 `spotbugs` 四个基础工程插件。
    // 【规则级别】[工程规范] Java 多模块项目统一启用 `java-library` 以区分 `api(...)` 对外契约与 `implementation(...)` 内部实现。
    apply(plugin = "java-library")
    apply(plugin = "jacoco")
    apply(plugin = "com.diffplug.spotless")
    apply(plugin = "com.github.spotbugs")

    // 【作用与原理】统一 Maven 组织坐标（`group`）和版本号（`version`），刻意不带仓库名 `flsp`，便于模块保持高内聚并支持对外发布复用。
    group = "me.eneisyou"
    version = "0.1.0-SNAPSHOT"

    // 【作用与原理】强制全部 10 个子模块使用 JDK 25 工具链编译和运行测试，不受开发者电脑默认 `JAVA_HOME` 影响，
    //   确保本地 macOS 与 GitHub Actions Linux 上编出来的字节码完全一致。
    extensions.configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(javaVersion.toInt()))
        }
    }

    dependencies {
        // 【作用与原理】导入 Spring Boot 4.2 官方版本清单（BOM）作为统一版本仲裁表；
        //   注意 BOM 只是一份版本对照表，并不会把任何 Spring Jar 打包进纯 Java 的 `ja_lib_common`。
        "api"(platform(rootProject.libs.spring.boot.bom))

        // 【作用与原理】全后端统一配置 Lombok（仅在编译阶段生成 `@Slf4j`、`@Getter`、`@RequiredArgsConstructor` 等代码）：
        //   `compileOnly` 保证最终运行时不会把 Lombok Jar 打进产物，`annotationProcessor` 让 `javac` 在编译时执行代码生成。
        // 【规则级别】[框架强制] Gradle 中配置 Lombok 必须写齐下面 4 行。
        "compileOnly"(rootProject.libs.lombok)
        "annotationProcessor"(rootProject.libs.lombok)
        "testCompileOnly"(rootProject.libs.lombok)
        "testAnnotationProcessor"(rootProject.libs.lombok)

        // 【避坑提醒】Gradle 9 要求显式声明 `junit-platform-launcher`，如果漏掉这一行，运行 `./gradlew test` 会报找不到测试启动器。
        // 【规则级别】[框架强制] Gradle 9 运行 JUnit 5 必填项。
        "testRuntimeOnly"(rootProject.libs.junit.platform.launcher)
    }

    tasks.withType<JavaCompile> {
        options.encoding = "UTF-8"
        // 【避坑提醒】开启 `-parameters` 后，编译器会把方法参数的原始名字（如 `slug`、`id`、`keyword`）保留进 `.class` 字节码！
        //   Spring Framework 6.1+ / Spring Boot 4 已彻底移除“靠调试信息猜参数名”的旧做法；
        //   如果漏掉 `-parameters`，凡是没写明名字的 `@PathVariable`、`@RequestParam`、MyBatis 参数或 Spring AI `@ToolParam` 都会在运行时直接报错！
        // 【规则级别】[框架强制] Spring Boot 4 后端项目必须开启 `-parameters`。
        options.compilerArgs.add("-parameters")
    }

    tasks.withType<Test> {
        // 【作用与原理】指定使用 JUnit 5（Jupiter）平台执行所有后端自动化测试。
        useJUnitPlatform()
    }

    // --------------------------------------------------------------------------
    // 【分区】1.1 Spotless 温和代码格式守门员（兼顾教学注释与零风格漂移）
    // 【作用与原理】为什么这里刻意不使用强制 80/100 列折行的 googleJavaFormat？
    //   因为本项目定位为“代码即教材”，包含大量中文 11 标签教学注释与 ASCII 架构流程图；
    //   强制自动折行会把中文注释和流程图打散。改用温和规则组合（清理无用 import、统一 4 空格缩进、
    //   清理行尾空白、保证文件末尾换行），既保持代码整洁，又完整保护教学可读性。
    // 【调用链路】执行 `./gradlew spotlessCheck` 检查格式，执行 `./gradlew spotlessApply` 自动一键修复。
    // --------------------------------------------------------------------------
    extensions.configure<SpotlessExtension> {
        java {
            target("src/*/java/**/*.java")
            removeUnusedImports()
            leadingTabsToSpaces(4)
            trimTrailingWhitespace()
            endWithNewline()
        }
    }

    // --------------------------------------------------------------------------
    // 【分区】1.2 SpotBugs 字节码级静态缺陷扫描（支持 Java 25）
    // 【作用与原理】在 `compileJava` 编译出 `.class` 文件后直接分析字节码，拦截空指针、资源泄漏、
    //   错误等值比较等潜在 Bug；只对生产代码 `spotbugsMain` 启用严格卡控，避免测试代码里的 Mockito/Testcontainers
    //   写法触发无关误报。过滤规则统一收口在根目录 `config/spotbugs/exclude.xml`。
    // --------------------------------------------------------------------------
    extensions.configure<SpotBugsExtension> {
        toolVersion.set(spotbugsToolVersion)
        ignoreFailures.set(false)
        effort.set(Effort.DEFAULT)
        reportLevel.set(Confidence.MEDIUM)
        excludeFilter.set(rootProject.file("config/spotbugs/exclude.xml"))
    }

    tasks.withType<SpotBugsTask>().configureEach {
        // 只对主源码集开启静态缺陷门禁，关闭测试源码集的 SpotBugs 扫描以防误报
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

    // --------------------------------------------------------------------------
    // 【分区】1.3 JaCoCo 覆盖率统计与最低底线校验（Java 25 兼容）
    // 【作用与原理】
    //   1. `jacocoTestReport` 收集本模块已执行的 `jacoco/*.exec`（若仅跑了 `test` 则统计单测覆盖率，
    //      若同时跑了 `integrationTest` 则自动把两者覆盖率合并统计），输出 HTML 与 XML 报告；
    //   2. `jacocoTestCoverageVerification` 设定务实的“代码行覆盖率防线”（LINE >= 50%），防止新增大段未经测试的
    //      业务逻辑混入主干；同时配合根目录 `lombok.config` 自动排除 Lombok 生成代码。
    // 【避坑提醒】不要盲目追求 100% 覆盖率而去写无意义的 Getter/Setter 凑数测试，核心业务分支与异常路径测透才是关键。
    // --------------------------------------------------------------------------
    extensions.configure<JacocoPluginExtension> {
        toolVersion = jacocoToolVersion
    }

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
                // 【规则级别】[工程规范] 兜底防线：排除纯 DTO/实体/启动类后，业务代码行覆盖率不得低于 50%
                limit {
                    counter = "LINE"
                    value = "COVEREDRATIO"
                    minimum = "0.50".toBigDecimal()
                }
            }
        }
    }

    // 将覆盖率门禁统一收口到 `./gradlew check` 标准质量入口（`spotlessCheck` 和 `spotbugsMain` 已由各自插件自动挂入 `check`）
    tasks.named("check") {
        dependsOn(tasks.named("jacocoTestCoverageVerification"))
    }
}

// ==============================================================================
// 【分区】第二层：共享类库模块（ja_lib_common / sp_lib_config）的 Maven 发布模板（注释态）
// ------------------------------------------------------------------------------
// 【对比学习】为什么类库模块发布的是 Maven JAR，而不是 Docker / GraalVM 容器镜像？
//   1. `ja_lib_common` 和 `sp_lib_config` 没有 `@SpringBootApplication` 启动类和 `main()` 入口，不能作为独立进程运行；
//   2. 本仓库长期坚持 Monorepo + 多模块开发，仓库内 8 个 `sp_svc_*` 微服务直接通过源码依赖编译打包这两个公共库；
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

// ==============================================================================
// 【分区】第三层：全部 8 个 `sp_svc_*` 独立微服务的统一构建、测试分层与容器镜像约定
// ------------------------------------------------------------------------------
// 【作用与原理】按目录名前缀 `sp_svc_` 自动选中全部 8 个微服务，一次性为它们配置：
//   1. Spring Boot、GraalVM 原生编译与 Gradle 9 内置 `jvm-test-suite` 插件；
//   2. `src/integrationTest/java` 独立集成测试套件（与 `src/test/java` 零容器单测彻底隔离）；
//   3. 公共库依赖、Actuator 健康检查探针与 Cloud Native Buildpacks 容器镜像任务。
// ==============================================================================
configure(subprojects.filter { it.name.startsWith("sp_svc_") }) {
    apply(plugin = "org.springframework.boot")      // 提供 bootRun / bootJar / bootBuildImage 任务
    apply(plugin = "org.graalvm.buildtools.native") // 提供 processAot / nativeCompile 原生提前编译能力
    apply(plugin = "jvm-test-suite")                // Gradle 9 官方内置测试套件插件，声明独立的 integrationTest 源码集

    dependencies {
        // 【依赖来源】在长期 Monorepo 内通过 `project(...)` 源码直连两个公共库；若外部项目消费已发布 JAR，则改为对应 Maven 坐标即可
        "implementation"(project(":ja_lib_common"))
        "implementation"(project(":sp_lib_config"))
        // 为全部 8 个微服务统一提供 `/actuator/health` 健康检查端点，供云平台与 Docker 探活
        "implementation"(rootProject.libs.spring.boot.starter.actuator)
        "testImplementation"(rootProject.libs.spring.boot.starter.test)
    }

    // --------------------------------------------------------------------------
    // 【分区】3.1 Gradle 9 `jvm-test-suite` 独立集成测试分层（src/integrationTest/java）
    // 【作用与原理】
    //   - `src/test/java`（运行 `./gradlew test`）：零 Docker 快速反馈层（纯单元测试、MockMvc、@DataJpaTest/H2、
    //     安全过滤链、CloudEvents 编解码与内存切片测试），本地敲代码随时秒跑；
    //   - `src/integrationTest/java`（运行 `./gradlew integrationTest`）：真实外部依赖层（Testcontainers 真实
    //     PostgreSQL 17 / Redis 7 容器测试，以及 Playwright for Java 真实 Chromium 浏览器后台验收测试），
    //     严禁写 `disabledWithoutDocker = true`，确保 CI 与发布流水线中如果 Docker 不可用直接失败暴露问题，绝不假绿跳过！
    // 【调用链路】`./gradlew check` 会自动依次执行 `spotlessCheck` + `spotbugsMain` + `test` + `integrationTest` + `jacocoTestCoverageVerification`。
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
                            // 【作用与原理】把宿主机传入的容器联调地址与 Playwright 控制变量透传到 JUnit 测试进程，
                            //   让 Playwright IT 既能在 CI 单独起本服务测试（未传 ADMIN_URL），也能在 CD 中直接验证已启动的真实容器栈（传入 ADMIN_URL）。
                            listOf(
                                "ADMIN_URL",
                                "ADMIN_USERNAME",
                                "ADMIN_PASSWORD",
                                "RESUME_API_URL",
                                "VISITOR_API_URL",
                                "TWIN_API_URL",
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

    // 【作用与原理】让 `integrationTest` 继承主代码和 `test` 的通用测试框架/Lombok 依赖，避免在 8 个子模块里重复粘贴；
    //   但反向不继承，确保 Testcontainers 与 Playwright 依赖不会污染轻量的 `src/test/java` 编译类路径。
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

    tasks.named("check") {
        dependsOn(tasks.named("integrationTest"))
    }

    // 【避坑提醒】使用 mustRunAfter 而非 dependsOn：
    //   1. 本地离线执行 `./gradlew test jacocoTestReport` 时不会强制触发需要 Docker 的 `integrationTest`；
    //   2. 完整执行 `./gradlew check` 时则强制等待 `integrationTest` 写完 `jacoco/integrationTest.exec` 后再生成报告，避免并发读写冲突。
    tasks.named<JacocoReport>("jacocoTestReport") {
        mustRunAfter(tasks.named("integrationTest"))
    }
    tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
        mustRunAfter(tasks.named("integrationTest"))
    }

    // --------------------------------------------------------------------------
    // 【分区】3.2 Cloud Native Buildpacks 原生容器镜像打包任务（免写 Dockerfile）
    // 【对比学习】
    //   运行 `./gradlew :sp_svc_resume_jpa:bootBuildImage` 时，Spring Boot 会自动拉取 Paketo 构建镜像，
    //   在容器里完成 Spring AOT + GraalVM 原生编译并输出极简 OCI 容器镜像。
    //   需要手动精细控制底层系统库或证书时，可对照使用 `docker/native.Dockerfile`。
    // --------------------------------------------------------------------------
    tasks.named<BootBuildImage>("bootBuildImage") {
        // 把模块名里的下划线转成中划线（sp_svc_resume_jpa -> sp-svc-resume-jpa），不含仓库名 flsp，
        // 符合 Kubernetes、GCP Cloud Run 和容器镜像仓只允许中划线的命名规范；CD 流水线可用 `-PimageName=...` 覆盖。
        val defaultImageName = "ghcr.io/eneisyou/${project.name.replace('_', '-')}:${project.version}"
        imageName.set(providers.gradleProperty("imageName").orNull ?: defaultImageName)

        // 本地构建默认只保存在本机 Docker 中不自动推送；只有在 CD 流水线显式传入 `-PpublishImage=true` 时才推到远端仓库
        publish.set(providers.gradleProperty("publishImage").orNull == "true")

        environment.set(
            mapOf(
                // 默认打 GraalVM 原生容器镜像（几十毫秒冷启动）；若本地想快速调试普通 JVM 镜像，可传 `-PnativeImage=false`
                "BP_NATIVE_IMAGE" to (providers.gradleProperty("nativeImage").orNull ?: "true"),
                "BP_JVM_VERSION" to javaVersion
            )
        )

        docker {
            publishRegistry {
                username.set(providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR"))
                password.set(providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN"))
            }
        }
    }
}

// ==============================================================================
// 【分区】第四层：仓库级文档辅助脚本挂载（PlantUML 本地渲染服务器启停）
// ------------------------------------------------------------------------------
// 【作用与原理】仅在根项目引入零第三方插件依赖的 `gradle/plantuml.gradle.kts`（绝不写进 `subprojects {}`），
//   提供 `./gradlew startPlantumlServer` 与 `./gradlew stopPlantumlServer` 任务，供 VS Code 预览架构图。
// ==============================================================================
apply(from = "gradle/plantuml.gradle.kts")
