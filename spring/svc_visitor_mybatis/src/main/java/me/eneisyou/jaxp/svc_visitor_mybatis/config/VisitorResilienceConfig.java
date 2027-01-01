// 声明本类所属包路径，位于纯 MyBatis 访客业务模块的基础设施配置包下
package me.eneisyou.jaxp.svc_visitor_mybatis.config;

// 引入 Spring 配置类声明注解
import org.springframework.context.annotation.Configuration;
// 引入 Spring Framework 7 内置韧性方法开关注解，激活 @ConcurrencyLimit 与 @Retryable
import org.springframework.resilience.annotation.EnableResilientMethods;
// 引入 Spring 异步方法执行开关注解，激活 @Async
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 【文件定位】虚拟线程异步执行与 Spring Framework 7 并发保护配置类（{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/config/VisitorResilienceConfig.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 基础设施开关配置层（{@code config}）。
 * - 【作用与原理】
 *   把两项全局横切代理开关从启动类独立到专用配置类中集中声明：
 *   1. 通过 {@link EnableAsync} 激活 {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPublisher.java}
 *      的 {@code onVisitorMessageSubmitted} 上的 {@code @Async} 注解；配合 {@code spring.threads.virtual.enabled: true}
 *      （见 {@code spring/app_mybatis/src/main/resources/application.yml} 与 {@code spring/svc_visitor_mybatis/vmodel/d_put/resources/application.yml}），
 *      Spring Boot 4 会自动把默认异步任务执行器切换为 Java 25 虚拟线程执行器；
 *   2. 通过 {@link EnableResilientMethods} 激活 Spring Framework 7 原生韧性方法拦截器（无需额外引入 Resilience4j），
 *      让 {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java}
 *      的 {@code submitMessage} 方法上的 {@code @ConcurrencyLimit(20)} 真正限制高并发写库流量。
 * - 【依赖来源】
 *   生产环境由 {@code spring/app_mybatis/src/main/java/me/eneisyou/jaxp/app_mybatis/JaxpMybatisApplication.java}（独立测试由
 *   {@code spring/svc_visitor_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_mybatis/VisitorMybatisTestApplication.java}）自动扫描加载。
 * - 【对比学习】
 *   与 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/config/VisitorResilienceConfig.java} 写法完全一致。
 * - 【避坑提醒】
 *   启用 Java 25 虚拟线程后，Web 容器可以极低内存接住大量并发连接，但底层 PostgreSQL 与 HikariCP 连接池仍是有限资源；
 *   若漏写 {@code @EnableResilientMethods}，业务方法上的 {@code @ConcurrencyLimit(20)} 不会编译报错但完全不生效，高并发写入会耗尽数据库连接池。
 */
// 【注解】@Configuration（来自 Spring Framework）：
//   1. 作用与效果：声明本类为 Spring 基础设施配置类，集中承载全局开关而不污染引导类。
//   2. 等效替代：若本类无内部互调 `@Bean` 方法，等效于 `@Configuration(proxyBeanMethods = false)`；标准 `@Configuration` 便于后续按需追加自定义 `AsyncConfigurer`。
// 【规则级别】《工程规范》 将全局代理开关注解独立到专用配置类，避免在切片测试中误加载无关基础设施。
@Configuration
// 【注解】@EnableAsync（来自 Spring Framework）：
//   1. 作用与效果：注册 `AsyncAnnotationBeanPostProcessor`，为带 `@Async` 的 Bean 生成异步代理，使事务提交后的 CloudEvents 推送运行在后台虚拟线程而不阻塞 HTTP 响应。
//   2. 等效替代：手工注入 `AsyncTaskExecutor` 或 `Executor` 在业务方法里写 `executor.execute(...)`；声明式 `@Async` 与 `@TransactionalEventListener` 组合更清晰简洁。
@EnableAsync
// 【注解】@EnableResilientMethods（来自 Spring Framework 7）：
//   1. 作用与效果：注册 Spring 7 原生韧性方法后置处理器，激活容器内所有 `@ConcurrencyLimit` 与 `@Retryable` 注解。
//   2. 等效替代：引入第三方 Resilience4j（`io.github.resilience4j`）并配置 Bulkhead / Retry 切面（见 `svc_twin_r4j`）；
//      在只需基础并发限流的场景下，Spring 7 原生注解零第三方依赖且更贴合 AOT 编译。
// 【规则级别】《框架强制》 仅在方法上写 `@ConcurrencyLimit` 不会自动生效，必须配合 `@EnableResilientMethods`。
@EnableResilientMethods
public class VisitorResilienceConfig {
    // 本类专门承载异步与韧性方法代理开关，无需额外字段或方法
}
