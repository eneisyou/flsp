package me.eneisyou.sp_svc_admin.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin.dto.ProfileForm;
import me.eneisyou.sp_svc_admin.service.AdminGatewayService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

/**
 * 【L1 文件定位】管理后台总览仪表盘 SSR 控制器（{@code GET /admin}）
 * <p>
 * - 职责：作为 BFF（Backend for Frontend）聚合拉取 {@code sp_svc_resume} 与 {@code sp_svc_visitor} 的运行状态与核心指标，
 *   填充进 Spring MVC {@link Model} 后交由 Thymeleaf 渲染 {@code templates/dashboard.html}。
 * - 为什么用 {@code @Controller} 而不是 {@code @RestController}？
 *   【原理】{@code @Controller} 返回字符串 {@code "dashboard"} 会被 {@code ThymeleafViewResolver} 解析为
 *   {@code classpath:/templates/dashboard.html} 并输出渲染后的完整 HTML；同时天然避开 {@code sp_lib_config} 中
 *   仅限定于 {@code @RestController} 的 {@code GlobalExceptionHandler}！
 *   【性质】[Spring MVC SSR 强制]
 */
// 【注解】@Slf4j：Lombok 日志注解，记录下游微服务离线降级告警
@Slf4j
// 【注解】@Controller：Spring MVC 传统服务端视图控制器（不含 @ResponseBody），返回逻辑视图名 "dashboard" 交由 ThymeleafViewResolver 渲染 HTML
//   - [强制/对照] 与其他三个微服务的 @RestController（输出 JSON）形成鲜明对比，且不会误触仅针对 @RestController 的 JSON 全局异常处理器。
@Controller
// 【注解】@RequestMapping：绑定本控制器根路由 "/admin"（受 AdminSecurityConfig 的 hasRole("ADMIN") 保护）
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor：Lombok 自动生成构造器注入 AdminGatewayService
@RequiredArgsConstructor
public class AdminDashboardController {

    // 【联动】通过带 Spring 7 @Retryable 的网关服务聚合下游只读数据
    private final AdminGatewayService gatewayService;

    // 【注解】@GetMapping：映射 HTTP GET /admin，聚合下游微服务指标与个人档案后渲染 templates/dashboard.html
    @GetMapping
    public String dashboard(Model model) {
        // 【联动】告知 layout.html 顶栏高亮“控制台总览”菜单项
        model.addAttribute("activeNav", "dashboard");

        boolean resumeOnline = false;
        boolean visitorOnline = false;
        int projectCount = 0;
        int skillCount = 0;
        int experienceCount = 0;
        ProfileForm profileForm = new ProfileForm();

        // 1. 聚合简历服务状态（任一下游离线时局部降级展示“离线”徽章，不拖垮整个控制台页面！）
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
            log.warn("[AdminDashboard] sp_svc_resume 暂不可达（重试后仍失败）: {}", ex.getMessage());
        }

        int messageCount = 0;
        long pendingCount = 0;
        long totalLikes = 0;

        // 2. 聚合访客留言与点赞统计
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
            log.warn("[AdminDashboard] sp_svc_visitor 暂不可达（重试后仍失败）: {}", ex.getMessage());
        }

        // 将全部视图模型写入 Model，供 dashboard.html 通过 `${...}` 表达式读取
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
        return "dashboard";
    }
}
