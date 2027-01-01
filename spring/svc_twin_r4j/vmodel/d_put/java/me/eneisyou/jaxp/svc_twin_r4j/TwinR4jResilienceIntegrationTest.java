package me.eneisyou.jaxp.svc_twin_r4j;

// 导入 Resilience4j 断路器实例与注册中心，用于在用例前复位断路器并直接断言其状态跃迁为 OPEN
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
// 导入跨模块纯 Java 契约接口与不可变 DTO（定义于 lib_common）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi;
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.TwinChatResponseDto;
// 导入本模块待验的入参 DTO 与受 Resilience4j 代理保护的服务类
import me.eneisyou.jaxp.svc_twin_r4j.dto.TwinChatRequest;
import me.eneisyou.jaxp.svc_twin_r4j.service.TwinChatService;
import me.eneisyou.jaxp.svc_twin_r4j.service.TwinKnowledgeService;
import me.eneisyou.jaxp.svc_twin_r4j.service.TwinKnowledgeService.KnowledgeSnapshot;
// 导入 JUnit 5 注解
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
// 导入 Spring Boot 容器测试、依赖注入与 Boot 4 官方 MockitoBean 注解
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

// 导入集合工具
import java.util.List;

// 静态导入 AssertJ 断言与 Mockito 打桩/次数校验方法
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 【文件定位】Resilience4j 真实 AOP 动态代理容器测试（spring/svc_twin_r4j/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jResilienceIntegrationTest.java）
 *
 * - 所属层级：后端 PUT 阶段零 Docker 容器级测试层（拉起完整 Spring Boot 4.2 应用上下文，读取 {@code vmodel/d_put/resources/application.yml} 并按用例需要覆写关键阈值）。
 * - 【作用与原理】
 *   Resilience4j 的 {@code @CircuitBreaker}、{@code @Retry}、{@code @RateLimiter} 与 {@code @Bulkhead} 均依赖 Spring 容器在启动时生成的 AOP 动态代理才能拦截生效；
 *   纯单元测试直接 {@code new} 对象会绕过代理。因此本测试类启动完整容器（经 {@code TwinR4jTestApplication}），用 {@code @MockitoBean} 替换跨模块契约 {@link ResumeModuleApi}，实证验证 3 个容错场景：
 *   1. [#shouldRecoverFromTransientFailureViaResilience4jRetry()]：下游第 1 次失败、第 2 次成功时，证明内层 {@code @Retry(order = 2)} 在外层 {@code @CircuitBreaker(order = 1)} 内部先行重试恢复，不触发降级；
 *   2. [#shouldTriggerCircuitBreakerFallbackAndOpenStateWhenResumeServiceDown()]：下游持续异常时，前 3 次调用各重试 3 次（底层共 9 次）后全部走降级并使断路器跳闸为 {@code OPEN}，第 4 次调用由外层直接拦截快速降级，底层调用数停在 9；
 *   3. [#shouldTriggerRateLimiterFallbackWhenChatBurstExceedsLimit()]：通过 {@code @SpringBootTest(properties = ...)} 将限流周期配额收紧为 2 次、等待 0ms，验证第 3 次突发请求立刻进入 {@code rateLimitedChatFallback}。
 * - 【多对多关联文件】
 *   * 测试引导类与基础配置：{@code TwinR4jTestApplication.java}、{@code spring/svc_twin_r4j/vmodel/d_put/resources/application.yml}
 *   * 被验业务代理类：{@code service/TwinKnowledgeService.java}、{@code service/TwinChatService.java}
 *   * 对照组同类容器测试：{@code spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtResilienceIntegrationTest.java}
 */
// 【注解】@SpringBootTest(properties = ...)（来自 Spring Boot Test）：
//   作用与效果：拉起完整 Spring Boot 4 容器以激活真实 Resilience4j AOP 代理，同时用高优先级内联属性微调测试节奏：
//   - wait-duration=10ms：把重试等待从 150ms 缩至 10ms，确保熔断用例执行 9 次尝试依然在毫秒级完成；
//   - limit-for-period=2 / limit-refresh-period=30s / timeout-duration=0ms：将对话入口限流收紧为 30 秒内仅允许 2 次且超限立即拒绝不等待，保证第 3 次请求 100% 稳定触发限流降级。
@SpringBootTest(properties = {
        "resilience4j.retry.instances.resumeService.wait-duration=10ms",
        "resilience4j.ratelimiter.instances.twinChat.limit-for-period=2",
        "resilience4j.ratelimiter.instances.twinChat.limit-refresh-period=30s",
        "resilience4j.ratelimiter.instances.twinChat.timeout-duration=0ms"
})
class TwinR4jResilienceIntegrationTest {

    // =========================================================================
    // 【分区】Mockito 跨模块替身、Spring 容器真实代理 Bean 与用例前置复位
    // =========================================================================

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Boot 4）：向容器注册 ResumeModuleApi 替身 Bean，精准模拟单次抖动与持续故障（取代已废弃的 @MockBean）。
    @MockitoBean
    private ResumeModuleApi resumeModuleApi;

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Boot 4）：注册 VisitorModuleApi 替身 Bean，满足独立模块容器依赖注入。
    @MockitoBean
    private VisitorModuleApi visitorModuleApi;

    // 【注解】@Autowired（来自 Spring Framework）：注入套有外层 @CircuitBreaker(order=1) + 内层 @Retry(order=2) 真实动态代理的 TwinKnowledgeService Bean。
    @Autowired
    private TwinKnowledgeService knowledgeService;

    // 【注解】@Autowired（来自 Spring Framework）：注入套有外层 @RateLimiter(order=3) + 内层 @Bulkhead(order=4) 真实动态代理的 TwinChatService Bean。
    @Autowired
    private TwinChatService twinChatService;

    // 【注解】@Autowired（来自 Spring Framework）：注入由 resilience4j-spring-boot4 自动配置的断路器注册中心，用于用例前复位状态及断言是否跳闸为 OPEN。
    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    // 【注解】@BeforeEach（来自 JUnit 5）：每个测试用例执行前把断路器复位为 CLOSED 并清空本地降级缓存，防止前序用例的熔断状态污染后续用例。
    @BeforeEach
    void resetResilienceState() {
        // 将 "resumeService" 断路器恢复至初始 CLOSED 状态并清零滑动窗口计数
        circuitBreakerRegistry.circuitBreaker("resumeService").reset();
        // 清空 TwinKnowledgeService 内存缓存快照，保证测试断言可复现
        knowledgeService.evictCache();
    }

    // =========================================================================
    // 【分区】内层重试自愈、外层断路器跳闸快速失败与入口限流降级用例
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证“外层断路器 + 内层重试”顺序生效，单次短暂失败被内层重试恢复且不触发降级。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收内层 Resilience4j @Retry 瞬态自愈能力。
    @DisplayName("下游首次瞬断后，内层 Resilience4j @Retry 应自动重试恢复实时数据且不触发断路器降级")
    void shouldRecoverFromTransientFailureViaResilience4jRetry() {
        // 打桩：第 1 次调用抛出短暂超时异常，第 2 次调用（内层第 1 次重试）成功返回实时简历
        when(resumeModuleApi.getBundle())
                .thenThrow(new RuntimeException("Transient timeout"))
                .thenReturn(sampleBundle());

        // 通过带 AOP 代理的容器 Bean 发起调用
        KnowledgeSnapshot snapshot = knowledgeService.loadResumeBundle();

        // 断言：最终返回未降级的实时简历数据
        assertThat(snapshot.degraded()).isFalse();
        assertThat(snapshot.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_LIVE_RESUME);
        assertThat(snapshot.bundle().profile().fullName()).isEqualTo("Eneisyou");
        // 断言：底层契约恰好调用 2 次（首调失败 + 内层重试 1 次成功）
        verify(resumeModuleApi, times(2)).getBundle();
        // 断言：内层自愈成功，外层断路器记录为成功并保持 CLOSED 状态
        assertThat(circuitBreakerRegistry.circuitBreaker("resumeService").getState())
                .isEqualTo(CircuitBreaker.State.CLOSED);
    }

    // 【注解】@Test（来自 JUnit 5）：验证下游持续不可用时，3 轮内层重试均失败后外层断路器跳闸为 OPEN 并阻断第 4 次请求穿透。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收断路器失败率统计、跳闸 OPEN 与快速失败降级。
    @DisplayName("下游持续宕机时，Resilience4j @CircuitBreaker 应触发降级并跳闸进入 OPEN 实现快速失败")
    void shouldTriggerCircuitBreakerFallbackAndOpenStateWhenResumeServiceDown() {
        // 打桩：下游简历模块持续抛出异常
        when(resumeModuleApi.getBundle()).thenThrow(new RuntimeException("Database unavailable"));

        // 连续发起 3 次外层调用（满足 application.yml 中 minimum-number-of-calls: 3）：
        // 每次调用经内层 @Retry(max-attempts = 3) 尝试 3 次，全败后抛回外层计入 1 次失败并走静态兜底降级，累计 3 × 3 = 9 次底层调用
        for (int i = 0; i < 3; i++) {
            KnowledgeSnapshot degraded = knowledgeService.loadResumeBundle();
            assertThat(degraded.degraded()).isTrue();
            assertThat(degraded.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        }

        // 断言：3 次外层调用 100% 失败（>= 50%），断路器跳闸为 OPEN，底层累计调用恰好 9 次
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("resumeService");
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        verify(resumeModuleApi, times(9)).getBundle();

        // 发起第 4 次调用（断路器已 OPEN）：外层直接快速失败转走 fallbackResumeBundle，不进入内层 @Retry，底层调用次数仍停在 9
        KnowledgeSnapshot fastFailed = knowledgeService.loadResumeBundle();
        assertThat(fastFailed.degraded()).isTrue();
        assertThat(fastFailed.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        verify(resumeModuleApi, times(9)).getBundle();
    }

    // 【注解】@Test（来自 JUnit 5）：验证入口 @RateLimiter 超出周期配额后准确拦截并执行 rateLimitedChatFallback。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收突发高频对话触发限流友好降级提示。
    @DisplayName("突发高频对话超过限流配额时，Resilience4j @RateLimiter 应拦截并路由至限流友好降级提示")
    void shouldTriggerRateLimiterFallbackWhenChatBurstExceedsLimit() {
        // 准备实时简历数据，确保前两次正常请求不会因为简历失败干扰断言
        when(resumeModuleApi.getBundle()).thenReturn(sampleBundle());

        // 本类顶部把 twinChat 周期配额覆写为 2 次，前 2 次对话应放行且未降级
        TwinChatResponseDto first = twinChatService.chat(new TwinChatRequest("介绍一下你的核心技能"));
        TwinChatResponseDto second = twinChatService.chat(new TwinChatRequest("介绍一下你的代表项目"));
        assertThat(first.degraded()).isFalse();
        assertThat(second.degraded()).isFalse();

        // 第 3 次请求超出配额且 timeout-duration=0ms 不等待，直接被 @RateLimiter 拦截并交由 rateLimitedChatFallback 返回限流提示
        TwinChatResponseDto third = twinChatService.chat(new TwinChatRequest("再讲讲模块化单体架构"));
        assertThat(third.degraded()).isTrue();
        assertThat(third.toolsUsed()).containsExactly(TwinChatService.TOOL_RATE_LIMITED);
        assertThat(third.answer()).contains("限流");
    }

    // 作用：构造供本容器测试复用的样本简历聚合包（结构定义见 lib_common/.../dto/ResumeContracts.java）。
    private ResumeBundleDto sampleBundle() {
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Java 25 + Spring Boot 4",
                "Tokyo", "hello@eneisyou.me", "https://github.com/eneisyou/jaxp",
                "assets/models/avatar.glb", true
        );
        ExperienceDto exp = new ExperienceDto(
                1L, "2024 - 至今", "Cloud Labs", "Staff Engineer", "cloud",
                List.of("主导模块化单体容错升级"), "orbit_left", 1
        );
        SkillDto skill = new SkillDto(1L, "Backend", "Java 25", 95, "Resilience4j & Spring Boot 4", 1);
        ProjectDto project = new ProjectDto(
                1L, "jaxp-r4j", "jaxp R4J 集成验证项目", "Subtitle", "全栈",
                "验证 Resilience4j 完整四件套", "详细内容", null, List.of("Java 25", "Resilience4j"),
                null, null, true, 1
        );
        return new ResumeBundleDto(profile, List.of(exp), List.of(skill), List.of(project));
    }
}
