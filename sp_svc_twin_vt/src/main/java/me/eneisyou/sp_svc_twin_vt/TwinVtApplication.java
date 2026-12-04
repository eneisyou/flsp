package me.eneisyou.sp_svc_twin_vt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】现代虚拟线程路线数字分身微服务启动入口（sp_svc_twin_vt/.../TwinVtApplication.java，默认端口 8183）
 * <p>
 * - 所属层级：后端微服务进程启动入口。
 * - 【作用与原理】
 *   负责拉起 Spring Boot 4.2 应用容器并启动内嵌虚拟线程 Tomcat，对外在 8183 端口提供个人数字分身对话与推荐提问接口。
 *   具体的容错开关与跨服务客户端工厂分别放在 {@code config/TwinResilienceConfig.java} 和
 *   {@code config/TwinHttpClientConfig.java} 中，保持主启动类干净纯粹。
 * - 【对比学习】
 *   本服务（端口 {@code 8183}）与传统路线姐妹模块 {@code sp_svc_twin_r4j}（端口 {@code 8083}）对外接口和返回 JSON 100% 一致，
 *   内部全面采用 2026 年 Java 25 + Spring Boot 4.2 现代技术栈：
 *   1. Java 25 虚拟线程（{@code spring.threads.virtual.enabled=true}）搭配正式转正的 {@code ScopedValue} 请求追踪上下文；
 *   2. Spring Framework 7 零额外依赖的 {@code @Retryable} 与 {@code @ConcurrencyLimit(16)}，混搭官方推荐的 Resilience4j {@code @CircuitBreaker} 熔断补位；
 *   3. 生产主流 Redis 会话存储（{@code StringRedisTemplate} + Jackson 3 {@code JsonMapper} + 规范键 {@code twin:session:<id>} 与 30 分钟续期过期时间）；
 *   4. Spring 7 {@code @HttpExchange} 声明式 HTTP 客户端与 Spring AI 2.0 {@code @Tool} 工具调用能力。
 * - 【调用链路】
 *   JVM 启动 {@link #main(String[])} → {@code SpringApplication.run} 扫描 {@code me.eneisyou.sp_svc_twin_vt} 包下全部组件 →
 *   自动装配虚拟线程 Tomcat、Jackson 3、{@code StringRedisTemplate}、Spring 7 容错处理器与 Resilience4j 断路器切面。
 */
// 【注解】@SpringBootApplication（来自 Spring Boot）：顶层组合启动注解（聚合 `@SpringBootConfiguration`、`@EnableAutoConfiguration` 与 `@ComponentScan`），
//   默认扫描当前类所在根包 `me.eneisyou.sp_svc_twin_vt` 及其所有子包，自动注册全部控制器、服务、管理器和配置类。
@SpringBootApplication
public class TwinVtApplication {

    // =========================================================================
    // 【分区】JVM 进程启动主入口
    // =========================================================================

    /**
     * 【作用与原理】启动 Spring Boot 4 容器，监听 8183 端口并以 Java 25 虚拟线程模式对外提供数字分身 HTTP 服务。
     */
    public static void main(String[] args) {
        SpringApplication.run(TwinVtApplication.class, args);
    }
}
