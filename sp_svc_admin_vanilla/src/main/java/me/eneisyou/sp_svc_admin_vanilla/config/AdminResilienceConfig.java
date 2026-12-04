package me.eneisyou.sp_svc_admin_vanilla.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * 【文件定位】Spring Framework 7 原生重试能力开启配置类（sp_svc_admin_vanilla/.../config/AdminResilienceConfig.java）
 * <p>
 * - 所属层级：后端配置层（config/）。
 * - 【作用与原理】
 *   在不引入 Resilience4j 或旧版 Spring Retry 等外部依赖的前提下，打开 Spring Framework 7 内置的声明式重试拦截机制，
 *   让 {@link me.eneisyou.sp_svc_admin_vanilla.service.AdminGatewayService} 上标注了 {@code @Retryable} 的只读方法
 *   在遇到下游微服务瞬时网络抖动或冷启动超时时能够按指数退避策略自动重试。
 * - 【调用链路】
 *   <ul>
 *     <li>拦截目标：{@link me.eneisyou.sp_svc_admin_vanilla.service.AdminGatewayService} 中的 4 个 {@code @Retryable} 只读方法；</li>
 *     <li>自动化验证：{@code AdminVanillaSecurityTest#shouldRetryTransientReadFailureViaSpring7Retryable} 模拟首次调用抛异常、第二次成功，验证代理确已生效。</li>
 *   </ul>
 * - 【对比学习】
 *   管理后台属于低频内部系统，只需要轻量级只读重试（方案 A，直接用 Spring 7 原生 {@code @EnableResilientMethods}），
 *   与面向外部高并发的 {@code sp_svc_twin_r4j}（引入 Resilience4j 完整熔断器 + 限流器方案 B）形成清晰的复杂度取舍对比。
 * - 【规则级别】[框架强制] 在 Spring Framework 7 中，如果只给业务方法贴 {@code @Retryable} 却不在配置类上开启 {@code @EnableResilientMethods}，重试拦截器不会注册，注解会被静默忽略。
 */
// 【注解】@Configuration（来自 Spring Framework）：声明本类为独立配置类，把重试总开关与主启动类解耦，方便测试按需加载。
@Configuration
// 【注解】@EnableResilientMethods（来自 Spring Framework 7）：开启 Spring 原生容错方法代理，扫描容器内带 @Retryable / @ConcurrencyLimit 的 Bean 并为其生成拦截代理。
@EnableResilientMethods
public class AdminResilienceConfig {
}
