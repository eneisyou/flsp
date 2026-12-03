package me.eneisyou.sp_svc_twin_vt;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_vt.ai.TwinResumeAiTools;
import me.eneisyou.sp_svc_twin_vt.client.ResumeHttpClient;
import me.eneisyou.sp_svc_twin_vt.client.VisitorHttpClient;
import me.eneisyou.sp_svc_twin_vt.context.TwinTraceContext;
import me.eneisyou.sp_svc_twin_vt.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin_vt.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_vt.manager.TwinSessionSnapshot;
import me.eneisyou.sp_svc_twin_vt.service.TwinChatService;
import me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 【L1 文件定位】{@code sp_svc_twin_vt} 纯 Mockito 单元测试（零 Spring 容器，毫秒级验证编排、{@code ScopedValue}、Spring AI 工具与 Redis JSON 会话）
 * <p>
 * - 职责：脱离 Spring 容器直接构建业务协作对象图，快速验证在线问答、Java 25 {@link ScopedValue} 无参数透传至
 *   {@link TwinSessionManager}、{@code StringRedisTemplate} + Jackson 3 JSON 序列化与 30 分钟 TTL 续期、
 *   Spring AI 2.0 {@code @Tool} 工具集以及访客微服务离线降级分支。
 * - 测试分工说明：
 *   * 本类专注纯业务逻辑与序列化正确性（毫秒级执行）；
 *   * 同目录下的 {@link TwinVtResilienceIntegrationTest} 负责拉起完整 Spring Boot 4 容器，实证验证
 *     Spring 7 原生 {@code @Retryable} 与 Resilience4j {@code @CircuitBreaker} 的真实内外层联动，以及 Controller 端到端通过 {@code ScopedValue} 挂上并透传追踪编号的完整链路。
 */
// 【注解】@ExtendWith：JUnit 5 扩展注解，启用 MockitoExtension 自动装配 @Mock 替身对象并在测试结束时检查多余打桩。
@ExtendWith(MockitoExtension.class)
class TwinVtChatServiceTest {

    // 【注解】@Mock：为简历微服务声明式 HTTP 客户端生成 Mockito 替身，使单元测试完全脱离外部 8081 网络依赖。
    @Mock
    private ResumeHttpClient resumeHttpClient;

    // 【注解】@Mock：为访客微服务声明式 HTTP 客户端生成 Mockito 替身，便于精准模拟面试邀约成功与离线异常场景。
    @Mock
    private VisitorHttpClient visitorHttpClient;

    private TwinKnowledgeService knowledgeService;
    private TwinSessionManager sessionManager;
    private TwinResumeAiTools resumeAiTools;
    private TwinChatService twinChatService;

    // 【注解】@BeforeEach：在每个测试方法运行前重新初始化独立的被测对象集合，保证各测试用例之间完全隔离。
    @BeforeEach
    void setUp() {
        knowledgeService = new TwinKnowledgeService(resumeHttpClient);
        sessionManager = new TwinSessionManager(null, false);
        resumeAiTools = new TwinResumeAiTools(knowledgeService, visitorHttpClient);
        twinChatService = new TwinChatService(knowledgeService, visitorHttpClient, sessionManager, resumeAiTools, null);
    }

    // 【注解】@Test：验证在 Java 25 ScopedValue 作用域内执行在线对话时，不仅能拉取实时简历作答，还会把 traceId 零参数透传并记录进会话快照。
    @Test
    // 【注解】@DisplayName：标注在线模式问答与 JDK 25 ScopedValue 链路透传单元测试名称。
    @DisplayName("在线模式应拉取实时简历作答，并通过 JDK 25 ScopedValue 将 traceId 透传写入会话快照")
    void shouldAnswerInLiveModeAndCaptureScopedValueTraceId() throws Exception {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));

        TwinChatResponseDto response = ScopedValue.where(TwinTraceContext.TRACE_ID, "vt-unit-001")
                .call(() -> twinChatService.chat(
                        new TwinChatRequest("介绍一下你的代表项目", "HR Bob", "Tech Co", "bob@tech.co")
                ));

        assertThat(response.degraded()).isFalse();
        assertThat(response.toolsUsed()).containsExactly(TwinKnowledgeService.TOOL_LIVE_RESUME);
        assertThat(response.answer()).contains("flsp 实时测试项目");
        assertThat(sessionManager.findById("bob@tech.co"))
                .isPresent()
                .get()
                .satisfies(snapshot -> {
                    assertThat(snapshot.turnCount()).isEqualTo(1);
                    assertThat(snapshot.lastTraceId()).isEqualTo("vt-unit-001");
                });
    }

    // 【注解】@Test：验证启用 Redis 后 TwinSessionManager 使用规范键 twin:session:<id>、Jackson 3 JsonMapper 与 30 分钟 TTL 持久化 JSON 快照。
    @Test
    // 【注解】@DisplayName：为本测试方法提供清晰的中文验收说明，便于在测试报告中确认 StringRedisTemplate 规范键与 ScopedValue 字段写入结果。
    @DisplayName("开启 Redis 时应通过 StringRedisTemplate 写入规范键、Jackson 3 JSON（含 traceId）与 30 分钟 TTL")
    // 【注解】@SuppressWarnings：告知 Java 编译器抑制 Mockito 模拟泛型接口 ObjectProvider 与 ValueOperations 时产生的未受检类型转换告警，保持构建输出整洁。
    @SuppressWarnings("unchecked")
    void shouldPersistJsonWithExplicitKeyAndTtlViaStringRedisTemplate() throws Exception {
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        JsonMapper jsonMapper = JsonMapper.builder().build();

        when(provider.getIfAvailable()).thenReturn(redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("twin:session:bob@tech.co")).thenReturn(null);

        TwinSessionManager redisSessionManager = new TwinSessionManager(provider, jsonMapper, true);
        TwinSessionSnapshot saved = ScopedValue.where(TwinTraceContext.TRACE_ID, "vt-redis-999")
                .call(() -> redisSessionManager.recordTurn("bob@tech.co", "聊聊虚拟线程", "已开启 JDK 25 虚拟线程"));

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOps).set(eq("twin:session:bob@tech.co"), jsonCaptor.capture(), eq(TwinSessionManager.SESSION_TTL));

        TwinSessionSnapshot restored = jsonMapper.readValue(jsonCaptor.getValue(), TwinSessionSnapshot.class);
        assertThat(saved.turnCount()).isEqualTo(1);
        assertThat(restored.sessionId()).isEqualTo("bob@tech.co");
        assertThat(restored.lastTraceId()).isEqualTo("vt-redis-999");
        assertThat(restored.turnCount()).isEqualTo(1);
        assertThat(restored.updatedAt()).isNotNull();
    }

    // 【注解】@Test：验证数字分身在识别面试邀约意图后，会正确调用 VisitorHttpClient 登记记录并在工具链中回传标记。
    @Test
    // 【注解】@DisplayName：在测试报告中清晰说明本用例验收的是在线模式下跨服务向访客微服务派发面试邀约的正常路径。
    @DisplayName("在线模式提交面试邀约应调用 VisitorHttpClient 并记录工具链")
    void shouldDispatchInterviewInviteInLiveMode() {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));
        when(visitorHttpClient.submitMessage(any())).thenReturn(ApiResponse.ok(
                new VisitorMessageDto(10L, "HR Alice", "Acme", "Interviewer", "alice@acme.dev",
                        "INTERVIEW_INVITE", "约个面试", false, Instant.now())
        ));

        TwinChatResponseDto response = twinChatService.chat(
                new TwinChatRequest("想邀请你参加技术面试", "HR Alice", "Acme", "alice@acme.dev")
        );

        assertThat(response.degraded()).isFalse();
        assertThat(response.toolsUsed()).containsExactly(
                TwinKnowledgeService.TOOL_LIVE_RESUME,
                TwinChatService.TOOL_SUBMIT_INVITE
        );
        assertThat(response.answer()).contains("HR Alice");
        verify(visitorHttpClient).submitMessage(any());
    }

    // 【注解】@Test：验证 Spring AI 2.0 @Tool 函数调用工具集能够正确生成候选人摘要与关键词项目匹配文本。
    @Test
    // 【注解】@DisplayName：为测试报告和 IDE 测试树展示易懂的中文标题，说明这条用例专门验证 Spring AI 2.0 工具集能否正确输出简历摘要和项目检索结果。
    @DisplayName("Spring AI 2.0 @Tool 工具集应正确返回结构化简历摘要与关键词项目检索结果")
    void shouldExecuteSpringAiToolsCorrectly() {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));

        String summary = resumeAiTools.queryResumeProfileSummary();
        String projects = resumeAiTools.searchPortfolioProjects("Flutter");

        assertThat(summary).contains("Eneisyou").contains("Java 25");
        assertThat(projects).contains("flsp 实时测试项目");
    }

    // 【注解】@Test：验证下游访客微服务不可达时，面试邀约分支会温和降级为候选人邮箱直连指引。
    @Test
    // 【注解】@DisplayName：在测试报告中清楚描述本用例用于验收下游访客微服务离线时的优雅邮箱直连降级策略。
    @DisplayName("访客服务离线时提交面试邀约应优雅降级为邮箱指引")
    void shouldFallbackWhenVisitorServiceOffline() {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));
        when(visitorHttpClient.submitMessage(any())).thenThrow(new RuntimeException("Service unavailable"));

        TwinChatResponseDto response = twinChatService.chat(new TwinChatRequest("我想发送面试邀约"));

        assertThat(response.degraded()).isTrue();
        assertThat(response.toolsUsed()).containsExactly(
                TwinKnowledgeService.TOOL_LIVE_RESUME,
                TwinChatService.TOOL_INVITE_DEGRADED
        );
        assertThat(response.answer()).contains("hello@eneisyou.me");
    }

    private ResumeBundleDto sampleBundle() {
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Java 25 + Flutter",
                "Tokyo", "hello@eneisyou.me", "https://github.com/eneisyou/flsp",
                "assets/models/avatar.glb", true
        );
        ExperienceDto exp = new ExperienceDto(
                1L, "2024 - 至今", "Cloud Labs", "Staff Engineer", "cloud",
                List.of("主导虚拟线程与 Spring 7 原生韧性升级"), "orbit_left", 1
        );
        SkillDto skill = new SkillDto(1L, "Backend", "Java 25", 95, "Virtual Threads & Spring Boot 4", 1);
        ProjectDto project = new ProjectDto(
                1L, "flsp-live", "flsp 实时测试项目", "Subtitle", "全栈",
                "来自实时服务的项目简介", "详细内容", null, List.of("Java 25", "Flutter"),
                null, null, true, 1
        );
        return new ResumeBundleDto(profile, List.of(exp), List.of(skill), List.of(project));
    }
}
