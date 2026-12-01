package me.eneisyou.sp_svc_admin.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin.dto.ProfileForm;
import me.eneisyou.sp_svc_admin.dto.ProjectForm;
import me.eneisyou.sp_svc_admin.service.AdminGatewayService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * 【L1 文件定位】简历与作品集管理 SSR 控制器（PRG 模式 + 表单双向绑定 + Flash 提示教学标杆）
 * <p>
 * - 核心 SSR 经典模式讲解：
 *   1) <b>PRG（Post-Redirect-Get）模式</b>：表单 POST 提交成功后，绝不直接 return 列表视图，
 *      而是返回 {@code "redirect:/admin/projects"} 让浏览器发一次新 GET 请求——彻底杜绝用户按 F5 刷新页面导致重复提交！
 *   2) <b>Flash Attributes（一次性跨重定向提示）</b>：通过 {@link RedirectAttributes#addFlashAttribute} 写入成功/失败消息，
 *      Spring 会暂存到 Session 并在下一次 GET 渲染 {@code layout.html} 后立即清除，刷新页面提示自动消失！
 *   3) <b>{@link BindingResult} 紧跟 {@code @Valid} 参数</b>：[Spring MVC 语法强制] 两者必须紧邻声明，
 *      否则校验失败会直接抛异常而无法留在原表单页回显字段级红字错误（{@code th:errors="*{slug}"}）！
 */
// 【注解】@Slf4j：Lombok 日志注解，记录后台增删改查下游 RPC 失败告警
@Slf4j
// 【注解】@Controller：Thymeleaf SSR 视图控制器，渲染项目列表/表单页并在写操作后返回 PRG 重定向指令
@Controller
// 【注解】@RequestMapping：统一前缀 "/admin"（全路径受 AdminSecurityConfig 的 ROLE_ADMIN 与 CSRF 保护）
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor：Lombok 生成构造器，注入带重试的读网关 AdminGatewayService 与直连写客户端 ResumeAdminClient
@RequiredArgsConstructor
public class ResumeAdminController {

    private final AdminGatewayService gatewayService;
    private final ResumeAdminClient resumeAdminClient;

    // 【注解】@GetMapping：映射 HTTP GET /admin/projects，渲染作品集列表页 templates/projects/list.html
    @GetMapping("/projects")
    public String listProjects(Model model) {
        model.addAttribute("activeNav", "projects");
        try {
            // 【联动】读操作经 AdminGatewayService 享受 Spring 7 原生 @Retryable 瞬时抖动重试
            ApiResponse<List<ProjectDto>> response = gatewayService.fetchProjects();
            List<ProjectDto> projects = (response != null && response.data() != null) ? response.data() : List.of();
            model.addAttribute("projects", projects);
            model.addAttribute("serviceOnline", true);
        } catch (Exception ex) {
            log.warn("[ResumeAdmin] 加载项目列表失败: {}", ex.getMessage());
            model.addAttribute("projects", List.of());
            model.addAttribute("serviceOnline", false);
            model.addAttribute("errorMessage", "sp_svc_resume 服务暂不可达，无法加载项目列表。");
        }
        return "projects/list";
    }

    // 【注解】@GetMapping：映射 HTTP GET /admin/projects/new，初始化空 ProjectForm 并渲染新建项目表单页
    @GetMapping("/projects/new")
    public String newProjectForm(Model model) {
        model.addAttribute("activeNav", "projects");
        if (!model.containsAttribute("projectForm")) {
            // 为 projects/form.html 中的 th:object="${projectForm}" 提供初始空表单对象
            model.addAttribute("projectForm", new ProjectForm());
        }
        return "projects/form";
    }

    // 【注解】@PostMapping：映射 HTTP POST /admin/projects，接收表单提交、执行后端校验并按 PRG 模式重定向
    @PostMapping("/projects")
    public String createProject(
            // 【注解】@Valid：触发 ProjectForm 上的 Jakarta Bean Validation 规则，并将校验结果写入紧邻的 BindingResult 而非抛异常
            // 【注解】@ModelAttribute：将 HTML form 表单字段（application/x-www-form-urlencoded）自动绑定到名为 "projectForm" 的模型对象，供校验失败时回显
            @Valid @ModelAttribute("projectForm") ProjectForm form,
            // 【性质】[Spring MVC 强制] BindingResult 必须紧跟在 @Valid 对象参数之后，用于捕获校验错误并在页面回显
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        model.addAttribute("activeNav", "projects");
        if (bindingResult.hasErrors()) {
            // 校验未通过：保留用户输入内容与字段错误信息，原地重新渲染表单页
            return "projects/form";
        }
        try {
            // 写操作直接调用 @HttpExchange（不自动重试非幂等 POST）
            resumeAdminClient.createProject(form.toPayload());
            redirectAttributes.addFlashAttribute("successMessage", "项目「" + form.getTitle() + "」已创建并同步至简历服务。");
            return "redirect:/admin/projects"; // PRG 重定向防 F5 重复提交
        } catch (Exception ex) {
            log.warn("[ResumeAdmin] 创建项目失败: {}", ex.getMessage());
            model.addAttribute("errorMessage", "创建项目失败：" + ex.getMessage());
            return "projects/form";
        }
    }

    /**
     * 【原理/为什么删除按钮用 @PostMapping 而不是 @DeleteMapping？】
     *   标准 HTML {@code <form>} 标签只支持 {@code GET} 和 {@code POST} 两种 method！
     *   在无前端 JS 框架的纯 SSR 后台中，使用 {@code POST /admin/projects/{id}/delete}（并自动携带 CSRF 令牌）
     *   是最简洁安全的惯用范式，内部再由 {@code ResumeAdminClient} 发标准 RESTful {@code DELETE} 给下游微服务。
     */
    // 【注解】@PostMapping：以带 CSRF 保护的 POST 表单端点接收项目删除请求，内部转发为标准 REST DELETE
    @PostMapping("/projects/{id}/delete")
    public String deleteProject(
            // 【注解】@PathVariable：从 URL 路径占位符 {id} 提取待删除项目主键
            @PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            resumeAdminClient.deleteProject(id);
            redirectAttributes.addFlashAttribute("successMessage", "项目 #" + id + " 已删除。");
        } catch (Exception ex) {
            log.warn("[ResumeAdmin] 删除项目失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "删除项目失败：" + ex.getMessage());
        }
        return "redirect:/admin/projects";
    }

    // 【注解】@PostMapping：映射 HTTP POST /admin/profile，接收总览页个人档案快捷编辑提交并 PRG 重定向回 /admin
    @PostMapping("/profile")
    public String updateProfile(
            // 【注解】@Valid：触发 ProfileForm 必填项与 @Email 格式校验
            // 【注解】@ModelAttribute：从 POST 表单数据绑定并填充 ProfileForm 模型对象
            @Valid @ModelAttribute("profileForm") ProfileForm form,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "个人档案校验未通过，请检查必填字段与邮箱格式。");
            return "redirect:/admin";
        }
        try {
            resumeAdminClient.updateProfile(form.toPayload());
            redirectAttributes.addFlashAttribute("successMessage", "个人档案已更新，并已触发缓存刷新。");
        } catch (Exception ex) {
            log.warn("[ResumeAdmin] 更新个人档案失败: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "更新个人档案失败（sp_svc_resume 可能离线）：" + ex.getMessage());
        }
        return "redirect:/admin";
    }
}
