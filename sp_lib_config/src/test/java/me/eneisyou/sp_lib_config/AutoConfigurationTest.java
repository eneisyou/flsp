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
 * 【文件定位】Spring Boot 自动配置条件装配专项测试（sp_lib_config/.../AutoConfigurationTest.java）
 * <p>
 * - 所属层级：测试金字塔第二层 —— 轻量级容器上下文测试（不启动 Tomcat，毫秒级运行）。
 * - 【作用与原理】
 *   专门验证 {@link AuditAopAutoConfiguration} 和 {@link WebCommonAutoConfiguration} 上的条件注解
 *   （{@code @ConditionalOnProperty}、{@code @ConditionalOnWebApplication}）是否按预期生效。
 * - 【对比学习】为什么这里不用 {@code @SpringBootTest}？
 *   因为 {@code sp_lib_config} 是公共类库模块，本身并没有 {@code @SpringBootApplication} 启动主类；
 *   Spring Boot 官方专门提供了轻量的 {@link ApplicationContextRunner}（模拟非 Web 容器）和
 *   {@link WebApplicationContextRunner}（模拟 Servlet Web 容器），几十毫秒就能模拟各种配置开关与自定义覆盖场景。
 */
class AutoConfigurationTest {

    // =========================================================================
    // 【分区】轻量级 Spring 容器测试运行器初始化
    // =========================================================================

    // 【作用与原理】模拟普通非 Web Spring 容器，只加载 AuditAopAutoConfiguration 来测试审计开关
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AuditAopAutoConfiguration.class));

    // 【作用与原理】模拟 Servlet Web 容器（内置 MockServletContext），专门测试 WebCommonAutoConfiguration 的条件装配
    private final WebApplicationContextRunner webContextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(WebCommonAutoConfiguration.class));

    // =========================================================================
    // 【分区】条件装配开关测试用例
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记这是一个独立执行的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中展示通俗中文标题，说明本用例同时测默认开启与显式关闭两种情况。
    @DisplayName("默认应自动装配 AuditAspect，且可通过 me.eneisyou.sp-lib-config.audit.enabled=false 关闭")
    void shouldConditionallyRegisterAuditAspect() {
        // 场景 1：不配置任何属性，验证 @ConditionalOnProperty(matchIfMissing = true) 默认自动注册 1 个 AuditAspect Bean
        contextRunner.run(ctx -> assertThat(ctx).hasSingleBean(AuditAspect.class));

        // 场景 2：显式把开关设为 false，验证容器里不会再注册 AuditAspect Bean
        contextRunner
                .withPropertyValues("me.eneisyou.sp-lib-config.audit.enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(AuditAspect.class));
    }

    // 【注解】@Test（来自 JUnit 5）：标记这是一个独立测试用例，验证在 Servlet Web 环境下会自动注册全局异常处理器。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试树和报告中清晰描述本用例的验证目标。
    @DisplayName("Servlet Web 环境应自动装配 GlobalExceptionHandler")
    void shouldRegisterGlobalExceptionHandlerInWebApp() {
        // WebApplicationContextRunner 提供模拟 Servlet 环境，满足 @ConditionalOnWebApplication(SERVLET) 后自动创建唯一 GlobalExceptionHandler
        webContextRunner.run(ctx -> assertThat(ctx).hasSingleBean(GlobalExceptionHandler.class));
    }
}
