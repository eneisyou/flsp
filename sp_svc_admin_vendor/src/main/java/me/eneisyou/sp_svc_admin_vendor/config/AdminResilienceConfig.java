package me.eneisyou.sp_svc_admin_vendor.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * 【L1 文件定位】Spring Framework 7 原生韧性配置类（激活声明式 {@code @Retryable}）
 * <p>
 * - 职责：在零第三方容错依赖的前提下，启用 Spring 7 内置的声明式方法韧性代理，
 *   让 {@link me.eneisyou.sp_svc_admin_vendor.service.AdminGatewayService} 在通过 {@code @HttpExchange}
 *   拉取下游只读数据时能够自动指数退避重试，平滑抵御短时网络抖动或下游冷启动。
 * - 全仓容错方案对照：
 *   * 管理后台（本模块与 vanilla 模块）：Spring 7 原生 {@code @Retryable}（幂等读瞬时抖动重试）；
 *   * {@code sp_svc_visitor}：Spring 7 原生 {@code @ConcurrencyLimit}（虚拟线程高并发写入闸门）；
 *   * {@code sp_svc_twin}：Resilience4j 2.4.0 {@code @CircuitBreaker}（有状态断路器熔断降级）。
 */
// 【注解】@Configuration：声明本类为 Spring 基础设施配置类，保持与 AdminVendorApplication 启动类的职责解耦。
@Configuration
// 【注解】@EnableResilientMethods：Spring Framework 7 原生韧性总开关，向容器注册拦截器以解析 @Retryable 与 @ConcurrencyLimit 注解；
// 若省略此注解，AdminGatewayService 上的 @Retryable 将仅停留在源码层面而不会在运行时触发重试。
@EnableResilientMethods
public class AdminResilienceConfig {
}
