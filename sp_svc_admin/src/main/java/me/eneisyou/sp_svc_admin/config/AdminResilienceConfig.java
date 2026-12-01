package me.eneisyou.sp_svc_admin.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * 【L1 文件定位】Spring Framework 7 原生韧性配置类（激活 {@code @Retryable}）
 * <p>
 * - 职责：零外部依赖开启 Spring 7 内置的声明式重试切面，供 {@code AdminGatewayService} 在通过
 *   {@code @HttpExchange} 拉取下游只读数据时自动对抗瞬时网络抖动。
 * - 容错对照教学：
 *   * {@code sp_svc_admin}（本类）：Spring 7 原生 {@code @Retryable}（幂等读瞬时抖动重试）；
 *   * {@code sp_svc_visitor}：Spring 7 原生 {@code @ConcurrencyLimit}（虚拟线程写入并发闸门）；
 *   * {@code sp_svc_twin}：Resilience4j 2.4.0 {@code @CircuitBreaker}（断路器状态机熔断降级）。
 */
// 【注解】@Configuration：声明本类为 Spring 韧性基础设施配置类，保持与 AdminApplication 主启动类解耦
@Configuration
// 【注解】@EnableResilientMethods：Spring Framework 7 / Spring Boot 4 原生零外部依赖韧性总开关
//   - 底层机制：向容器注册韧性方法拦截器，扫描并织入 @Retryable 与 @ConcurrencyLimit 代理切面；
//   - [强制] 缺少本注解时，AdminGatewayService 上的 @Retryable 不会生效；
//   - [对照] 本模块演示 Spring 7 原生 @Retryable（幂等读自动重试），sp_svc_visitor 演示 @ConcurrencyLimit，sp_svc_twin 演示 Resilience4j @CircuitBreaker。
@EnableResilientMethods
public class AdminResilienceConfig {
}
