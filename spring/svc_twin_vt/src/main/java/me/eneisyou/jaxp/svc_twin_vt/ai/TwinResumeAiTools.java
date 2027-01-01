package me.eneisyou.jaxp.svc_twin_vt.ai;

// 导入 Lombok 构造器生成注解，自动生成包含两个 final 依赖字段的构造器
import lombok.RequiredArgsConstructor;
// 导入纯 Java 公共契约库中的同进程访客域调用接口与提交指令（定义于 lib_common/.../api/VisitorModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi.SubmitVisitorMessageCommand;
// 导入纯 Java 公共契约库中的简历聚合 DTO 与项目 DTO（定义于 lib_common/.../dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 导入受断路器与 Spring 7 重试保护的本模块简历知识源服务
import me.eneisyou.jaxp.svc_twin_vt.service.TwinKnowledgeService;
// 导入 Spring AI 2.0 工具声明注解，将 Java 方法暴露给外部大模型进行函数调用（Function Calling / Tool Calling）
import org.springframework.ai.tool.annotation.Tool;
// 导入 Spring AI 2.0 工具参数描述注解，用于在生成的 JSON Schema 中向大模型说明每个入参的语义
import org.springframework.ai.tool.annotation.ToolParam;
// 导入 Spring 组件注解，注册本工具集为容器单例 Bean
import org.springframework.stereotype.Component;

// 导入标准语言环境枚举，执行大小写不敏感匹配时固定使用 Locale.ROOT 避免区域设置差异
import java.util.Locale;
// 导入 Stream 拼接收集器，用于将技能列表与项目列表格式化为供大模型阅读的纯文本
import java.util.stream.Collectors;

/**
 * 【文件定位】Spring AI 2.0 函数调用工具集（spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/ai/TwinResumeAiTools.java）
 *
 * - 所属层级：后端 AI 数字分身域（虚拟线程路线）-&gt; AI 工具适配层（{@code ai/}）。
 * - 【作用与原理】
 *   通过 Spring AI 2.0 的 {@code @Tool} 与 {@code @ToolParam} 注解，把本系统三个真实业务操作暴露给外部大模型：
 *   1. [#queryResumeProfileSummary()]：读取候选人最新简介、技能熟练度与代表项目概览；
 *   2. [#searchPortfolioProjects(String)]：按关键词筛选候选人代表项目与简介；
 *   3. [#submitInterviewInvite(String, String, String, String)]：在面试官明确提出约谈时，通过同进程 {@link VisitorModuleApi} 登记一条正式面试邀约记录。
 *   当 {@code TwinChatService#chat} 检测到容器中装配了真实大模型 {@code ChatClient.Builder} 时，会把本 Bean 传入 {@code .tools(resumeAiTools)}；
 *   Spring AI 自动将这三个方法的名称、描述与参数转成标准 JSON Schema 发给大模型，由大模型决定是否回调执行。
 * - 【对比学习】
 *   在模块化单体 {@code app_mybatis} 中，本工具集不发跨服务回环 HTTP，而是直接通过 Java 接口同进程调用 {@code TwinKnowledgeService} 与 {@code VisitorModuleApi}；
 *   但这些下游方法底层会执行阻塞式 PostgreSQL 查询、Redis 读写或异步事件 HTTP 推送，且外部大模型调用本身也是阻塞 HTTP 请求。
 *   开启 Java 25 虚拟线程后，在阻塞 I/O 等待期间虚拟线程会自动从底层操作系统载体线程卸载，既保留同步代码的可读性，又避免长期占用平台线程。
 * - 【多对多关联文件】
 *   * 注册到 {@code ChatClient} 的调用方：{@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinChatService.java}（{@code chat()} 模式 1）
 *   * 下游简历知识源：{@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java}
 *   * 下游访客域实现：{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java}（实现 {@code VisitorModuleApi}）
 *   * 对照组镜像文件：{@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/ai/TwinResumeAiTools.java}
 *   * 单元测试验证：{@code spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtChatServiceTest.java#shouldExecuteSpringAiToolsCorrectly}
 */
// 【注解】@Component（来自 Spring Framework）：
//   作用与效果：将本类注册为 Spring 单例 Bean，供 service/TwinChatService.java 构造器注入后通过 .tools(resumeAiTools) 交给 Spring AI。
//   等效说明：与在 @Configuration 类中编写 @Bean 工厂方法等效；使用 @Component 配合组件扫描代码更简洁。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   作用与效果：自动生成包含 knowledgeService 与 visitorModuleApi 的两参数 public 构造器，同时满足 Spring 构造器注入与单元测试直接 new。
//   等效说明：与手写全参构造器完全等效。
@RequiredArgsConstructor
public class TwinResumeAiTools {

    // =========================================================================
    // 【分区】注入的同进程知识源服务与访客域契约接口
    // =========================================================================

    // 作用：本模块简历知识源服务代理 Bean（定义于 service/TwinKnowledgeService.java），底层受外层断路器与内层 Spring 7 重试保护
    private final TwinKnowledgeService knowledgeService;

    // 作用：同进程访客业务模块公开契约 Bean（定义于 lib_common/.../api/VisitorModuleApi.java）；
    // 在 app_mybatis 运行时由 Spring 注入 spring/svc_visitor_mybatis/.../service/VisitorService 实例
    private final VisitorModuleApi visitorModuleApi;

    // =========================================================================
    // 【分区】暴露给 Spring AI 2.0 ChatClient 的三个函数调用工具方法
    // =========================================================================

    /**
     * 【作用与原理】只读工具 #1：读取候选人最新基础简介、全部技能熟练度与项目标题清单，拼接成紧凑的中文摘要文本返回给大模型。
     * 底层经过 {@link TwinKnowledgeService#loadResumeBundle()}，因此即便简历模块异常也会自动获得内存快照或静态兜底数据。
     *
     * @return 包含候选人姓名、定位、技能与代表项目标题的单行中文摘要字符串
     */
    // 【注解】@Tool（来自 Spring AI 2.0）：
    //   作用与效果：将本方法标记为大模型可调用的工具函数；description 文本会被写入发给大模型的工具定义 JSON Schema，引导模型在需要了解候选人全貌时触发调用。
    //   等效说明：等价于编程式使用 MethodToolCallbackProvider 或 FunctionToolCallback 手动注册工具回调；声明式 @Tool 写法更直观且零样板代码。
    @Tool(description = "查询候选人 Eneisyou 的最新个人简介、求职状态、技能清单与精选项目概览")
    public String queryResumeProfileSummary() {
        // 通过带容错保护的知识源拉取全量简历聚合 DTO（正常走实时库，异常自动两级降级）
        ResumeBundleDto bundle = knowledgeService.loadResumeBundle().bundle();
        // 将技能列表格式化为 "技能名(熟练度%), ..." 形式，方便大模型准确引用数字指标
        String skills = bundle.skills().stream()
                .map(s -> s.name() + "(" + s.proficiency() + "%)")
                .collect(Collectors.joining(", "));
        // 将项目列表格式化为 "项目A / 项目B" 形式
        String projects = bundle.projects().stream()
                .map(ProjectDto::title)
                .collect(Collectors.joining(" / "));
        // 拼接结构化纯文本摘要返回给大模型作为上下文事实依据
        return "姓名：%s | 定位：%s | 技能：%s | 项目：%s".formatted(
                bundle.profile().fullName(),
                bundle.profile().headline(),
                skills,
                projects
        );
    }

    /**
     * 【作用与原理】只读工具 #2：根据大模型传入的关键词，在候选人全部项目的标题、简介与技术栈标签中进行大小写不敏感子串检索，
     * 返回匹配到的项目清单，辅助大模型回答技术深度或作品细节追问。
     *
     * @param keyword 大模型根据面试官提问提取的检索关键词（允许为 {@code null} 或空白，为空时返回全部项目列表）
     * @return 逐行排版的匹配项目列表文本；若无匹配项则返回明确提示语
     */
    // 【注解】@Tool（来自 Spring AI 2.0）：
    //   作用与效果：将本项目检索方法注册为大模型可调用工具，供大模型按技术关键词精准查询作品细节。
    @Tool(description = "按技术栈或关键词检索候选人的代表性项目与核心架构亮点")
    public String searchPortfolioProjects(
            // 【注解】@ToolParam（来自 Spring AI 2.0）：
            //   作用与效果：配合根 pom.xml 中 maven-compiler-plugin 开启的 -parameters 编译选项，
            //   在 JSON Schema 中生成参数名 "keyword" 与下方中文说明，引导大模型传入精确关键词；默认 required = true。
            //   等效说明：若省略 @ToolParam，Spring AI 仍可通过 -parameters 拿到参数名，但缺少语义说明会降低大模型填参准确率。
            // 参数含义：用于过滤项目标题、简介和技术栈标签的检索关键词（由外部大模型调用工具或单元测试直接传入）
            @ToolParam(description = "检索关键词，例如 Java、React、Spring AI、Serverless 或 MyBatis")
            String keyword
    ) {
        // 将关键词统一去首尾空格并按 Locale.ROOT 转小写；若为 null 则视为空字符串（匹配全部项目）
        String normalized = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        // 通过带容错保护的同进程知识源获取完整简历包
        ResumeBundleDto bundle = knowledgeService.loadResumeBundle().bundle();
        // 过滤标题、摘要或技术栈标签中包含目标关键词的项目，并格式化为多行项目条目
        String matched = bundle.projects().stream()
                .filter(p -> normalized.isEmpty()
                        || p.title().toLowerCase(Locale.ROOT).contains(normalized)
                        || p.summary().toLowerCase(Locale.ROOT).contains(normalized)
                        || (p.techStack() != null && p.techStack().stream()
                        .anyMatch(t -> t.toLowerCase(Locale.ROOT).contains(normalized))))
                .map(p -> "- %s：%s".formatted(p.title(), p.summary()))
                .collect(Collectors.joining("\n"));
        // 若没有命中任何项目则返回显式未找到提示，避免返回空字符串让大模型自行编造内容
        return matched.isEmpty() ? "未检索到包含关键词 [" + keyword + "] 的项目。" : matched;
    }

    /**
     * 【作用与原理】写操作工具 #3：仅当面试官明确提出约谈或面试意向时，由大模型提取身份信息与邀约内容，
     * 通过同进程 {@link VisitorModuleApi#submitMessage} 写入 {@code visitor.t_visitor_message} 表并触发后续异步事件通知流程。
     *
     * @param visitorName 面试官或访客姓名（由大模型从对话中提取，对应 {@code SubmitVisitorMessageCommand.visitorName}）
     * @param company     所属公司或招聘团队名称（由大模型从对话中提取，对应 {@code SubmitVisitorMessageCommand.company}）
     * @param contact     面试官联系方式如邮箱、微信或 LinkedIn（对应 {@code SubmitVisitorMessageCommand.contact}）
     * @param message     邀约正文或期望沟通时间说明（对应 {@code SubmitVisitorMessageCommand.content}）
     * @return 向大模型确认登记成功的中文回执文本
     */
    // 【注解】@Tool（来自 Spring AI 2.0）：
    //   作用与效果：暴露具副作用的写操作工具，并在 description 中限定触发前提（必须面试官明确提出约谈意向），防止普通技术问答误触发提交。
    @Tool(description = "当面试官明确提出约谈或面试意向时，向访客服务提交一条正式面试邀约记录")
    public String submitInterviewInvite(
            // 【注解】@ToolParam（来自 Spring AI 2.0）：向大模型说明参数 visitorName 应填入面试官或访客姓名
            // 参数含义：面试官姓名，将写入 SubmitVisitorMessageCommand 的 visitorName 字段
            @ToolParam(description = "面试官或访客姓名") String visitorName,
            // 【注解】@ToolParam（来自 Spring AI 2.0）：向大模型说明参数 company 应填入所属公司或招聘团队名称
            // 参数含义：公司或招聘团队名，将写入 SubmitVisitorMessageCommand 的 company 字段
            @ToolParam(description = "所属公司或团队名称") String company,
            // 【注解】@ToolParam（来自 Spring AI 2.0）：向大模型说明参数 contact 应填入可回联的联系方式
            // 参数含义：联系方式（邮箱/微信/LinkedIn），将写入 SubmitVisitorMessageCommand 的 contact 字段
            @ToolParam(description = "联系方式（邮箱/微信/LinkedIn）") String contact,
            // 【注解】@ToolParam（来自 Spring AI 2.0）：向大模型说明参数 message 应整理为完整的邀约说明与期望时间
            // 参数含义：面试邀约正文内容，将写入 SubmitVisitorMessageCommand 的 content 字段
            @ToolParam(description = "邀约说明或期望沟通时间") String message
    ) {
        // 组装跨模块提交指令（定义于 lib_common/.../api/VisitorModuleApi.java），
        // 固定 role = "Interviewer"、messageType = "INTERVIEW_INVITE"，并以 "twin-ai-tool" 作为访客域限流用的 clientKey
        visitorModuleApi.submitMessage(new SubmitVisitorMessageCommand(
                visitorName, company, "Interviewer", contact, "INTERVIEW_INVITE", message
        ), "twin-ai-tool");
        // 返回结构化确认回执，供大模型转述给面试官
        return "已成功为 %s（%s）登记面试邀约，联系方式：%s。".formatted(visitorName, company, contact);
    }
}
