package me.eneisyou.jaxp.svc_admin_vendor.controller;

// 导入 Lombok 构造器生成与日志注解
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
// 导入纯 Java 公共契约库中的同进程访客域契约接口与留言 DTO（定义于 lib_common）
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入本模块带 Spring 7 @Retryable 的只读查询服务
import me.eneisyou.jaxp.svc_admin_vendor.service.AdminGatewayService;
// 导入 Spring HTTP 状态码与 ResponseEntity（供 HTMX 空体删除响应使用）
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
// 导入 Spring MVC 视图控制器、模型容器与路由注解
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
// 导入 Spring MVC 重定向一次性 Flash 属性容器
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// 导入 Java 列表接口
import java.util.List;

/**
 * 【文件定位】访客留言与面试邀约审核 SSR 控制器（spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/VisitorAdminController.java）
 *
 * - 所属层级：后端管理后台 SSR 域（Vendor 路线）-&gt; 服务端渲染控制层（{@code controller/}）。
 * - 【作用与原理】
 *   展示通过同进程 {@link VisitorModuleApi} 拉取的全部访客留言与面试邀约（含待审核与已公开），
 *   并针对「审核通过」与「删除」两项操作完整实现 <b>HTMX 超媒体单行局部更新</b> 与 <b>禁 JS 传统表单 PRG 重定向</b> 的渐进增强双通道：
 *   1. 启用 JS 时，点击「审核通过」由 {@code static/js/admin-htmx-csrf.js} 自动写入 CSRF 请求头、HTMX 携带 {@code HX-Request: true}
 *      命中 [#approveMessageHtmx(Long, Model)]，返回单行 Thymeleaf 碎片 {@code "visitors/visitor-row :: row"}（仅含单个 {@code <tr>}，无 {@code <html>} 外壳），
 *      由 {@code hx-target="closest tr"} + {@code hx-swap="outerHTML"} 原地替换旧行；
 *   2. 点击「确认删除」命中 [#deleteMessageHtmx(Long)]，成功后返回 {@code 200 OK} 空体淡出移除整行，失败返回 {@code 502} 阻止前端误删；
 *   3. 禁用 JS 时，普通表单不含 {@code HX-Request} 请求头，自动落入传统 PRG 重定向分支保证全部业务功能可用。
 * - 【多对多关联文件】
 *   * 下游查询与写契约：
 *     - {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java}
 *     - {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java}（生产实现为 {@code spring/svc_visitor_mybatis/.../VisitorService.java}）
 *   * 配套模板与脚本：
 *     - {@code spring/svc_admin_vendor/src/main/resources/templates/visitors/list.html}
 *     - {@code spring/svc_admin_vendor/src/main/resources/templates/visitors/visitor-row.html}（整页与局部共享唯一单行碎片）
 *     - {@code spring/svc_admin_vendor/src/main/resources/static/js/admin-htmx-csrf.js}
 *   * 自动化验证：{@code AdminVendorSecurityTest.java}、{@code AdminVendorPlaywrightIT.java}
 */
/*
【调用链路】Vendor 管理台双通道请求分流（HTMX 单行碎片替换 ∥ 禁 JS 传统 PRG 回退）
@startuml
skinparam shadowing false
actor Admin
participant "Browser\n(HTMX + admin-htmx-csrf.js)" as Browser
participant "Spring Security 7\n(Session + ROLE_ADMIN + CSRF)" as Sec
participant "VisitorAdminController\n(@Controller)" as Ctrl
participant "VisitorModuleApi\n(同进程访客业务模块)" as Down
Admin -> Browser : 点击「审核通过」或「确认删除」
Browser -> Sec : POST /admin/visitors/{id}/approve
Sec -> Ctrl : 校验 Session 与 CSRF 通过
alt 请求头含 HX-Request: true（JS 启用 · HTMX 局部无刷新）
  Ctrl -> Down : visitorModuleApi.approveMessage(id)
  Down --> Ctrl : 最新 VisitorMessageDto
  Ctrl --> Browser : 返回单行碎片 "visitors/visitor-row :: row" (<tr>)
  Browser -> Browser : hx-target="closest tr" outerHTML 原地替换
else 不含 HX-Request（禁 JS · 渐进增强传统表单回退）
  Ctrl -> Down : visitorModuleApi.approveMessage(id)
  Ctrl --> Browser : 302 Redirect /admin/visitors (Flash 提示)
end
@enduml
*/
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成静态日志字段 log，用于记录同进程访客模块读写异常。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：声明本类为服务端渲染视图控制器，支持返回整页模板、Thymeleaf 局部碎片名与 redirect 指令，
// 避免触发 GlobalExceptionHandler；仅在返回纯空体的 deleteMessageHtmx() 上单独加 @ResponseBody。
@Controller
// 【注解】@RequestMapping("/admin/visitors")（来自 Spring Web）：统一挂载到受 ROLE_ADMIN 保护的 "/admin/visitors" 路径前缀下。
@RequestMapping("/admin/visitors")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成包含两个 final 字段的全参构造器，注入带重试的查询服务与同进程访客模块契约接口。
@RequiredArgsConstructor
public class VisitorAdminController {

    // 作用：带 Spring 7 @Retryable 的跨模块只读查询服务代理 Bean（定义于 service/AdminGatewayService.java）
    private final AdminGatewayService gatewayService;
    // 作用：同进程访客业务模块契约接口 Bean（定义于 lib_common/.../api/VisitorModuleApi.java，生产注入 svc_visitor_mybatis 实现）
    private final VisitorModuleApi visitorModuleApi;

    // =========================================================================
    // 【分区】一、访客留言与面试邀约列表页加载
    // =========================================================================

    /**
     * 【作用与原理】经带自动重试的 {@link AdminGatewayService#fetchAllMessages()} 拉取全量访客留言与邀约，
     * 写入 {@code Model} 后渲染 {@code templates/visitors/list.html}（列表内每行复用 {@code templates/visitors/visitor-row.html} 碎片）。
     *
     * @param model Spring MVC 视图模型容器，写入 {@code activeNav}、{@code messages}、{@code serviceOnline} 及异常时的 {@code errorMessage}
     * @return 逻辑视图名 {@code "visitors/list"}（对应 {@code templates/visitors/list.html}）
     */
    // 【注解】@GetMapping（来自 Spring Web）：映射 HTTP GET /admin/visitors 请求。
    @GetMapping
    public String listVisitors(
            // 参数含义：Spring MVC 视图模型容器，向 templates/visitors/list.html 传递全部留言列表与菜单高亮标识
            Model model
    ) {
        // 告知 templates/common/navbar.html 高亮显示「访客留言审核」导航项
        model.addAttribute("activeNav", "visitors");
        try {
            // 经带 Spring 7 @Retryable 的查询服务拉取全量留言（含未公开的待审核条目）
            List<VisitorMessageDto> fetched = gatewayService.fetchAllMessages();
            List<VisitorMessageDto> messages = fetched != null ? fetched : List.of();
            model.addAttribute("messages", messages);
            model.addAttribute("serviceOnline", true);
        } catch (Exception ex) {
            // 重试耗尽仍失败时展示页顶红色错误横幅，保留空列表与页面框架
            log.warn("[VisitorAdminVendor] 加载访客留言失败: {}", ex.getMessage());
            model.addAttribute("messages", List.of());
            model.addAttribute("serviceOnline", false);
            model.addAttribute("errorMessage", "访客模块暂不可用，无法加载访客留言。");
        }
        return "visitors/list";
    }

    // =========================================================================
    // 【分区】二、访客留言审核通过（HTMX 单行碎片替换 + 传统表单 PRG 回退）
    // =========================================================================

    /**
     * 【作用与原理】HTMX 局部无刷新审核分支：调用同进程 {@link VisitorModuleApi#approveMessage(Long)} 将留言标记为已公开后，
     * 直接返回 Thymeleaf 局部碎片表达式 {@code "visitors/visitor-row :: row"}，让浏览器只收到更新后的单行 {@code <tr>} 并原地替换旧行。
     *
     * @param id    从路径 <code>/admin/visitors/{id}/approve</code> 提取的待审核留言数据库主键
     * @param model Spring MVC 视图模型容器，写入变量名 {@code "msg"}（与 {@code templates/visitors/visitor-row.html} 中 {@code th:fragment="row(msg)"} 一致）
     * @return Thymeleaf 局部碎片视图表达式 {@code "visitors/visitor-row :: row"}
     */
    // 【注解】@PostMapping(value = "/{id}/approve", headers = "HX-Request=true")（来自 Spring Web）：
    //   作用与效果：按请求头 HX-Request=true 分流 HTMX 异步审核请求，与下方传统表单分支共享 URL 而不冲突。
    @PostMapping(value = "/{id}/approve", headers = "HX-Request=true")
    public String approveMessageHtmx(
            // 【注解】@PathVariable（来自 Spring Web）：提取路径占位符 {id} 并转为 Long 主键。
            // 参数含义：待审核访客留言的主键 ID（来自 templates/visitors/visitor-row.html 的 hx-post 路径）
            @PathVariable Long id,
            // 参数含义：Spring MVC 视图模型容器，传入单条更新后的 VisitorMessageDto 供局部碎片渲染
            Model model
    ) {
        // 同进程直调访客模块将对应留言的 approved 字段更新为 true 并返回最新快照
        VisitorMessageDto result = visitorModuleApi.approveMessage(id);
        // 防御性兜底：若替身或异常边界返回 null，仍构造已审核状态的占位 DTO 避免碎片渲染空指针
        VisitorMessageDto updated = result != null
                ? result
                : new VisitorMessageDto(id, "访客 #" + id, null, null, null, "GUESTBOOK", "", true, null);
        // 【规则级别】《工程规范》 templates/visitors/visitor-row.html 的 row(msg) 碎片直接读取变量名 msg 渲染整行 <tr>
        model.addAttribute("msg", updated);
        // 仅渲染 visitor-row.html 中的 th:fragment="row" 局部片段，响应体不含 <html> 与 <!DOCTYPE>
        return "visitors/visitor-row :: row";
    }

    /**
     * 【作用与原理】传统表单审核回退分支：当请求不含 {@code HX-Request} 请求头（例如浏览器禁用 JS）时，
     * 调用同进程 {@link VisitorModuleApi#approveMessage(Long)} 后写入一次性 Flash 提示并 302 重定向回列表页。
     *
     * @param id                 从路径 <code>/admin/visitors/{id}/approve</code> 提取的待审核留言主键 ID
     * @param redirectAttributes 重定向一次性 Flash 属性容器，用于回显审核成功或失败消息
     * @return 重定向视图指令 {@code "redirect:/admin/visitors"}
     */
    // 【注解】@PostMapping("/{id}/approve")（来自 Spring Web）：接收未带 HX-Request 头的原生表单 POST 审核请求。
    @PostMapping("/{id}/approve")
    public String approveMessage(
            // 【注解】@PathVariable（来自 Spring Web）：提取路径变量 {id} 转为 Long 主键。
            // 参数含义：待审核访客留言的主键 ID
            @PathVariable Long id,
            // 参数含义：Spring MVC 重定向一次性 Flash 容器，向跳转后的列表页传递操作结果横幅
            RedirectAttributes redirectAttributes
    ) {
        try {
            // 同进程直调访客模块审核通过该留言
            visitorModuleApi.approveMessage(id);
            redirectAttributes.addFlashAttribute("successMessage", "留言 #" + id + " 已审核通过并公开展示。");
        } catch (Exception ex) {
            log.warn("[VisitorAdminVendor] 审核留言失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "审核操作失败：" + ex.getMessage());
        }
        return "redirect:/admin/visitors";
    }

    // =========================================================================
    // 【分区】三、访客留言删除（HTMX 空体移除行 + 传统表单 PRG 回退）
    // =========================================================================

    /**
     * 【作用与原理】HTMX 局部无刷新删除分支：调用同进程 {@link VisitorModuleApi#deleteMessage(Long)} 成功后返回 {@code 200 OK} 空响应体，
     * 前端 {@code hx-target="closest tr"} + {@code hx-swap="outerHTML swap:200ms"} 直接淡出移除整行；失败返回 {@code 502} 防止误删前端行。
     *
     * @param id 从路径 <code>/admin/visitors/{id}/delete</code> 提取的待删除留言主键 ID
     * @return 删除成功返回 {@code 200 OK} 空体；失败返回 {@code 502 Bad Gateway} 空体
     */
    // 【注解】@PostMapping(value = "/{id}/delete", headers = "HX-Request=true")（来自 Spring Web）：分流 HTMX 发起的留言删除请求。
    @PostMapping(value = "/{id}/delete", headers = "HX-Request=true")
    // 【注解】@ResponseBody（来自 Spring Web）：直接输出 ResponseEntity 状态码与空体，不走 Thymeleaf 模板解析。
    @ResponseBody
    public ResponseEntity<Void> deleteMessageHtmx(
            // 【注解】@PathVariable（来自 Spring Web）：提取路径占位符 {id} 转为 Long 主键。
            // 参数含义：待删除访客留言的主键 ID
            @PathVariable Long id
    ) {
        try {
            // 同进程直调访客模块删除指定留言记录
            visitorModuleApi.deleteMessage(id);
            // 返回 200 OK 空响应体，驱动 HTMX 移除目标 <tr>
            return ResponseEntity.ok().build();
        } catch (Exception ex) {
            log.warn("[VisitorAdminVendor] HTMX 删除留言失败 id={}: {}", id, ex.getMessage());
            // 返回 502 错误状态，避免后端删除失败时前端误删表格行
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
        }
    }

    /**
     * 【作用与原理】传统表单删除回退分支：未携带 {@code HX-Request} 请求头的原生 HTML 表单提交删除后，
     * 写入一次性 Flash 提示并 302 重定向回访客留言列表页。
     *
     * @param id                 从路径 <code>/admin/visitors/{id}/delete</code> 提取的待删除留言主键 ID
     * @param redirectAttributes 重定向一次性 Flash 属性容器，用于传递删除结果提示
     * @return 重定向视图指令 {@code "redirect:/admin/visitors"}
     */
    // 【注解】@PostMapping("/{id}/delete")（来自 Spring Web）：处理原生 HTML form POST 删除提交。
    @PostMapping("/{id}/delete")
    public String deleteMessage(
            // 【注解】@PathVariable（来自 Spring Web）：提取路径变量 {id} 转为 Long 主键。
            // 参数含义：待删除访客留言的主键 ID
            @PathVariable Long id,
            // 参数含义：Spring MVC 重定向一次性 Flash 容器，向跳转后的列表页传递删除结果横幅
            RedirectAttributes redirectAttributes
    ) {
        try {
            // 同进程直调访客模块删除留言
            visitorModuleApi.deleteMessage(id);
            redirectAttributes.addFlashAttribute("successMessage", "留言 #" + id + " 已删除。");
        } catch (Exception ex) {
            log.warn("[VisitorAdminVendor] 删除留言失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "删除留言失败：" + ex.getMessage());
        }
        return "redirect:/admin/visitors";
    }
}
