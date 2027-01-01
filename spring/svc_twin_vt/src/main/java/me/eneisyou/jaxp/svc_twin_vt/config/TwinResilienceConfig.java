package me.eneisyou.jaxp.svc_twin_vt.config;

// 导入 Spring 容器后置处理器接口，用于在所有普通 Bean 与代理创建之前修改 BeanDefinition 属性
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
// 导入 @Bean 注解，用于把静态方法返回的 BeanFactoryPostProcessor 注册进 Spring 容器
import org.springframework.context.annotation.Bean;
// 导入 @Configuration 注解，声明本类为 Spring 配置类
import org.springframework.context.annotation.Configuration;
// 导入 Spring Framework 7 内置方法容错总开关注解，激活 @Retryable 与 @ConcurrencyLimit
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * 【文件定位】Spring Framework 7 原生容错开关与混合切面顺序配置类（spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/config/TwinResilienceConfig.java）
 *
 * - 所属层级：后端 AI 数字分身域（虚拟线程路线）-&gt; 容错基础设施配置层（{@code config/}）。
 * - 【作用与原理】
 *   本配置类只做两件直接决定容错行为是否正确的核心工作：
 *   1. 通过 {@link EnableResilientMethods} 开启 Spring Framework 7 内置的方法级容错机制，
 *      向容器注册 {@code RetryAnnotationBeanPostProcessor}（处理 {@code @Retryable}）与 {@code ConcurrencyLimitBeanPostProcessor}（处理 {@code @ConcurrencyLimit}）；
 *   2. 通过静态 {@link BeanFactoryPostProcessor} 将 {@code RetryAnnotationBeanPostProcessor} 的 {@code beforeExistingAdvisors} 属性改为 {@code false}，
 *      把 Spring 7 {@code @Retryable} 拦截器放到 Resilience4j {@code @CircuitBreaker} 拦截器内侧，避免断路器降级提前吞掉异常导致重试失效。
 * - 【避坑提醒】
 *   1. <b>为什么本模块在启用 Spring 7 原生容错的同时，仍然引入 Resilience4j 的 `@CircuitBreaker`？</b>
 *      Spring Framework 7 核心包只提供无状态重试（{@code @Retryable}）与并发上限控制（{@code @ConcurrencyLimit}），
 *      不提供带滑动窗口统计的三态断路器（{@code CLOSED} / {@code OPEN} / {@code HALF_OPEN}）；
 *      因此本模块采用 Spring 7 原生注解处理重试与并发上限，再单独用 Resilience4j {@code @CircuitBreaker} 补齐熔断能力。
 *   2. <b>为什么必须把 `beforeExistingAdvisors` 改为 `false`？</b>
 *      当 Spring 为 {@code TwinKnowledgeService} 生成动态代理时，AspectJ 自动代理创建器会先套上 Resilience4j {@code @CircuitBreaker} 切面；
 *      随后 {@code RetryAnnotationBeanPostProcessor} 介入时，其默认属性 {@code beforeExistingAdvisors = true} 会把 {@code @Retryable} 插到现有切面的最外层，
 *      形成“外层 {@code @Retryable} → 内层 {@code @CircuitBreaker(fallbackMethod = ...)}”的错误嵌套顺序。
 *      在这种错误顺序下，下游第 1 次报错就会被内层断路器的 {@code fallbackMethod} 捕获并正常返回降级快照，外层 {@code @Retryable} 收不到任何异常，一次都不会重试。
 *      将 {@code beforeExistingAdvisors} 改为 {@code false} 后，执行顺序纠正为“外层 Resilience4j {@code @CircuitBreaker} → 内层 Spring 7 {@code @Retryable} → 目标方法”：
 *      断路器闭合（{@code CLOSED}）时，先由内层完成最多 3 次尝试（首调 1 次 + 重试 2 次）以恢复短暂故障，全部失败后才抛给外层断路器统计失败率并降级；
 *      断路器跳闸（{@code OPEN}）后，外层直接拦截并走降级，绝不把请求放进内层做无效重试。
 * - 【对比学习】
 *   对照组 {@code svc_twin_r4j}（配置见 {@code spring/app_jpa/src/main/resources/application.yml}）的断路器与重试全部来自 Resilience4j，
 *   只需配置 {@code circuit-breaker-aspect-order: 1} 与 {@code retry-aspect-order: 2} 即可控制内外层顺序；
 *   本模块混用 Resilience4j（AspectJ 切面）与 Spring 7 原生 {@code @Retryable}（{@code BeanPostProcessor} 顾问），必须通过本类修改 {@code beforeExistingAdvisors}。
 * - 【多对多关联文件】
 *   * 激活的业务注解所在文件：
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java}（{@code @CircuitBreaker} + {@code @Retryable}）
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinChatService.java}（{@code @ConcurrencyLimit(16)}）
 *   * 断路器参数配置文件：
 *     - 生产总装：{@code spring/app_mybatis/src/main/resources/application.yml}（{@code resilience4j.circuitbreaker.instances.resumeService}）
 *     - 独立测试：{@code spring/svc_twin_vt/vmodel/d_put/resources/application.yml}
 *   * 行为验证测试：{@code spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtResilienceIntegrationTest.java}
 */
/*
【避坑提醒】混合容错切面顺序对比（为何必须将 beforeExistingAdvisors 改为 false）

@startuml
skinparam shadowing false
package "错误默认顺序 (beforeExistingAdvisors = true)" #FDEDEC {
  [调用方] --> [外层 Spring 7 @Retryable]
  [外层 Spring 7 @Retryable] --> [内层 R4j @CircuitBreaker\n(含 fallbackResumeBundle)]
  [内层 R4j @CircuitBreaker\n(含 fallbackResumeBundle)] --> [同进程 ResumeModuleApi.getBundle]
  note bottom of [内层 R4j @CircuitBreaker\n(含 fallbackResumeBundle)]
    第 1 次失败即被内层 fallback 捕获并正常返回降级数据，
    外层 @Retryable 看不到异常，1 次都不会重试。
  end note
}
package "本类修正后的正确顺序 (beforeExistingAdvisors = false)" #E8F8F5 {
  [调用方 ] --> [外层 R4j @CircuitBreaker\n(CLOSED / OPEN / HALF_OPEN)]
  [外层 R4j @CircuitBreaker\n(CLOSED / OPEN / HALF_OPEN)] --> [内层 Spring 7 @Retryable\n(首调 1 次 + 最多重试 2 次)]
  [内层 Spring 7 @Retryable\n(首调 1 次 + 最多重试 2 次)] --> [同进程 ResumeModuleApi.getBundle ]
  note bottom of [外层 R4j @CircuitBreaker\n(CLOSED / OPEN / HALF_OPEN)]
    CLOSED 状态：内层先重试恢复短暂故障，3 次全败才抛给外层计入失败率并降级；
    OPEN 状态：外层直接快速失败走降级，不放请求进入内层空转重试。
  end note
}
@enduml
*/
// 【注解】@Configuration（来自 Spring Framework）：
//   作用与效果：声明本类为 Spring 配置类，容器启动时扫描其中的 @Bean 方法并注册到 BeanFactory；默认 proxyBeanMethods = true 会为配置类生成 CGLIB 代理保证类内 @Bean 互调返回单例。
//   等效说明：与 XML 时代的 <beans> 配置等效；因本类仅包含静态 @Bean 工厂方法，实际也可写作 @Configuration(proxyBeanMethods = false) 进一步减少代理开销，此处使用标准 @Configuration 保持全项目风格一致。
@Configuration
// 【注解】@EnableResilientMethods（来自 Spring Framework 7）：
//   作用与效果：向容器导入并注册 RetryAnnotationBeanPostProcessor（Bean 名称见下方 RETRY_PROCESSOR_BEAN_NAME）与 ConcurrencyLimitBeanPostProcessor，
//   使业务类上标注的 @Retryable 和 @ConcurrencyLimit 真正被动态代理拦截执行。
//   等效说明：无替代快捷注解；若不贴本注解，只能手动逐个声明这两个 BeanPostProcessor 的 @Bean。
//   【规则级别】《框架强制》 若缺少本注解，TwinKnowledgeService 上的 @Retryable 与 TwinChatService 上的 @ConcurrencyLimit 会被静默忽略，不会触发任何重试或并发限制。
@EnableResilientMethods
public class TwinResilienceConfig {

    // =========================================================================
    // 【分区】Spring 7 内置重试处理器 Bean 名称常量与切面顺序调整器
    // =========================================================================

    // 作用：保存 Spring Framework 7 @EnableResilientMethods 注册到容器中的重试后置处理器固定 Bean 名称。
    // 来源：对应 Spring Framework 7 源码 org.springframework.resilience.annotation.ResilientMethodsConfiguration 中定义的常量值；
    // 被下方 retryAdvisorInnerOrderPostProcessor() 用来定位并修改该 BeanDefinition 的属性。
    private static final String RETRY_PROCESSOR_BEAN_NAME =
            "org.springframework.resilience.annotation.internalRetryAnnotationProcessor";

    /**
     * 【作用与原理】在 Spring 容器实例化业务 Bean 与创建动态代理之前，修改内置 {@code RetryAnnotationBeanPostProcessor} 的 {@code BeanDefinition}，
     * 将 {@code beforeExistingAdvisors} 属性设置为 {@code false}，确保 Spring 7 {@code @Retryable} 顾问追加在已有的 Resilience4j {@code @CircuitBreaker} 切面之后（即内层）。
     *
     * 【规则级别】《框架强制》 返回 {@link BeanFactoryPostProcessor} 的 {@code @Bean} 方法必须声明为 {@code static}：
     *   因为 {@code BeanFactoryPostProcessor} 需要在容器启动极早期执行，如果声明为非静态实例方法，
     *   Spring 必须提前实例化外层 {@code TwinResilienceConfig}，导致其他 {@code BeanPostProcessor} 错过对配置类本身的正常增强处理。
     *
     * @return 返回给 Spring 容器在 BeanFactory 后置处理阶段自动回调的 {@link BeanFactoryPostProcessor} 函数式实例（参数 {@code beanFactory} 由 Spring 容器在刷新上下文时传入）
     */
    // 【注解】@Bean（来自 Spring Framework）：
    //   作用与效果：将本静态方法返回的 BeanFactoryPostProcessor 注册为 Spring 容器基础设施 Bean，由容器在 AbstractApplicationContext#invokeBeanFactoryPostProcessors 阶段自动调用。
    //   等效说明：也可让一个 @Component 类直接实现 BeanFactoryPostProcessor 接口，效果完全等效；使用静态 @Bean 方法可以把总开关（@EnableResilientMethods）与配套的顺序修正逻辑集中写在同一个配置类中，便于查阅维护。
    @Bean
    static BeanFactoryPostProcessor retryAdvisorInnerOrderPostProcessor() {
        // 返回函数式接口实现；形参 beanFactory（类型 ConfigurableListableBeanFactory）由 Spring 容器在创建普通 Bean 前自动传入
        return beanFactory -> {
            // 安全防御：先确认容器中确实存在 @EnableResilientMethods 注册的重试处理器 BeanDefinition，避免极端裁剪测试上下文抛出 NoSuchBeanDefinitionException
            if (beanFactory.containsBeanDefinition(RETRY_PROCESSOR_BEAN_NAME)) {
                // 取出该处理器的可修改元数据定义，向其属性表写入 beforeExistingAdvisors = false；
                // 随后容器实例化 RetryAnnotationBeanPostProcessor 时，Spring 会自动调用其 setBeforeExistingAdvisors(false) 方法
                beanFactory.getBeanDefinition(RETRY_PROCESSOR_BEAN_NAME)
                        .getPropertyValues()
                        .add("beforeExistingAdvisors", false);
            }
        };
    }
}
