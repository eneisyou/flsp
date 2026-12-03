package me.eneisyou.sp_svc_twin_r4j;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_r4j.client.ResumeHttpClient;
import me.eneisyou.sp_svc_twin_r4j.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin_r4j.service.TwinChatService;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService.KnowledgeSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 【L1 文件定位】{@code sp_svc_twin_r4j} Resilience4j 2.4.0 真实 AOP 代理容错集成测试
 * <p>
 * - 为什么在单元测试之外必须编写本集成测试？
 *   因为 Resilience4j 的 {@code @CircuitBreaker}、{@code @Retry}、{@code @RateLimiter} 与 {@code @Bulkhead}
 *   全部依赖 Spring容器启动时通过 AspectJ 自动生成的动态代理切面生效；如果直接 {@code new} 对象调用，
 *   所有容错注解都会被完全绕过。本测试启动真实容器并通过 Spring Boot 4 现代注解 {@link MockitoBean}
 *   替换下游 HTTP 客户端，实证验证三大真实生产容错场景：
 *   1) 内层 {@code @Retry} 自动消化短暂网络抖动并成功拉回实时简历，无需惊动外层断路器；
 *   2) 下游持续宕机时，外层 {@code @CircuitBreaker} 在 3 次完整失败后跳闸为 {@code OPEN}，随后请求直接秒级降级、零重试；
 *   3) 入口 {@code @RateLimiter} 在突发高频对话超过配额时精准拦截，并路由至 {@code rateLimitedChatFallback} 返回友好提示。
 */
// 【注解】@SpringBootTest：启动完整 Spring Boot 4 应用上下文与真实 Resilience4j AOP 切面，同时收紧测试环境的重试等待时长与限流窗口配额，确保全部容错用例在 1 秒内稳定可重复通过。
@SpringBootTest(properties = {
        "resilience4j.retry.instances.resumeService.wait-duration=10ms",
        "resilience4j.ratelimiter.instances.twinChat.limit-for-period=2",
        "resilience4j.ratelimiter.instances.twinChat.limit-refresh-period=30s",
        "resilience4j.ratelimiter.instances.twinChat.timeout-duration=0ms"
})
class TwinR4jResilienceIntegrationTest {

    // 【注解】@MockitoBean：Spring Framework 6.2+ / Boot 4 官方测试替身注解（取代已移除的旧版 @MockBean），将容器中真实的 ResumeHttpClient 代理替换为可控 Mockito 替身以模拟下游故障。
    @MockitoBean
    private ResumeHttpClient resumeHttpClient;

    // 【注解】@Autowired：注入被 Resilience4j @CircuitBreaker 与 @Retry 真实切面代理包裹的知识源服务 Bean，用于直接断言熔断状态机演进。
    @Autowired
    private TwinKnowledgeService knowledgeService;

    // 【注解】@Autowired：注入被 Resilience4j @RateLimiter 与 @Bulkhead 真实切面代理包裹的对话编排服务 Bean，用于验证入口高频限流降级。
    @Autowired
    private TwinChatService twinChatService;

    // 【注解】@Autowired：注入 Resilience4j 断路器注册中心，方便在每个用例执行前重置断路器状态并直接断言断路器是否真实跳闸为 OPEN。
    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    // 【注解】@BeforeEach：在每个集成测试方法运行前重置断路器状态机并清空内存快照，保证前一个用例的熔断跳闸不会污染下一个用例。
    @BeforeEach
    void resetResilienceState() {
        circuitBreakerRegistry.circuitBreaker("resumeService").reset();
        knowledgeService.evictCache();
    }

    // 【注解】@Test：验证切面嵌套顺序（CircuitBreaker 外层 + Retry 内层）工作正确，瞬时闪断能被内层 @Retry 自动救活且不触发降级。
    @Test
    // 【注解】@DisplayName：标注 Resilience4j @Retry 自动恢复瞬时网络抖动的集成测试名称。
    @DisplayName("下游首次瞬断后，内层 Resilience4j @Retry 应自动重试恢复实时数据且不触发断路器降级")
    void shouldRecoverFromTransientFailureViaResilience4jRetry() {
        when(resumeHttpClient.getBundle())
                .thenThrow(new RuntimeException("Transient timeout"))
                .thenReturn(ApiResponse.ok(sampleBundle()));

        KnowledgeSnapshot snapshot = knowledgeService.loadResumeBundle();

        assertThat(snapshot.degraded()).isFalse();
        assertThat(snapshot.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_LIVE_RESUME);
        assertThat(snapshot.bundle().profile().fullName()).isEqualTo("Eneisyou");
        // 首次失败 1 次 + 内层重试成功 1 次，共精准调用下游 2 次
        verify(resumeHttpClient, times(2)).getBundle();
        assertThat(circuitBreakerRegistry.circuitBreaker("resumeService").getState())
                .isEqualTo(CircuitBreaker.State.CLOSED);
    }

    // 【注解】@Test：验证下游持续宕机时，前 3 次调用耗尽重试后触发降级并让断路器跳闸至 OPEN，第 4 次调用直接秒级熔断、零重试零网络请求。
    @Test
    // 【注解】@DisplayName：标注 Resilience4j @CircuitBreaker 跳闸熔断与快速失败降级的集成测试名称。
    @DisplayName("下游持续宕机时，Resilience4j @CircuitBreaker 应触发降级并跳闸进入 OPEN 实现快速失败")
    void shouldTriggerCircuitBreakerFallbackAndOpenStateWhenResumeServiceDown() {
        when(resumeHttpClient.getBundle()).thenThrow(new RuntimeException("Connection refused: 8081"));

        // 连续调用 3 次（满足 minimum-number-of-calls=3 且失败率 100% >= 50%），每次调用内层重试 3 次，总计 9 次底层调用
        for (int i = 0; i < 3; i++) {
            KnowledgeSnapshot degraded = knowledgeService.loadResumeBundle();
            assertThat(degraded.degraded()).isTrue();
            assertThat(degraded.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        }

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("resumeService");
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        verify(resumeHttpClient, times(9)).getBundle();

        // 第 4 次调用发生在断路器 OPEN 期间：外层断路器立刻秒级路由到降级方法，绝不进入内层 Retry，下游调用次数依然停留在 9 次
        KnowledgeSnapshot fastFailed = knowledgeService.loadResumeBundle();
        assertThat(fastFailed.degraded()).isTrue();
        assertThat(fastFailed.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        verify(resumeHttpClient, times(9)).getBundle();
    }

    // 【注解】@Test：验证对话入口挂接的 Resilience4j @RateLimiter 在突发调用超出配额（limit-for-period=2）时准确触发 rateLimitedChatFallback。
    @Test
    // 【注解】@DisplayName：标注 Resilience4j @RateLimiter 防刷限流降级的集成测试名称。
    @DisplayName("突发高频对话超过限流配额时，Resilience4j @RateLimiter 应拦截并路由至限流友好降级提示")
    void shouldTriggerRateLimiterFallbackWhenChatBurstExceedsLimit() {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));

        // 本测试将 twinChat 周期配额收紧为 2 次，前 2 次对话应全部正常通过并返回非降级结果
        TwinChatResponseDto first = twinChatService.chat(new TwinChatRequest("介绍一下你的核心技能"));
        TwinChatResponseDto second = twinChatService.chat(new TwinChatRequest("介绍一下你的代表项目"));
        assertThat(first.degraded()).isFalse();
        assertThat(second.degraded()).isFalse();

        // 第 3 次突发请求立刻超出配额且 timeout-duration=0ms，应由 @RateLimiter 切面路由至 rateLimitedChatFallback
        TwinChatResponseDto third = twinChatService.chat(new TwinChatRequest("再讲讲微服务架构"));
        assertThat(third.degraded()).isTrue();
        assertThat(third.toolsUsed()).containsExactly(TwinChatService.TOOL_RATE_LIMITED);
        assertThat(third.answer()).contains("限流");
    }

    private ResumeBundleDto sampleBundle() {
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Java 25 + Spring Boot 4",
                "Tokyo", "hello@eneisyou.me", "https://github.com/eneisyou/flsp",
                "assets/models/avatar.glb", true
        );
        ExperienceDto exp = new ExperienceDto(
                1L, "2024 - 至今", "Cloud Labs", "Staff Engineer", "cloud",
                List.of("主导微服务韧性治理"), "orbit_left", 1
        );
        SkillDto skill = new SkillDto(1L, "Backend", "Java 25", 95, "Resilience4j & Spring Boot 4", 1);
        ProjectDto project = new ProjectDto(
                1L, "flsp-r4j", "flsp R4J 集成验证项目", "Subtitle", "全栈",
                "验证 Resilience4j 完整四件套", "详细内容", null, List.of("Java 25", "Resilience4j"),
                null, null, true, 1
        );
        return new ResumeBundleDto(profile, List.of(exp), List.of(skill), List.of(project));
    }
}
