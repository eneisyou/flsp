// ==============================================================================
// 【文件定位】Gradle 9 约定插件工程构建脚本（gradle/build-logic/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层（仅负责把 `src/main/kotlin/` 下的 5 张功能卡编译成可复用插件）。
// - 【作用与原理】
//   1. 启用官方 `kotlin-dsl` 插件：自动把 `src/main/kotlin/me.eneisyou.<名称>.gradle.kts`
//      编译成可在各模块顶部 `plugins { id("me.eneisyou.<名称>") }` 直接领用的标准 Gradle 插件；
//   2. 引入 4 个第三方 Gradle 插件 Jar（Spotless、SpotBugs、Spring Boot、GraalVM Native），
//      其版本号全部通过 `pluginDep(libs.plugins.*)` 自动从 `gradle/libs.versions.toml` 转换而来，零重复硬编码！
// - 【调用链路】
//   本文件声明的插件类路径 → 供给 `me.eneisyou.put-lint`（Spotless/SpotBugs）与
//   `me.eneisyou.sit-build`（Spring Boot/GraalVM Native）享受 100% 类型安全编译与 IDE 补全。
// ==============================================================================

import org.gradle.api.provider.Provider
import org.gradle.plugin.use.PluginDependency

plugins {
    `kotlin-dsl`
}

// 【作用与原理】Gradle 约定插件工程中，外部插件需以 Maven 坐标形式加入 `implementation(...)`；
//   利用 Gradle Plugin Marker 标准规则 `<pluginId>:<pluginId>.gradle.plugin:<version>`，
//   直接把 `gradle/libs.versions.toml` 的 `[plugins]` 别名转成依赖坐标，彻底免去手写重复版本号！
fun pluginDep(plugin: Provider<PluginDependency>): Provider<String> =
    plugin.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" }

dependencies {
    // 供给 `me.eneisyou.put-lint.gradle.kts`：代码格式检查与 Java 25 字节码缺陷扫描
    implementation(pluginDep(libs.plugins.spotless))
    implementation(pluginDep(libs.plugins.spotbugs))

    // 供给 `me.eneisyou.sit-build.gradle.kts`：Spring Boot 单体打包与 GraalVM AOT / 原生镜像能力
    implementation(pluginDep(libs.plugins.spring.boot))
    implementation(pluginDep(libs.plugins.graalvm.native))
}
