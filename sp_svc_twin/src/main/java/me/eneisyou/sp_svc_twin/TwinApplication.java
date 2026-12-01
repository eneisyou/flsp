package me.eneisyou.sp_svc_twin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】AI 数字分身微服务启动入口（{@code sp_svc_twin}，默认端口 8083）
 * <p>
 * - 本服务承载的核心教学组合：
 *   1) Spring 7 声明式 HTTP 客户端（{@code @HttpExchange} + {@code RestClient}，取代旧版 OpenFeign）；
 *   2) Resilience4j 2.4.0 断路器状态机（{@code @CircuitBreaker} + {@code fallbackMethod}）；
 *   3) Spring Data Redis 对象实体映射（{@code @RedisHash} + {@code @TimeToLive} 会话存储）；
 *   4) Spring AI 2.0 工具调用（{@code @Tool} / {@code @ToolParam} + 可选 {@code ChatClient}）；
 *   5) RabbitMQ 变更订阅（监听 {@code sp_svc_resume} 广播的 {@code resume.updated} 事件实时刷新知识快照）。
 */
// 【注解】@SpringBootApplication：Spring Boot 顶层组合启动注解（@SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan）
//   - 底层机制：扫描 me.eneisyou.sp_svc_twin 下全部组件，并按 classpath 自动装配虚拟线程 Tomcat、Resilience4j 熔断器切面、
//     Spring Data Redis 仓储（TwinSessionRedisRepository）、RabbitMQ 与 Spring AI 2.0 基础设施；
//   - [规范] 主启动类保持纯净无额外 @Enable* 注解，将 @HttpExchange 代理装配独立在 TwinHttpClientConfig。
@SpringBootApplication
public class TwinApplication {

    /**
     * 【作用】JVM 启动入口，引导初始化 Spring IoC 容器并启动数字分身微服务（默认端口 8083）。
     */
    public static void main(String[] args) {
        SpringApplication.run(TwinApplication.class, args);
    }
}
