package me.eneisyou.sp_lib_config.aot;

import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * 【L1 文件定位】GraalVM Native Image AOT 运行期资源白名单注册器
 * <p>
 * - 职责：在 Spring Boot 4 AOT 提前编译阶段，显式告知 GraalVM 编译器把哪些非 {@code .class} 静态资源
 *   打进原生可执行二进制文件中，避免本地 JVM 运行正常、打成 Native 镜像后却报 “找不到变更集/模板文件”。
 * - 上下游引用：
 *   <ul>
 *     <li>注册方：{@link me.eneisyou.sp_lib_config.autoconfigure.WebCommonAutoConfiguration} 通过 {@code @ImportRuntimeHints} 挂载；</li>
 *     <li>消费方：Gradle {@code nativeCompile} / {@code bootBuildImage} 与 {@code docker/native.Dockerfile}；</li>
 *     <li>保护对象：{@code sp_svc_resume} / {@code sp_svc_visitor} 的 Liquibase YAML 以及 {@code sp_svc_admin} 的 Thymeleaf 模板。</li>
 *   </ul>
 * - 为什么 GraalVM Native 需要白名单？
 *   【原理】GraalVM 采用“封闭世界假设（Closed-World Assumption）”，编译期只把代码静态引用到的类打包进二进制，
 *   对运行期按路径扫描的 YAML/HTML 资源和动态反射默认全部丢弃！必须通过 {@link RuntimeHintsRegistrar} 显式声明。
 *   【性质】[Spring Boot 4 + GraalVM Native 强制规范]
 */
public class SpLibConfigRuntimeHints implements RuntimeHintsRegistrar {

    // =========================================================================
    // 【L2 AOT 静态资源通配符注册入口】
    // =========================================================================

    // 【注解】@Override：Java 标准编译期校验注解，声明当前方法实现自接口 RuntimeHintsRegistrar#registerHints。
    // 【原理】若未来 Spring AOT 升级改动接口签名，编译器会立刻报错阻止静默退化为普通未回调方法。
    // 【性质】[Java 规范] 覆写父类或实现接口方法时一律标注 @Override。
    // 【联动】在 Gradle `processAot` / `nativeCompile` 阶段被 Spring AOT 引擎自动回调，生成 `META-INF/native-image/.../resource-config.json`。
    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        // 【联动】确保 sp_svc_resume / sp_svc_visitor 的 Liquibase 主编排与全部增量变更集被打包进原生镜像
        hints.resources().registerPattern("db/changelog/*");
        hints.resources().registerPattern("db/changelog/changes/*");
        // 【联动】确保 sp_svc_admin 的 Thymeleaf 根目录模板（layout/login/dashboard）与子目录模板（projects/visitors）可读
        hints.resources().registerPattern("templates/*");
        hints.resources().registerPattern("templates/**/*");
    }
}
