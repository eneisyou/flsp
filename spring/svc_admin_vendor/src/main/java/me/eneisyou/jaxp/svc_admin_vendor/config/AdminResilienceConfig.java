package me.eneisyou.jaxp.svc_admin_vendor.config;

// 导入 Spring 配置类标记注解，使容器启动时自动扫描并加载本基础设施配置
import org.springframework.context.annotation.Configuration;
// 导入 Spring Framework 7 内置方法容错总开关注解，向容器注册 RetryAnnotationBeanPostProcessor 与 ConcurrencyLimitBeanPostProcessor
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * 【文件定位】Spring Framework 7 原生重试能力总开关配置类（spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/config/AdminResilienceConfig.java）
 *
 * - 所属层级：后端管理后台 SSR 域（Vendor 路线）-&gt; 容错基础设施配置层（{@code config/}）。
 * - 【作用与原理】
 *   在不引入 Resilience4j 或 Spring Retry 等任何外部依赖的前提下，开启 Spring Framework 7 内置的方法级容错支持，
 *   让 {@link me.eneisyou.jaxp.svc_admin_vendor.service.AdminGatewayService} 中标注了 {@code @Retryable} 的 4 个跨模块只读查询方法，
 *   在底层云托管 PostgreSQL 或托管 Redis 出现偶发短暂故障时按指数退避自动重试。
 * - 【对比学习】全仓各业务域使用的容错组合分工：
 *   - 管理后台（{@code svc_admin_vendor}、{@code svc_admin_vanilla}）：仅使用 Spring 7 原生 {@code @Retryable} 保护幂等只读查询；
 *   - 访客互动域（{@code svc_visitor_mybatis}、{@code svc_visitor_jpa}）：使用 Spring 7 原生 {@code @ConcurrencyLimit} 控制并发上限，配合自定义每分钟滑动窗口限流；
 *   - 数字分身域（{@code svc_twin_vt}）：使用 Spring 7 原生 {@code @Retryable} + {@code @ConcurrencyLimit} 混搭 Resilience4j {@code @CircuitBreaker}；
 *   - 数字分身域（{@code svc_twin_r4j}）：使用 Resilience4j 完整容错四件套（{@code @CircuitBreaker}、{@code @Retry}、{@code @RateLimiter}、{@code @Bulkhead}）。
 * - 【避坑提醒】
 *   若遗漏本类或漏写 {@code @EnableResilientMethods}，Spring 容器在独立运行本模块测试（{@code AdminVendorSecurityTest}）时不会创建重试代理，
 *   {@code AdminGatewayService} 上的 {@code @Retryable} 注解会被静默忽略且不会报错。
 * - 【多对多关联文件】
 *   * 激活的目标业务类：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java}
 *   * 重试生效验证测试：{@code spring/svc_admin_vendor/vmodel/d_put/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorSecurityTest.java#shouldRetryTransientReadFailureViaSpring7Retryable}
 *   * 对照组同类配置：{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/config/AdminResilienceConfig.java}
 */
// 【注解】@Configuration（来自 Spring Framework）：
//   作用与效果：声明本类为 Spring 配置类，确保不论是在总装单体 app_mybatis 还是独立测试 AdminVendorTestApplication 中都能被组件扫描自动加载。
//   等效说明：因本类不含内部 @Bean 互调方法，与 @Configuration(proxyBeanMethods = false) 效果等效；使用标准 @Configuration 保持全项目写法统一。
@Configuration
// 【注解】@EnableResilientMethods（来自 Spring Framework 7）：
//   作用与效果：向 Spring 容器导入并注册 RetryAnnotationBeanPostProcessor 与 ConcurrencyLimitBeanPostProcessor，
//   在 Bean 初始化后为标注了 @Retryable / @ConcurrencyLimit 的方法自动生成拦截代理。
//   等效说明：无内置替代快捷注解；若不贴本注解，只能手动声明上述两个 BeanPostProcessor。
//   【规则级别】《框架强制》 Spring Framework 7 默认关闭内置容错拦截器，必须显式启用本注解。
@EnableResilientMethods
public class AdminResilienceConfig {
    // 纯开关注解配置类，无需额外声明自定义 Bean 或调整切面顺序（本模块不混用 Resilience4j 断路器）
}
