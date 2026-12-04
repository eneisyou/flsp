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
 * 【文件定位】{@code sp_svc_twin_r4j} Resilience4j 真实 AOP 代理集成测试（sp_svc_twin_r4j/.../TwinR4jResilienceIntegrationTest.java）
 * <p>
 * - 所属层级：测试金字塔顶层 —— 启动完整 Spring Boot 4 容器的集成测试。
 * - 【作用与原理】
 *   Resilience4j 的 {@code @CircuitBreaker}、{@code @Retry}、{@code @RateLimiter} 和 {@code @Bulkhead}
 *   全部靠 Spring 容器启动时自动生成的动态代理才生效；如果像纯单测那样直接 {@code new} 对象，这些注解会被完全跳过。
 *   因此本测试启动完整容器，并用 Spring Boot 4 官方的 {@link MockitoBean} 替换掉下游 {@link ResumeHttpClient}，
 *   真实演练 3 个关键故障场景：
 *   1. 首次请求闪断后，内层 {@code @Retry} 自动重试救活，不触发外层断路器降级；
 *   2. 下游持续宕机 3 轮后，外层 {@code @CircuitBreaker} 跳闸进入 {@code OPEN} 状态，第 4 次请求秒级走降级、0 次网络重试；
 *   3. 突发请求超出入口 {@code @RateLimiter} 配额时，拦截并返回友好的中文限流提示。
 * - 【依赖来源】
 *   测试类里的 {@code knowledgeService} 和 {@code twinChatService} 都是由 Spring 容器注入的**带 AOP 代理的真实 Bean**，
 *   而 {@code resumeHttpClient} 则被 {@code @MockitoBean} 替换成可控替身，方便精确模拟网络抖动与宕机。
 */
// 【注解】@SpringBootTest（来自 Spring Boot）：启动完整 Spring 容器并激活真实 Resilience4j AOP 切面；
//   同时把重试间隔调短到 10ms、限流周期配额调紧到 2 次，让整套容错测试在 1 秒内稳定可重复跑完。
@SpringBootTest(properties = {
        "resilience4j.retry.instances.resumeService.wait-duration=10ms",
        "resilience4j.ratelimiter.instances.twinChat.limit-for-period=2",
        "resilience4j.ratelimiter.instances.twinChat.limit-refresh-period=30s",
        "resilience4j.ratelimiter.instances.twinChat.timeout-duration=0ms"
})
class TwinR4jResilienceIntegrationTest {

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Boot 4）：官方取代旧版 `@MockBean` 的测试替身注解，
    //   把容器里原本由 `TwinHttpClientConfig#resumeHttpClient` 注册的真实 HTTP 代理替换成 Mockito 替身。
    @MockitoBean
    private ResumeHttpClient resumeHttpClient;

    // 【注解】@Autowired（来自 Spring Framework）：从测试容器中取出套有 `@CircuitBreaker` + `@Retry` 真实代理的知识源服务 Bean。
    @Autowired
    private TwinKnowledgeService knowledgeService;

    // 【注解】@Autowired（来自 Spring Framework）：从测试容器中取出套有 `@RateLimiter` + `@Bulkhead` 真实代理的对话服务 Bean。
    @Autowired
    private TwinChatService twinChatService;

    // 【注解】@Autowired（来自 Spring Framework）：注入 Resilience4j 自动装配的断路器注册中心，方便重置和检查断路器状态。
    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    // 【注解】@BeforeEach（来自 JUnit 5）：每条集成测试前把断路器复位为 CLOSED 并清空本地缓存，防止前一条用例的跳闸状态影响下一条。
    @BeforeEach
    void resetResilienceState() {
        circuitBreakerRegistry.circuitBreaker("resumeService").reset();
        knowledgeService.evictCache();
    }

    // =========================================================================
    // 【分区】重试自愈、断路器跳闸快速失败与入口限流降级集成测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证“外层断路器 + 内层重试”切面顺序正确，短暂闪断能被内层重试自动恢复。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：中文描述内层 `@Retry` 自愈验证场景。
    @DisplayName("下游首次瞬断后，内层 Resilience4j @Retry 应自动重试恢复实时数据且不触发断路器降级")
    void shouldRecoverFromTransientFailureViaResilience4jRetry() {
        when(resumeHttpClient.getBundle())
                .thenThrow(new RuntimeException("Transient timeout"))
                .thenReturn(ApiResponse.ok(sampleBundle()));

        KnowledgeSnapshot snapshot = knowledgeService.loadResumeBundle();

        assertThat(snapshot.degraded()).isFalse();
        assertThat(snapshot.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_LIVE_RESUME);
        assertThat(snapshot.bundle().profile().fullName()).isEqualTo("Eneisyou");
        // 第 1 次失败 + 内层重试第 2 次成功，总共准确调用下游 2 次
        verify(resumeHttpClient, times(2)).getBundle();
        assertThat(circuitBreakerRegistry.circuitBreaker("resumeService").getState())
                .isEqualTo(CircuitBreaker.State.CLOSED);
    }

    // 【注解】@Test（来自 JUnit 5）：验证下游持续不可用时断路器按阈值跳闸进入 OPEN，并阻断后续无效重试。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：中文描述断路器跳闸与快速失败降级场景。
    @DisplayName("下游持续宕机时，Resilience4j @CircuitBreaker 应触发降级并跳闸进入 OPEN 实现快速失败")
    void shouldTriggerCircuitBreakerFallbackAndOpenStateWhenResumeServiceDown() {
        when(resumeHttpClient.getBundle()).thenThrow(new RuntimeException("Connection refused: 8081"));

        // 连续调用 3 次（达到 minimum-number-of-calls=3 且失败率 100% >= 50%），每次内层尝试 3 次，累计 9 次底层调用
        for (int i = 0; i < 3; i++) {
            KnowledgeSnapshot degraded = knowledgeService.loadResumeBundle();
            assertThat(degraded.degraded()).isTrue();
            assertThat(degraded.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        }

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("resumeService");
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        verify(resumeHttpClient, times(9)).getBundle();

        // 第 4 次调用发生在断路器 OPEN 期间：外层断路器直接快速失败走降级，根本不进入内层 Retry，下游调用次数仍停留在 9 次
        KnowledgeSnapshot fastFailed = knowledgeService.loadResumeBundle();
        assertThat(fastFailed.degraded()).isTrue();
        assertThat(fastFailed.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        verify(resumeHttpClient, times(9)).getBundle();
    }

    // 【注解】@Test（来自 JUnit 5）：验证入口 `@RateLimiter` 超出配额后准确转去执行 `rateLimitedChatFallback`。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：中文描述突发高频对话触发限流降级场景。
    @DisplayName("突发高频对话超过限流配额时，Resilience4j @RateLimiter 应拦截并路由至限流友好降级提示")
    void shouldTriggerRateLimiterFallbackWhenChatBurstExceedsLimit() {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));

        // 本测试把 twinChat 周期配额设为 2 次，前 2 次对话应正常返回
        TwinChatResponseDto first = twinChatService.chat(new TwinChatRequest("介绍一下你的核心技能"));
        TwinChatResponseDto second = twinChatService.chat(new TwinChatRequest("介绍一下你的代表项目"));
        assertThat(first.degraded()).isFalse();
        assertThat(second.degraded()).isFalse();

        // 第 3 次请求立刻超出配额且不等待，由 @RateLimiter 切面拦截并交由 rateLimitedChatFallback 返回限流提示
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
                List.of("主导微服务容错升级"), "orbit_left", 1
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
