// 声明当前类所属的 Java 包路径，归属纯原生 SSR 管理后台模块的配置层
package me.eneisyou.jaxp.svc_admin_vanilla.config;

// 导入 Spring 核心配置类注解 @Configuration，用于让组件扫描识别本类为配置源
import org.springframework.context.annotation.Configuration;
// 导入 Spring Framework 7 内置的声明式容错代理总开关注解 @EnableResilientMethods
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * 【文件定位】Spring Framework 7 原生重试能力开启配置类（{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/config/AdminResilienceConfig.java}）
 *
 * - 所属层级：后端配置层（{@code config/}），与 {@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/config/AdminSecurityConfig.java} 同级。
 * - 【作用与原理】
 *   在不引入 Resilience4j 或旧版 Spring Retry 第三方库的前提下，打开 Spring Framework 7 内置的声明式重试拦截代理，
 *   让 {@link me.eneisyou.jaxp.svc_admin_vanilla.service.AdminGatewayService} 中标注了 {@code @Retryable} 的 4 个同进程只读查询方法
 *   在遇到瞬时数据库连接抖动或缓存超时异常时，自动按指数退避策略执行重试。
 * - 【调用链路】
 *   - 总装加载：生产环境由 {@code spring/app_jpa/src/main/java/me/eneisyou/jaxp/app_jpa/JaxpJpaApplication.java}
 *     通过 {@code @SpringBootApplication(scanBasePackages = ...)} 扫描加载；独立单测由
 *     {@code spring/svc_admin_vanilla/vmodel/d_put/java/me/eneisyou/jaxp/svc_admin_vanilla/AdminVanillaTestApplication.java} 自动扫描加载；
 *   - 拦截目标：{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java}
 *     中的 4 个 {@code @Retryable} 只读方法；
 *   - 自动化验证：{@code spring/svc_admin_vanilla/vmodel/d_put/java/me/eneisyou/jaxp/svc_admin_vanilla/AdminVanillaSecurityTest.java}
 *     中的 {@code shouldRetryTransientReadFailureViaSpring7Retryable} 验证首次抛异常后第二次自动重试成功。
 * - 【对比学习】
 *   管理后台属于低频内部页面，只需要针对幂等只读查询提供轻量级自动重试，因此直接采用 Spring 7 原生
 *   {@code @EnableResilientMethods}（与 {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/config/AdminResilienceConfig.java} 保持对称）；
 *   面向公网大流量 AI 对话的 {@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java}
 *   则需要熔断器与限流器组合防护，因此选用 Resilience4j。
 * - 【规则级别】《框架强制》 在 Spring Framework 7 中，如果只在业务方法上贴 {@code @Retryable} 却不在配置类上声明
 *   {@code @EnableResilientMethods}，重试拦截切面不会向容器注册，方法上的 {@code @Retryable} 注解会被静默忽略。
 */
// 【注解】@Configuration（来自 Spring Framework）：
//   - 实际效果：向 Spring 容器声明本类是独立配置类，启动时解析其类级导入注解并注册相关基础设施 Bean。
//   - 等效写法：可把 @EnableResilientMethods 直接移到启动类 JaxpJpaApplication 上，或用 @Component 搭配配置解析。
//   - 选择原因：本模块是 java-library 业务域库（不自带 main 启动类），把重试总开关独立放在配置类里，
//     无论被 app_jpa 总装还是被 AdminVanillaTestApplication 独立单测加载，都能稳定生效且职责边界清晰。
@Configuration
// 【注解】@EnableResilientMethods（来自 Spring Framework 7）：
//   - 实际效果：向容器注册 Spring 原生容错方法后置处理器（RetryAnnotationBeanPostProcessor 等），
//     为所有带有 @Retryable 或 @ConcurrencyLimit 方法的 Bean 自动生成运行期 AOP 代理。
//   - 等效写法：底层等效于手动注册 Spring Framework 7 的 RetryAnnotationBeanPostProcessor 与 ConcurrencyLimitBeanPostProcessor Bean，
//     或引入旧版 spring-retry 并标注 @EnableRetry（已随 Spring 7 内置能力替代）。
//   - 选择原因：零额外第三方依赖、与 GraalVM AOT / Native 编译天然兼容，且直接复用 Spring Framework 7 官方标准注解。
@EnableResilientMethods
public class AdminResilienceConfig {
    // 本类不需要声明额外 @Bean 方法，仅作为承载 @EnableResilientMethods 开关的独立配置载体
}
