package me.eneisyou.sp_svc_twin.service;

import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.annotation.AuditLog;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.sp_svc_twin.ai.TwinResumeAiTools;
import me.eneisyou.sp_svc_twin.client.VisitorHttpClient;
import me.eneisyou.sp_svc_twin.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin.dto.TwinVisitorInviteRequest;
import me.eneisyou.sp_svc_twin.redis.TwinSessionStore;
import me.eneisyou.sp_svc_twin.service.TwinKnowledgeService.KnowledgeSnapshot;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 【L1 文件定位】数字分身对话核心编排服务（可选 Spring AI 2.0 {@code ChatClient} + 确定性规则引擎双模架构）
 * <p>
 * - 职责：
 *   1) 若部署环境接入了真实大模型 Starter（如 Gemini / OpenAI）并提供 {@code ChatClient.Builder} Bean，
 *      自动启用 Spring AI 2.0 {@code ChatClient} + {@link TwinResumeAiTools}（{@code @Tool} Function Calling）生成智能回答；
 *   2) 若未配置大模型 API Key（本地开发/免费托管场景），零报错自动走内置确定性知识编排引擎，同样实时调用
 *      {@link TwinKnowledgeService}（带 Resilience4j 断路器）与 {@link VisitorHttpClient}；
 *   3) 每次对话结束将上下文写入 {@link TwinSessionStore}（{@code @RedisHash} 优先 + 内存兜底）。
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期生成 SLF4J Logger 用于记录 LLM 降级与跨服务调用告警
@Slf4j
// 【注解】@Service：将本数字分身核心编排类注册为 Spring 业务层单例 Bean（支持 @AuditLog 切面代理）
@Service
public class TwinChatService {

    public static final String TOOL_SUBMIT_INVITE = "visitor_http_client.submit_invite";
    public static final String TOOL_INVITE_DEGRADED = "visitor_invite_degraded";
    public static final String TOOL_SPRING_AI_CHAT = "spring_ai.chat_client.tools";

    private final TwinKnowledgeService knowledgeService;
    private final VisitorHttpClient visitorHttpClient;
    private final TwinSessionStore sessionStore;
    private final TwinResumeAiTools resumeAiTools;
    // 【原理】ObjectProvider 实现“可选依赖注入”：引入模型厂商 Starter 且配好 API Key 时有值；未配置时为 null，绝不阻断启动！
    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;

    public TwinChatService(
            TwinKnowledgeService knowledgeService,
            VisitorHttpClient visitorHttpClient,
            TwinSessionStore sessionStore,
            TwinResumeAiTools resumeAiTools,
            ObjectProvider<ChatClient.Builder> chatClientBuilderProvider
    ) {
        this.knowledgeService = knowledgeService;
        this.visitorHttpClient = visitorHttpClient;
        this.sessionStore = sessionStore;
        this.resumeAiTools = resumeAiTools;
        this.chatClientBuilderProvider = chatClientBuilderProvider;
    }

    // 【注解】@AuditLog：公共库 ja_lib_common 自定义审计切面注解，自动采集数字分身对话请求的耗时与异常状态
    //   - 底层机制：由 spring-boot-starter-aspectj 与 sp_lib_config 的 AuditLogAspect 环绕通知拦截。
    @AuditLog(module = "twin", action = "数字分身对话编排")
    public TwinChatResponseDto chat(TwinChatRequest request) {
        // 模式 1：若环境已配置真实 Spring AI 2.0 ChatClient 模型厂商，优先交由大模型自动编排 @Tool 工具调用
        ChatClient.Builder aiBuilder = chatClientBuilderProvider != null
                ? chatClientBuilderProvider.getIfAvailable()
                : null;
        if (aiBuilder != null) {
            try {
                String llmAnswer = aiBuilder.build()
                        .prompt()
                        .system("你是资深全栈工程师 Eneisyou 的面试数字分身，请基于工具返回的真实简历数据专业、简洁地回答面试官问题。")
                        .user(request.question())
                        .tools(resumeAiTools) // 【联动】挂载 Spring AI 2.0 @Tool 工具集
                        .call()
                        .content();
                if (llmAnswer != null && !llmAnswer.isBlank()) {
                    sessionStore.recordTurn(resolveSessionKey(request), request.question(), llmAnswer);
                    return new TwinChatResponseDto(llmAnswer, List.of(TOOL_SPRING_AI_CHAT), false);
                }
            } catch (Exception ex) {
                log.warn("[TwinChat] 外部 LLM 调用失败，自动降级为本地确定性知识引擎 err={}", ex.getMessage());
            }
        }

        // 模式 2：内置零密钥确定性编排引擎（实时走 Resilience4j 保护的跨服务调用）
        KnowledgeSnapshot snapshot = knowledgeService.loadResumeKnowledge();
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

        // 【联动】将本轮问答上下文写入 Redis @RedisHash（或内存降级存储），刷新 30 分钟会话 TTL
        sessionStore.recordTurn(resolveSessionKey(request), request.question(), answer);
        return new TwinChatResponseDto(answer, List.copyOf(toolsUsed), degraded);
    }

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
            log.warn("[TwinChat] 调用 sp_svc_visitor 提交邀约失败，触发降级: {}", ex.getMessage());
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
                - 4 个 Spring Boot 4 + Java 25 微服务：sp_svc_resume（JPA+MyBatis 对照）、sp_svc_visitor（虚拟线程+ScopedValue）、sp_svc_twin（Resilience4j+@RedisHash+Spring AI 2.0）、sp_svc_admin（Thymeleaf SSR+Spring 7 @Retryable）。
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
