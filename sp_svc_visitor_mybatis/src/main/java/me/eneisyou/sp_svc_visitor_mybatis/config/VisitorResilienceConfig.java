package me.eneisyou.sp_svc_visitor_mybatis.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 【文件定位】虚拟线程异步执行与 Spring Framework 7 并发保护配置类（sp_svc_visitor_mybatis/.../config/VisitorResilienceConfig.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 基础设施开关配置层。
 * - 【作用与原理】
 *   把两项框架级横切代理开关从主启动类独立出来集中声明：
 *   <ol>
 *     <li>通过 {@link EnableAsync} 激活 {@code VisitorEventPublisher#onVisitorMessageSubmitted} 上的 {@code @Async}，
 *         配合 {@code application.yaml} 中的 {@code spring.threads.virtual.enabled=true}，让事务提交后的通知在 Java 25 虚拟线程中异步执行；</li>
 *     <li>通过 {@link EnableResilientMethods} 激活 Spring Framework 7 内置的并发保护切面（无需额外引入 Resilience4j 等第三方库），
 *         让 {@code VisitorService#submitMessage} 上的 {@code @ConcurrencyLimit(20)} 真正对高并发写请求限流护库。</li>
 *   </ol>
 * - 【依赖来源】
 *   本类位于启动类子包 {@code config} 下，启动时由 {@code @SpringBootApplication} 自动扫描并注册进 Spring 容器；
 *   两个开关分别由 Spring Framework 内置的异步处理后置处理器与韧性方法后置处理器负责落地生效。
 * - 【对比学习】
 *   与 {@code sp_svc_visitor_jpa} 中的同名配置类保持完全对称，确保两套持久层对照组在线程模型与并发保护条件上完全一致。
 * - 【避坑提醒】
 *   开启 Java 25 虚拟线程后，Tomcat 可轻松接住数万级并发 HTTP 请求，但底层 PostgreSQL 与 HikariCP 连接池容量依然有限；
 *   如果忘记在这里启用 {@code @EnableResilientMethods}，业务方法上的 {@code @ConcurrencyLimit(20)} 会变成无效摆设，高并发写流量会直接挤爆数据库连接池。
 */
// 【注解】@Configuration（Spring Framework）：声明本类为 Spring 配置类，集中管理异步与并发保护开关，让主启动类保持干净。
// 【规则级别】[工程规范] 将全局横切特性开关放进独立配置类，有助于控制测试上下文加载范围。
@Configuration
// 【注解】@EnableAsync（Spring Framework）：开启 @Async 异步方法动态代理，让事务提交后的事件通知在后台线程异步运行，不拖慢 HTTP 接口响应。
// 【作用与原理】因为 application.yaml 开启了 spring.threads.virtual.enabled=true，Spring Boot 4 会自动把默认异步执行器切换为 Java 25 虚拟线程。
@EnableAsync
// 【注解】@EnableResilientMethods（Spring Framework 7 原生注解）：开启内置韧性方法拦截器，使 @ConcurrencyLimit 与 @Retryable 注解真正生效。
// 【规则级别】[框架强制] 仅在方法上标注 @ConcurrencyLimit 不会自动生效，必须在配置类上开启 @EnableResilientMethods 才会注册对应的拦截代理。
@EnableResilientMethods
public class VisitorResilienceConfig {
}
