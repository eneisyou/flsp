package me.eneisyou.sp_svc_admin_vanilla.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vanilla.dto.ProfileForm;
import me.eneisyou.sp_svc_admin_vanilla.service.AdminGatewayService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

/**
 * 【L1 文件定位】管理后台总览仪表盘 SSR 控制器（仪表盘业务域 {@code templates/dashboard/index.html}）
 * <p>
 * - 职责：作为 BFF 聚合拉取下游 {@code sp_svc_resume} 与 {@code sp_svc_visitor} 的运行状态与核心业务指标，
 *   填充进 Spring MVC {@link Model} 后渲染 {@code dashboard/index.html}（内部组合 {@code stat-card.html} 与 {@code profile-form.html}）。
 * - 局部降级设计：当任一下游服务离线时仅将该服务状态标记为离线并记录告警日志，绝不拖垮整个后台总览页面。
 */
// 【注解】@Slf4j：让 Lombok 在编译期自动为本控制器生成 SLF4J 日志对象 log，方便在下游微服务暂时不可达时输出降级告警日志。
@Slf4j
// 【注解】@Controller：Spring MVC 传统服务端渲染控制器，返回逻辑视图名 "dashboard/index" 交由 Thymeleaf 渲染 HTML。
@Controller
// 【注解】@RequestMapping：把本控制器挂载到受 ROLE_ADMIN 权限保护的 "/admin" 根路径下，统一接收管理员打开控制台总览页的请求。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor：Lombok 自动生成构造器注入带 Spring 7 @Retryable 保护的 AdminGatewayService。
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminGatewayService gatewayService;

    /**
     * 【作用】聚合下游微服务的在线状态、关键指标与个人档案数据，渲染控制台总览仪表盘。
     */
    // 【注解】@GetMapping：映射 HTTP GET /admin，汇总下游数据并渲染 templates/dashboard/index.html。
    @GetMapping
    public String dashboard(Model model) {
        model.addAttribute("activeNav", "dashboard");

        boolean resumeOnline = false;
        boolean visitorOnline = false;
        int projectCount = 0;
        int skillCount = 0;
        int experienceCount = 0;
        ProfileForm profileForm = new ProfileForm();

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
            log.warn("[AdminVanillaDashboard] sp_svc_resume 暂不可达（重试后仍失败）: {}", ex.getMessage());
        }

        int messageCount = 0;
        long pendingCount = 0;
        long totalLikes = 0;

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
            log.warn("[AdminVanillaDashboard] sp_svc_visitor 暂不可达（重试后仍失败）: {}", ex.getMessage());
        }

        model.addAttribute("resumeOnline", resumeOnline);
        model.addAttribute("visitorOnline", visitorOnline);
        model.addAttribute("projectCount", projectCount);
        model.addAttribute("skillCount", skillCount);
        model.addAttribute("experienceCount", experienceCount);
        model.addAttribute("messageCount", messageCount);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("totalLikes", totalLikes);
        if (!model.containsAttribute("profileForm")) {
            model.addAttribute("profileForm", profileForm);
        }
        return "dashboard/index";
    }
}
