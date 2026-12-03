package me.eneisyou.sp_svc_twin_vt.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * 【L1 文件定位】Spring Framework 7 原生韧性总开关与混合切面顺序编排配置类
 * <p>
 * - 职责：
 *   1) 通过 {@link EnableResilientMethods} 零外部依赖开启 Spring Framework 7 内置的 {@code @Retryable}
 *      与 {@code @ConcurrencyLimit} 方法拦截能力；
 *   2) 精准协调 Spring 7 原生 {@code @Retryable} 与 Resilience4j {@code @CircuitBreaker} 同挂一个方法时的代理嵌套顺序。
 * - 【极关键生产级源码解析 · 为什么必须调整 {@code beforeExistingAdvisors = false}？】
 *   Spring 的 AspectJ 自动代理创建器（负责给方法包上 Resilience4j {@code @CircuitBreaker} 断路器保护逻辑）优先级最高，会先为
 *   {@code TwinKnowledgeService} 生成包含断路器切面的代理；随后 Spring 7 的 {@code RetryAnnotationBeanPostProcessor}
 *   介入时，默认把 {@code beforeExistingAdvisors} 设为了 {@code true}，会把重试切面插在断路器最外层。
 *   如果断路器位于内层且配置了 {@code fallbackMethod}，下游第一次抛异常就会被内层断路器直接接住并返回降级对象，
 *   导致外层的 {@code @Retryable} 根本看不到异常、一次都不会重试！
 *   通过下方静态 {@link BeanFactoryPostProcessor} 在处理器实例化前把 {@code beforeExistingAdvisors} 显式设为 {@code false}，
 *   最终形成的调用链变为：<b>外层 Resilience4j {@code @CircuitBreaker} -> 内层 Spring 7 {@code @Retryable} -> 目标方法</b>：
 *   * 断路器闭合时，内层 {@code @Retryable} 先帮我们消化短暂网络抖动（最多 1 次首次 + 2 次指数退避重试）；
 *   * 只有全部 3 次尝试都失败时，异常才抛给外层 {@code @CircuitBreaker} 累计故障率并触发 {@code fallbackResumeBundle}；
 *   * 一旦断路器跳闸进入 {@code OPEN} 状态，外层断路器立刻秒级熔断降级，绝不放流量进入内层做无意义重试！
 * - 上下游引用：
 *   * 激活对象：{@link me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService#loadResumeBundle()} 上的 {@code @Retryable}
 *     以及 {@link me.eneisyou.sp_svc_twin_vt.service.TwinChatService#chat} 上的 {@code @ConcurrencyLimit(16)}。
 */
// 【注解】@Configuration：声明本类为 Spring 韧性基础设施配置类，负责集中管控容器级方法拦截开关与切面顺序，避免污染主启动类。
@Configuration
// 【注解】@EnableResilientMethods：Spring Framework 7 / Spring Boot 4 原生零外部依赖韧性总开关，向容器注册 RetryAnnotationBeanPostProcessor 与 ConcurrencyLimitBeanPostProcessor 两个核心拦截处理器；若缺少本注解，方法上的 @Retryable 与 @ConcurrencyLimit 会被静默忽略。
@EnableResilientMethods
public class TwinResilienceConfig {

    private static final String RETRY_PROCESSOR_BEAN_NAME =
            "org.springframework.resilience.annotation.internalRetryAnnotationProcessor";

    /**
     * 【作用】在 Spring 容器实例化 BeanPostProcessor 之前，将 Spring 7 内置重试处理器的 {@code beforeExistingAdvisors}
     * 调整为 {@code false}，让 {@code @Retryable} 精准嵌套在 Resilience4j {@code @CircuitBreaker} 内侧协同工作。
     * 【注意】返回 {@link BeanFactoryPostProcessor} 的 {@code @Bean} 方法必须声明为 {@code static}，
     * 防止提前实例化外层配置类导致其他后置处理器跳过本配置类。
     */
    // 【注解】@Bean：注册静态 BeanFactoryPostProcessor 到容器生命周期最早期阶段，在所有业务 Bean 代理生成前完成重试拦截器的内外层顺序编排。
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
