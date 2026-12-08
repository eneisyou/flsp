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
 * 【文件定位】传统 Resilience4j 路线数字分身核心对话服务（sp_svc_twin_r4j/.../service/TwinChatService.java）
 * <p>
 * - 所属层级：后端核心业务服务层（service/）。
 * - 【作用与原理】
 *   串联数字分身一次完整问答的 4 个核心步骤：
 *   1. <b>入口限流与并发舱壁保护</b>：通过 Resilience4j {@code @RateLimiter} 限制高频刷接口，再通过
 *      {@code @Bulkhead(type = Bulkhead.Type.SEMAPHORE)} 限制同时进入本方法的 Tomcat 平台线程数，防止慢请求耗尽线程池；
 *   2. <b>双模智能应答</b>：若环境里配置了真实大模型（存在 {@code ChatClient.Builder} Bean），优先交由 Spring AI 2.0
 *      带着 {@link TwinResumeAiTools} 回答；未配置大模型密钥或调用失败时，自动切换内置规则引擎生成确定性中文回复；
 *   3. <b>跨服务取数与代发面试邀约</b>：通过受断路器和重试保护的 {@link TwinKnowledgeService#loadResumeBundle()} 获取简历数据；
 *      若识别到面试邀约关键词，则调用 {@link VisitorHttpClient#submitMessage} 提交邀约，失败时温和引导改发邮件；
 *   4. <b>会话快照记录</b>：调用 {@link TwinSessionManager#recordTurn} 把本轮问答写入 Redis（或本地内存兜底）并续期 30 分钟。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code knowledgeService}：定义在 {@code service/TwinKnowledgeService.java}，由 Spring 扫描 {@code @Service} 创建并套上熔断/重试代理后注入；</li>
 *     <li>{@code visitorHttpClient}：接口定义在 {@code client/VisitorHttpClient.java}，动态代理实例由 {@code config/TwinHttpClientConfig#visitorHttpClient} 注册；</li>
 *     <li>{@code sessionManager}：定义在 {@code manager/TwinSessionManager.java}，由 {@code @Component} 注册；</li>
 *     <li>{@code resumeAiTools}：定义在 {@code ai/TwinResumeAiTools.java}，由 {@code @Component} 注册；</li>
 *     <li>{@code chatClientBuilderProvider}：用 {@link ObjectProvider} 包装可选依赖——只有引入并配置了 Gemini/OpenAI 等大模型 Starter 时才存在，未配时安全为 {@code null}。</li>
 *   </ul>
 * - 【调用链路】
 *   {@code TwinController#chat} → 本服务动态代理（{@code @AuditLog} → {@code @RateLimiter} → {@code @Bulkhead}） →
 *   {@code ChatClient} 或 {@code TwinKnowledgeService#loadResumeBundle()} + {@code VisitorHttpClient} →
 *   {@code TwinSessionManager#recordTurn} → 返回 {@link TwinChatResponseDto}。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志对象 `log`，记录大模型降级、访客邀约失败以及触发限流/并发舱壁时的告警。
@Slf4j
// 【注解】@Service（来自 Spring Framework）：将本类注册为业务层单例 Bean，并交由 Spring AOP 在外层生成代理以激活 `@AuditLog`、`@RateLimiter` 与 `@Bulkhead`。
@Service
public class TwinChatService {

    // =========================================================================
    // 【分区】工具标识常量与注入依赖字段
    // =========================================================================

    public static final String TOOL_SUBMIT_INVITE = "visitor_http_client.submit_invite";
    public static final String TOOL_INVITE_DEGRADED = "visitor_invite_degraded";
    public static final String TOOL_SPRING_AI_CHAT = "spring_ai.chat_client.tools";
    public static final String TOOL_RATE_LIMITED = "resilience4j.rate_limiter.rejected";
    public static final String TOOL_BULKHEAD_FULL = "resilience4j.bulkhead.rejected";

    private final TwinKnowledgeService knowledgeService;
    private final VisitorHttpClient visitorHttpClient;
    private final TwinSessionManager sessionManager;
    private final TwinResumeAiTools resumeAiTools;
    // 可选大模型构造器提供者：接入真实大模型 Starter 时可取到实例，未配密钥时返回 null 绝不阻断服务启动
    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;

    /**
     * 【作用与原理】唯一构造器，Spring 启动时会自动把容器中已经创建好的 5 个依赖对象依次注入进来。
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
    // 【分区】主对话入口、限流降级回调与推荐提问清单
    // =========================================================================

    /**
     * 【作用与原理】执行一次完整的数字分身对话，方法外围叠加了审计计时、Resilience4j 限流与信号量并发隔离。
     * 【数据流向】校验后的 {@link TwinChatRequest} → 优先尝试 Spring AI 大模型，否则读取 {@link TwinKnowledgeService} 简历快照按意图生成中文回答 →
     * 如为面试邀约则调 {@link VisitorHttpClient} → 调用 {@link TwinSessionManager#recordTurn} 保存本轮记录 → 返回 {@link TwinChatResponseDto}。
     */
    // 【注解】@AuditLog（来自公共库 `ja_lib_common`）：由 `sp_lib_config/.../AuditAspect` 自动拦截记录每次问答耗时与成功/失败状态。
    @AuditLog(module = "twin", action = "数字分身对话处理")
    // 【注解】@RateLimiter（来自 Resilience4j 2.4.0）：读取 `application.yaml` 中名为 `"twinChat"` 的限流配额（order=3 位于外层），
    //   超过周期配额时拦截请求并自动调用同类的 `rateLimitedChatFallback` 返回友好提示，防止恶意高频刷爆大模型额度。
    @RateLimiter(name = "twinChat", fallbackMethod = "rateLimitedChatFallback")
    // 【注解】@Bulkhead（来自 Resilience4j 2.4.0）：使用信号量并发舱壁（`SEMAPHORE`，order=4 位于内层），
    //   限制同一时刻最多有 16 个平台线程进入对话逻辑，避免慢外部接口拖垮整个 Tomcat 线程池。
    @Bulkhead(name = "twinChat", type = Bulkhead.Type.SEMAPHORE)
    public TwinChatResponseDto chat(TwinChatRequest request) {
        // 模式 1：如果环境中已自动装配好真实的 Spring AI 2.0 ChatClient，优先由大模型结合 @Tool 工具回答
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

        // 模式 2：未配置大模型密钥或大模型异常时，走零密钥确定性规则引擎（内部拉取简历受断路器与重试双重保护）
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

        // 保存本轮问答快照到 Redis（规范键 twin:session:<id> + 30 分钟 TTL）或本地内存兜底表
        sessionManager.recordTurn(resolveSessionKey(request), request.question(), answer);
        return new TwinChatResponseDto(answer, List.copyOf(toolsUsed), degraded);
    }

    /**
     * 【作用与原理】当 {@code @RateLimiter} 触发限流或 {@code @Bulkhead} 并发槽位已满时执行的降级方法，
     * 返回通俗友好的中文提示并把 {@code degraded} 置为 {@code true}，避免直接把 500 报错抛给前端。
     * 【规则级别】[框架强制] Resilience4j 的降级方法必须与原方法在同一个类里、返回类型相同、前面的入参一致，并在末尾多接收一个 {@link Throwable}。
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
     * 【作用与原理】返回展示在前端聊天输入框上方的快捷推荐提问列表。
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
    // 【分区】内部辅助方法：会话键提取、代发面试邀约与按主题组织回答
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
                flsp 采用 15 模块平铺式双栈 Monorepo 架构：
                - 前后端公共库对称拆分：后端 ja_lib_common / sp_lib_config 对应前端 da_pkg_common / fl_pkg_widget。
                - 数字分身双路线对照：sp_svc_twin_r4j（经典平台线程 + Resilience4j 完整四件套）与 sp_svc_twin_vt（Java 25 虚拟线程 + ScopedValue + Spring 7 原生重试限流配合 Resilience4j 熔断），两者统一采用 StringRedisTemplate + Jackson 3 JSON 会话存储。
                - 云原生工程实践：Liquibase 版本化建表迁移、@HttpExchange 跨服务接口调用、六边形端口 + CNCF CloudEvents 1.0 双云 Serverless 事件切换（GCP Pub/Sub ↔ 阿里云 EventBridge）与 GraalVM 原生容器镜像。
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
