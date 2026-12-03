package me.eneisyou.sp_lib_config;

import me.eneisyou.sp_lib_config.aspect.AuditAspect;
import me.eneisyou.sp_lib_config.autoconfigure.AuditAopAutoConfiguration;
import me.eneisyou.sp_lib_config.autoconfigure.WebCommonAutoConfiguration;
import me.eneisyou.sp_lib_config.web.GlobalExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 【L1 文件定位】Spring Boot Starter 自动配置专项测试（ApplicationContextRunner 实战）
 * <p>
 * - 职责：验证 {@link AuditAopAutoConfiguration} 与 {@link WebCommonAutoConfiguration} 的条件装配开关
 *   （{@code @ConditionalOnProperty} / {@code @ConditionalOnWebApplication}）是否精准生效。
 * - 为什么不用 {@code @SpringBootTest}？
 *   【原理】类库模块没有 {@code @SpringBootApplication} 主类；Spring Boot 官方专门提供极轻量的
 *   {@link ApplicationContextRunner} 与 {@link WebApplicationContextRunner}，无需起 Tomcat，
 *   几十毫秒即可模拟任意配置属性、类路径缺失或自定义 Bean 覆盖场景！
 *   【性质】[Spring Boot Starter 测试最佳实践]
 */
class AutoConfigurationTest {

    // =========================================================================
    // 【L2 轻量级上下文运行器初始化（无需启动 Tomcat 或完整 Boot 应用）】
    // =========================================================================

    // 【作用】模拟普通非 Web Spring 容器，仅挂载待测试的 AuditAopAutoConfiguration
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AuditAopAutoConfiguration.class));

    // 【作用】模拟 Servlet Web 容器，验证 @ConditionalOnWebApplication(SERVLET) 条件下的装配行为
    private final WebApplicationContextRunner webContextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(WebCommonAutoConfiguration.class));

    // =========================================================================
    // 【L2 条件装配测试用例】
    // =========================================================================

    // 【注解】@Test：JUnit 5 测试方法标记注解，由 JUnit Platform 独立调度执行。
    // 【性质】[JUnit 5 强制]
    @Test
    // 【注解】@DisplayName：JUnit 5 中文语义测试标题注解，明确表达默认开启与配置关闭两种断言场景。
    // 【性质】[测试规范]
    @DisplayName("默认应自动装配 AuditAspect，且可通过 me.eneisyou.sp-lib-config.audit.enabled=false 关闭")
    void shouldConditionallyRegisterAuditAspect() {
        // 场景 1：不配置任何属性 -> 验证 @ConditionalOnProperty 的 matchIfMissing = true 默认生效
        contextRunner.run(ctx -> assertThat(ctx).hasSingleBean(AuditAspect.class));

        // 场景 2：显式关闭开关 -> 验证容器内不再注册 AuditAspect Bean
        contextRunner
                .withPropertyValues("me.eneisyou.sp-lib-config.audit.enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(AuditAspect.class));
    }

    // 【注解】@Test：告诉 JUnit 5 测试引擎运行下面这条测试方法，用来验证在模拟的 Servlet Web 容器环境里公共自动配置是否按预期生效。
    @Test
    // 【注解】@DisplayName：为测试报告提供易读的中文说明，明确指出这条用例是在检查 WebCommonAutoConfiguration 是否在 Servlet 环境下自动注册了全局异常处理器。
    @DisplayName("Servlet Web 环境应自动装配 GlobalExceptionHandler")
    void shouldRegisterGlobalExceptionHandlerInWebApp() {
        // 【验证】WebApplicationContextRunner 会提供 MockServletContext，满足 SERVLET 条件从而装配全局异常处理器
        webContextRunner.run(ctx -> assertThat(ctx).hasSingleBean(GlobalExceptionHandler.class));
    }
}
