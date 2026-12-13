// ==============================================================================
// 【文件定位】功能卡 1：Java 25 基础编译与零容器单测约定插件（me.eneisyou.put-tool.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层（`gradle/build-logic` 5 张功能卡之一，对应 V 字模型 PUT 阶段基础能力）。
// - 【作用与原理】
//   给领取本卡的任意后端子模块一次性配齐 6 项 Java 25 基础开发与单测能力：
//   1. 启用 `java-library` 插件（支持区分 `api(...)` 对外契约与 `implementation(...)` 内部实现）；
//   2. 统一组织坐标 `group = "me.eneisyou"` 与 `version = "0.1.0-SNAPSHOT"`（刻意不含仓库名 `flsp`）；
//   3. 强制锁定 JDK 25 工具链、UTF-8 编码与 Spring Boot 4 必填编译参数 `-parameters`；
//   4. 导入 Spring Boot 4.2 官方 BOM 版本仲裁清单（只做版本对齐，绝不会把 Spring Jar 拖进纯 Java 的 `ja_lib_common`）；
//   5. 统一挂载编译期 Lombok（4 行完整作用域，运行期零开销）；
//   6. 统一配置 JUnit 5（Jupiter）平台与 Gradle 9 必填的 `junit-platform-launcher`。
// - 【调用链路】
//   - 领取模块：全部 12 个后端子模块（2 公共库 + 8 业务库 + 2 单体启动入口）都在顶部 `plugins { id("me.eneisyou.put-tool") }` 显式领取；
//   - 提供任务：`compileJava`、`test`（零 Docker 单元测试）、`javadoc`、`jar`。
// ==============================================================================

import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    // 【规则级别】《工程规范》 Java 多模块项目统一启用 `java-library` 严格隔离对外 API 与内部实现
    `java-library`
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val javaVersion = libs.findVersion("java").get().requiredVersion

// 【作用与原理】统一 Maven 组织坐标与版本号，与仓库名 `flsp` 解耦，方便公共库对外发布或跨项目复用
group = "me.eneisyou"
version = "0.1.0-SNAPSHOT"

// 【作用与原理】强制全后端使用 JDK 25 工具链编译和运行测试，确保本地 macOS 与 GitHub Actions Linux 字节码 100% 一致
extensions.configure<JavaPluginExtension> {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(javaVersion.toInt()))
    }
}

dependencies {
    // 【作用与原理】导入 Spring Boot 4.2 BOM 作为统一依赖版本对照表（纯版本约束，不会污染 `ja_lib_common` 的运行时类路径）
    "api"(platform(libs.findLibrary("spring-boot-bom").get()))

    // 【规则级别】《框架强制》 Gradle 中配置编译期 Lombok 必须写齐以下 4 行，运行期不打包 Lombok Jar
    "compileOnly"(libs.findLibrary("lombok").get())
    "annotationProcessor"(libs.findLibrary("lombok").get())
    "testCompileOnly"(libs.findLibrary("lombok").get())
    "testAnnotationProcessor"(libs.findLibrary("lombok").get())

    // 【规则级别】《框架强制》 Gradle 9 运行 JUnit 5 必须显式声明 `junit-platform-launcher`
    "testRuntimeOnly"(libs.findLibrary("junit-platform-launcher").get())
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    // 【规则级别】《框架强制》 Spring Boot 4 / Spring 7 / MyBatis / Spring AI 必须开启 `-parameters` 保留方法形参名，
    //   否则未显式写 name 的 `@PathVariable`、`@RequestParam` 与 `@ToolParam` 会在运行期报错
    options.compilerArgs.add("-parameters")
}

tasks.withType<Test>().configureEach {
    // 统一使用 JUnit 5（Jupiter）平台执行所有后端自动化测试
    useJUnitPlatform()
}
