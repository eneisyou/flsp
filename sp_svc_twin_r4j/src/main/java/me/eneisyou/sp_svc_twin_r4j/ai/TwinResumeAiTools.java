package me.eneisyou.sp_svc_twin_r4j.ai;

import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi.SubmitVisitorMessageCommand;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.stream.Collectors;

/// 【文件定位】Spring AI 2.0
/// 大模型函数调用工具集（sp_svc_twin_r4j/.../ai/TwinResumeAiTools.java）
///
/// - 所属层级：后端服务层 -> AI 能力扩展组件。
/// - 【作用与原理】
///   把本系统的 3 个真实业务能力（查询最新简历摘要、按关键词检索项目、向访客服务提交面试邀约）通过 `@Tool`
///   暴露给大模型。当环境中配置了真实大模型并由 `TwinChatService` 挂载本类后，Spring AI 2.0 会结合根目录
///   编译参数 `-parameters` 自动读取每个方法的说明与参数名，生成 JSON Schema 发给大模型；
///   当大模型判断需要查实时数据时，会回调执行这里的 Java 方法并把返回文本重新送回模型组织最终回答。
/// - 【依赖来源】
///   - `knowledgeService`：类型定义在 `service/TwinKnowledgeService.java`，由 Spring 扫描
///     `@Service` 创建并包裹 Resilience4j 代理后注入；
///   - `visitorModuleApi`：接口定义在
///     `ja_lib_common/.../api/VisitorModuleApi.java`，在模块化单体中直连同进程访客业务模块。
/// - 【调用链路】
///   `TwinChatService#chat` → `ChatClient.prompt().tools(resumeAiTools)` →
///   大模型按需回调本类 3 个 `@Tool` 方法 →
///   调用 [TwinKnowledgeService#loadResumeBundle()] 或
///   [VisitorModuleApi#submitMessage]。
// 【注解】@Component（来自 Spring Framework）：把本工具集注册为 Spring 容器单例 Bean，供
// `TwinChatService` 通过构造器注入。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：编译期自动为两个 `final` 字段生成全参构造器，
// Spring 容器看到唯一构造器时会自动完成依赖注入，单元测试也可以直接 `new TwinResumeAiTools(mockKnowledge,
// mockVisitor)`。
@RequiredArgsConstructor
public class TwinResumeAiTools {

        // 【依赖来源】受 Resilience4j 断路器与重试保护的简历知识源服务 Bean（由 `TwinKnowledgeService` 上的
        // `@Service` 注册）
        private final TwinKnowledgeService knowledgeService;
        // 【依赖来源】同进程访客业务模块公开契约 Bean（由当前装配的 `sp_svc_visitor_*` 实现）
        private final VisitorModuleApi visitorModuleApi;

        // =========================================================================
        // 【分区】只读查询工具（查询个人摘要与按技术关键词搜索项目）
        // =========================================================================

        /// 【作用与原理】向大模型提供第 1 个只读查询工具：实时获取候选人的姓名、职业定位、技能清单和代表项目列表。
        // 【注解】@Tool（来自 Spring AI 2.0）：把普通 Java 方法声明为大模型可自主调用的工具函数。
        // 【避坑提醒】`description` 必须写清楚用途和适用时机，大模型完全依靠这段自然语言描述来判断“该不该调用这个方法”。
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
                                projects);
        }

        /// 【作用与原理】向大模型提供第 2 个只读查询工具：按技术栈或架构关键词筛选代表项目并返回标题和简介。
        // 【注解】@Tool（来自 Spring AI 2.0）：当面试官追问某项具体技术实战经验时，由大模型主动选择调用本工具。
        @Tool(description = "按技术栈或关键词检索候选人的代表性项目与核心架构亮点")
        public String searchPortfolioProjects(
                        // 【注解】@ToolParam（来自 Spring AI 2.0）：为工具参数提供自然语言说明，Spring AI 会连同编译期保留的参数名
                        // `"keyword"` 一起写入 JSON Schema 发给大模型。
                        // 【避坑提醒】根目录 `build.gradle.kts` 必须开启编译参数 `-parameters`，否则字节码里参数名会退化成
                        // `arg0`，降低大模型填参准确率。
                        @ToolParam(description = "检索关键词，例如 Java、Flutter、Spring AI、Serverless 或 MyBatis") String keyword) {
                String normalized = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
                ResumeBundleDto bundle = knowledgeService.loadResumeBundle().bundle();
                String matched = bundle.projects().stream()
                                .filter(p -> normalized.isEmpty()
                                                || p.title().toLowerCase(Locale.ROOT).contains(normalized)
                                                || p.summary().toLowerCase(Locale.ROOT).contains(normalized)
                                                || (p.techStack() != null && p.techStack().stream()
                                                                .anyMatch(t -> t.toLowerCase(Locale.ROOT)
                                                                                .contains(normalized))))
                                .map(p -> "- %s：%s".formatted(p.title(), p.summary()))
                                .collect(Collectors.joining("\n"));
                return matched.isEmpty() ? "未检索到包含关键词 [" + keyword + "] 的项目。" : matched;
        }

        // =========================================================================
        // 【分区】跨服务写操作工具（向访客服务代交面试邀约）
        // =========================================================================

        /// 【作用与原理】向大模型提供第 3 个跨模块写操作工具：在面试官明确提出约谈意向后，
        /// 组装 [SubmitVisitorMessageCommand] 并进程内调用 [VisitorModuleApi#submitMessage] 保存。
        // 【注解】@Tool（来自 Spring AI 2.0）：写操作工具的描述必须明确写出触发前提，防止大模型在闲聊时误发面试邀约。
        @Tool(description = "当面试官明确提出约谈或面试意向时，向访客服务提交一条正式面试邀约记录")
        public String submitInterviewInvite(
                        // 【注解】@ToolParam（来自 Spring AI 2.0）：指导大模型从对话上下文里提取面试官姓名。
                        @ToolParam(description = "面试官或访客姓名") String visitorName,
                        // 【注解】@ToolParam（来自 Spring AI 2.0）：指导大模型提取面试官所属公司或招聘团队名称。
                        @ToolParam(description = "所属公司或团队名称") String company,
                        // 【注解】@ToolParam（来自 Spring AI 2.0）：指导大模型提取面试官留下的有效联系方式（邮箱、微信或 LinkedIn）。
                        @ToolParam(description = "联系方式（邮箱/微信/LinkedIn）") String contact,
                        // 【注解】@ToolParam（来自 Spring AI 2.0）：指导大模型提炼面试邀约说明和期望沟通时段。
                        @ToolParam(description = "邀约说明或期望沟通时间") String message) {
                visitorModuleApi.submitMessage(new SubmitVisitorMessageCommand(
                                visitorName, company, "Interviewer", contact, "INTERVIEW_INVITE", message),
                                "twin-ai-tool");
                return "已成功为 %s（%s）登记面试邀约，联系方式：%s。".formatted(visitorName, company, contact);
        }
}
