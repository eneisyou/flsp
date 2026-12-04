package me.eneisyou.sp_svc_admin_vendor.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * 【文件定位】Spring Framework 7 原生重试与容错总开关配置类（sp_svc_admin_vendor/.../config/AdminResilienceConfig.java）
 * <p>
 * - 所属层级：后端配置层（config/）。
 * - 【作用与原理】
 *   在不引入任何第三方容错库的前提下，激活 Spring Framework 7 内置的方法级容错代理，
 *   让 {@link me.eneisyou.sp_svc_admin_vendor.service.AdminGatewayService} 里标注了 {@code @Retryable} 的下游只读查询
 *   在遇到短暂网络抖动或冷启动超时时能够自动按指数退避重试。
 * - 【调用链路】
 *   容器启动加载本类 -> 激活 Spring 7 方法重试拦截器 -> 为 {@code AdminGatewayService} 生成代理对象 ->
 *   当下游只读 GET 抛异常时自动拦截并按延迟策略重试。
 * - 【对比学习】
 *   全仓三个微服务模块分别演示了不同的容错手段：
 *   <ul>
 *     <li>管理后台（本模块与 {@code sp_svc_admin_vanilla}）：Spring 7 原生 {@code @Retryable}，处理幂等只读请求的瞬时网络抖动；</li>
 *     <li>{@code sp_svc_visitor}：Spring 7 原生 {@code @ConcurrencyLimit}，在虚拟线程高并发写入场景下限制并发数；</li>
 *     <li>{@code sp_svc_twin_r4j}：Resilience4j 2.4.0 {@code @CircuitBreaker}，在调用外部大模型接口时提供有状态断路器与降级。</li>
 *   </ul>
 * - 【避坑提醒】
 *   如果忘记在配置类上添加 {@code @EnableResilientMethods}，Spring 容器就不会给业务 Bean 套上重试代理，
 *   {@code AdminGatewayService} 方法上的 {@code @Retryable} 注解在运行期将完全不生效！
 */
// 【注解】@Configuration（来自 Spring Framework）：声明本类为独立基础设施配置类，保持与启动类 AdminVendorApplication 职责分离。
@Configuration
// 【注解】@EnableResilientMethods（来自 Spring Framework 7 Resilience）：开启 Spring 7 原生方法容错支持，
//   让容器自动扫描并拦截所有标注了 @Retryable 或 @ConcurrencyLimit 的 Bean 方法。
// 【规则级别】[框架强制] Spring Framework 7 默认不启用声明式重试拦截器，必须显式加上本注解才会生效。
@EnableResilientMethods
public class AdminResilienceConfig {
}
