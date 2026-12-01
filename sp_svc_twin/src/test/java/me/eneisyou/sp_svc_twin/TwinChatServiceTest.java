package me.eneisyou.sp_svc_twin;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin.ai.TwinResumeAiTools;
import me.eneisyou.sp_svc_twin.client.ResumeHttpClient;
import me.eneisyou.sp_svc_twin.client.VisitorHttpClient;
import me.eneisyou.sp_svc_twin.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin.redis.TwinSessionStore;
import me.eneisyou.sp_svc_twin.service.TwinChatService;
import me.eneisyou.sp_svc_twin.service.TwinKnowledgeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 【L1 文件定位】纯 Mockito 单元测试（零 Spring 容器，毫秒级验证编排逻辑、Spring AI {@code @Tool} 与会话记录）
 * <p>
 * - 教学对比：
 *   * 本类使用 {@code @ExtendWith(MockitoExtension.class)} 直接 {@code new} 被测对象，不经过 Spring AOP 代理（极快）；
 *   * 同目录下的 {@link TwinResilienceIntegrationTest} 启动 Spring 容器与真实 Resilience4j AOP 代理，验证 {@code @CircuitBreaker} 自动降级！
 */
// 【注解】@ExtendWith：JUnit 5 扩展模型注解，注册 MockitoExtension 自动初始化 @Mock 字段并在测试结束严格校验无多余桩调用
//   - [取舍] 零 Spring 容器启动开销，毫秒级跑完纯业务逻辑单测（与 TwinResilienceIntegrationTest 的全容器代理测试互补）。
@ExtendWith(MockitoExtension.class)
class TwinChatServiceTest {

    // 【注解】@Mock：Mockito 替身注解，为跨服务 ResumeHttpClient 接口生成可控打桩对象，避免单测发起真实网络请求
    @Mock
    private ResumeHttpClient resumeHttpClient;

    // 【注解】@Mock：为跨服务 VisitorHttpClient 接口生成 Mockito 替身，验证面试邀约调用与异常降级分支
    @Mock
    private VisitorHttpClient visitorHttpClient;

    private TwinKnowledgeService knowledgeService;
    private TwinSessionStore sessionStore;
    private TwinResumeAiTools resumeAiTools;
    private TwinChatService twinChatService;

    // 【注解】@BeforeEach：JUnit 5 生命周期钩子，在每个 @Test 方法运行前重建全新的被测对象图，保证用例间状态 100% 隔离
    @BeforeEach
    void setUp() {
        knowledgeService = new TwinKnowledgeService(resumeHttpClient);
        sessionStore = new TwinSessionStore(null, false);
        resumeAiTools = new TwinResumeAiTools(knowledgeService, visitorHttpClient);
        twinChatService = new TwinChatService(knowledgeService, visitorHttpClient, sessionStore, resumeAiTools, null);
    }

    // 【注解】@Test：JUnit 5 测试方法标识，验证实时知识问答与会话轮次记录
    @Test
    // 【注解】@DisplayName：提供清晰中文测试意图描述，便于测试报告审阅
    @DisplayName("在线模式应拉取实时简历回答项目问题，并将轮次写入会话存储")
    void shouldAnswerInLiveModeAndRecordSession() {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));

        TwinChatResponseDto response = twinChatService.chat(
                new TwinChatRequest("介绍一下你的代表项目", "HR Bob", "Tech Co", "bob@tech.co")
        );

        assertThat(response.degraded()).isFalse();
        assertThat(response.toolsUsed()).containsExactly(TwinKnowledgeService.TOOL_LIVE_RESUME);
        assertThat(response.answer()).contains("flsp 实时测试项目");
        // 验证会话存储已记录第 1 轮对话
        assertThat(sessionStore.findById("bob@tech.co"))
                .isPresent()
                .get()
                .extracting("turnCount")
                .isEqualTo(1);
    }

    // 【注解】@Test：验证识别面试邀约意图后正确通过 VisitorHttpClient 派发跨服务请求
    @Test
    // 【注解】@DisplayName：标注在线面试邀约分发测试用例名称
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

    // 【注解】@Test：验证 Spring AI 2.0 @Tool 方法可直接执行并返回结构化知识文本
    @Test
    // 【注解】@DisplayName：标注 Spring AI 2.0 工具集单元测试名称
    @DisplayName("Spring AI 2.0 @Tool 工具集应正确返回结构化简历摘要与关键词项目检索结果")
    void shouldExecuteSpringAiToolsCorrectly() {
        when(resumeHttpClient.getBundle()).thenReturn(ApiResponse.ok(sampleBundle()));

        String summary = resumeAiTools.queryResumeProfileSummary();
        String projects = resumeAiTools.searchPortfolioProjects("Flutter");

        assertThat(summary).contains("Eneisyou").contains("Java 25");
        assertThat(projects).contains("flsp 实时测试项目");
    }

    // 【注解】@Test：验证下游访客服务不可达时，面试邀约分支优雅降级为直连邮箱引导
    @Test
    // 【注解】@DisplayName：标注访客服务离线降级测试用例名称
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
        SkillDto skill = new SkillDto(1L, "Backend", "Java 25", 95, "Virtual Threads & Spring Boot 4", 1);
        ProjectDto project = new ProjectDto(
                1L, "flsp-live", "flsp 实时测试项目", "Subtitle", "全栈",
                "来自实时服务的项目简介", "详细内容", null, List.of("Java 25", "Flutter"),
                null, null, true, 1
        );
        return new ResumeBundleDto(profile, List.of(exp), List.of(skill), List.of(project));
    }
}
