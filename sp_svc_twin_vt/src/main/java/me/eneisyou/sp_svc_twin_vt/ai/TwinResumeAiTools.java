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
 * 【L1 文件定位】Spring AI 2.0 函数调用工具集（虚拟线程路线 {@code @Tool} + {@code @ToolParam} 工具编排实战）
 * <p>
 * - 职责：将候选人的实时简历摘要查询、按技术栈关键词筛选作品集以及代面试官登记邀约三大后端业务能力，
 *   通过 Spring AI 2.0 声明式注解暴露为大模型可自动发现和回调的标准 JSON Schema 工具。
 * - 虚拟线程协同优势：大模型在一次对话中经常会连续发起多轮工具调用（先查简历、再搜项目、最后提交邀约），
 *   在 Java 25 虚拟线程下这些阻塞式 HTTP 工具回调都能以极低内存代价并发推进而不阻塞操作系统平台线程。
 * - 上下游引用：
 *   * 消费方：{@link me.eneisyou.sp_svc_twin_vt.service.TwinChatService} 在接入真实大模型时通过 {@code .tools(resumeAiTools)} 注册；
 *   * 下游依赖：{@link TwinKnowledgeService#loadResumeBundle()}（受 Spring 7 重试与 Resilience4j 断路器混搭保护）与 {@link VisitorHttpClient}。
 */
// 【注解】@Component：将本 Spring AI 2.0 工具集注册为 Spring 容器单例 Bean，便于 TwinChatService 通过构造器注入并挂载给 ChatClient。
@Component
// 【注解】@RequiredArgsConstructor：Lombok 自动为所有 final 依赖字段生成构造器，保证依赖不可变且易于纯单元测试直接实例化。
@RequiredArgsConstructor
public class TwinResumeAiTools {

    private final TwinKnowledgeService knowledgeService;
    private final VisitorHttpClient visitorHttpClient;

    /**
     * 【作用】声明大模型只读工具 #1：实时读取候选人最新个人定位、技能熟练度列表与精选项目概览。
     */
    // 【注解】@Tool：Spring AI 2.0 核心函数调用注解，框架会在运行期读取 description 自动生成工具说明书 JSON Schema 发给大模型以引导准确调用。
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
     * 【作用】声明大模型只读工具 #2：按指定技术栈或业务领域关键词筛选候选人的代表性项目列表。
     */
    // 【注解】@Tool：将按关键词精准检索代表项目的能力暴露给大模型，帮助模型在回答技术深度追问时引用真实项目细节。
    @Tool(description = "按技术栈或关键词检索候选人的代表性项目与核心架构亮点")
    public String searchPortfolioProjects(
            // 【注解】@ToolParam：Spring AI 2.0 参数元信息注解，结合根工程开启的 -parameters 编译参数，为生成的 JSON Schema 精确写入参数名 "keyword" 与语义提示。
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
     * 【作用】声明大模型写操作工具 #3：在面试官明确提出面试或约谈需求时，代其通过 {@link VisitorHttpClient} 向访客微服务写入正式邀约记录。
     */
    // 【注解】@Tool：向大模型暴露跨微服务代发面试邀约的写操作工具，并在描述中限定仅当面试官明确提出约谈意向时才允许触发。
    @Tool(description = "当面试官明确提出约谈或面试意向时，向访客服务提交一条正式面试邀约记录")
    public String submitInterviewInvite(
            // 【注解】@ToolParam：声明必填参数 visitorName 的语义说明，指导大模型从自然语言对话中准确抽取面试官姓名。
            @ToolParam(description = "面试官或访客姓名") String visitorName,
            // 【注解】@ToolParam：声明必填参数 company 的语义说明，指导大模型提取面试官所在的公司或招聘团队。
            @ToolParam(description = "所属公司或团队名称") String company,
            // 【注解】@ToolParam：声明必填参数 contact 的语义说明，指导大模型提取邮箱、微信或 LinkedIn 等有效联系方式。
            @ToolParam(description = "联系方式（邮箱/微信/LinkedIn）") String contact,
            // 【注解】@ToolParam：声明必填参数 message 的语义说明，指导大模型整理清晰的邀约正文与期望沟通时间段。
            @ToolParam(description = "邀约说明或期望沟通时间") String message
    ) {
        visitorHttpClient.submitMessage(new TwinVisitorInviteRequest(
                visitorName, company, "Interviewer", contact, "INTERVIEW_INVITE", message
        ));
        return "已成功为 %s（%s）登记面试邀约，联系方式：%s。".formatted(visitorName, company, contact);
    }
}
