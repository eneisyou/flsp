// ==============================================================================
// 【文件定位】约定插件 3：真容器与浏览器集成测试套件配置（gradle/build-logic/src/main/kotlin/me.eneisyou.sit-test.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层 -> 对应 V 字模型 SIT 阶段的 ITa（单业务域集成测试）与 ITb（双单体全栈集成测试）。
// - 【作用与原理】
//   利用 Gradle 9 内置 jvm-test-suite 插件，把「零 Docker 快速单元测试（src/test/java）」和
//   「需要 Docker / Testcontainers / Playwright 真实浏览器的集成测试（src/integrationTest/java）」物理分离：
//   1. 统一引入项目内部两个公共库 :ja_lib_common 与 :sp_lib_config，以及 spring-boot-starter-test；
//   2. 注册独立测试套件 integrationTest，让它可以读取主代码和 src/test 的公共测试引导类（如 *TestApplication），
//      但反向不会把 Testcontainers / Playwright 拖入轻量的 src/test 编译类路径；
//   3. 只向 integrationTest 透传模块化单体联调必需的 5 个环境变量（APP_URL、ADMIN_USERNAME、ADMIN_PASSWORD、PLAYWRIGHT_*）；
//   4. 用 mustRunAfter 协调 JaCoCo 执行顺序：离线跑单测覆盖率时不拉起 Docker，跑全量 check 时则等待 integrationTest 完成后再汇总。
// - 【多对多关联文件】
//   * 内部直连公共库：ja_lib_common/build.gradle.kts、sp_lib_config/build.gradle.kts
//   * 依赖版本来源：gradle/libs.versions.toml（spring-boot-starter-test）
//   * 启用本插件的 10 个模块：8 个 sp_svc_* 业务域库 + 2 个 sp_app_flsp_{mybatis,jpa} 单体入口（2 个公共库不启用本插件）
//   * 读取透传环境变量的测试类：
//     - sp_svc_admin_vendor/src/integrationTest/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorPlaywrightIT.java
//     - sp_svc_admin_vanilla/src/integrationTest/java/me/eneisyou/sp_svc_admin_vanilla/AdminVanillaPlaywrightIT.java
//   * CI 调用入口：
//     - .github/workflows/put.yaml（仅调用 compileIntegrationTestJava 检查集成测试编译通过，不启动 Docker）
//     - .github/workflows/sit.yaml（调用 integrationTest 执行完整 ITa、ITb 与 Playwright E2E）
// ==============================================================================

// 导入版本目录扩展接口，用于读取 gradle/libs.versions.toml
import org.gradle.api.artifacts.VersionCatalogsExtension
// 导入 Java 插件扩展接口，用于获取 test 源码集的编译输出（供 integrationTest 复用测试引导类）
import org.gradle.api.plugins.JavaPluginExtension
// 导入 Gradle 9 JVM 测试套件类型 JvmTestSuite
import org.gradle.api.plugins.jvm.JvmTestSuite
// 导入测试套件顶层配置扩展 TestingExtension（对应 testing { suites { ... } } 块）
import org.gradle.testing.base.TestingExtension
// 导入 JaCoCo 任务类型，用于设定与 integrationTest 的执行先后顺序
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport

// 作用：启用 Gradle 内置 jvm-test-suite 插件。
// 效果：允许声明除默认 test 之外的独立测试套件（如 integrationTest），自动生成对应目录 src/integrationTest/java、
//   独立依赖作用域（integrationTestImplementation / integrationTestRuntimeOnly）以及独立执行任务。
// 等效写法：`jvm-test-suite` 与 id("jvm-test-suite") 完全等效。
plugins {
    `jvm-test-suite`
}

// 作用：获取外层 gradle/libs.versions.toml 版本目录。
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

// 作用：等待目标模块应用 java/java-library 插件（来自 me.eneisyou.put-tool）后再挂载公共依赖与 integrationTest 套件。
plugins.withId("java") {
    // 作用：为所有业务模块与单体启动入口统一注入 Monorepo 内部两大公共底座及 Spring Boot 测试基础包。
    dependencies {
        // 源码直连纯 Java 公共契约库（含 ResumeModuleApi、VisitorModuleApi、DTO、ApiResponse），见 ja_lib_common/build.gradle.kts
        "implementation"(project(":ja_lib_common"))
        // 源码直连 Spring Boot 自动装配公共基座（含全局异常处理、CORS、审计切面、CloudEvents、单体 API 安全链），见 sp_lib_config/build.gradle.kts
        "implementation"(project(":sp_lib_config"))
        // 引入 Spring Boot 4 测试基础包（含 @SpringBootTest、@MockitoBean、AssertJ、Mockito），见 gradle/libs.versions.toml
        "testImplementation"(libs.findLibrary("spring-boot-starter-test").get())
    }

    // --------------------------------------------------------------------------
    // 【分区】一、注册独立集成测试套件 integrationTest（源码位于 src/integrationTest/java）
    // --------------------------------------------------------------------------
    extensions.configure<TestingExtension> {
        suites {
            // 作用：注册名为 integrationTest 的独立 JVM 测试套件，自动创建 compileIntegrationTestJava 与 integrationTest 任务。
            register<JvmTestSuite>("integrationTest") {
                // 作用：为本集成测试套件启用 JUnit 5（Jupiter）运行引擎。
                useJUnitJupiter()
                dependencies {
                    // 作用：把当前模块自身的主编译产物（src/main/java 与 src/main/resources）加入集成测试编译类路径。
                    implementation(project())
                }
                targets {
                    all {
                        testTask.configure {
                            // 作用：声明软顺序约束——如果单次命令同时执行 test 和 integrationTest，优先跑完毫秒级单测 test，再启动耗时的容器测试。
                            // 与 dependsOn 的区别：单独跑 ./gradlew integrationTest 时不会强迫重新跑 test。
                            shouldRunAfter(tasks.named("test"))
                            // 作用：只把宿主终端或 CI 中存在的以下 5 个环境变量显式透传给测试 JVM 子进程（Gradle 默认不自动继承全部宿主环境变量以保证可复现性）。
                            // 用途说明：
                            //   - APP_URL                 ：指定外部已启动的单体容器地址（留空时 Admin*PlaywrightIT 自动启动内嵌随机端口）
                            //   - ADMIN_USERNAME/PASSWORD ：管理台登录凭据（默认值 admin / admin2026）
                            //   - PLAYWRIGHT_HEADLESS     ：是否以无头模式启动 Chromium（CI 必为 true，本地调试可设 false 看浏览器界面）
                            //   - PLAYWRIGHT_BROWSERS_PATH：自定义 Chromium 浏览器内核缓存目录（供 sit.yaml 复用 actions/cache）
                            listOf(
                                "APP_URL",
                                "ADMIN_USERNAME",
                                "ADMIN_PASSWORD",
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

    // --------------------------------------------------------------------------
    // 【分区】二、让 integrationTest 单向继承主代码与 test 的依赖及测试引导类
    // --------------------------------------------------------------------------
    // 作用：让 integrationTestImplementation 继承 implementation（主依赖）和 testImplementation（单测依赖如 MockMvc、Security Test），
    //   避免在每个模块 build.gradle.kts 里把同一批依赖重复声明两遍。
    configurations.named("integrationTestImplementation") {
        extendsFrom(configurations.named("implementation").get())
        extendsFrom(configurations.named("testImplementation").get())
    }
    // 作用：继承运行期依赖（如数据库驱动和 H2/JUnit Launcher）。
    configurations.named("integrationTestRuntimeOnly") {
        extendsFrom(configurations.named("runtimeOnly").get())
        extendsFrom(configurations.named("testRuntimeOnly").get())
    }
    // 作用：继承 Lombok 等编译期注解定义，使集成测试代码也能使用 @Slf4j 等 Lombok 注解。
    configurations.named("integrationTestCompileOnly") {
        extendsFrom(configurations.named("testCompileOnly").get())
    }
    // 作用：继承 Lombok 注解处理器，使编译 integrationTest 时正常生成 Lombok 字节码。
    configurations.named("integrationTestAnnotationProcessor") {
        extendsFrom(configurations.named("testAnnotationProcessor").get())
    }

    // 作用：把 src/test 的编译输出目录（包含各业务域库在 src/test 下编写的 *TestApplication 引导类与 application.yaml）加入 integrationTest 类路径，
    //   使 src/integrationTest 下的系统集成测试可以直接复用同一套测试启动入口，无需再抄一份启动类。
    val testSourceSetOutput = extensions.getByType<JavaPluginExtension>().sourceSets.named("test").get().output
    dependencies {
        "integrationTestImplementation"(testSourceSetOutput)
    }

    // 作用：将 integrationTest 纳入标准全量检验任务 check，执行 ./gradlew check 时会自动串联单测与集成测试。
    tasks.named("check") {
        dependsOn(tasks.named("integrationTest"))
    }

    // --------------------------------------------------------------------------
    // 【分区】三、协调 JaCoCo 与 integrationTest 的执行顺序（防止离线 PUT 误拉 Docker）
    // --------------------------------------------------------------------------
    // 作用：当模块同时启用了 JaCoCo（来自 me.eneisyou.put-lint）时，使用 mustRunAfter 而不是 dependsOn：
    //   1. put.yaml 或本地离线运行 ./gradlew test jacocoTestCoverageVerification 时，不会触发 integrationTest，保持 0 Docker 极速反馈；
    //   2. 完整运行 ./gradlew check 时，强制等 integrationTest 跑完并写出 integrationTest.exec 后，再统一生成覆盖率报告与校验底线。
    plugins.withId("jacoco") {
        tasks.named<JacocoReport>("jacocoTestReport") {
            mustRunAfter(tasks.named("integrationTest"))
        }
        tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
            mustRunAfter(tasks.named("integrationTest"))
        }
    }
}
