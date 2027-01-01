package me.eneisyou.jaxp.svc_twin_vt;

// 导入 Resilience4j 断路器实例与注册中心，用于在测试前后重置状态并直接断言断路器是否跳闸为 OPEN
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
// 导入本模块待验的会话管理器、会话快照与受代理保护的知识源服务
import me.eneisyou.jaxp.svc_twin_vt.manager.TwinSessionManager;
import me.eneisyou.jaxp.svc_twin_vt.manager.TwinSessionSnapshot;
import me.eneisyou.jaxp.svc_twin_vt.service.TwinKnowledgeService;
import me.eneisyou.jaxp.svc_twin_vt.service.TwinKnowledgeService.KnowledgeSnapshot;
// 导入 JUnit 5 注解
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
// 导入 Spring Boot 容器测试与依赖注入注解
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
// 导入 Spring Framework 6.2+ / Boot 4 官方测试替身注册注解（取代旧版 @MockBean）
import org.springframework.test.context.bean.override.mockito.MockitoBean;
// 导入 Spring MVC 进程内 HTTP 模拟工具（无需监听真实 TCP 端口即可测试完整 Controller 链路）
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

// 导入集合工具
import java.util.List;

// 静态导入 AssertJ 断言、Mockito 校验与 MockMvc 请求/响应匹配器
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】Spring 7 原生容错 + Resilience4j 断路器协同与 {@code ScopedValue} 全链路容器测试（spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtResilienceIntegrationTest.java）
 *
 * - 所属层级：后端 PUT 阶段零 Docker 容器级测试层（拉起完整 Spring Boot 4.2 应用上下文，读取 {@code vmodel/d_put/resources/application.yml}）。
 * - 【作用与原理】
 *   自动扫描并启动 {@code TwinVtTestApplication} 对应的完整 Spring 容器，让 {@code TwinResilienceConfig}（{@code @EnableResilientMethods} +
 *   修改 {@code beforeExistingAdvisors = false} 的静态 {@code BeanFactoryPostProcessor}）、Resilience4j {@code @CircuitBreaker} 切面与 Spring MVC 全部真实生效，验证 3 个核心场景：
 *   1. [#shouldRetryTransientFailureViaSpring7RetryableWithoutFallback()]：下游第 1 次失败、第 2 次恢复时，
 *      内层 Spring 7 {@code @Retryable} 自动完成重试并拉回实时简历，外层断路器维持 {@code CLOSED} 且不触发降级；
 *   2. [#shouldTripCircuitBreakerAfterSpring7RetryableExhausted()]：下游持续失败时，证明切面顺序确实是“外层 {@code @CircuitBreaker} → 内层 {@code @Retryable}”——
 *      前 3 次外部调用各在内层尝试 3 次（共 9 次）后全部走降级并使断路器跳闸为 {@code OPEN}，第 4 次外部调用直接被外层快速拦截降级，底层调用次数仍停在 9；
 *   3. [#shouldPropagateScopedValueTraceIdAcrossControllerServiceAndManager()]：经由 {@code MockMvc} 携带 {@code X-Trace-Id} 请求 {@code POST /api/v1/twin/chat}，
 *      验证追踪号经 {@code TwinController} → {@code TwinChatService} → {@code TwinSessionManager} 完整保留在 HTTP 响应 JSON（{@code trace_id}）和会话快照（{@code lastTraceId}）中。
 * - 【多对多关联文件】
 *   * 测试引导类与配置：{@code spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtTestApplication.java}、{@code spring/svc_twin_vt/vmodel/d_put/resources/application.yml}
 *   * 被验切面配置与业务类：{@code config/TwinResilienceConfig.java}、{@code service/TwinKnowledgeService.java}、{@code controller/TwinController.java}、{@code manager/TwinSessionManager.java}
 *   * 对照组同类容器测试：{@code spring/svc_twin_r4j/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jResilienceIntegrationTest.java}
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：
//   作用与效果：加载本包下的 TwinVtTestApplication 并启动完整 Spring 容器（默认使用 MOCK Web 环境，不绑定真实端口），
//   使所有自动配置、BeanFactoryPostProcessor、AOP 动态代理与 WebApplicationContext 均按真实生产方式装配。
//   等效说明：区别于切片测试 @WebMvcTest（只加载 Controller 层，不会加载 TwinResilienceConfig 与完整 Resilience4j 代理链）。
@SpringBootTest
class TwinVtResilienceIntegrationTest {

    // =========================================================================
    // 【分区】Mockito 跨模块契约替身、Spring 容器真实代理 Bean 与用例前置清理
    // =========================================================================

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Spring Boot 4）：
    //   作用与效果：向测试 Spring 容器中注册 ResumeModuleApi 的 Mockito 替身 Bean（取代本库未引入的 svc_resume_mybatis），
    //   并在每个测试方法执行前后自动重置打桩与调用记录。
    //   等效说明：直接替代 Spring Boot 3.4 起已废弃的 @MockBean。
    @MockitoBean
    private ResumeModuleApi resumeModuleApi;

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Spring Boot 4）：
    //   作用与效果：向测试 Spring 容器注册 VisitorModuleApi 替身 Bean，满足 TwinChatService 与 TwinResumeAiTools 的构造器依赖注入。
    @MockitoBean
    private VisitorModuleApi visitorModuleApi;

    // 【注解】@Autowired（来自 Spring Framework）：
    //   作用与效果：从测试容器中注入经过外层 Resilience4j @CircuitBreaker 与内层 Spring 7 @Retryable 双重增强后的 TwinKnowledgeService 真实代理 Bean。
    @Autowired
    private TwinKnowledgeService knowledgeService;

    // 【注解】@Autowired（来自 Spring Framework）：
    //   作用与效果：注入由 resilience4j-spring-boot4 自动配置的断路器注册中心，用于获取 "resumeService" 断路器执行 reset() 与状态断言。
    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    // 【注解】@Autowired（来自 Spring Framework）：
    //   作用与效果：注入容器中的 TwinSessionManager 单例 Bean（本测试默认 redis-enabled=false，写入本地内存表），供端到端用例核验 lastTraceId。
    @Autowired
    private TwinSessionManager sessionManager;

    // 【注解】@Autowired（来自 Spring Framework）：
    //   作用与效果：注入完整 WebApplicationContext，供下方 setUp() 通过 MockMvcBuilders 构建模拟 HTTP 调用器。
    @Autowired
    private WebApplicationContext webApplicationContext;

    // 作用：保存基于完整 WebApplicationContext 构建的 MockMvc 客户端（包含全部 Controller、Jackson 3 与 GlobalExceptionHandler）
    private MockMvc mockMvc;

    // 【注解】@BeforeEach（来自 JUnit 5）：
    //   作用与效果：在每个测试用例执行前重建 MockMvc、将断路器 "resumeService" 复位回初始 CLOSED 状态并清空内存降级快照，确保测试顺序互不干扰。
    @BeforeEach
    void setUp() {
        // 基于完整 Spring Web 上下文构建 MockMvc 实例
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        // 将断路器重置回初始 CLOSED 状态并清空滑动窗口计数（防止前一个熔断用例残留 OPEN 状态影响后续用例）
        circuitBreakerRegistry.circuitBreaker("resumeService").reset();
        // 清空 TwinKnowledgeService 内存缓存快照，确保降级分支断言不受前序用例污染
        knowledgeService.evictCache();
    }

    // =========================================================================
    // 【分区】混合容错切面联动验证与 ScopedValue 端到端 MockMvc 测试用例
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证内层 Spring 7 @Retryable 能自愈短暂单次失败且不触发外层断路器降级。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收内层重试自愈与断路器保持 CLOSED 的预期行为。
    @DisplayName("下游首次瞬时抖动时，Spring 7 原生 @Retryable 应自动重试恢复实时数据且断路器保持 CLOSED")
    void shouldRetryTransientFailureViaSpring7RetryableWithoutFallback() {
        // 连续两次调用打桩：第 1 次抛异常模拟短暂故障，第 2 次（内层第 1 次重试）成功返回实时简历
        when(resumeModuleApi.getBundle())
                .thenThrow(new RuntimeException("Transient network glitch"))
                .thenReturn(sampleBundle());

        // 通过 Spring 代理 Bean 调用受保护方法
        KnowledgeSnapshot snapshot = knowledgeService.loadResumeBundle();

        // 断言：最终拿到了未降级的实时简历数据
        assertThat(snapshot.degraded()).isFalse();
        assertThat(snapshot.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_LIVE_RESUME);
        assertThat(snapshot.bundle().profile().fullName()).isEqualTo("Eneisyou");
        // 断言：底层契约恰好被调用 2 次（首次失败 + 第 1 次重试成功），证明是内层 @Retryable 接住了故障
        verify(resumeModuleApi, times(2)).getBundle();
        // 断言：因为内层重试成功了，外层断路器视作本次调用成功，状态仍保持 CLOSED
        assertThat(circuitBreakerRegistry.circuitBreaker("resumeService").getState())
                .isEqualTo(CircuitBreaker.State.CLOSED);
    }

    // 【注解】@Test（来自 JUnit 5）：验证 TwinResilienceConfig 调整切面顺序后，内层重试耗尽再由外层断路器计入失败并跳闸。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收“外层断路器 + 内层重试”的精确调用次数与 OPEN 快速失败行为。
    @DisplayName("下游持续宕机时，Spring 7 @Retryable 耗尽重试后应由 Resilience4j @CircuitBreaker 降级并跳闸为 OPEN")
    void shouldTripCircuitBreakerAfterSpring7RetryableExhausted() {
        // 打桩：下游简历模块持续抛出数据库不可用异常
        when(resumeModuleApi.getBundle()).thenThrow(new RuntimeException("Database unavailable"));

        // 连续发起 3 次外层调用（对应 vmodel/d_put/resources/application.yml 中 minimum-number-of-calls: 3）：
        // 每次外层调用进入内层 @Retryable(maxRetries = 2) 尝试 1 + 2 = 3 次，全败后由外层断路器记为 1 次失败并走静态兜底降级
        for (int i = 0; i < 3; i++) {
            KnowledgeSnapshot degraded = knowledgeService.loadResumeBundle();
            assertThat(degraded.degraded()).isTrue();
            assertThat(degraded.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        }

        // 断言：3 次外层调用 100% 失败（>= failure-rate-threshold: 50），断路器已跳闸进入 OPEN 状态，且底层累计被调用 3 × 3 = 9 次
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("resumeService");
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        verify(resumeModuleApi, times(9)).getBundle();

        // 发起第 4 次调用（此时断路器处于 OPEN 状态）：外层断路器直接快速失败转走 fallbackResumeBundle，绝不放请求进入内层重试
        KnowledgeSnapshot fastFailed = knowledgeService.loadResumeBundle();
        assertThat(fastFailed.degraded()).isTrue();
        assertThat(fastFailed.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        // 关键证明：底层调用次数依然停留在 9，说明第 4 次请求零穿透、零重试
        verify(resumeModuleApi, times(9)).getBundle();
    }

    // 【注解】@Test（来自 JUnit 5）：验证通过 HTTP 接口请求 POST /api/v1/twin/chat 时，ScopedValue 贯穿控制器、服务与会话管理器。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收 X-Trace-Id、@JsonAlias("visitor_name") 与 ScopedValue 端到端一致性。
    @DisplayName("POST /api/v1/twin/chat 应挂载 JDK 25 ScopedValue，并在响应结果与会话管理器中完整保留 traceId")
    void shouldPropagateScopedValueTraceIdAcrossControllerServiceAndManager() throws Exception {
        // 准备实时简历数据
        when(resumeModuleApi.getBundle()).thenReturn(sampleBundle());

        // 故意使用蛇形字段名 "visitor_name"，顺带验证 dto/TwinChatRequest.java 上的 @JsonAlias("visitor_name") 生效
        String requestBody = """
                {
                  "question": "介绍一下你的核心技能栈",
                  "visitor_name": "Tech Lead Ken",
                  "company": "Tokyo Cloud Inc.",
                  "contact": "ken@tokyo-cloud.jp"
                }
                """;

        // 通过 MockMvc 发起带 X-Trace-Id 请求头的 POST 请求，核验响应 HTTP 200、ApiResponse 业务码 200、trace_id 一致且未降级
        mockMvc.perform(post("/api/v1/twin/chat")
                        .header("X-Trace-Id", "trace-vt-e2e-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.trace_id").value("trace-vt-e2e-001"))
                .andExpect(jsonPath("$.data.degraded").value(false));

        // 断言：TwinSessionManager 内部无形参从 ScopedValue 读到了同一个 "trace-vt-e2e-001" 并存入了会话快照
        assertThat(sessionManager.findById("ken@tokyo-cloud.jp"))
                .isPresent()
                .get()
                .extracting(TwinSessionSnapshot::lastTraceId)
                .isEqualTo("trace-vt-e2e-001");
    }

    // 作用：构造供本容器集成测试复用的样本简历聚合包（结构定义见 lib_common/.../dto/ResumeContracts.java）。
    private ResumeBundleDto sampleBundle() {
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Java 25 + Spring Boot 4",
                "Tokyo", "hello@eneisyou.me", "https://github.com/eneisyou/jaxp",
                "assets/models/avatar.glb", true
        );
        ExperienceDto exp = new ExperienceDto(
                1L, "2024 - 至今", "Cloud Labs", "Staff Engineer", "cloud",
                List.of("主导虚拟线程架构演进"), "orbit_left", 1
        );
        SkillDto skill = new SkillDto(1L, "Backend", "Java 25", 95, "Virtual Threads & Spring 7 Resilience", 1);
        ProjectDto project = new ProjectDto(
                1L, "jaxp-vt", "jaxp VT 集成验证项目", "Subtitle", "全栈",
                "验证虚拟线程与混合韧性架构", "详细内容", null, List.of("Java 25", "Spring 7"),
                null, null, true, 1
        );
        return new ResumeBundleDto(profile, List.of(exp), List.of(skill), List.of(project));
    }
}
