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
 * 【L1 文件定位】管理后台总览仪表盘 SSR 控制器（仪表盘业务域 {@code templates/dashboard/index.html}）
 * <p>
 * - 职责：作为管理面 BFF 聚合调用 {@code sp_svc_resume} 与 {@code sp_svc_visitor} 的运行状态与核心业务指标，
 *   写入 Spring MVC {@link Model} 后交由 Thymeleaf 组合渲染 {@code dashboard/index.html}、{@code dashboard/stat-card.html}
 *   与 {@code dashboard/profile-form.html}。
 * - 局部降级原则：任一下游微服务离线时捕获重试耗尽后的异常并标记对应在线状态为 {@code false}，
 *   确保控制台总览页依然可以正常打开并展示已在线服务的数据。
 */
// 【注解】@Slf4j：Lombok 编译期注入 SLF4J 日志器，用于记录下游服务不可达时的降级告警信息。
@Slf4j
// 【注解】@Controller：Spring MVC 传统服务端视图控制器，返回逻辑视图名 "dashboard/index" 交由 Thymeleaf 渲染完整 HTML。
@Controller
// 【注解】@RequestMapping：把本控制器挂载到受 ROLE_ADMIN 权限保护的 "/admin" 根路径下，所有进入该前缀的后台总览请求都交由这里统一处理。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor：Lombok 自动生成构造器注入带 Spring 7 @Retryable 保护的 AdminGatewayService。
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminGatewayService gatewayService;

    /**
     * 【作用】聚合下游微服务的在线状态、KPI 指标与个人档案，渲染控制台总览页面。
     */
    // 【注解】@GetMapping：映射 HTTP GET /admin 请求，填充仪表盘所需的全部视图模型属性并返回 "dashboard/index"。
    @GetMapping
    public String dashboard(Model model) {
        // 通知 common/navbar.html 高亮显示「控制台总览」导航项
        model.addAttribute("activeNav", "dashboard");

        boolean resumeOnline = false;
        boolean visitorOnline = false;
        int projectCount = 0;
        int skillCount = 0;
        int experienceCount = 0;
        ProfileForm profileForm = new ProfileForm();

        // 1. 拉取简历服务聚合数据（重试耗尽时平滑降级显示离线徽章，不阻断整页渲染）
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

        // 2. 拉取访客留言审核计数与项目获赞统计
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
        if (!model.containsAttribute("profileForm")) {
            model.addAttribute("profileForm", profileForm);
        }
        return "dashboard/index";
    }
}
