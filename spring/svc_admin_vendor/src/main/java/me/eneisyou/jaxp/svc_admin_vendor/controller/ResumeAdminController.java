package me.eneisyou.jaxp.svc_admin_vendor.controller;

// 导入 Jakarta Bean Validation 级联校验触发注解
import jakarta.validation.Valid;
// 导入 Lombok 构造器生成与日志注解
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
// 导入纯 Java 公共契约库中的同进程简历域契约接口与项目 DTO（定义于 lib_common）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
// 导入本模块的个人档案表单、新建项目表单与带重试的只读查询服务
import me.eneisyou.jaxp.svc_admin_vendor.dto.ProfileForm;
import me.eneisyou.jaxp.svc_admin_vendor.dto.ProjectForm;
import me.eneisyou.jaxp.svc_admin_vendor.service.AdminGatewayService;
// 导入 Spring HTTP 状态码与 ResponseEntity 响应封装类（专供 HTMX 空体删除响应使用）
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
// 导入 Spring MVC 控制器、视图模型、表单校验结果收集器与路由绑定注解
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
// 导入 Spring MVC 重定向一次性 Flash 属性容器，用于在 PRG（Post-Redirect-Get）302 跳转后展示一次提示横幅
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// 导入 Java 列表接口
import java.util.List;

/**
 * 【文件定位】个人档案与作品集项目管理 SSR 控制器（spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/ResumeAdminController.java）
 *
 * - 所属层级：后端管理后台 SSR 域（Vendor 路线）-&gt; 服务端渲染控制层（{@code controller/}）。
 * - 【作用与原理】
 *   承担后台对简历域的全部页面读写操作：
 *   1. <b>作品集列表查询（`GET /admin/projects`）</b>：通过带 Spring 7 {@code @Retryable} 的 {@link AdminGatewayService#fetchProjects()} 拉取项目渲染列表页；
 *   2. <b>新建项目（`GET /admin/projects/new` + `POST /admin/projects`）</b>：采用标准 PRG（Post-Redirect-Get）模式，
 *      校验失败留在表单页原地回显错误，校验通过后经同进程 {@link ResumeModuleApi#createProject} 落库并 302 重定向防止 F5 重复提交；
 *   3. <b>作品集双路径删除（`POST /admin/projects/{id}/delete`）</b>：
 *      - 浏览器启用 JS 时，HTMX 携带 {@code HX-Request: true}（并由 {@code static/js/admin-htmx-csrf.js} 自动注入 CSRF 请求头）命中 [#deleteProjectHtmx(Long)]，
 *        调用同进程 {@link ResumeModuleApi#deleteProject(Long)} 成功后返回 {@code 200 OK} 空响应体，由 {@code hx-target="closest tr"} + {@code hx-swap="outerHTML swap:200ms"} 淡出移除该行；
 *      - 浏览器禁用 JS 时，传统表单不含 {@code HX-Request} 请求头，自动命中 [#deleteProject(Long, RedirectAttributes)] 执行同进程删除并走 PRG 302 重定向；
 *   4. <b>仪表盘个人档案快捷更新（`POST /admin/profile`）</b>：校验通过后调用同进程 {@link ResumeModuleApi#updateProfile} 落库、清缓存并发布进程内简历更新事件。
 * - 【多对多关联文件】
 *   * 下游只读查询与写契约：
 *     - {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java}
 *     - {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java}（生产实现为 {@code spring/svc_resume_mybatis/.../ResumeMybatisService.java}）
 *   * 配套模板与脚本：
 *     - {@code templates/projects/list.html}、{@code templates/projects/project-row.html}、{@code templates/projects/form.html}
 *     - {@code templates/dashboard/profile-form.html}、{@code static/js/admin-htmx-csrf.js}
 *   * 自动化验证：{@code AdminVendorSecurityTest.java}、{@code AdminVendorPlaywrightIT.java}
 */
// 【注解】@Slf4j（来自 Lombok）：编译期生成静态 SLF4J 日志字段 log，用于记录同进程调用简历模块失败时的告警日志。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：声明本类为服务端渲染视图控制器，保证返回模板名和 redirect 指令正常解析，且不被 GlobalExceptionHandler 转为 JSON；
// 仅在返回纯 HTTP 状态码空体的 deleteProjectHtmx() 上单独标注 @ResponseBody。
@Controller
// 【注解】@RequestMapping("/admin")（来自 Spring Web）：统一挂载到受 ROLE_ADMIN 保护的 "/admin" 路径前缀下。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成包含两个 final 字段的全参构造器，由 Spring 自动注入只读重试服务与简历模块契约接口。
@RequiredArgsConstructor
public class ResumeAdminController {

    // 作用：带 Spring 7 @Retryable 的只读查询服务代理 Bean（定义于 service/AdminGatewayService.java）
    private final AdminGatewayService gatewayService;
    // 作用：同进程简历域契约接口 Bean（定义于 lib_common/.../api/ResumeModuleApi.java），专供非幂等写操作（新建/更新/删除）直接调用而不做盲目重试
    private final ResumeModuleApi resumeModuleApi;

    // =========================================================================
    // 【分区】一、作品集项目列表查询与新建项目表单（GET + POST PRG 模式）
    // =========================================================================

    /**
     * 【作用与原理】调用带自动重试的 {@link AdminGatewayService#fetchProjects()} 拉取全部作品集项目，写入 {@code Model} 后渲染 {@code templates/projects/list.html}
     * （列表内每一行复用 {@code templates/projects/project-row.html} 碎片）。
     *
     * @param model Spring MVC 视图模型容器，写入 {@code activeNav}、{@code projects}、{@code serviceOnline} 及异常时的 {@code errorMessage}
     * @return 逻辑视图名 {@code "projects/list"}（对应 {@code templates/projects/list.html}）
     */
    // 【注解】@GetMapping("/projects")（来自 Spring Web）：映射 HTTP GET /admin/projects（等价于 @RequestMapping(path = "/projects", method = RequestMethod.GET)）。
    @GetMapping("/projects")
    public String listProjects(
            // 参数含义：Spring MVC 视图模型容器，向 templates/projects/list.html 传递项目列表与导航高亮标识
            Model model
    ) {
        // 告知 templates/common/navbar.html 高亮显示「作品集管理」菜单项
        model.addAttribute("activeNav", "projects");
        try {
            // 经带 Spring 7 @Retryable 的查询服务拉取全量作品列表
            List<ProjectDto> fetched = gatewayService.fetchProjects();
            // 防御性判空：即使下游返回 null 也转为空不可变列表，防止模板遍历异常
            List<ProjectDto> projects = fetched != null ? fetched : List.of();
            model.addAttribute("projects", projects);
            model.addAttribute("serviceOnline", true);
        } catch (Exception ex) {
            // 重试耗尽仍失败时记录告警并展示页顶红色错误横幅，保持页面框架完整可操作
            log.warn("[ResumeAdminVendor] 加载项目列表失败: {}", ex.getMessage());
            model.addAttribute("projects", List.of());
            model.addAttribute("serviceOnline", false);
            model.addAttribute("errorMessage", "简历模块暂不可用，无法加载项目列表。");
        }
        return "projects/list";
    }

    /**
     * 【作用与原理】向 {@code Model} 放入空的 {@link ProjectForm} 对象（若尚未存在）并渲染新建项目表单页 {@code templates/projects/form.html}。
     *
     * @param model Spring MVC 视图模型容器，写入 {@code activeNav} 与供 <code>th:object="${projectForm}"</code> 绑定的空表单对象
     * @return 逻辑视图名 {@code "projects/form"}（对应 {@code templates/projects/form.html}）
     */
    // 【注解】@GetMapping("/projects/new")（来自 Spring Web）：映射 HTTP GET /admin/projects/new 请求。
    @GetMapping("/projects/new")
    public String newProjectForm(
            // 参数含义：Spring MVC 视图模型容器，供 templates/projects/form.html 绑定空 ProjectForm 表单对象
            Model model
    ) {
        // 保持顶部导航栏「作品集管理」菜单项高亮
        model.addAttribute("activeNav", "projects");
        // 仅当模型中尚未存在 projectForm 时创建默认空对象（displayOrder = 10，highlight = false）
        if (!model.containsAttribute("projectForm")) {
            model.addAttribute("projectForm", new ProjectForm());
        }
        return "projects/form";
    }

    /**
     * 【作用与原理】处理新建项目表单提交（带 Spring Security CSRF 校验）：
     * 1. 若 {@code @Valid} 发现字段校验错误（保存在 {@code bindingResult}），直接返回 {@code "projects/form"} 原地保留输入并显示字段下方红字提示；
     * 2. 校验通过则调用 {@code form.toCommand()} 转为不可变 {@code CreateProjectCommand}，经同进程 {@link ResumeModuleApi#createProject} 落库并刷新缓存；
     * 3. 成功后写入一次性 Flash 提示并返回 {@code "redirect:/admin/projects"} 完成 PRG（Post-Redirect-Get）防重复提交。
     *
     * @param form               由 Spring MVC {@code @ModelAttribute} 绑定并触发 {@code @Valid} 校验的新建项目表单对象（定义于 {@code dto/ProjectForm.java}）
     * @param bindingResult      紧跟在 {@code @Valid} 参数之后的校验错误收集器；《框架强制》 必须紧邻被校验参数声明，否则校验失败时会直接抛异常而不进入本方法体
     * @param model              Spring MVC 视图模型容器，在校验失败或写库报错退回表单页时传递 {@code activeNav} 与 {@code errorMessage}
     * @param redirectAttributes Spring MVC 重定向一次性 Flash 属性容器，用于跨 302 跳转向列表页传递 {@code successMessage}
     * @return 校验/保存失败返回 {@code "projects/form"} 原地回显；保存成功返回 {@code "redirect:/admin/projects"}
     */
    // 【注解】@PostMapping("/projects")（来自 Spring Web）：映射 HTTP POST /admin/projects 表单提交（受 AdminSecurityConfig CSRF 保护）。
    @PostMapping("/projects")
    public String createProject(
            // 【注解】@Valid（来自 Jakarta Bean Validation）：按 dto/ProjectForm.java 上的 @NotBlank / @Pattern / @Size 规则校验全部字段，结果存入紧邻的 bindingResult。
            // 【注解】@ModelAttribute("projectForm")（来自 Spring Web）：将 POST 表单字段绑定到 ProjectForm 实例，并以 "projectForm" 为键回放入 Model 供失败回显。
            // 参数含义：浏览器提交的新建项目表单数据模型（定义于 dto/ProjectForm.java）
            @Valid @ModelAttribute("projectForm") ProjectForm form,
            // 参数含义：Spring MVC 自动传入的表单校验结果对象（必须紧跟 @Valid 参数之后，用于检查字段级错误）
            BindingResult bindingResult,
            // 参数含义：当前请求视图模型，退回表单页时传递导航高亮与错误信息
            Model model,
            // 参数含义：重定向一次性 Flash 属性容器，写入的 successMessage 在 302 跳转后的列表页消费一次即销毁
            RedirectAttributes redirectAttributes
    ) {
        // 确保无论成功还是原地回显，导航栏均高亮「作品集管理」
        model.addAttribute("activeNav", "projects");
        // 若存在任何 Jakarta Bean Validation 校验错误，直接原样渲染表单页，Thymeleaf 通过 th:errors="*{...}" 逐项红字提示
        if (bindingResult.hasErrors()) {
            return "projects/form";
        }
        try {
            // 将表单对象转为不可变 CreateProjectCommand，同进程直调简历模块落库、清 Redis 缓存并广播 ResumeUpdatedLocalEvent
            resumeModuleApi.createProject(form.toCommand());
            // 写入一次性成功提示并按 PRG 模式 302 重定向到项目列表页
            redirectAttributes.addFlashAttribute("successMessage", "项目「" + form.getTitle() + "」已创建并同步至简历模块。");
            return "redirect:/admin/projects";
        } catch (Exception ex) {
            // 如遇 slug 唯一键冲突或数据库异常，留在当前表单页并展示错误横幅，保留管理员已填写的输入内容
            log.warn("[ResumeAdminVendor] 创建项目失败: {}", ex.getMessage());
            model.addAttribute("errorMessage", "创建项目失败：" + ex.getMessage());
            return "projects/form";
        }
    }

    // =========================================================================
    // 【分区】二、作品集项目删除（HTMX 局部无刷新分支 + 传统表单 PRG 回退分支）
    // =========================================================================

    /**
     * 【作用与原理】HTMX 局部无刷新删除分支：利用 {@code headers = "HX-Request=true"} 专收 HTMX 发起的删除请求；
     * 调用同进程 {@link ResumeModuleApi#deleteProject(Long)} 成功后返回 {@code 200 OK} 空响应体，
     * 前端 {@code templates/projects/project-row.html} 上的 {@code hx-target="closest tr"} + {@code hx-swap="outerHTML swap:200ms"} 会把整行替换为“空”实现平滑淡出移除。
     * 【避坑提醒】下游删除失败时必须返回 5xx（此处返回 {@code 502 Bad Gateway}），绝不能返回 {@code 200 OK}，否则 HTMX 会在后端未删掉记录时误把前端行移除。
     *
     * @param id 从 URL 路径 <code>/admin/projects/{id}/delete</code> 提取的待删除项目数据库主键
     * @return 删除成功返回 {@code 200 OK} 空体；失败返回 {@code 502 Bad Gateway} 空体
     */
    // 【注解】@PostMapping(value = "/projects/{id}/delete", headers = "HX-Request=true")（来自 Spring Web）：
    //   作用与效果：按请求头 HX-Request=true 精准分流 HTMX 异步删除请求，与下方无 headers 条件的传统表单方法共用同一 URL 而不冲突。
    @PostMapping(value = "/projects/{id}/delete", headers = "HX-Request=true")
    // 【注解】@ResponseBody（来自 Spring Web）：
    //   作用与效果：绕过 Thymeleaf 视图解析，直接将 ResponseEntity 的状态码与空响应体写入 HTTP 响应；
    //   等效说明：因为返回类型已是 ResponseEntity<Void>，Spring MVC 本身也会跳过视图解析，但显式标注 @ResponseBody 可让代码意图更清晰。
    @ResponseBody
    public ResponseEntity<Void> deleteProjectHtmx(
            // 【注解】@PathVariable（来自 Spring Web）：结合 -parameters 编译参数提取路径占位符 {id} 并转换为 Long（等效于 @PathVariable("id")）。
            // 参数含义：待删除作品集项目的数据库主键 ID（来自 templates/projects/project-row.html 中的 hx-post URL）
            @PathVariable Long id
    ) {
        try {
            // 同进程直调简历模块契约删除指定项目并刷新缓存
            resumeModuleApi.deleteProject(id);
            // 返回 200 OK 空体，指示 HTMX 用空内容替换 closest tr 从而移除整行
            return ResponseEntity.ok().build();
        } catch (Exception ex) {
            log.warn("[ResumeAdminVendor] HTMX 删除项目失败 id={}: {}", id, ex.getMessage());
            // 返回 502 错误状态，阻止 HTMX 执行 DOM 移除，避免前后端状态不一致
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
        }
    }

    /**
     * 【作用与原理】传统 HTML 表单删除回退分支：当浏览器禁用 JavaScript 时，表单直接提交普通 POST（不带 {@code HX-Request} 请求头），
     * 由本方法调用同进程 {@link ResumeModuleApi#deleteProject(Long)} 删除后写入 Flash 提示并 302 重定向回列表页，实现渐进增强。
     *
     * @param id                 从 URL 路径 <code>/admin/projects/{id}/delete</code> 提取的待删除项目主键 ID
     * @param redirectAttributes 重定向一次性 Flash 属性容器，用于传回成功或失败横幅提示
     * @return 重定向视图指令 {@code "redirect:/admin/projects"}
     */
    // 【注解】@PostMapping("/projects/{id}/delete")（来自 Spring Web）：接收未带 HX-Request 头的原生 HTML form POST 删除请求（原生表单只支持 GET/POST）。
    @PostMapping("/projects/{id}/delete")
    public String deleteProject(
            // 【注解】@PathVariable（来自 Spring Web）：提取路径变量 {id} 转为 Long 主键。
            // 参数含义：待删除作品集项目的数据库主键 ID
            @PathVariable Long id,
            // 参数含义：Spring MVC 重定向一次性 Flash 容器，向跳转后的项目列表页传递删除结果消息
            RedirectAttributes redirectAttributes
    ) {
        try {
            // 同进程直调简历模块契约删除项目
            resumeModuleApi.deleteProject(id);
            redirectAttributes.addFlashAttribute("successMessage", "项目 #" + id + " 已删除。");
        } catch (Exception ex) {
            log.warn("[ResumeAdminVendor] 删除项目失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "删除项目失败：" + ex.getMessage());
        }
        // 按 PRG 模式 302 跳转回项目列表页重新加载最新列表
        return "redirect:/admin/projects";
    }

    // =========================================================================
    // 【分区】三、仪表盘个人档案快捷更新
    // =========================================================================

    /**
     * 【作用与原理】处理控制台首页 {@code templates/dashboard/profile-form.html} 提交的个人档案更新表单，
     * 校验通过后转为不可变 {@code UpdateProfileCommand} 调用同进程 {@link ResumeModuleApi#updateProfile} 写库并触发缓存与数字分身快照刷新，最后 PRG 重定向回 {@code /admin}。
     *
     * @param form               由 {@code @ModelAttribute} 绑定并经 {@code @Valid} 校验的个人档案表单对象（定义于 {@code dto/ProfileForm.java}）
     * @param bindingResult      紧邻 {@code @Valid} 参数声明的校验结果收集器，用于判断必填项或邮箱格式是否合规
     * @param redirectAttributes 重定向一次性 Flash 属性容器，向 {@code /admin} 首页传递更新成功或错误提示
     * @return 统一返回重定向指令 {@code "redirect:/admin"}
     */
    // 【注解】@PostMapping("/profile")（来自 Spring Web）：映射 HTTP POST /admin/profile 个人档案提交请求（受 CSRF 保护）。
    @PostMapping("/profile")
    public String updateProfile(
            // 【注解】@Valid（来自 Jakarta Bean Validation）：校验 dto/ProfileForm.java 上的非空、长度与 @Email 约束。
            // 【注解】@ModelAttribute("profileForm")（来自 Spring Web）：将提交的表单字段绑定到 ProfileForm 对象。
            // 参数含义：管理员在仪表盘编辑提交的个人档案表单对象（定义于 dto/ProfileForm.java）
            @Valid @ModelAttribute("profileForm") ProfileForm form,
            // 参数含义：紧随 @Valid 参数的校验结果收集器
            BindingResult bindingResult,
            // 参数含义：重定向一次性 Flash 属性容器，用于向跳转后的控制台总览页输出横幅消息
            RedirectAttributes redirectAttributes
    ) {
        // 若必填项为空或邮箱格式不合法，写入错误 Flash 提示并跳回总览页
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "个人档案校验未通过，请检查必填字段与邮箱格式。");
            return "redirect:/admin";
        }
        try {
            // 转为不可变 UpdateProfileCommand，同进程直调简历模块写库、清理 Redis 缓存并发布 ResumeUpdatedLocalEvent
            resumeModuleApi.updateProfile(form.toCommand());
            redirectAttributes.addFlashAttribute("successMessage", "个人档案已更新，并已触发缓存刷新。");
        } catch (Exception ex) {
            log.warn("[ResumeAdminVendor] 更新个人档案失败: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "更新个人档案失败：" + ex.getMessage());
        }
        // 按 PRG 模式 302 重定向回控制台总览页
        return "redirect:/admin";
    }
}
