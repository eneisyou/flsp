package me.eneisyou.sp_svc_twin_r4j.service;

import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.annotation.AuditLog;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.sp_svc_twin_r4j.ai.TwinResumeAiTools;
import me.eneisyou.sp_svc_twin_r4j.client.VisitorHttpClient;
import me.eneisyou.sp_svc_twin_r4j.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin_r4j.dto.TwinVisitorInviteRequest;
import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService.KnowledgeSnapshot;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 【L1 文件定位】传统 Resilience4j 路线数字分身核心对话编排服务（{@code @RateLimiter} + {@code @Bulkhead} 入口保护）
 * <p>
 * - 职责：作为数字分身对话主流程总调度中心，串联以下四段真实生产链路：
 *   1) <b>入口限流与并发舱壁</b>：使用 Resilience4j 的 {@code @RateLimiter} 防止外部恶意高频刷屏打爆昂贵的大模型 Token 额度，
 *      并叠加 {@code @Bulkhead(type = Bulkhead.Type.SEMAPHORE)} 隔离经典 Tomcat 平台线程池并发占用；
 *   2) <b>双模智能应答</b>：若部署环境配置了真实大模型厂商并存在 {@code ChatClient.Builder} Bean，优先交由 Spring AI 2.0
 *      自动编排 {@link TwinResumeAiTools} 工具调用；若未配置密钥，则零报错自动回落内置确定性知识编排引擎；
 *   3) <b>跨服务协同与降级</b>：从受熔断重试保护的 {@link TwinKnowledgeService#loadResumeBundle()} 拉取实时简历，
 *      遇到面试邀约意图时调用 {@link VisitorHttpClient} 代发邀约，失败时温和引导邮箱直连；
 *   4) <b>生产主流 Redis 会话记录</b>：对话完成后通过 {@link TwinSessionManager} 使用 {@code StringRedisTemplate} + Jackson 3 JSON
 *      写入规范键 {@code twin:session:<sessionId>} 并刷新 30 分钟 TTL。
 * - 上下游引用：
 *   * 上游入口：{@link me.eneisyou.sp_svc_twin_r4j.controller.TwinController}；
 *   * 下游协作：{@link TwinKnowledgeService}、{@link VisitorHttpClient}、{@link TwinSessionManager} 与 {@link TwinResumeAiTools}。
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期自动注入 SLF4J Logger，用于记录大模型调用降级、访客邀约失败以及限流/舱壁触发详情。
@Slf4j
// 【注解】@Service：将本对话编排类注册为 Spring 业务层单例 Bean，这样容器才能给它套上动态代理，在方法执行前后自动包上一层 @AuditLog 审计日志、@RateLimiter 限流和 @Bulkhead 并发舱壁保护逻辑。
@Service
public class TwinChatService {

    public static final String TOOL_SUBMIT_INVITE = "visitor_http_client.submit_invite";
    public static final String TOOL_INVITE_DEGRADED = "visitor_invite_degraded";
    public static final String TOOL_SPRING_AI_CHAT = "spring_ai.chat_client.tools";
    public static final String TOOL_RATE_LIMITED = "resilience4j.rate_limiter.rejected";
    public static final String TOOL_BULKHEAD_FULL = "resilience4j.bulkhead.rejected";

    private final TwinKnowledgeService knowledgeService;
    private final VisitorHttpClient visitorHttpClient;
    private final TwinSessionManager sessionManager;
    private final TwinResumeAiTools resumeAiTools;
    // 利用 ObjectProvider 实现真正的“可选依赖注入”：接入 Gemini/OpenAI Starter 时自动启用大模型，未配置时为 null 绝不阻断服务启动
    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;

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

    /**
     * 【作用】执行一次完整的数字分身对话编排，受 Resilience4j 限流器与信号量舱壁双重保护，超限时友好降级提示而非返回冷冰冰的 500 异常。
     */
    // 【注解】@AuditLog：公共库 ja_lib_common 定义的自定义审计切面注解，由 sp_lib_config 里的审计切面统一采集每次对话请求的耗时与执行状态。
    @AuditLog(module = "twin", action = "数字分身对话编排")
    // 【注解】@RateLimiter：Resilience4j 2.4.0 入口令牌限流注解，让框架读取并套用 application.yaml 中名为 "twinChat" 的配额规则，保护昂贵大模型接口与下游微服务不被恶意刷爆，超出配额时自动转去调用 rateLimitedChatFallback 友好降级。
    @RateLimiter(name = "twinChat", fallbackMethod = "rateLimitedChatFallback")
    // 【注解】@Bulkhead：Resilience4j 2.4.0 信号量舱壁并发隔离注解（显式采用 Bulkhead.Type.SEMAPHORE），限制同时进入对话编排的经典平台线程数量上限，防止慢外部调用耗尽整个 Tomcat 线程池。
    @Bulkhead(name = "twinChat", type = Bulkhead.Type.SEMAPHORE)
    public TwinChatResponseDto chat(TwinChatRequest request) {
        // 模式 1：若运行环境已装配真实 Spring AI 2.0 ChatClient，优先交由大模型自动判断是否触发 @Tool 函数调用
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
                log.warn("[TwinChat][R4J] 外部大模型调用失败，已自动平滑降级为本地确定性知识引擎 err={}", ex.getMessage());
            }
        }

        // 模式 2：内置零密钥确定性编排引擎（跨服务拉取受 Resilience4j @CircuitBreaker + @Retry 双层保护）
        KnowledgeSnapshot snapshot = knowledgeService.loadResumeBundle();
        ResumeBundleDto bundle = snapshot.bundle();
        List<String> toolsUsed = new ArrayList<>();
        toolsUsed.add(snapshot.toolUsed());
        boolean degraded = snapshot.degraded();

        String normalized = request.question().toLowerCase(Locale.ROOT);
        String answer;

        if (containsAny(normalized, "面试", "邀约", "约谈", "interview", "invite", "offer", "聊聊")) {
            InviteOutcome outcome = dispatchInterviewInvite(request, bundle.profile());
            toolsUsed.add(outcome.toolName());
            degraded = degraded || outcome.degraded();
            answer = outcome.answer();
        } else if (containsAny(normalized, "架构", "微服务", "monorepo", "graalvm", "serverless", "liquibase", "rabbitmq", "architecture")) {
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

        // 通过 StringRedisTemplate + Jackson 3 JSON 将本轮问答写入规范键 twin:session:<id> 并续期 30 分钟
        sessionManager.recordTurn(resolveSessionKey(request), request.question(), answer);
        return new TwinChatResponseDto(answer, List.copyOf(toolsUsed), degraded);
    }

    /**
     * 【作用】当 Resilience4j {@code @RateLimiter} 触发高频限流保护或 {@code @Bulkhead} 信号量并发槽位已满时执行的友好降级回调，
     * 返回清晰可读的限流提示并标记 {@code degraded = true}，避免直接向外抛出未处理异常导致前端白屏。
     */
    public TwinChatResponseDto rateLimitedChatFallback(TwinChatRequest request, Throwable cause) {
        boolean isBulkheadFull = cause instanceof BulkheadFullException;
        String toolTag = isBulkheadFull ? TOOL_BULKHEAD_FULL : TOOL_RATE_LIMITED;
        log.warn("[TwinChat][R4J] 对话入口触发 Resilience4j 保护机制 type={} question={} err={}",
                isBulkheadFull ? "BULKHEAD" : "RATE_LIMITER",
                request == null ? "null" : request.question(),
                cause == null ? "unknown" : cause.getMessage());

        String message = isBulkheadFull
                ? "当前同时在线咨询的访客较多，数字分身并发通道已满，请稍候几秒后重试，或直接发送邮件至 hello@eneisyou.me。"
                : "您当前的提问频率略快，已触发数字分身防刷限流保护，请稍候几秒后再继续对话，或直接通过访客面板留言。";
        return new TwinChatResponseDto(message, List.of(toolTag), true);
    }

    /**
     * 【作用】返回面向前端首屏展示的精选引导提问列表，帮助面试官一键体验不同维度的数字分身工具链路。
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

    private String resolveSessionKey(TwinChatRequest request) {
        if (request.contact() != null && !request.contact().isBlank()) {
            return request.contact().trim();
        }
        if (request.visitorName() != null && !request.visitorName().isBlank()) {
            return request.visitorName().trim();
        }
        return "web-guest";
    }

    private InviteOutcome dispatchInterviewInvite(TwinChatRequest request, ProfileDto profile) {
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
            log.warn("[TwinChat][R4J] 调用下游访客微服务提交邀约失败，自动降级为邮箱指引 err={}", ex.getMessage());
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
                - 公共基座对称解耦：ja_lib_common / sp_lib_config ↔ da_pkg_common / fl_pkg_widget。
                - 数字分身双路线对照：sp_svc_twin_r4j（经典平台线程 + Resilience4j 完整四件套）与 sp_svc_twin_vt（Java 25 虚拟线程 + ScopedValue + Spring 7 原生韧性混搭熔断），两者统一采用 StringRedisTemplate + Jackson 3 JSON 会话存储。
                - 云原生治理：Liquibase 版本化迁移、@HttpExchange 跨服务编排、RabbitMQ 条件开关降级与 GraalVM Native 容器镜像。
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
