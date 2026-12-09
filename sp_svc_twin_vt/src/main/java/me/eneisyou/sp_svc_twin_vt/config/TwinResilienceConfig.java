package me.eneisyou.sp_svc_twin_vt.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * 【文件定位】Spring Framework 7 原生容错总开关与混合切面顺序配置类（sp_svc_twin_vt/.../config/TwinResilienceConfig.java）
 * <p>
 * - 所属层级：后端基础设施配置层（config/）。
 * - 【作用与原理】
 *   负责两件关键工作：
 *   1. 通过 {@link EnableResilientMethods} 开启 Spring Framework 7 零外部依赖的内置方法容错能力，
 *      自动向容器注册 {@code RetryAnnotationBeanPostProcessor} 与 {@code ConcurrencyLimitBeanPostProcessor}，
 *      让业务类上的 {@code @Retryable} 和 {@code @ConcurrencyLimit} 真正生效；
 *   2. 通过静态 {@link BeanFactoryPostProcessor} 调整 {@code RetryAnnotationBeanPostProcessor} 的切面插入位置，
 *      让外层 Resilience4j {@code @CircuitBreaker} 正确包裹内层 Spring 7 {@code @Retryable}。
 * - 【避坑提醒】
 *   1. <b>为什么 Spring 7 原生路线还要混搭 Resilience4j {@code @CircuitBreaker}？</b>
 *      Spring Framework 7 核心库故意只内置了无状态重试（{@code @Retryable}）和并发数限制（{@code @ConcurrencyLimit}），
 *      并没有内置分布式断路器三态状态机（CLOSED / OPEN / HALF_OPEN）；因此 Spring 官方生产最佳实践就是用 Spring 7 原生注解处理重试与并发限制，
 *      再精准引入 Resilience4j 的 {@code @CircuitBreaker} 补齐熔断能力，避免下游雪崩。
 *   2. <b>为什么必须把 {@code RetryAnnotationBeanPostProcessor} 的 {@code beforeExistingAdvisors} 改成 {@code false}？</b>
 *      Spring 容器在为 {@code TwinKnowledgeService} 生成动态代理时，AspectJ 自动代理创建器会先套上 Resilience4j 的 {@code @CircuitBreaker} 切面；
 *      随后 {@code RetryAnnotationBeanPostProcessor} 介入时，它的默认值是 {@code beforeExistingAdvisors = true}，
 *      会把 {@code @Retryable} 插到最外层（形成“外层重试 → 内层断路器”的错误顺序）。
 *      一旦内层断路器配置了 {@code fallbackMethod}，下游第 1 次失败就会被内层断路器直接接住并返回兜底数据，
 *      外层 {@code @Retryable} 根本看不到异常、一次都不会重试！
 *      把该属性改为 {@code false} 后，真实执行链变为：<b>外层 Resilience4j {@code @CircuitBreaker} → 内层 Spring 7 {@code @Retryable} → 目标方法</b>：
 *      断路器闭合时由内层先重试恢复短暂抖动；全部 3 次尝试都失败后异常才抛给外层断路器计入失败率并走降级；
 *      断路器跳闸进入 {@code OPEN} 状态后，外层立刻快速失败走降级，绝不放请求进入内层白白重试。
 * - 【对比学习】
 *   在传统路线 {@code sp_svc_twin_r4j} 中，断路器和重试全部由 Resilience4j 提供，直接在 {@code application.yaml} 里配置
 *   {@code circuit-breaker-aspect-order: 1} 和 {@code retry-aspect-order: 2} 即可调整内外层顺序；
 *   而在本模块混合使用 Resilience4j 与 Spring 7 原生 {@code @Retryable} 时，必须在这里通过 {@link BeanFactoryPostProcessor} 调整 Spring 7 重试处理器的属性。
 * - 【依赖来源】
 *   名称为 {@code org.springframework.resilience.annotation.internalRetryAnnotationProcessor} 的 Bean 定义由类上的
 *   {@link EnableResilientMethods} 自动导入注册到容器中。
 * - 【调用链路】
 *   容器启动最早期执行 {@link #retryAdvisorInnerOrderPostProcessor()} 修改重试处理器定义 →
 *   激活 {@code TwinKnowledgeService#loadResumeBundle()} 上的内层 {@code @Retryable} 与外层 {@code @CircuitBreaker} 协同代理，
 *   以及 {@code TwinChatService#chat} 上的 {@code @ConcurrencyLimit(16)} 并发闸门。
 */
// =============================================================================
// 【避坑提醒】混合容错切面顺序对比（为何必须设置 beforeExistingAdvisors = false）
// @startuml
// skinparam shadowing false
// package "错误默认顺序 (beforeExistingAdvisors = true)" #FDEDEC {
//   [调用方] --> [外层 Spring 7 @Retryable]
//   [外层 Spring 7 @Retryable] --> [内层 R4j @CircuitBreaker\n(含 fallbackMethod)]
//   [内层 R4j @CircuitBreaker\n(含 fallbackMethod)] --> [下游 Resume API]
//   note bottom of [内层 R4j @CircuitBreaker\n(含 fallbackMethod)]
//     第 1 次失败即被 fallback 兜底返回，
//     外层 @Retryable 看不到异常，1 次都不会重试！
//   end note
// }
// package "本类修正后的正确顺序 (beforeExistingAdvisors = false)" #E8F8F5 {
//   [调用方 ] --> [外层 R4j @CircuitBreaker\n(CLOSED / OPEN / HALF_OPEN)]
//   [外层 R4j @CircuitBreaker\n(CLOSED / OPEN / HALF_OPEN)] --> [内层 Spring 7 @Retryable\n(指数退避最多 3 次)]
//   [内层 Spring 7 @Retryable\n(指数退避最多 3 次)] --> [下游 Resume API ]
//   note bottom of [外层 R4j @CircuitBreaker\n(CLOSED / OPEN / HALF_OPEN)]
//     CLOSED 时内层先重试吸收抖动；3 次全败才计入熔断并降级；
//     OPEN 时外层直接快速失败，不放请求进入内层空转！
//   end note
// }
// @enduml
// =============================================================================
// 【注解】@Configuration（来自 Spring Framework）：声明本类为容错基础设施配置类，集中管理容器级方法拦截开关与切面顺序。
@Configuration
// 【注解】@EnableResilientMethods（来自 Spring Framework 7）：开启 Spring 7 内置容错能力的总开关，
//   向容器注册 `RetryAnnotationBeanPostProcessor` 与 `ConcurrencyLimitBeanPostProcessor`；
//   【规则级别】[框架强制] 如果缺少这个注解，代码里写的 `@Retryable` 与 `@ConcurrencyLimit` 会被静默忽略，完全不会生效。
@EnableResilientMethods
public class TwinResilienceConfig {

    // =========================================================================
    // 【分区】Spring 7 内置重试后置处理器 Bean 名称与切面顺序调整器
    // =========================================================================

    // Spring Framework 7 `@EnableResilientMethods` 自动注册的 `RetryAnnotationBeanPostProcessor` 固定 Bean 名称
    private static final String RETRY_PROCESSOR_BEAN_NAME =
            "org.springframework.resilience.annotation.internalRetryAnnotationProcessor";

    /**
     * 【作用与原理】在 Spring 容器实例化所有 {@code BeanPostProcessor} 之前，修改内置 {@code RetryAnnotationBeanPostProcessor} 的 Bean 定义，
     * 把 {@code beforeExistingAdvisors} 设为 {@code false}，从而保证 Spring 7 {@code @Retryable} 始终嵌套在 Resilience4j {@code @CircuitBreaker} 内侧。
     * 【规则级别】[框架强制] 返回 {@link BeanFactoryPostProcessor} 的 {@code @Bean} 方法必须写成 {@code static}，
     * 否则 Spring 为了调用这个实例方法会提前实例化外层 {@code TwinResilienceConfig}，导致其他后置处理器错过对配置类的正常处理。
     */
    // 【注解】@Bean（来自 Spring Framework）：向容器生命周期最早阶段注册静态 `BeanFactoryPostProcessor`，在任何业务 Bean 生成代理前完成顺序调整。
    @Bean
    static BeanFactoryPostProcessor retryAdvisorInnerOrderPostProcessor() {
        return beanFactory -> {
            if (beanFactory.containsBeanDefinition(RETRY_PROCESSOR_BEAN_NAME)) {
                beanFactory.getBeanDefinition(RETRY_PROCESSOR_BEAN_NAME)
                        .getPropertyValues()
                        .add("beforeExistingAdvisors", false);
            }
        };
    }
}
