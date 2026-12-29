// ==============================================================================
// 【文件定位】约定插件 1：Java 25 基础编译与零容器单测配置（gradle/build-logic/src/main/kotlin/me.eneisyou.put-tool.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端构建基础设施层 -> 对应 V 字模型 PUT 阶段的 Java 25 编译与单元测试基础能力。
// - 【作用与原理】
//   任意后端子模块在其 build.gradle.kts 顶部写 id("me.eneisyou.put-tool") 后，自动获得 6 项统一能力：
//   1. 启用 java-library 插件，支持区分 api(...) 对外暴露依赖与 implementation(...) 内部封装依赖；
//   2. 统一 Maven 组织坐标 group = "me.eneisyou" 与 version = "0.1.0-SNAPSHOT"（不绑定仓库名 flsp）；
//   3. 强制锁定 JDK 25 工具链、UTF-8 源文件编码以及 Spring Boot 4 / MyBatis / Spring AI 必填编译参数 -parameters；
//   4. 引入 Spring Boot 4.2 官方 BOM 版本对齐清单（仅做版本仲裁，不向纯 Java 的 ja_lib_common 注入 Spring 运行时 JAR）；
//   5. 配置完整的 4 行 Lombok 编译期注解处理依赖（运行期不打包 Lombok JAR）；
//   6. 开启 JUnit 5（Jupiter）测试引擎并补充 Gradle 9 必填的 junit-platform-launcher。
// - 【多对多关联文件】
//   * 版本与坐标来源：gradle/libs.versions.toml（java、spring-boot-bom、lombok、junit-platform-launcher）
//   * 启用本插件的全部 12 个后端子模块：
//     - 公共库（2）：ja_lib_common/build.gradle.kts、sp_lib_config/build.gradle.kts
//     - 业务域库（8）：sp_svc_{resume,visitor}_{mybatis,jpa}、sp_svc_twin_{vt,r4j}、sp_svc_admin_{vendor,vanilla} 各自的 build.gradle.kts
//     - 单体总装入口（2）：sp_app_flsp_mybatis/build.gradle.kts、sp_app_flsp_jpa/build.gradle.kts
//   * 配套 Lombok 生成规则：lombok.config
// ==============================================================================

// 导入版本目录扩展接口，用于通过名称 "libs" 读取外层 gradle/libs.versions.toml 中的版本和库坐标
import org.gradle.api.artifacts.VersionCatalogsExtension
// 导入 Java 插件配置扩展，用于设置统一的 Java 工具链版本（toolchain）
import org.gradle.api.plugins.JavaPluginExtension
// 导入 Java 编译器任务类型（compileJava、compileTestJava、compileIntegrationTestJava 均属此类型）
import org.gradle.api.tasks.compile.JavaCompile
// 导入 Gradle 测试任务类型（test、integrationTest 均属此类型）
import org.gradle.api.tasks.testing.Test
// 导入 Java 语言版本枚举包装类，把数字 25 转为类型安全的 JavaLanguageVersion 对象
import org.gradle.jvm.toolchain.JavaLanguageVersion

// 作用：为应用本约定插件的子模块启用基础插件。
plugins {
    // 作用：启用 Gradle 内置 java-library 插件。
    // 效果：相比普通 java 插件，额外提供 api(...) 依赖作用域（同时保留 compileJava、test、javadoc、jar 等全部任务），
    //   让公共库（如 ja_lib_common、sp_lib_config）可以明确区分“必须暴露给调用方的接口依赖（api）”和“仅内部使用的实现依赖（implementation）”。
    // 等效写法：反引号 `java-library` 是 Gradle 内置插件的 Kotlin DSL 快捷写法，与 id("java-library") 完全等效；
    //   注意它比 `java`（id("java")）功能更完整，因此多模块 Java 项目统一使用 `java-library`。
    // 【规则级别】《工程规范》
    `java-library`
}

// 作用：从当前应用的子模块扩展容器中取得名为 "libs" 的版本目录对象（数据来自 gradle/libs.versions.toml）。
// 原因：在预编译脚本插件中不能直接写顶层 libs.xxx 访问器，需通过标准 API VersionCatalogsExtension 按名称获取。
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
// 作用：读取 gradle/libs.versions.toml [versions].java 锁定的主版本号字符串（当前为 "25"）。
val javaVersion = libs.findVersion("java").get().requiredVersion

// 作用：统一设置所有后端子模块的 Maven Group ID（组织标识），用于 JAR 元数据、Maven 发布坐标与镜像命名解耦。
group = "me.eneisyou"
// 作用：统一设置所有后端子模块的默认构建版本号（-SNAPSHOT 表示开发演进版本，与 sit.yaml/uat.yaml 传入的不可变镜像标签独立）。
version = "0.1.0-SNAPSHOT"

// 作用：配置 Java 插件的统一编译与运行工具链版本。
extensions.configure<JavaPluginExtension> {
    toolchain {
        // 效果：强制 javac 编译与测试执行都使用 JDK 25，即使开发者本机默认 JAVA_HOME 指向其他版本，也能保证字节码 100% 一致。
        languageVersion.set(JavaLanguageVersion.of(javaVersion.toInt()))
    }
}

// 作用：为所有领取本插件的后端子模块注册统一的平台版本清单与编译/测试基础设施依赖。
dependencies {
    // 作用：使用 platform(...) 导入 Spring Boot 4.2 官方 BOM（见 gradle/libs.versions.toml [libraries].spring-boot-bom）。
    // 效果：只声明版本约束规则，不会把任何 Spring 实现类 JAR 放进类路径，所以纯 Java 模块 ja_lib_common 依然保持零 Spring 运行时依赖；
    //   使用 "api" 作用域可以让依赖当前模块的下游模块同时继承同一套 BOM 版本对齐规则。
    "api"(platform(libs.findLibrary("spring-boot-bom").get()))

    // 作用：为生产源码集（src/main/java）配置 Lombok，且仅在编译阶段生效，运行期不把 lombok.jar 打进最终应用包。
    // 等效与必填说明：compileOnly 让代码中可以 import lombok.* 注解，annotationProcessor 让 javac 启动 Lombok 处理器生成字节码；
    //   两者缺一不可（只写 compileOnly 不会生成 getter/构造器，只写 annotationProcessor 找不到注解类）。
    // 【规则级别】《框架强制》 Gradle 中配置 Lombok 必须配齐以下 4 行（生产 2 行 + 测试 2 行）。
    "compileOnly"(libs.findLibrary("lombok").get())
    "annotationProcessor"(libs.findLibrary("lombok").get())
    // 作用：为单元测试源码集（src/test/java）配置 Lombok 编译与注解处理（integrationTest 通过 sit-test 插件自动继承这两项）。
    "testCompileOnly"(libs.findLibrary("lombok").get())
    "testAnnotationProcessor"(libs.findLibrary("lombok").get())

    // 作用：在测试运行期类路径补充 JUnit Platform Launcher（版本由 spring-boot-bom 托管）。
    // 目的：Gradle 9 移除了隐式自动注入测试启动器的行为，不显式声明会在执行 ./gradlew test 时直接报错退出。
    // 【规则级别】《框架强制》
    "testRuntimeOnly"(libs.findLibrary("junit-platform-launcher").get())
}

// 作用：惰性配置当前模块内的全部 JavaCompile 任务（涵盖 compileJava、compileTestJava、compileIntegrationTestJava）。
// 为什么用 configureEach 而不是 all：configureEach 只在任务真正被执行时才触发配置闭包，减少无关任务的构建启动开销。
tasks.withType<JavaCompile>().configureEach {
    // 作用：锁定 javac 读取 .java 源文件的字符编码为 UTF-8，防止不同操作系统默认编码导致中文注释或中文字符串乱码。
    options.encoding = "UTF-8"
    // 作用：向 javac 追加 -parameters 编译选项，把方法的真实形参名字写入 .class 字节码属性表中。
    // 目的与后果：Spring Boot 4 / Spring Framework 7 / MyBatis 4 / Spring AI 2.0 在运行期通过反射读取参数名；
    //   如果不加 -parameters，所有未手写 name 属性的 @PathVariable、@RequestParam、@ToolParam 与构造器参数绑定都会在运行期报错。
    // 【规则级别】《框架强制》
    options.compilerArgs.add("-parameters")
}

// 作用：惰性配置当前模块内的全部 Test 任务（含零容器单元测试 test 与后续由 sit-test 注册的 integrationTest）。
tasks.withType<Test>().configureEach {
    // 作用：启用 JUnit 5（Jupiter）测试平台引擎，使 @Test、@DisplayName、@ExtendWith、@BeforeEach 等 JUnit 5 注解生效。
    useJUnitPlatform()
}
