package me.eneisyou.sp_lib_config.aot;

import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/// 【文件定位】GraalVM 原生镜像静态资源白名单注册器（sp_lib_config/.../aot/SpLibConfigRuntimeHints.java）
///
/// - 所属层级：后端基础设施公共库 -> Spring AOT / GraalVM 原生编译适配层。
/// - 【作用与原理】
///   当我们在本地或生产环境用普通 JVM 运行双模块化单体（`sp_app_flsp_mybatis` / `sp_app_flsp_jpa`）时，程序可以随时按目录路径扫描
///   `src/main/resources` 里的 YAML 和 HTML 文件；
///   但在打包 GraalVM 原生二进制文件（Native Image）时，编译器默认假设“只有被 Java 代码静态引用到的类才需要保留”，
///   运行期按路径读取的数据库变更脚本和网页模板会被全部丢弃。
///   本类专门向 Spring AOT 引擎报备这些资源路径通配符，确保打包后的原生程序依然能正常找到所有脚本和网页模板。
/// - 【规则级别】《框架强制》 凡是计划编译成 GraalVM 原生可执行文件、且在运行期读取类路径资源的 Spring Boot 4 项目，
///   都必须通过 [RuntimeHintsRegistrar] 显式声明资源白名单。
/// - 【调用链路】
///   - 挂载位置：[me.eneisyou.sp_lib_config.autoconfigure.WebCommonAutoConfiguration] 上通过 `@ImportRuntimeHints(SpLibConfigRuntimeHints.class)` 注册；
///   - 触发时机：执行 Gradle `processAot` / `nativeCompile` 或构建 `docker/Dockerfile.native` 时，
///     Spring AOT 引擎自动调用本类的 [#registerHints]，并写出 `META-INF/native-image/.../resource-config.json`；
///   - 保护范围：双总装应用内来自简历业务模块、访客业务模块的全部 Liquibase YAML 数据库脚本，
///     以及来自管理后台业务模块的全部 Thymeleaf 网页模板。
public class SpLibConfigRuntimeHints implements RuntimeHintsRegistrar {

    // =========================================================================
    // 【分区】静态资源通配符注册方法
    // =========================================================================

    // 【注解】@Override（Java 标准编译期检查注解）：确认当前方法准确实现了 `RuntimeHintsRegistrar#registerHints`。
    // 【作用与原理】如果将来升级 Spring 版本导致接口方法签名变化，编译器会立刻报错提醒，避免悄悄失效。
    // 【规则级别】《工程规范》 实现接口方法或覆写父类方法时一律标注 `@Override`。
    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        // 保护双总装模块（sp_app_flsp_mybatis / sp_app_flsp_jpa）以及简历、访客业务模块下的全部 Liquibase 数据库变更脚本
        hints.resources().registerPattern("db/changelog/*");
        hints.resources().registerPattern("db/changelog/**/*");
        // 保护管理后台业务模块（sp_svc_admin_vendor / vanilla）在 templates/ 下各个业务目录里的 HTML 模板
        hints.resources().registerPattern("templates/*");
        hints.resources().registerPattern("templates/**/*");
    }
}
