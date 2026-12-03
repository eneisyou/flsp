package me.eneisyou.sp_svc_admin_vendor.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vendor.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin_vendor.dto.ProfileForm;
import me.eneisyou.sp_svc_admin_vendor.dto.ProjectForm;
import me.eneisyou.sp_svc_admin_vendor.service.AdminGatewayService;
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
 * 【L1 文件定位】简历档案与精选作品集管理控制器（支持 HTMX 无刷新删除 + 传统 PRG 渐进增强双路径）
 * <p>
 * - 职责：提供作品集列表页、新建项目校验表单、个人档案快捷更新，以及兼顾 HTMX 与纯表单提交的项目删除接口。
 * - 双路径路由教学要点：
 *   1) 当浏览器由 HTMX 发起删除请求时，请求头会自动携带 {@code HX-Request: true}，命中 {@link #deleteProjectHtmx(Long)}
 *      并返回 {@code 200 OK} 空响应体，配合 {@code templates/projects/project-row.html} 上的 {@code hx-swap="outerHTML"}
 *      立即平滑移除该表格行而无需整页刷新；
 *   2) 当浏览器禁用 JS 或通过传统表单直接提交时，自动命中 {@link #deleteProject(Long, RedirectAttributes)}
 *      走标准 PRG（Post-Redirect-Get）模式重定向回列表页并展示一次性 Flash 提示。
 */
// 【注解】@Slf4j：让 Lombok 在编译期自动为本控制器生成 SLF4J 日志对象 log，用来在调用下游简历微服务出错时记录清晰的告警信息。
@Slf4j
// 【注解】@Controller：Spring MVC 视图控制器，负责渲染 projects 业务域模板并在写操作后返回重定向或局部响应。
@Controller
// 【注解】@RequestMapping：为本控制器里的个人档案与作品集管理接口统一加上 "/admin" 路径前缀，省去在每个处理方法里重复书写。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor：Lombok 生成构造器注入只读重试网关 AdminGatewayService 与写客户端 ResumeAdminClient。
@RequiredArgsConstructor
public class ResumeAdminController {

    private final AdminGatewayService gatewayService;
    private final ResumeAdminClient resumeAdminClient;

    /**
     * 【作用】拉取全量作品集项目并渲染 {@code templates/projects/list.html}（每行由 {@code projects/project-row.html} 碎片渲染）。
     */
    // 【注解】@GetMapping：映射 HTTP GET /admin/projects，读取下游项目列表填充模型并返回作品集列表视图。
    @GetMapping("/projects")
    public String listProjects(Model model) {
        model.addAttribute("activeNav", "projects");
        try {
            ApiResponse<List<ProjectDto>> response = gatewayService.fetchProjects();
            List<ProjectDto> projects = (response != null && response.data() != null) ? response.data() : List.of();
            model.addAttribute("projects", projects);
            model.addAttribute("serviceOnline", true);
        } catch (Exception ex) {
            log.warn("[ResumeAdminVendor] 加载项目列表失败: {}", ex.getMessage());
            model.addAttribute("projects", List.of());
            model.addAttribute("serviceOnline", false);
            model.addAttribute("errorMessage", "sp_svc_resume 服务暂不可达，无法加载项目列表。");
        }
        return "projects/list";
    }

    /**
     * 【作用】初始化空白表单对象并渲染新建项目表单页 {@code templates/projects/form.html}。
     */
    // 【注解】@GetMapping：把浏览器发来的 HTTP GET /admin/projects/new 请求交由本方法处理，先往页面模型里放一个空的 projectForm，让模板上的 th:object 能顺利渲染输入框。
    @GetMapping("/projects/new")
    public String newProjectForm(Model model) {
        model.addAttribute("activeNav", "projects");
        if (!model.containsAttribute("projectForm")) {
            model.addAttribute("projectForm", new ProjectForm());
        }
        return "projects/form";
    }

    /**
     * 【作用】接收新建项目表单提交，校验不通过时原地回显字段错误，校验通过后调用下游服务并执行 PRG 重定向。
     */
    // 【注解】@PostMapping：映射 HTTP POST /admin/projects，处理带 CSRF 令牌保护的新建项目表单提交。
    @PostMapping("/projects")
    public String createProject(
            // 【注解】@Valid：触发 ProjectForm 上的 Jakarta Bean Validation 规则，并将错误写入紧邻的 BindingResult。
            // 【注解】@ModelAttribute：告诉 Spring MVC 把表单里提交上来的所有字段值填进名为 "projectForm" 的模型对象里，这样校验不通过退回页面时，管理员刚写的内容还能原样保留。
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
            log.warn("[ResumeAdminVendor] 创建项目失败: {}", ex.getMessage());
            model.addAttribute("errorMessage", "创建项目失败：" + ex.getMessage());
            return "projects/form";
        }
    }

    /**
     * 【作用】HTMX 局部删除分支：匹配 {@code HX-Request: true} 请求头，删除成功后返回 {@code 200 OK} 空响应体，
     * 使前端 HTMX 通过 {@code hx-swap="outerHTML"} 直接将对应表格行从 DOM 中移除，实现零整页刷新。
     */
    // 【注解】@PostMapping：通过 headers = "HX-Request=true" 精准分流 HTMX 发起的项目删除请求。
    @PostMapping(value = "/projects/{id}/delete", headers = "HX-Request=true")
    // 【注解】@ResponseBody：直接输出 HTTP 状态码与空响应体，不触发 Thymeleaf 视图解析器查找模板。
    @ResponseBody
    public ResponseEntity<Void> deleteProjectHtmx(
            // 【注解】@PathVariable：告诉 Spring MVC 从 HTMX 请求网址 `/admin/projects/{id}/delete` 的占位符中抠出待删除作品的数字主键并传入方法。
            @PathVariable Long id
    ) {
        try {
            resumeAdminClient.deleteProject(id);
            return ResponseEntity.ok().build();
        } catch (Exception ex) {
            log.warn("[ResumeAdminVendor] HTMX 删除项目失败 id={}: {}", id, ex.getMessage());
            // 返回 502 错误状态，确保 HTMX 不会在下游删除失败时把前端列表行误删掉
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
        }
    }

    /**
     * 【作用】传统表单删除回退分支：无 {@code HX-Request} 请求头时，删除完毕后按 PRG 模式重定向回项目列表页。
     */
    // 【注解】@PostMapping：处理普通 HTML 表单提交的项目删除请求（标准 HTML form 仅支持 GET/POST，内部再转发 REST DELETE）。
    @PostMapping("/projects/{id}/delete")
    public String deleteProject(
            // 【注解】@PathVariable：告诉 Spring MVC 从请求网址 `/admin/projects/{id}/delete` 的占位符里抠出待删除项目的数字主键，并自动转成 Long 传给这个方法。
            @PathVariable Long id,
            RedirectAttributes redirectAttributes
    ) {
        try {
            resumeAdminClient.deleteProject(id);
            redirectAttributes.addFlashAttribute("successMessage", "项目 #" + id + " 已删除。");
        } catch (Exception ex) {
            log.warn("[ResumeAdminVendor] 删除项目失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "删除项目失败：" + ex.getMessage());
        }
        return "redirect:/admin/projects";
    }

    /**
     * 【作用】接收仪表盘个人档案快捷编辑表单提交，校验后同步更新下游简历服务并 PRG 重定向回总览页。
     */
    // 【注解】@PostMapping：映射 HTTP POST /admin/profile，处理仪表盘快捷表单提交并写入 Flash 反馈消息。
    @PostMapping("/profile")
    public String updateProfile(
            // 【注解】@Valid：告诉 Spring MVC 在进入方法前先按 ProfileForm 字段上的校验规则检查必填项和邮箱格式，并把结果放进后面的 BindingResult。
            // 【注解】@ModelAttribute：让 Spring MVC 把浏览器提交过来的表单字段逐一填进名为 "profileForm" 的对象里，同时放入模型供视图层使用。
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
            log.warn("[ResumeAdminVendor] 更新个人档案失败: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "更新个人档案失败（sp_svc_resume 可能离线）：" + ex.getMessage());
        }
        return "redirect:/admin";
    }
}
