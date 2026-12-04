package me.eneisyou.sp_svc_twin_vt;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_vt.client.ResumeHttpClient;
import me.eneisyou.sp_svc_twin_vt.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_vt.manager.TwinSessionSnapshot;
import me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService;
import me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService.KnowledgeSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】Spring 7 原生容错 + Resilience4j 断路器混搭与 {@code ScopedValue} 全链路集成测试（sp_svc_twin_vt/.../TwinVtResilienceIntegrationTest.java）
 * <p>
 * - 所属层级：后端容器级集成测试层（拉起完整 Spring Boot 4.2 应用上下文）。
 * - 【作用与原理】
 *   启动包含 {@code TwinResilienceConfig}（{@code @EnableResilientMethods} + 静态 {@code BeanFactoryPostProcessor}）、
 *   Resilience4j 断路器切面以及真实 Web MVC 控制器的完整容器，实证验证三大核心能力：
 *   1. <b>内层 Spring 7 {@code @Retryable} 瞬态自愈</b>：下游首次抖动报错、第 2 次成功时，内层重试自动拉回实时简历，外层断路器保持 {@code CLOSED} 且不走降级；
 *   2. <b>外层 Resilience4j {@code @CircuitBreaker} + 内层 Spring 7 {@code @Retryable} 联动熔断</b>：
 *      下游持续宕机时，每次调用先经由内层 {@code @Retryable(maxRetries = 2)} 执行 1 + 2 = 3 次尝试，全部失败后才交给外层断路器走降级；
 *      连续 3 次外层调用（底层共 9 次）后断路器跳闸进入 {@code OPEN}，随后的第 4 次调用由外层直接秒级降级，零重试、底层调用数仍停在 9；
 *   3. <b>Java 25 {@code ScopedValue} 端到端链路验证</b>：通过 MockMvc 携带 {@code X-Trace-Id} 请求 {@code POST /api/v1/twin/chat}，
 *      确认该追踪号同时出现在返回 JSON 的 {@code trace_id} 字段与 {@link TwinSessionManager} 保存的会话快照中。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code resumeHttpClient}：通过 {@code @MockitoBean} 替换容器里由 {@code config/TwinHttpClientConfig#resumeHttpClient} 注册的声明式 HTTP 代理；</li>
 *     <li>{@code knowledgeService}：注入套有外层 Resilience4j 断路器与内层 Spring 7 重试代理的 {@code service/TwinKnowledgeService} Bean；</li>
 *     <li>{@code circuitBreakerRegistry}：由 {@code resilience4j-spring-boot4} 自动配置注册，用于重置和核查断路器状态；</li>
 *     <li>{@code sessionManager}：注入 {@code manager/TwinSessionManager} 单例 Bean，验证 {@code lastTraceId} 写入结果；</li>
 *     <li>{@code webApplicationContext}：由 {@code @SpringBootTest} 创建的 Web 应用上下文，用于初始化 {@link MockMvc}。</li>
 *   </ul>
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：启动完整 Spring Boot 4 应用上下文，
//   确保 `TwinResilienceConfig` 的切面顺序调整、Resilience4j 断路器代理与 Web MVC 路由全部按生产真实方式运行。
@SpringBootTest
class TwinVtResilienceIntegrationTest {

    // =========================================================================
    // 【分区】测试替身、容器注入 Bean 与用例前置重置
    // =========================================================================

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Boot 4）：用 Mockito 替身替换容器中的 `ResumeHttpClient` 代理，
    //   方便精准模拟下游瞬时抖动和持续宕机。
    @MockitoBean
    private ResumeHttpClient resumeHttpClient;

    // 【注解】@Autowired（来自 Spring Framework）：注入外层套有 Resilience4j `@CircuitBreaker`、内层套有 Spring 7 `@Retryable` 的真实代理 Bean。
    @Autowired
    private TwinKnowledgeService knowledgeService;

    // 【注解】@Autowired（来自 Spring Framework）：注入 Resilience4j 断路器注册中心，用于用例前重置状态与断言是否跳闸为 OPEN。
    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    // 【注解】@Autowired（来自 Spring Framework）：注入会话管理器 Bean，用于核验端到端请求后 `ScopedValue` 的 `traceId` 是否成功记录。
    @Autowired
    private TwinSessionManager sessionManager;

    // 【注解】@Autowired（来自 Spring Framework）：注入完整 Web 应用上下文，用于构建模拟 HTTP 请求的 `MockMvc`。
    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    // 【注解】@BeforeEach（来自 JUnit 5）：每个集成测试用例执行前重建 `MockMvc`、重置断路器并清空内存缓存，避免用例间状态串扰。
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        circuitBreakerRegistry.circuitBreaker("resumeService").reset();
        knowledgeService.evictCache();
    }

    // =========================================================================
    // 【分区】混合容错切面联动与 ScopedValue 端到端集成测试用例
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证内层 Spring 7 `@Retryable` 在下游首次瞬断后能自动重试恢复且不触发外层断路器降级。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例验收内层 Spring 7 重试自愈能力。
    @DisplayName("下游首次瞬时抖动时，Spring 7 原生 @Retryable 应自动重试恢复实时数据且断路器保持 CLOSED")
    void shouldRetryTransientFailureViaSpring7RetryableWithoutFallback() {
        when(resumeHttpClient.getBundle())
                .thenThrow(new RuntimeException("Transient network glitch"))
                .thenReturn(ApiResponse.ok(sampleBundle()));

        KnowledgeSnapshot snapshot = knowledgeService.loadResumeBundle();

        assertThat(snapshot.degraded()).isFalse();
        assertThat(snapshot.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_LIVE_RESUME);
        assertThat(snapshot.bundle().profile().fullName()).isEqualTo("Eneisyou");
        // 首次调用失败 + 第 1 次重试成功 = 恰好 2 次底层调用
        verify(resumeHttpClient, times(2)).getBundle();
        assertThat(circuitBreakerRegistry.circuitBreaker("resumeService").getState())
                .isEqualTo(CircuitBreaker.State.CLOSED);
    }

    // 【注解】@Test（来自 JUnit 5）：验证 `TwinResilienceConfig` 调整切面顺序后，内层重试耗尽再由外层断路器降级与跳闸。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收 Spring 7 重试与 Resilience4j 断路器的外内层联动熔断。
    @DisplayName("下游持续宕机时，Spring 7 @Retryable 耗尽重试后应由 Resilience4j @CircuitBreaker 降级并跳闸为 OPEN")
    void shouldTripCircuitBreakerAfterSpring7RetryableExhausted() {
        when(resumeHttpClient.getBundle()).thenThrow(new RuntimeException("Connection refused: 8081"));

        // 连续调用 3 次：每次调用经由 Spring 7 @Retryable(maxRetries=2) 尝试 3 次（1+2），共 9 次底层调用，随后满足失败率阈值跳闸为 OPEN
        for (int i = 0; i < 3; i++) {
            KnowledgeSnapshot degraded = knowledgeService.loadResumeBundle();
            assertThat(degraded.degraded()).isTrue();
            assertThat(degraded.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        }

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("resumeService");
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        verify(resumeHttpClient, times(9)).getBundle();

        // 第 4 次调用发生在断路器 OPEN 期间：外层断路器直接快速失败走 fallbackResumeBundle，绝不再进入内层 @Retryable，下游调用数保持为 9
        KnowledgeSnapshot fastFailed = knowledgeService.loadResumeBundle();
        assertThat(fastFailed.degraded()).isTrue();
        assertThat(fastFailed.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        verify(resumeHttpClient, times(9)).getBundle();
    }

    // 【注解】@Test（来自 JUnit 5）：验证从 `TwinController` 挂载 JDK 25 `ScopedValue` 到响应返回及 `TwinSessionManager` 落盘的端到端链路。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收 `Controller -> Service -> Manager` 全链路 `ScopedValue` 追踪号传递。
    @DisplayName("POST /api/v1/twin/chat 应挂载 JDK 25 ScopedValue，并在响应结果与会话管理器中完整保留 traceId")
    void shouldPropagateScopedValueTraceIdAcrossControllerServiceAndManager() throws Exception {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));

        String requestBody = """
                {
                  "question": "介绍一下你的核心技能栈",
                  "visitor_name": "Tech Lead Ken",
                  "company": "Tokyo Cloud Inc.",
                  "contact": "ken@tokyo-cloud.jp"
                }
                """;

        mockMvc.perform(post("/api/v1/twin/chat")
                        .header("X-Trace-Id", "trace-vt-e2e-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.trace_id").value("trace-vt-e2e-001"))
                .andExpect(jsonPath("$.data.degraded").value(false));

        assertThat(sessionManager.findById("ken@tokyo-cloud.jp"))
                .isPresent()
                .get()
                .extracting(TwinSessionSnapshot::lastTraceId)
                .isEqualTo("trace-vt-e2e-001");
    }

    private ResumeBundleDto sampleBundle() {
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Java 25 + Spring Boot 4",
                "Tokyo", "hello@eneisyou.me", "https://github.com/eneisyou/flsp",
                "assets/models/avatar.glb", true
        );
        ExperienceDto exp = new ExperienceDto(
                1L, "2024 - 至今", "Cloud Labs", "Staff Engineer", "cloud",
                List.of("主导虚拟线程架构演进"), "orbit_left", 1
        );
        SkillDto skill = new SkillDto(1L, "Backend", "Java 25", 95, "Virtual Threads & Spring 7 Resilience", 1);
        ProjectDto project = new ProjectDto(
                1L, "flsp-vt", "flsp VT 集成验证项目", "Subtitle", "全栈",
                "验证虚拟线程与混合韧性架构", "详细内容", null, List.of("Java 25", "Spring 7"),
                null, null, true, 1
        );
        return new ResumeBundleDto(profile, List.of(exp), List.of(skill), List.of(project));
    }
}
