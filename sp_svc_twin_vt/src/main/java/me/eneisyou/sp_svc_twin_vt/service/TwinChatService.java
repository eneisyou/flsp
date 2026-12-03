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
 * 【L1 文件定位】现代虚拟线程路线数字分身核心对话编排服务（Spring 7 原生 {@code @ConcurrencyLimit(16)} + {@code ScopedValue} 链路贯通）
 * <p>
 * - 职责：在 Java 25 虚拟线程模型下执行完整的数字分身问答编排，重点演示 2026 年 Spring Boot 4 官方推荐的虚拟线程保护范式：
 *   1) <b>为什么虚拟线程入口一定要加 Spring 7 原生 {@code @ConcurrencyLimit(16)}？</b>
 *      启用虚拟线程后，单台服务器可以轻松瞬间接住上万条并发请求，不再受传统 Tomcat 200 线程上限的天然阻挡；
 *      但下游的大模型 API 额度、简历微服务与访客服务连接池仍是有限资源！通过零外部依赖的 {@code @ConcurrencyLimit(16)}
 *      （由 {@code TwinResilienceConfig} 的 {@code @EnableResilientMethods} 激活），可以像温和的水闸一样将同时进入
 *      昂贵外部 I/O 编排的并发虚拟线程数精准控制在 16 以内，多出来的虚拟线程优雅挂起排队而不占用操作系统载体线程；
 *   2) <b>无侵入读取 JDK 25 {@link ScopedValue}</b>：通过 {@link TwinTraceContext#currentTraceId()} 读取由 Controller 放进作用域里的
 *      只读追踪号，串联对话日志与 {@link TwinSessionManager} 写入 Redis 的会话快照；
 *   3) <b>双模智能应答与主流 Redis 持久化</b>：优先支持 Spring AI 2.0 {@code ChatClient} + {@link TwinResumeAiTools}，
 *      无密钥时自动切换确定性知识编排，并统一使用 {@code StringRedisTemplate} + Jackson 3 JSON 续期会话。
 * - 上下游引用：
 *   * 上游入口：{@link me.eneisyou.sp_svc_twin_vt.controller.TwinController#chat}（在 {@code ScopedValue.where(...)} 作用域内调用本服务）；
 *   * 下游协作：{@link TwinKnowledgeService}、{@link VisitorHttpClient}、{@link TwinSessionManager} 与 {@link TwinResumeAiTools}。
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期注入 Logger，配合 TwinTraceContext.currentTraceId() 记录每一条虚拟线程对话的执行轨迹与降级告警。
@Slf4j
// 【注解】@Service：将本编排服务注册为 Spring 业务层单例 Bean，这样容器才能为它生成代理对象，在对话方法执行前后自动包上 @AuditLog 审计日志和 Spring 7 原生 @ConcurrencyLimit(16) 并发闸门保护。
@Service
public class TwinChatService {

    public static final String TOOL_SUBMIT_INVITE = "visitor_http_client.submit_invite";
    public static final String TOOL_INVITE_DEGRADED = "visitor_invite_degraded";
    public static final String TOOL_SPRING_AI_CHAT = "spring_ai.chat_client.tools";

    private final TwinKnowledgeService knowledgeService;
    private final VisitorHttpClient visitorHttpClient;
    private final TwinSessionManager sessionManager;
    private final TwinResumeAiTools resumeAiTools;
    // 通过 ObjectProvider 实现可选注入：仅当部署环境配置了大模型厂商 Starter 并提供 ChatClient.Builder 时才激活 LLM 模式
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
     * 【作用】在虚拟线程并发闸门保护下编排一次完整数字分身问答，自动贯通 {@code ScopedValue} 追踪号并更新 Redis 会话快照。
     */
    // 【注解】@AuditLog：公共库 ja_lib_common 自定义业务审计注解，由 sp_lib_config 的审计切面自动统计对话请求耗时与成败状态。
    @AuditLog(module = "twin", action = "数字分身对话编排")
    // 【注解】@ConcurrencyLimit：Spring Framework 7 原生零外部依赖并发闸门注解（由 TwinResilienceConfig 的 @EnableResilientMethods 激活），将同一时刻进入本方法的虚拟线程最大并发度限制在 16 以内，防止海量轻量虚拟线程瞬间打满下游 LLM 与简历服务资源。
    @ConcurrencyLimit(16)
    public TwinChatResponseDto chat(TwinChatRequest request) {
        String traceId = TwinTraceContext.currentTraceId();
        log.debug("[TwinChat][VT][traceId={}] 开始在虚拟线程中编排数字分身对话 isVirtual={}",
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

        // 模式 2：内置零密钥确定性知识编排（拉取简历受 Spring 7 @Retryable + Resilience4j @CircuitBreaker 混搭保护）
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

        // TwinSessionManager 内部会自动从同一虚拟线程作用域读取 ScopedValue traceId 并一并写入 JSON 快照
        sessionManager.recordTurn(resolveSessionKey(request), request.question(), answer);
        return new TwinChatResponseDto(answer, List.copyOf(toolsUsed), degraded);
    }

    /**
     * 【作用】返回面向前端首屏展示的快捷引导提问清单，对外契约与传统路线模块保持完全一致。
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
                - 公共基座对称解耦：ja_lib_common / sp_lib_config ↔ da_pkg_common / fl_pkg_widget。
                - 数字分身双路线对照：sp_svc_twin_vt（Java 25 虚拟线程 + ScopedValue + Spring 7 原生 @Retryable/@ConcurrencyLimit 混搭 Resilience4j 熔断）与 sp_svc_twin_r4j（经典平台线程 + Resilience4j 完整四件套），两者统一使用 StringRedisTemplate + Jackson 3 JSON 会话管理。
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
