package me.eneisyou.jaxp.lib_config.autoconfigure;

// 导入被本配置类条件注册的审计切面：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java
import me.eneisyou.jaxp.lib_config.aspect.AuditAspect;
// 导入 AspectJ 标记类，仅供 @ConditionalOnClass 检查类路径是否引入了 AspectJ
import org.aspectj.lang.annotation.Aspect;
// 导入 Spring Boot 4 自动配置与条件装配注解
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
// 导入 Spring Bean 注册注解
import org.springframework.context.annotation.Bean;

/**
 * 【文件定位】AOP 操作审计自动配置类（spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/AuditAopAutoConfiguration.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; Spring Boot 4 自动装配层。
 * - 【作用与原理】
 *   当任意后端应用启动时，只要同时满足 3 个条件：① 类路径存在 AspectJ（{@code org.aspectj.lang.annotation.Aspect}）；
 *   ② 外部配置 {@code me.eneisyou.jaxp.config.audit.enabled} 未设为 {@code false}；③ 容器中尚未注册自定义的 {@code AuditAspect} Bean，
 *   本类就会自动创建并注册默认的 {@link AuditAspect} 单例，使全部 {@code @AuditLog} 注解无需手动配置即可生效。
 * - 【架构设计说明】
 *   之所以把审计切面单独拆成独立配置类而不合并到 {@link WebCommonAutoConfiguration}，是因为 AOP 审计完全不依赖 Servlet Web 环境；
 *   拆分后，非 Web 的批处理或命令行任务也能单独复用 {@code @AuditLog}，不会因为缺少 Web 环境而被一起跳过。
 * - 【多对多关联文件】
 *   - 自动发现清单：spring/lib_config/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
 *   - 强类型配置映射：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java 中的 Audit
 *   - 依赖的编译期可选包：spring/lib_config/pom.xml 中声明为 {@code <optional>true</optional>} 的 {@code spring-boot-starter-aspectj}
 *   - 单元测试验证：spring/lib_config/vmodel/d_put/java/me/eneisyou/jaxp/lib_config/AutoConfigurationTest.java 中的 shouldConditionallyRegisterAuditAspect()
 */
// 【注解】@AutoConfiguration（来自 Spring Boot 3/4）：
//   - 效果：声明本类是一个由 AutoConfiguration.imports 驱动加载的自动配置类，且默认关闭配置类 CGLIB 代理（proxyBeanMethods = false），
//     加快启动速度并更利于 GraalVM AOT 编译。
//   - 等效写法：底层组合了 @Configuration(proxyBeanMethods = false) + @AutoConfigureBefore/@AutoConfigureAfter 排序能力；
//     在 Spring Boot 3/4 中，自动配置类必须使用 @AutoConfiguration，不能再使用普通 @Configuration 替代（后者不应放进 AutoConfiguration.imports）。
// 【规则级别】《框架强制》
@AutoConfiguration
// 【注解】@ConditionalOnClass(Aspect.class)（来自 Spring Boot 条件装配注解）：
//   - 效果：仅当当前应用运行类路径存在 org.aspectj.lang.annotation.Aspect 字节码时才加载本配置类；
//     如果某轻量模块没引入 spring-boot-starter-aspectj，Spring Boot 读取字节码元数据后直接安全跳过，不会抛 ClassNotFoundException。
//   - 等效写法：与 @ConditionalOnClass(name = "org.aspectj.lang.annotation.Aspect") 效果等效；类在 compileOnly 作用域可见时直接写类字面量可享编译期拼写检查。
@ConditionalOnClass(Aspect.class)
// 【注解】@ConditionalOnProperty（来自 Spring Boot 条件装配注解）：
//   - 效果：读取外部配置键 `me.eneisyou.jaxp.config.audit.enabled`，当值为 "true" 时生效；
//     `matchIfMissing = true` 表示配置文件根本没写这一项时也按开启处理（默认开启，设为 false 即可一键关闭审计切面）。
@ConditionalOnProperty(prefix = "me.eneisyou.jaxp.config.audit", name = "enabled", havingValue = "true", matchIfMissing = true)
public class AuditAopAutoConfiguration {

    // =========================================================================
    // 【分区】审计切面默认单例 Bean 注册
    // =========================================================================

    /**
     * 【作用与原理】创建并向 Spring 容器注册默认 {@link AuditAspect} 单例 Bean（Bean 名称默认为方法名 {@code auditAspect}）。
     */
    // 【注解】@Bean（来自 Spring Framework）：
    //   - 效果：告诉 Spring 容器调用本方法，并将返回的 AuditAspect 实例以默认单例（Singleton）作用域注册到 IoC 容器中。
    //   - 与 @Component 的等效对比：在组件类上贴 @Component 也能注册单例 Bean，但 @Bean 写在 @AutoConfiguration 里
    //     可以配合 @ConditionalOnMissingBean 与 @ConditionalOnProperty 实现按条件装配，是编写公共 Starter 的标准做法。
    @Bean
    // 【注解】@ConditionalOnMissingBean（来自 Spring Boot）：
    //   - 效果：不传参数时默认按方法返回类型（AuditAspect.class）检查容器，只有当宿主应用没有自己定义 AuditAspect Bean 时才注册本默认实例。
    //   - 等效写法：完全等效于 @ConditionalOnMissingBean(AuditAspect.class)。
    //   - 目的：保证“业务应用自定义配置优先于公共库默认配置”，避免 Bean 冲突报错。
    // 【规则级别】《工程规范》
    @ConditionalOnMissingBean
    public AuditAspect auditAspect() {
        return new AuditAspect();
    }
}
