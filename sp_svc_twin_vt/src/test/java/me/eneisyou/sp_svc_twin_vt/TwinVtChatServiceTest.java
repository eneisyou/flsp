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
 * 【文件定位】数字分身纯 Mockito 单元测试（sp_svc_twin_vt/.../TwinVtChatServiceTest.java）
 * <p>
 * - 所属层级：后端快速单元测试层（不启动 Spring 容器，毫秒级执行）。
 * - 【作用与原理】
 *   直接通过构造器手工组装被测服务与替身对象，快速验证 5 条核心业务路径：
 *   1. 在线问答并在 Java 25 {@link ScopedValue} 作用域中将 {@code traceId} 无参数写入 {@link TwinSessionManager} 快照；
 *   2. 开启 Redis 时通过 {@link StringRedisTemplate} + Jackson 3 {@link JsonMapper} 写入规范键 {@code twin:session:<id>}、JSON（含 {@code lastTraceId}）及 30 分钟过期时间；
 *   3. 识别面试邀约意图时调用 {@link VisitorHttpClient} 提交记录；
 *   4. Spring AI 2.0 {@link TwinResumeAiTools} 工具方法输出正确的简历摘要与关键词项目检索结果；
 *   5. 访客微服务不可达时面试邀约平滑降级为候选人邮箱指引。
 * - 【对比学习】
 *   本类专注纯业务规则、{@code ScopedValue} 读写与 JSON 序列化正确性；
 *   同目录下的 {@link TwinVtResilienceIntegrationTest} 则负责启动完整 Spring Boot 4 容器，
 *   实证检验 Spring 7 {@code @Retryable}、Resilience4j {@code @CircuitBreaker} 真实代理切面联动以及 MockMvc 端到端链路。
 */
// 【注解】@ExtendWith(MockitoExtension.class)（来自 JUnit 5 + Mockito）：启用 Mockito 扩展，
//   自动为标注 `@Mock` 的字段创建替身对象，并在用例结束时检查是否存在未使用的冗余打桩。
@ExtendWith(MockitoExtension.class)
class TwinVtChatServiceTest {

    // =========================================================================
    // 【分区】Mockito 替身对象与被测服务实例初始化
    // =========================================================================

    // 【注解】@Mock（来自 Mockito）：为简历微服务 HTTP 客户端生成替身对象，使单元测试完全不依赖外部 8081 端口。
    @Mock
    private ResumeHttpClient resumeHttpClient;

    // 【注解】@Mock（来自 Mockito）：为访客微服务 HTTP 客户端生成替身对象，方便精准模拟邀约成功和离线异常。
    @Mock
    private VisitorHttpClient visitorHttpClient;

    private TwinKnowledgeService knowledgeService;
    private TwinSessionManager sessionManager;
    private TwinResumeAiTools resumeAiTools;
    private TwinChatService twinChatService;

    // 【注解】@BeforeEach（来自 JUnit 5）：在每个 `@Test` 方法执行前重新构造干净的被测对象图，保证用例之间彻底隔离。
    @BeforeEach
    void setUp() {
        knowledgeService = new TwinKnowledgeService(resumeHttpClient);
        sessionManager = new TwinSessionManager(null, false);
        resumeAiTools = new TwinResumeAiTools(knowledgeService, visitorHttpClient);
        twinChatService = new TwinChatService(knowledgeService, visitorHttpClient, sessionManager, resumeAiTools, null);
    }

    // =========================================================================
    // 【分区】核心业务逻辑、ScopedValue 与 Redis JSON 序列化单元测试用例
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记当前方法为可执行测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中展示清晰的中文标题，说明本用例验证在线问答与 ScopedValue 链路记录。
    @DisplayName("在线模式应拉取实时简历作答，并通过 JDK 25 ScopedValue 将 traceId 写入会话快照")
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

    // 【注解】@Test（来自 JUnit 5）：验证启用 Redis 时 `TwinSessionManager` 按规范键、Jackson 3 JSON 与 30 分钟 TTL 写入会话。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收 `StringRedisTemplate` 写入规范键、含 `traceId` 的 JSON 与 30 分钟过期时间。
    @DisplayName("开启 Redis 时应通过 StringRedisTemplate 写入规范键、Jackson 3 JSON（含 traceId）与 30 分钟 TTL")
    // 【注解】@SuppressWarnings("unchecked")（来自 JDK）：抑制 Mockito 模拟泛型接口 `ObjectProvider` 和 `ValueOperations` 时的未受检强转编译告警。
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

    // 【注解】@Test（来自 JUnit 5）：验证识别面试邀约意图后会调用 `VisitorHttpClient` 并记录对应工具标识。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收在线模式下跨服务派发面试邀约的正常路径。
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

    // 【注解】@Test（来自 JUnit 5）：验证 Spring AI 2.0 `@Tool` 工具集能返回正确的候选人摘要与关键词匹配项目。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收 Spring AI 2.0 工具集的摘要查询与关键词检索能力。
    @DisplayName("Spring AI 2.0 @Tool 工具集应正确返回结构化简历摘要与关键词项目检索结果")
    void shouldExecuteSpringAiToolsCorrectly() {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));

        String summary = resumeAiTools.queryResumeProfileSummary();
        String projects = resumeAiTools.searchPortfolioProjects("Flutter");

        assertThat(summary).contains("Eneisyou").contains("Java 25");
        assertThat(projects).contains("flsp 实时测试项目");
    }

    // 【注解】@Test（来自 JUnit 5）：验证下游访客微服务不可达时，面试邀约自动降级为候选人邮箱联系指引。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收访客服务离线时的优雅邮箱指引降级分支。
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
