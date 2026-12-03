package me.eneisyou.sp_svc_twin_r4j.ai;

import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.sp_svc_twin_r4j.client.VisitorHttpClient;
import me.eneisyou.sp_svc_twin_r4j.dto.TwinVisitorInviteRequest;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 【L1 文件定位】Spring AI 2.0 函数调用工具集（{@code @Tool} + {@code @ToolParam} 大模型工具路由实战）
 * <p>
 * - 职责：将本系统的真实业务能力（拉取受熔断保护的最新简历摘要、按关键词检索代表项目、代面试官提交面试邀约）
 *   声明为标准化的 Function Calling 工具，使任意兼容 OpenAI 或 Gemini 协议的大模型都可以按需自主决定调用哪个后端能力。
 * - 工作原理：当 {@code TwinChatService} 将本 Bean 挂载到 {@code ChatClient.prompt().tools(resumeAiTools)} 后，
 *   Spring AI 2.0 会结合根目录编译选项 {@code -parameters} 提取每个方法的自然语言说明与参数名，自动生成 JSON Schema 发送给大模型；
 *   大模型需要实时数据时返回工具调用指令，Spring AI 反射执行对应的 Java 方法并把结果回喂模型生成最终回答。
 * - 上下游引用：
 *   * 消费方：{@link me.eneisyou.sp_svc_twin_r4j.service.TwinChatService} 在接入真实大模型时将其注册为工具集；
 *   * 下游依赖：{@link TwinKnowledgeService#loadResumeBundle()}（带 Resilience4j 断路器与重试保护）与 {@link VisitorHttpClient}。
 */
// 【注解】@Component：将本 Spring AI 工具集注册为 Spring 容器单例 Bean，便于被 TwinChatService 构造器注入并传递给 ChatClient 挂载。
@Component
// 【注解】@RequiredArgsConstructor：Lombok 自动为所有 final 字段生成构造器，保证依赖关系在构造阶段即完成注入且不可变，方便纯单元测试直接实例化。
@RequiredArgsConstructor
public class TwinResumeAiTools {

    private final TwinKnowledgeService knowledgeService;
    private final VisitorHttpClient visitorHttpClient;

    /**
     * 【作用】向大模型暴露第 1 个只读工具：实时拉取候选人的个人定位、技能列表与代表项目概览。
     */
    // 【注解】@Tool：Spring AI 2.0 核心函数调用声明注解，将本普通 Java 方法自动包装成大模型可识别的工具定义，description 文本越清晰精准，大模型路由调用的准确率就越高。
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
     * 【作用】向大模型暴露第 2 个只读工具：根据技术栈或架构关键词精准过滤候选人的代表项目清单。
     */
    // 【注解】@Tool：将按关键词检索作品集的能力暴露给大模型，当面试官追问某项具体技术实战经验时由模型主动触发调用。
    @Tool(description = "按技术栈或关键词检索候选人的代表性项目与核心架构亮点")
    public String searchPortfolioProjects(
            // 【注解】@ToolParam：Spring AI 2.0 参数元信息注解，配合根工程开启的 -parameters 编译选项，为生成的 JSON Schema 精准注入参数名称 "keyword"、业务说明以及必填校验。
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
     * 【作用】向大模型暴露第 3 个跨服务写操作工具：在面试官明确提出约谈请求时，经由 {@link VisitorHttpClient} 向访客微服务登记正式面试邀约。
     */
    // 【注解】@Tool：向大模型暴露跨微服务代发面试邀约的写操作工具，并在描述中明确限定触发前提为“面试官明确提出约谈或面试意向”。
    @Tool(description = "当面试官明确提出约谈或面试意向时，向访客服务提交一条正式面试邀约记录")
    public String submitInterviewInvite(
            // 【注解】@ToolParam：引导大模型从多轮自然语言对话中提取面试官或访客姓名并作为必填参数传入。
            @ToolParam(description = "面试官或访客姓名") String visitorName,
            // 【注解】@ToolParam：引导大模型提取面试官所属公司或招聘团队名称，用于后端登记与后台展示。
            @ToolParam(description = "所属公司或团队名称") String company,
            // 【注解】@ToolParam：引导大模型提取邮箱、微信或 LinkedIn 等有效回访联系方式，确保候选人能够顺利回复。
            @ToolParam(description = "联系方式（邮箱/微信/LinkedIn）") String contact,
            // 【注解】@ToolParam：引导大模型汇总提炼后的面试邀约正文及期望沟通时段，避免把无关寒暄原样入库。
            @ToolParam(description = "邀约说明或期望沟通时间") String message
    ) {
        visitorHttpClient.submitMessage(new TwinVisitorInviteRequest(
                visitorName, company, "Interviewer", contact, "INTERVIEW_INVITE", message
        ));
        return "已成功为 %s（%s）登记面试邀约，联系方式：%s。".formatted(visitorName, company, contact);
    }
}
