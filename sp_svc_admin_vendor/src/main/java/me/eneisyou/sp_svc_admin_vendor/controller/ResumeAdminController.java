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
 * 【文件定位】简历档案与作品集项目管理控制器（sp_svc_admin_vendor/.../controller/ResumeAdminController.java）
 * <p>
 * - 所属层级：后端服务端渲染控制器层（controller/）。
 * - 【作用与原理】
 *   负责作品集列表展示、新建项目表单校验与保存、仪表盘个人档案快捷更新，以及同时兼容 HTMX 无刷新删除与传统表单回退的项目删除接口。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code gatewayService}：来自 {@link AdminGatewayService}（带 Spring 7 {@code @Retryable} 的只读查询服务）；</li>
 *     <li>{@code resumeAdminClient}：由 {@link me.eneisyou.sp_svc_admin_vendor.config.AdminHttpClientConfig#resumeAdminClient(String)} 创建动态代理，供非幂等写操作直接调用。</li>
 *   </ul>
 * - 【调用链路】
 *   <ol>
 *     <li>列表与表单：浏览器请求 -> Spring Security 7 鉴权 -> 本类查询或保存 -> Thymeleaf 渲染 {@code projects/list.html} / {@code projects/form.html} 或 PRG 302 重定向；</li>
 *     <li>HTMX 局部删除：浏览器点击「确认删除」-> {@code static/js/admin-htmx-csrf.js} 注入 CSRF 请求头且 HTMX 自动带上 {@code HX-Request: true} ->
 *         命中 {@link #deleteProjectHtmx(Long)} -> 调用下游 {@code DELETE /api/v1/resume/projects/{id}} -> 返回 {@code 200 OK} 空响应体 ->
 *         模板上的 {@code hx-target="closest tr"} + {@code hx-swap="outerHTML swap:200ms"} 直接把这一行淡出移除；</li>
 *     <li>渐进增强回退：若浏览器禁用 JS，传统表单 POST 不含 {@code HX-Request} 请求头，自动落入 {@link #deleteProject(Long, RedirectAttributes)} 走标准 PRG 重定向。</li>
 *   </ol>
 * - 【避坑提醒】
 *   本类使用 {@code @Controller} 而非 {@code @RestController}，确保页面渲染、表单校验回显和重定向不被公共库 {@code GlobalExceptionHandler} 改写成 JSON；
 *   仅在需要直接返回空响应体的 {@link #deleteProjectHtmx(Long)} 方法上单独加 {@code @ResponseBody}。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成日志对象 log，用于在调用下游简历服务失败时打印清晰的告警信息。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：声明本类为服务端渲染视图控制器，负责渲染模板、执行 PRG 重定向以及局部响应。
@Controller
// 【注解】@RequestMapping（来自 Spring Web）：为本控制器里的个人档案与作品集路径统一加上 "/admin" 前缀。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成全参构造器，注入只读重试服务 AdminGatewayService 和写客户端 ResumeAdminClient。
@RequiredArgsConstructor
public class ResumeAdminController {

    private final AdminGatewayService gatewayService;
    private final ResumeAdminClient resumeAdminClient;

    // =========================================================================
    // 【分区】一、作品集项目列表查询与新建项目表单
    // =========================================================================

    /**
     * 【作用与原理】通过带重试的网关拉取全部作品集项目，渲染 {@code templates/projects/list.html}（表格每行由 {@code projects/project-row.html} 碎片渲染）。
     */
    // 【注解】@GetMapping（来自 Spring Web）：处理 HTTP GET /admin/projects 请求，拉取项目列表并渲染作品集管理页。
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
     * 【作用与原理】往页面模型放入空的 {@link ProjectForm} 对象并渲染新建项目页面 {@code templates/projects/form.html}。
     */
    // 【注解】@GetMapping（来自 Spring Web）：处理 HTTP GET /admin/projects/new 请求，准备初始表单对象供模板 th:object 使用。
    @GetMapping("/projects/new")
    public String newProjectForm(Model model) {
        model.addAttribute("activeNav", "projects");
        if (!model.containsAttribute("projectForm")) {
            model.addAttribute("projectForm", new ProjectForm());
        }
        return "projects/form";
    }

    /**
     * 【作用与原理】接收新建项目表单提交并执行参数校验：有错误时留在表单页原地回显错误信息，校验通过后转为不可变载荷发送给下游简历服务并执行 PRG 重定向。
     * 【数据流向】浏览器 POST 表单字段 -> Spring MVC 填入 {@link ProjectForm} -> {@code @Valid} 校验 -> {@code form.toPayload()} 转为 {@code ProjectCreatePayload} ->
     * {@code ResumeAdminClient#createProject} -> 写入 Flash 提示并 302 跳转 {@code /admin/projects} 防止 F5 重复提交。
     */
    // 【注解】@PostMapping（来自 Spring Web）：处理带 CSRF 令牌校验的 HTTP POST /admin/projects 表单提交请求。
    @PostMapping("/projects")
    public String createProject(
            // 【注解】@Valid（来自 Jakarta Validation）：按 ProjectForm 字段上的校验规则执行检查，并把失败详情收集到紧邻的 BindingResult 中。
            // 【注解】@ModelAttribute（来自 Spring Web）：把表单提交参数填入名为 "projectForm" 的模型对象里，校验失败退回页面时能原样保留用户输入。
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

    // =========================================================================
    // 【分区】二、作品集项目删除（HTMX 局部无刷新分支 + 传统表单回退分支）
    // =========================================================================

    /**
     * 【作用与原理】HTMX 局部删除分支：仅匹配带 {@code HX-Request: true} 请求头的删除请求。
     * 下游删除成功后返回 {@code 200 OK} 空响应体，前端 HTMX 根据 {@code hx-target="closest tr"} 与 {@code hx-swap="outerHTML swap:200ms"}
     * 把这一整行替换为“空”，实现零整页刷新的平滑移除。
     * 【避坑提醒】下游删除失败时必须返回 5xx（此处为 {@code 502 Bad Gateway}），绝不能返回 {@code 200 OK}，否则 HTMX 会在后端没删掉的情况下把前端行误删！
     */
    // 【注解】@PostMapping（来自 Spring Web）：利用 headers = "HX-Request=true" 专门分流 HTMX 发起的项目删除请求，与下方传统表单方法互不冲突。
    @PostMapping(value = "/projects/{id}/delete", headers = "HX-Request=true")
    // 【注解】@ResponseBody（来自 Spring Web）：直接把 ResponseEntity 的状态码与空响应体发给浏览器，不经过 Thymeleaf 模板视图解析。
    @ResponseBody
    public ResponseEntity<Void> deleteProjectHtmx(
            // 【注解】@PathVariable（来自 Spring Web）：从路径 /admin/projects/{id}/delete 中提取待删除项目的数字主键并转为 Long。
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
     * 【作用与原理】传统表单删除回退分支：当请求未携带 {@code HX-Request} 请求头时，删除完成后写入 Flash 提示并按 PRG 模式 302 重定向回项目列表页。
     */
    // 【注解】@PostMapping（来自 Spring Web）：接收普通 HTML 表单提交的删除请求（原生 HTML form 只支持 GET/POST，由本方法再转调下游 REST DELETE）。
    @PostMapping("/projects/{id}/delete")
    public String deleteProject(
            // 【注解】@PathVariable（来自 Spring Web）：从路径 /admin/projects/{id}/delete 提取待删除项目的数字主键传入方法。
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

    // =========================================================================
    // 【分区】三、仪表盘个人档案快捷更新
    // =========================================================================

    /**
     * 【作用与原理】接收控制台首页个人档案编辑表单的提交，校验通过后调用下游 {@code PUT /api/v1/resume/profile} 更新档案并刷新缓存，最后 PRG 重定向回总览页。
     */
    // 【注解】@PostMapping（来自 Spring Web）：处理 HTTP POST /admin/profile 个人档案快捷更新表单提交。
    @PostMapping("/profile")
    public String updateProfile(
            // 【注解】@Valid（来自 Jakarta Validation）：在进入方法体前先按 ProfileForm 上的约束检查必填项、长度与邮箱格式，结果存入紧邻的 BindingResult。
            // 【注解】@ModelAttribute（来自 Spring Web）：将浏览器提交的表单字段逐一填入名为 "profileForm" 的对象中。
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
