package me.eneisyou.sp_svc_twin.ai;

import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.sp_svc_twin.client.VisitorHttpClient;
import me.eneisyou.sp_svc_twin.dto.TwinVisitorInviteRequest;
import me.eneisyou.sp_svc_twin.service.TwinKnowledgeService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 【L1 文件定位】Spring AI 2.0 函数调用工具集（Tool Calling —— {@code @Tool} + {@code @ToolParam} 实战）
 * <p>
 * - 职责：将本系统的真实业务能力（查询最新简历、按关键词检索项目、代面试官提交邀约）封装为大模型可自动识别与调用的
 *   标准化 JSON Schema 工具，实现 AI Agent 与微服务的深度联动。
 * - 工作原理（Function Calling 执行链路）：
 *   1) 当接入任意 LLM（Gemini / OpenAI / Anthropic）并配置 {@code ChatClient} 后，把本 Bean 传入 {@code .tools(resumeAiTools)}；
 *   2) Spring AI 2.0 自动读取 {@link Tool#description()} 和 {@link ToolParam#description()} 生成 JSON Schema 发给大模型；
 *   3) 大模型判断需要查实时数据时返回 Tool Call 指令，Spring AI 反射调用下方 Java 方法并把结果回传模型生成最终回答！
 * - 上下游引用：
 *   * 消费方：{@code TwinChatService}（有 LLM Key 时注册进 {@code ChatClient}，无 Key 时亦可直接作为结构化工具能力验证）；
 *   * 下游依赖：{@link TwinKnowledgeService}（带 Resilience4j 断路器保护）与 {@link VisitorHttpClient}。
 */
// 【注解】@Component：将本 AI 工具集注册为 Spring 容器单例 Bean，供 TwinChatService 注入并传入 ChatClient.prompt().tools(...)
@Component
// 【注解】@RequiredArgsConstructor：Lombok 编译期为 final 字段生成构造器，由 Spring 自动完成构造器注入（不可变且易于纯单测）
@RequiredArgsConstructor
public class TwinResumeAiTools {

    private final TwinKnowledgeService knowledgeService;
    private final VisitorHttpClient visitorHttpClient;

    /**
     * 【作用】声明大模型工具 #1：实时读取候选人的个人定位、技能与代表项目摘要。
     * 【原理】{@code description} 是写给大模型看的“工具使用说明书”，写得越准确、语义边界越清晰，LLM 调错工具的概率越低！
     * 【性质】[Spring AI 2.0 规范] 相比 Spring AI 1.x 旧版基于 {@code java.util.function.Function} Bean 的繁琐写法，
     *         Spring AI 2.0 统一推荐直接在普通方法上标注 {@code @Tool}，简洁且支持多参数。
     */
    // 【注解】@Tool：Spring AI 2.0 核心函数调用注解，将本 Java 方法自动暴露为大模型可识别的 Function Calling Tool
    //   - 底层机制：MethodToolCallbackProvider 扫描所有 @Tool 方法，提取方法名、description 与参数 Schema 生成 OpenAI/Gemini 兼容 JSON Schema；
    //   - [规范] description 直接决定 LLM 路由准确率，需明确写出适用场景与返回内容。
    @Tool(description = "查询候选人 Eneisyou 的最新个人简介、求职状态、技能清单与精选项目概览")
    public String queryResumeProfileSummary() {
        ResumeBundleDto bundle = knowledgeService.loadResumeKnowledge().bundle();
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
     * 【作用】声明大模型工具 #2：按技术栈或领域关键词筛选候选人的具体项目作品。
     * 【原理】{@link ToolParam} 为每个参数补充语义描述与 {@code required = true} 约束，
     *         配合根 {@code build.gradle.kts} 开启的 {@code -parameters} 编译参数，Spring AI 2.0 精准生成参数 Schema。
     */
    // 【注解】@Tool：暴露“按关键词检索作品集项目”工具给大模型按需调用
    @Tool(description = "按技术栈或关键词检索候选人的代表性项目与核心架构亮点")
    public String searchPortfolioProjects(
            // 【注解】@ToolParam：Spring AI 2.0 参数元信息注解，为生成的 JSON Schema 属性注入 description 与默认 required=true 约束
            //   - [联动] 配合根 build.gradle.kts 的 `-parameters` 编译选项，保证运行期反射读取到真实形参名 "keyword" 而非 "arg0"。
            @ToolParam(description = "检索关键词，例如 Java、Flutter、Spring AI、Serverless 或 MyBatis")
            String keyword
    ) {
        String normalized = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        ResumeBundleDto bundle = knowledgeService.loadResumeKnowledge().bundle();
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
     * 【作用】声明大模型工具 #3：代表面试官通过 {@code @HttpExchange} 向 {@code sp_svc_visitor} 写入正式面试邀约。
     */
    // 【注解】@Tool：暴露“跨服务代发面试邀约”写操作工具给大模型调用
    @Tool(description = "当面试官明确提出约谈或面试意向时，向访客服务提交一条正式面试邀约记录")
    public String submitInterviewInvite(
            // 【注解】@ToolParam：声明必填参数 visitorName 的语义说明，引导大模型从对话中提取面试官姓名
            @ToolParam(description = "面试官或访客姓名") String visitorName,
            // 【注解】@ToolParam：声明必填参数 company 的语义说明，引导大模型提取所属公司/团队
            @ToolParam(description = "所属公司或团队名称") String company,
            // 【注解】@ToolParam：声明必填参数 contact 的语义说明，引导大模型提取邮箱/微信等联系方式
            @ToolParam(description = "联系方式（邮箱/微信/LinkedIn）") String contact,
            // 【注解】@ToolParam：声明必填参数 message 的语义说明，引导大模型汇总邀约正文与期望时间
            @ToolParam(description = "邀约说明或期望沟通时间") String message
    ) {
        visitorHttpClient.submitMessage(new TwinVisitorInviteRequest(
                visitorName, company, "Interviewer", contact, "INTERVIEW_INVITE", message
        ));
        return "已成功为 %s（%s）登记面试邀约，联系方式：%s。".formatted(visitorName, company, contact);
    }
}
