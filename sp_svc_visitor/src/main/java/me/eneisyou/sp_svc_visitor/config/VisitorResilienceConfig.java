package me.eneisyou.sp_svc_visitor.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 【L1 文件定位】异步虚拟线程执行与 Spring Framework 7 原生韧性配置类
 * <p>
 * - 职责：集中开启两项核心框架代理能力：
 *   1) {@link EnableAsync}：激活 {@code VisitorEventPublisher#onVisitorMessageSubmitted} 上的 {@code @Async}，
 *      结合 {@code spring.threads.virtual.enabled: true} 自动把异步任务派发到 Java 25 虚拟线程执行；
 *   2) {@link EnableResilientMethods}：激活 Spring Framework 7 / Spring Boot 4 内置的零外部依赖韧性注解
 *      （{@code @ConcurrencyLimit} 与 {@code @Retryable}）。
 * - 容错韧性对照教学：
 *   * 本服务（{@code @ConcurrencyLimit}）+ {@code sp_svc_admin}（{@code @Retryable}）演示 **Spring 7 原生轻量韧性**；
 *   * {@code sp_svc_twin} 演示 **Resilience4j 2.4.0 断路器状态机（{@code @CircuitBreaker}）**。
 */
// 【注解】@Configuration：声明本类为 Spring 配置类，容器启动时将其注册为配置源并解析其上的功能开关与 @Bean 定义
//   - 底层机制：默认 proxyBeanMethods = true（CGLIB 代理保证同类 @Bean 间调用返回单例）；
//   - [规范] 与 VisitorApplication 解耦存放基础设施开关，便于按需启用或被测试配置精确控制。
@Configuration
// 【注解】@EnableAsync：开启 Spring 异步方法代理拦截（注册 AsyncAnnotationBeanPostProcessor）
//   - 底层机制：为标注 @Async 的方法生成动态代理，把调用提交给 TaskExecutor 异步执行；
//   - [联动] 当 application.yaml 开启 spring.threads.virtual.enabled=true 时，Spring Boot 4 自动将默认执行器切换为基于 Java 25 虚拟线程的 SimpleAsyncTaskExecutor，直接驱动 VisitorEventPublisher#onVisitorMessageSubmitted。
@EnableAsync
// 【注解】@EnableResilientMethods：Spring Framework 7 / Spring Boot 4 原生零外部依赖的韧性方法开关
//   - 底层机制：注册 ResilienceMethodInterceptor 切面拦截器，扫描并织入 @ConcurrencyLimit（舱壁并发限流）与 @Retryable（方法级重试）；
//   - [强制] 未添加本注解时，VisitorService 上的 @ConcurrencyLimit(20) 会被静默忽略，没有任何限流效果；
//   - [取舍] 相比引入 Resilience4j（见 sp_svc_twin 的 @CircuitBreaker），Spring 7 原生方案零第三方依赖、对 GraalVM 原生镜像最友好，适合并发保护与轻量重试。
@EnableResilientMethods
public class VisitorResilienceConfig {
}
