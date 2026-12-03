package me.eneisyou.sp_svc_twin_r4j;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_r4j.ai.TwinResumeAiTools;
import me.eneisyou.sp_svc_twin_r4j.client.ResumeHttpClient;
import me.eneisyou.sp_svc_twin_r4j.client.VisitorHttpClient;
import me.eneisyou.sp_svc_twin_r4j.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionSnapshot;
import me.eneisyou.sp_svc_twin_r4j.service.TwinChatService;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService;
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
 * 【L1 文件定位】{@code sp_svc_twin_r4j} 纯 Mockito 单元测试（零 Spring 容器，毫秒级验证业务编排、Spring AI 工具与 Redis JSON 会话）
 * <p>
 * - 职责：在不启动完整 Spring 上下文的前提下，直接组装 {@link TwinKnowledgeService}、{@link TwinSessionManager}、
 *   {@link TwinResumeAiTools} 与 {@link TwinChatService}，快速验证对话路由、访客邀约降级、Spring AI {@code @Tool}
 *   输出以及 {@code StringRedisTemplate} + Jackson 3 {@code JsonMapper} 的规范键写入与 30 分钟 TTL 续期。
 * - 测试分工说明：
 *   * 本类专注纯业务逻辑与序列化正确性（不经过 AOP 代理，运行极快）；
 *   * 同目录下的 {@link TwinR4jResilienceIntegrationTest} 负责拉起真实 Spring 容器与 Resilience4j 切面，
 *     验证 {@code @Retry}、{@code @CircuitBreaker} 与 {@code @RateLimiter} 的真实代理拦截效果。
 */
// 【注解】@ExtendWith：JUnit 5 扩展注册注解，启用 MockitoExtension 自动初始化下方的 @Mock 字段，并在每个用例结束时检查是否存在冗余无效打桩。
@ExtendWith(MockitoExtension.class)
class TwinR4jChatServiceTest {

    // 【注解】@Mock：为简历微服务声明式客户端接口生成可控 Mockito 替身，使单元测试无需访问真实 8081 端口。
    @Mock
    private ResumeHttpClient resumeHttpClient;

    // 【注解】@Mock：为访客微服务声明式客户端接口生成可控 Mockito 替身，用于精准模拟面试邀约成功与离线故障分支。
    @Mock
    private VisitorHttpClient visitorHttpClient;

    private TwinKnowledgeService knowledgeService;
    private TwinSessionManager sessionManager;
    private TwinResumeAiTools resumeAiTools;
    private TwinChatService twinChatService;

    // 【注解】@BeforeEach：JUnit 5 生命周期钩子注解，在每个测试方法运行前重建一套全新且彼此隔离的业务对象图，杜绝用例间共享内存状态污染。
    @BeforeEach
    void setUp() {
        knowledgeService = new TwinKnowledgeService(resumeHttpClient);
        sessionManager = new TwinSessionManager(null, false);
        resumeAiTools = new TwinResumeAiTools(knowledgeService, visitorHttpClient);
        twinChatService = new TwinChatService(knowledgeService, visitorHttpClient, sessionManager, resumeAiTools, null);
    }

    // 【注解】@Test：标记本方法为 JUnit 5 自动化测试用例，验证在线模式下实时拉取简历回答项目问题并写入内存会话快照。
    @Test
    // 【注解】@DisplayName：为本测试方法提供直观的中文验收说明，便于在 Gradle 测试报告与 CI 面板中一目了然地定位测试语义。
    @DisplayName("在线模式应拉取实时简历回答项目问题，并将轮次写入会话管理器")
    void shouldAnswerInLiveModeAndRecordSession() {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));

        TwinChatResponseDto response = twinChatService.chat(
                new TwinChatRequest("介绍一下你的代表项目", "HR Bob", "Tech Co", "bob@tech.co")
        );

        assertThat(response.degraded()).isFalse();
        assertThat(response.toolsUsed()).containsExactly(TwinKnowledgeService.TOOL_LIVE_RESUME);
        assertThat(response.answer()).contains("flsp 实时测试项目");
        assertThat(sessionManager.findById("bob@tech.co"))
                .isPresent()
                .get()
                .extracting(TwinSessionSnapshot::turnCount)
                .isEqualTo(1);
    }

    // 【注解】@Test：验证开启 Redis 开关时 TwinSessionManager 严格使用 StringRedisTemplate、规范键前缀 twin:session:、Jackson 3 JSON 与 30 分钟 TTL。
    @Test
    // 【注解】@DisplayName：为本测试方法提供清晰的中文验收标题，方便开发者在测试报告中快速确认 StringRedisTemplate 规范键与 TTL 写入行为。
    @DisplayName("开启 Redis 时应使用 StringRedisTemplate 写入规范键 twin:session:<id>、Jackson 3 JSON 与 30 分钟 TTL")
    // 【注解】@SuppressWarnings：告知 Java 编译器抑制 Mockito 模拟泛型接口 ObjectProvider 与 ValueOperations 时产生的未受检类型转换告警，保持测试编译零噪声。
    @SuppressWarnings("unchecked")
    void shouldPersistJsonWithExplicitKeyAndTtlViaStringRedisTemplate() {
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        JsonMapper jsonMapper = JsonMapper.builder().build();

        when(provider.getIfAvailable()).thenReturn(redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("twin:session:bob@tech.co")).thenReturn(null);

        TwinSessionManager redisSessionManager = new TwinSessionManager(provider, jsonMapper, true);
        TwinSessionSnapshot saved = redisSessionManager.recordTurn("bob@tech.co", "聊聊 Resilience4j", "已配置四件套保护");

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOps).set(eq("twin:session:bob@tech.co"), jsonCaptor.capture(), eq(TwinSessionManager.SESSION_TTL));

        // 反序列化写入 Redis 的 JSON 字符串，确认 Jackson 3 完整保留了不可变 Java 25 Record 的所有字段
        TwinSessionSnapshot restored = jsonMapper.readValue(jsonCaptor.getValue(), TwinSessionSnapshot.class);
        assertThat(saved.turnCount()).isEqualTo(1);
        assertThat(restored.sessionId()).isEqualTo("bob@tech.co");
        assertThat(restored.lastQuestion()).isEqualTo("聊聊 Resilience4j");
        assertThat(restored.turnCount()).isEqualTo(1);
        assertThat(restored.updatedAt()).isNotNull();
    }

    // 【注解】@Test：验证数字分身识别面试邀约意图后，会正确组装请求并通过 VisitorHttpClient 发起跨服务写调用。
    @Test
    // 【注解】@DisplayName：在测试报告中清晰展示本用例验证的是数字分身识别约谈意图后跨服务投递面试邀约的完整主流程。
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

    // 【注解】@Test：验证 Spring AI 2.0 @Tool 工具集方法可直接被调用并返回包含候选人技能与项目亮点的结构化文本。
    @Test
    // 【注解】@DisplayName：标注 Spring AI 2.0 函数调用工具集单元测试名称。
    @DisplayName("Spring AI 2.0 @Tool 工具集应正确返回结构化简历摘要与关键词项目检索结果")
    void shouldExecuteSpringAiToolsCorrectly() {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));

        String summary = resumeAiTools.queryResumeProfileSummary();
        String projects = resumeAiTools.searchPortfolioProjects("Flutter");

        assertThat(summary).contains("Eneisyou").contains("Java 25");
        assertThat(projects).contains("flsp 实时测试项目");
    }

    // 【注解】@Test：验证下游访客服务不可达时，面试邀约分支会平滑降级为候选人邮箱直连指引而不向上抛出 500 错误。
    @Test
    // 【注解】@DisplayName：在测试报告中明确标注本用例负责验收下游访客微服务不可达时的温和邮箱降级兜底体验。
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
                List.of("主导微服务升级"), "orbit_left", 1
        );
        SkillDto skill = new SkillDto(1L, "Backend", "Java 25", 95, "Resilience4j & Spring Boot 4", 1);
        ProjectDto project = new ProjectDto(
                1L, "flsp-live", "flsp 实时测试项目", "Subtitle", "全栈",
                "来自实时服务的项目简介", "详细内容", null, List.of("Java 25", "Flutter"),
                null, null, true, 1
        );
        return new ResumeBundleDto(profile, List.of(exp), List.of(skill), List.of(project));
    }
}
