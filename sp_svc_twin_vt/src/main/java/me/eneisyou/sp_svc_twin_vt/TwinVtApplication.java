package me.eneisyou.sp_svc_twin_vt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】现代虚拟线程路线数字分身微服务启动入口（{@code sp_svc_twin_vt}，默认端口 8183）
 * <p>
 * - 模块定位：本微服务与传统路线姐妹模块 {@code sp_svc_twin_r4j}（默认端口 8083）对外提供 100% 一致的 REST 接口，
 *   内部全面采用 2026 年 Spring Boot 4.2 + Java 25 官方推荐的新一代生产技术栈：
 *   1) Java 25 虚拟线程（{@code spring.threads.virtual.enabled=true}）搭配正式转正的 {@code ScopedValue} 请求链路上下文；
 *   2) Spring Framework 7 原生零依赖韧性（{@code @Retryable} + {@code @ConcurrencyLimit(16)}）混搭 Resilience4j {@code @CircuitBreaker} 熔断补位；
 *   3) 生产主流 Redis 会话存储（{@code StringRedisTemplate} + Jackson 3 {@code JsonMapper} + 规范键 {@code twin:session:<id>} 与 30 分钟续期 TTL）；
 *   4) Spring 7 {@code @HttpExchange} 声明式 HTTP 客户端与 Spring AI 2.0 {@code @Tool} 工具调用能力。
 * - 上下游引用：
 *   * 进程入口：由容器或本地 Gradle 启动并引导 Spring IoC 容器，基础设施开关解耦存放在 {@code config/} 目录下的专属配置类中。
 */
// 【注解】@SpringBootApplication：Spring Boot 顶层组合启动注解（聚合 @SpringBootConfiguration、@EnableAutoConfiguration 与 @ComponentScan），
//   以 me.eneisyou.sp_svc_twin_vt 为根包扫描注册所有组件，并自动装配虚拟线程 Tomcat、Jackson 3、StringRedisTemplate 与 Resilience4j 断路器切面。
@SpringBootApplication
public class TwinVtApplication {

    /**
     * 【作用】JVM 启动主入口，拉起 Spring Boot 4 容器并在 8183 端口对外提供基于 Java 25 虚拟线程的数字分身服务。
     */
    public static void main(String[] args) {
        SpringApplication.run(TwinVtApplication.class, args);
    }
}
