package me.eneisyou.sp_svc_admin_vendor.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vendor.client.VisitorAdminClient;
import me.eneisyou.sp_svc_admin_vendor.service.AdminGatewayService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * 【文件定位】访客留言与面试邀约审核控制器（sp_svc_admin_vendor/.../controller/VisitorAdminController.java）
 * <p>
 * - 所属层级：后端服务端渲染控制器层（controller/）。
 * - 【作用与原理】
 *   展示来自 {@code sp_svc_visitor}（8082）的全部访客留言与面试邀约，并支持「审核通过」与「删除」两项操作，
 *   同时完整演示 HTMX 超媒体局部碎片替换与传统表单 PRG 重定向的双路径渐进增强。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code gatewayService}：来自 {@link AdminGatewayService}（带 Spring 7 {@code @Retryable} 的只读查询服务）；</li>
 *     <li>{@code visitorAdminClient}：由 {@link me.eneisyou.sp_svc_admin_vendor.config.AdminHttpClientConfig#visitorAdminClient(String)}
 *         创建动态代理（配备 {@code JdkClientHttpRequestFactory} 以支持下游 HTTP {@code PATCH} 审核接口）。</li>
 *   </ul>
 * - 【调用链路】
 *   <ol>
 *     <li>管理员在页面点击「审核通过」-> {@code static/js/admin-htmx-csrf.js} 注入 CSRF 请求头，HTMX 自动携带 {@code HX-Request: true}
 *         发出 {@code POST /admin/visitors/{id}/approve}；</li>
 *     <li>Spring Security 7 校验 Session、{@code ROLE_ADMIN} 与 CSRF 令牌放行 -> Spring MVC 根据 {@code headers = "HX-Request=true"}
 *         精准命中 {@link #approveMessageHtmx(Long, Model)}；</li>
 *     <li>本方法调用 {@code VisitorAdminClient#approveMessage}（发出下游 {@code PATCH}），把返回的最新 {@link VisitorMessageDto} 放入 {@code model.addAttribute("msg", updated)}，
 *         直接返回局部碎片视图名 {@code "visitors/visitor-row :: row"}；</li>
 *     <li>Thymeleaf 只渲染这一行 {@code <tr id="visitor-row-...">...</tr>} 返回浏览器（完全不含 {@code <html>} 和导航栏），
 *         HTMX 依据 {@code hx-target="closest tr"} + {@code hx-swap="outerHTML"} 原地替换旧行，前端不需要手写任何 JSON 解析或 DOM 拼接代码；</li>
 *     <li>当浏览器禁用 JS 时，普通表单请求不含 {@code HX-Request: true}，自动进入下方传统 PRG 重定向分支。</li>
 *   </ol>
 * - 【避坑提醒】
 *   本类必须使用 {@code @Controller} 而不是 {@code @RestController}，既让 Thymeleaf 正常解析完整页面与 {@code "visitors/visitor-row :: row"} 碎片，
 *   也防止公共库 {@code GlobalExceptionHandler} 把页面异常截胡转换成 JSON；只有返回空体的 {@link #deleteMessageHtmx(Long)} 才单独标注 {@code @ResponseBody}。
 */
// =============================================================================
// 【调用链路】Vendor 管理台双通道请求分流（HTMX 单行碎片替换 ∥ 禁 JS 传统 PRG 回退）
// @startuml
// skinparam shadowing false
// actor Admin
// participant "Browser\n(HTMX + admin-htmx-csrf.js)" as Browser
// participant "Spring Security 7\n(Session + ROLE_ADMIN + CSRF)" as Sec
// participant "VisitorAdminController\n(@Controller)" as Ctrl
// participant "sp_svc_visitor\n(PATCH / DELETE)" as Down
// Admin -> Browser : 点击「审核通过」或「确认删除」
// Browser -> Sec : POST /admin/visitors/{id}/approve
// Sec -> Ctrl : 校验 Session 与 CSRF 通过
// alt 请求头含 HX-Request: true（JS 启用 · HTMX 局部无刷新）
//   Ctrl -> Down : PATCH /api/v1/visitor/messages/{id}/approve
//   Down --> Ctrl : 最新 VisitorMessageDto
//   Ctrl --> Browser : 返回单行碎片 "visitors/visitor-row :: row" (<tr>)
//   Browser -> Browser : hx-target="closest tr" outerHTML 原地替换
// else 不含 HX-Request（禁 JS · 渐进增强传统表单回退）
//   Ctrl -> Down : PATCH /api/v1/visitor/messages/{id}/approve
//   Ctrl --> Browser : 302 Redirect /admin/visitors (Flash 提示)
// end
// @enduml
// =============================================================================
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成日志字段 log，用于记录拉取、审核或删除访客留言时的下游通信异常。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：声明本类为服务端渲染视图控制器，支持返回整页视图、Thymeleaf 局部碎片名和重定向指令。
@Controller
// 【注解】@RequestMapping（来自 Spring Web）：为访客审核模块全部接口统一加上 "/admin/visitors" 路径前缀。
@RequestMapping("/admin/visitors")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：自动生成包含所有 final 字段的构造器，注入只读重试服务与访客写客户端。
@RequiredArgsConstructor
public class VisitorAdminController {

    private final AdminGatewayService gatewayService;
    private final VisitorAdminClient visitorAdminClient;

    // =========================================================================
    // 【分区】一、访客留言列表页加载
    // =========================================================================

    /**
     * 【作用与原理】通过带重试的网关拉取全量访客留言并渲染 {@code templates/visitors/list.html}（表格每行由 {@code visitors/visitor-row.html} 碎片渲染）。
     */
    // 【注解】@GetMapping（来自 Spring Web）：处理 HTTP GET /admin/visitors 请求，拉取留言列表并渲染访客审核页。
    @GetMapping
    public String listVisitors(Model model) {
        model.addAttribute("activeNav", "visitors");
        try {
            ApiResponse<List<VisitorMessageDto>> response = gatewayService.fetchAllMessages();
            List<VisitorMessageDto> messages = (response != null && response.data() != null)
                    ? response.data()
                    : List.of();
            model.addAttribute("messages", messages);
            model.addAttribute("serviceOnline", true);
        } catch (Exception ex) {
            log.warn("[VisitorAdminVendor] 加载访客留言失败: {}", ex.getMessage());
            model.addAttribute("messages", List.of());
            model.addAttribute("serviceOnline", false);
            model.addAttribute("errorMessage", "sp_svc_visitor 服务暂不可达，无法加载访客留言。");
        }
        return "visitors/list";
    }

    // =========================================================================
    // 【分区】二、访客留言审核通过（HTMX 单行碎片替换 + 传统表单回退）
    // =========================================================================

    /**
     * 【作用与原理】HTMX 局部无刷新审核分支：调用下游 {@code PATCH /approve} 后，直接返回单行 Thymeleaf 碎片
     * {@code "visitors/visitor-row :: row"} 原地替换当前表格行。
     * 【数据流向】下游返回的已审核 {@link VisitorMessageDto} -> 写入 {@code Model} 中的 {@code "msg"} 变量 ->
     * Thymeleaf 渲染 {@code <tr id="visitor-row-{id}">} 单行 HTML 返回给 HTMX。
     */
    // 【注解】@PostMapping（来自 Spring Web）：利用 headers = "HX-Request=true" 专门接收 HTMX 发出的审核请求，返回单行 HTML 碎片而非整页重定向。
    @PostMapping(value = "/{id}/approve", headers = "HX-Request=true")
    public String approveMessageHtmx(
            // 【注解】@PathVariable（来自 Spring Web）：从路径 /admin/visitors/{id}/approve 中提取待审核留言主键并转为 Long。
            @PathVariable Long id,
            Model model
    ) {
        ApiResponse<VisitorMessageDto> response = visitorAdminClient.approveMessage(id);
        VisitorMessageDto updated = (response != null && response.data() != null)
                ? response.data()
                : new VisitorMessageDto(id, "访客 #" + id, null, null, null, "GUESTBOOK", "", true, null);
        // 【规则级别】[工程规范] Thymeleaf 渲染 "visitors/visitor-row :: row" 时会读取名为 msg 的变量来填充单行 <tr>
        model.addAttribute("msg", updated);
        return "visitors/visitor-row :: row";
    }

    /**
     * 【作用与原理】传统表单审核回退分支：未携带 {@code HX-Request} 请求头的普通表单提交后，调用下游 PATCH 审核接口并执行 PRG 302 重定向。
     */
    // 【注解】@PostMapping（来自 Spring Web）：处理普通 HTML 表单发出的审核提交，完成后重定向回列表页防止重复提交。
    @PostMapping("/{id}/approve")
    public String approveMessage(
            // 【注解】@PathVariable（来自 Spring Web）：从路径 /admin/visitors/{id}/approve 提取待审核留言主键传入方法。
            @PathVariable Long id,
            RedirectAttributes redirectAttributes
    ) {
        try {
            visitorAdminClient.approveMessage(id);
            redirectAttributes.addFlashAttribute("successMessage", "留言 #" + id + " 已审核通过并公开展示。");
        } catch (Exception ex) {
            log.warn("[VisitorAdminVendor] 审核留言失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "审核操作失败：" + ex.getMessage());
        }
        return "redirect:/admin/visitors";
    }

    // =========================================================================
    // 【分区】三、访客留言删除（HTMX 空体移除行 + 传统表单回退）
    // =========================================================================

    /**
     * 【作用与原理】HTMX 局部无刷新删除分支：下游删除成功后返回 {@code 200 OK} 空响应体，让前端 HTMX 自动把对应的 {@code <tr>} 从页面移除。
     */
    // 【注解】@PostMapping（来自 Spring Web）：通过 headers = "HX-Request=true" 精准接收 HTMX 发起的删除请求，与下方传统表单方法分流。
    @PostMapping(value = "/{id}/delete", headers = "HX-Request=true")
    // 【注解】@ResponseBody（来自 Spring Web）：直接把 HTTP 状态码和空响应体发回浏览器，不走 Thymeleaf 视图解析流程。
    @ResponseBody
    public ResponseEntity<Void> deleteMessageHtmx(
            // 【注解】@PathVariable（来自 Spring Web）：从路径 /admin/visitors/{id}/delete 中提取待删除留言主键 ID。
            @PathVariable Long id
    ) {
        try {
            visitorAdminClient.deleteMessage(id);
            return ResponseEntity.ok().build();
        } catch (Exception ex) {
            log.warn("[VisitorAdminVendor] HTMX 删除留言失败 id={}: {}", id, ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
        }
    }

    /**
     * 【作用与原理】传统表单删除回退分支：普通 HTML 表单提交删除后写入一次性 Flash 提示并 302 重定向回访客留言列表页。
     */
    // 【注解】@PostMapping（来自 Spring Web）：接收未携带 HX-Request 请求头的普通表单删除请求，删除后走 PRG 重定向刷新页面。
    @PostMapping("/{id}/delete")
    public String deleteMessage(
            // 【注解】@PathVariable（来自 Spring Web）：从路径 /admin/visitors/{id}/delete 中提取待删除访客留言主键并传入方法。
            @PathVariable Long id,
            RedirectAttributes redirectAttributes
    ) {
        try {
            visitorAdminClient.deleteMessage(id);
            redirectAttributes.addFlashAttribute("successMessage", "留言 #" + id + " 已删除。");
        } catch (Exception ex) {
            log.warn("[VisitorAdminVendor] 删除留言失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "删除留言失败：" + ex.getMessage());
        }
        return "redirect:/admin/visitors";
    }
}
