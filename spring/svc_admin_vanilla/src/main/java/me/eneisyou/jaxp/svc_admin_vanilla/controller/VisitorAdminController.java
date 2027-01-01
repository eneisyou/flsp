// 声明当前类所属的 Java 包路径，归属纯原生 SSR 管理后台模块的 Web 控制层
package me.eneisyou.jaxp.svc_admin_vanilla.controller;

// 导入 Lombok @RequiredArgsConstructor，编译期为两个 final 依赖字段生成构造器用于 Spring 自动注入
import lombok.RequiredArgsConstructor;
// 导入 Lombok @Slf4j，编译期生成日志对象 log 用于记录查询或写操作失败告警
import lombok.extern.slf4j.Slf4j;
// 导入访客模块跨模块直调契约接口（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
// 导入访客留言 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入统一 JSON 响应信封（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/ApiResponse.java）
import me.eneisyou.jaxp.lib_common.model.ApiResponse;
// 导入同模块带 Spring 7 @Retryable 代理的只读查询网关服务（service/AdminGatewayService.java）
import me.eneisyou.jaxp.svc_admin_vanilla.service.AdminGatewayService;
// 导入 HTTP 状态码枚举，用于异步审核或删除失败时返回 502 Bad Gateway
import org.springframework.http.HttpStatus;
// 导入 ResponseEntity，封装原生 fetch() JSON 响应的 HTTP 状态码与 ApiResponse 响应体
import org.springframework.http.ResponseEntity;
// 导入 Spring MVC @Controller 注解，声明服务端渲染页面控制器
import org.springframework.stereotype.Controller;
// 导入 Spring MVC Model 接口，用于向 Thymeleaf 模板传递留言列表与降级提示
import org.springframework.ui.Model;
// 导入 @GetMapping 注解，映射 HTTP GET 页面查询请求
import org.springframework.web.bind.annotation.GetMapping;
// 导入 @PathVariable 注解，从 URL 路径提取留言主键 ID
import org.springframework.web.bind.annotation.PathVariable;
// 导入 @PostMapping 注解，映射 HTTP POST 审核与删除请求
import org.springframework.web.bind.annotation.PostMapping;
// 导入 @RequestMapping 注解，声明本控制器统一的 "/admin/visitors" 路径前缀
import org.springframework.web.bind.annotation.RequestMapping;
// 导入 @ResponseBody 注解，指示原生 fetch() 异步分支直接输出 JSON 而不走 Thymeleaf 渲染
import org.springframework.web.bind.annotation.ResponseBody;
// 导入 RedirectAttributes，用于在无 JS 表单 PRG 302 跳转期间暂存一次性 Flash 提示
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// 导入 List 接口，接收全量访客留言列表
import java.util.List;

/**
 * 【文件定位】访客留言与面试邀约审核控制器（{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/VisitorAdminController.java}）
 *
 * - 所属层级：后端 Web 控制层（{@code controller/}）→ 访客审核业务域。
 * - 【作用与原理】
 *   通过同进程只读网关 {@link AdminGatewayService} 与直调契约 {@link VisitorModuleApi} 展示访客模块（{@code svc_visitor_jpa}）的
 *   全量访客留言与面试邀约记录，并为“审核通过”和“删除留言”两项操作同时提供原生 {@code fetch()} JSON 渐进增强分支与
 *   无 JS 传统表单 PRG 重定向回退分支。
 * - 【依赖来源】
 *   - {@link AdminGatewayService}：位于 {@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java}，
 *     叠加 Spring 7 {@code @Retryable} 重试代理，专门负责全量留言只读查询；
 *   - {@link VisitorModuleApi}：来自 {@code lib_common} 的同进程契约接口（在 {@code app_jpa} 运行时由
 *     {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java} 实现），
 *     直接执行审核通过与删除留言写操作，不经过回环 HTTP 请求。
 * - 【调用链路】
 *   - 列表页：{@code GET /admin/visitors} → {@code AdminGatewayService#fetchAllMessages} → Thymeleaf 渲染
 *     {@code templates/visitors/list.html} 与 {@code templates/visitors/visitor-row.html}；
 *   - 原生 {@code fetch()} 审核/删除：{@code static/js/visitor-actions.js} 拦截带 {@code data-async-action} 的表单提交 →
 *     删除操作先经 {@code static/js/confirm-dialog.js} 唤起原生 {@code <dialog>} 确认 → 经 {@code static/js/admin-csrf.js}
 *     附加 CSRF 请求头和 {@code X-Requested-With: fetch} → 命中下方带 {@code @ResponseBody} 的方法返回 200 JSON →
 *     前端原生 DOM API 原地切换徽章为「已公开」或淡出移除整行；
 *   - 无 JS 回退路径：浏览器禁用脚本时，同一份标准 HTML {@code <form method="post">} 自动提交隐藏域 {@code _csrf} →
 *     命中下方无请求头条件的普通方法 → PRG 302 重定向回 {@code /admin/visitors} 并展示 Flash 横幅。
 * - 【对比学习】
 *   对比 {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/VisitorAdminController.java}：
 *   Vendor 版采用 HTMX，点击审核后服务端重新渲染一段 {@code visitors/visitor-row :: row} HTML 片段直接覆盖整行 {@code <tr>}；
 *   Vanilla 版（本模块）零第三方框架，控制器返回轻量级 {@code ApiResponse<VisitorMessageDto>} JSON，
 *   由 {@code static/js/visitor-actions.js} 用浏览器原生 DOM API 精确修改状态单元格并移除审核表单，传输载荷更小且执行链路完全透明。
 * - 【避坑提醒】
 *   本类必须保持为普通 {@code @Controller}（仅在异步 JSON 分支上加 {@code @ResponseBody}），避免 {@code spring/lib_config/.../GlobalExceptionHandler.java}
 *   （限定 {@code @RestController}）接管网页渲染路径；同时前端发出异步请求时必须同时带上 {@code X-Requested-With: fetch} 与 CSRF 令牌——
 *   缺 CSRF 会被 Spring Security 返回 403，缺 {@code X-Requested-With} 则会命中普通表单分支收到 302 重定向。
 */
/*
【调用链路】Vanilla 管理台双通道请求分流（原生 fetch JSON 更新 ∥ 禁 JS 传统 PRG 回退）
@startuml
skinparam shadowing false
actor Admin
participant "Browser\n(visitor-actions.js + <dialog>)" as Browser
participant "Spring Security 7\n(Session + ROLE_ADMIN + CSRF)" as Sec
participant "VisitorAdminController\n(@Controller)" as Ctrl
participant "VisitorModuleApi\n(svc_visitor_jpa 进程内直调)" as Down
Admin -> Browser : 点击「审核通过」或经 <dialog> 确认删除
Browser -> Sec : POST /admin/visitors/{id}/approve
Sec -> Ctrl : 校验 Session 与 CSRF 通过
alt 请求头含 X-Requested-With: fetch（JS 启用 · 零依赖异步）
  Ctrl -> Down : visitorModuleApi.approveMessage(id)
  Down --> Ctrl : 最新 VisitorMessageDto
  Ctrl --> Browser : 200 OK ApiResponse JSON (@ResponseBody)
  Browser -> Browser : 原生 DOM textContent 更新状态徽章（防 XSS）
else 普通表单提交（禁 JS · 渐进增强 PRG 回退）
  Ctrl -> Down : visitorModuleApi.approveMessage(id)
  Ctrl --> Browser : 302 Redirect /admin/visitors (Flash 提示)
end
@enduml
*/
// 【注解】@Slf4j（来自 Lombok）：
//   - 实际效果：编译期自动生成 SLF4J 日志字段 log，用于输出访客模块查询或审核删除失败时的告警信息。
//   - 等效写法：手工编写 LoggerFactory.getLogger(VisitorAdminController.class)。
//   - 选择原因：保持全仓库后端日志风格一致，减少样板代码。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：
//   - 实际效果：声明本类为服务端渲染页面控制器，支持返回 Thymeleaf 模板并在标记 @ResponseBody 的方法上输出 JSON。
//   - 等效写法：不可改为 @RestController，否则列表页渲染和 302 重定向都会被当成纯文本输出。
//   - 选择原因：同时支持 SSR 列表页、无 JS 表单 PRG 回退与原生 fetch() JSON 渐进增强。
@Controller
// 【注解】@RequestMapping("/admin/visitors")（来自 Spring MVC）：
//   - 实际效果：把访客审核列表、审核通过与删除的全部路由统一挂载在 "/admin/visitors" 下，受 AdminSecurityConfig 保护。
//   - 等效写法：在每个方法的 @GetMapping / @PostMapping 上分别拼完整路径。
//   - 选择原因：集中收口模块路由前缀，避免路径拼写偏差。
@RequestMapping("/admin/visitors")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   - 实际效果：编译期自动生成双参构造方法，由 Spring 自动注入 AdminGatewayService（带重试代理）和 VisitorModuleApi（直调写契约）。
//   - 等效写法：手工编写两参构造器。
//   - 选择原因：依赖字段保持 private final 不可变，代码更精炼。
@RequiredArgsConstructor
public class VisitorAdminController {

    // 同进程带 @Retryable 代理的只读网关（仅用于拉取全量访客留言列表）
    private final AdminGatewayService gatewayService;
    // 同进程访客域直调契约接口（生产注入 spring/svc_visitor_jpa/.../VisitorService，用于审核与删除留言）
    private final VisitorModuleApi visitorModuleApi;

    // =========================================================================
    // 【分区】一、访客留言全量列表渲染
    // =========================================================================

    /**
     * 【作用与原理】调用带自动重试的只读网关拉取全量访客留言（含待审核与已公开记录），
     * 渲染 {@code templates/visitors/list.html}（每一条记录委托给 {@code templates/visitors/visitor-row.html}）；
     * 若访客模块暂不可用，降级展示空列表与错误横幅。
     *
     * @param model 由 Spring MVC 自动注入的视图模型容器 {@link Model}，用于写入 {@code activeNav}、{@code messages}、{@code serviceOnline} 与降级时的 {@code errorMessage}。
     * @return Thymeleaf 逻辑视图名 {@code "visitors/list"}。
     */
    // 【注解】@GetMapping（来自 Spring MVC）：
    //   - 实际效果：继承类级前缀 "/admin/visitors"，映射 HTTP GET /admin/visitors 请求。
    //   - 等效写法：@RequestMapping(method = RequestMethod.GET)。
    //   - 选择原因：清晰限定列表展示只响应 GET 请求。
    @GetMapping
    public String listVisitors(
            // 形参 model：Spring MVC 注入的页面模型容器，向 templates/visitors/list.html 传递留言列表和健康标志
            Model model) {
        // 告知 templates/common/navbar.html 高亮「访客留言审核」导航项
        model.addAttribute("activeNav", "visitors");
        try {
            // 经带 @Retryable 代理的只读网关拉取全部访客留言与面试邀约
            List<VisitorMessageDto> fetched = gatewayService.fetchAllMessages();
            // 空值保护，防止模板判空或遍历报错
            List<VisitorMessageDto> messages = fetched != null ? fetched : List.of();
            model.addAttribute("messages", messages);
            model.addAttribute("serviceOnline", true);
        } catch (Exception ex) {
            // 访客模块重试耗尽仍失败时记告警并优雅降级为空列表与错误横幅
            log.warn("[VisitorAdminVanilla] 加载访客留言失败: {}", ex.getMessage());
            model.addAttribute("messages", List.of());
            model.addAttribute("serviceOnline", false);
            model.addAttribute("errorMessage", "访客模块暂不可用，无法加载访客留言。");
        }
        // 返回访客审核列表视图名
        return "visitors/list";
    }

    // =========================================================================
    // 【分区】二、访客留言审核通过（原生 fetch() JSON 与无 JS 表单 PRG 双路径）
    // =========================================================================

    /**
     * 【作用与原理】原生 {@code fetch()} 异步审核分支：同进程直调 {@code VisitorModuleApi#approveMessage(id)}
     * （在 {@code app_jpa} 中执行 {@code spring/svc_visitor_jpa/.../VisitorService#approveMessage} 更新 {@code visitor.t_visitor_message.approved = true}），
     * 并返回最新 {@link VisitorMessageDto} 的 JSON 响应，供 {@code static/js/visitor-actions.js} 原地切换状态徽章为「已公开」并移除审核按钮。
     *
     * @param id 从路径 <code>/admin/visitors/{id}/approve</code> 提取的待审核留言主键编号（源自 {@code visitor.t_visitor_message.id}）。
     * @return 成功返回 HTTP 200 + {@code ApiResponse.ok(updated)}；失败返回 HTTP 502 + 错误详情 {@code ApiResponse}。
     */
    // 【注解】@PostMapping(value = "/{id}/approve", headers = "X-Requested-With=fetch")（来自 Spring MVC）：
    //   - 实际效果：精准匹配携带 X-Requested-With: fetch 请求头的原生 JS 异步审核请求，不与下方无 JS 回退路径冲突。
    //   - 等效写法：@RequestMapping(value = "/{id}/approve", method = RequestMethod.POST, headers = "X-Requested-With=fetch")。
    //   - 选择原因：让同一份 <form th:action="..."> 在有 JS 与无 JS 环境下无缝复用同一 URL。
    @PostMapping(value = "/{id}/approve", headers = "X-Requested-With=fetch")
    // 【注解】@ResponseBody（来自 Spring MVC）：
    //   - 实际效果：跳过 Thymeleaf 模板解析，直接将 ResponseEntity<ApiResponse<VisitorMessageDto>> 序列化为 JSON 返回给 fetch() 脚本。
    //   - 等效写法：独立拆分一个 @RestController。
    //   - 选择原因：把同一审核动作的 JSON 分支与表单回退分支放在相邻位置，便于理解渐进增强全貌。
    @ResponseBody
    public ResponseEntity<ApiResponse<VisitorMessageDto>> approveMessageFetch(
            // 【注解】@PathVariable（来自 Spring MVC）：从路径 /admin/visitors/{id}/approve 提取待审核留言主键编号。
            // 形参 id：来自 URL 路径占位符 {id} 的访客留言主键编号
            @PathVariable Long id
    ) {
        try {
            // 同进程直调 VisitorModuleApi#approveMessage 将该留言标记为公开展示
            VisitorMessageDto approved = visitorModuleApi.approveMessage(id);
            // 兜底构造最新状态快照（防止单测替身返回 null 时前端 JSON 解包出错）
            VisitorMessageDto updated = approved != null
                    ? approved
                    : new VisitorMessageDto(id, "访客 #" + id, null, null, null, "GUESTBOOK", "", true, null);
            // 返回 HTTP 200 与最新留言 DTO，供 visitor-actions.js 原地更新 DOM 徽章
            return ResponseEntity.ok(ApiResponse.ok(updated));
        } catch (Exception ex) {
            // 审核异常时记录告警并返回 HTTP 502 JSON，供前端脚本恢复按钮状态并显示红色错误横幅
            log.warn("[VisitorAdminVanilla] fetch 审核留言失败 id={}: {}", id, ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(ApiResponse.error(502, "审核操作失败：" + ex.getMessage(), null));
        }
    }

    /**
     * 【作用与原理】无 JS 环境下的传统表单审核回退分支：未携带 {@code X-Requested-With: fetch} 时命中本方法，
     * 同进程直调 {@code VisitorModuleApi#approveMessage} 完成审核后写入一次性 Flash 提示，并按 PRG 模式 302 重定向回列表页。
     *
     * @param id                 从表单提交路径 <code>/admin/visitors/{id}/approve</code> 提取的留言主键编号（源自 {@code visitor.t_visitor_message.id}）。
     * @param redirectAttributes 由 Spring MVC 注入的 {@link RedirectAttributes}，用于 302 跳转后展示 {@code successMessage} 或 {@code errorMessage}。
     * @return PRG 重定向逻辑视图名 {@code "redirect:/admin/visitors"}。
     */
    // 【注解】@PostMapping("/{id}/approve")（来自 Spring MVC）：
    //   - 实际效果：接收不带 X-Requested-With=fetch 的标准 HTML 表单 POST 审核提交。
    //   - 等效写法：@RequestMapping(value = "/{id}/approve", method = RequestMethod.POST)。
    //   - 选择原因：作为上方 approveMessageFetch 的无脚本回退入口。
    @PostMapping("/{id}/approve")
    public String approveMessage(
            // 【注解】@PathVariable（来自 Spring MVC）：提取表单提交路径中的留言主键编号。
            // 形参 id：来自普通表单提交路径 /admin/visitors/{id}/approve 的留言主键编号
            @PathVariable Long id,
            // 形参 redirectAttributes：Spring MVC 注入的 Flash 属性容器，用于重定向后在 common/alerts.html 展示结果横幅
            RedirectAttributes redirectAttributes
    ) {
        try {
            // 同进程直调 VisitorModuleApi#approveMessage 审核通过该留言
            visitorModuleApi.approveMessage(id);
            redirectAttributes.addFlashAttribute("successMessage", "留言 #" + id + " 已审核通过并公开展示。");
        } catch (Exception ex) {
            // 审核失败时记录日志并把错误原因通过 Flash 提示返回页面
            log.warn("[VisitorAdminVanilla] 审核留言失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "审核操作失败：" + ex.getMessage());
        }
        // 按 PRG 模式 302 跳回访客审核列表页刷新最新状态
        return "redirect:/admin/visitors";
    }

    // =========================================================================
    // 【分区】三、访客留言删除（原生 fetch() JSON 与无 JS 表单 PRG 双路径）
    // =========================================================================

    /**
     * 【作用与原理】原生 {@code fetch()} 异步删除分支：管理员在 {@code confirm-dialog.js} 唤起的原生 {@code <dialog>} 中点击确认后，
     * 由 {@code visitor-actions.js} 携带 {@code X-Requested-With: fetch} 与 CSRF 请求头命中本方法；同进程直调
     * {@code VisitorModuleApi#deleteMessage} 成功后返回 HTTP 200 JSON，由前端脚本淡出并移除整行 DOM。
     *
     * @param id 从路径 <code>/admin/visitors/{id}/delete</code> 提取的待删除留言主键编号（源自 {@code visitor.t_visitor_message.id}）。
     * @return 成功返回 HTTP 200 + {@code ApiResponse.ok(null)}；失败返回 HTTP 502 + 错误详情 {@code ApiResponse}。
     */
    // 【注解】@PostMapping(value = "/{id}/delete", headers = "X-Requested-With=fetch")（来自 Spring MVC）：
    //   - 实际效果：按请求头精准分流原生 fetch() 异步删除请求，避免与下方普通表单路由产生冲突。
    //   - 等效写法：@RequestMapping(value = "/{id}/delete", method = RequestMethod.POST, headers = "X-Requested-With=fetch")。
    //   - 选择原因：与上方 approveMessageFetch 及 ResumeAdminController#deleteProjectFetch 保持统一的渐进增强分流契约。
    @PostMapping(value = "/{id}/delete", headers = "X-Requested-With=fetch")
    // 【注解】@ResponseBody（来自 Spring MVC）：
    //   - 实际效果：跳过视图解析器，直接输出 JSON 格式的 ApiResponse<Void> 响应体。
    //   - 等效写法：单独拆分至 @RestController。
    //   - 选择原因：让同一资源的异步与同步回退逻辑并列展示，结构更清晰。
    @ResponseBody
    public ResponseEntity<ApiResponse<Void>> deleteMessageFetch(
            // 【注解】@PathVariable（来自 Spring MVC）：从路径 /admin/visitors/{id}/delete 提取待删除留言主键编号。
            // 形参 id：来自 URL 路径占位符 {id} 的待删除留言主键编号
            @PathVariable Long id
    ) {
        try {
            // 同进程直调 VisitorModuleApi#deleteMessage 从 visitor.t_visitor_message 删除对应记录
            visitorModuleApi.deleteMessage(id);
            // 返回 HTTP 200 告知前端脚本可以淡出并移除 <tr id="visitor-row-{id}">
            return ResponseEntity.ok(ApiResponse.ok(null));
        } catch (Exception ex) {
            // 删除异常时打印告警并返回 HTTP 502 JSON 供前端恢复按钮与展示错误横幅
            log.warn("[VisitorAdminVanilla] fetch 删除留言失败 id={}: {}", id, ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(ApiResponse.error(502, "删除留言失败：" + ex.getMessage(), null));
        }
    }

    /**
     * 【作用与原理】无 JS 环境下的传统表单删除回退分支：未携带 {@code X-Requested-With: fetch} 时命中本方法，
     * 同进程直调 {@code VisitorModuleApi#deleteMessage} 后写入 Flash 提示并 302 重定向回列表页，确保禁用脚本时功能不降级。
     *
     * @param id                 从表单提交路径 <code>/admin/visitors/{id}/delete</code> 提取的留言主键编号（源自 {@code visitor.t_visitor_message.id}）。
     * @param redirectAttributes 由 Spring MVC 注入的 {@link RedirectAttributes}，用于 302 跳转后展示 {@code successMessage} 或 {@code errorMessage}。
     * @return PRG 重定向逻辑视图名 {@code "redirect:/admin/visitors"}。
     */
    // 【注解】@PostMapping("/{id}/delete")（来自 Spring MVC）：
    //   - 实际效果：接收普通 HTML 表单提交的删除留言请求（由 Thymeleaf 自动注入隐藏 _csrf 令牌）。
    //   - 等效写法：@RequestMapping(value = "/{id}/delete", method = RequestMethod.POST)。
    //   - 选择原因：提供无脚本浏览器下的完整删除兜底能力。
    @PostMapping("/{id}/delete")
    public String deleteMessage(
            // 【注解】@PathVariable（来自 Spring MVC）：提取表单提交路径中的留言主键编号。
            // 形参 id：来自普通表单提交路径 /admin/visitors/{id}/delete 的留言主键编号
            @PathVariable Long id,
            // 形参 redirectAttributes：Spring MVC 注入的 Flash 属性容器，用于 302 回列表页时传递结果横幅
            RedirectAttributes redirectAttributes
    ) {
        try {
            // 同进程直调 VisitorModuleApi#deleteMessage 删除该访客留言
            visitorModuleApi.deleteMessage(id);
            redirectAttributes.addFlashAttribute("successMessage", "留言 #" + id + " 已删除。");
        } catch (Exception ex) {
            // 删除失败时记录日志并通过 Flash 提示错误详情
            log.warn("[VisitorAdminVanilla] 删除留言失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "删除留言失败：" + ex.getMessage());
        }
        // 按 PRG 模式 302 重定向回访客审核列表页
        return "redirect:/admin/visitors";
    }
}
