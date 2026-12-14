package me.eneisyou.sp_svc_twin_r4j;

// 导入纯 Java 公共契约库中的同进程模块调用接口（纯单测中由 Mockito @Mock 生成替身）
import me.eneisyou.ja_lib_common.api.ResumeModuleApi;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi;
// 导入公共契约库中的不可变 DTO（均定义于 ja_lib_common/.../dto/ResumeContracts.java）
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入本模块待测业务类与值对象
import me.eneisyou.sp_svc_twin_r4j.ai.TwinResumeAiTools;
import me.eneisyou.sp_svc_twin_r4j.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionSnapshot;
import me.eneisyou.sp_svc_twin_r4j.service.TwinChatService;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService;
// 导入 JUnit 5 注解与扩展接入点
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
// 导入 Mockito 参数捕获器、替身标注与 JUnit 5 扩展
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
// 导入 Spring 可选依赖提供器及 Redis 模板接口，用于验证 Redis 写入契约
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
// 导入 Jackson 3 JSON 映射器，用于反序列化校验捕获到的 Redis 明文 JSON
import tools.jackson.databind.json.JsonMapper;

// 导入时间与集合工具
import java.time.Instant;
import java.util.List;

// 静态导入 AssertJ 流式断言与 Mockito 常用打桩/校验方法
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/// 【文件定位】Resilience4j 版数字分身纯 Mockito 单元测试（sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jChatServiceTest.java）
///
/// - 所属层级：后端 PUT 阶段零容器快速单元测试层（不启动 Spring 容器、不拉起 Docker，毫秒级执行）。
/// - 【作用与原理】
///   直接通过 `new` 手工组装 [TwinKnowledgeService]、[TwinSessionManager]、[TwinResumeAiTools] 与 [TwinChatService]，
///   集中验证 5 条核心业务逻辑：
///   1. [#shouldAnswerInLiveModeAndRecordSession()]：在线拉取实时简历回答项目问题并记录第 1 轮会话；
///   2. [#shouldPersistJsonWithExplicitKeyAndTtlViaStringRedisTemplate()]：开启 Redis 时通过 `StringRedisTemplate` + Jackson 3 写入规范键 `twin:session:<id>`、明文 JSON 与 30 分钟 TTL；
///   3. [#shouldDispatchInterviewInviteInLiveMode()]：识别面试邀约意图并经同进程 `VisitorModuleApi` 登记记录；
///   4. [#shouldExecuteSpringAiToolsCorrectly()]：验证 Spring AI 2.0 `@Tool` 工具集的摘要与关键词项目过滤输出；
///   5. [#shouldFallbackWhenVisitorServiceOffline()]：访客模块异常时面试邀约平滑降级为候选人邮箱联系指引。
/// - 【对比学习】
///   本类直接 `new` 业务对象，不经过 Spring AOP 动态代理，因此不验证 Resilience4j 注解切面；
///   需要验证真实 `@CircuitBreaker`、`@Retry` 与 `@RateLimiter` 切面拦截效果时，由同目录下的
///   `TwinR4jResilienceIntegrationTest.java` 负责。
/// - 【多对多关联文件】
///   * 被测源码：`service/TwinChatService.java`、`service/TwinKnowledgeService.java`、`manager/TwinSessionManager.java`、`ai/TwinResumeAiTools.java`
///   * 对照组同类单测：`sp_svc_twin_vt/src/test/java/me/eneisyou/sp_svc_twin_vt/TwinVtChatServiceTest.java`
// 【注解】@ExtendWith(MockitoExtension.class)（来自 JUnit 5 + Mockito）：
//   作用与效果：启用 Mockito 扩展，自动实例化贴有 @Mock 的字段，并在用例结束时执行严格打桩检查（发现未使用的冗余打桩会直接报错）。
//   等效说明：等价于在 @BeforeEach 中手写 MockitoAnnotations.openMocks(this)，但 @ExtendWith 自动管理资源释放与严格模式校验。
@ExtendWith(MockitoExtension.class)
class TwinR4jChatServiceTest {

    // =========================================================================
    // 【分区】Mockito 跨模块契约替身与手工组装的被测对象字段
    // =========================================================================

    // 【注解】@Mock（来自 Mockito）：为纯 Java 接口 ResumeModuleApi（定义于 ja_lib_common/.../api/ResumeModuleApi.java）生成可控替身。
    @Mock
    private ResumeModuleApi resumeModuleApi;

    // 【注解】@Mock（来自 Mockito）：为纯 Java 接口 VisitorModuleApi（定义于 ja_lib_common/.../api/VisitorModuleApi.java）生成可控替身，便于模拟邀约成功与故障降级。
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
        assertThat(response.answer()).contains("flsp 实时测试项目");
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
        String projects = resumeAiTools.searchPortfolioProjects("Flutter");

        // 断言：摘要包含候选人姓名和主技能，关键词 "Flutter" 命中代表项目标题
        assertThat(summary).contains("Eneisyou").contains("Java 25");
        assertThat(projects).contains("flsp 实时测试项目");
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

    // 作用：构造供多个单元测试复用的样本简历聚合包（结构定义见 ja_lib_common/.../dto/ResumeContracts.java）。
    private ResumeBundleDto sampleBundle() {
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Java 25 + Flutter",
                "Tokyo", "hello@eneisyou.me", "https://github.com/eneisyou/flsp",
                "assets/models/avatar.glb", true
        );
        ExperienceDto exp = new ExperienceDto(
                1L, "2024 - 至今", "Cloud Labs", "Staff Engineer", "cloud",
                List.of("主导模块化单体演进"), "orbit_left", 1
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
