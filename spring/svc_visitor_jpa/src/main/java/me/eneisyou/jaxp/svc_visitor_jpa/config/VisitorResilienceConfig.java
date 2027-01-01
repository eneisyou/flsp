// 声明本类所属包路径，位于纯 Spring Data JPA 访客业务模块的基础设施配置包下
package me.eneisyou.jaxp.svc_visitor_jpa.config;

// 引入 Spring 配置类声明注解
import org.springframework.context.annotation.Configuration;
// 引入 Spring Framework 7 内置韧性方法开关注解，激活 @ConcurrencyLimit 与 @Retryable
import org.springframework.resilience.annotation.EnableResilientMethods;
// 引入 Spring 异步方法执行开关注解，激活 @Async
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 【文件定位】虚拟线程异步执行与 Spring Framework 7 并发保护配置类（{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/config/VisitorResilienceConfig.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 基础设施开关配置层（{@code config}）。
 * - 【作用与原理】
 *   将两项全局横切代理开关从启动类（生产 {@code JaxpJpaApplication} / 测试 {@code VisitorJpaTestApplication}）独立出来集中声明：
 *   1. {@link EnableAsync}：激活 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPublisher.java}
 *      方法上的 {@code @Async}；结合 {@code spring.threads.virtual.enabled: true}，由 Spring Boot 4 自动使用 Java 25 虚拟线程异步发布 CloudEvents；
 *   2. {@link EnableResilientMethods}：激活 Spring Framework 7 原生韧性方法拦截器（无需第三方 Resilience4j），
 *      让 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java} 上的
 *      {@code @ConcurrencyLimit(20)} 真正限制高并发写库请求数。
 * - 【依赖来源】
 *   生产环境由 {@code spring/app_jpa/src/main/java/me/eneisyou/jaxp/app_jpa/JaxpJpaApplication.java}（独立测试由
 *   {@code spring/svc_visitor_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_jpa/VisitorJpaTestApplication.java}）自动扫描注册。
 * - 【避坑提醒】
 *   开启虚拟线程后 Tomcat 可同时接入大量并发连接，但底层 PostgreSQL 与 HikariCP 连接池仍有限；
 *   如果遗漏 {@code @EnableResilientMethods}，业务方法上的 {@code @ConcurrencyLimit(20)} 会被静默忽略，高并发写入会瞬间打满连接池。
 */
// 【注解】@Configuration（来自 Spring Framework）：声明基础设施配置类，便于在切片测试中按需隔离而不污染启动类；
//   若无内部互调 `@Bean` 方法，等效于 `@Configuration(proxyBeanMethods = false)`。
// 【规则级别】《工程规范》 全局代理开关注解应拆入专用 `@Configuration` 类。
@Configuration
// 【注解】@EnableAsync（来自 Spring Framework）：开启基于动态代理的 `@Async` 异步方法调度；
//   等效替代为手工注入 `AsyncTaskExecutor` 在方法体内显式 `execute(...)`。
// 【规则级别】《框架强制》 缺少 `@EnableAsync` 时，监听方法上的 `@Async` 不会报错但会在请求主线程同步执行。
@EnableAsync
// 【注解】@EnableResilientMethods（来自 Spring Framework 7）：开启框架原生的 `@ConcurrencyLimit` 与 `@Retryable` 拦截代理；
//   等效替代为引入第三方 Resilience4j Bulkhead/Retry 切面；原生注解零第三方依赖且更适配 AOT。
// 【规则级别】《框架强制》 缺少本注解时 `@ConcurrencyLimit(20)` 不会生效。
@EnableResilientMethods
public class VisitorResilienceConfig {
    // 本类专门承载异步与韧性方法代理开关，无需额外成员
}
