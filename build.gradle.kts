// ==============================================================================
// 【文件定位】后端 10 模块统一构建约定脚本（build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：仓库根目录 -> 后端统一构建规则配置（根目录本身不写任何 Java 业务代码）。
// - 【作用与原理】
//   按模块角色分 3 层自动给 `settings.gradle.kts` 注册的全部 10 个后端子模块注入公共构建配置：
//   1. 全体 10 个子模块公共层：统一锁定 Java 25 工具链、UTF-8 编码、`-parameters` 编译参数、
//      Spring Boot 4.2 版本清单（BOM）、Lombok 注解处理器以及 JUnit 5 测试平台；
//   2. 公共类库层（`ja_lib_common`、`sp_lib_config`）：保持普通库 JAR 打包，并附带未来拆仓可用的
//      GitHub Packages `maven-publish` 发布模板（注释态）；
//   3. 8 个独立微服务层（全部 `sp_svc_*`）：自动启用 Spring Boot 打包与 GraalVM 原生编译插件、
//      注入公共库与 Actuator 健康检查端点，并统一配置 Cloud Native Buildpacks 容器镜像构建任务。
// - 【调用链路】
//   * 读取 `gradle/libs.versions.toml` 里的依赖与插件版本号；
//   * 向下作用于 `settings.gradle.kts` 中 `include(...)` 的全部 10 个后端模块；
//   * 被 `.github/workflows/ci.yaml` 调用 `./gradlew test --no-daemon`，以及被 `.github/workflows/cd.yaml` 调用 `bootBuildImage`。
// ==============================================================================

import org.gradle.api.plugins.JavaPluginExtension
import org.springframework.boot.gradle.tasks.bundling.BootBuildImage

// 【作用与原理】在根脚本里预先声明外部插件版本号，加上 `apply false` 表示“先下载准备好，但不直接用到空根目录上”，
//   等到下面 `configure(subprojects.filter { ... })` 里再只应用给 8 个 `sp_svc_*` 微服务。
// 【避坑提醒】Gradle 9 严禁对内置核心插件（如 `java-library`、`maven-publish`）写 `apply false`，
//   因此这里只声明外部插件，内置插件留在下方 `subprojects` 里用 `apply(plugin = ...)` 按需开启。
// 【规则级别】[框架强制] Gradle 9 插件声明规则。
plugins {
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.graalvm.native) apply false
}

// 【作用与原理】从 `gradle/libs.versions.toml` 读出唯一的 Java 目标版本号（`"25"`），同时供编译器工具链和容器构建复用。
val javaVersion = libs.versions.java.get()

// ==============================================================================
// 【分区】第一层：全体 10 个 Java/Spring 子模块的共同约定
// ==============================================================================
subprojects {
    // 【作用与原理】给所有后端子模块开启 `java-library` 插件（相比基础 `java` 插件，额外提供 `api(...)` 依赖传递能力），
    //   让 `ja_lib_common` 和 `sp_lib_config` 能通过 `api(...)` 把对外暴露的注解传递下去，并用 `implementation(...)` 隐藏内部依赖。
    // 【规则级别】[工程规范] Java 多模块项目统一启用 `java-library`。
    apply(plugin = "java-library")

    // 【作用与原理】统一 Maven 组织坐标（`group`）和版本号（`version`），刻意不带仓库名 `flsp`，方便未来拆仓复用。
    // 【规则级别】[工程规范] `-SNAPSHOT` 表示开发中的快照版（允许覆盖发布）；正式发版时改为 `0.1.0` 等不可变版本号。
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
        //   `compileOnly` 保证最终运行时不会把 Lombok Jar 打进产物，`annotationProcessor` 让 `javac` 在编译时执行代码生成；
        //   测试代码需要单独再配 `testCompileOnly` 和 `testAnnotationProcessor`。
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
}

// ==============================================================================
// 【分区】第二层：共享类库模块（ja_lib_common / sp_lib_config）的 Maven 发布模板（注释态）
// ------------------------------------------------------------------------------
// 【对比学习】为什么类库模块发的是 Maven JAR，而不是 Docker / GraalVM 容器镜像？
//   1. `ja_lib_common` 和 `sp_lib_config` 没有 `@SpringBootApplication` 启动类和 `main()` 入口，不能作为独立进程运行；
//   2. 在当前 Monorepo 里，它们会被直接编译打包进 8 个 `sp_svc_*` 微服务里；
//   3. 未来把它们拆成独立 GitHub 仓库后，发布产物是标准 Maven JAR 到 GitHub Packages，
//      供下游服务通过 `implementation("me.eneisyou:ja_lib_common:0.1.0")` 引入。
//
// 启用步骤（未来拆仓并准备把类库发布到 GitHub Packages 时）：
//   1. 取消下面整段注释，并在文件顶部补上 `import org.gradle.api.publish.PublishingExtension`
//      和 `import org.gradle.api.publish.maven.MavenPublication`；
//   2. 在 GitHub 建好对应仓库（如 `eneisyou/ja_lib_common`），在 `~/.gradle/gradle.properties` 配好
//      具备 `write:packages` 权限的 `gpr.user` 与 `gpr.key`（或在 CI 用 `GITHUB_TOKEN`）；
//   3. 运行 `./gradlew :ja_lib_common:publish` 或 `./gradlew :sp_lib_config:publish` 即可推送。
// ==============================================================================
/*
configure(subprojects.filter { it.name.contains("_lib_") }) {
    apply(plugin = "maven-publish")

    extensions.configure<PublishingExtension> {
        publications {
            create<MavenPublication>("gpr") {
                // 打包标准类库 JAR 并自动生成包含 api/implementation 依赖关系的 pom.xml
                from(components["java"])
            }
        }
        repositories {
            maven {
                name = "GitHubPackages"
                // 按模块名自动对应到独立仓库（例如 eneisyou/ja_lib_common 或 eneisyou/sp_lib_config）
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
// 【分区】第三层：全部 8 个 `sp_svc_*` 独立微服务的统一构建与容器镜像约定
// ------------------------------------------------------------------------------
// 【作用与原理】按目录名前缀 `sp_svc_` 自动选中全部 8 个微服务，一次性为它们配置 Spring Boot 插件、
//   GraalVM 原生编译插件、公共库依赖、健康检查探针和 Buildpacks 原生容器镜像构建任务，省去在 8 个子脚本里重复粘贴。
// ==============================================================================
configure(subprojects.filter { it.name.startsWith("sp_svc_") }) {
    apply(plugin = "org.springframework.boot")      // 提供 bootRun / bootJar / bootBuildImage 任务
    apply(plugin = "org.graalvm.buildtools.native") // 提供 processAot / nativeCompile 原生提前编译能力

    dependencies {
        // 【依赖来源】当前 Monorepo 内源码直连两个公共库；未来拆仓后改成下面两行 Maven 坐标即可：
        //   "implementation"("me.eneisyou:ja_lib_common:0.1.0")
        //   "implementation"("me.eneisyou:sp_lib_config:0.1.0")
        "implementation"(project(":ja_lib_common"))
        "implementation"(project(":sp_lib_config"))
        // 为全部 8 个微服务统一提供 `/actuator/health` 健康检查端点，供云平台与 Docker 探活
        "implementation"(rootProject.libs.spring.boot.starter.actuator)
        "testImplementation"(rootProject.libs.spring.boot.starter.test)
    }

    // --------------------------------------------------------------------------
    // 【对比学习】原生容器镜像打包方案 A：Cloud Native Buildpacks（免写 Dockerfile）
    //   运行 `./gradlew :sp_svc_resume_jpa:bootBuildImage` 时，Spring Boot 会自动拉取 Paketo 构建镜像，
    //   在容器里完成 Spring AOT + GraalVM 原生编译并输出极简 OCI 容器镜像。
    //   需要手动精细控制底层系统库或证书时，可对照使用方案 B：`docker/native.Dockerfile`。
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
                // 优先读取本机 Gradle 属性 `gpr.user`/`gpr.key`，CI 环境下自动回退读取 `GITHUB_ACTOR`/`GITHUB_TOKEN`
                username.set(providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR"))
                password.set(providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN"))
            }
        }
    }
}
