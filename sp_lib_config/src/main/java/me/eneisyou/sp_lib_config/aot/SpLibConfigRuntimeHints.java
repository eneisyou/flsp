package me.eneisyou.sp_lib_config.aot;

// 导入 Spring Framework AOT 运行时提示注册容器与注册器接口
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * 【文件定位】GraalVM 原生镜像静态资源白名单注册器（sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aot/SpLibConfigRuntimeHints.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; Spring AOT / GraalVM Native Image 资源适配层。
 * - 【作用与原理】
 *   普通 JVM 启动时可随时按类路径读取 {@code src/main/resources/} 下的 YAML 和 HTML 文件；
 *   但在编译 GraalVM Native Image（执行 {@code nativeCompile} 或构建 {@code docker/Dockerfile.native}）时，编译器基于封闭世界假设，
 *   只会保留 Java 字节码静态可达的类，不会自动打包运行期按路径字符串加载的数据库迁移脚本和 Thymeleaf 网页模板。
 *   本类向 Spring AOT 引擎显式登记这些资源路径模式，确保打包出的原生可执行二进制内依然完整包含所有脚本与模板。
 * - 【多对多关联文件】
 *   - 注册挂载入口：sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java
 *     （类上方 {@code @ImportRuntimeHints(SpLibConfigRuntimeHints.class)}）
 *   - 触发执行任务：
 *     - {@code ./mvnw -pl sp_app_flsp_mybatis,sp_app_flsp_jpa -am prepare-package -Paot -DskipTests}（见 .github/workflows/put.yml）
 *     - {@code ./mvnw -pl sp_app_flsp_mybatis -am spring-boot:build-image -Pnative} 或 {@code docker/Dockerfile.native}
 *   - 保护的资源文件目录：
 *     - <code>sp_app_flsp_{mybatis,jpa}/src/main/resources/db/changelog/</code> 与 <code>sp_svc_{resume,visitor}_{mybatis,jpa}/src/main/resources/db/changelog/</code>
 *     - <code>sp_svc_admin_{vendor,vanilla}/src/main/resources/templates/</code>
 *   - 单元测试验证：sp_lib_config/vmodel/d_put/java/me/eneisyou/sp_lib_config/AutoConfigurationTest.java 中的 shouldRegisterLiquibaseAndThymeleafRuntimeHints()
 * - 【规则级别】《框架强制》 凡需兼容 GraalVM 原生编译且动态加载类路径资源的模块，必须通过 {@link RuntimeHintsRegistrar} 声明白名单。
 */
public class SpLibConfigRuntimeHints implements RuntimeHintsRegistrar {

    // =========================================================================
    // 【分区】静态资源通配符注册回调
    // =========================================================================

    // 【注解】@Override（JDK 标准编译期校验注解，保留期为 SOURCE）：
    //   - 效果：让 javac 核对本方法准确实现了接口 RuntimeHintsRegistrar#registerHints(RuntimeHints, ClassLoader)；
    //   - 作用：一旦未来升级 Spring 版本导致接口签名变化，编译阶段立即报错提示，避免悄悄退化为无关普通方法。
    //   - 无等效注解；属于 Java 实现接口方法的强制工程规范。
    @Override
    public void registerHints(
            // 【参数】Spring AOT 引擎在 `processAot` / `nativeCompile` 期间传入的运行时提示注册容器，用于登记需要保留的类路径资源通配符
            RuntimeHints hints,
            // 【参数】当前 AOT 编译阶段使用的类加载器（由 Spring Framework 回调传入，本方法只注册静态路径模式，无需按类加载器扫描）
            ClassLoader classLoader
    ) {
        // 注册 db/changelog/ 一级目录（如总清册 db/changelog/db.changelog-master.yml）进入原生镜像资源清单
        hints.resources().registerPattern("db/changelog/*");
        // 递归注册 db/changelog/ 全部多级子目录（如 db/changelog/resume/*.yml、db/changelog/visitor/*.yml）
        hints.resources().registerPattern("db/changelog/**/*");
        // 注册 templates/ 一级目录 HTML 文件
        hints.resources().registerPattern("templates/*");
        // 递归注册 templates/ 下各业务子目录（common/、auth/、dashboard/、projects/、visitors/）中的全部 Thymeleaf 模板与碎片
        hints.resources().registerPattern("templates/**/*");
    }
}
