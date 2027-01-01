// 声明当前类所属的 Java 包路径，归属纯原生 SSR 管理后台模块的 Web 控制层
package me.eneisyou.jaxp.svc_admin_vanilla.controller;

// 导入 Lombok @RequiredArgsConstructor，在编译期为 final 依赖字段生成构造器供 Spring 自动注入
import lombok.RequiredArgsConstructor;
// 导入 Lombok @Slf4j，在编译期生成 SLF4J 日志字段 log 用于记录局部降级告警
import lombok.extern.slf4j.Slf4j;
// 导入项目点赞统计 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
// 导入简历聚合数据包 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 导入访客留言 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入同模块个人档案表单模型，负责把只读 ProfileDto 转为可编辑表单放入 Model
import me.eneisyou.jaxp.svc_admin_vanilla.dto.ProfileForm;
// 导入同模块带 Spring 7 @Retryable 代理的只读查询网关服务
import me.eneisyou.jaxp.svc_admin_vanilla.service.AdminGatewayService;
// 导入 Spring MVC @Controller 注解，声明服务端渲染页面控制器
import org.springframework.stereotype.Controller;
// 导入 Spring MVC Model 接口，用于向 Thymeleaf 模板传递页面渲染变量
import org.springframework.ui.Model;
// 导入 @GetMapping 注解，映射 HTTP GET 请求
import org.springframework.web.bind.annotation.GetMapping;
// 导入 @RequestMapping 注解，为控制器统一声明路由前缀
import org.springframework.web.bind.annotation.RequestMapping;

// 导入 List 接口，接收访客留言和点赞统计集合
import java.util.List;

/**
 * 【文件定位】管理后台总览仪表盘服务端渲染控制器（{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/AdminDashboardController.java}）
 *
 * - 所属层级：后端 Web 控制层（{@code controller/}）→ 仪表盘业务域。
 * - 【作用与原理】
 *   通过同进程只读网关 {@link AdminGatewayService} 聚合拉取简历模块（{@code svc_resume_jpa}）与访客模块（{@code svc_visitor_jpa}）的
 *   运行状态、核心统计 KPI 以及个人档案快照，全部装入 Spring MVC {@link Model} 后交由 Thymeleaf 渲染
 *   {@code spring/svc_admin_vanilla/src/main/resources/templates/dashboard/index.html}。
 *   两个业务模块的拉取被拆分在两个独立的 {@code try/catch} 块中做局部降级：即便其中一个模块在重试耗尽后仍抛出异常，
 *   也只会把该模块徽章渲染为「降级」并记录告警日志，绝不会导致整个后台首页白屏崩溃。
 * - 【依赖来源】
 *   构造器注入的 {@link AdminGatewayService} 由 {@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java}
 *   注册为 {@code @Service}，并由 {@code AdminResilienceConfig} 织入 Spring 7 原生 {@code @Retryable} 重试拦截代理。
 * - 【调用链路】
 *   浏览器 {@code GET /admin} → {@code AdminSecurityConfig} 校验 Session 与 {@code ROLE_ADMIN} → [#dashboard(Model)] →
 *   {@code AdminGatewayService}（进程内直调 {@code ResumeModuleApi} 与 {@code VisitorModuleApi}）→
 *   Thymeleaf 渲染 {@code templates/dashboard/index.html}（继承 {@code templates/common/layout.html}，复用 4 次
 *   {@code templates/dashboard/stat-card.html} 与 1 次 {@code templates/dashboard/profile-form.html}）→ 返回完整 HTML。
 * - 【避坑提醒】
 *   本类必须标注 {@code @Controller} 而不是 {@code @RestController}：一方面为了按 Thymeleaf 逻辑视图名渲染网页，
 *   另一方面因为 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java}
 *   限定了 {@code @RestControllerAdvice(annotations = RestController.class)}，普通 {@code @Controller} 才不会被强行转为 JSON 异常响应。
 */
// 【注解】@Slf4j（来自 Lombok）：
//   - 实际效果：编译期自动生成 private static final org.slf4j.Logger log = LoggerFactory.getLogger(AdminDashboardController.class)。
//   - 等效写法：手工编写上述 LoggerFactory.getLogger(...) 常量声明。
//   - 选择原因：减少每个类重复书写 Logger 样板代码，方便在两个局部降级分支中输出结构化告警。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：
//   - 实际效果：把本类注册为服务端渲染视图控制器，方法返回 "dashboard/index" 时交由 Thymeleaf 视图解析器渲染 HTML。
//   - 等效写法：不可使用 @RestController（会直接把视图名字符串作为纯文本响应写回浏览器）。
//   - 选择原因：本控制器专责渲染管理台总览 HTML 页面。
@Controller
// 【注解】@RequestMapping("/admin")（来自 Spring MVC）：
//   - 实际效果：把本控制器挂载到 "/admin" 路径下，落入 AdminSecurityConfig 的 ROLE_ADMIN 鉴权保护区间。
//   - 等效写法：直接把完整路径 "/admin" 写在方法级 @GetMapping("/admin") 上而不写类级 @RequestMapping。
//   - 选择原因：统一收口类级前缀，与同目录下 ResumeAdminController、VisitorAdminController 的路由风格保持一致。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   - 实际效果：编译期生成单参构造方法 public AdminDashboardController(AdminGatewayService gatewayService)，由 Spring 自动注入代理 Bean。
//   - 等效写法：手写该构造方法，或在字段上贴 @Autowired（不推荐，字段注入无法声明为 final）。
//   - 选择原因：保证依赖不可变且简化构造器代码。
@RequiredArgsConstructor
public class AdminDashboardController {

    // 同进程只读聚合查询网关（经 AdminResilienceConfig 织入了 @Retryable 代理）
    private final AdminGatewayService gatewayService;

    // =========================================================================
    // 【分区】控制台总览页聚合查询与局部降级渲染
    // =========================================================================

    /**
     * 【作用与原理】分别通过同进程只读网关向简历模块（{@code ResumeModuleApi}）与访客模块（{@code VisitorModuleApi}）拉取数据，
     * 计算项目/技能/经历总数、总留言数、待审核留言数与累计点赞数，并将结果与 {@link ProfileForm} 写入 {@code model}
     * 后渲染 {@code spring/svc_admin_vanilla/src/main/resources/templates/dashboard/index.html}。
     * 【数据流向】
     * {@code ResumeBundleDto} → 拆出 {@code projectCount} / {@code skillCount} / {@code experienceCount} 与 {@code ProfileForm} 初始回显；
     * {@code VisitorMessageDto} 与 {@code ProjectLikeStatsDto} → 拆出 {@code messageCount} / {@code pendingCount} / {@code totalLikes} → 统一写入 {@code model}。
     *
     * @param model 由 Spring MVC（{@code DispatcherServlet} / {@code ModelFactory}）在每次请求时自动创建并注入的视图数据容器 {@link Model}，
     *              承载重定向带入的 Flash 属性以及本方法填充的 10 项仪表盘模板变量。
     * @return Thymeleaf 逻辑视图名 {@code "dashboard/index"}（对应 {@code templates/dashboard/index.html}）。
     */
    // 【注解】@GetMapping（来自 Spring MVC）：
    //   - 实际效果：未填子路径时直接继承类上的 "/admin"，映射 HTTP GET /admin 请求。
    //   - 等效写法：@RequestMapping(method = RequestMethod.GET)。
    //   - 选择原因：写法最简短且明确限定只接收 GET 浏览请求。
    @GetMapping
    public String dashboard(
            // 形参 model：Spring MVC 自动注入的视图渲染模型容器，供写入 activeNav、KPI 计数、健康状态与 profileForm
            Model model) {
        // 写入当前激活导航标识，供 templates/common/navbar.html 判定高亮「控制台总览」链接
        model.addAttribute("activeNav", "dashboard");

        // 初始化简历模块健康状态与默认 0 值，确保简历模块异常降级时模板仍能安全渲染
        boolean resumeOnline = false;
        // 初始化访客模块健康状态为 false，待下方访客查询成功后翻转为 true
        boolean visitorOnline = false;
        // 初始化作品集项目总数、技能条目数与工作经历条目数
        int projectCount = 0;
        int skillCount = 0;
        int experienceCount = 0;
        // 初始化空白个人档案表单，供降级时兜底回显
        ProfileForm profileForm = new ProfileForm();

        // 1. 拉取同进程简历模块聚合快照：独立 try/catch 隔离故障，失败时仅降级简历指标，不影响访客指标渲染
        try {
            // 经由 @Retryable 代理调用 ResumeModuleApi#getBundle()
            ResumeBundleDto bundle = gatewayService.fetchResumeBundle();
            // 仅在返回快照非空时标记简历模块就绪并提取各维度统计值
            if (bundle != null) {
                resumeOnline = true;
                // 统计项目、技能、经历集合大小（对空集合做 null 保护）
                projectCount = bundle.projects() == null ? 0 : bundle.projects().size();
                skillCount = bundle.skills() == null ? 0 : bundle.skills().size();
                experienceCount = bundle.experiences() == null ? 0 : bundle.experiences().size();
                // 把只读 ProfileDto 转为可变 ProfileForm 供仪表盘快捷编辑卡片回显
                profileForm = ProfileForm.from(bundle.profile());
            }
        } catch (Exception ex) {
            // 重试次数耗尽仍失败时打印告警日志并保持 resumeOnline = false 降级展示
            log.warn("[AdminVanillaDashboard] 简历模块暂不可用（重试后仍失败）: {}", ex.getMessage());
        }

        // 初始化访客总留言数、待审核留言数与作品累计获赞数
        int messageCount = 0;
        long pendingCount = 0;
        long totalLikes = 0;

        // 2. 拉取同进程访客模块全量留言与点赞统计：独立 try/catch 隔离故障，避免影响个人档案快捷编辑
        try {
            // 经由 @Retryable 代理调用 VisitorModuleApi#listAllMessages()
            List<VisitorMessageDto> messages = gatewayService.fetchAllMessages();
            // 非空时标记访客模块就绪，并分别统计总条数与未审核条数（!m.approved()）
            if (messages != null) {
                visitorOnline = true;
                messageCount = messages.size();
                pendingCount = messages.stream().filter(m -> !m.approved()).count();
            }
            // 经由 @Retryable 代理调用 VisitorModuleApi#listProjectStats() 汇总各项目点赞数
            List<ProjectLikeStatsDto> stats = gatewayService.fetchProjectStats();
            if (stats != null) {
                // 对每个项目的 likeCount 字段求和得到全站作品累计获赞数
                totalLikes = stats.stream().mapToLong(ProjectLikeStatsDto::likeCount).sum();
            }
        } catch (Exception ex) {
            // 访客模块重试耗尽仍失败时输出告警日志并保持 visitorOnline = false 降级展示
            log.warn("[AdminVanillaDashboard] 访客模块暂不可用（重试后仍失败）: {}", ex.getMessage());
        }

        // 将两路模块的健康徽章状态写入 Model，供 templates/dashboard/index.html 渲染「就绪 / 降级」徽章
        model.addAttribute("resumeOnline", resumeOnline);
        model.addAttribute("visitorOnline", visitorOnline);
        // 将全部 6 项统计指标写入 Model，供 templates/dashboard/stat-card.html 渲染 4 张 KPI 卡片
        model.addAttribute("projectCount", projectCount);
        model.addAttribute("skillCount", skillCount);
        model.addAttribute("experienceCount", experienceCount);
        model.addAttribute("messageCount", messageCount);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("totalLikes", totalLikes);
        // 仅在模型里尚未由 RedirectAttributes Flash 属性带入 profileForm 时才写入简历模块查出的档案，
        // 避免冲掉重定向场景下需要保留的表单对象
        if (!model.containsAttribute("profileForm")) {
            model.addAttribute("profileForm", profileForm);
        }
        // 返回逻辑视图名，交给 Thymeleaf 渲染 templates/dashboard/index.html
        return "dashboard/index";
    }
}
