package me.eneisyou.sp_svc_visitor_jpa.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 【L1 文件定位】Java 25 虚拟线程异步执行与 Spring Framework 7 原生韧性保护配置类（JPA 版）
 * <p>
 * - 职责：专门把两项框架级横切能力从主启动类拆出来集中开启，避免切片测试误加载：
 *   1) {@link EnableAsync}：让 {@code VisitorEventPublisher#onVisitorMessageSubmitted} 上的 {@code @Async}
 *      真正生效；再配合 {@code application.yaml} 里的 {@code spring.threads.virtual.enabled=true}，
 *      Spring Boot 4 会自动把后台异步任务交给 Java 25 虚拟线程来跑，绝不阻塞主请求返回；
 *   2) {@link EnableResilientMethods}：开启 Spring Framework 7 原生自带、不需要引入第三方依赖的韧性拦截器，
 *      让 {@code VisitorService#submitMessage} 上的 {@code @ConcurrencyLimit(20)} 真正起作用。
 * - 上下游引用：被 Spring 组件扫描自动加载，向下直接驱动 {@code VisitorService} 的并发限流与
 *   {@code VisitorEventPublisher} 的虚拟线程异步回调。
 */
// 【注解】@Configuration：声明这是一个专门存放基础设施开关的 Spring 配置类，容器启动时会优先解析它上面的功能开关。
//   之所以单独建这个类而不是把注解全贴在 VisitorJpaApplication 启动类上，是为了让切片测试可以按需隔离这些代理增强，
//   避免只测数据库或只测控制器时强行拉起异步线程池和并发拦截器。
@Configuration
// 【注解】@EnableAsync：向 Spring 容器注册异步方法代理后置处理器，让标了 @Async 的方法不再同步卡死当前请求线程。
//   当 VisitorService 提交数据库事务后发出领域事件，VisitorEventPublisher 上的监听方法就会借由这个开关切到后台线程执行；
//   又因为我们在 application.yaml 打开了虚拟线程总开关，Spring Boot 4 会自动把默认异步执行器换成 Java 25 虚拟线程。
@EnableAsync
// 【注解】@EnableResilientMethods：Spring Framework 7 内置的零外部依赖韧性方法总开关，用来启用并发限制与方法重试拦截器。
//   开启 Java 25 虚拟线程后，单机可以轻松同时涌入成千上万个 HTTP 请求，但底层 PostgreSQL 数据库连接池通常只有十几个连接；
//   如果不加本注解，VisitorService#submitMessage 上的 @ConcurrencyLimit(20) 会被静默忽略，海量虚拟线程会瞬间打满连接池。
@EnableResilientMethods
public class VisitorResilienceConfig {
}
