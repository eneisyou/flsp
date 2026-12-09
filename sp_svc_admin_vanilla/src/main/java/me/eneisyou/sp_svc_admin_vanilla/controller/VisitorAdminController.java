package me.eneisyou.sp_svc_admin_vanilla.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vanilla.client.VisitorAdminClient;
import me.eneisyou.sp_svc_admin_vanilla.service.AdminGatewayService;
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
 * 【文件定位】访客留言与面试邀约审核控制器（sp_svc_admin_vanilla/.../controller/VisitorAdminController.java）
 * <p>
 * - 所属层级：后端 Web 控制层（controller/） -> 访客审核业务域。
 * - 【作用与原理】
 *   展示来自 {@code sp_svc_visitor}（8082）的全量访客留言与面试邀约记录，并为“审核通过”和“删除留言”两项操作
 *   同时提供原生 {@code fetch()} JSON 渐进增强分支与无 JS 传统表单 PRG 重定向分支。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@link AdminGatewayService}：由 {@code @Service} 注册并叠加 Spring 7 {@code @Retryable} 重试代理，用于查询全量留言；</li>
 *     <li>{@link VisitorAdminClient}：由 {@link me.eneisyou.sp_svc_admin_vanilla.config.AdminHttpClientConfig#visitorAdminClient(String)} 创建并配备 {@code JdkClientHttpRequestFactory} 的声明式 HTTP 代理，用于发送 {@code PATCH} 审核与 {@code DELETE} 删除请求。</li>
 *   </ul>
 * - 【调用链路】
 *   <ul>
 *     <li>列表页：{@code GET /admin/visitors} → {@code AdminGatewayService#fetchAllMessages} → Thymeleaf 渲染 {@code visitors/list.html} 与 {@code visitors/visitor-row.html}；</li>
 *     <li>原生 {@code fetch()} 审核/删除：{@code static/js/visitor-actions.js} 拦截带 {@code data-async-action} 的表单提交 → 删除操作先经 {@code confirm-dialog.js} 唤起原生 {@code <dialog>} 确认 → 通过 {@code admin-csrf.js} 附上 CSRF 请求头和 {@code X-Requested-With: fetch} → 命中下方带 {@code @ResponseBody} 的方法返回 200 JSON → 前端原生 DOM API 原地切换徽章为「已公开」或淡出移除整行；</li>
 *     <li>无 JS 回退路径：浏览器禁用脚本时，同一份标准 HTML {@code <form method="post">} 自动提交隐藏域 {@code _csrf} → 命中下方无请求头条件的普通方法 → PRG 302 跳转回列表页。</li>
 *   </ul>
 * - 【对比学习】
 *   对比 {@code sp_svc_admin_vendor}（端口 8084）：
 *   Vendor 版采用 HTMX，点击审核后服务端重新渲染一段 {@code visitors/visitor-row :: row} HTML 碎片直接覆盖整行，前端几乎不写 DOM 代码；
 *   Vanilla 版（本模块）零第三方框架，控制器返回轻量级 JSON（{@code ApiResponse<VisitorMessageDto>}），由 {@code static/js/visitor-actions.js} 使用浏览器原生 DOM API 精确修改状态单元格和按钮，网络传输更小、运行过程完全透明。
 * - 【避坑提醒】
 *   本类必须保持为普通 {@code @Controller}（只在异步 JSON 分支上加 {@code @ResponseBody}），这样 {@code sp_lib_config} 的
 *   {@code GlobalExceptionHandler}（限定 {@code annotations = RestController.class}）就不会接管本控制器的网页渲染路径；
 *   同时，浏览器发出异步请求时必须在请求头中带上 {@code X-Requested-With: fetch} 和 CSRF 令牌，缺 CSRF 会被 Spring Security 返回 403，缺 {@code X-Requested-With} 则会落入 302 重定向分支。
 */
// =============================================================================
// 【调用链路】Vanilla 管理台双通道请求分流（原生 fetch JSON 更新 ∥ 禁 JS 传统 PRG 回退）
// @startuml
// skinparam shadowing false
// actor Admin
// participant "Browser\n(visitor-actions.js + <dialog>)" as Browser
// participant "Spring Security 7\n(Session + ROLE_ADMIN + CSRF)" as Sec
// participant "VisitorAdminController\n(@Controller)" as Ctrl
// participant "sp_svc_visitor\n(PATCH / DELETE)" as Down
// Admin -> Browser : 点击「审核通过」或经 <dialog> 确认删除
// Browser -> Sec : POST /admin/visitors/{id}/approve
// Sec -> Ctrl : 校验 Session 与 CSRF 通过
// alt 请求头含 X-Requested-With: fetch（JS 启用 · 零依赖异步）
//   Ctrl -> Down : PATCH /api/v1/visitor/messages/{id}/approve
//   Down --> Ctrl : 最新 VisitorMessageDto
//   Ctrl --> Browser : 200 OK ApiResponse JSON (@ResponseBody)
//   Browser -> Browser : 原生 DOM textContent 更新状态徽章（防 XSS）
// else 普通表单提交（禁 JS · 渐进增强 PRG 回退）
//   Ctrl -> Down : PATCH /api/v1/visitor/messages/{id}/approve
//   Ctrl --> Browser : 302 Redirect /admin/visitors (Flash 提示)
// end
// @enduml
// =============================================================================
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成日志对象 log，用于在访客服务不可达或审核删除报错时打印告警日志。
@Slf4j
// 【注解】@Controller（来自 Spring MVC）：声明本类为服务端渲染页面控制器，支持返回 Thymeleaf 视图并在指定方法上返回 JSON。
@Controller
// 【注解】@RequestMapping("/admin/visitors")（来自 Spring MVC）：把访客审核相关接口统一挂载到 "/admin/visitors" 根路径下。
@RequestMapping("/admin/visitors")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：编译期生成全参构造器，由 Spring 自动注入 AdminGatewayService 与 VisitorAdminClient。
@RequiredArgsConstructor
public class VisitorAdminController {

    private final AdminGatewayService gatewayService;
    private final VisitorAdminClient visitorAdminClient;

    // =========================================================================
    // 【分区】一、访客留言全量列表渲染
    // =========================================================================

    /**
     * 【作用与原理】调用带自动重试的只读网关拉取全量访客留言（含待审核与已公开），渲染 {@code templates/visitors/list.html}
     * （每一条记录委托给同目录的 {@code visitors/visitor-row.html}）。
     */
    // 【注解】@GetMapping（来自 Spring MVC）：映射 HTTP GET /admin/visitors 请求。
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
            log.warn("[VisitorAdminVanilla] 加载访客留言失败: {}", ex.getMessage());
            model.addAttribute("messages", List.of());
            model.addAttribute("serviceOnline", false);
            model.addAttribute("errorMessage", "sp_svc_visitor 服务暂不可达，无法加载访客留言。");
        }
        return "visitors/list";
    }

    // =========================================================================
    // 【分区】二、访客留言审核通过（原生 fetch() JSON 与无 JS 表单 PRG 双路径）
    // =========================================================================

    /**
     * 【作用与原理】原生 {@code fetch()} 异步审核分支：向下游发送 HTTP {@code PATCH} 将留言置为公开状态，
     * 并返回更新后的 {@link VisitorMessageDto} JSON，供 {@code static/js/visitor-actions.js} 原地把徽章改为「已公开」并移除审核按钮。
     */
    // 【注解】@PostMapping(value = "/{id}/approve", headers = "X-Requested-With=fetch")（来自 Spring MVC）：
    //   专门匹配携带 X-Requested-With: fetch 请求头的原生 JS 异步审核请求。
    @PostMapping(value = "/{id}/approve", headers = "X-Requested-With=fetch")
    // 【注解】@ResponseBody（来自 Spring MVC）：直接把 ApiResponse 序列化为 JSON 响应体返回给 fetch() 脚本，不走视图解析器。
    @ResponseBody
    public ResponseEntity<ApiResponse<VisitorMessageDto>> approveMessageFetch(
            // 【注解】@PathVariable（来自 Spring MVC）：从路径 /admin/visitors/{id}/approve 提取待审核留言的主键编号。
            @PathVariable Long id
    ) {
        try {
            ApiResponse<VisitorMessageDto> response = visitorAdminClient.approveMessage(id);
            VisitorMessageDto updated = (response != null && response.data() != null)
                    ? response.data()
                    : new VisitorMessageDto(id, "访客 #" + id, null, null, null, "GUESTBOOK", "", true, null);
            return ResponseEntity.ok(ApiResponse.ok(updated));
        } catch (Exception ex) {
            log.warn("[VisitorAdminVanilla] fetch 审核留言失败 id={}: {}", id, ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(ApiResponse.error(502, "审核操作失败：" + ex.getMessage(), null));
        }
    }

    /**
     * 【作用与原理】无 JS 环境下的传统表单审核回退分支：调用下游审核完成后写入一次性 Flash 提示，并按 PRG 模式 302 重定向回列表页。
     */
    // 【注解】@PostMapping("/{id}/approve")（来自 Spring MVC）：接收普通 HTML 表单提交（不带 X-Requested-With=fetch）的审核请求。
    @PostMapping("/{id}/approve")
    public String approveMessage(
            // 【注解】@PathVariable（来自 Spring MVC）：从普通表单提交路径 /admin/visitors/{id}/approve 中提取留言主键。
            @PathVariable Long id,
            RedirectAttributes redirectAttributes
    ) {
        try {
            visitorAdminClient.approveMessage(id);
            redirectAttributes.addFlashAttribute("successMessage", "留言 #" + id + " 已审核通过并公开展示。");
        } catch (Exception ex) {
            log.warn("[VisitorAdminVanilla] 审核留言失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "审核操作失败：" + ex.getMessage());
        }
        return "redirect:/admin/visitors";
    }

    // =========================================================================
    // 【分区】三、访客留言删除（原生 fetch() JSON 与无 JS 表单 PRG 双路径）
    // =========================================================================

    /**
     * 【作用与原理】原生 {@code fetch()} 异步删除分支：调用下游删除接口成功后返回 200 JSON，由前端脚本执行行渐隐并从 DOM 移除。
     */
    // 【注解】@PostMapping(value = "/{id}/delete", headers = "X-Requested-With=fetch")（来自 Spring MVC）：
    //   通过请求头精准匹配原生 fetch() 发起的异步删除请求，避免与下方普通表单路由冲突。
    @PostMapping(value = "/{id}/delete", headers = "X-Requested-With=fetch")
    // 【注解】@ResponseBody（来自 Spring MVC）：直接输出 JSON 响应体，供浏览器 fetch() 判断成败。
    @ResponseBody
    public ResponseEntity<ApiResponse<Void>> deleteMessageFetch(
            // 【注解】@PathVariable（来自 Spring MVC）：从异步请求路径 /admin/visitors/{id}/delete 中提取待删除留言主键。
            @PathVariable Long id
    ) {
        try {
            visitorAdminClient.deleteMessage(id);
            return ResponseEntity.ok(ApiResponse.ok(null));
        } catch (Exception ex) {
            log.warn("[VisitorAdminVanilla] fetch 删除留言失败 id={}: {}", id, ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(ApiResponse.error(502, "删除留言失败：" + ex.getMessage(), null));
        }
    }

    /**
     * 【作用与原理】无 JS 环境下的传统表单删除回退分支：删除完成后写入 Flash 提示并 302 重定向回列表页，确保禁用脚本时功能不降级。
     */
    // 【注解】@PostMapping("/{id}/delete")（来自 Spring MVC）：接收普通 HTML 表单提交的删除留言请求。
    @PostMapping("/{id}/delete")
    public String deleteMessage(
            // 【注解】@PathVariable（来自 Spring MVC）：从普通表单提交路径 /admin/visitors/{id}/delete 中提取留言主键。
            @PathVariable Long id,
            RedirectAttributes redirectAttributes
    ) {
        try {
            visitorAdminClient.deleteMessage(id);
            redirectAttributes.addFlashAttribute("successMessage", "留言 #" + id + " 已删除。");
        } catch (Exception ex) {
            log.warn("[VisitorAdminVanilla] 删除留言失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "删除留言失败：" + ex.getMessage());
        }
        return "redirect:/admin/visitors";
    }
}
