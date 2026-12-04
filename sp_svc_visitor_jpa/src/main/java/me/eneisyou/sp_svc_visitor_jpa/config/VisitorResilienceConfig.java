package me.eneisyou.sp_svc_visitor_jpa.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 【文件定位】异步执行与并发上限保护配置类（sp_svc_visitor_jpa/.../config/VisitorResilienceConfig.java）
 * <p>
 * - 所属层级：微服务基础配置层。
 * - 【作用与原理】
 *   专门用来集中开启两项框架级代理能力，而不把它们直接贴在主启动类 {@code VisitorJpaApplication} 上：
 *   1. {@link EnableAsync}：激活 {@code VisitorEventPublisher#onVisitorMessageSubmitted} 上的 {@code @Async}，
 *      再结合 {@code application.yaml} 中的 {@code spring.threads.virtual.enabled=true}，让 Spring Boot 4 自动使用
 *      Java 25 虚拟线程执行事务提交后的异步消息投递，不阻塞 HTTP 主请求返回；
 *   2. {@link EnableResilientMethods}：激活 Spring Framework 7 原生内置的韧性拦截器（无需引入 Resilience4j 等外部库），
 *      让 {@code VisitorService#submitMessage} 上的 {@code @ConcurrencyLimit(20)} 真正起到并发限流作用。
 * - 【调用链路】
 *   Spring 容器启动扫描到本配置类后，自动向容器注册异步代理后置处理器与韧性方法拦截器，
 *   进而分别增强 {@code VisitorEventPublisher} 的异步回调和 {@code VisitorService} 的写接口并发保护。
 * - 【避坑提醒】
 *   在 Java 25 虚拟线程模式下，Tomcat 单机可以轻松同时放进上万个并发 HTTP 请求，但底层 PostgreSQL 数据库连接池通常只有十几个连接。
 *   如果忘记写 {@code @EnableResilientMethods}，业务方法上的 {@code @ConcurrencyLimit(20)} 会被 Spring 静默忽略，
 *   高并发流量可能瞬间打满数据库连接池导致大量请求超时。
 */
// 【注解】@Configuration（来自 Spring Framework）：声明这是一个 Spring 配置类，容器启动时会自动解析类上的功能开关注解。
// 【规则级别】[工程规范] 将异步与并发保护等全局代理开关独立成配置类，便于切片测试按需隔离，避免污染主启动类。
@Configuration
// 【注解】@EnableAsync（来自 Spring Framework）：开启基于代理的 `@Async` 异步方法执行能力。
// 【作用与原理】当 `VisitorService` 提交数据库事务并触发 `AFTER_COMMIT` 领域事件时，`VisitorEventPublisher` 的监听方法
//   会借由本开关切到后台线程执行；由于 `application.yaml` 已启用虚拟线程，Spring Boot 4 会自动把默认异步执行器切换为 Java 25 虚拟线程。
// 【规则级别】[框架强制] 若不添加 `@EnableAsync`，方法上的 `@Async` 不会生效，监听逻辑会在当前请求线程里同步执行。
@EnableAsync
// 【注解】@EnableResilientMethods（来自 Spring Framework 7）：开启框架原生的并发限制与重试方法拦截器。
// 【作用与原理】容器启动后会扫描标有 `@ConcurrencyLimit` 或 `@Retryable` 的 Bean，并为其套上并发信号量拦截代理，
//   确保 `VisitorService#submitMessage` 最多只有 20 个并发调用同时进入写库流程。
// 【规则级别】[框架强制] 必须显式启用本注解，`@ConcurrencyLimit(20)` 才会真正拦截超额并发请求。
@EnableResilientMethods
public class VisitorResilienceConfig {
}
