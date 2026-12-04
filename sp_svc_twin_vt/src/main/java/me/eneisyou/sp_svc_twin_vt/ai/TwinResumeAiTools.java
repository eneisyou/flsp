package me.eneisyou.sp_svc_twin_vt.ai;

import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.sp_svc_twin_vt.client.VisitorHttpClient;
import me.eneisyou.sp_svc_twin_vt.dto.TwinVisitorInviteRequest;
import me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 【文件定位】Spring AI 2.0 函数调用工具集（sp_svc_twin_vt/.../ai/TwinResumeAiTools.java）
 * <p>
 * - 所属层级：后端 AI 工具适配层（ai/）。
 * - 【作用与原理】
 *   把本服务的三个真实业务能力——查询候选人实时简历摘要、按技术栈关键词筛选作品集、代面试官向访客服务提交面试邀约——
 *   通过 Spring AI 2.0 的 {@code @Tool} 和 {@code @ToolParam} 声明出来。
 *   当系统接入真实大模型时，Spring AI 会自动把方法名、中文描述与参数说明转换成标准 JSON Schema 传给大模型，
 *   让大模型按需决定调用哪个 Java 方法并把返回结果融入最终回答。
 * - 【对比学习】
 *   在 Java 25 虚拟线程模式下，大模型一次对话中即使连续发起多轮阻塞式 HTTP 工具回调（先查简历、再搜项目、再提邀约），
 *   每次网络等待期间虚拟线程都会自动让出底层操作系统线程，既保持同步代码的简洁易读，又不会像传统平台线程那样白白占用珍贵线程资源。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code knowledgeService}：定义在 {@code service/TwinKnowledgeService.java}，由 Spring 扫描 {@code @Service} 并外包 Resilience4j 断路器与 Spring 7 重试代理后注入；</li>
 *     <li>{@code visitorHttpClient}：接口定义在 {@code client/VisitorHttpClient.java}，动态代理实例由 {@code config/TwinHttpClientConfig#visitorHttpClient} 注册。</li>
 *   </ul>
 * - 【调用链路】
 *   {@code TwinChatService#chat}（有真实大模型时通过 {@code .tools(resumeAiTools)} 注册）→ 大模型回调本类 {@code @Tool} 方法 →
 *   {@link TwinKnowledgeService#loadResumeBundle()} 或 {@link VisitorHttpClient#submitMessage} → 返回纯文本供大模型组织回复。
 */
// 【注解】@Component（来自 Spring Framework）：将本工具集注册为 Spring 容器单例 Bean，供 `TwinChatService` 构造器注入后交给 `ChatClient`。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：自动生成包含所有 `final` 字段的构造器，既满足 Spring 构造器注入，也方便单元测试直接 `new`。
@RequiredArgsConstructor
public class TwinResumeAiTools {

    // =========================================================================
    // 【分区】注入的下游知识源服务与访客 HTTP 客户端
    // =========================================================================

    // 【依赖来源】受外层断路器与内层重试保护的简历知识源服务 Bean（定义在 `service/TwinKnowledgeService.java`）
    private final TwinKnowledgeService knowledgeService;
    // 【依赖来源】访客微服务声明式 HTTP 代理 Bean（由 `config/TwinHttpClientConfig#visitorHttpClient` 注册）
    private final VisitorHttpClient visitorHttpClient;

    // =========================================================================
    // 【分区】暴露给大模型的三个 Spring AI 2.0 工具方法
    // =========================================================================

    /**
     * 【作用与原理】只读工具 #1：向大模型提供候选人最新的个人简介、技能熟练度列表和精选项目概览。
     * 底层走 {@link TwinKnowledgeService#loadResumeBundle()}，即使简历微服务离线也能自动命中缓存或静态兜底数据。
     */
    // 【注解】@Tool（来自 Spring AI 2.0）：把当前 Java 方法声明为大模型可调用的工具，框架会把 `description` 生成工具说明书发给大模型。
    @Tool(description = "查询候选人 Eneisyou 的最新个人简介、求职状态、技能清单与精选项目概览")
    public String queryResumeProfileSummary() {
        ResumeBundleDto bundle = knowledgeService.loadResumeBundle().bundle();
        String skills = bundle.skills().stream()
                .map(s -> s.name() + "(" + s.proficiency() + "%)")
                .collect(Collectors.joining(", "));
        String projects = bundle.projects().stream()
                .map(ProjectDto::title)
                .collect(Collectors.joining(" / "));
        return "姓名：%s | 定位：%s | 技能：%s | 项目：%s".formatted(
                bundle.profile().fullName(),
                bundle.profile().headline(),
                skills,
                projects
        );
    }

    /**
     * 【作用与原理】只读工具 #2：按技术栈或业务关键词筛选候选人的代表项目列表，帮助大模型在回答技术深度追问时引用真实项目细节。
     */
    // 【注解】@Tool（来自 Spring AI 2.0）：声明按关键词检索作品集的工具方法，供大模型按需查询具体项目。
    @Tool(description = "按技术栈或关键词检索候选人的代表性项目与核心架构亮点")
    public String searchPortfolioProjects(
            // 【注解】@ToolParam（来自 Spring AI 2.0）：结合根工程开启的 `-parameters` 编译选项，
            //   在生成的 JSON Schema 中精确写入参数名 `keyword` 与中文语义提示，引导大模型传入准确关键词。
            @ToolParam(description = "检索关键词，例如 Java、Flutter、Spring AI、Serverless 或 MyBatis")
            String keyword
    ) {
        String normalized = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        ResumeBundleDto bundle = knowledgeService.loadResumeBundle().bundle();
        String matched = bundle.projects().stream()
                .filter(p -> normalized.isEmpty()
                        || p.title().toLowerCase(Locale.ROOT).contains(normalized)
                        || p.summary().toLowerCase(Locale.ROOT).contains(normalized)
                        || (p.techStack() != null && p.techStack().stream()
                        .anyMatch(t -> t.toLowerCase(Locale.ROOT).contains(normalized))))
                .map(p -> "- %s：%s".formatted(p.title(), p.summary()))
                .collect(Collectors.joining("\n"));
        return matched.isEmpty() ? "未检索到包含关键词 [" + keyword + "] 的项目。" : matched;
    }

    /**
     * 【作用与原理】写操作工具 #3：仅在面试官明确表达约谈或面试意向时，由大模型提取姓名、公司、联系方式和说明，
     * 通过 {@link VisitorHttpClient} 向访客微服务登记一条正式的面试邀约记录。
     */
    // 【注解】@Tool（来自 Spring AI 2.0）：暴露跨服务提交面试邀约的写操作工具，并在描述中限制触发条件防止误调用。
    @Tool(description = "当面试官明确提出约谈或面试意向时，向访客服务提交一条正式面试邀约记录")
    public String submitInterviewInvite(
            // 【注解】@ToolParam（来自 Spring AI 2.0）：说明 `visitorName` 参数含义，指导大模型从对话中提取面试官姓名。
            @ToolParam(description = "面试官或访客姓名") String visitorName,
            // 【注解】@ToolParam（来自 Spring AI 2.0）：说明 `company` 参数含义，指导大模型提取所属公司或招聘团队名称。
            @ToolParam(description = "所属公司或团队名称") String company,
            // 【注解】@ToolParam（来自 Spring AI 2.0）：说明 `contact` 参数含义，指导大模型提取邮箱、微信或 LinkedIn 等联系方式。
            @ToolParam(description = "联系方式（邮箱/微信/LinkedIn）") String contact,
            // 【注解】@ToolParam（来自 Spring AI 2.0）：说明 `message` 参数含义，指导大模型整理清晰的邀约正文与期望沟通时间。
            @ToolParam(description = "邀约说明或期望沟通时间") String message
    ) {
        visitorHttpClient.submitMessage(new TwinVisitorInviteRequest(
                visitorName, company, "Interviewer", contact, "INTERVIEW_INVITE", message
        ));
        return "已成功为 %s（%s）登记面试邀约，联系方式：%s。".formatted(visitorName, company, contact);
    }
}
