package me.eneisyou.sp_svc_admin_vendor.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vendor.dto.ProfileForm;
import me.eneisyou.sp_svc_admin_vendor.service.AdminGatewayService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

/**
 * 【文件定位】管理后台控制台总览页 SSR 控制器（sp_svc_admin_vendor/.../controller/AdminDashboardController.java）
 * <p>
 * - 所属层级：后端服务端渲染控制器层（controller/）。
 * - 【作用与原理】
 *   作为后台聚合入口，分别向下游 {@code sp_svc_resume}（8081）和 {@code sp_svc_visitor}（8082）拉取在线状态、核心计数与个人档案，
 *   把数据填入 Spring MVC {@link Model} 后交给 Thymeleaf 渲染完整页面。
 *   两个下游调用使用独立的 {@code try/catch} 隔离：即使其中一个微服务离线并在重试耗尽后报错，另一个在线微服务的数据与整页界面依然可以正常展示。
 * - 【依赖来源】
 *   字段 {@code gatewayService} 由 {@link AdminGatewayService}（标注了 {@code @Service}）创建并被 Spring 7 {@code @Retryable} 代理增强后，
 *   通过 Lombok 生成的构造器自动注入本控制器。
 * - 【调用链路】
 *   浏览器发起 {@code GET /admin} -> Spring Security 7 校验 Session 与 {@code ROLE_ADMIN} -> 本类 {@link #dashboard(Model)} ->
 *   {@code AdminGatewayService}（带自动重试调用两个下游服务）-> Thymeleaf 组合 {@code common/layout.html}、{@code dashboard/index.html}、
 *   {@code dashboard/stat-card.html} 与 {@code dashboard/profile-form.html} 输出最终 HTML。
 * - 【避坑提醒】
 *   本类必须标注 {@code @Controller} 而不是 {@code @RestController}，这样返回的 {@code "dashboard/index"} 才会被 Thymeleaf 解析为 HTML 页面，
 *   同时也避免被公共库 {@code sp_lib_config} 的 {@code GlobalExceptionHandler} 当作 REST 接口接管为 JSON 报错。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成 SLF4J 日志字段 log，用于在下游服务重试耗尽时输出告警日志。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：声明本类为服务端渲染视图控制器，返回逻辑视图名交由 Thymeleaf 渲染 HTML。
@Controller
// 【注解】@RequestMapping（来自 Spring Web）：把本控制器挂载到受 ROLE_ADMIN 保护的 "/admin" 路径前缀下。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：为所有 final 字段生成构造器，由 Spring 自动注入带重试能力的 AdminGatewayService。
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminGatewayService gatewayService;

    // =========================================================================
    // 【分区】控制台总览仪表盘数据聚合与页面渲染
    // =========================================================================

    /**
     * 【作用与原理】聚合下游微服务的在线状态、关键统计数字和个人名片档案，填充视图模型并渲染 {@code templates/dashboard/index.html}。
     * 【数据流向】
     * {@code sp_svc_resume} 的 {@code ResumeBundleDto} -> 拆出项目数/技能数/经历数与 {@code ProfileForm}；
     * {@code sp_svc_visitor} 的留言列表与点赞统计 -> 汇总待审核条数与总点赞数；全部写入 {@code Model} 交给模板展示。
     */
    // 【注解】@GetMapping（来自 Spring Web）：处理 HTTP GET /admin 请求，填充仪表盘视图数据并返回 "dashboard/index"。
    @GetMapping
    public String dashboard(Model model) {
        // 告知 common/navbar.html 高亮显示「控制台总览」菜单项
        model.addAttribute("activeNav", "dashboard");

        boolean resumeOnline = false;
        boolean visitorOnline = false;
        int projectCount = 0;
        int skillCount = 0;
        int experienceCount = 0;
        ProfileForm profileForm = new ProfileForm();

        // 1. 拉取简历服务聚合数据（重试耗尽时平滑降级为离线状态，不阻断整页渲染）
        try {
            ApiResponse<ResumeBundleDto> bundleResp = gatewayService.fetchResumeBundle();
            if (bundleResp != null && bundleResp.data() != null) {
                ResumeBundleDto bundle = bundleResp.data();
                resumeOnline = true;
                projectCount = bundle.projects() == null ? 0 : bundle.projects().size();
                skillCount = bundle.skills() == null ? 0 : bundle.skills().size();
                experienceCount = bundle.experiences() == null ? 0 : bundle.experiences().size();
                profileForm = ProfileForm.from(bundle.profile());
            }
        } catch (Exception ex) {
            log.warn("[AdminVendorDashboard] sp_svc_resume 暂不可达（重试后仍失败）: {}", ex.getMessage());
        }

        int messageCount = 0;
        long pendingCount = 0;
        long totalLikes = 0;

        // 2. 拉取访客留言审核计数与作品累计获赞统计
        try {
            ApiResponse<List<VisitorMessageDto>> msgResp = gatewayService.fetchAllMessages();
            if (msgResp != null && msgResp.data() != null) {
                visitorOnline = true;
                messageCount = msgResp.data().size();
                pendingCount = msgResp.data().stream().filter(m -> !m.approved()).count();
            }
            ApiResponse<List<ProjectLikeStatsDto>> statsResp = gatewayService.fetchProjectStats();
            if (statsResp != null && statsResp.data() != null) {
                totalLikes = statsResp.data().stream().mapToLong(ProjectLikeStatsDto::likeCount).sum();
            }
        } catch (Exception ex) {
            log.warn("[AdminVendorDashboard] sp_svc_visitor 暂不可达（重试后仍失败）: {}", ex.getMessage());
        }

        model.addAttribute("resumeOnline", resumeOnline);
        model.addAttribute("visitorOnline", visitorOnline);
        model.addAttribute("projectCount", projectCount);
        model.addAttribute("skillCount", skillCount);
        model.addAttribute("experienceCount", experienceCount);
        model.addAttribute("messageCount", messageCount);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("totalLikes", totalLikes);
        // 若重定向 Flash 属性中尚未自带 profileForm，再写入刚刚从下游查回的初始档案表单对象
        if (!model.containsAttribute("profileForm")) {
            model.addAttribute("profileForm", profileForm);
        }
        return "dashboard/index";
    }
}
