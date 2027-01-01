package me.eneisyou.jaxp.svc_twin_r4j.ai;

// 导入 Lombok 构造器生成注解，自动生成包含两个 final 依赖字段的构造器
import lombok.RequiredArgsConstructor;
// 导入纯 Java 公共契约库中的同进程访客域调用接口与提交指令（定义于 lib_common/.../api/VisitorModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi.SubmitVisitorMessageCommand;
// 导入纯 Java 公共契约库中的简历聚合 DTO 与项目 DTO（定义于 lib_common/.../dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 导入受 Resilience4j 断路器与重试保护的本模块简历知识源服务
import me.eneisyou.jaxp.svc_twin_r4j.service.TwinKnowledgeService;
// 导入 Spring AI 2.0 工具方法与参数描述注解
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
// 导入 Spring 组件注解，将本工具集注册为容器单例 Bean
import org.springframework.stereotype.Component;

// 导入标准语言环境枚举与 Stream 拼接收集器
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 【文件定位】Spring AI 2.0 大模型函数调用工具集（spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/ai/TwinResumeAiTools.java）
 *
 * - 所属层级：后端 AI 数字分身域（Resilience4j 路线）-&gt; AI 工具适配层（{@code ai/}）。
 * - 【作用与原理】
 *   通过 Spring AI 2.0 的 {@code @Tool} 与 {@code @ToolParam} 注解，将本系统的 3 个真实业务能力暴露给外部大模型进行函数调用（Tool Calling）：
 *   1. [#queryResumeProfileSummary()]：读取候选人最新个人简介、技能熟练度与精选项目概览；
 *   2. [#searchPortfolioProjects(String)]：按关键词筛选候选人代表项目与架构亮点；
 *   3. [#submitInterviewInvite(String, String, String, String)]：在面试官明确提出约谈意向时，经同进程 {@link VisitorModuleApi} 登记面试邀约记录。
 *   当运行环境配置了真实大模型并由 {@code TwinChatService#chat} 挂载 {@code .tools(resumeAiTools)} 后，Spring AI 会结合编译参数 {@code -parameters}
 *   （统一配置在根 {@code pom.xml} 的 {@code maven-compiler-plugin}）自动提取每个方法的语义描述和参数名，
 *   生成标准 JSON Schema 发送给大模型；大模型决定调用时回调执行对应 Java 方法并把返回文本融入最终回答。
 * - 【多对多关联文件】
 *   * 注册到 {@code ChatClient} 的调用方：{@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java}（{@code chat()} 模式 1）
 *   * 编译期 {@code -parameters} 参数配置来源：根 {@code pom.xml}（{@code maven-compiler-plugin} 中的 {@code <parameters>true</parameters>}）
 *   * 下游简历知识源：{@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinKnowledgeService.java}
 *   * 下游访客域实现：{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java}（实现 {@code VisitorModuleApi}）
 *   * 对照组镜像文件：{@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/ai/TwinResumeAiTools.java}
 *   * 单元测试验证：{@code spring/svc_twin_r4j/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jChatServiceTest.java#shouldExecuteSpringAiToolsCorrectly}
 */
// 【注解】@Component（来自 Spring Framework）：
//   作用与效果：将本工具集注册为 Spring 容器单例 Bean，供 service/TwinChatService.java 构造器注入后交给 ChatClient。
//   等效说明：与在 @Configuration 类中编写 @Bean 工厂方法等效；使用 @Component 配合自动扫描代码更简洁。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   作用与效果：自动生成包含两个 final 字段（knowledgeService、visitorModuleApi）的全参 public 构造器，同时满足 Spring 自动注入与单元测试直接 new。
//   等效说明：与手写全参构造器完全等效。
@RequiredArgsConstructor
public class TwinResumeAiTools {

    // =========================================================================
    // 【分区】注入的同进程知识源服务与访客域契约接口
    // =========================================================================

    // 作用：本模块简历知识源服务代理 Bean（定义于 service/TwinKnowledgeService.java），底层受 Resilience4j @CircuitBreaker 与 @Retry 保护
    private final TwinKnowledgeService knowledgeService;

    // 作用：同进程访客业务模块公开契约 Bean（定义于 lib_common/.../api/VisitorModuleApi.java）；
    // 在 app_jpa 运行时由 Spring 注入 spring/svc_visitor_jpa/.../service/VisitorService 实例
    private final VisitorModuleApi visitorModuleApi;

    // =========================================================================
    // 【分区】只读查询工具（查询个人摘要与按技术关键词检索项目）
    // =========================================================================

    /**
     * 【作用与原理】只读工具 #1：实时读取候选人的姓名、职业定位、技能熟练度列表与代表项目标题，格式化为单行中文摘要返回给大模型。
     * 底层经过 {@link TwinKnowledgeService#loadResumeBundle()}，在简历模块异常时自动回落到内存快照或内置静态档案。
     *
     * @return 包含候选人姓名、定位、技能列表与代表项目标题的纯文本摘要
     */
    // 【注解】@Tool（来自 Spring AI 2.0）：
    //   作用与效果：将普通 Java 方法声明为大模型可自主调用的工具函数，description 会写入 JSON Schema 作为模型判断是否调用的唯一语义依据。
    //   等效说明：等价于编程式使用 MethodToolCallbackProvider 或 FunctionToolCallback 注册；声明式 @Tool 写法更清晰且零样板代码。
    @Tool(description = "查询候选人 Eneisyou 的最新个人简介、求职状态、技能清单与精选项目概览")
    public String queryResumeProfileSummary() {
        // 通过带 Resilience4j 保护的同进程知识源拉取最新简历聚合 DTO
        ResumeBundleDto bundle = knowledgeService.loadResumeBundle().bundle();
        // 将技能清单拼接为 "技能名(熟练度%), ..." 文本
        String skills = bundle.skills().stream()
                .map(s -> s.name() + "(" + s.proficiency() + "%)")
                .collect(Collectors.joining(", "));
        // 将代表项目标题拼接为 "项目A / 项目B" 文本
        String projects = bundle.projects().stream()
                .map(ProjectDto::title)
                .collect(Collectors.joining(" / "));
        // 返回结构化单行摘要供大模型作为回答事实依据
        return "姓名：%s | 定位：%s | 技能：%s | 项目：%s".formatted(
                bundle.profile().fullName(),
                bundle.profile().headline(),
                skills,
                projects
        );
    }

    /**
     * 【作用与原理】只读工具 #2：按大模型传入的关键词对全部项目的标题、摘要与技术栈标签做大小写不敏感匹配，
     * 返回符合条件的项目清单，辅助大模型回答技术实战追问。
     *
     * @param keyword 大模型提取的检索关键词（允许为 {@code null} 或空白，为空时返回全部项目）
     * @return 多行匹配项目列表文本；无匹配结果时返回显式未命中提示
     */
    // 【注解】@Tool（来自 Spring AI 2.0）：将本方法注册为按关键词检索作品集的工具函数。
    @Tool(description = "按技术栈或关键词检索候选人的代表性项目与核心架构亮点")
    public String searchPortfolioProjects(
            // 【注解】@ToolParam（来自 Spring AI 2.0）：
            //   作用与效果：为参数提供自然语言说明，配合根 pom.xml 中 maven-compiler-plugin 统一开启的
            //   javac -parameters 编译选项，将真实参数名 "keyword" 与描述一起写入 JSON Schema 发给大模型（未开 -parameters 会退化为 arg0）。
            //   等效说明：省略 @ToolParam 仍可保留参数名，但缺少语义提示会降低大模型传参准确性。
            // 参数含义：用于过滤项目标题、摘要和技术栈标签的检索关键词（由外部大模型或单元测试传入）
            @ToolParam(description = "检索关键词，例如 Java、React、Spring AI、Serverless 或 MyBatis")
            String keyword
    ) {
        // 将关键词统一去首尾空白并按 Locale.ROOT 转小写；为 null 时视作空字符串以匹配全部项目
        String normalized = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        // 通过带熔断与重试保护的知识源拉取全量简历包
        ResumeBundleDto bundle = knowledgeService.loadResumeBundle().bundle();
        // 按标题、摘要或技术栈标签包含关键词进行筛选，并逐行排版输出
        String matched = bundle.projects().stream()
                .filter(p -> normalized.isEmpty()
                        || p.title().toLowerCase(Locale.ROOT).contains(normalized)
                        || p.summary().toLowerCase(Locale.ROOT).contains(normalized)
                        || (p.techStack() != null && p.techStack().stream()
                        .anyMatch(t -> t.toLowerCase(Locale.ROOT).contains(normalized))))
                .map(p -> "- %s：%s".formatted(p.title(), p.summary()))
                .collect(Collectors.joining("\n"));
        // 未命中任何项目时返回明确提示，避免返回空串导致大模型猜测编造
        return matched.isEmpty() ? "未检索到包含关键词 [" + keyword + "] 的项目。" : matched;
    }

    // =========================================================================
    // 【分区】跨模块写操作工具（经同进程 VisitorModuleApi 代交面试邀约）
    // =========================================================================

    /**
     * 【作用与原理】写操作工具 #3：仅当面试官明确提出约谈或面试意向时，由大模型提取姓名、公司、联系方式和说明，
     * 组装 {@link SubmitVisitorMessageCommand} 并通过同进程 {@link VisitorModuleApi#submitMessage} 持久化到 {@code visitor.t_visitor_message}。
     *
     * @param visitorName 面试官或访客姓名（对应 {@code SubmitVisitorMessageCommand.visitorName}）
     * @param company     所属公司或招聘团队名称（对应 {@code SubmitVisitorMessageCommand.company}）
     * @param contact     面试官联系方式如邮箱、微信或 LinkedIn（对应 {@code SubmitVisitorMessageCommand.contact}）
     * @param message     邀约正文或期望沟通时间说明（对应 {@code SubmitVisitorMessageCommand.content}）
     * @return 向大模型确认面试邀约已登记成功的中文回执
     */
    // 【注解】@Tool（来自 Spring AI 2.0）：暴露带持久化副作用的写操作工具，并在 description 中明确触发条件以防闲聊误触发。
    @Tool(description = "当面试官明确提出约谈或面试意向时，向访客服务提交一条正式面试邀约记录")
    public String submitInterviewInvite(
            // 【注解】@ToolParam（来自 Spring AI 2.0）：说明参数 visitorName 用于传入面试官或访客姓名
            // 参数含义：面试官姓名，写入 SubmitVisitorMessageCommand.visitorName
            @ToolParam(description = "面试官或访客姓名") String visitorName,
            // 【注解】@ToolParam（来自 Spring AI 2.0）：说明参数 company 用于传入所属公司或招聘团队名称
            // 参数含义：所属公司或招聘团队名称，写入 SubmitVisitorMessageCommand.company
            @ToolParam(description = "所属公司或团队名称") String company,
            // 【注解】@ToolParam（来自 Spring AI 2.0）：说明参数 contact 用于传入邮箱、微信或 LinkedIn 等有效联系方式
            // 参数含义：面试官联系方式，写入 SubmitVisitorMessageCommand.contact
            @ToolParam(description = "联系方式（邮箱/微信/LinkedIn）") String contact,
            // 【注解】@ToolParam（来自 Spring AI 2.0）：说明参数 message 用于传入邀约正文及期望沟通时段
            // 参数含义：邀约说明正文，写入 SubmitVisitorMessageCommand.content
            @ToolParam(description = "邀约说明或期望沟通时间") String message
    ) {
        // 构造同进程访客提交指令（定义于 lib_common/.../api/VisitorModuleApi.java），
        // 固定 role = "Interviewer"、messageType = "INTERVIEW_INVITE"，并以 "twin-ai-tool" 作为访客模块限流 clientKey
        visitorModuleApi.submitMessage(new SubmitVisitorMessageCommand(
                visitorName, company, "Interviewer", contact, "INTERVIEW_INVITE", message
        ), "twin-ai-tool");
        // 返回确认回执文本供大模型组织回复给面试官
        return "已成功为 %s（%s）登记面试邀约，联系方式：%s。".formatted(visitorName, company, contact);
    }
}
