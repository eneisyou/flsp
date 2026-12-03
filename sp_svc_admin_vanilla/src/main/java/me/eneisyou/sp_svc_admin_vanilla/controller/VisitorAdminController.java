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
 * 【L1 文件定位】访客留言与面试邀约审核控制器（原生 {@code fetch()} JSON + 传统 PRG 渐进增强双路径）
 * <p>
 * - 职责：展示全量访客留言并支持审核通过与删除操作。
 * - 与 {@code sp_svc_admin_vendor} 的架构路线直觉对比：
 *   * 在 {@code sp_svc_admin_vendor} 中，HTMX 路线让服务端直接返回一段新渲染好的 HTML 碎片替换整行；
 *   * 在本模块（Vanilla 路线）中，浏览器原生 {@code static/js/visitor-actions.js} 使用 {@code fetch()} 附带
 *     {@code X-Requested-With: fetch} 与 CSRF 请求头调用本控制器，拿到结构化 JSON 后由前端原生 DOM API 原地更新徽章状态或移除行；
 *     同时底层的标准 HTML {@code <form>} 依然 100% 保留，无 JS 时自动回退到 PRG 整页重定向！
 */
// 【注解】@Slf4j：Lombok 日志注解，记录访客留言读取、审核或删除时的下游异常告警。
@Slf4j
// 【注解】@Controller：Spring MVC 视图控制器，负责渲染 visitors 业务域模板并提供原生 fetch 渐进增强分支。
@Controller
// 【注解】@RequestMapping：为访客审核模块下的所有控制器方法统一加上 "/admin/visitors" 网址前缀，避免在每个处理方法上重复写路径开头。
@RequestMapping("/admin/visitors")
// 【注解】@RequiredArgsConstructor：Lombok 自动生成构造器注入读网关 AdminGatewayService 与写客户端 VisitorAdminClient。
@RequiredArgsConstructor
public class VisitorAdminController {

    private final AdminGatewayService gatewayService;
    private final VisitorAdminClient visitorAdminClient;

    /**
     * 【作用】加载全量访客留言并渲染 {@code templates/visitors/list.html}（单条留言委托 {@code visitors/visitor-row.html}）。
     */
    // 【注解】@GetMapping：映射 HTTP GET /admin/visitors，加载全量留言数据并渲染访客审核页。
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

    /**
     * 【作用】原生 {@code fetch()} 渐进增强审核分支：调用下游 PATCH 接口并返回更新后的留言 JSON，
     * 由 {@code static/js/visitor-actions.js} 原地将状态徽章切换为「已公开」并隐藏审核按钮。
     */
    // 【注解】@PostMapping：通过 headers = "X-Requested-With=fetch" 专门匹配原生 ES JS 发起的审核请求。
    @PostMapping(value = "/{id}/approve", headers = "X-Requested-With=fetch")
    // 【注解】@ResponseBody：直接返回统一 ApiResponse JSON 响应，供前端原生 fetch() 解析。
    @ResponseBody
    public ResponseEntity<ApiResponse<VisitorMessageDto>> approveMessageFetch(
            // 【注解】@PathVariable：告诉 Spring MVC 从异步请求网址 `/admin/visitors/{id}/approve` 的占位符里抠出待审核访客留言的主键 ID 传入方法。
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
     * 【作用】传统无 JS 表单审核回退分支：审核完成后写入 Flash 提示并 PRG 重定向回访客留言列表页。
     */
    // 【注解】@PostMapping：专门接收未带 X-Requested-With 请求头的普通 HTML 表单审核提交，调完下游接口后通过重定向刷新列表页。
    @PostMapping("/{id}/approve")
    public String approveMessage(
            // 【注解】@PathVariable：让 Spring MVC 从普通表单提交网址 `/admin/visitors/{id}/approve` 中提取待审核访客留言的数字主键并传入方法。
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

    /**
     * 【作用】原生 {@code fetch()} 渐进增强删除分支：删除成功后返回 200 JSON，由前端原生 JS 平滑移除该表格行。
     */
    // 【注解】@PostMapping：匹配携带 X-Requested-With=fetch 请求头的原生异步删除请求，避免和下面的普通表单删除分支产生路由冲突。
    @PostMapping(value = "/{id}/delete", headers = "X-Requested-With=fetch")
    // 【注解】@ResponseBody：告诉 Spring MVC 直接把返回值序列化成 JSON 响应体发回给浏览器的 fetch() 脚本，不要走 Thymeleaf 页面渲染。
    @ResponseBody
    public ResponseEntity<ApiResponse<Void>> deleteMessageFetch(
            // 【注解】@PathVariable：让 Spring MVC 从异步请求网址 `/admin/visitors/{id}/delete` 中抠出待删除访客留言的数字主键并传入方法。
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
     * 【作用】传统无 JS 表单删除回退分支：删除留言后按 PRG 模式重定向回访客审核列表页。
     */
    // 【注解】@PostMapping：专门接收普通 HTML 表单提交的删除留言请求，保证浏览器禁用 JavaScript 时删除功能照样可以通过重定向完成。
    @PostMapping("/{id}/delete")
    public String deleteMessage(
            // 【注解】@PathVariable：告诉 Spring MVC 从普通表单提交路径 `/admin/visitors/{id}/delete` 的占位符里提取待删除访客留言的主键 ID。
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
