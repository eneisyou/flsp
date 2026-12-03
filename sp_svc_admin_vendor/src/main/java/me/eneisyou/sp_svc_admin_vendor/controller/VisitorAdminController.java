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
 * 【L1 文件定位】访客留言与面试邀约审核控制器（HTMX 超媒体局部碎片替换教学核心）
 * <p>
 * - 职责：展示来自 {@code sp_svc_visitor} 的全量访客留言，并支持审核通过与删除操作。
 * - HTMX + Thymeleaf 局部碎片协同核心原理：
 *   1) 管理员点击「审核通过」按钮时，HTMX 携带 {@code HX-Request: true} 与 CSRF 请求头发出 {@code POST /admin/visitors/{id}/approve}；
 *   2) Spring MVC 根据 {@code headers = "HX-Request=true"} 命中 {@link #approveMessageHtmx(Long, Model)}，
 *      调用下游 {@code PATCH /approve} 拿到已更新的 {@link VisitorMessageDto}，放入 {@code model.addAttribute("msg", updated)}，
 *      然后直接返回局部碎片视图名 {@code "visitors/visitor-row :: row"}；
 *   3) Thymeleaf 只渲染这一行 {@code <tr id="visitor-row-...">...</tr>} 返回给浏览器（完全不包含 {@code <html>} 与导航栏外壳），
 *      HTMX 立即原地替换表格中的旧行——开发者无需手写一行前端 JSON 拼装或 DOM 修改代码！
 *   4) 若请求不带 {@code HX-Request: true}，则自然回退到传统 PRG 整页重定向分支，保证渐进增强兼容性。
 */
// 【注解】@Slf4j：Lombok 日志注解，记录访客留言读取、审核或删除时的下游通信异常。
@Slf4j
// 【注解】@Controller：Spring MVC 视图控制器，支持返回完整页面视图名、Thymeleaf 局部碎片名以及重定向指令。
@Controller
// 【注解】@RequestMapping：为访客审核业务域下的所有控制器方法统一加上 "/admin/visitors" 网址前缀，避免在每个接口方法里重复书写路径开头。
@RequestMapping("/admin/visitors")
// 【注解】@RequiredArgsConstructor：让 Lombok 在编译期自动生成包含全部 final 字段的构造器，由 Spring 容器直接注入带重试的读网关和访客写客户端。
@RequiredArgsConstructor
public class VisitorAdminController {

    private final AdminGatewayService gatewayService;
    private final VisitorAdminClient visitorAdminClient;

    /**
     * 【作用】拉取全量访客留言并渲染 {@code templates/visitors/list.html}（每条记录委托 {@code visitors/visitor-row.html} 渲染）。
     */
    // 【注解】@GetMapping：映射 HTTP GET /admin/visitors，加载全量留言数据并渲染访客审核列表页。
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

    /**
     * 【作用】HTMX 局部无刷新审核分支：审核通过后直接返回单行 Thymeleaf 碎片 {@code "visitors/visitor-row :: row"} 原地替换旧行。
     */
    // 【注解】@PostMapping：通过 headers = "HX-Request=true" 专门接收 HTMX 发来的审核 POST 请求，处理完只返回单行 HTML 碎片让页面局部刷新，而不做整页重定向。
    @PostMapping(value = "/{id}/approve", headers = "HX-Request=true")
    public String approveMessageHtmx(
            // 【注解】@PathVariable：告诉 Spring MVC 从请求网址 `/admin/visitors/{id}/approve` 中抠出要审核的那条访客留言主键，并自动转成 Long 传入方法。
            @PathVariable Long id,
            Model model
    ) {
        ApiResponse<VisitorMessageDto> response = visitorAdminClient.approveMessage(id);
        VisitorMessageDto updated = (response != null && response.data() != null)
                ? response.data()
                : new VisitorMessageDto(id, "访客 #" + id, null, null, null, "GUESTBOOK", "", true, null);
        // 关键变量约定：ThymeleafView 渲染 "visitors/visitor-row :: row" 碎片时会从 Model 里取出同名变量 msg 来生成单行 <tr>
        model.addAttribute("msg", updated);
        return "visitors/visitor-row :: row";
    }

    /**
     * 【作用】传统表单审核回退分支：普通 POST 表单提交后调用下游 PATCH 接口，并按 PRG 模式重定向回列表页。
     */
    // 【注解】@PostMapping：处理未携带 HX-Request 请求头的普通表单审核提交，执行 PRG 重定向防重复提交。
    @PostMapping("/{id}/approve")
    public String approveMessage(
            // 【注解】@PathVariable：告诉 Spring MVC 从普通表单提交网址 `/admin/visitors/{id}/approve` 中抠出待审核访客留言的主键 ID 传给下游服务。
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

    /**
     * 【作用】HTMX 局部无刷新删除分支：删除成功后返回 {@code 200 OK} 空响应体，由前端 HTMX 自动移除目标 {@code <tr>} 节点。
     */
    // 【注解】@PostMapping：通过 headers = "HX-Request=true" 精准匹配 HTMX 发来的删除留言请求，与下面传统表单删除方法分流互不冲突。
    @PostMapping(value = "/{id}/delete", headers = "HX-Request=true")
    // 【注解】@ResponseBody：告诉 Spring MVC 直接把下面返回的 HTTP 状态码和空响应体发回浏览器，不要再交给 Thymeleaf 去找 HTML 模板。
    @ResponseBody
    public ResponseEntity<Void> deleteMessageHtmx(
            // 【注解】@PathVariable：让 Spring MVC 从 HTMX 请求网址 `/admin/visitors/{id}/delete` 的占位符中提取待删除访客留言的主键 ID。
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
     * 【作用】传统表单删除回退分支：普通表单提交删除后写入 Flash 提示并 PRG 重定向回访客留言列表页。
     */
    // 【注解】@PostMapping：专门接收未携带 HX-Request 请求头的普通 HTML 表单删除提交，调用下游删掉留言后重定向回列表页刷新视图。
    @PostMapping("/{id}/delete")
    public String deleteMessage(
            // 【注解】@PathVariable：告诉 Spring MVC 从表单提交路径 `/admin/visitors/{id}/delete` 中提取待删除访客留言的数字主键并传入方法。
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
