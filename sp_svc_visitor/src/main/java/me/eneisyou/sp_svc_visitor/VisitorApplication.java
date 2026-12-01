package me.eneisyou.sp_svc_visitor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】访客互动与统计微服务启动入口（{@code sp_svc_visitor}，默认端口 8082）
 * <p>
 * - 本服务承载的核心教学组合：
 *   1) 线程模型对照（方案 B）：开启 Java 25 虚拟线程 + JDK 25 正式转正 {@code ScopedValue}（见 {@code VisitorTraceContext}）；
 *   2) 容错韧性对照（方案 A）：Spring Framework 7 原生零依赖 {@code @ConcurrencyLimit}（见 {@code VisitorResilienceConfig} & {@code VisitorService}）；
 *   3) 事务事件解耦：{@code @TransactionalEventListener(AFTER_COMMIT)} + {@code @Async}（见 {@code VisitorEventPublisher}）；
 *   4) RabbitMQ 可靠消息：Topic 交换机 + 死信队列 DLQ（见 {@code VisitorEventConsumer}）。
 * - 为什么把 {@code @EnableAsync} 和 {@code @EnableResilientMethods} 拆到 {@code VisitorResilienceConfig}？
 *   【规范】保持主启动类纯净，避免未来新增 {@code @DataJpaTest} / {@code @WebMvcTest} 切片测试时误加载无关代理切面。
 */
// 【注解】@SpringBootApplication：Spring Boot 顶层组合启动注解（等价于 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan）
//   - 底层机制：以当前包 me.eneisyou.sp_svc_visitor 为根扫描全部组件，并读取 classpath 下的 AutoConfiguration.imports 按条件自动装配 Tomcat（虚拟线程版）、JPA、Liquibase 与 RabbitMQ；
//   - [规范] 主启动类只保留 @SpringBootApplication，将 @EnableAsync / @EnableResilientMethods 隔离到 VisitorResilienceConfig，避免切片测试误加载。
@SpringBootApplication
public class VisitorApplication {

    /**
     * 【作用】JVM 启动入口，引导创建 Spring IoC 容器并拉起内嵌 Web 容器（默认监听 8082 端口）。
     */
    public static void main(String[] args) {
        SpringApplication.run(VisitorApplication.class, args);
    }
}
