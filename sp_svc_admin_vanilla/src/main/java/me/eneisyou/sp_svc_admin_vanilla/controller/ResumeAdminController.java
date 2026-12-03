package me.eneisyou.sp_svc_admin_vanilla.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vanilla.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin_vanilla.dto.ProfileForm;
import me.eneisyou.sp_svc_admin_vanilla.dto.ProjectForm;
import me.eneisyou.sp_svc_admin_vanilla.service.AdminGatewayService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * 【L1 文件定位】简历档案与精选作品集管理控制器（纯原生 fetch 渐进增强 + 传统 PRG 双路径）
 * <p>
 * - 职责：提供作品集列表页、新建项目表单校验与提交、个人档案快捷更新以及支持渐进增强的项目删除端点。
 * - 渐进增强对照说明（对比 {@code sp_svc_admin_vendor} 的 HTMX 方案）：
 *   * 当浏览器启用 JS 时，{@code static/js/visitor-actions.js} 在用户通过原生 {@code <dialog>} 确认后，
 *     携带 CSRF 请求头与 {@code X-Requested-With: fetch} 调用 {@link #deleteProjectFetch(Long)} 拿到 JSON 成功响应并直接移除该行 DOM；
 *   * 当浏览器禁用 JS 时，同一表单天然走传统 POST 命中 {@link #deleteProject(Long, RedirectAttributes)} 并按 PRG 重定向回列表页。
 */
// 【注解】@Slf4j：让 Lombok 在编译期自动为本控制器生成 SLF4J 日志对象 log，用来在管理后台调用下游简历服务失败时打印异常告警。
@Slf4j
// 【注解】@Controller：Spring MVC 服务端渲染视图控制器，渲染 projects 业务域模板并支持局部 JSON 渐进增强响应。
@Controller
// 【注解】@RequestMapping：给本控制器里的个人档案与作品集管理接口统一加上 "/admin" 网址前缀，避免在每个方法上重复书写。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor：Lombok 自动生成构造器注入读网关 AdminGatewayService 与写客户端 ResumeAdminClient。
@RequiredArgsConstructor
public class ResumeAdminController {

    private final AdminGatewayService gatewayService;
    private final ResumeAdminClient resumeAdminClient;

    /**
     * 【作用】拉取全量作品集项目并渲染 {@code templates/projects/list.html}（单行委托 {@code projects/project-row.html}）。
     */
    // 【注解】@GetMapping：映射 HTTP GET /admin/projects，查询项目列表并填充视图模型。
    @GetMapping("/projects")
    public String listProjects(Model model) {
        model.addAttribute("activeNav", "projects");
        try {
            ApiResponse<List<ProjectDto>> response = gatewayService.fetchProjects();
            List<ProjectDto> projects = (response != null && response.data() != null) ? response.data() : List.of();
            model.addAttribute("projects", projects);
            model.addAttribute("serviceOnline", true);
        } catch (Exception ex) {
            log.warn("[ResumeAdminVanilla] 加载项目列表失败: {}", ex.getMessage());
            model.addAttribute("projects", List.of());
            model.addAttribute("serviceOnline", false);
            model.addAttribute("errorMessage", "sp_svc_resume 服务暂不可达，无法加载项目列表。");
        }
        return "projects/list";
    }

    /**
     * 【作用】渲染新建作品集项目表单页 {@code templates/projects/form.html}。
     */
    // 【注解】@GetMapping：处理浏览器发来的 HTTP GET /admin/projects/new 请求，先往模型里放入一个空的 ProjectForm 供表单页面渲染输入框并回显数据。
    @GetMapping("/projects/new")
    public String newProjectForm(Model model) {
        model.addAttribute("activeNav", "projects");
        if (!model.containsAttribute("projectForm")) {
            model.addAttribute("projectForm", new ProjectForm());
        }
        return "projects/form";
    }

    /**
     * 【作用】校验并创建新项目，校验失败原地回显红字错误，成功后按 PRG 模式重定向至列表页。
     */
    // 【注解】@PostMapping：映射 HTTP POST /admin/projects，处理新建项目表单提交。
    @PostMapping("/projects")
    public String createProject(
            // 【注解】@Valid：触发 ProjectForm 上的 Jakarta Bean Validation 规则，结果写入紧邻的 BindingResult。
            // 【注解】@ModelAttribute：让 Spring MVC 把浏览器提交过来的表单字段填进名为 "projectForm" 的模型对象里，这样校验不通过退回页面时还能保留原输入。
            @Valid @ModelAttribute("projectForm") ProjectForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        model.addAttribute("activeNav", "projects");
        if (bindingResult.hasErrors()) {
            return "projects/form";
        }
        try {
            resumeAdminClient.createProject(form.toPayload());
            redirectAttributes.addFlashAttribute("successMessage", "项目「" + form.getTitle() + "」已创建并同步至简历服务。");
            return "redirect:/admin/projects";
        } catch (Exception ex) {
            log.warn("[ResumeAdminVanilla] 创建项目失败: {}", ex.getMessage());
            model.addAttribute("errorMessage", "创建项目失败：" + ex.getMessage());
            return "projects/form";
        }
    }

    /**
     * 【作用】原生 {@code fetch()} 渐进增强删除分支：匹配 {@code X-Requested-With: fetch} 请求头并返回标准 JSON 响应，
     * 供前端 {@code static/js/visitor-actions.js} 在收到 200 OK 后平滑移除表格行 DOM。
     */
    // 【注解】@PostMapping：通过 headers = "X-Requested-With=fetch" 分流原生 ES JS 发起的异步删除请求。
    @PostMapping(value = "/projects/{id}/delete", headers = "X-Requested-With=fetch")
    // 【注解】@ResponseBody：直接序列化 ApiResponse 为 JSON 返回给浏览器 fetch() 调用方。
    @ResponseBody
    public ResponseEntity<ApiResponse<Void>> deleteProjectFetch(
            // 【注解】@PathVariable：告诉 Spring MVC 从异步请求网址 `/admin/projects/{id}/delete` 的占位符中抠出待删除项目的数字主键并传入方法。
            @PathVariable Long id
    ) {
        try {
            resumeAdminClient.deleteProject(id);
            return ResponseEntity.ok(ApiResponse.ok(null));
        } catch (Exception ex) {
            log.warn("[ResumeAdminVanilla] fetch 删除项目失败 id={}: {}", id, ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(ApiResponse.error(502, "删除项目失败：" + ex.getMessage(), null));
        }
    }

    /**
     * 【作用】传统无 JS 表单删除回退分支：删除完成后写入 Flash 提示并 PRG 重定向回项目列表页。
     */
    // 【注解】@PostMapping：处理普通 HTML 表单提交的删除请求，确保无 JS 环境下核心功能 100% 可用。
    @PostMapping("/projects/{id}/delete")
    public String deleteProject(
            // 【注解】@PathVariable：告诉 Spring MVC 从普通表单提交网址 `/admin/projects/{id}/delete` 的占位符中抠出待删除项目的数字主键并传入方法。
            @PathVariable Long id,
            RedirectAttributes redirectAttributes
    ) {
        try {
            resumeAdminClient.deleteProject(id);
            redirectAttributes.addFlashAttribute("successMessage", "项目 #" + id + " 已删除。");
        } catch (Exception ex) {
            log.warn("[ResumeAdminVanilla] 删除项目失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "删除项目失败：" + ex.getMessage());
        }
        return "redirect:/admin/projects";
    }

    /**
     * 【作用】接收仪表盘个人档案快捷编辑表单，校验通过后同步更新下游简历服务并 PRG 重定向回总览页。
     */
    // 【注解】@PostMapping：映射 HTTP POST /admin/profile，处理个人档案快捷更新表单提交。
    @PostMapping("/profile")
    public String updateProfile(
            // 【注解】@Valid：告诉 Spring MVC 在进入方法前先按 ProfileForm 字段上的约束检查必填项与邮箱格式，并把校验结果写进紧邻的 BindingResult。
            // 【注解】@ModelAttribute：让 Spring MVC 把浏览器提交过来的表单字段逐项填进名为 "profileForm" 的模型对象里，方便方法体直接读取。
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
            log.warn("[ResumeAdminVanilla] 更新个人档案失败: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "更新个人档案失败（sp_svc_resume 可能离线）：" + ex.getMessage());
        }
        return "redirect:/admin";
    }
}
