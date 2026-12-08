package me.eneisyou.sp_svc_twin_vt.service;

import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.annotation.AuditLog;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.sp_svc_twin_vt.ai.TwinResumeAiTools;
import me.eneisyou.sp_svc_twin_vt.client.VisitorHttpClient;
import me.eneisyou.sp_svc_twin_vt.context.TwinTraceContext;
import me.eneisyou.sp_svc_twin_vt.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin_vt.dto.TwinVisitorInviteRequest;
import me.eneisyou.sp_svc_twin_vt.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService.KnowledgeSnapshot;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 【文件定位】现代虚拟线程路线数字分身核心对话服务（sp_svc_twin_vt/.../service/TwinChatService.java）
 * <p>
 * - 所属层级：后端核心业务服务层（service/）。
 * - 【作用与原理】
 *   在 Java 25 虚拟线程环境下串联一次数字分身问答的 4 个核心步骤：
 *   1. <b>虚拟线程并发上限闸门</b>：通过 Spring Framework 7 零额外依赖的 {@code @ConcurrencyLimit(16)}
 *      （由 {@code TwinResilienceConfig} 的 {@code @EnableResilientMethods} 激活），把同一时刻进入外部 I/O 调用的并发虚拟线程数控制在 16 以内，
 *      多出来的虚拟线程会轻量挂起排队而不会占着操作系统线程，防止海量并发瞬间压垮下游大模型或微服务；
 *   2. <b>读取 {@link ScopedValue} 请求追踪号</b>：直接调用 {@link TwinTraceContext#currentTraceId()} 获取由控制器放入作用域的只读追踪号，
 *      把对话日志与 {@link TwinSessionManager} 写入 Redis 的快照完整串起来；
 *   3. <b>双模智能应答与跨服务调用</b>：若环境配置了真实大模型（存在 {@code ChatClient.Builder} Bean），优先交由 Spring AI 2.0 带着
 *      {@link TwinResumeAiTools} 作答；未配置密钥或调用失败时，自动切换内置规则引擎，通过受熔断与重试保护的 {@link TwinKnowledgeService} 获取简历数据；
 *      识别到面试邀约意图时，通过 {@link VisitorHttpClient} 提交邀约，失败则友好转为邮箱指引；
 *   4. <b>会话快照记录</b>：调用 {@link TwinSessionManager#recordTurn} 保存本轮问答与 {@code traceId} 并自动续期 30 分钟。
 * - 【对比学习】
 *   在传统路线 {@code sp_svc_twin_r4j} 中，因为运行在固定数量的 Tomcat 平台线程池上，入口处用 Resilience4j 的
 *   {@code @RateLimiter} + {@code @Bulkhead(SEMAPHORE)} 防止线程池被拖死；
 *   而本模块开启了 Java 25 虚拟线程，接住上万并发请求非常轻松，真正需要保护的是下游有限的接口和连接池，
 *   因此这里改用 Spring Framework 7 原生 {@code @ConcurrencyLimit(16)} 作为轻量化并发水闸。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code knowledgeService}：定义在 {@code service/TwinKnowledgeService.java}，由 Spring 扫描 {@code @Service} 并套上外层 Resilience4j 断路器与内层 Spring 7 重试代理后注入；</li>
 *     <li>{@code visitorHttpClient}：接口定义在 {@code client/VisitorHttpClient.java}，动态代理实例由 {@code config/TwinHttpClientConfig#visitorHttpClient} 注册；</li>
 *     <li>{@code sessionManager}：定义在 {@code manager/TwinSessionManager.java}，由 {@code @Component} 注册；</li>
 *     <li>{@code resumeAiTools}：定义在 {@code ai/TwinResumeAiTools.java}，由 {@code @Component} 注册；</li>
 *     <li>{@code chatClientBuilderProvider}：使用 {@link ObjectProvider} 包装的可选依赖——仅当环境引入并配置了 Gemini/OpenAI 等大模型 Starter 时才会提供实例，未配置时安全返回 {@code null}。</li>
 *   </ul>
 * - 【调用链路】
 *   {@code TwinController#chat}（在 {@code ScopedValue} 作用域内调用）→ 本服务动态代理（{@code @AuditLog} → Spring 7 {@code @ConcurrencyLimit(16)}）→
 *   {@code ChatClient} 或 {@link TwinKnowledgeService#loadResumeBundle()} + {@link VisitorHttpClient} →
 *   {@link TwinSessionManager#recordTurn} → 返回 {@link TwinChatResponseDto}。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志对象 `log`，配合 `TwinTraceContext.currentTraceId()` 记录虚拟线程对话日志与降级告警。
@Slf4j
// 【注解】@Service（来自 Spring Framework）：将本类注册为业务层单例 Bean，由 Spring AOP 为它生成代理以激活 `@AuditLog` 和 Spring 7 `@ConcurrencyLimit(16)`。
@Service
public class TwinChatService {

    // =========================================================================
    // 【分区】工具标识常量与注入依赖字段
    // =========================================================================

    public static final String TOOL_SUBMIT_INVITE = "visitor_http_client.submit_invite";
    public static final String TOOL_INVITE_DEGRADED = "visitor_invite_degraded";
    public static final String TOOL_SPRING_AI_CHAT = "spring_ai.chat_client.tools";

    // 【依赖来源】受外层断路器与内层重试保护的简历知识源服务代理 Bean（定义在 `service/TwinKnowledgeService.java`）
    private final TwinKnowledgeService knowledgeService;
    // 【依赖来源】访客微服务声明式 HTTP 代理 Bean（由 `config/TwinHttpClientConfig#visitorHttpClient` 注册）
    private final VisitorHttpClient visitorHttpClient;
    // 【依赖来源】Redis 会话持久化管理器 Bean（定义在 `manager/TwinSessionManager.java`）
    private final TwinSessionManager sessionManager;
    // 【依赖来源】Spring AI 2.0 函数调用工具集 Bean（定义在 `ai/TwinResumeAiTools.java`）
    private final TwinResumeAiTools resumeAiTools;
    // 【依赖来源】可选大模型构造器提供者：接入真实大模型 Starter 时可取到实例，未配密钥时返回 null 绝不阻断服务启动
    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;

    /**
     * 【作用与原理】唯一构造器，Spring 启动时会自动把容器中创建好的 5 个协作 Bean 依次注入进来。
     */
    public TwinChatService(
            TwinKnowledgeService knowledgeService,
            VisitorHttpClient visitorHttpClient,
            TwinSessionManager sessionManager,
            TwinResumeAiTools resumeAiTools,
            ObjectProvider<ChatClient.Builder> chatClientBuilderProvider
    ) {
        this.knowledgeService = knowledgeService;
        this.visitorHttpClient = visitorHttpClient;
        this.sessionManager = sessionManager;
        this.resumeAiTools = resumeAiTools;
        this.chatClientBuilderProvider = chatClientBuilderProvider;
    }

    // =========================================================================
    // 【分区】主对话入口与推荐提问清单
    // =========================================================================

    /**
     * 【作用与原理】在虚拟线程并发闸门保护下完成一次完整数字分身问答，自动沿用 {@code ScopedValue} 追踪号并更新 Redis 会话快照。
     * 【数据流向】校验后的 {@link TwinChatRequest} + {@code ScopedValue} 追踪号 → 优先尝试 Spring AI 大模型，
     * 否则调用 {@link TwinKnowledgeService#loadResumeBundle()} 按意图生成中文回答 → 如为面试邀约则调用 {@link VisitorHttpClient} →
     * 调用 {@link TwinSessionManager#recordTurn} 保存本轮记录 → 返回 {@link TwinChatResponseDto}。
     */
    // 【注解】@AuditLog（来自公共库 `ja_lib_common`）：由 `sp_lib_config/.../AuditAspect` 自动拦截统计每次问答耗时与成败状态。
    @AuditLog(module = "twin", action = "数字分身对话处理")
    // 【注解】@ConcurrencyLimit(16)（来自 Spring Framework 7）：原生零外部依赖并发限制注解（由 `TwinResilienceConfig` 上的 `@EnableResilientMethods` 激活），
    //   把同一时刻进入本方法的最大并发虚拟线程数限制在 16 以内，防止大量轻量虚拟线程同时冲垮下游大模型与简历微服务。
    @ConcurrencyLimit(16)
    public TwinChatResponseDto chat(TwinChatRequest request) {
        String traceId = TwinTraceContext.currentTraceId();
        log.debug("[TwinChat][VT][traceId={}] 开始在虚拟线程中处理数字分身对话 isVirtual={}",
                traceId, Thread.currentThread().isVirtual());

        // 模式 1：若运行环境已装配真实 Spring AI 2.0 ChatClient，则交由大模型按需调用 @Tool 函数工具
        ChatClient.Builder aiBuilder = chatClientBuilderProvider != null
                ? chatClientBuilderProvider.getIfAvailable()
                : null;
        if (aiBuilder != null) {
            try {
                String llmAnswer = aiBuilder.build()
                        .prompt()
                        .system("你是资深全栈工程师 Eneisyou 的面试数字分身，请基于工具返回的真实简历数据专业、简洁地回答面试官问题。")
                        .user(request.question())
                        .tools(resumeAiTools)
                        .call()
                        .content();
                if (llmAnswer != null && !llmAnswer.isBlank()) {
                    sessionManager.recordTurn(resolveSessionKey(request), request.question(), llmAnswer);
                    return new TwinChatResponseDto(llmAnswer, List.of(TOOL_SPRING_AI_CHAT), false);
                }
            } catch (Exception ex) {
                log.warn("[TwinChat][VT][traceId={}] 外部大模型调用失败，自动降级为内置确定性知识引擎 err={}",
                        traceId, ex.getMessage());
            }
        }

        // 模式 2：内置零密钥确定性知识引擎（拉取简历受外层 Resilience4j @CircuitBreaker + 内层 Spring 7 @Retryable 混搭保护）
        KnowledgeSnapshot snapshot = knowledgeService.loadResumeBundle();
        ResumeBundleDto bundle = snapshot.bundle();
        List<String> toolsUsed = new ArrayList<>();
        toolsUsed.add(snapshot.toolUsed());
        boolean degraded = snapshot.degraded();

        String normalized = request.question().toLowerCase(Locale.ROOT);
        String answer;

        if (containsAny(normalized, "面试", "邀约", "约谈", "interview", "invite", "offer", "聊聊")) {
            InviteOutcome outcome = dispatchInterviewInvite(request, bundle.profile(), traceId);
            toolsUsed.add(outcome.toolName());
            degraded = degraded || outcome.degraded();
            answer = outcome.answer();
        } else if (containsAny(normalized, "架构", "微服务", "monorepo", "graalvm", "serverless", "liquibase", "cloudevents", "pubsub", "eventbridge", "architecture")) {
            answer = formatArchitectureAnswer(bundle);
        } else if (containsAny(normalized, "经历", "履历", "工作", "背景", "experience", "career", "timeline")) {
            answer = formatExperienceAnswer(bundle);
        } else if (containsAny(normalized, "技能", "技术栈", "擅长", "skill", "java", "spring", "flutter", "dart")) {
            answer = formatSkillAnswer(bundle);
        } else if (containsAny(normalized, "项目", "作品", "案例", "project", "portfolio")) {
            answer = formatProjectAnswer(bundle);
        } else {
            answer = formatOverviewAnswer(bundle);
        }

        if (degraded) {
            answer += "\n\n（注：当前部分下游服务处于离线降级模式，以上回答基于高可用兜底通道生成。）";
        }

        // TwinSessionManager 内部会自动从同一虚拟线程作用域读取 ScopedValue traceId 并写入 JSON 快照
        sessionManager.recordTurn(resolveSessionKey(request), request.question(), answer);
        return new TwinChatResponseDto(answer, List.copyOf(toolsUsed), degraded);
    }

    /**
     * 【作用与原理】返回前端首屏展示的快捷推荐提问列表，返回内容与传统路线模块保持完全一致。
     */
    public List<String> getSuggestions() {
        return List.of(
                "介绍一下核心工作经历与技术背景",
                "你最擅长的 Java 25 / Spring Boot 4 和 Flutter 技能有哪些？",
                "详细讲讲 flsp 双栈 Monorepo 的微服务架构设计",
                "有哪些值得关注的代表性开源或全栈项目？",
                "我想发起一场 30 分钟的后端/全栈技术面试邀约"
        );
    }

    // =========================================================================
    // 【分区】内部辅助方法（会话键计算、代发面试邀约与各主题回答格式化）
    // =========================================================================

    private String resolveSessionKey(TwinChatRequest request) {
        if (request.contact() != null && !request.contact().isBlank()) {
            return request.contact().trim();
        }
        if (request.visitorName() != null && !request.visitorName().isBlank()) {
            return request.visitorName().trim();
        }
        return "web-guest";
    }

    private InviteOutcome dispatchInterviewInvite(TwinChatRequest request, ProfileDto profile, String traceId) {
        String visitorName = (request.visitorName() != null && !request.visitorName().isBlank())
                ? request.visitorName().trim() : "数字分身访客";
        String company = (request.company() != null && !request.company().isBlank())
                ? request.company().trim() : "面试官 / 招聘团队";
        String contact = (request.contact() != null && !request.contact().isBlank())
                ? request.contact().trim() : "通过数字分身通道提交";

        TwinVisitorInviteRequest invite = new TwinVisitorInviteRequest(
                visitorName, company, "Interviewer", contact, "INTERVIEW_INVITE", request.question()
        );

        try {
            visitorHttpClient.submitMessage(invite);
            String msg = "已通过访客微服务为您代发面试邀约（登记人：%s / %s），%s 会尽快通过 %s 与您确认时间。"
                    .formatted(visitorName, company, profile.fullName(),
                            profile.email() != null ? profile.email() : "预留联系方式");
            return new InviteOutcome(msg, TOOL_SUBMIT_INVITE, false);
        } catch (Exception ex) {
            log.warn("[TwinChat][VT][traceId={}] 调用下游访客微服务提交邀约失败，自动降级为邮箱指引 err={}",
                    traceId, ex.getMessage());
            String email = profile.email() != null ? profile.email() : "hello@eneisyou.me";
            String msg = "当前访客邀约服务暂时不可达，您可直接发送邮件至 %s 联系 %s，或稍后在访客面板重新提交。"
                    .formatted(email, profile.fullName());
            return new InviteOutcome(msg, TOOL_INVITE_DEGRADED, true);
        }
    }

    private String formatExperienceAnswer(ResumeBundleDto bundle) {
        String lines = bundle.experiences().stream()
                .map(this::formatSingleExperience)
                .collect(Collectors.joining("\n"));
        return "%s 的核心成长与履历时间线如下：\n%s".formatted(bundle.profile().fullName(), lines);
    }

    private String formatSingleExperience(ExperienceDto exp) {
        String highlights = exp.highlights() == null || exp.highlights().isEmpty()
                ? "" : " — " + String.join("；", exp.highlights());
        return "- [%s] %s · %s%s".formatted(exp.period(), exp.organization(), exp.role(), highlights);
    }

    private String formatSkillAnswer(ResumeBundleDto bundle) {
        String lines = bundle.skills().stream()
                .map(s -> "- [%s] %s（熟练度 %d%%）：%s".formatted(s.category(), s.name(), s.proficiency(), s.summary()))
                .collect(Collectors.joining("\n"));
        return "%s 的核心技术栈覆盖 Java 后端与跨端 Flutter：\n%s".formatted(bundle.profile().fullName(), lines);
    }

    private String formatProjectAnswer(ResumeBundleDto bundle) {
        String lines = bundle.projects().stream()
                .map(this::formatSingleProject)
                .collect(Collectors.joining("\n"));
        return "以下是精选代表项目作品：\n%s".formatted(lines);
    }

    private String formatSingleProject(ProjectDto project) {
        String stack = project.techStack() == null || project.techStack().isEmpty()
                ? "" : " [" + String.join(", ", project.techStack()) + "]";
        return "- %s（%s）%s：%s".formatted(project.title(), project.category(), stack, project.summary());
    }

    private String formatArchitectureAnswer(ResumeBundleDto bundle) {
        String highlighted = bundle.projects().stream()
                .filter(ProjectDto::highlight)
                .map(p -> p.title() + "：" + p.summary())
                .collect(Collectors.joining("\n- "));
        return """
                flsp 采用平铺式双栈 Monorepo 架构：
                - 前后端公共库对称拆分：后端 ja_lib_common / sp_lib_config 对应前端 da_pkg_common / fl_pkg_widget。
                - 数字分身双路线对照：sp_svc_twin_vt（Java 25 虚拟线程 + ScopedValue + Spring 7 原生 @Retryable/@ConcurrencyLimit 混搭 Resilience4j 熔断）与 sp_svc_twin_r4j（经典平台线程 + Resilience4j 完整四件套），两者统一使用 StringRedisTemplate + Jackson 3 JSON 会话管理。
                - 云原生工程实践：Liquibase 版本化建表迁移、@HttpExchange 跨服务接口调用、六边形端口 + CNCF CloudEvents 1.0 双云 Serverless 事件切换（GCP Pub/Sub ↔ 阿里云 EventBridge）与 GraalVM Native 容器镜像。
                相关核心项目：
                - %s""".formatted(highlighted.isEmpty() ? "flsp 全栈 3D 叙事作品集平台" : highlighted);
    }

    private String formatOverviewAnswer(ResumeBundleDto bundle) {
        ProfileDto p = bundle.profile();
        return """
                你好，我是 %s 的数字分身。
                定位：%s
                简介：%s
                常驻：%s | 求职状态：%s
                你可以继续问我关于「工作经历」「技术栈」「代表项目」「微服务架构」，或直接让我代发「面试邀约」。"""
                .formatted(
                        p.fullName(), p.headline(), p.bio(),
                        p.location() == null ? "Remote" : p.location(),
                        p.openToWork() ? "开放沟通中" : "暂未求职"
                );
    }

    private boolean containsAny(String source, String... keywords) {
        for (String keyword : keywords) {
            if (source.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private record InviteOutcome(String answer, String toolName, boolean degraded) {
    }
}
