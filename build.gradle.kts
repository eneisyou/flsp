import org.springframework.boot.gradle.tasks.bundling.BootBuildImage

plugins {
    // 均标记 apply false：仅在根项目预加载插件版本，不在根项目激活
    id("java-library") apply false
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.graalvm.native) apply false
}

subprojects {
    apply(plugin = "java-library")

    group = "me.eneisyou"
    version = "0.1.0-SNAPSHOT"

    java {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(libs.versions.java.get().toInt()))
        }
    }

    dependencies {
        "api"(platform(rootProject.libs.spring.boot.bom))
        "testImplementation"(rootProject.libs.spring.boot.starter.test)
    }

    tasks.withType<JavaCompile> {
        options.encoding = "UTF-8"
        options.compilerArgs.add("-parameters")
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }
}

// 统一为所有 svc_ 前缀的微服务配置 GraalVM Native 镜像构建与 ghcr.io 自动推送
configure(subprojects.filter { it.name.startsWith("svc_") }) {
    apply(plugin = "org.springframework.boot")
    apply(plugin = "org.graalvm.buildtools.native")

    tasks.named<BootBuildImage>("bootBuildImage") {
        // 镜像名称必须全小写：ghcr.io/<GitHub用户名>/<模块名>:<版本号>
        imageName.set("ghcr.io/eneisyou/${project.name}:${project.version}")
        // 构建完成后自动推送到镜像仓库
        publish.set(true)

        docker {
            publishRegistry {
                username.set(project.findProperty("gpr.user") as String? ?: System.getenv("GITHUB_ACTOR"))
                password.set(project.findProperty("gpr.key") as String? ?: System.getenv("GITHUB_TOKEN"))
            }
        }
    }
}