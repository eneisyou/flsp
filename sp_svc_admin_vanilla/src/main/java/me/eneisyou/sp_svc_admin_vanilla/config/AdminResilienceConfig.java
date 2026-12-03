package me.eneisyou.sp_svc_admin_vanilla.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * 【L1 文件定位】Spring Framework 7 原生韧性配置类（激活声明式 {@code @Retryable}）
 * <p>
 * - 职责：在零第三方容错依赖的前提下启用 Spring 7 内置重试代理，使 {@code AdminGatewayService} 的只读聚合调用
 *   在遭遇瞬时网络抖动或下游冷启动时能够自动指数退避重试。
 * - 上下游联动：与 {@link me.eneisyou.sp_svc_admin_vanilla.service.AdminGatewayService} 上的 {@code @Retryable} 注解配对生效。
 */
// 【注解】@Configuration：声明本类为 Spring 韧性基础设施配置类，与主启动类解耦。
@Configuration
// 【注解】@EnableResilientMethods：Spring Framework 7 原生零外部依赖韧性总开关，注册拦截器使 @Retryable 在运行时生效。
@EnableResilientMethods
public class AdminResilienceConfig {
}
