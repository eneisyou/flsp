package me.eneisyou.sp_svc_twin_r4j.service;

// 导入 Resilience4j 并发舱壁满载异常类型与注解，用于在降级方法中区分限流拒绝和并发满载
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
// 导入 Resilience4j 周期限流注解
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
// 导入 Lombok 日志注解，编译期自动生成 SLF4J log 字段
import lombok.extern.slf4j.Slf4j;
// 导入公共契约库审计注解（定义于 ja_lib_common/.../annotation/AuditLog.java，由 sp_lib_config/.../aspect/AuditAspect.java 拦截）
import me.eneisyou.ja_lib_common.annotation.AuditLog;
// 导入同进程访客域调用契约与提交指令（定义于 ja_lib_common/.../api/VisitorModuleApi.java）
import me.eneisyou.ja_lib_common.api.VisitorModuleApi;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi.SubmitVisitorMessageCommand;
// 导入简历与数字分身跨模块不可变 DTO（均定义于 ja_lib_common/.../dto/ResumeContracts.java）
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
// 导入本模块的 Spring AI 2.0 工具集、请求入参 DTO、会话管理器与知识源快照
import me.eneisyou.sp_svc_twin_r4j.ai.TwinResumeAiTools;
import me.eneisyou.sp_svc_twin_r4j.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService.KnowledgeSnapshot;
// 导入 Spring AI 2.0 声明式大模型客户端
import org.springframework.ai.chat.client.ChatClient;
// 导入 Spring 可选依赖延迟提供器，允许无外部大模型密钥时平稳运行内置确定性规则引擎
import org.springframework.beans.factory.ObjectProvider;
// 导入 Spring 业务层组件注解
import org.springframework.stereotype.Service;

// 导入集合、地区规则与 Stream 拼接工具类
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 【文件定位】Resilience4j 容错四件套路线数字分身核心对话编排服务（sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinChatService.java）
 *
 * - 所属层级：后端 AI 数字分身域（Resilience4j 路线）-&gt; 核心业务服务层（{@code service/}）。
 * - 【作用与原理】
 *   在一次数字分身问答请求中串联 4 个核心步骤：
 *   1. <b>入口限流 + 信号量并发舱壁保护</b>：
 *      按 {@code application.yml} 的切面优先级配置（{@code rate-limiter-aspect-order: 3} 位于外层，{@code bulkhead-aspect-order: 4} 位于内层），
 *      先由 {@code @RateLimiter(name = "twinChat", fallbackMethod = "rateLimitedChatFallback")} 拦截周期高频刷接口，
 *      再由 {@code @Bulkhead(name = "twinChat", type = SEMAPHORE)} 限制最大并发调用数（最多 16 个并发许可，超时 100ms 抛出 {@code BulkheadFullException}）；
 *      正因为 {@code @RateLimiter} 包裹在 {@code @Bulkhead} 外层，内层抛出的 {@code BulkheadFullException} 会冒泡到外层并统一交由 [#rateLimitedChatFallback] 分类返回友好中文降级文案，
 *      所以 {@code @Bulkhead} 上无需重复写 {@code fallbackMethod}；
 *   2. <b>双模式问答编排</b>：
 *      - <b>模式 1（外部真实大模型）</b>：容器中存在 {@code ChatClient.Builder} 时交由 Spring AI 2.0 携带 {@link TwinResumeAiTools} 作答，失败自动回退模式 2；
 *      - <b>模式 2（零密钥确定性规则引擎）</b>：通过受 Resilience4j {@code @CircuitBreaker} + {@code @Retry} 保护的 {@link TwinKnowledgeService#loadResumeBundle()} 读取简历，
 *        按固定优先级（面试邀约 → 架构 → 经历 → 技能 → 项目 → 总览）生成中文回答；
 *   3. <b>跨模块代发面试邀约</b>：识别面试邀约意图时调用同进程 {@link VisitorModuleApi#submitMessage}，失败则平滑降级为候选人邮箱指引；
 *   4. <b>短期会话落盘</b>：调用 {@link TwinSessionManager#recordTurn} 递增轮次并刷新 Redis 30 分钟 TTL（或写本地内存降级表）。
 * - 【对比学习】
 *   对照组 {@code sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/service/TwinChatService.java} 使用 Spring Framework 7 内置 {@code @ConcurrencyLimit(16)}
 *   （超出并发数时挂起虚拟线程排队，无独立限流周期配额），并从 Java 25 {@code ScopedValue} 读取 {@code traceId}；
 *   本模块完整展示企业级 Resilience4j 四件套中的限流（{@code @RateLimiter}）与信号量并发舱壁（{@code @Bulkhead}）配合显式快速失败降级。
 * - 【多对多关联文件】
 *   * 上游入口：{@code sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/controller/TwinController.java}
 *   * 容错参数配置：{@code sp_app_flsp_jpa/src/main/resources/application.yml}、{@code sp_svc_twin_r4j/vmodel/d_put/resources/application.yml}
 *   * 审计切面：{@code sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/aspect/AuditAspect.java}
 *   * 下游协作组件：{@code service/TwinKnowledgeService.java}、{@code manager/TwinSessionManager.java}、{@code ai/TwinResumeAiTools.java}、{@code sp_svc_visitor_jpa/.../service/VisitorService.java}
 */
// 【注解】@Slf4j（来自 Lombok）：
//   作用与效果：编译期自动生成静态日志字段 log，用于输出大模型降级、访客邀约降级以及限流/并发舱壁触发告警。
//   等效说明：与手写 SLF4J LoggerFactory.getLogger(TwinChatService.class) 完全等效。
@Slf4j
// 【注解】@Service（来自 Spring Framework）：
//   作用与效果：将本类注册为业务层单例 Bean，使 Spring AOP 生成包含 @AuditLog、@RateLimiter 与 @Bulkhead 切面的动态代理。
//   等效说明：底层与 @Component 等效，业务编排类按分层规范标注 @Service。
@Service
public class TwinChatService {

    // =========================================================================
    // 【分区】响应 toolsUsed 标识常量与构造器注入依赖字段
    // =========================================================================

    // 作用：标识成功经同进程 VisitorModuleApi 登记了面试邀约
    public static final String TOOL_SUBMIT_INVITE = "visitor_module_api.submit_invite";
    // 作用：标识访客模块异常导致面试邀约降级为邮箱联系指引
    public static final String TOOL_INVITE_DEGRADED = "visitor_invite_degraded";
    // 作用：标识由外部真实 Spring AI 2.0 ChatClient + @Tool 生成回复
    public static final String TOOL_SPRING_AI_CHAT = "spring_ai.chat_client.tools";
    // 作用：标识请求被入口 Resilience4j @RateLimiter 周期限流拦截并降级（供前端展示与测试断言）
    public static final String TOOL_RATE_LIMITED = "resilience4j.rate_limiter.rejected";
    // 作用：标识请求被入口 Resilience4j @Bulkhead 信号量并发舱壁拦截并降级（供前端展示与测试断言）
    public static final String TOOL_BULKHEAD_FULL = "resilience4j.bulkhead.rejected";

    // 作用：受 Resilience4j @CircuitBreaker 与 @Retry 保护的简历知识源代理 Bean（定义于 service/TwinKnowledgeService.java）
    private final TwinKnowledgeService knowledgeService;
    // 作用：同进程访客业务模块公开契约 Bean（定义于 ja_lib_common/.../api/VisitorModuleApi.java，生产注入 sp_svc_visitor_jpa 实现）
    private final VisitorModuleApi visitorModuleApi;
    // 作用：Redis 会话持久化与本地内存降级管理器 Bean（定义于 manager/TwinSessionManager.java）
    private final TwinSessionManager sessionManager;
    // 作用：Spring AI 2.0 函数调用工具集 Bean（定义于 ai/TwinResumeAiTools.java）
    private final TwinResumeAiTools resumeAiTools;
    // 作用：可选大模型 ChatClient.Builder 延迟提供器；未引入外部大模型 Starter 时返回 null 而不阻断启动
    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;

    /**
     * 【作用与原理】本类唯一构造器，Spring 容器启动时自动推断并使用本构造器完成全部 5 个协作 Bean 的依赖注入（单构造器无需额外贴 {@code @Autowired}）。
     *
     * @param knowledgeService          本模块受断路器与重试保护的简历知识源服务（定义于 {@code service/TwinKnowledgeService.java}）
     * @param visitorModuleApi          同进程访客域契约接口实现（定义于 {@code ja_lib_common/.../api/VisitorModuleApi.java}，生产对应 {@code sp_svc_visitor_jpa/.../VisitorService.java}）
     * @param sessionManager            Redis 会话持久化与本地内存降级管理器（定义于 {@code manager/TwinSessionManager.java}）
     * @param resumeAiTools             Spring AI 2.0 {@code @Tool} 工具集（定义于 {@code ai/TwinResumeAiTools.java}）
     * @param chatClientBuilderProvider 可选的大模型 {@code ChatClient.Builder} 延迟提供器（未接入外部模型或单元测试中可返回 {@code null} 或直接传 {@code null}）
     */
    public TwinChatService(
            // 参数含义：受 Resilience4j 断路器与重试保护的简历知识源服务 Bean，来自 service/TwinKnowledgeService.java
            TwinKnowledgeService knowledgeService,
            // 参数含义：同进程访客业务模块公开契约 Bean，来自 ja_lib_common/.../api/VisitorModuleApi.java
            VisitorModuleApi visitorModuleApi,
            // 参数含义：会话持久化管理器 Bean，来自 manager/TwinSessionManager.java
            TwinSessionManager sessionManager,
            // 参数含义：Spring AI 2.0 函数调用工具集 Bean，来自 ai/TwinResumeAiTools.java
            TwinResumeAiTools resumeAiTools,
            // 参数含义：可选的 Spring AI ChatClient.Builder 提供器（允许为 null，避免无大模型密钥时无法启动）
            ObjectProvider<ChatClient.Builder> chatClientBuilderProvider
    ) {
        // 绑定简历知识源服务引用
        this.knowledgeService = knowledgeService;
        // 绑定同进程访客契约接口引用
        this.visitorModuleApi = visitorModuleApi;
        // 绑定会话持久化管理器引用
        this.sessionManager = sessionManager;
        // 绑定大模型工具集引用
        this.resumeAiTools = resumeAiTools;
        // 绑定可选大模型构造器提供器引用
        this.chatClientBuilderProvider = chatClientBuilderProvider;
    }

    // =========================================================================
    // 【分区】主对话入口、限流/舱壁降级回调与推荐提问列表
    // =========================================================================

    /**
     * 【作用与原理】在审计日志切面、Resilience4j 周期限流与信号量并发舱壁共同保护下完成一次完整数字分身问答，
     * 优先尝试外部 Spring AI 大模型，不可用时自动切入内置确定性规则引擎，并将本轮问答写入会话快照。
     *
     * @param request 已通过 {@code @Valid} 校验的对话请求入参（定义于 {@code dto/TwinChatRequest.java}，由 {@code controller/TwinController.java#chat} 传入）
     * @return 包含中文回答正文、工具链列表与是否降级标志的 {@link TwinChatResponseDto}（定义于 {@code ja_lib_common/.../dto/ResumeContracts.java}）
     */
    // 【注解】@AuditLog（来自公共库 ja_lib_common/.../annotation/AuditLog.java）：
    //   作用与效果：由 sp_lib_config/.../aspect/AuditAspect.java 环绕拦截，自动输出模块名 "twin"、动作名、执行耗时与成败状态。
    //   等效说明：等价于在方法首尾手写计时与结构化审计日志，声明式注解让业务主逻辑更聚焦。
    @AuditLog(module = "twin", action = "数字分身对话处理")
    // 【注解】@RateLimiter（来自 Resilience4j 2.4.0）：
    //   作用与效果：绑定配置名 "twinChat"（定义于 sp_app_flsp_jpa/src/main/resources/application.yml 与 vmodel/d_put/resources/application.yml，aspect-order = 3 位于外层）；
    //   默认每 10 秒周期允许 20 次调用（等待超时 200ms），超限时抛出 RequestNotPermitted 并由 fallbackMethod = "rateLimitedChatFallback" 接管；
    //   同时因为本切面包裹在内层 @Bulkhead(order = 4) 外侧，内层抛出的 BulkheadFullException 也会冒泡到此处并统一交由 rateLimitedChatFallback 分类处理。
    //   等效说明：与编程式 RateLimiter.decorateSupplier(...) 等效；声明式注解把周期配额与超时参数外置到 YAML 方便按环境调优。
    @RateLimiter(name = "twinChat", fallbackMethod = "rateLimitedChatFallback")
    // 【注解】@Bulkhead（来自 Resilience4j 2.4.0）：
    //   作用与效果：绑定配置名 "twinChat"（aspect-order = 4 位于内层），采用信号量模式（Bulkhead.Type.SEMAPHORE，直接在当前请求线程扣减许可，不额外创建独立线程池）；
    //   限制同一时刻最多 16 个并发调用进入本方法，超过 100ms 仍拿不到许可则抛出 BulkheadFullException 交由外层 @RateLimiter 的 fallbackMethod 统一降级。
    //   等效说明：区别于 Bulkhead.Type.THREADPOOL（需要返回 CompletableFuture 并维护独立队列线程池）；SEMAPHORE 模式零线程切换开销，直接适配同步返回类型 TwinChatResponseDto。
    @Bulkhead(name = "twinChat", type = Bulkhead.Type.SEMAPHORE)
    public TwinChatResponseDto chat(
            // 参数含义：经 controller/TwinController.java#chat 反序列化并 @Valid 校验后的对话入参 DTO（定义见 dto/TwinChatRequest.java）
            TwinChatRequest request
    ) {
        // 模式 1：若运行环境已装配真实 Spring AI 2.0 ChatClient.Builder，优先交由外部大模型结合 @Tool 工具集生成回答
        ChatClient.Builder aiBuilder = chatClientBuilderProvider != null
                ? chatClientBuilderProvider.getIfAvailable()
                : null;
        if (aiBuilder != null) {
            try {
                // 构建 ChatClient 发起对话，并挂载 ai/TwinResumeAiTools.java 供大模型按需查询简历或提交邀约
                String llmAnswer = aiBuilder.build()
                        .prompt()
                        .system("你是资深全栈工程师 Eneisyou 的面试数字分身，请基于工具返回的真实简历数据专业、简洁地回答面试官问题。")
                        .user(request.question())
                        .tools(resumeAiTools)
                        .call()
                        .content();
                // 仅当大模型返回非空白正文时采纳并落盘会话，否则自动落入模式 2 内置规则引擎
                if (llmAnswer != null && !llmAnswer.isBlank()) {
                    sessionManager.recordTurn(resolveSessionKey(request), request.question(), llmAnswer);
                    return new TwinChatResponseDto(llmAnswer, List.of(TOOL_SPRING_AI_CHAT), false);
                }
            } catch (Exception ex) {
                // 外部大模型超时、配额不足或密钥异常时记录告警并自动降级到模式 2，不返回 500
                log.warn("[TwinChat][R4J] 外部大模型调用失败，已自动平滑降级为本地确定性知识引擎 err={}", ex.getMessage());
            }
        }

        // 模式 2：内置零密钥确定性规则引擎——通过受 Resilience4j @CircuitBreaker + @Retry 保护的知识源读取简历
        KnowledgeSnapshot snapshot = knowledgeService.loadResumeBundle();
        // 取出本次生效的简历聚合数据（实时数据或两级降级兜底数据）
        ResumeBundleDto bundle = snapshot.bundle();
        // 记录本次回答使用过的工具/数据源链路
        List<String> toolsUsed = new ArrayList<>();
        toolsUsed.add(snapshot.toolUsed());
        // 初始化整体降级状态标志
        boolean degraded = snapshot.degraded();

        // 按 Locale.ROOT 将提问统一转小写，保证大小写不敏感匹配不因系统区域设置产生偏差
        String normalized = request.question().toLowerCase(Locale.ROOT);
        String answer;

        // 按固定业务优先级匹配提问意图：先判面试邀约写操作，再匹配架构/经历/技能/项目，未命中则返回候选人总览
        if (containsAny(normalized, "面试", "邀约", "约谈", "interview", "invite", "offer", "聊聊")) {
            // 命中面试邀约意图：经同进程 VisitorModuleApi 登记邀约，失败时降级为邮箱联系指引
            InviteOutcome outcome = dispatchInterviewInvite(request, bundle.profile());
            toolsUsed.add(outcome.toolName());
            degraded = degraded || outcome.degraded();
            answer = outcome.answer();
        } else if (containsAny(normalized, "架构", "模块化单体", "单体", "微服务", "monorepo", "graalvm", "serverless", "liquibase", "cloudevents", "pubsub", "eventbridge", "architecture")) {
            // 命中架构咨询意图：输出双静态模块化单体架构与精选项目说明
            answer = formatArchitectureAnswer(bundle);
        } else if (containsAny(normalized, "经历", "履历", "工作", "背景", "experience", "career", "timeline")) {
            // 命中工作经历意图：输出履历时间线
            answer = formatExperienceAnswer(bundle);
        } else if (containsAny(normalized, "技能", "技术栈", "擅长", "skill", "java", "spring", "flutter", "dart")) {
            // 命中技术栈意图：输出按分类整理的技能熟练度列表
            answer = formatSkillAnswer(bundle);
        } else if (containsAny(normalized, "项目", "作品", "案例", "project", "portfolio")) {
            // 命中项目作品意图：输出代表性项目列表与技术标签
            answer = formatProjectAnswer(bundle);
        } else {
            // 默认兜底分支：输出候选人总览并引导可继续询问的主题
            answer = formatOverviewAnswer(bundle);
        }

        // 若简历拉取或面试邀约任一环节触发降级，在回复末尾附加清晰降级说明
        if (degraded) {
            answer += "\n\n（注：当前部分后端模块处于降级兜底模式，以上回答基于高可用缓存通道生成。）";
        }

        // 将本轮会话快照写入 Redis（twin:session:<id> + 30 分钟 TTL）或本地内存降级表
        sessionManager.recordTurn(resolveSessionKey(request), request.question(), answer);
        // 返回不可变工具链列表与最终回答
        return new TwinChatResponseDto(answer, List.copyOf(toolsUsed), degraded);
    }

    /**
     * 【作用与原理】当外层 {@code @RateLimiter} 拒绝超额请求（抛出 {@code RequestNotPermitted}）或内层 {@code @Bulkhead} 并发许可已满（抛出 {@link BulkheadFullException} 并冒泡到外层）时，
     * 由 Resilience4j 自动回调的统一降级方法：按异常类型区分限流与并发满载，返回中文友好提示并标记 {@code degraded = true}，避免向前端返回 HTTP 500。
     *
     * 【规则级别】《框架强制》 Resilience4j 要求 {@code fallbackMethod} 必须与原方法在同一个类、返回类型完全一致、前序入参列表一致，并在末尾追加 1 个 {@link Throwable} 参数。
     *
     * @param request 触发保护机制时的原始对话请求入参（与 {@code #chat(TwinChatRequest)} 形参一致，允许防御性判空）
     * @param cause   导致本次降级的异常对象（可能是 {@code RequestNotPermitted} 或内层冒泡出的 {@link BulkheadFullException}）
     * @return 标记 {@code degraded = true}、携带 {@code TOOL_BULKHEAD_FULL} 或 {@code TOOL_RATE_LIMITED} 标识的友好中文提示 {@link TwinChatResponseDto}
     */
    public TwinChatResponseDto rateLimitedChatFallback(
            // 参数含义：原 #chat(TwinChatRequest) 方法收到的入参对象，由 Resilience4j 切面原样透传（定义于 dto/TwinChatRequest.java）
            TwinChatRequest request,
            // 参数含义：触发本次降级的异常对象，由外层 @RateLimiter 切面自动传入，用于区分是限流触发还是内层 @Bulkhead 满载触发
            Throwable cause
    ) {
        // 判断异常是否为内层信号量舱壁满载异常 BulkheadFullException，否则按限流拦截处理
        boolean isBulkheadFull = cause instanceof BulkheadFullException;
        // 选择对应工具标识常量写入响应 toolsUsed，便于前端与测试准确识别触发了哪一层保护
        String toolTag = isBulkheadFull ? TOOL_BULKHEAD_FULL : TOOL_RATE_LIMITED;
        // 输出限流/并发舱壁触发告警日志
        log.warn("[TwinChat][R4J] 对话入口触发 Resilience4j 保护机制 type={} question={} err={}",
                isBulkheadFull ? "BULKHEAD" : "RATE_LIMITER",
                request == null ? "null" : request.question(),
                cause == null ? "unknown" : cause.getMessage());

        // 按触发类型返回对应的中文提示并附带备用联系渠道
        String message = isBulkheadFull
                ? "当前同时在线咨询的访客较多，数字分身并发通道已满，请稍候几秒后重试，或直接发送邮件至 hello@eneisyou.me。"
                : "您当前的提问频率略快，已触发数字分身防刷限流保护，请稍候几秒后再继续对话，或直接通过访客面板留言。";
        // 返回降级响应（degraded = true）
        return new TwinChatResponseDto(message, List.of(toolTag), true);
    }

    /**
     * 【作用与原理】返回前端数字分身聊天抽屉首屏展示的 5 条快捷推荐提问文案，
     * 与对照组 {@code sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/service/TwinChatService.java#getSuggestions} 保持完全一致。
     *
     * @return 不可变快捷提问字符串列表，供 {@code controller/TwinController.java#suggestions} 直接返回
     */
    public List<String> getSuggestions() {
        // 返回覆盖履历、技能、架构、项目与面试邀约 5 个主题分支的推荐提问
        return List.of(
                "介绍一下核心工作经历与技术背景",
                "你最擅长的 Java 25 / Spring Boot 4 和 Flutter 技能有哪些？",
                "详细讲讲 flsp 双栈 Monorepo 的模块化单体架构设计",
                "有哪些值得关注的代表性开源或全栈项目？",
                "我想发起一场 30 分钟的后端/全栈技术面试邀约"
        );
    }

    // =========================================================================
    // 【分区】内部辅助方法：会话键提取、代发面试邀约与按主题格式化回答
    // =========================================================================

    // 作用：计算访客会话标识键后缀（同时复用作 Redis 会话键后缀及访客模块限流 clientKey），
    // 优先级：非空 contact > 非空 visitorName > 默认 "web-guest"。
    private String resolveSessionKey(
            // 参数含义：本轮对话请求入参 DTO，定义于 dto/TwinChatRequest.java
            TwinChatRequest request
    ) {
        // 优先使用联系方式（如邮箱），同一面试官多轮对话时稳定性最高
        if (request.contact() != null && !request.contact().isBlank()) {
            return request.contact().trim();
        }
        // 未填联系方式时退而使用访客姓名
        if (request.visitorName() != null && !request.visitorName().isBlank()) {
            return request.visitorName().trim();
        }
        // 匿名访客统一归入 "web-guest"
        return "web-guest";
    }

    // 作用：将识别为面试邀约的提问组装为 SubmitVisitorMessageCommand，经同进程 VisitorModuleApi 提交到访客模块；
    // 若访客模块触发限流或异常，平滑降级为候选人邮箱指引。
    private InviteOutcome dispatchInterviewInvite(
            // 参数含义：本轮对话请求入参 DTO，提取访客姓名、公司、联系方式和邀约正文（定义于 dto/TwinChatRequest.java）
            TwinChatRequest request,
            // 参数含义：候选人基础资料 DTO（定义于 ja_lib_common/.../dto/ResumeContracts.java#ProfileDto），用于拼接确认消息与兜底邮箱
            ProfileDto profile
    ) {
        // 对可选字段提供默认文案，保证满足访客模块非空约束
        String visitorName = (request.visitorName() != null && !request.visitorName().isBlank())
                ? request.visitorName().trim() : "数字分身访客";
        String company = (request.company() != null && !request.company().isBlank())
                ? request.company().trim() : "面试官 / 招聘团队";
        String contact = (request.contact() != null && !request.contact().isBlank())
                ? request.contact().trim() : "通过数字分身通道提交";

        // 组装跨模块提交指令（固定 role = "Interviewer"、messageType = "INTERVIEW_INVITE"）
        SubmitVisitorMessageCommand invite = new SubmitVisitorMessageCommand(
                visitorName, company, "Interviewer", contact, "INTERVIEW_INVITE", request.question()
        );

        try {
            // 同进程直调访客域契约（生产对应 sp_svc_visitor_jpa/.../VisitorService#submitMessage），
            // 传入 resolveSessionKey(request) 作为每分钟滑动窗口限流用的 clientKey
            visitorModuleApi.submitMessage(invite, resolveSessionKey(request));
            // 登记成功，拼接中文确认回执
            String msg = "已通过访客模块为您登记面试邀约（登记人：%s / %s），%s 会尽快通过 %s 与您确认时间。"
                    .formatted(visitorName, company, profile.fullName(),
                            profile.email() != null ? profile.email() : "预留联系方式");
            return new InviteOutcome(msg, TOOL_SUBMIT_INVITE, false);
        } catch (Exception ex) {
            // 访客模块异常或限流时打印告警并优雅降级为直连邮箱指引
            log.warn("[TwinChat][R4J] 调用访客模块提交邀约失败，自动降级为邮箱指引 err={}", ex.getMessage());
            String email = profile.email() != null ? profile.email() : "hello@eneisyou.me";
            String msg = "当前访客邀约服务暂时不可达，您可直接发送邮件至 %s 联系 %s，或稍后在访客面板重新提交。"
                    .formatted(email, profile.fullName());
            return new InviteOutcome(msg, TOOL_INVITE_DEGRADED, true);
        }
    }

    // 作用：将简历工作经历列表格式化为多行中文履历时间线回答。
    private String formatExperienceAnswer(
            // 参数含义：全量简历聚合 DTO（定义于 ja_lib_common/.../dto/ResumeContracts.java#ResumeBundleDto）
            ResumeBundleDto bundle
    ) {
        String lines = bundle.experiences().stream()
                .map(this::formatSingleExperience)
                .collect(Collectors.joining("\n"));
        return "%s 的核心成长与履历时间线如下：\n%s".formatted(bundle.profile().fullName(), lines);
    }

    // 作用：将单条工作履历记录格式化为一行可读文本。
    private String formatSingleExperience(
            // 参数含义：单条工作履历 DTO（定义于 ja_lib_common/.../dto/ResumeContracts.java#ExperienceDto）
            ExperienceDto exp
    ) {
        String highlights = exp.highlights() == null || exp.highlights().isEmpty()
                ? "" : " — " + String.join("；", exp.highlights());
        return "- [%s] %s · %s%s".formatted(exp.period(), exp.organization(), exp.role(), highlights);
    }

    // 作用：将简历技能列表格式化为带分类与熟练度百分比的多行中文技能栈回答。
    private String formatSkillAnswer(
            // 参数含义：全量简历聚合 DTO（定义于 ja_lib_common/.../dto/ResumeContracts.java#ResumeBundleDto）
            ResumeBundleDto bundle
    ) {
        String lines = bundle.skills().stream()
                .map(s -> "- [%s] %s（熟练度 %d%%）：%s".formatted(s.category(), s.name(), s.proficiency(), s.summary()))
                .collect(Collectors.joining("\n"));
        return "%s 的核心技术栈覆盖 Java 后端与跨端 Flutter：\n%s".formatted(bundle.profile().fullName(), lines);
    }

    // 作用：将简历全部代表项目格式化为多行作品集回答。
    private String formatProjectAnswer(
            // 参数含义：全量简历聚合 DTO（定义于 ja_lib_common/.../dto/ResumeContracts.java#ResumeBundleDto）
            ResumeBundleDto bundle
    ) {
        String lines = bundle.projects().stream()
                .map(this::formatSingleProject)
                .collect(Collectors.joining("\n"));
        return "以下是精选代表项目作品：\n%s".formatted(lines);
    }

    // 作用：将单个项目记录（标题、分类、可选技术栈标签、摘要）格式化为一行可读文本。
    private String formatSingleProject(
            // 参数含义：单个项目作品 DTO（定义于 ja_lib_common/.../dto/ResumeContracts.java#ProjectDto）
            ProjectDto project
    ) {
        String stack = project.techStack() == null || project.techStack().isEmpty()
                ? "" : " [" + String.join(", ", project.techStack()) + "]";
        return "- %s（%s）%s：%s".formatted(project.title(), project.category(), stack, project.summary());
    }

    // 作用：结合实时简历中 highlight = true 的重点项目，输出 flsp 双静态模块化单体架构说明。
    private String formatArchitectureAnswer(
            // 参数含义：全量简历聚合 DTO（定义于 ja_lib_common/.../dto/ResumeContracts.java#ResumeBundleDto）
            ResumeBundleDto bundle
    ) {
        String highlighted = bundle.projects().stream()
                .filter(ProjectDto::highlight)
                .map(p -> p.title() + "：" + p.summary())
                .collect(Collectors.joining("\n- "));
        return """
                flsp 采用日本 SIer 主流的平铺式双栈 Monorepo + 双静态模块化单体（sp-app-flsp-mybatis / sp-app-flsp-jpa）架构：
                - 前后端公共库对称拆分：后端 ja_lib_common / sp_lib_config 对应前端 js_lib_common / re_lib_ui，跨模块通过纯 Java 契约接口（ResumeModuleApi / VisitorModuleApi）进程内直调。
                - 后端双静态对照入口：sp_app_flsp_mybatis（MyBatis + 虚拟线程 + Vendor）部署至 GCP Cloud Run，sp_app_flsp_jpa（JPA + R4J + Vanilla）部署至阿里云 FC 3.0。
                - 云托管数据底座 + 异步闭环：生产直连双云托管 PostgreSQL（多 Schema 隔离）与托管 Redis（缓存 + Session + 会话），访客面试邀约异步通知通过 CloudEvents 1.0 对接 GCP Pub/Sub / 阿里云 EventBridge。
                相关核心项目：
                - %s""".formatted(highlighted.isEmpty() ? "flsp 全栈 3D 叙事作品集平台" : highlighted);
    }

    // 作用：当提问未命中特定主题关键词时，基于候选人基础资料生成总览回复与追问方向引导。
    private String formatOverviewAnswer(
            // 参数含义：全量简历聚合 DTO（定义于 ja_lib_common/.../dto/ResumeContracts.java#ResumeBundleDto）
            ResumeBundleDto bundle
    ) {
        ProfileDto p = bundle.profile();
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

    // 作用：判断小写化后的提问文本是否包含任意一个候选关键词。
    private boolean containsAny(
            // 参数含义：已按 Locale.ROOT 转小写的访客提问正文
            String source,
            // 参数含义：一组待匹配的小写关键词可变参数列表
            String... keywords
    ) {
        // 遍历关键词，命中任意一个立即返回 true
        for (String keyword : keywords) {
            if (source.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    // 作用：封装 dispatchInterviewInvite 的内部返回结果，统一承载回答正文、工具标识与降级状态。
    private record InviteOutcome(
            // 参数含义：返回给访客的面试邀约确认消息或邮箱联系指引文本
            String answer,
            // 参数含义：实际命中的工具标识常量（TOOL_SUBMIT_INVITE 或 TOOL_INVITE_DEGRADED）
            String toolName,
            // 参数含义：邀约通道是否发生降级（false 表示入库成功，true 表示降级为邮箱指引）
            boolean degraded
    ) {
    }
}
