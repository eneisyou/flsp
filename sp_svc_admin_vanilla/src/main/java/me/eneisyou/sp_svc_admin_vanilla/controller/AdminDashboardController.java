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
 * 【文件定位】管理后台总览仪表盘服务端渲染控制器（sp_svc_admin_vanilla/.../controller/AdminDashboardController.java）
 * <p>
 * - 所属层级：后端 Web 控制层（controller/） -> 仪表盘业务域。
 * - 【作用与原理】
 *   聚合拉取下游 {@code sp_svc_resume}（8081）和 {@code sp_svc_visitor}（8082）的运行在线状态、核心指标统计以及个人档案数据，
 *   全部填入 Spring MVC {@link Model} 后交给 Thymeleaf 渲染 {@code templates/dashboard/index.html}。
 *   两个下游服务的拉取各自用独立的 {@code try/catch} 隔离：哪怕某一个下游服务离线，也只会把该服务的徽章显示为离线并记一条告警日志，
 *   绝不会让整个后台首页崩溃报错。
 * - 【依赖来源】
 *   构造器注入的 {@link AdminGatewayService} 是由 {@code @Service} 注册进 Spring 容器、并经过 {@code AdminResilienceConfig}
 *   包装了 Spring 7 原生 {@code @Retryable} 退避重试代理的读取网关 Bean。
 * - 【调用链路】
 *   浏览器 {@code GET /admin} → Spring Security 7 校验 Session 与 {@code ROLE_ADMIN} → {@link #dashboard(Model)} →
 *   {@code AdminGatewayService}（含退避重试）→ {@code ResumeAdminClient} / {@code VisitorAdminClient} →
 *   Thymeleaf 渲染 {@code dashboard/index.html}（继承 {@code common/layout.html}，组合 4 个 {@code dashboard/stat-card.html} 与 {@code dashboard/profile-form.html}）→ 返回完整 HTML。
 * - 【避坑提醒】
 *   本类必须标注 {@code @Controller} 而不是 {@code @RestController}：一方面为了返回逻辑视图名触发 Thymeleaf 渲染，
 *   另一方面因为公共库 {@code sp_lib_config} 的 {@code GlobalExceptionHandler} 标注了 {@code @RestControllerAdvice(annotations = RestController.class)}，
 *   使用普通 {@code @Controller} 才能避开全局 REST 异常处理器的 JSON 接管，保证后台页面出错时仍按网页方式展示。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成日志记录器 log，用于在下游简历或访客服务不可达时打印告警日志。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：声明本类为服务端渲染页面控制器，方法返回的字符串 "dashboard/index" 会被 Thymeleaf 视图解析器映射到 templates/dashboard/index.html。
@Controller
// 【注解】@RequestMapping("/admin")（来自 Spring MVC）：把本控制器挂载到受 ROLE_ADMIN 权限保护的 "/admin" 路径下。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：编译期自动生成包含 final 字段 gatewayService 的构造器，供 Spring 自动注入。
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminGatewayService gatewayService;

    // =========================================================================
    // 【分区】控制台总览页聚合查询与局部降级渲染
    // =========================================================================

    /**
     * 【作用与原理】分别向简历服务与访客服务拉取数据并统计数量，填入页面模型后渲染控制台总览页 {@code dashboard/index.html}。
     * 【数据流向】
     * {@code ResumeBundleDto} → 拆出项目/技能/经历计数与 {@code ProfileForm} 初始值；
     * {@code VisitorMessageDto} 与 {@code ProjectLikeStatsDto} → 拆出总留言数、待审核数与累计获赞数 → 统一放入 {@code model}。
     */
    // 【注解】@GetMapping（来自 Spring MVC）：不填子路径时直接映射类上的 HTTP GET /admin 请求。
    @GetMapping
    public String dashboard(Model model) {
        // 告知 common/navbar.html 高亮「控制台总览」导航项
        model.addAttribute("activeNav", "dashboard");

        boolean resumeOnline = false;
        boolean visitorOnline = false;
        int projectCount = 0;
        int skillCount = 0;
        int experienceCount = 0;
        ProfileForm profileForm = new ProfileForm();

        // 1. 拉取简历服务聚合数据：失败时保留默认值并标记 resumeOnline = false，不影响访客数据展示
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

        // 2. 拉取访客服务全量留言与点赞统计：失败时仅标记 visitorOnline = false，避免影响个人档案编辑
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
        // 仅在模型里尚未由 Flash 属性带入 profileForm 时才放入下游查到的档案，避免覆盖重定向回传的表单数据
        if (!model.containsAttribute("profileForm")) {
            model.addAttribute("profileForm", profileForm);
        }
        return "dashboard/index";
    }
}
