// ==============================================================================
// 【文件定位】功能卡 4：Spring Boot 可执行单体与 OCI 镜像打包约定插件（me.eneisyou.sit-build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层（`gradle/build-logic` 5 张功能卡之一，仅限 2 个最终启动模块领取）。
// - 【作用与原理】
//   全后端 12 个模块中，只有 `sp_app_flsp_mybatis` 与 `sp_app_flsp_jpa` 领取本卡，严格防止业务域库乱打镜像：
//   1. 启用 `org.springframework.boot`（`bootRun` / `bootJar` / `bootBuildImage`）与
//      `org.graalvm.buildtools.native`（`processAot` / 可选 `nativeCompile`）；
//   2. 统一注入 `/actuator/health` 健康探针与全站统一的 OpenAPI 3 / Swagger UI（8 个业务库仅保留轻量注解）；
//   3. 统一配置 Cloud Native Buildpacks `bootBuildImage`：默认产出精简 JVM 25 + CDS OCI 镜像，
//      镜像名按模块名自动映射为 `ghcr.io/eneisyou/sp-app-flsp-mybatis` 与 `ghcr.io/eneisyou/sp-app-flsp-jpa`，
//      支持 `-PnativeImage=true` 按需切换 GraalVM 原生镜像。
// - 【调用链路】
//   - 领取模块：`sp_app_flsp_mybatis`（部署 GCP Cloud Run）与 `sp_app_flsp_jpa`（部署阿里云 FC 3.0）；
//   - 提供任务：`bootRun`、`bootJar`、`processAot`（`put.yaml` 校验）、`bootBuildImage`（`sit.yaml` 真容器打包）。
// ==============================================================================

import org.gradle.api.artifacts.VersionCatalogsExtension
import org.springframework.boot.gradle.tasks.bundling.BootBuildImage

plugins {
    id("org.springframework.boot")
    id("org.graalvm.buildtools.native")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val javaVersion = libs.findVersion("java").get().requiredVersion

dependencies {
    // 统一为两个模块化单体提供 `/actuator/health` 存活探针，供 Cloud Run / 阿里云 FC 3.0 与 UAT-0 探活使用
    "implementation"(libs.findLibrary("spring-boot-starter-actuator").get())
    // 统一在最终启动入口暴露 Swagger UI（`/swagger-ui.html`），8 个 `sp_svc_*` 业务库只需轻量注解包
    "implementation"(libs.findLibrary("springdoc-openapi-webmvc").get())
}

// ------------------------------------------------------------------------------
// 【分区】Cloud Native Buildpacks 单体容器镜像打包配置（默认 JVM 25 + CDS，可选 Native）
// ------------------------------------------------------------------------------
tasks.named<BootBuildImage>("bootBuildImage") {
    // 自动按模块名生成镜像地址：`sp_app_flsp_mybatis` → `ghcr.io/eneisyou/sp-app-flsp-mybatis:<version>`
    val defaultImageName = "ghcr.io/eneisyou/${project.name.replace('_', '-')}:${project.version}"
    imageName.set(providers.gradleProperty("imageName").orNull ?: defaultImageName)

    // 默认绝不在本地自动推送，仅在 CI/CD 显式传入 `-PpublishImage=true` 或由流水线 `docker push` 推送
    publish.set(providers.gradleProperty("publishImage").orNull == "true")

    val enableNative = providers.gradleProperty("nativeImage").orNull == "true"
    environment.set(
        buildMap {
            put("BP_NATIVE_IMAGE", enableNative.toString())
            put("BP_JVM_VERSION", javaVersion)
            if (!enableNative) {
                // JVM 25 模式开启 CDS（Class Data Sharing）加速冷启动
                put("BP_JVM_CDS_ENABLED", "true")
            }
        }
    )

    docker {
        publishRegistry {
            username.set(providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR"))
            password.set(providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN"))
        }
    }
}
