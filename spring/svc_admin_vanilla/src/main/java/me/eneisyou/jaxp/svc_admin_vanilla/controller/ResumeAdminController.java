// 声明当前类所属的 Java 包路径，归属纯原生 SSR 管理后台模块的 Web 控制层
package me.eneisyou.jaxp.svc_admin_vanilla.controller;

// 导入 Jakarta Bean Validation @Valid 注解，用于触发表单模型上的字段校验规则
import jakarta.validation.Valid;
// 导入 Lombok @RequiredArgsConstructor，编译期为两个 final 依赖生成构造器用于 Spring 自动注入
import lombok.RequiredArgsConstructor;
// 导入 Lombok @Slf4j，编译期生成日志对象 log 用于输出读写异常告警
import lombok.extern.slf4j.Slf4j;
// 导入简历模块跨模块直调契约接口（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi;
// 导入作品集项目 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
// 导入统一 JSON 响应信封（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/ApiResponse.java）
import me.eneisyou.jaxp.lib_common.model.ApiResponse;
// 导入同模块个人档案表单模型（dto/ProfileForm.java）
import me.eneisyou.jaxp.svc_admin_vanilla.dto.ProfileForm;
// 导入同模块新建项目表单模型（dto/ProjectForm.java）
import me.eneisyou.jaxp.svc_admin_vanilla.dto.ProjectForm;
// 导入同模块带 Spring 7 @Retryable 退避重试代理的只读网关服务（service/AdminGatewayService.java）
import me.eneisyou.jaxp.svc_admin_vanilla.service.AdminGatewayService;
// 导入 HTTP 状态码枚举，用于在原生 fetch() 删除失败时返回 502 Bad Gateway
import org.springframework.http.HttpStatus;
// 导入 ResponseEntity，封装原生 fetch() JSON 响应的状态码与 ApiResponse 响应体
import org.springframework.http.ResponseEntity;
// 导入 Spring MVC @Controller 注解，声明服务端渲染页面控制器
import org.springframework.stereotype.Controller;
// 导入 Spring MVC Model 接口，用于向 Thymeleaf 模板传递列表、表单与错误横幅数据
import org.springframework.ui.Model;
// 导入 BindingResult，紧跟在 @Valid 表单参数之后收集所有校验错误
import org.springframework.validation.BindingResult;
// 导入 @GetMapping 注解，映射 HTTP GET 页面查询请求
import org.springframework.web.bind.annotation.GetMapping;
// 导入 @ModelAttribute 注解，绑定表单对象并保持模板模型键名一致
import org.springframework.web.bind.annotation.ModelAttribute;
// 导入 @PathVariable 注解，从 URL 路径占位符中提取项目主键 ID
import org.springframework.web.bind.annotation.PathVariable;
// 导入 @PostMapping 注解，映射 HTTP POST 表单提交与异步删除请求
import org.springframework.web.bind.annotation.PostMapping;
// 导入 @RequestMapping 注解，声明本控制器统一的 "/admin" 路径前缀
import org.springframework.web.bind.annotation.RequestMapping;
// 导入 @ResponseBody 注解，指示指定方法绕过视图解析器直接输出 JSON 响应体
import org.springframework.web.bind.annotation.ResponseBody;
// 导入 RedirectAttributes，用于在 PRG 302 重定向间传递一次性 Flash 成功/失败提示
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// 导入 List 接口，承接查询出的项目集合
import java.util.List;

/**
 * 【文件定位】简历个人档案与作品集项目管理控制器（{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/ResumeAdminController.java}）
 *
 * - 所属层级：后端 Web 控制层（{@code controller/}）→ 简历与作品集业务域。
 * - 【作用与原理】
 *   提供作品集项目列表页、新建项目表单展示与提交校验、个人档案快捷更新，以及支持“渐进增强”的双路径项目删除接口：
 *   同一条删除地址 <code>POST /admin/projects/{id}/delete</code> 通过请求头 {@code X-Requested-With: fetch} 自动分流，
 *   让启用 JavaScript 的浏览器享受无刷新局部删除，禁用 JavaScript 的浏览器则回退到传统表单提交与 PRG 302 重定向。
 * - 【依赖来源】
 *   - {@link AdminGatewayService}：位于 {@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java}，
 *     叠加 Spring 7 {@code @Retryable} 重试代理，专门负责幂等的项目列表只读查询；
 *   - {@link ResumeModuleApi}：来自 {@code lib_common} 的同进程契约接口（在 {@code app_jpa} 运行时由
 *     {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 实现），
 *     直接负责新建项目、删除项目与更新档案等非幂等写操作（不走回环 HTTP）。
 * - 【调用链路】
 *   - 项目列表：{@code GET /admin/projects} → {@code AdminGatewayService#fetchProjects} → Thymeleaf 渲染
 *     {@code templates/projects/list.html} 与 {@code templates/projects/project-row.html}；
 *   - 新建项目：{@code GET /admin/projects/new} 渲染 {@code templates/projects/form.html} → {@code POST /admin/projects}
 *     校验通过后同进程直调 {@code ResumeModuleApi#createProject} → PRG 302 重定向回列表页；
 *   - 渐进增强删除（有 JS）：点击删除 → {@code static/js/confirm-dialog.js} 唤起原生 {@code <dialog>} 确认 →
 *     {@code static/js/visitor-actions.js} 经 {@code static/js/admin-csrf.js} 读取 {@code <meta name="_csrf">} 并发出带
 *     {@code X-Requested-With: fetch} 与 CSRF 请求头的 {@code fetch()} → 命中 [#deleteProjectFetch(Long)] 返回 200 JSON →
 *     前端淡出移除该行 DOM 并在 {@code #vanilla-alert-region} 插入成功横幅；
 *   - 无 JS 回退删除：标准 {@code <form method="post">} 自动提交隐藏域 {@code _csrf} → 命中 [#deleteProject(Long, RedirectAttributes)] →
 *     PRG 302 刷新列表页并渲染 Flash 横幅；
 *   - 个人档案快捷更新：仪表盘 {@code templates/dashboard/profile-form.html} 提交 {@code POST /admin/profile} →
 *     [#updateProfile(ProfileForm, BindingResult, RedirectAttributes)] 直调 {@code ResumeModuleApi#updateProfile} → PRG 302 回 {@code /admin}。
 * - 【对比学习】
 *   与 {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/ResumeAdminController.java} 相比：
 *   Vendor 版在项目列表页用 HTMX 发 {@code HX-Request: true} 请求并接收空体 200 响应由 HTMX 移除表格行；
 *   Vanilla 版（本模块）零第三方框架，控制器直接返回标准 {@code ApiResponse<Void>} JSON，由 {@code static/js/visitor-actions.js}
 *   调用原生 DOM API 完成表格行渐隐与移除。
 * - 【避坑提醒】
 *   1. [#deleteProjectFetch(Long)] 与 [#deleteProject(Long, RedirectAttributes)] 共享同一路径，
 *      必须依靠 {@code headers = "X-Requested-With=fetch"} 精确区分，否则 Spring MVC 启动时会因重复映射报错；
 *   2. 本类标注普通 {@code @Controller}（仅在 JSON 异步方法上单独加 {@code @ResponseBody}），避免
 *      {@code spring/lib_config/.../GlobalExceptionHandler.java}（限定 {@code @RestController}）接管网页渲染路径。
 */
// 【注解】@Slf4j（来自 Lombok）：
//   - 实际效果：编译期生成 SLF4J Logger 字段 log，供读写异常分支打印告警日志。
//   - 等效写法：手工声明 private static final Logger log = LoggerFactory.getLogger(ResumeAdminController.class)。
//   - 选择原因：保持全仓库后端日志声明风格统一。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：
//   - 实际效果：声明本类为 Thymeleaf 服务端渲染控制器，同时允许单个方法通过 @ResponseBody 返回 JSON。
//   - 等效写法：不可改为 @RestController，否则列表页、表单页和 redirect: 指令都会失效。
//   - 选择原因：满足“页面 SSR + 个别接口 JSON 渐进增强”的混合响应需求。
@Controller
// 【注解】@RequestMapping("/admin")（来自 Spring MVC）：
//   - 实际效果：为本类 6 个接口统一挂载 "/admin" 路径前缀，全部落入 AdminSecurityConfig 的 ROLE_ADMIN 保护区。
//   - 等效写法：在每个方法的 @GetMapping/@PostMapping 上重复写 "/admin/..."。
//   - 选择原因：统一收口路径前缀，防止漏写前缀导致权限边界偏移。
@RequestMapping("/admin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   - 实际效果：编译期生成双参构造器，由 Spring 自动注入 AdminGatewayService（带重试代理）与 ResumeModuleApi（直调写契约）。
//   - 等效写法：手工编写两参构造方法。
//   - 选择原因：保证依赖字段 final 不可变并消除样板构造代码。
@RequiredArgsConstructor
public class ResumeAdminController {

    // 同进程带 @Retryable 代理的只读网关（仅用于拉取项目列表）
    private final AdminGatewayService gatewayService;
    // 同进程简历域直调契约接口（生产注入 spring/svc_resume_jpa/.../ResumeJpaService，用于新增、删除项目与更新档案）
    private final ResumeModuleApi resumeModuleApi;

    // =========================================================================
    // 【分区】一、作品集项目列表查询与新建表单提交（PRG 防重复提交模式）
    // =========================================================================

    /**
     * 【作用与原理】通过带退避重试的只读网关拉取全部作品集项目，渲染 {@code templates/projects/list.html}
     * （每条记录委托给 {@code templates/projects/project-row.html}）；若重试耗尽仍失败，则优雅降级为空列表并展示错误提示横幅。
     *
     * @param model 由 Spring MVC 自动注入的视图模型容器 {@link Model}，用于写入 {@code activeNav}、{@code projects}、{@code serviceOnline} 与降级时的 {@code errorMessage}。
     * @return Thymeleaf 逻辑视图名 {@code "projects/list"}。
     */
    // 【注解】@GetMapping("/projects")（来自 Spring MVC）：
    //   - 实际效果：映射 HTTP GET /admin/projects 请求，展示作品集管理表格。
    //   - 等效写法：@RequestMapping(value = "/projects", method = RequestMethod.GET)。
    //   - 选择原因：简洁直观地限定仅处理 GET 列表查询。
    @GetMapping("/projects")
    public String listProjects(
            // 形参 model：Spring MVC 注入的页面模型容器，向 templates/projects/list.html 传递列表和状态标志
            Model model) {
        // 告知 templates/common/navbar.html 高亮「作品集管理」导航链接
        model.addAttribute("activeNav", "projects");
        try {
            // 通过带 @Retryable 代理的只读网关查询全部作品集项目
            List<ProjectDto> fetched = gatewayService.fetchProjects();
            // 防御性空值兜底：保证模板中的 #lists.isEmpty(projects) 始终拿到非空列表
            List<ProjectDto> projects = fetched != null ? fetched : List.of();
            model.addAttribute("projects", projects);
            model.addAttribute("serviceOnline", true);
        } catch (Exception ex) {
            // 查询异常时记录告警并降级渲染空列表与错误横幅，不抛出 500 白屏
            log.warn("[ResumeAdminVanilla] 加载项目列表失败: {}", ex.getMessage());
            model.addAttribute("projects", List.of());
            model.addAttribute("serviceOnline", false);
            model.addAttribute("errorMessage", "简历模块暂不可用，无法加载项目列表。");
        }
        // 返回作品集列表逻辑视图名
        return "projects/list";
    }

    /**
     * 【作用与原理】准备空白的 {@link ProjectForm} 放入视图模型，渲染新建作品集表单页面 {@code templates/projects/form.html}。
     *
     * @param model 由 Spring MVC 自动注入的视图模型容器 {@link Model}，用于写入 {@code activeNav} 和空白 {@code projectForm}。
     * @return Thymeleaf 逻辑视图名 {@code "projects/form"}。
     */
    // 【注解】@GetMapping("/projects/new")（来自 Spring MVC）：
    //   - 实际效果：映射 HTTP GET /admin/projects/new 请求，渲染空白新建项目表单页。
    //   - 等效写法：@RequestMapping(value = "/projects/new", method = RequestMethod.GET)。
    //   - 选择原因：语义清晰，与下方 POST /admin/projects 组成标准表单展示与提交对。
    @GetMapping("/projects/new")
    public String newProjectForm(
            // 形参 model：Spring MVC 注入的页面模型容器，向 templates/projects/form.html 传递表单绑定对象
            Model model) {
        // 保持顶部导航「作品集管理」处于高亮状态
        model.addAttribute("activeNav", "projects");
        // 若尚未通过 Flash 属性带入已有表单，则放入带默认排序权重（10）的空白 ProjectForm
        if (!model.containsAttribute("projectForm")) {
            model.addAttribute("projectForm", new ProjectForm());
        }
        // 返回新建项目表单视图名
        return "projects/form";
    }

    /**
     * 【作用与原理】接收 {@code templates/projects/form.html} 提交的新建项目表单并触发 Jakarta Bean Validation 校验：
     * 校验失败时直接返回 {@code "projects/form"} 原地保留已填内容并输出字段级红字错误；
     * 校验通过且同进程调用 {@code ResumeModuleApi#createProject} 成功后，写入一次性 Flash 成功提示并按
     * PRG（Post-Redirect-Get）模式 302 重定向到 {@code /admin/projects}，避免管理员刷新页面时重复创建同一项目。
     *
     * @param form               由 Spring MVC 从 POST 表单字段绑定而来的 {@link ProjectForm} 对象（定义在 {@code dto/ProjectForm.java}），
     *                           已由 {@code @Valid} 触发字段校验。
     * @param bindingResult      由 Spring MVC 紧跟 {@code @Valid} 参数注入的 {@link BindingResult}，承载字段校验失败明细（{@code #fields.hasErrors} 的数据源）。
     * @param model              由 Spring MVC 注入的视图模型容器 {@link Model}，用于校验或入库失败原地渲染表单时回传 {@code activeNav} 和 {@code errorMessage}。
     * @param redirectAttributes 由 Spring MVC 注入的重定向属性容器 {@link RedirectAttributes}，用于在 302 跳转期间暂存一次性 {@code successMessage} Flash 提示。
     * @return 失败时返回 {@code "projects/form"} 原地回显；成功时返回 {@code "redirect:/admin/projects"} 触发 PRG 重定向。
     */
    // 【注解】@PostMapping("/projects")（来自 Spring MVC）：
    //   - 实际效果：映射 HTTP POST /admin/projects 表单提交请求（受 AdminSecurityConfig 默认 CSRF 令牌校验保护）。
    //   - 等效写法：@RequestMapping(value = "/projects", method = RequestMethod.POST)。
    //   - 选择原因：符合标准 HTML 表单提交约定。
    @PostMapping("/projects")
    public String createProject(
            // 【注解】@Valid（来自 Jakarta Validation）：
            //   - 实际效果：在进入方法体前触发 ProjectForm 上的 @NotBlank / @Pattern / @Size 校验，并把违规项写入紧随其后的 BindingResult。
            //   - 等效写法：Spring 专有注解 @Validated（额外支持校验分组，本表单无需分组）。
            //   - 选择原因：使用 Jakarta 标准注解即可满足基础表单校验。
            // 【注解】@ModelAttribute("projectForm")（来自 Spring MVC）：
            //   - 实际效果：把 POST 表单参数绑定到 ProjectForm，并确保其以键名 "projectForm" 留在 Model 中，与 form.html 的 th:object="${projectForm}" 严格对齐。
            //   - 等效写法：省略注解时 Spring 默认按类名小驼峰命名为 "projectForm"，显式写出能防止重构类名导致模板失配。
            //   - 选择原因：显式锚定模板属性名，可读性与重构安全性更高。
            // 形参 form：来自 templates/projects/form.html POST 提交的 ProjectForm 表单对象
            @Valid @ModelAttribute("projectForm") ProjectForm form,
            // 形参 bindingResult：Spring MVC 紧跟 @Valid 参数注入的校验结果对象（《框架强制》必须紧挨在 @Valid 参数后，否则校验失败会直接抛 BindException）
            BindingResult bindingResult,
            // 形参 model：Spring MVC 注入的当前请求视图模型，失败原地返回表单页时使用
            Model model,
            // 形参 redirectAttributes：Spring MVC 注入的重定向 Flash 属性容器，成功 302 跳回列表页时写入横幅文案
            RedirectAttributes redirectAttributes
    ) {
        // 保持顶部导航「作品集管理」高亮
        model.addAttribute("activeNav", "projects");
        // 存在字段级校验错误时直接返回表单视图，Thymeleaf 会依据 BindingResult 渲染红色错误文案并保留用户输入
        if (bindingResult.hasErrors()) {
            return "projects/form";
        }
        try {
            // 把可变表单转为不可变 CreateProjectCommand，同进程直调 spring/svc_resume_jpa/.../ResumeJpaService#createProject 入库并刷新缓存
            resumeModuleApi.createProject(form.toCommand());
            // 将一次性成功提示写入 Flash 属性，供跳转后的 common/alerts.html 展示绿色横幅
            redirectAttributes.addFlashAttribute("successMessage", "项目「" + form.getTitle() + "」已创建并同步至简历模块。");
            // 按 PRG 模式 302 重定向回项目列表页，防止按 F5 重复提交创建
            return "redirect:/admin/projects";
        } catch (Exception ex) {
            // 入库或 slug 冲突等业务异常时留在原表单页展示错误横幅，保留用户刚填的内容以便修改重试
            log.warn("[ResumeAdminVanilla] 创建项目失败: {}", ex.getMessage());
            model.addAttribute("errorMessage", "创建项目失败：" + ex.getMessage());
            return "projects/form";
        }
    }

    // =========================================================================
    // 【分区】二、作品集项目删除（原生 fetch() JSON 与无 JS 表单 PRG 双路径）
    // =========================================================================

    /**
     * 【作用与原理】原生 {@code fetch()} 异步删除分支：当浏览器启用 JavaScript 时，
     * {@code spring/svc_admin_vanilla/src/main/resources/static/js/visitor-actions.js} 在管理员通过原生 {@code <dialog>} 二次确认后，
     * 携带 {@code X-Requested-With: fetch} 与 CSRF 请求头命中本方法；删除成功后返回 HTTP 200 标准 {@code ApiResponse<Void>} JSON，
     * 失败时返回 HTTP 502 JSON 供前端在 {@code #vanilla-alert-region} 展示错误横幅。
     *
     * @param id 从路径 <code>/admin/projects/{id}/delete</code> 提取的待删除作品集项目主键编号（源自 {@code resume.t_project.id}）。
     * @return 删除成功返回 HTTP 200 + {@code ApiResponse.ok(null)}；异常返回 HTTP 502 + 错误详情 {@code ApiResponse}。
     */
    // 【注解】@PostMapping(value = "/projects/{id}/delete", headers = "X-Requested-With=fetch")（来自 Spring MVC）：
    //   - 实际效果：仅匹配同时满足路径与请求头 X-Requested-With=fetch 的原生 JS 异步删除请求，与下方无 JS 回退方法共享同一 URL。
    //   - 等效写法：@RequestMapping(value = "/projects/{id}/delete", method = RequestMethod.POST, headers = "X-Requested-With=fetch")。
    //   - 选择原因：相比拆成两条不同 URL，按请求头分流能让 templates/projects/project-row.html 只写一份标准 <form th:action="..."> 实现渐进增强。
    @PostMapping(value = "/projects/{id}/delete", headers = "X-Requested-With=fetch")
    // 【注解】@ResponseBody（来自 Spring MVC）：
    //   - 实际效果：告诉 Spring MVC 绕过 Thymeleaf 视图解析器，直接把 ResponseEntity 中的 ApiResponse 序列化为 application/json 响应体。
    //   - 等效写法：把本方法单独拆到一个 @RestController 类中。
    //   - 选择原因：让同一业务操作的 fetch 分支与无 JS 表单回退分支紧邻在同一个控制器里，方便对照阅读。
    @ResponseBody
    public ResponseEntity<ApiResponse<Void>> deleteProjectFetch(
            // 【注解】@PathVariable（来自 Spring MVC）：
            //   - 实际效果：从请求路径模板 /admin/projects/{id}/delete 提取并自动转为 Long 型主键。
            //   - 等效写法：@PathVariable("id") Long id（在启用了 -parameters 编译选项的 put-tool 下可省略显式名称）。
            //   - 选择原因：利用 Java 25 -parameters 保持参数签名简洁。
            // 形参 id：来自 URL 路径占位符 {id} 的作品集项目主键编号
            @PathVariable Long id
    ) {
        try {
            // 同进程直调 ResumeModuleApi#deleteProject 删除 resume.t_project 记录并清理缓存
            resumeModuleApi.deleteProject(id);
            // 返回 HTTP 200 与统一成功信封，前端脚本收到后渐隐移除对应 <tr id="project-row-{id}">
            return ResponseEntity.ok(ApiResponse.ok(null));
        } catch (Exception ex) {
            // 删除异常时记告警日志并返回 HTTP 502 与错误消息，供前端脚本恢复按钮状态并弹出红色提示条
            log.warn("[ResumeAdminVanilla] fetch 删除项目失败 id={}: {}", id, ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(ApiResponse.error(502, "删除项目失败：" + ex.getMessage(), null));
        }
    }

    /**
     * 【作用与原理】无 JS 环境下的传统 HTML 表单删除回退分支：请求未携带 {@code X-Requested-With: fetch} 时命中本方法，
     * 调用同进程 {@code ResumeModuleApi#deleteProject} 删除项目后写入一次性 Flash 提示并 302 重定向回 {@code /admin/projects}，
     * 保证浏览器禁用脚本时核心删除能力依然完整可用。
     *
     * @param id                 从表单提交路径 <code>/admin/projects/{id}/delete</code> 提取的项目主键编号（源自 {@code resume.t_project.id}）。
     * @param redirectAttributes 由 Spring MVC 注入的 {@link RedirectAttributes}，用于向重定向后的列表页传递 {@code successMessage} 或 {@code errorMessage}。
     * @return PRG 重定向逻辑视图名 {@code "redirect:/admin/projects"}。
     */
    // 【注解】@PostMapping("/projects/{id}/delete")（来自 Spring MVC）：
    //   - 实际效果：匹配不带 X-Requested-With=fetch 的普通 HTML 表单 POST 提交（由 Thymeleaf 自动注入隐藏 _csrf 字段）。
    //   - 等效写法：@RequestMapping(value = "/projects/{id}/delete", method = RequestMethod.POST)。
    //   - 选择原因：作为上方 deleteProjectFetch 的无 JS 降级兜底入口，完整落地渐进增强。
    @PostMapping("/projects/{id}/delete")
    public String deleteProject(
            // 【注解】@PathVariable（来自 Spring MVC）：提取 URL 路径中的待删除项目主键编号。
            // 形参 id：来自表单 action URL /admin/projects/{id}/delete 的作品集项目主键编号
            @PathVariable Long id,
            // 形参 redirectAttributes：Spring MVC 注入的 Flash 属性容器，用于 302 跳转后在 common/alerts.html 展示结果横幅
            RedirectAttributes redirectAttributes
    ) {
        try {
            // 同进程直调 ResumeModuleApi#deleteProject 删除指定项目并刷新缓存
            resumeModuleApi.deleteProject(id);
            redirectAttributes.addFlashAttribute("successMessage", "项目 #" + id + " 已删除。");
        } catch (Exception ex) {
            // 发生异常时记录告警并把失败原因通过 Flash 横幅提示给管理员
            log.warn("[ResumeAdminVanilla] 删除项目失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "删除项目失败：" + ex.getMessage());
        }
        // 统一按 PRG 模式 302 跳回作品集列表页重新拉取最新数据
        return "redirect:/admin/projects";
    }

    // =========================================================================
    // 【分区】三、仪表盘个人档案快捷更新
    // =========================================================================

    /**
     * 【作用与原理】接收总览页 {@code templates/dashboard/profile-form.html} 提交的个人档案修改表单，
     * 经 Jakarta Bean Validation 校验通过后同进程直调 {@code ResumeModuleApi#updateProfile} 更新 {@code resume.t_profile}
     * 并触发缓存刷新，最终统一按 PRG 模式 302 重定向回 {@code /admin} 总览页展示 Flash 横幅。
     *
     * @param form               由 Spring MVC 从 {@code POST /admin/profile} 绑定并触发 {@code @Valid} 校验的 {@link ProfileForm} 对象（定义在 {@code dto/ProfileForm.java}）。
     * @param bindingResult      由 Spring MVC 紧跟 {@code @Valid} 参数注入的 {@link BindingResult}，记录字段校验失败详情。
     * @param redirectAttributes 由 Spring MVC 注入的 {@link RedirectAttributes}，用于 302 跳转回 {@code /admin} 时携带 {@code successMessage} 或 {@code errorMessage}。
     * @return PRG 重定向逻辑视图名 {@code "redirect:/admin"}。
     */
    // 【注解】@PostMapping("/profile")（来自 Spring MVC）：
    //   - 实际效果：映射 HTTP POST /admin/profile 个人档案快捷保存请求（自动受 Spring Security CSRF 保护）。
    //   - 等效写法：@RequestMapping(value = "/profile", method = RequestMethod.POST)。
    //   - 选择原因：HTML 原生表单仅支持 GET/POST，因此管理台表单更新端点统一采用 POST + PRG 模式。
    @PostMapping("/profile")
    public String updateProfile(
            // 【注解】@Valid（来自 Jakarta Validation）：
            //   - 实际效果：校验 ProfileForm 中姓名/定位/简介的 @NotBlank、各列宽 @Size 以及邮箱 @Email 规则。
            //   - 等效写法：Spring @Validated。
            //   - 选择原因：使用标准 Jakarta Validation 注解即可完成全字段检查。
            // 【注解】@ModelAttribute("profileForm")（来自 Spring MVC）：
            //   - 实际效果：将浏览器提交的个人档案表单参数绑定到 ProfileForm 实例。
            //   - 等效写法：省略参数注解由框架按类型默认绑定。
            //   - 选择原因：显式保持与 templates/dashboard/profile-form.html 中 th:object="${profileForm}" 名称一致。
            // 形参 form：来自 templates/dashboard/profile-form.html POST 提交的个人档案表单对象
            @Valid @ModelAttribute("profileForm") ProfileForm form,
            // 形参 bindingResult：Spring MVC 紧跟 @Valid 参数注入的字段校验结果集合
            BindingResult bindingResult,
            // 形参 redirectAttributes：Spring MVC 注入的 Flash 属性容器，用于 302 回总览页后展示反馈横幅
            RedirectAttributes redirectAttributes
    ) {
        // 校验不通过时写入错误 Flash 提示并跳回总览页
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "个人档案校验未通过，请检查必填字段与邮箱格式。");
            return "redirect:/admin";
        }
        try {
            // 将表单对象转为不可变 UpdateProfileCommand，同进程直调 spring/svc_resume_jpa/.../ResumeJpaService#updateProfile 落库并刷新缓存
            resumeModuleApi.updateProfile(form.toCommand());
            redirectAttributes.addFlashAttribute("successMessage", "个人档案已更新，并已触发缓存刷新。");
        } catch (Exception ex) {
            // 落库或缓存异常时记录日志并通过 Flash 错误横幅反馈给管理员
            log.warn("[ResumeAdminVanilla] 更新个人档案失败: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "更新个人档案失败：" + ex.getMessage());
        }
        // 统一 302 重定向回总览页重新拉取最新档案并防止 F5 重复提交
        return "redirect:/admin";
    }
}
