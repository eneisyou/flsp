// ==============================================================================
// 【L1 文件定位】根工程统一构建约定脚本（Root Build Script）
// ------------------------------------------------------------------------------
// - 职责：根目录本身不产出业务代码（空壳总管），负责按模块角色分层注入构建规则：
//   1) 全 10 个子模块公共层：Java 25 Toolchain、UTF-8、`-parameters` 编译参数、Spring Boot 4.2 BOM、Lombok、JUnit 5；
//   2) `*_lib_*` 类库层（ja_lib_common / sp_lib_config）：普通库 JAR 打包 + 注释态 GitHub Packages `maven-publish` 发布模板；
//   3) `sp_svc_*` 微服务层（8 个对照服务）：Spring Boot 打包、GraalVM Native 插件、Actuator 探针与 OCI 原生镜像构建。
// - 上下游引用：
//   * 读取 gradle/libs.versions.toml（通过 `libs` 类型安全访问器）；
//   * 向下作用于 settings.gradle.kts 中 include 的全部 10 个子模块；
//   * 被 .github/workflows/ci.yaml 调用 `./gradlew test --no-daemon`；
//   * 被 .github/workflows/cd.yaml（注释态发布蓝图）调用 `:sp_svc_xxx:bootBuildImage` 生成云原生镜像。
// ==============================================================================

import org.gradle.api.plugins.JavaPluginExtension
import org.springframework.boot.gradle.tasks.bundling.BootBuildImage

// 【作用】在根工程预先声明外部插件版本号，但不直接应用到空壳根目录（`apply false`）。
// 【原理/Gradle 9 踩坑】Gradle 9 严格禁止对核心内置插件（如 `java-library`、`maven-publish`）写 `apply false`，
//         因此仅外部插件在此声明，内置插件留在下方 `subprojects { apply(...) }` 中按需应用。
// 【性质】[Gradle 9 强制]
plugins {
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.graalvm.native) apply false
}

// 【作用】从 gradle/libs.versions.toml 提取 Java 目标版本（"25"），供 Toolchain 与 Buildpacks 共享单一真相源
val javaVersion = libs.versions.java.get()

// ==============================================================================
// 【L2 第一层：全体 6 个 Java/Spring 子模块公共约定】
// ==============================================================================
subprojects {
    // 【作用】为每个子模块启用 `java-library` 插件（相比基础 `java` 插件，提供 `api(...)` 依赖传递语义）。
    // 【原理】类库模块（ja_lib_common / sp_lib_config）需要用 `api(...)` 暴露契约注解/基类给下游微服务，
    //         用 `implementation(...)` 隐藏内部实现细节，防止编译期类路径污染与非法越层调用。
    // 【性质】[生产规范]
    apply(plugin = "java-library")

    // 【作用】统一 Maven 坐标组织名（groupId）与版本号（version）。
    // 【原理】刻意不包含仓库名 flsp，确保任意类库模块日后拆分独立仓库发到 GitHub Packages 后坐标依然干净通用。
    // 【性质】[Maven 规范] `-SNAPSHOT` 后缀代表开发快照版（允许覆盖发布）；正式发版需改为如 `0.1.0`。
    group = "me.eneisyou"
    version = "0.1.0-SNAPSHOT"

    // 【作用】强制所有模块使用 JDK 25 工具链编译与运行，无论开发者本机 PATH 默认指向哪个 JDK。
    // 【性质】[生产规范] 保证本地 macOS 与 GitHub Actions ubuntu-latest 编译字节码 100% 一致。
    extensions.configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(javaVersion.toInt()))
        }
    }

    dependencies {
        // 【作用】引入 Spring Boot 4.2 BOM（仅作版本仲裁表，不会把 Spring Jar 打包进纯 Java 的 ja_lib_common）。
        // 【性质】[生产规范] 让所有子模块声明官方依赖时免写版本号，彻底杜绝依赖地狱。
        "api"(platform(rootProject.libs.spring.boot.bom))

        // 【作用】全模块统一配置 Lombok（编译期生成 @Slf4j / @Getter / @RequiredArgsConstructor 等样板代码）。
        // 【原理】`compileOnly` 确保运行时不带 Lombok Jar；`annotationProcessor` 让 javac 编译期触发 AST 改写；
        //         测试源码集需要单独配置 `testCompileOnly` 与 `testAnnotationProcessor`。
        // 【性质】[Gradle + Lombok 强制]
        "compileOnly"(rootProject.libs.lombok)
        "annotationProcessor"(rootProject.libs.lombok)
        "testCompileOnly"(rootProject.libs.lombok)
        "testAnnotationProcessor"(rootProject.libs.lombok)

        // 【作用】Gradle 9 要求显式声明 JUnit Platform 启动器，否则运行 `./gradlew test` 会报找不到测试引擎。
        // 【性质】[Gradle 9 强制]
        "testRuntimeOnly"(rootProject.libs.junit.platform.launcher)
    }

    tasks.withType<JavaCompile> {
        options.encoding = "UTF-8"
        // 【作用】编译期在字节码中保留方法参数原始名称（如 slug、id、category）。
        // 【原理/Spring Boot 4 强制】Spring MVC `@PathVariable`、`@RequestParam` 与 Spring AI `@ToolParam`
        //         若未显式写参数名，Spring 6.1+ / Boot 4 已彻底废弃通过调试符号猜参数名，
        //         必须开启 `-parameters`，否则运行时直接抛 IllegalArgumentException！
        // 【性质】[Spring Boot 4 强制]
        options.compilerArgs.add("-parameters")
    }

    tasks.withType<Test> {
        // 【作用】启用 JUnit 5 (Jupiter) 测试执行平台。
        // 【性质】[Spring Boot 4 强制]
        useJUnitPlatform()
    }
}

// ==============================================================================
// 【L2 第二层：仅针对 `*_lib_*` 共享类库模块的 Maven 发布约定（ja_lib_common / sp_lib_config）】
// ------------------------------------------------------------------------------
// 【核心架构概念：类库 JAR vs 微服务容器镜像】
// - 为什么 ja_lib_common 和 sp_lib_config **不能也无需**构建成 Docker / GraalVM Native 镜像？
//   1) 它们没有 `@SpringBootApplication` 启动类与 `main()` 入口，不存在独立运行进程；
//   2) 它们在编译/打包期被静态链接进下游 4 个 `sp_svc_*` 微服务的可执行产物里；
//   3) 当未来拆分为独立 GitHub 仓库时，它们的发布形态是 **Maven JAR -> GitHub Packages (Maven)**，
//      供下游服务在 settings.gradle.kts 中以 `implementation("me.eneisyou:ja_lib_common:0.1.0")` 消费。
// ------------------------------------------------------------------------------
// 【启用步骤】（未来把类库拆成独立仓库并准备发布到 GitHub Packages 时）：
//   1) 取消下方 `configure(...)` 块注释，并在文件顶部补充 `import org.gradle.api.publish.PublishingExtension`
//      与 `import org.gradle.api.publish.maven.MavenPublication`；
//   2) 确保 GitHub 仓库已创建（如 eneisyou/ja_lib_common），并在本地 ~/.gradle/gradle.properties
//      配置具备 `write:packages` 权限的 gpr.user / gpr.key（或使用 CI 自动注入的 GITHUB_TOKEN）；
//   3) 执行 `./gradlew :ja_lib_common:publish` 或 `./gradlew :sp_lib_config:publish` 推送制品。
// ==============================================================================
/*
configure(subprojects.filter { it.name.contains("_lib_") }) {
    apply(plugin = "maven-publish")

    extensions.configure<PublishingExtension> {
        publications {
            create<MavenPublication>("gpr") {
                // 【作用】打包标准普通 JAR + 自动生成包含 api/implementation 传递依赖关系的 pom.xml
                from(components["java"])
                // 【说明】最终 Maven 坐标为 `me.eneisyou:ja_lib_common:0.1.0-SNAPSHOT` 或 `me.eneisyou:sp_lib_config:...`
            }
        }
        repositories {
            maven {
                name = "GitHubPackages"
                // 【原理】按模块名自动映射到对应独立仓库（例如 eneisyou/ja_lib_common 或 eneisyou/sp_lib_config）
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
// 【L2 第三层：仅针对 4 个 `sp_svc_*` 可独立部署微服务的统一约定】
// ------------------------------------------------------------------------------
// 【原理】只有具备独立入口与监听端口的微服务才需要构建 Fat JAR / GraalVM Native OCI 容器镜像，
//         因此按命名前缀 `sp_svc_` 精准过滤，实现「约定优于配置（Convention over Configuration）」。
// ==============================================================================
configure(subprojects.filter { it.name.startsWith("sp_svc_") }) {
    apply(plugin = "org.springframework.boot")      // 赋予 bootRun / bootJar / bootBuildImage 任务
    apply(plugin = "org.graalvm.buildtools.native") // 赋予 processAot / nativeCompile 提前编译能力

    dependencies {
        // 【联动】当前 Monorepo 内直接源码依赖两个共享库；若未来拆仓，此处改为 Maven 坐标：
        //         "implementation"("me.eneisyou:ja_lib_common:0.1.0")
        //         "implementation"("me.eneisyou:sp_lib_config:0.1.0")
        "implementation"(project(":ja_lib_common"))
        "implementation"(project(":sp_lib_config"))
        // 【作用】全微服务标配 Actuator，对外提供 `/actuator/health` 供 GCP Cloud Run / 阿里云 FC / K8s 健康探针调用
        "implementation"(rootProject.libs.spring.boot.starter.actuator)
        "testImplementation"(rootProject.libs.spring.boot.starter.test)
    }

    // --------------------------------------------------------------------------
    // 【对照方案 A】Cloud Native Buildpacks 零 Dockerfile 构建 OCI / GraalVM Native 镜像
    // 【原理】执行 `./gradlew :sp_svc_resume_jpa:bootBuildImage` 时，Spring Boot 自动拉取 Paketo
    //         Builder 容器，在容器内完成 AOT + GraalVM 原生编译并产出最小化 OCI 镜像。
    //         对照方案 B（手控多阶段构建）见 docker/native.Dockerfile。
    // 【联动】被 .github/workflows/cd.yaml 的云原生双推发布流水线调用。
    // --------------------------------------------------------------------------
    tasks.named<BootBuildImage>("bootBuildImage") {
        // 【作用】把模块名下划线转为中划线（sp_svc_resume_jpa -> sp-svc-resume-jpa），不含仓库名 flsp。
        //         同时支持通过 `-PimageName=...` 在 CD 流水线中覆盖镜像名与不可变 `:sha-<short_sha>` 标签，
        //         或推送到阿里云 ACR / 谷歌云 Artifact Registry。
        // 【性质】[云原生规范] 对齐 spring.application.name 及 Cloud Run / K8s DNS 仅允许中划线的约束。
        val defaultImageName = "ghcr.io/eneisyou/${project.name.replace('_', '-')}:${project.version}"
        imageName.set(providers.gradleProperty("imageName").orNull ?: defaultImageName)

        // 【作用】默认本地构建只留在本地 Docker Daemon 供验证，不推送远端；
        //         仅在 CD 传参 `-PpublishImage=true` 时才推送到远端镜像仓库。
        publish.set(providers.gradleProperty("publishImage").orNull == "true")

        environment.set(
            mapOf(
                // 【作用】默认编译为 GraalVM Native 原生镜像（毫秒级冷启动，适配 Serverless 缩容到零）；
                //         若需快速本地调试传统 JVM 镜像，可传 `-PnativeImage=false`。
                "BP_NATIVE_IMAGE" to (providers.gradleProperty("nativeImage").orNull ?: "true"),
                "BP_JVM_VERSION" to javaVersion
            )
        )

        docker {
            publishRegistry {
                // 【作用】优先读取 Gradle 属性（gpr.user/gpr.key），其次回落到 GitHub Actions 自动注入的 GITHUB_ACTOR / GITHUB_TOKEN
                username.set(providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR"))
                password.set(providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN"))
            }
        }
    }
}
