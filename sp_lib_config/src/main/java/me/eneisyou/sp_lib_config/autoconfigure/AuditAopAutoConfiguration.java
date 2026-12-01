package me.eneisyou.sp_lib_config.autoconfigure;

import me.eneisyou.sp_lib_config.aspect.AuditAspect;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * 【L1 文件定位】AOP 审计自动配置类（Spring Boot 4 条件装配实战）
 * <p>
 * - 职责：按“类路径存在 AspectJ + 配置未关闭 + 用户未自定义替代 Bean”三重条件，零配置自动装配 {@link AuditAspect}。
 * - 上下游引用：
 *   <ul>
 *     <li>发现入口：{@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}；</li>
 *     <li>配置开关：{@code application.yaml} 中的 {@code me.eneisyou.sp-lib-config.audit.enabled}；</li>
 *     <li>单元测试：{@code AutoConfigurationTest#shouldConditionallyRegisterAuditAspect}。</li>
 *   </ul>
 * - 为什么拆成 {@code AuditAopAutoConfiguration} 和 {@code WebCommonAutoConfiguration} 两个类？
 *   【原理】遵循单一职责与精准条件隔离：如果合并在一个类里，非 Web 服务（没有 Servlet API）就会连审计切面也一起失效！
 *   【性质】[Spring Boot 4 官方 Starter 设计规范]
 */
// 【注解】@AutoConfiguration：Spring Boot 3/4 专用自动配置顶层注解（取代旧版 @Configuration(proxyBeanMethods=false)）。
// 【原理】底层默认关闭 CGLIB 配置类方法互调代理（proxyBeanMethods=false），减少字节码生成与启动内存开销，并对 GraalVM AOT 更友好。
// 【性质】[Spring Boot 3/4 强制规范] 必须配合 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册才能被下游自动发现。
@AutoConfiguration
// 【注解】@ConditionalOnClass：类路径存在性条件注解，仅当当前微服务类路径中存在 AspectJ 的 `Aspect.class` 时才激活本配置类。
// 【原理】Spring Boot 条件评估器直接读取类字节码元数据（ASM，不触发真正类加载），若下游未引入 `spring-boot-starter-aspectj` 则静默跳过，绝不抛 ClassNotFoundException。
// 【性质】[Starter 条件装配最佳实践] 与 `sp_lib_config/build.gradle.kts` 中的 `compileOnly` 严丝合缝配合。
@ConditionalOnClass(Aspect.class)
// 【注解】@ConditionalOnProperty：配置属性开关条件注解，读取 `me.eneisyou.sp-lib-config.audit.enabled` 控制切面启停。
// 【原理】`havingValue = "true"` 要求属性值为 true 才匹配；`matchIfMissing = true` 实现「约定优于配置（默认开启）」，下游可显式设 `false` 一键关闭。
// 【性质】[Spring Boot 配置设计规范] 已由 AutoConfigurationTest#shouldConditionallyRegisterAuditAspect 双向验证。
@ConditionalOnProperty(prefix = "me.eneisyou.sp-lib-config.audit", name = "enabled", havingValue = "true", matchIfMissing = true)
public class AuditAopAutoConfiguration {

    // =========================================================================
    // 【L2 审计切面默认 Bean 装配（支持下游微服务自定义覆盖）】
    // =========================================================================

    /**
     * 【作用】向 Spring IoC 容器注册默认审计切面 Bean。
     * 【原理】{@code @ConditionalOnMissingBean} 遵循「用户优先原则」：若下游微服务自己写了 {@code @Bean AuditAspect}
     *         （例如要把审计日志异步写进审计数据库表），此处默认 Bean 会自动退让，绝不发生 Bean 冲突！
     * 【性质】[Spring Boot Starter 最佳实践]
     */
    // 【注解】@Bean：声明工厂方法返回值注册为 Spring 容器托管 Bean（默认单例，Bean 名为方法名 `auditAspect`）。
    // 【性质】[Spring 核心规范] 在 @AutoConfiguration 中用显式 @Bean 替代 @ComponentScan，便于精准条件裁剪。
    @Bean
    // 【注解】@ConditionalOnMissingBean：容器缺失条件注解，仅当容器中尚未注册同类型（AuditAspect）Bean 时才创建此默认实现。
    // 【原理】保障「下游自定义配置 > Starter 默认配置」的覆盖优先级，防止 NoUniqueBeanDefinitionException。
    // 【性质】[Spring Boot Starter 最佳实践]
    @ConditionalOnMissingBean
    public AuditAspect auditAspect() {
        return new AuditAspect();
    }
}
