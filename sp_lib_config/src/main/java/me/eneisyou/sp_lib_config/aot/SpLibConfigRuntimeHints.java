package me.eneisyou.sp_lib_config.aot;

import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * 【文件定位】GraalVM 原生镜像静态资源白名单注册器（sp_lib_config/.../aot/SpLibConfigRuntimeHints.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> Spring AOT / GraalVM 原生编译适配层。
 * - 【作用与原理】
 *   当我们在本地用普通 JVM 运行微服务时，程序可以随时按目录路径扫描 {@code src/main/resources} 里的 YAML 和 HTML 文件；
 *   但在打包 GraalVM 原生二进制文件（Native Image）时，编译器默认假设“只有被 Java 代码静态引用到的类才需要保留”，
 *   运行期按路径读取的数据库变更脚本和网页模板会被全部丢弃。
 *   本类专门向 Spring AOT 引擎报备这些资源路径通配符，确保打包后的原生程序依然能正常找到所有脚本和网页模板。
 * - 【规则级别】[框架强制] 凡是计划编译成 GraalVM 原生可执行文件、且在运行期读取类路径资源的 Spring Boot 4 项目，
 *   都必须通过 {@link RuntimeHintsRegistrar} 显式声明资源白名单。
 * - 【调用链路】
 *   <ul>
 *     <li>挂载位置：{@link me.eneisyou.sp_lib_config.autoconfigure.WebCommonAutoConfiguration} 上通过 {@code @ImportRuntimeHints(SpLibConfigRuntimeHints.class)} 注册；</li>
 *     <li>触发时机：执行 Gradle {@code processAot} / {@code nativeCompile} 或构建 {@code docker/native.Dockerfile} 时，
 *         Spring AOT 引擎自动调用本类的 {@link #registerHints}，并写出 {@code META-INF/native-image/.../resource-config.json}；</li>
 *     <li>保护范围：简历双服务与访客双服务的 Liquibase YAML 数据库脚本，以及管理后台双服务的全部 Thymeleaf 网页模板。</li>
 *   </ul>
 */
public class SpLibConfigRuntimeHints implements RuntimeHintsRegistrar {

    // =========================================================================
    // 【分区】静态资源通配符注册方法
    // =========================================================================

    // 【注解】@Override（Java 标准编译期检查注解）：确认当前方法准确实现了 `RuntimeHintsRegistrar#registerHints`。
    // 【作用与原理】如果将来升级 Spring 版本导致接口方法签名变化，编译器会立刻报错提醒，避免悄悄失效。
    // 【规则级别】[工程规范] 实现接口方法或覆写父类方法时一律标注 `@Override`。
    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        // 保护简历双服务（sp_svc_resume_jpa / mybatis）与访客双服务（sp_svc_visitor_jpa / mybatis）的 Liquibase 数据库变更脚本
        hints.resources().registerPattern("db/changelog/*");
        hints.resources().registerPattern("db/changelog/changes/*");
        // 保护管理后台双服务（sp_svc_admin_vendor / vanilla）在 templates/ 下各个业务目录（common/auth/dashboard/projects/visitors）里的 HTML 模板
        hints.resources().registerPattern("templates/*");
        hints.resources().registerPattern("templates/**/*");
    }
}
