package me.eneisyou.jaxp.svc_admin_vendor.controller;

// 导入 Lombok 构造器生成与日志注解
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
// 导入纯 Java 公共契约库中的跨模块不可变 DTO（定义于 lib_common/.../dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入本模块的个人档案表单对象与带 Spring 7 @Retryable 的跨模块查询服务
import me.eneisyou.jaxp.svc_admin_vendor.dto.ProfileForm;
import me.eneisyou.jaxp.svc_admin_vendor.service.AdminGatewayService;
// 导入 Spring MVC 视图控制器、模板数据模型容器与路由注解
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

// 导入 Java 列表接口
import java.util.List;

/**
 * 【文件定位】管理后台控制台总览首页 SSR 控制器（spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/AdminDashboardController.java）
 *
 * - 所属层级：后端管理后台 SSR 域（Vendor 路线）-&gt; 服务端渲染控制层（{@code controller/}）。
 * - 【作用与原理】
 *   处理已认证管理员对 {@code GET /admin} 的访问请求，通过带 Spring 7 {@code @Retryable} 保护的 {@link AdminGatewayService}
 *   在同进程内聚合简历域（{@code ResumeModuleApi}）与访客域（{@code VisitorModuleApi}）的运行状态、4 项核心指标和个人档案表单初值，
 *   写入 Spring MVC {@link Model} 后交由 Thymeleaf 组合渲染总览仪表盘页面。
 *   两路下游调用被拆分在独立的 {@code try/catch} 块中：即便其中一路重试耗尽后依然报错，另一路数据与整页界面仍能正常渲染，仅对应状态徽章降级显示。
 * - 【多对多关联文件】
 *   * 安全防护前置：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/config/AdminSecurityConfig.java}（要求 {@code ROLE_ADMIN}）
 *   * 下游查询服务：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java}
 *   * 表单转换模型：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/dto/ProfileForm.java}
 *   * 渲染视图与子碎片：
 *     - {@code spring/svc_admin_vendor/src/main/resources/templates/dashboard/index.html}（主视图）
 *     - {@code spring/svc_admin_vendor/src/main/resources/templates/dashboard/stat-card.html}（4 张指标卡）
 *     - {@code spring/svc_admin_vendor/src/main/resources/templates/dashboard/profile-form.html}（个人档案表单）
 *     - {@code spring/svc_admin_vendor/src/main/resources/templates/common/navbar.html}（读取 {@code activeNav} 高亮当前菜单）
 *   * 对照组镜像：{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/AdminDashboardController.java}
 */
// 【注解】@Slf4j（来自 Lombok）：编译期生成静态 SLF4J 日志字段 log，用于在某一模块重试耗尽后打印降级告警（等效于手写 LoggerFactory.getLogger(...)）。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：声明本类为服务端渲染视图控制器，返回逻辑视图名 "dashboard/index" 交由 Thymeleaf 解析，且不被 GlobalExceptionHandler 转为 JSON。
@Controller
// 【注解】@RequestMapping("/admin")（来自 Spring Web）：将本控制器挂载在受 ROLE_ADMIN 保护的 "/admin" 路径前缀下。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成包含 final 字段 gatewayService 的唯一构造器，由 Spring 自动注入已套好 @Retryable 代理的 AdminGatewayService Bean。
@RequiredArgsConstructor
public class AdminDashboardController {

    // 作用：带 Spring 7 @Retryable 重试保护的跨模块只读查询服务代理 Bean（定义于 service/AdminGatewayService.java）
    private final AdminGatewayService gatewayService;

    // =========================================================================
    // 【分区】控制台总览仪表盘数据聚合与页面渲染
    // =========================================================================

    /**
     * 【作用与原理】同进程聚合简历模块与访客模块的在线状态、项目/经历/技能/待审核留言/累计获赞统计和个人档案初值，
     * 填充到 {@link Model} 后交由 Thymeleaf 渲染 {@code templates/dashboard/index.html}。
     *
     * @param model Spring MVC 自动为本次请求创建的视图模型容器，本方法向其中写入全部模板变量供 Thymeleaf 表达式 <code>${...}</code> 读取
     * @return 逻辑视图名 {@code "dashboard/index"}（对应 {@code templates/dashboard/index.html}）
     */
    // 【注解】@GetMapping（来自 Spring Web）：不填子路径时直接匹配类级前缀 HTTP GET /admin（等效于 @RequestMapping(method = RequestMethod.GET)）。
    @GetMapping
    public String dashboard(
            // 参数含义：Spring MVC 传入的视图数据容器（与 FlashAttributes 自动合并），用于向 templates/dashboard/index.html 传递渲染变量
            Model model
    ) {
        // 告知 templates/common/navbar.html 高亮显示「控制台总览」导航菜单项
        model.addAttribute("activeNav", "dashboard");

        // 初始化简历域降级默认值：若下方拉取异常，页面仍可安全渲染 0 值并展示“简历模块降级”徽章
        boolean resumeOnline = false;
        boolean visitorOnline = false;
        int projectCount = 0;
        int skillCount = 0;
        int experienceCount = 0;
        ProfileForm profileForm = new ProfileForm();

        // 1. 独立拉取简历模块聚合数据（AdminGatewayService#fetchResumeBundle 内部受 Spring 7 @Retryable 最多 3 次尝试保护）
        try {
            ResumeBundleDto bundle = gatewayService.fetchResumeBundle();
            if (bundle != null) {
                // 简历模块读取成功，标记就绪状态并提取各维度计数与个人档案表单初值
                resumeOnline = true;
                projectCount = bundle.projects() == null ? 0 : bundle.projects().size();
                skillCount = bundle.skills() == null ? 0 : bundle.skills().size();
                experienceCount = bundle.experiences() == null ? 0 : bundle.experiences().size();
                profileForm = ProfileForm.from(bundle.profile());
            }
        } catch (Exception ex) {
            // 重试全部耗尽仍异常时只记录告警，继续向下执行访客模块聚合，保证局部故障隔离
            log.warn("[AdminVendorDashboard] 简历模块暂不可用（重试后仍失败）: {}", ex.getMessage());
        }

        // 初始化访客域降级默认值
        int messageCount = 0;
        long pendingCount = 0;
        long totalLikes = 0;

        // 2. 独立拉取访客留言总条数、待审核条数与全站作品累计获赞数
        try {
            List<VisitorMessageDto> messages = gatewayService.fetchAllMessages();
            if (messages != null) {
                visitorOnline = true;
                messageCount = messages.size();
                // 统计 approved == false 的待审核留言数量，在总览页用橙色强调显示
                pendingCount = messages.stream().filter(m -> !m.approved()).count();
            }
            List<ProjectLikeStatsDto> stats = gatewayService.fetchProjectStats();
            if (stats != null) {
                // 汇总所有作品的点赞总数
                totalLikes = stats.stream().mapToLong(ProjectLikeStatsDto::likeCount).sum();
            }
        } catch (Exception ex) {
            // 访客模块重试耗尽仍异常时打印告警并保留 0 值与“访客模块降级”状态
            log.warn("[AdminVendorDashboard] 访客模块暂不可用（重试后仍失败）: {}", ex.getMessage());
        }

        // 将所有状态标志与指标数值写入视图模型，供 dashboard/index.html 与 dashboard/stat-card.html 渲染
        model.addAttribute("resumeOnline", resumeOnline);
        model.addAttribute("visitorOnline", visitorOnline);
        model.addAttribute("projectCount", projectCount);
        model.addAttribute("skillCount", skillCount);
        model.addAttribute("experienceCount", experienceCount);
        model.addAttribute("messageCount", messageCount);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("totalLikes", totalLikes);
        // 若重定向过来的 FlashAttributes 中未预先携带 profileForm，则放入刚从简历模块读取的初始表单对象供 profile-form.html 回显
        if (!model.containsAttribute("profileForm")) {
            model.addAttribute("profileForm", profileForm);
        }
        // 返回逻辑视图名，由 Thymeleaf 结合 common/layout.html 母版渲染完整控制台首页
        return "dashboard/index";
    }
}
