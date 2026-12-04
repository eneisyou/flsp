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
 * 【文件定位】{@code sp_svc_twin_r4j} 纯 Mockito 单元测试（sp_svc_twin_r4j/.../TwinR4jChatServiceTest.java）
 * <p>
 * - 所属层级：测试金字塔最底层 —— 零 Spring 容器、毫秒级运行的纯业务单元测试。
 * - 【作用与原理】
 *   直接通过构造器手工组装 {@link TwinKnowledgeService}、{@link TwinSessionManager}、{@link TwinResumeAiTools} 和
 *   {@link TwinChatService}，快速验证问答分支路由、面试邀约调用与降级、Spring AI {@code @Tool} 输出，
 *   以及开启 Redis 时 {@code StringRedisTemplate} + Jackson 3 的规范键写入和 30 分钟 TTL 续期。
 * - 【对比学习】
 *   本类不启动 Spring 容器，所以不触发 Resilience4j 的 AOP 切面，专注快速测纯业务逻辑；
 *   同目录下的 {@link TwinR4jResilienceIntegrationTest} 则启动真实 Spring 容器，专门验证断路器、重试和限流代理的真实拦截效果。
 */
// 【注解】@ExtendWith(MockitoExtension.class)（来自 JUnit 5 + Mockito）：启用 Mockito 扩展，自动创建下方 `@Mock` 替身并在用例结束时检查多余打桩。
@ExtendWith(MockitoExtension.class)
class TwinR4jChatServiceTest {

    // 【注解】@Mock（来自 Mockito）：为简历服务客户端接口生成可控测试替身，无需真正启动 8081 端口服务。
    @Mock
    private ResumeHttpClient resumeHttpClient;

    // 【注解】@Mock（来自 Mockito）：为访客服务客户端接口生成可控测试替身，方便模拟邀约成功与访客服务断连。
    @Mock
    private VisitorHttpClient visitorHttpClient;

    private TwinKnowledgeService knowledgeService;
    private TwinSessionManager sessionManager;
    private TwinResumeAiTools resumeAiTools;
    private TwinChatService twinChatService;

    // 【注解】@BeforeEach（来自 JUnit 5）：每条用例运行前重新创建干净的对象实例，避免不同测试之间互相残留内存快照。
    @BeforeEach
    void setUp() {
        knowledgeService = new TwinKnowledgeService(resumeHttpClient);
        sessionManager = new TwinSessionManager(null, false);
        resumeAiTools = new TwinResumeAiTools(knowledgeService, visitorHttpClient);
        twinChatService = new TwinChatService(knowledgeService, visitorHttpClient, sessionManager, resumeAiTools, null);
    }

    // =========================================================================
    // 【分区】对话主流程、Redis JSON 持久化、面试邀约与 Spring AI 工具单测
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记独立测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中用中文说明本用例检查在线问答和会话轮次记录。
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

    // 【注解】@Test（来自 JUnit 5）：验证开启 Redis 后写入的物理键名、JSON 内容和 30 分钟 TTL 是否严格符合规范。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试树中标明本用例验证 `StringRedisTemplate` + Jackson 3 JSON 写入细节。
    @DisplayName("开启 Redis 时应使用 StringRedisTemplate 写入规范键 twin:session:<id>、Jackson 3 JSON 与 30 分钟 TTL")
    // 【注解】@SuppressWarnings("unchecked")（Java 标准注解）：压制 Mockito 模拟泛型接口 `ObjectProvider` 和 `ValueOperations` 时的未检查转换警告。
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

        // 把捕获到的 JSON 文本反序列化回 Java 25 record，确认每个字段都能无损还原
        TwinSessionSnapshot restored = jsonMapper.readValue(jsonCaptor.getValue(), TwinSessionSnapshot.class);
        assertThat(saved.turnCount()).isEqualTo(1);
        assertThat(restored.sessionId()).isEqualTo("bob@tech.co");
        assertThat(restored.lastQuestion()).isEqualTo("聊聊 Resilience4j");
        assertThat(restored.turnCount()).isEqualTo(1);
        assertThat(restored.updatedAt()).isNotNull();
    }

    // 【注解】@Test（来自 JUnit 5）：验证识别面试邀约意图后会调用 `VisitorHttpClient` 并记录工具轨迹。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：中文描述在线代发面试邀约验证场景。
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

    // 【注解】@Test（来自 JUnit 5）：验证 Spring AI 2.0 `@Tool` 方法返回的结构化摘要与关键词过滤结果。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：中文描述 Spring AI `@Tool` 工具集单测。
    @DisplayName("Spring AI 2.0 @Tool 工具集应正确返回结构化简历摘要与关键词项目检索结果")
    void shouldExecuteSpringAiToolsCorrectly() {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));

        String summary = resumeAiTools.queryResumeProfileSummary();
        String projects = resumeAiTools.searchPortfolioProjects("Flutter");

        assertThat(summary).contains("Eneisyou").contains("Java 25");
        assertThat(projects).contains("flsp 实时测试项目");
    }

    // 【注解】@Test（来自 JUnit 5）：验证访客微服务离线时不会抛 500，而是温和引导发邮件。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：中文描述访客服务离线时的邮箱降级兜底测试。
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
