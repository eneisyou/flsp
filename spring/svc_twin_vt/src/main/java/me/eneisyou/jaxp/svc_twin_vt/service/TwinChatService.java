package me.eneisyou.jaxp.svc_twin_vt.service;

// 导入 Lombok 日志注解，编译期自动生成 SLF4J log 字段
import lombok.extern.slf4j.Slf4j;
// 导入公共契约库中的审计日志注解（定义于 lib_common/.../annotation/AuditLog.java，由 spring/lib_config/.../aspect/AuditAspect.java 切面拦截）
import me.eneisyou.jaxp.lib_common.annotation.AuditLog;
// 导入同进程访客域调用接口与提交指令（定义于 lib_common/.../api/VisitorModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi.SubmitVisitorMessageCommand;
// 导入简历与数字分身跨模块不可变 DTO（均定义于 lib_common/.../dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.TwinChatResponseDto;
// 导入本模块的 Spring AI 2.0 工具集，在接入真实大模型时挂载给 ChatClient
import me.eneisyou.jaxp.svc_twin_vt.ai.TwinResumeAiTools;
// 导入 Java 25 ScopedValue 请求追踪上下文，用于读取 TwinController 绑定的 traceId
import me.eneisyou.jaxp.svc_twin_vt.context.TwinTraceContext;
// 导入本模块对话请求入参 DTO
import me.eneisyou.jaxp.svc_twin_vt.dto.TwinChatRequest;
// 导入本模块 Redis 会话持久化管理器
import me.eneisyou.jaxp.svc_twin_vt.manager.TwinSessionManager;
// 导入本模块知识源返回的简历与降级状态封装 record
import me.eneisyou.jaxp.svc_twin_vt.service.TwinKnowledgeService.KnowledgeSnapshot;
// 导入 Spring AI 2.0 声明式大模型调用客户端
import org.springframework.ai.chat.client.ChatClient;
// 导入 Spring 可选依赖提供器，使未配置大模型密钥与 Starter 的环境仍能正常启动并走内置确定性规则引擎
import org.springframework.beans.factory.ObjectProvider;
// 导入 Spring Framework 7 内置并发上限控制注解（由 config/TwinResilienceConfig.java 的 @EnableResilientMethods 激活）
import org.springframework.resilience.annotation.ConcurrencyLimit;
// 导入 Spring 业务层组件注解，注册单例 Bean 并使 AOP 代理生效
import org.springframework.stereotype.Service;

// 导入集合、地区规则与 Stream 拼接工具类
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 【文件定位】Java 25 虚拟线程路线数字分身核心对话编排服务（spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinChatService.java）
 *
 * - 所属层级：后端 AI 数字分身域（虚拟线程路线）-&gt; 核心业务服务层（{@code service/}）。
 * - 【作用与原理】
 *   负责在单次对话请求中串联 4 个核心步骤：
 *   1. <b>并发上限控制</b>：在 [#chat(TwinChatRequest)] 上通过 Spring Framework 7 原生 {@code @ConcurrencyLimit(16)}
 *      （由 {@code config/TwinResilienceConfig.java} 激活），限制同一时刻最多 16 个虚拟线程进入大模型调用与下游核心 I/O；
 *      超出 16 的虚拟线程会自动挂起排队而不占用操作系统平台线程，防止突发高并发打满外部大模型配额或共享连接池；
 *   2. <b>读取 [ScopedValue] 追踪号</b>：调用 {@link TwinTraceContext#currentTraceId()} 获取 {@code TwinController#chat} 绑定的只读 {@code traceId}，
 *      统一串联本服务的调试日志、告警日志与 {@code TwinSessionManager} 写入 Redis 的会话快照；
 *   3. <b>双模式问答编排</b>：
 *      - <b>模式 1（外部真实大模型）</b>：若容器中存在 {@code ChatClient.Builder} Bean，则优先交由 Spring AI 2.0 携带 {@link TwinResumeAiTools} 作答；
 *        若大模型返回空白或抛异常，自动降级进入模式 2；
 *      - <b>模式 2（零密钥确定性规则引擎）</b>：调用受外层断路器与内层重试保护的 {@link TwinKnowledgeService#loadResumeBundle()} 读取简历数据，
 *        按固定优先级匹配关键词（面试邀约 → 架构 → 经历 → 技能 → 项目 → 默认总览）生成中文回答；
 *        命中面试邀约意图时，经同进程 {@link VisitorModuleApi} 登记邀约，失败则平滑降级为候选人邮箱指引；
 *   4. <b>短期会话落盘</b>：调用 {@link TwinSessionManager#recordTurn} 递增对话轮次、记录 {@code lastTraceId} 并续期 30 分钟 TTL。
 * - 【对比学习】
 *   对照组 {@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java} 在 {@code #chat} 入口使用 Resilience4j 的
 *   {@code @RateLimiter(name = "twinChat")} + {@code @Bulkhead(name = "twinChat", type = SEMAPHORE)} 配合显式降级方法 {@code rateLimitedChatFallback}；
 *   本模块改用 Spring Framework 7 零额外依赖的 {@code @ConcurrencyLimit(16)}，在虚拟线程模型下直接以轻量阻塞排队方式限流并发数。
 * - 【多对多关联文件】
 *   * 上游入口：{@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/controller/TwinController.java}（在 {@code ScopedValue} 作用域内调用 {@code chat()}，并暴露 {@code getSuggestions()}）
 *   * 切面与开关依赖：
 *     - {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java}（拦截 {@code @AuditLog}）
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/config/TwinResilienceConfig.java}（激活 {@code @ConcurrencyLimit}）
 *   * 下游协作组件：
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java}
 *     - {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java}（通过 {@code VisitorModuleApi} 调用）
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/manager/TwinSessionManager.java}
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/ai/TwinResumeAiTools.java}
 */
// 【注解】@Slf4j（来自 Lombok）：
//   作用与效果：编译期自动生成静态日志字段 log，用于记录虚拟线程执行状态、大模型失败降级与访客邀约降级日志。
//   等效说明：与手写 SLF4J LoggerFactory.getLogger(TwinChatService.class) 完全等效。
@Slf4j
// 【注解】@Service（来自 Spring Framework）：
//   作用与效果：将本类注册为业务层单例 Bean，由 Spring 生成动态代理以激活 @AuditLog（AspectJ 切面）与 @ConcurrencyLimit（Spring 7 后置处理器）。
//   等效说明：功能上与 @Component 等效，但按分层规范业务编排类统一标注 @Service。
@Service
public class TwinChatService {

    // =========================================================================
    // 【分区】响应 toolsUsed 标识常量与构造器注入依赖字段
    // =========================================================================

    // 作用：标识本次问答成功经同进程 VisitorModuleApi 登记了面试邀约，写入 TwinChatResponseDto.toolsUsed
    public static final String TOOL_SUBMIT_INVITE = "visitor_module_api.submit_invite";
    // 作用：标识本次问答尝试提交面试邀约失败并已降级为邮箱联系指引，写入 TwinChatResponseDto.toolsUsed
    public static final String TOOL_INVITE_DEGRADED = "visitor_invite_degraded";
    // 作用：标识本次问答由外部真实 Spring AI 2.0 ChatClient 结合 @Tool 函数调用生成
    public static final String TOOL_SPRING_AI_CHAT = "spring_ai.chat_client.tools";

    // 作用：受外层断路器与内层 Spring 7 重试保护的简历知识源代理 Bean（定义于 service/TwinKnowledgeService.java）
    private final TwinKnowledgeService knowledgeService;
    // 作用：同进程访客业务模块公开契约 Bean（定义于 lib_common/.../api/VisitorModuleApi.java，生产注入 svc_visitor_mybatis 实现）
    private final VisitorModuleApi visitorModuleApi;
    // 作用：短期会话持久化管理器 Bean（定义于 manager/TwinSessionManager.java）
    private final TwinSessionManager sessionManager;
    // 作用：Spring AI 2.0 函数调用工具集 Bean（定义于 ai/TwinResumeAiTools.java）
    private final TwinResumeAiTools resumeAiTools;
    // 作用：可选大模型 ChatClient.Builder 延迟提供器；仅当运行环境额外装配了 Gemini/OpenAI 等大模型 Starter 时提供实例，否则返回 null 走内置规则引擎
    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;

    /**
     * 【作用与原理】本类唯一构造器，Spring 容器启动时自动推断并使用本构造器完成全部 5 个协作 Bean 的依赖注入（单构造器无需显式写 {@code @Autowired}）。
     *
     * @param knowledgeService          本模块受断路器与重试保护的简历知识源服务（定义于 {@code service/TwinKnowledgeService.java}）
     * @param visitorModuleApi          同进程访客域契约接口实现（定义于 {@code lib_common/.../api/VisitorModuleApi.java}，生产对应 {@code spring/svc_visitor_mybatis/.../VisitorService.java}）
     * @param sessionManager            Redis 会话持久化与本地内存降级管理器（定义于 {@code manager/TwinSessionManager.java}）
     * @param resumeAiTools             Spring AI 2.0 {@code @Tool} 工具集（定义于 {@code ai/TwinResumeAiTools.java}）
     * @param chatClientBuilderProvider 可选的大模型 {@code ChatClient.Builder} 提供器（未接入外部模型或单元测试中可返回 {@code null} 或直接传 {@code null}）
     */
    public TwinChatService(
            // 参数含义：受混合容错保护的简历知识源服务 Bean，来自 service/TwinKnowledgeService.java
            TwinKnowledgeService knowledgeService,
            // 参数含义：同进程访客业务模块公开契约 Bean，来自 lib_common/.../api/VisitorModuleApi.java
            VisitorModuleApi visitorModuleApi,
            // 参数含义：会话持久化管理器 Bean，来自 manager/TwinSessionManager.java
            TwinSessionManager sessionManager,
            // 参数含义：Spring AI 2.0 函数调用工具集 Bean，来自 ai/TwinResumeAiTools.java
            TwinResumeAiTools resumeAiTools,
            // 参数含义：可选的 Spring AI ChatClient.Builder 延迟提供器（允许为 null，避免无大模型密钥时无法启动）
            ObjectProvider<ChatClient.Builder> chatClientBuilderProvider
    ) {
        // 绑定简历知识源服务引用
        this.knowledgeService = knowledgeService;
        // 绑定同进程访客契约接口引用
        this.visitorModuleApi = visitorModuleApi;
        // 绑定 Redis 会话管理器引用
        this.sessionManager = sessionManager;
        // 绑定大模型工具集引用
        this.resumeAiTools = resumeAiTools;
        // 绑定可选大模型构造器提供器引用
        this.chatClientBuilderProvider = chatClientBuilderProvider;
    }

    // =========================================================================
    // 【分区】主对话编排入口与前端快捷推荐提问列表
    // =========================================================================

    /**
     * 【作用与原理】在审计日志切面与 Spring 7 {@code @ConcurrencyLimit(16)} 并发上限保护下完成一次完整数字分身问答，
     * 优先尝试外部 Spring AI 大模型，不可用时自动切入内置确定性知识引擎，并将本轮问答连同 {@code ScopedValue} {@code traceId} 写入会话快照。
     *
     * @param request 已通过 {@code @Valid} 校验的对话请求入参（定义于 {@code dto/TwinChatRequest.java}，由 {@code controller/TwinController.java#chat} 在 {@code ScopedValue} 作用域内传入）
     * @return 包含中文回答正文、实际调用的工具列表与是否降级标志的 {@link TwinChatResponseDto}（定义于 {@code lib_common/.../dto/ResumeContracts.java}）
     */
    // 【注解】@AuditLog（来自纯 Java 公共库 lib_common/.../annotation/AuditLog.java）：
    //   作用与效果：被 spring/lib_config/.../aspect/AuditAspect.java 的 @Around 环绕切面自动拦截，统一打印模块名 "twin"、动作名、耗时（毫秒）及成功/异常状态。
    //   等效说明：等价于在方法首尾手写 System.nanoTime() 计时与 try/finally 结构化审计日志；使用声明式注解避免业务方法被横切日志代码污染。
    @AuditLog(module = "twin", action = "数字分身对话处理")
    // 【注解】@ConcurrencyLimit(16)（来自 Spring Framework 7，由 config/TwinResilienceConfig.java 的 @EnableResilientMethods 激活）：
    //   作用与效果：底层由 ConcurrencyLimitBeanPostProcessor 持有一个并发数为 16 的许可拦截器，同一时刻最多允许 16 个调用同时进入本方法，
    //   超出上限的并发虚拟线程会挂起等待空出许可，既防止压垮外部大模型配额或共享池，又不会白白占着操作系统平台线程。
    //   等效说明：功能目标接近对照组 svc_twin_r4j 中的 Resilience4j @Bulkhead(type = SEMAPHORE, max-concurrent-calls = 16)；
    //   区别在于 @ConcurrencyLimit 零外部依赖且默认排队等待，而 Resilience4j @Bulkhead 支持配置 max-wait-duration 超时直接抛 BulkheadFullException 走降级。
    @ConcurrencyLimit(16)
    public TwinChatResponseDto chat(
            // 参数含义：经由 controller/TwinController.java#chat 反序列化并 @Valid 校验后的对话请求 DTO（定义见 dto/TwinChatRequest.java）
            TwinChatRequest request
    ) {
        // 读取当前虚拟线程 ScopedValue 作用域内的追踪号（由 controller/TwinController.java#chat 绑定，未绑定时返回 "local-test"）
        String traceId = TwinTraceContext.currentTraceId();
        // 打印调试级日志，记录当前执行线程是否为 Java 25 虚拟线程（Thread.currentThread().isVirtual()）
        log.debug("[TwinChat][VT][traceId={}] 开始在虚拟线程中处理数字分身对话 isVirtual={}",
                traceId, Thread.currentThread().isVirtual());

        // 模式 1：检查运行环境是否额外引入并配置了真实大模型 Starter（存在 ChatClient.Builder Bean）
        ChatClient.Builder aiBuilder = chatClientBuilderProvider != null
                ? chatClientBuilderProvider.getIfAvailable()
                : null;
        if (aiBuilder != null) {
            try {
                // 构建同步阻塞式 ChatClient（在虚拟线程中等待大模型 HTTP 响应时自动释放载体 OS 线程），并挂载 ai/TwinResumeAiTools.java 供模型按需回调
                String llmAnswer = aiBuilder.build()
                        .prompt()
                        .system("你是资深全栈工程师 Eneisyou 的面试数字分身，请基于工具返回的真实简历数据专业、简洁地回答面试官问题。")
                        .user(request.question())
                        .tools(resumeAiTools)
                        .call()
                        .content();
                // 仅当大模型返回非空白正文时才直接采纳结果并记录会话，否则回落到下方内置确定性规则引擎
                if (llmAnswer != null && !llmAnswer.isBlank()) {
                    sessionManager.recordTurn(resolveSessionKey(request), request.question(), llmAnswer);
                    return new TwinChatResponseDto(llmAnswer, List.of(TOOL_SPRING_AI_CHAT), false);
                }
            } catch (Exception ex) {
                // 外部大模型超时、配额耗尽或密钥失效时，打印带 traceId 的告警并无缝降级到模式 2，不向访客抛 500
                log.warn("[TwinChat][VT][traceId={}] 外部大模型调用失败，自动降级为内置确定性知识引擎 err={}",
                        traceId, ex.getMessage());
            }
        }

        // 模式 2：内置零密钥确定性规则引擎——先通过带断路器与重试保护的知识源获取全量简历与降级标志
        KnowledgeSnapshot snapshot = knowledgeService.loadResumeBundle();
        // 取出本次生效的简历聚合数据（可能是实时数据，也可能是内存快照或静态兜底）
        ResumeBundleDto bundle = snapshot.bundle();
        // 记录本次回答实际经过的工具/数据源链路，便于前端调试展示与自动化测试断言
        List<String> toolsUsed = new ArrayList<>();
        toolsUsed.add(snapshot.toolUsed());
        // 初始化整体降级标志（后续若面试邀约提交也失败，会进行逻辑或合并）
        boolean degraded = snapshot.degraded();

        // 将提问统一按 Locale.ROOT 转小写，确保英文关键词大小写不敏感匹配稳定一致
        String normalized = request.question().toLowerCase(Locale.ROOT);
        String answer;

        // 按固定业务优先级路由意图：优先识别写操作（面试邀约），其次匹配各只读简历主题，均未命中时返回候选人总览
        if (containsAny(normalized, "面试", "邀约", "约谈", "interview", "invite", "offer", "聊聊")) {
            // 命中面试邀约意图：通过同进程 VisitorModuleApi 登记邀约，失败时平滑降级为邮箱联系指引
            InviteOutcome outcome = dispatchInterviewInvite(request, bundle.profile(), traceId);
            toolsUsed.add(outcome.toolName());
            degraded = degraded || outcome.degraded();
            answer = outcome.answer();
        } else if (containsAny(normalized, "架构", "模块化单体", "单体", "微服务", "monorepo", "graalvm", "serverless", "liquibase", "cloudevents", "pubsub", "eventbridge", "architecture")) {
            // 命中架构咨询意图：输出 jaxp 双静态模块化单体架构与精选项目说明
            answer = formatArchitectureAnswer(bundle);
        } else if (containsAny(normalized, "经历", "履历", "工作", "背景", "experience", "career", "timeline")) {
            // 命中工作履历意图：输出全部成长与工作时间线
            answer = formatExperienceAnswer(bundle);
        } else if (containsAny(normalized, "技能", "技术栈", "擅长", "skill", "java", "spring", "react", "dart")) {
            // 命中技术栈意图：输出按分类整理的技能熟练度清单
            answer = formatSkillAnswer(bundle);
        } else if (containsAny(normalized, "项目", "作品", "案例", "project", "portfolio")) {
            // 命中作品集意图：输出代表性项目列表与技术标签
            answer = formatProjectAnswer(bundle);
        } else {
            // 默认兜底分支：输出候选人基础总览并引导可继续提问的主题方向
            answer = formatOverviewAnswer(bundle);
        }

        // 若本轮回答中任一环节（简历读取或访客邀约提交）发生了降级，在末尾附加显式透明提示
        if (degraded) {
            answer += "\n\n（注：当前部分后端模块处于降级兜底模式，以上回答基于高可用缓存通道生成。）";
        }

        // 将本轮会话快照写入 Redis（或降级写入本地内存表）；manager/TwinSessionManager.java 内部会自动读取 ScopedValue traceId
        sessionManager.recordTurn(resolveSessionKey(request), request.question(), answer);
        // 返回不可变工具链列表与最终回答给 controller/TwinController.java#chat 包装为 ApiResponse
        return new TwinChatResponseDto(answer, List.copyOf(toolsUsed), degraded);
    }

    /**
     * 【作用与原理】返回前端数字分身聊天抽屉首屏展示的 5 条快捷推荐提问文案，
     * 返回内容与对照组 {@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java#getSuggestions} 保持 100% 一致。
     *
     * @return 不可变快捷提问字符串列表，供 {@code controller/TwinController.java#suggestions} 直接返回给前端
     */
    public List<String> getSuggestions() {
        // 返回固定 5 条覆盖履历、技能、架构、项目与面试邀约 5 大分支的引导提问
        return List.of(
                "介绍一下核心工作经历与技术背景",
                "你最擅长的 Java 25 / Spring Boot 4 和 React 技能有哪些？",
                "详细讲讲 jaxp 双栈 Monorepo 的模块化单体架构设计",
                "有哪些值得关注的代表性开源或全栈项目？",
                "我想发起一场 30 分钟的后端/全栈技术面试邀约"
        );
    }

    // =========================================================================
    // 【分区】内部辅助方法（会话键提取、面试邀约派发与多主题回答格式化）
    // =========================================================================

    // 作用：计算访客会话标识键后缀（同时复用作 Redis 会话键后缀及访客模块限流 clientKey），
    // 优先级：非空联系方式 contact > 非空访客姓名 visitorName > 默认匿名标识 "web-guest"。
    private String resolveSessionKey(
            // 参数含义：本轮对话请求入参 DTO，定义于 dto/TwinChatRequest.java
            TwinChatRequest request
    ) {
        // 优先使用联系方式（如邮箱），因为其在同一面试官多次访问时最唯一且稳定
        if (request.contact() != null && !request.contact().isBlank()) {
            return request.contact().trim();
        }
        // 未留联系方式时退而使用访客姓名
        if (request.visitorName() != null && !request.visitorName().isBlank()) {
            return request.visitorName().trim();
        }
        // 匿名访客统一归入 "web-guest"
        return "web-guest";
    }

    // 作用：将识别为面试邀约的提问组装为 SubmitVisitorMessageCommand，经同进程 VisitorModuleApi 登记到访客模块；
    // 若访客模块触发限流或数据库异常，不抛错而是返回带候选人邮箱指引的优雅降级结果。
    private InviteOutcome dispatchInterviewInvite(
            // 参数含义：本轮对话请求入参 DTO，用于提取访客姓名、公司、联系方式及原始邀约正文（定义于 dto/TwinChatRequest.java）
            TwinChatRequest request,
            // 参数含义：候选人基础资料 DTO（定义于 lib_common/.../dto/ResumeContracts.java#ProfileDto），用于拼接确认回执与兜底联系邮箱
            ProfileDto profile,
            // 参数含义：当前请求从 ScopedValue 读取的链路追踪号，用于记录降级告警日志
            String traceId
    ) {
        // 对可选的姓名、公司、联系方式提供友好默认文案，确保满足访客模块非空约束
        String visitorName = (request.visitorName() != null && !request.visitorName().isBlank())
                ? request.visitorName().trim() : "数字分身访客";
        String company = (request.company() != null && !request.company().isBlank())
                ? request.company().trim() : "面试官 / 招聘团队";
        String contact = (request.contact() != null && !request.contact().isBlank())
                ? request.contact().trim() : "通过数字分身通道提交";

        // 构造同进程访客提交指令（固定 role = "Interviewer"、messageType = "INTERVIEW_INVITE"）
        SubmitVisitorMessageCommand invite = new SubmitVisitorMessageCommand(
                visitorName, company, "Interviewer", contact, "INTERVIEW_INVITE", request.question()
        );

        try {
            // 同进程直调访客模块契约（生产对应 spring/svc_visitor_mybatis/.../VisitorService#submitMessage），
            // 复用 resolveSessionKey(request) 作为每分钟滑动窗口限流的 clientKey
            visitorModuleApi.submitMessage(invite, resolveSessionKey(request));
            // 登记成功，拼接包含登记人与候选人回联邮箱的确认消息
            String msg = "已通过访客模块为您登记面试邀约（登记人：%s / %s），%s 会尽快通过 %s 与您确认时间。"
                    .formatted(visitorName, company, profile.fullName(),
                            profile.email() != null ? profile.email() : "预留联系方式");
            return new InviteOutcome(msg, TOOL_SUBMIT_INVITE, false);
        } catch (Exception ex) {
            // 访客模块限流拦截或底层异常时，记录带 traceId 告警并优雅降级为候选人直连邮箱指引
            log.warn("[TwinChat][VT][traceId={}] 调用访客模块提交邀约失败，自动降级为邮箱指引 err={}",
                    traceId, ex.getMessage());
            String email = profile.email() != null ? profile.email() : "hello@eneisyou.me";
            String msg = "当前访客邀约服务暂时不可达，您可直接发送邮件至 %s 联系 %s，或稍后在访客面板重新提交。"
                    .formatted(email, profile.fullName());
            return new InviteOutcome(msg, TOOL_INVITE_DEGRADED, true);
        }
    }

    // 作用：将简历中的工作经历列表格式化为多行中文履历时间线回答。
    private String formatExperienceAnswer(
            // 参数含义：全量简历聚合 DTO（定义于 lib_common/.../dto/ResumeContracts.java#ResumeBundleDto）
            ResumeBundleDto bundle
    ) {
        // 逐条格式化每段经历并用换行符拼接
        String lines = bundle.experiences().stream()
                .map(this::formatSingleExperience)
                .collect(Collectors.joining("\n"));
        // 加上候选人姓名引导标题后返回
        return "%s 的核心成长与履历时间线如下：\n%s".formatted(bundle.profile().fullName(), lines);
    }

    // 作用：将单条工作履历记录（含可选亮点列表）排版为一行可读文本。
    private String formatSingleExperience(
            // 参数含义：单条工作履历 DTO（定义于 lib_common/.../dto/ResumeContracts.java#ExperienceDto）
            ExperienceDto exp
    ) {
        // 若亮点列表非空则用中文分号拼接，为空则不附加尾部破折号
        String highlights = exp.highlights() == null || exp.highlights().isEmpty()
                ? "" : " — " + String.join("；", exp.highlights());
        return "- [%s] %s · %s%s".formatted(exp.period(), exp.organization(), exp.role(), highlights);
    }

    // 作用：将简历中的技能列表格式化为带分类与熟练度百分比的多行中文技能栈回答。
    private String formatSkillAnswer(
            // 参数含义：全量简历聚合 DTO（定义于 lib_common/.../dto/ResumeContracts.java#ResumeBundleDto）
            ResumeBundleDto bundle
    ) {
        // 逐条输出 “[分类] 名称（熟练度 X%）：简介”
        String lines = bundle.skills().stream()
                .map(s -> "- [%s] %s（熟练度 %d%%）：%s".formatted(s.category(), s.name(), s.proficiency(), s.summary()))
                .collect(Collectors.joining("\n"));
        return "%s 的核心技术栈覆盖 Java 后端与跨端 React：\n%s".formatted(bundle.profile().fullName(), lines);
    }

    // 作用：将简历中的全部代表项目格式化为多行作品集回答。
    private String formatProjectAnswer(
            // 参数含义：全量简历聚合 DTO（定义于 lib_common/.../dto/ResumeContracts.java#ResumeBundleDto）
            ResumeBundleDto bundle
    ) {
        // 逐条格式化每个项目并用换行符拼接
        String lines = bundle.projects().stream()
                .map(this::formatSingleProject)
                .collect(Collectors.joining("\n"));
        return "以下是精选代表项目作品：\n%s".formatted(lines);
    }

    // 作用：将单个项目记录（标题、分类、可选技术栈标签、摘要）排版为一行可读文本。
    private String formatSingleProject(
            // 参数含义：单个项目作品 DTO（定义于 lib_common/.../dto/ResumeContracts.java#ProjectDto）
            ProjectDto project
    ) {
        // 若项目带技术栈标签列表，则拼成 "[Tech1, Tech2]" 附在分类之后
        String stack = project.techStack() == null || project.techStack().isEmpty()
                ? "" : " [" + String.join(", ", project.techStack()) + "]";
        return "- %s（%s）%s：%s".formatted(project.title(), project.category(), stack, project.summary());
    }

    // 作用：结合实时简历中标记为 highlight 的精选项目，输出 jaxp 双静态模块化单体架构介绍。
    private String formatArchitectureAnswer(
            // 参数含义：全量简历聚合 DTO（定义于 lib_common/.../dto/ResumeContracts.java#ResumeBundleDto）
            ResumeBundleDto bundle
    ) {
        // 筛选出 highlight = true 的重点项目作为架构落地实例展示
        String highlighted = bundle.projects().stream()
                .filter(ProjectDto::highlight)
                .map(p -> p.title() + "：" + p.summary())
                .collect(Collectors.joining("\n- "));
        // 组装多行架构说明文案（若当前无精选项目则兜底显示默认项目名）
        return """
                jaxp 采用日本 SIer 主流的平铺式双栈 Monorepo + 双静态模块化单体（jaxp-mybatis / jaxp-jpa）架构：
                - 前后端公共库对称拆分：后端 lib_common / lib_config 对应前端 react/lib_common / react/lib_ui，跨模块通过纯 Java 契约接口（ResumeModuleApi / VisitorModuleApi）进程内直调。
                - 后端双静态对照入口：app_mybatis（MyBatis + Java 25 虚拟线程 + Vendor 管理台）部署至 GCP Cloud Run，app_jpa（JPA + R4J + Vanilla 管理台）部署至阿里云 FC 3.0。
                - 云托管数据底座 + 异步闭环：生产直连托管 PostgreSQL（多 Schema 隔离）与托管 Redis（缓存 + Session + 会话），访客面试邀约异步通知经 CloudEvents 1.0 对接 GCP Pub/Sub / 阿里云 EventBridge。
                相关核心项目：
                - %s""".formatted(highlighted.isEmpty() ? "jaxp 全栈 3D 叙事作品集平台" : highlighted);
    }

    // 作用：当提问未命中特定关键词时，基于候选人基础资料生成包含定位、简介、常驻地与求职状态的总览回复。
    private String formatOverviewAnswer(
            // 参数含义：全量简历聚合 DTO（定义于 lib_common/.../dto/ResumeContracts.java#ResumeBundleDto）
            ResumeBundleDto bundle
    ) {
        // 取出候选人基础资料对象
        ProfileDto p = bundle.profile();
        // 格式化包含后续可追问方向引导的总览回复（常驻地为空时默认显示 "Remote"）
        return """
                你好，我是 %s 的数字分身。
                定位：%s
                简介：%s
                常驻：%s | 求职状态：%s
                你可以继续问我关于「工作经历」「技术栈」「代表项目」「模块化单体架构」，或直接让我代发「面试邀约」。"""
                .formatted(
                        p.fullName(), p.headline(), p.bio(),
                        p.location() == null ? "Remote" : p.location(),
                        p.openToWork() ? "开放沟通中" : "暂未求职"
                );
    }

    // 作用：判断小写化后的提问文本中是否包含任意一个候选关键词。
    private boolean containsAny(
            // 参数含义：已按 Locale.ROOT 转小写的访客提问正文
            String source,
            // 参数含义：一组待匹配的小写关键词可变参数列表
            String... keywords
    ) {
        // 顺序遍历关键词，命中任意一个立即短路返回 true
        for (String keyword : keywords) {
            if (source.contains(keyword)) {
                return true;
            }
        }
        // 全部未命中则返回 false
        return false;
    }

    // 作用：封装 dispatchInterviewInvite 的内部返回结果，统一传递回复文本、工具名与是否降级标志。
    private record InviteOutcome(
            // 参数含义：返回给访客的面试邀约确认或邮箱指引文本
            String answer,
            // 参数含义：实际命中的工具标识常量（TOOL_SUBMIT_INVITE 或 TOOL_INVITE_DEGRADED）
            String toolName,
            // 参数含义：邀约通道是否发生降级（false 表示入库成功，true 表示已降级为邮箱指引）
            boolean degraded
    ) {
    }
}
