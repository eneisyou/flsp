package me.eneisyou.sp_lib_config.autoconfigure;

import me.eneisyou.sp_lib_config.aspect.AuditAspect;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * 【文件定位】AOP 操作审计自动配置类（sp_lib_config/.../autoconfigure/AuditAopAutoConfiguration.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> Spring Boot 4 自动配置层。
 * - 【作用与原理】
 *   在全部 8 个微服务启动时，只要同时满足 3 个条件：① 当前服务引入了 AspectJ 依赖；
 *   ② 配置文件没有把审计开关设成 {@code false}；③ 当前服务自己没有定义替代的 {@code AuditAspect} Bean，
 *   本配置类就会自动把 {@link AuditAspect} 注册进 Spring 容器，让 {@code @AuditLog} 注解开箱即用。
 * - 【规则级别】[架构取舍] 之所以把审计配置拆成独立的 {@code AuditAopAutoConfiguration}，而不是和
 *   {@link WebCommonAutoConfiguration} 合并成一个大类，是因为“审计切面”并不依赖 Servlet Web 环境；
 *   拆分后，哪怕将来新增一个非 Web 的定时任务服务，也能照常启用 {@code @AuditLog} 而不会因为缺少 Tomcat 被连带跳过。
 * - 【调用链路】
 *   <ul>
 *     <li>自动发现入口：{@code src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}；</li>
 *     <li>配置开关项：各微服务 {@code application.yaml} 中的 {@code me.eneisyou.sp-lib-config.audit.enabled}；</li>
 *     <li>自动化测试：{@code sp_lib_config/.../AutoConfigurationTest#shouldConditionallyRegisterAuditAspect}。</li>
 *   </ul>
 */
// 【注解】@AutoConfiguration（来自 Spring Boot 3/4）：标记这是一个供自动配置机制发现的配置类。
// 【作用与原理】它默认关闭了配置类内部方法互调的 CGLIB 代理（`proxyBeanMethods = false`），启动更快、占内存更少，也更利于 GraalVM AOT 提前编译。
// 【规则级别】[框架强制] 必须同时把本类的全限定名写进 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`，下游服务才会自动加载它。
@AutoConfiguration
// 【注解】@ConditionalOnClass(Aspect.class)（来自 Spring Boot）：条件注解，只有当前微服务的类路径里存在 AspectJ 的 `Aspect.class` 时，本配置类才会生效。
// 【作用与原理】Spring Boot 启动时直接读取字节码元信息判断类是否存在，如果下游服务没有引入 `spring-boot-starter-aspectj`，这里会安静跳过，不会抛出 `ClassNotFoundException`。
// 【规则级别】[工程规范] 与 `sp_lib_config/build.gradle.kts` 里的 `compileOnly(libs.spring.boot.starter.aspectj)` 配合使用。
@ConditionalOnClass(Aspect.class)
// 【注解】@ConditionalOnProperty（来自 Spring Boot）：按配置开关决定是否启用本配置类。
// 【作用与原理】读取 `me.eneisyou.sp-lib-config.audit.enabled`：值为 `"true"` 时生效；`matchIfMissing = true` 表示如果微服务压根没写这一行配置，默认也当作开启处理。
@ConditionalOnProperty(prefix = "me.eneisyou.sp-lib-config.audit", name = "enabled", havingValue = "true", matchIfMissing = true)
public class AuditAopAutoConfiguration {

    // =========================================================================
    // 【分区】审计切面默认 Bean 注册方法
    // =========================================================================

    /**
     * 【作用与原理】创建默认的 {@link AuditAspect} 实例并放进 Spring 容器。
     * 【依赖来源】{@link AuditAspect} 类型定义在 {@code sp_lib_config/.../aspect/AuditAspect.java}，
     * 它的默认运行实例就是在这里通过 {@code new AuditAspect()} 创建并注册的。
     */
    // 【注解】@Bean（来自 Spring Framework）：告诉 Spring 调用本方法，并把返回的 `AuditAspect` 对象以单例形式放进 IoC 容器（Bean 名称默认为方法名 `auditAspect`）。
    @Bean
    // 【注解】@ConditionalOnMissingBean（来自 Spring Boot）：仅当容器里还没有任何 `AuditAspect` 类型的 Bean 时才执行本方法。
    // 【作用与原理】坚持“业务服务自定义配置优先于公共库默认配置”原则：如果某个微服务想自己写一个把日志存入数据库的 `AuditAspect`，
    //   只要它自己注册了同类型 Bean，这里的默认 Bean 就会自动退让，不会引发 Bean 冲突报错。
    // 【规则级别】[工程规范] 自定义 Starter 提供的默认 Bean 都应加上 `@ConditionalOnMissingBean`。
    @ConditionalOnMissingBean
    public AuditAspect auditAspect() {
        return new AuditAspect();
    }
}
