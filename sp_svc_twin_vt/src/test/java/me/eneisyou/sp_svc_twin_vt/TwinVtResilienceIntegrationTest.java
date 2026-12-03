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
 * 【L1 文件定位】{@code sp_svc_twin_vt} Spring 7 原生韧性 + Resilience4j 断路器混搭与 {@code ScopedValue} 全链路集成测试
 * <p>
 * - 职责：启动完整 Spring Boot 4.2 应用上下文（包含 {@code TwinResilienceConfig} 的 {@code @EnableResilientMethods}、
 *   切面顺序编排后置处理器、Resilience4j 断路器切面与真实 Web MVC 控制器），真实验证三大 2026 新一代核心架构能力：
 *   1) <b>Spring 7 原生 {@code @Retryable} 自动恢复</b>：下游首次瞬断时，内层 {@code @Retryable} 发起指数退避重试并在第 2 次成功拉回实时简历，
 *      外层断路器始终保持 {@code CLOSED} 且不走降级；
 *   2) <b>Spring 7 {@code @Retryable} 与 Resilience4j {@code @CircuitBreaker} 联动熔断</b>：下游持续宕机时，每次调用先由 {@code @Retryable}
 *      执行 1 + 2 = 3 次尝试，全部失败后由外层 {@code @CircuitBreaker} 路由至 {@code fallbackResumeBundle} 并在第 3 次失败后跳闸为 {@code OPEN}；
 *      随后的第 4 次调用由 {@code OPEN} 断路器直接秒级拦截降级，零重试、零下游网络请求；
 *   3) <b>Java 25 {@code ScopedValue} 端到端链路透传</b>：通过 MockMvc 发起 {@code POST /api/v1/twin/chat} 并传入 {@code X-Trace-Id}，
 *      验证追踪码既原样写回响应 JSON 的 {@code trace_id} 字段，又无参数穿透到 {@link TwinSessionManager} 的会话快照中！
 */
// 【注解】@SpringBootTest：启动完整 Spring Boot 4 容器（含 TwinResilienceConfig、Resilience4j 断路器切面与完整 Web MVC 路由），实证检验多切面协同代理行为。
@SpringBootTest
class TwinVtResilienceIntegrationTest {

    // 【注解】@MockitoBean：Spring Framework 6.2+ / Boot 4 现代测试替身注解，将真实声明式客户端 ResumeHttpClient 替换为可控替身以精准编排下游瞬断与宕机场景。
    @MockitoBean
    private ResumeHttpClient resumeHttpClient;

    // 【注解】@Autowired：注入受外层 Resilience4j @CircuitBreaker 与内层 Spring 7 @Retryable 双重代理包裹的知识源服务 Bean。
    @Autowired
    private TwinKnowledgeService knowledgeService;

    // 【注解】@Autowired：注入 Resilience4j 断路器注册中心，用于用例前重置断路器并在断言阶段核实其真实跳闸为 OPEN 状态。
    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    // 【注解】@Autowired：注入会话管理器 Bean，用于在端到端 HTTP 请求结束后校验 JDK 25 ScopedValue 的 traceId 是否已自动写入快照。
    @Autowired
    private TwinSessionManager sessionManager;

    // 【注解】@Autowired：注入完整 WebApplicationContext，用于构造可执行端到端 REST 接口测试的 MockMvc 实例。
    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    // 【注解】@BeforeEach：每个集成测试用例开始前重建 MockMvc、重置断路器状态机并清理内存简历快照，避免状态跨用例互相干扰。
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        circuitBreakerRegistry.circuitBreaker("resumeService").reset();
        knowledgeService.evictCache();
    }

    // 【注解】@Test：验证内层 Spring 7 原生 @Retryable 能够在下游首次瞬时故障后自动重试成功，且不触发外层 Resilience4j 断路器降级。
    @Test
    // 【注解】@DisplayName：标注 Spring 7 原生 @Retryable 瞬态恢复集成测试名称。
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

    // 【注解】@Test：验证 Spring 7 @Retryable 重试耗尽后异常上抛至外层 Resilience4j @CircuitBreaker，触发两级降级并在第 3 次失败后跳闸为 OPEN 实现快速失败。
    @Test
    // 【注解】@DisplayName：标注 Spring 7 @Retryable 与 Resilience4j @CircuitBreaker 协同熔断降级的集成测试名称。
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

        // 第 4 次调用发生在断路器 OPEN 期间：外层断路器直接秒级熔断走 fallbackResumeBundle，绝不再进入内层 @Retryable，下游调用数保持为 9
        KnowledgeSnapshot fastFailed = knowledgeService.loadResumeBundle();
        assertThat(fastFailed.degraded()).isTrue();
        assertThat(fastFailed.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        verify(resumeHttpClient, times(9)).getBundle();
    }

    // 【注解】@Test：告诉 JUnit 5 运行这条端到端集成测试，用来验证 TwinController 入口把 traceId 放进 JDK 25 ScopedValue 作用域后，既能写回给前端响应又能一路透传进 TwinSessionManager 会话快照里。
    @Test
    // 【注解】@DisplayName：标注 Controller -> Service -> Manager 全链路 ScopedValue 追踪码透传的集成测试名称。
    @DisplayName("POST /api/v1/twin/chat 应绑定 JDK 25 ScopedValue，并在响应信封与会话管理器中完整保留 traceId")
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
