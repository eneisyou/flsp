package me.eneisyou.sp_svc_visitor_mybatis.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 【L1 文件定位】Java 25 虚拟线程异步执行与 Spring Framework 7 原生韧性保护配置类（MyBatis 版）
 * <p>
 * - 职责：与 {@code sp_svc_visitor_jpa} 保持严格对称，把两项框架级横切代理开关从主启动类拆出来集中配置：
 *   1) {@link EnableAsync}：激活 {@code VisitorEventPublisher#onVisitorMessageSubmitted} 上的 {@code @Async}，
 *      结合 {@code spring.threads.virtual.enabled=true} 自动把事务提交后的通知派发到 Java 25 虚拟线程执行；
 *   2) {@link EnableResilientMethods}：激活 Spring Framework 7 内置的零外部依赖并发保护机制，
 *      让 {@code VisitorService#submitMessage} 上的 {@code @ConcurrencyLimit(20)} 真正拦截超额并发流量。
 * - 上下游引用：由 Spring 自动扫描生效，直接支撑 {@code VisitorService} 的连接池并发保护与 {@code VisitorEventPublisher} 的异步回调。
 */
// 【注解】@Configuration：声明本类为 Spring 配置类，集中存放异步执行与韧性方法的全局开关而不污染 VisitorMybatisApplication 启动类。
//   把基础设施开关放进独立配置类是 Spring Boot 4 推荐的模块化做法，做局部切片测试时不会误加载不需要的代理后置处理器。
@Configuration
// 【注解】@EnableAsync：开启 Spring 异步方法调用代理，使标有 @Async 的事件监听方法在独立后台线程里运行而不拖慢主请求返回。
//   配合 application.yaml 开启的虚拟线程总开关，Spring Boot 4 会自动把默认任务执行器切换为 Java 25 虚拟线程。
@EnableAsync
// 【注解】@EnableResilientMethods：开启 Spring Framework 7 原生零第三方依赖的韧性拦截器，让 @ConcurrencyLimit 和 @Retryable 生效。
//   虚拟线程把 HTTP 并发上限拉到数万级之后，如果不靠这个开关激活 @ConcurrencyLimit(20)，底层数据库连接池会被海量写请求瞬间打爆。
@EnableResilientMethods
public class VisitorResilienceConfig {
}
