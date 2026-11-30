plugins {
    id("maven-publish")
}

dependencies {
    compileOnly(libs.spring.boot.starter.web)
}

publishing {
    publications {
        create<MavenPublication>("MvnLibCommon") {
            from(components["java"])
        }
    }
    repositories {
        maven {
            name = "PkgLibCommon"
            url = uri("https://maven.pkg.github.com/eneisyou/sp_lib_common")
            credentials {
                username = project.findProperty("gpr.user") as String? ?: System.getenv("GITHUB_ACTOR")
                password = project.findProperty("gpr.key") as String? ?: System.getenv("GITHUB_TOKEN")
            }
        }
    }
}