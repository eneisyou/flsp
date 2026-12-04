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
 * 【文件定位】简历个人档案与作品集项目管理控制器（sp_svc_admin_vanilla/.../controller/ResumeAdminController.java）
 * <p>
 * - 所属层级：后端 Web 控制层（controller/） -> 简历与作品集业务域。
 * - 【作用与原理】
 *   提供作品集项目列表页、新建项目表单展示与提交校验、个人档案快捷更新，以及支持“渐进增强”的双路径项目删除接口：
 *   同一条删除地址 {@code POST /admin/projects/{id}/delete} 通过请求头 {@code X-Requested-With: fetch} 自动分流，
 *   让启用 JavaScript 的浏览器享受无刷新局部删除，禁用 JavaScript 的浏览器则无缝退回传统表单提交与重定向。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@link AdminGatewayService}：由 {@code @Service} 注册并叠加 Spring 7 {@code @Retryable} 代理，专门负责只读项目列表查询；</li>
 *     <li>{@link ResumeAdminClient}：由 {@link me.eneisyou.sp_svc_admin_vanilla.config.AdminHttpClientConfig#resumeAdminClient(String)} 创建并注册的声明式 HTTP 代理 Bean，直接负责新增、修改与删除等写操作。</li>
 *   </ul>
 * - 【调用链路】
 *   <ul>
 *     <li>项目列表：{@code GET /admin/projects} → {@code AdminGatewayService#fetchProjects} → Thymeleaf 渲染 {@code projects/list.html} 与 {@code projects/project-row.html}；</li>
 *     <li>新建项目：{@code GET /admin/projects/new} 渲染 {@code projects/form.html} → {@code POST /admin/projects} 校验通过后调 {@code ResumeAdminClient#createProject} → PRG 302 跳转列表页；</li>
 *     <li>渐进增强删除（有 JS）：点击删除 → {@code confirm-dialog.js} 弹出原生 {@code <dialog>} 确认 → {@code visitor-actions.js} 读取 {@code <meta name="_csrf">} 发出 {@code fetch()}（携带 {@code X-Requested-With: fetch} 与 CSRF 请求头）→ 命中 {@link #deleteProjectFetch(Long)} 返回 200 JSON → 前端淡出移除该行 DOM；</li>
 *     <li>无 JS 回退删除：标准 {@code <form method="post">} 自动携带隐藏域 {@code _csrf} 提交 → 命中 {@link #deleteProject(Long, RedirectAttributes)} → PRG 302 刷新列表页。</li>
 *   </ul>
 * - 【对比学习】
 *   与 {@code sp_svc_admin_vendor}（端口 8084）相比，Vendor 版在项目列表页借助 HTMX 发送 {@code HX-Request} 请求并接收空 HTML 碎片替换表格行，
 *   而本模块（Vanilla 版）不引入任何前端库，直接用原生 {@code fetch()} + {@code X-Requested-With: fetch} 换取标准 {@code ApiResponse} JSON 并由几十行原生 DOM 代码完成行移除。
 * - 【避坑提醒】
 *   1. {@link #deleteProjectFetch(Long)} 与 {@link #deleteProject(Long, RedirectAttributes)} 共享同一个 URL 路径，必须靠 {@code headers = "X-Requested-With=fetch"} 精确区分，避免 Spring MVC 启动时因重复路由映射报错；
 *   2. 本类使用 {@code @Controller}（仅在 JSON 分支方法上单独加 {@code @ResponseBody}），这样普通网页渲染路径就不会被 {@code sp_lib_config} 的 {@code GlobalExceptionHandler}（只拦截 {@code @RestController}）强行接管成 JSON 响应。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期生成日志对象 log，用于记录调用下游简历服务失败时的告警信息。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：声明本类为 Thymeleaf 服务端渲染控制器，同时允许个别方法通过 @ResponseBody 返回 JSON。
@Controller
// 【注解】@RequestMapping("/admin")（来自 Spring MVC）：为个人档案和作品集管理的所有处理方法统一添加 "/admin" 路径前缀。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成全参构造器，由 Spring 自动注入只读网关 AdminGatewayService 与写客户端 ResumeAdminClient。
@RequiredArgsConstructor
public class ResumeAdminController {

    private final AdminGatewayService gatewayService;
    private final ResumeAdminClient resumeAdminClient;

    // =========================================================================
    // 【分区】一、作品集项目列表查询与新建表单提交（PRG 防重复提交模式）
    // =========================================================================

    /**
     * 【作用与原理】通过带退避重试的只读网关拉取全量作品集项目，渲染 {@code templates/projects/list.html}（每一行由 {@code projects/project-row.html} 渲染）。
     */
    // 【注解】@GetMapping("/projects")（来自 Spring MVC）：映射 HTTP GET /admin/projects 请求。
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
     * 【作用与原理】准备空白的 {@link ProjectForm} 对象放入模型，渲染新建作品集表单页面 {@code templates/projects/form.html}。
     */
    // 【注解】@GetMapping("/projects/new")（来自 Spring MVC）：映射 HTTP GET /admin/projects/new 请求。
    @GetMapping("/projects/new")
    public String newProjectForm(Model model) {
        model.addAttribute("activeNav", "projects");
        if (!model.containsAttribute("projectForm")) {
            model.addAttribute("projectForm", new ProjectForm());
        }
        return "projects/form";
    }

    /**
     * 【作用与原理】接收新建项目表单并触发后端字段校验：校验失败时直接返回 {@code projects/form.html} 原地显示红字错误与原输入；
     * 校验通过并调用下游创建成功后，写入一次性 Flash 提示并按 PRG（Post-Redirect-Get）模式 302 重定向到项目列表，防止按 F5 重复提交。
     */
    // 【注解】@PostMapping("/projects")（来自 Spring MVC）：映射 HTTP POST /admin/projects 表单提交请求。
    @PostMapping("/projects")
    public String createProject(
            // 【注解】@Valid（来自 Jakarta Validation）：在进入方法前触发 ProjectForm 上的 @NotBlank / @Pattern / @Size 规则校验，并把错误收集到紧邻的 BindingResult 中。
            // 【注解】@ModelAttribute("projectForm")（来自 Spring MVC）：把表单提交参数填入名为 "projectForm" 的模型对象，确保校验失败退回页面时保留用户输入。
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

    // =========================================================================
    // 【分区】二、作品集项目删除（原生 fetch() JSON 与无 JS 表单 PRG 双路径）
    // =========================================================================

    /**
     * 【作用与原理】原生 {@code fetch()} 异步删除分支：当浏览器启用 JS 时，{@code static/js/visitor-actions.js}
     * 在用户确认原生 {@code <dialog>} 后携带 {@code X-Requested-With: fetch} 与 CSRF 请求头命中本方法，拿到 200 JSON 后平滑移除表格行。
     */
    // 【注解】@PostMapping(value = "/projects/{id}/delete", headers = "X-Requested-With=fetch")（来自 Spring MVC）：
    //   通过请求头条件精准分流前端原生 fetch() 发出的异步删除请求。
    @PostMapping(value = "/projects/{id}/delete", headers = "X-Requested-With=fetch")
    // 【注解】@ResponseBody（来自 Spring MVC）：跳过 Thymeleaf 视图渲染，直接把 ResponseEntity 中的 ApiResponse 序列化为 JSON 返回给 fetch() 调用方。
    @ResponseBody
    public ResponseEntity<ApiResponse<Void>> deleteProjectFetch(
            // 【注解】@PathVariable（来自 Spring MVC）：从路径 /admin/projects/{id}/delete 中提取待删除项目的数字主键。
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
     * 【作用与原理】无 JS 环境下的普通 HTML 表单删除回退分支：未携带 {@code X-Requested-With: fetch} 时命中本方法，
     * 删除完成后把提示写入 Flash 属性并 302 重定向回项目列表页，保证核心删除功能在禁用脚本时依然完整可用。
     */
    // 【注解】@PostMapping("/projects/{id}/delete")（来自 Spring MVC）：处理普通 HTML 表单提交的删除请求。
    @PostMapping("/projects/{id}/delete")
    public String deleteProject(
            // 【注解】@PathVariable（来自 Spring MVC）：从普通表单提交路径 /admin/projects/{id}/delete 中提取项目主键。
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

    // =========================================================================
    // 【分区】三、仪表盘个人档案快捷更新
    // =========================================================================

    /**
     * 【作用与原理】接收仪表盘 {@code dashboard/profile-form.html} 提交的个人档案修改表单，校验通过后调用下游简历服务更新并刷新缓存，
     * 最后统一通过 PRG 重定向回到 {@code /admin} 总览页展示 Flash 反馈横幅。
     */
    // 【注解】@PostMapping("/profile")（来自 Spring MVC）：映射 HTTP POST /admin/profile 个人档案更新请求。
    @PostMapping("/profile")
    public String updateProfile(
            // 【注解】@Valid（来自 Jakarta Validation）：按 ProfileForm 上的注解检查姓名、职业定位、简介必填与邮箱格式。
            // 【注解】@ModelAttribute("profileForm")（来自 Spring MVC）：把浏览器提交的个人档案字段填充进 ProfileForm 对象。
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
