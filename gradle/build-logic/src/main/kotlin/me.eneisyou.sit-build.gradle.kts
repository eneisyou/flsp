// ==============================================================================
// 【文件定位】约定插件 4：Spring Boot 可执行单体与 OCI 镜像打包配置（gradle/build-logic/src/main/kotlin/me.eneisyou.sit-build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层 -> 仅允许 2 个静态模块化单体最终启动入口启用本插件。
// - 【作用与原理】
//   全后端 12 个模块中，8 个 sp_svc_* 业务库只产出普通 JAR，只有 sp_app_flsp_mybatis 与 sp_app_flsp_jpa
//   应用本插件来产出真正可启动和可部署的容器镜像：
//   1. 启用 Spring Boot 插件（bootRun、bootJar、bootBuildImage）与 Spring AOT 插件（processAot），
//      仅在传入 -PnativeImage=true 时按需启用 GraalVM Native 插件（避免在 JVM 镜像的 MANIFEST.MF 写入
//      Spring-Boot-Native-Processed: true 导致 Paketo 误走 native-image 链路而漏装运行时 JRE）；
//   2. 统一注入 Actuator 健康检查端点（/actuator/health）与 OpenAPI 3 Swagger UI（/swagger-ui.html），
//      避免 8 个业务库各自重复携带 Swagger UI 静态资源；
//   3. 配置 Cloud Native Buildpacks 的 bootBuildImage 任务：默认构建开启 CDS 加速的精简 JVM 25 OCI 镜像，
//      传入 -PnativeImage=true 时切换为 GraalVM 原生可执行镜像；镜像名自动将下划线转为中划线
//      （sp_app_flsp_mybatis -> ghcr.io/eneisyou/sp-app-flsp-mybatis）。
// - 【多对多关联文件】
//   * 插件与库版本来源：gradle/libs.versions.toml（spring-boot、graalvm-native、actuator、springdoc-openapi-webmvc、java）
//   * 仅有的 2 个启用模块：
//     - sp_app_flsp_mybatis/build.gradle.kts（产出 sp-app-flsp-mybatis -> GCP Cloud Run）
//     - sp_app_flsp_jpa/build.gradle.kts（产出 sp-app-flsp-jpa -> 阿里云 FC 3.0）
//   * 流水线调用方：
//     - .github/workflows/put.yaml（调用 processAot 预检 Spring AOT 代码生成无报错）
//     - .github/workflows/sit.yaml（调用 bootBuildImage 构建待测与候选生产 OCI 镜像）
//   * 备选手动 Docker 镜像构建脚本：docker/Dockerfile.jvm、docker/Dockerfile.native
// ==============================================================================

// 导入版本目录扩展接口，用于读取 gradle/libs.versions.toml
import org.gradle.api.artifacts.VersionCatalogsExtension
// 导入 Spring Boot 提供的 Buildpacks 容器镜像打包任务类型 BootBuildImage
import org.springframework.boot.gradle.tasks.bundling.BootBuildImage

// 作用：默认启用 Spring Boot 与 Spring AOT 插件（供 PUT 阶段 processAot 预检与默认 JVM 25 OCI 镜像构建）。
plugins {
    // 启用 Spring Boot 插件：注册 bootRun（本地运行）、bootJar（可执行 Fat JAR）与 bootBuildImage（OCI 镜像打包）
    id("org.springframework.boot")
    // 启用 Spring Boot 官方 AOT 插件：注册 processAot / processTestAot，不污染默认 JVM bootJar 的 Native 清单标记
    id("org.springframework.boot.aot")
}

// 作用：读取外层版本目录及锁定的 Java 主版本号（当前为 "25"），以及可选命令行开关 -PnativeImage=true。
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val javaVersion = libs.findVersion("java").get().requiredVersion
val enableNative = providers.gradleProperty("nativeImage").orNull == "true"

// 作用：仅在显式开启 -PnativeImage=true 时按需应用 GraalVM Native Build Tools 插件；
// 在默认 JVM 25 模式下不挂载该插件，确保 bootJar 不写入 Spring-Boot-Native-Processed: true，
// Paketo Buildpacks 正常打包 BellSoft Liberica JRE 25 运行时层与 CDS 加速归档。
if (enableNative) {
    apply(plugin = "org.graalvm.buildtools.native")
}

// 作用：仅为最终可执行单体入口注入运维探针与 Swagger UI 完整网页包。
dependencies {
    // 引入 Spring Boot Actuator，暴露 /actuator/health 存活检查接口，供 Cloud Run、阿里云 FC 3.0、sit.yaml 与 uat.yaml UAT-0 探活调用
    "implementation"(libs.findLibrary("spring-boot-starter-actuator").get())
    // 引入 springdoc OpenAPI 3 与 Swagger UI，统一扫描聚合 4 个装入业务域库的 @Tag / @Operation 注解并暴露 /swagger-ui.html
    "implementation"(libs.findLibrary("springdoc-openapi-webmvc").get())
}

// ------------------------------------------------------------------------------
// 【分区】Cloud Native Buildpacks 单体容器镜像构建配置（bootBuildImage）
// ------------------------------------------------------------------------------
tasks.named<BootBuildImage>("bootBuildImage") {
    // 作用：按标准命名规则推导默认镜像坐标（Docker 镜像名规范不允许下划线，故用 replace('_', '-') 转为中划线）：
    //   sp_app_flsp_mybatis -> ghcr.io/eneisyou/sp-app-flsp-mybatis:0.1.0-SNAPSHOT
    //   sp_app_flsp_jpa     -> ghcr.io/eneisyou/sp-app-flsp-jpa:0.1.0-SNAPSHOT
    val defaultImageName = "ghcr.io/eneisyou/${project.name.replace('_', '-')}:${project.version}"
    // 作用：优先使用命令行传入的 -PimageName=...（如 sit.yaml 传入带 :tree-<12> 内容指纹的镜像名），未传时回退为默认名。
    imageName.set(providers.gradleProperty("imageName").orNull ?: defaultImageName)

    // 作用：控制打包完成后是否由 Gradle 直接推送到远程镜像仓库。
    // 安全策略：默认为 false（本地运行绝不意外推镜像）；仅当显式传入 -PpublishImage=true 时开启，
    //   实际 CI 流程由 .github/workflows/sit.yaml 先运行完真容器 E2E 后再用 docker push 推送。
    val shouldPublish = providers.gradleProperty("publishImage").orNull == "true"
    publish.set(shouldPublish)

    // 作用：向 Paketo Cloud Native Buildpacks 传入构建期环境变量。
    environment.set(
        buildMap {
            // 锁定容器内安装的 Liberica JDK / JRE 大版本为 25（与 gradle/libs.versions.toml [versions].java 保持一致）
            put("BP_JVM_VERSION", javaVersion)
            if (enableNative) {
                // 仅在显式开启 Native 模式时向 Paketo 传入 BP_NATIVE_IMAGE=true，触发 GraalVM 原生二进制编译
                put("BP_NATIVE_IMAGE", "true")
            } else {
                // 在默认 JVM 25 模式下显式指定打包 JRE 运行时层并开启 CDS 类数据共享归档，缩短 Cloud Run / FC 3.0 冷启动时间
                put("BP_JVM_TYPE", "JRE")
                put("BP_JVM_CDS_ENABLED", "true")
            }
        }
    )

    // 作用：仅在显式开启 -PpublishImage=true 时配置私有镜像仓库（GHCR）推送凭据；
    // 若在 publish=false 时配置半缺省的 username/password（例如未传 GITHUB_TOKEN），Spring Boot 会直接校验报错。
    if (shouldPublish) {
        docker {
            publishRegistry {
                // 优先读取本地 ~/.gradle/gradle.properties 的 gpr.user，否则读取 GitHub Actions 内置环境变量 GITHUB_ACTOR
                username.set(providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR"))
                // 优先读取本地 gpr.key，否则读取 GitHub Actions 内置环境变量 GITHUB_TOKEN
                password.set(providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN"))
            }
        }
    }
}
