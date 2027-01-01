package me.eneisyou.jaxp.svc_twin_r4j;

// 导入纯 Java 公共契约库中的同进程模块调用接口与本地事件（纯单测中由 Mockito @Mock 生成替身）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi;
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
import me.eneisyou.jaxp.lib_common.event.ResumeUpdatedLocalEvent;
// 导入公共契约库中的不可变 DTO（均定义于 lib_common/.../dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入本模块待测业务类与值对象
import me.eneisyou.jaxp.svc_twin_r4j.ai.TwinResumeAiTools;
import me.eneisyou.jaxp.svc_twin_r4j.dto.TwinChatRequest;
import me.eneisyou.jaxp.svc_twin_r4j.manager.TwinSessionManager;
import me.eneisyou.jaxp.svc_twin_r4j.manager.TwinSessionSnapshot;
import me.eneisyou.jaxp.svc_twin_r4j.service.TwinChatService;
import me.eneisyou.jaxp.svc_twin_r4j.service.TwinKnowledgeService;
// 导入 JUnit 5 注解与扩展接入点
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
// 导入 Mockito 参数捕获器、替身标注与 JUnit 5 扩展
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
// 导入 Spring AI 2.0 ChatClient 接口及链式请求规范类型，用于模拟外部大模型正常回复与超时异常
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClient.CallResponseSpec;
import org.springframework.ai.chat.client.ChatClient.ChatClientRequestSpec;
// 导入 Spring 可选依赖提供器及 Redis 模板接口，用于验证 Redis 写入契约
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
// 导入 Jackson 3 JSON 映射器，用于反序列化校验捕获到的 Redis 明文 JSON
import tools.jackson.databind.json.JsonMapper;

// 导入时长、时间与集合工具
import java.time.Duration;
import java.time.Instant;
import java.util.List;

// 静态导入 AssertJ 流式断言与 Mockito 常用打桩/校验方法
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 【文件定位】Resilience4j 版数字分身纯 Mockito 单元测试（spring/svc_twin_r4j/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jChatServiceTest.java）
 *
 * - 所属层级：后端 PUT 阶段零容器快速单元测试层（不启动 Spring 容器、不拉起 Docker，毫秒级执行）。
 * - 【作用与原理】
 *   直接通过 {@code new} 手工组装 {@link TwinKnowledgeService}、{@link TwinSessionManager}、{@link TwinResumeAiTools} 与 {@link TwinChatService}，
 *   集中验证 5 条核心业务逻辑：
 *   1. [#shouldAnswerInLiveModeAndRecordSession()]：在线拉取实时简历回答项目问题并记录第 1 轮会话；
 *   2. [#shouldPersistJsonWithExplicitKeyAndTtlViaStringRedisTemplate()]：开启 Redis 时通过 {@code StringRedisTemplate} + Jackson 3 写入规范键 {@code twin:session:<id>}、明文 JSON 与 30 分钟 TTL；
 *   3. [#shouldDispatchInterviewInviteInLiveMode()]：识别面试邀约意图并经同进程 {@code VisitorModuleApi} 登记记录；
 *   4. [#shouldExecuteSpringAiToolsCorrectly()]：验证 Spring AI 2.0 {@code @Tool} 工具集的摘要与关键词项目过滤输出；
 *   5. [#shouldFallbackWhenVisitorServiceOffline()]：访客模块异常时面试邀约平滑降级为候选人邮箱联系指引。
 * - 【对比学习】
 *   本类直接 {@code new} 业务对象，不经过 Spring AOP 动态代理，因此不验证 Resilience4j 注解切面；
 *   需要验证真实 {@code @CircuitBreaker}、{@code @Retry} 与 {@code @RateLimiter} 切面拦截效果时，由同目录下的
 *   {@code TwinR4jResilienceIntegrationTest.java} 负责。
 * - 【多对多关联文件】
 *   * 被测源码：{@code service/TwinChatService.java}、{@code service/TwinKnowledgeService.java}、{@code manager/TwinSessionManager.java}、{@code ai/TwinResumeAiTools.java}
 *   * 对照组同类单测：{@code spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtChatServiceTest.java}
 */
// 【注解】@ExtendWith(MockitoExtension.class)（来自 JUnit 5 + Mockito）：
//   作用与效果：启用 Mockito 扩展，自动实例化贴有 @Mock 的字段，并在用例结束时执行严格打桩检查（发现未使用的冗余打桩会直接报错）。
//   等效说明：等价于在 @BeforeEach 中手写 MockitoAnnotations.openMocks(this)，但 @ExtendWith 自动管理资源释放与严格模式校验。
@ExtendWith(MockitoExtension.class)
class TwinR4jChatServiceTest {

    // =========================================================================
    // 【分区】Mockito 跨模块契约替身与手工组装的被测对象字段
    // =========================================================================

    // 【注解】@Mock（来自 Mockito）：为纯 Java 接口 ResumeModuleApi（定义于 lib_common/.../api/ResumeModuleApi.java）生成可控替身。
    @Mock
    private ResumeModuleApi resumeModuleApi;

    // 【注解】@Mock（来自 Mockito）：为纯 Java 接口 VisitorModuleApi（定义于 lib_common/.../api/VisitorModuleApi.java）生成可控替身，便于模拟邀约成功与故障降级。
    @Mock
    private VisitorModuleApi visitorModuleApi;

    // 作用：手工构造的知识源服务实例（无 Spring AOP 代理）
    private TwinKnowledgeService knowledgeService;
    // 作用：默认关闭外部 Redis 的本地内存模式会话管理器实例
    private TwinSessionManager sessionManager;
    // 作用：被测 Spring AI 2.0 工具集实例
    private TwinResumeAiTools resumeAiTools;
    // 作用：被测核心对话编排服务实例（不带外部大模型 ChatClient.Builder，走内置规则引擎）
    private TwinChatService twinChatService;

    // 【注解】@BeforeEach（来自 JUnit 5）：每个 @Test 执行前重建干净的被测对象图，避免不同用例间残留内存快照或会话计数。
    @BeforeEach
    void setUp() {
        // 组装被测知识源服务
        knowledgeService = new TwinKnowledgeService(resumeModuleApi);
        // 组装本地内存模式会话管理器（redisTemplateProvider = null，redisEnabled = false）
        sessionManager = new TwinSessionManager(null, false);
        // 组装被测 Spring AI 工具集
        resumeAiTools = new TwinResumeAiTools(knowledgeService, visitorModuleApi);
        // 组装被测对话编排服务（chatClientBuilderProvider 传 null，测试零密钥确定性知识引擎路径）
        twinChatService = new TwinChatService(knowledgeService, visitorModuleApi, sessionManager, resumeAiTools, null);
    }

    // =========================================================================
    // 【分区】对话主流程、Redis JSON 持久化、面试邀约与 Spring AI 工具单测
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记独立测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收在线模式拉取实时简历并记录首轮会话。
    @DisplayName("在线模式应拉取实时简历回答项目问题，并将轮次写入会话管理器")
    void shouldAnswerInLiveModeAndRecordSession() {
        // 打桩：简历模块返回测试样本简历包
        when(resumeModuleApi.getBundle()).thenReturn(sampleBundle());

        // 发送包含“代表项目”关键词的提问并附带联系方式 "bob@tech.co"
        TwinChatResponseDto response = twinChatService.chat(
                new TwinChatRequest("介绍一下你的代表项目", "HR Bob", "Tech Co", "bob@tech.co")
        );

        // 断言：未降级、工具链仅包含实时简历接口、回答命中项目标题
        assertThat(response.degraded()).isFalse();
        assertThat(response.toolsUsed()).containsExactly(TwinKnowledgeService.TOOL_LIVE_RESUME);
        assertThat(response.answer()).contains("jaxp 实时测试项目");
        // 断言：优先以联系方式 "bob@tech.co" 作为会话键并记录为第 1 轮
        assertThat(sessionManager.findById("bob@tech.co"))
                .isPresent()
                .get()
                .extracting(TwinSessionSnapshot::turnCount)
                .isEqualTo(1);
    }

    // 【注解】@Test（来自 JUnit 5）：验证开启 Redis 后写入的物理键名、Jackson 3 JSON 结构与 30 分钟 TTL。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收 StringRedisTemplate + Jackson 3 JSON 写入契约。
    @DisplayName("开启 Redis 时应使用 StringRedisTemplate 写入规范键 twin:session:<id>、Jackson 3 JSON 与 30 分钟 TTL")
    // 【注解】@SuppressWarnings("unchecked")（来自 JDK）：抑制 Mockito.mock(...) 模拟泛型接口 ObjectProvider 与 ValueOperations 时的未受检转换编译告警。
    @SuppressWarnings("unchecked")
    void shouldPersistJsonWithExplicitKeyAndTtlViaStringRedisTemplate() {
        // 构造 Redis 提供器、模板和值操作器的 Mockito 替身，以及真实 Jackson 3 JsonMapper
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        JsonMapper jsonMapper = JsonMapper.builder().build();

        // 模拟容器提供了 StringRedisTemplate 且当前 Redis 中尚无旧会话键
        when(provider.getIfAvailable()).thenReturn(redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("twin:session:bob@tech.co")).thenReturn(null);

        // 实例化开启外部 Redis 开关的会话管理器并记录第 1 轮问答
        TwinSessionManager redisSessionManager = new TwinSessionManager(provider, jsonMapper, true);
        TwinSessionSnapshot saved = redisSessionManager.recordTurn("bob@tech.co", "聊聊 Resilience4j", "已配置四件套保护");

        // 捕获传入 valueOps.set(...) 的 JSON 实参，并核验键名与 30 分钟 TTL 完全匹配
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOps).set(eq("twin:session:bob@tech.co"), jsonCaptor.capture(), eq(TwinSessionManager.SESSION_TTL));

        // 用真实 Jackson 3 反序列化捕获的明文 JSON，验证 5 个字段均可无损往返还原
        TwinSessionSnapshot restored = jsonMapper.readValue(jsonCaptor.getValue(), TwinSessionSnapshot.class);
        assertThat(saved.turnCount()).isEqualTo(1);
        assertThat(restored.sessionId()).isEqualTo("bob@tech.co");
        assertThat(restored.lastQuestion()).isEqualTo("聊聊 Resilience4j");
        assertThat(restored.turnCount()).isEqualTo(1);
        assertThat(restored.updatedAt()).isNotNull();
    }

    // 【注解】@Test（来自 JUnit 5）：验证识别面试邀约关键词后调用同进程 VisitorModuleApi 登记记录。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收在线代发面试邀约正常路径。
    @DisplayName("在线模式提交面试邀约应调用 VisitorModuleApi 并记录工具链")
    void shouldDispatchInterviewInviteInLiveMode() {
        // 准备实时简历数据，以及访客模块成功入库后返回的 DTO
        when(resumeModuleApi.getBundle()).thenReturn(sampleBundle());
        when(visitorModuleApi.submitMessage(any(), any())).thenReturn(
                new VisitorMessageDto(10L, "HR Alice", "Acme", "Interviewer", "alice@acme.dev",
                        "INTERVIEW_INVITE", "约个面试", false, Instant.now())
        );

        // 发送命中“面试”关键词的对话请求
        TwinChatResponseDto response = twinChatService.chat(
                new TwinChatRequest("想邀请你参加技术面试", "HR Alice", "Acme", "alice@acme.dev")
        );

        // 断言：未降级、工具链依次记录简历读取与邀约提交、回复包含面试官姓名并确实调用了访客模块
        assertThat(response.degraded()).isFalse();
        assertThat(response.toolsUsed()).containsExactly(
                TwinKnowledgeService.TOOL_LIVE_RESUME,
                TwinChatService.TOOL_SUBMIT_INVITE
        );
        assertThat(response.answer()).contains("HR Alice");
        verify(visitorModuleApi).submitMessage(any(), any());
    }

    // 【注解】@Test（来自 JUnit 5）：验证 Spring AI 2.0 @Tool 方法输出符合预期。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收 TwinResumeAiTools 摘要查询与关键词项目检索能力。
    @DisplayName("Spring AI 2.0 @Tool 工具集应正确返回结构化简历摘要与关键词项目检索结果")
    void shouldExecuteSpringAiToolsCorrectly() {
        // 打桩样本简历包
        when(resumeModuleApi.getBundle()).thenReturn(sampleBundle());

        // 直接调用两个只读工具方法
        String summary = resumeAiTools.queryResumeProfileSummary();
        String projects = resumeAiTools.searchPortfolioProjects("React");

        // 断言：摘要包含候选人姓名和主技能，关键词 "React" 命中代表项目标题
        assertThat(summary).contains("Eneisyou").contains("Java 25");
        assertThat(projects).contains("jaxp 实时测试项目");
    }

    // 【注解】@Test（来自 JUnit 5）：验证访客模块不可用时不会抛 500，而是降级返回候选人邮箱联系指引。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收访客域异常时的邮箱降级兜底分支。
    @DisplayName("访客模块异常时提交面试邀约应优雅降级为邮箱指引")
    void shouldFallbackWhenVisitorServiceOffline() {
        // 模拟简历模块正常但访客模块不可达并抛运行时异常
        when(resumeModuleApi.getBundle()).thenReturn(sampleBundle());
        when(visitorModuleApi.submitMessage(any(), any())).thenThrow(new RuntimeException("Service unavailable"));

        // 使用单参便捷构造器发送匿名邀约请求
        TwinChatResponseDto response = twinChatService.chat(new TwinChatRequest("我想发送面试邀约"));

        // 断言：进入降级模式、记录 TOOL_INVITE_DEGRADED、回复引导直接发送邮件至候选人邮箱
        assertThat(response.degraded()).isTrue();
        assertThat(response.toolsUsed()).containsExactly(
                TwinKnowledgeService.TOOL_LIVE_RESUME,
                TwinChatService.TOOL_INVITE_DEGRADED
        );
        assertThat(response.answer()).contains("hello@eneisyou.me");
    }

    // 作用：构造供多个单元测试复用的样本简历聚合包（结构定义见 lib_common/.../dto/ResumeContracts.java）。
    private ResumeBundleDto sampleBundle() {
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Java 25 + React 19",
                "Tokyo", "hello@eneisyou.me", "https://github.com/eneisyou/jaxp",
                "assets/models/avatar.glb", true
        );
        ExperienceDto exp = new ExperienceDto(
                1L, "2024 - 至今", "Cloud Labs", "Staff Engineer", "cloud",
                List.of("主导模块化单体演进"), "orbit_left", 1
        );
        SkillDto skill = new SkillDto(1L, "Backend", "Java 25", 95, "Resilience4j & Spring Boot 4", 1);
        ProjectDto project = new ProjectDto(
                1L, "jaxp-live", "jaxp 实时测试项目", "Subtitle", "全栈",
                "来自实时服务的项目简介", "详细内容", null, List.of("Java 25", "React"),
                null, null, true, 1
        );
        return new ResumeBundleDto(profile, List.of(exp), List.of(skill), List.of(project));
    }

    // =========================================================================
    // 【分区】补充分支覆盖测试（全意图路由、ChatClient 成功/降级、Redis 异常与工具边界）
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：覆盖架构、经历、技能、默认总览与快捷提问分支，以及无联系方式会话键回退。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收内置确定性规则引擎的全部意图路由。
    @DisplayName("确定性规则引擎应覆盖架构、经历、技能、总览与快捷推荐全部意图分支")
    void shouldCoverAllDeterministicChatIntentsAndSuggestions() {
        // 准备实时简历数据供各意图分支拼接回答
        when(resumeModuleApi.getBundle()).thenReturn(sampleBundle());

        // 分别触发架构、工作经历、技能、兜底问候及推荐问题列表分支
        assertThat(twinChatService.chat(new TwinChatRequest("讲讲模块化单体架构")).answer()).contains("jaxp");
        assertThat(twinChatService.chat(new TwinChatRequest("介绍工作经历", "HR", null, null)).answer()).contains("Cloud Labs");
        assertThat(twinChatService.chat(new TwinChatRequest("擅长什么技能")).answer()).contains("Java 25");
        assertThat(twinChatService.chat(new TwinChatRequest("你好呀")).answer()).contains("Eneisyou");
        assertThat(twinChatService.getSuggestions()).hasSize(5);

        // 验证无联系方式时 resolveSessionKey 分别按 visitorName("HR") 与默认键("web-guest")落盘会话
        assertThat(sessionManager.findById("HR")).isPresent();
        assertThat(sessionManager.findById("web-guest")).isPresent();
    }

    // 【注解】@Test（来自 JUnit 5）：覆盖外部 ChatClient 成功回答与抛异常降级两条分支。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收外部大模型优先调用与异常无缝降级规则引擎。
    @DisplayName("存在外部 ChatClient.Builder 时应优先走 Spring AI，异常时自动降级为内置规则引擎")
    // 【注解】@SuppressWarnings("unchecked")（来自 JDK）：抑制 Mockito.mock(ObjectProvider.class) 泛型擦除赋值告警。
    @SuppressWarnings("unchecked")
    void shouldUseChatClientWhenAvailableAndFallbackOnFailure() {
        // 构造 Spring AI 链式调用所需的全部 Mockito 替身对象
        ObjectProvider<ChatClient.Builder> builderProvider = mock(ObjectProvider.class);
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClientRequestSpec reqSpec = mock(ChatClientRequestSpec.class);
        CallResponseSpec callSpec = mock(CallResponseSpec.class);

        // 打桩 fluent builder 链：prompt() -> system() -> user() -> tools() -> call()
        when(builderProvider.getIfAvailable()).thenReturn(builder);
        when(builder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(reqSpec);
        when(reqSpec.system(any(String.class))).thenReturn(reqSpec);
        when(reqSpec.user(any(String.class))).thenReturn(reqSpec);
        when(reqSpec.tools(any(Object.class))).thenReturn(reqSpec);
        when(reqSpec.call()).thenReturn(callSpec);

        TwinChatService aiService = new TwinChatService(
                knowledgeService, visitorModuleApi, sessionManager, resumeAiTools, builderProvider
        );

        // 1. 大模型返回非空白正文时直接采纳并记录 TOOL_SPRING_AI_CHAT
        when(callSpec.content()).thenReturn("这是来自外部大模型的专业回答");
        TwinChatResponseDto okResp = aiService.chat(new TwinChatRequest("任意问题"));
        assertThat(okResp.degraded()).isFalse();
        assertThat(okResp.toolsUsed()).containsExactly(TwinChatService.TOOL_SPRING_AI_CHAT);

        // 2. 大模型抛异常时自动无缝降级为内置确定性知识引擎
        when(resumeModuleApi.getBundle()).thenReturn(sampleBundle());
        when(callSpec.content()).thenThrow(new RuntimeException("LLM timeout"));
        TwinChatResponseDto fallbackResp = aiService.chat(new TwinChatRequest("擅长什么技能"));
        assertThat(fallbackResp.toolsUsed()).containsExactly(TwinKnowledgeService.TOOL_LIVE_RESUME);
        assertThat(fallbackResp.answer()).contains("Java 25");
    }

    // 【注解】@Test（来自 JUnit 5）：覆盖会话长文本截断、多轮递增、Redis 异常降级以及知识源事件清缓存与两级兜底。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收会话截断、Redis 降级、工具边界与知识源兜底。
    @DisplayName("会话管理器、AI 工具与知识源服务应覆盖截断、Redis 降级、事件清缓存与两级兜底分支")
    // 【注解】@SuppressWarnings("unchecked")（来自 JDK）：抑制 mock(ObjectProvider.class) / mock(ValueOperations.class) 泛型擦除告警。
    @SuppressWarnings("unchecked")
    void shouldCoverSessionRedisFallbackToolsAndKnowledgeDegradation() {
        // 1. 会话管理器：空白 sessionId 规范化为 anonymous、超过 120 字符自动截断、第 2 轮 turnCount 递增
        String longAnswer = "A".repeat(150);
        TwinSessionSnapshot t1 = sessionManager.recordTurn("   ", "q1", longAnswer);
        TwinSessionSnapshot t2 = sessionManager.recordTurn("anonymous", "q2", null);
        assertThat(t1.sessionId()).isEqualTo("anonymous");
        assertThat(t1.lastAnswerPreview()).endsWith("...").hasSize(123);
        assertThat(t2.turnCount()).isEqualTo(2);

        // 2. Redis 开启但读写抛出异常时，自动回退本地内存存储而不向调用方报错
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(provider.getIfAvailable()).thenReturn(redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("twin:session:bob")).thenThrow(new RuntimeException("redis down"));
        doThrow(new RuntimeException("redis write down"))
                .when(valueOps).set(any(String.class), any(String.class), any(Duration.class));
        TwinSessionManager brokenRedis = new TwinSessionManager(provider, JsonMapper.builder().build(), true);
        TwinSessionSnapshot savedFallback = brokenRedis.recordTurn("bob", "q", "a");
        assertThat(savedFallback.turnCount()).isEqualTo(1);
        assertThat(brokenRedis.findById("bob")).isPresent();

        // 3. Redis 读取到合法 JSON 时成功反序列化还原会话轮次
        JsonMapper mapper = JsonMapper.builder().build();
        when(valueOps.get("twin:session:alice"))
                .thenReturn(mapper.writeValueAsString(new TwinSessionSnapshot("alice", "hi", "hello", 3, Instant.now())));
        assertThat(brokenRedis.findById("alice")).isPresent().get()
                .extracting(TwinSessionSnapshot::turnCount).isEqualTo(3);

        // 4. TwinResumeAiTools：null 关键词列出全部、未命中提示语、submitInterviewInvite 登记回执
        when(resumeModuleApi.getBundle()).thenReturn(sampleBundle());
        assertThat(resumeAiTools.searchPortfolioProjects(null)).contains("jaxp 实时测试项目");
        assertThat(resumeAiTools.searchPortfolioProjects("nonexistent-xyz")).contains("未检索到");
        when(visitorModuleApi.submitMessage(any(), any())).thenReturn(
                new VisitorMessageDto(1L, "HR", "Co", "Interviewer", "hr@co.dev", "INTERVIEW_INVITE", "约面试", false, Instant.now())
        );
        assertThat(resumeAiTools.submitInterviewInvite("HR", "Co", "hr@co.dev", "约面试")).contains("已成功");

        // 5. TwinKnowledgeService：先清空前面工具检索写入的内存快照，再依次验证静态兜底、内存快照兜底与收到变更事件后回退静态兜底
        knowledgeService.evictCache();
        TwinKnowledgeService.KnowledgeSnapshot staticSnap = knowledgeService.fallbackResumeBundle(null);
        assertThat(staticSnap.degraded()).isTrue();
        assertThat(staticSnap.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);

        knowledgeService.loadResumeBundle();
        TwinKnowledgeService.KnowledgeSnapshot cachedSnap = knowledgeService.fallbackResumeBundle(new RuntimeException("db down"));
        assertThat(cachedSnap.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_CACHE);

        knowledgeService.onResumeUpdated(ResumeUpdatedLocalEvent.of("svc_resume_jpa", "test"));
        assertThat(knowledgeService.fallbackResumeBundle(new RuntimeException("db down")).toolUsed())
                .isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);

        // 6. 简历模块返回 null 时主动抛出 IllegalStateException 以触发重试/熔断保护
        when(resumeModuleApi.getBundle()).thenReturn(null);
        assertThatThrownBy(knowledgeService::loadResumeBundle)
                .isInstanceOf(IllegalStateException.class);
    }
}
