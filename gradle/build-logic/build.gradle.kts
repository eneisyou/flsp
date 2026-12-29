// ==============================================================================
// 【文件定位】Gradle 9 本地约定插件工程构建脚本（gradle/build-logic/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层 -> 负责编译 gradle/build-logic/src/main/kotlin/*.gradle.kts 为可复用 Gradle 插件。
// - 【作用与原理】
//   1. 启用 Gradle 官方 kotlin-dsl 插件，自动将 src/main/kotlin/ 下以 .gradle.kts 结尾的预编译脚本插件
//      （Precompiled Script Plugins）按文件名注册为标准插件 ID（例如 me.eneisyou.put-tool.gradle.kts -> id("me.eneisyou.put-tool")）；
//   2. 把 4 个第三方 Gradle 插件 JAR 加入编译类路径，使各个约定插件脚本里可以直接写 plugins { id("...") }
//      以及类型安全的扩展块（如 spotless {}、spotbugs {}、BootBuildImage），并享受完整的 IDE 自动补全；
//   3. 通过辅助函数 pluginDep(...) 直接从 gradle/libs.versions.toml 的 [plugins] 读取版本号，不硬编码任何版本数字。
// - 【多对多关联文件】
//   * 版本来源：gradle/libs.versions.toml（[plugins] 区块），由 gradle/build-logic/settings.gradle.kts 注入为 libs
//   * 消费本文件引入插件 JAR 的脚本：
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.put-lint.gradle.kts（使用 spotless、spotbugs）
//     - gradle/build-logic/src/main/kotlin/me.eneisyou.sit-build.gradle.kts（使用 spring-boot、graalvm-native）
// ==============================================================================

// 导入 Gradle 延迟求值容器类型 Provider<T>（在真正解析依赖时才计算值，避免过早读取配置）
import org.gradle.api.provider.Provider
// 导入版本目录 [plugins] 条目对应的插件描述模型（包含 pluginId 与 version 两个属性）
import org.gradle.plugin.use.PluginDependency

// 作用：声明本插件工程启用的插件。
plugins {
    // 作用：启用 Gradle 官方 kotlin-dsl 插件。
    // 效果：自动引入 Kotlin 编译器和 Gradle API，并把 src/main/kotlin/*.gradle.kts 编译为可被主工程 id("...") 引用的本地插件。
    // 等效写法：反引号 `kotlin-dsl` 是 Kotlin DSL 生成的内置快捷访问器，完全等效于 id("org.gradle.kotlin.kotlin-dsl")；
    // 因为内置快捷访问器无需记完整组名且自动锁定与当前 Gradle 9.9.2 匹配的 Kotlin 版本，所以直接写 `kotlin-dsl`。
    `kotlin-dsl`
}

// 作用：将 gradle/libs.versions.toml 中 [plugins] 的条目转换为标准 Maven 坐标字符串 "<pluginId>:<pluginId>.gradle.plugin:<version>"。
// 目的与原因：在 build-logic 工程里引入外部插件供预编译脚本使用时，不能在 plugins {} 里直接写版本号，必须以普通依赖形式放进
//   dependencies { implementation(...) }；按照 Gradle Plugin Marker 规范拼接坐标后，就可以复用 [plugins] 里唯一的版本号。
// 参数 plugin：由 libs.plugins.xxx 返回的延迟提供者；返回值：可直接传给 implementation(...) 的坐标字符串提供者。
fun pluginDep(plugin: Provider<PluginDependency>): Provider<String> =
    plugin.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" }

// 作用：把外部 Gradle 插件的实现 JAR 加入本插件工程的编译和运行时类路径。
dependencies {
    // 引入 Spotless 插件 JAR（版本见 gradle/libs.versions.toml [versions].spotless），供 me.eneisyou.put-lint.gradle.kts 使用
    implementation(pluginDep(libs.plugins.spotless))
    // 引入 SpotBugs 插件 JAR（版本见 gradle/libs.versions.toml [versions].spotbugsPlugin），供 me.eneisyou.put-lint.gradle.kts 使用
    implementation(pluginDep(libs.plugins.spotbugs))

    // 引入 Spring Boot Gradle 插件 JAR（版本见 gradle/libs.versions.toml [versions].springBoot），供 me.eneisyou.sit-build.gradle.kts 使用
    implementation(pluginDep(libs.plugins.spring.boot))
    // 引入 GraalVM Native Build Tools 插件 JAR（版本见 gradle/libs.versions.toml [versions].graalvmNative），供 me.eneisyou.sit-build.gradle.kts 使用
    implementation(pluginDep(libs.plugins.graalvm.native))
}
