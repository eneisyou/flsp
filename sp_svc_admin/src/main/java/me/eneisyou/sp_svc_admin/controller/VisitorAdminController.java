package me.eneisyou.sp_svc_admin.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin.client.VisitorAdminClient;
import me.eneisyou.sp_svc_admin.service.AdminGatewayService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * 【L1 文件定位】访客留言与面试邀约审核 SSR 控制器（{@code /admin/visitors}）
 * <p>
 * - 上下游联动：
 *   * 视图模板：{@code templates/visitors/list.html}；
 *   * 读操作：经 {@link AdminGatewayService#fetchAllMessages()}（含 Spring 7 {@code @Retryable}）；
 *   * 审核/删除写操作：经 {@link VisitorAdminClient} 发送 {@code PATCH /approve} 与 {@code DELETE} 到 {@code sp_svc_visitor}。
 */
// 【注解】@Slf4j：Lombok 日志注解，记录加载/审核/删除访客留言时的下游通信异常
@Slf4j
// 【注解】@Controller：Thymeleaf SSR 视图控制器，渲染 templates/visitors/list.html 并使用 PRG 重定向
@Controller
// 【注解】@RequestMapping：绑定访客审核模块统一路由前缀 "/admin/visitors"
@RequestMapping("/admin/visitors")
// 【注解】@RequiredArgsConstructor：Lombok 自动生成构造器注入只读网关与写客户端
@RequiredArgsConstructor
public class VisitorAdminController {

    private final AdminGatewayService gatewayService;
    private final VisitorAdminClient visitorAdminClient;

    // 【注解】@GetMapping：映射 HTTP GET /admin/visitors，加载全量留言（含未审核项）渲染审核表格页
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
            log.warn("[VisitorAdmin] 加载访客留言失败: {}", ex.getMessage());
            model.addAttribute("messages", List.of());
            model.addAttribute("serviceOnline", false);
            model.addAttribute("errorMessage", "sp_svc_visitor 服务暂不可达，无法加载访客留言。");
        }
        return "visitors/list";
    }

    // 【注解】@PostMapping：映射 HTTP POST /admin/visitors/{id}/approve，接收审核按钮表单后转调下游 PATCH 接口并 PRG 重定向
    @PostMapping("/{id}/approve")
    public String approveMessage(
            // 【注解】@PathVariable：从路径占位符 {id} 提取待审核留言主键
            @PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            visitorAdminClient.approveMessage(id);
            redirectAttributes.addFlashAttribute("successMessage", "留言 #" + id + " 已审核通过并公开展示。");
        } catch (Exception ex) {
            log.warn("[VisitorAdmin] 审核留言失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "审核操作失败：" + ex.getMessage());
        }
        return "redirect:/admin/visitors";
    }

    // 【注解】@PostMapping：映射 HTTP POST /admin/visitors/{id}/delete，以带 CSRF 的安全表单请求触发下游 DELETE 删除
    @PostMapping("/{id}/delete")
    public String deleteMessage(
            // 【注解】@PathVariable：从路径占位符 {id} 提取待删除留言主键
            @PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            visitorAdminClient.deleteMessage(id);
            redirectAttributes.addFlashAttribute("successMessage", "留言 #" + id + " 已删除。");
        } catch (Exception ex) {
            log.warn("[VisitorAdmin] 删除留言失败 id={}: {}", id, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "删除留言失败：" + ex.getMessage());
        }
        return "redirect:/admin/visitors";
    }
}
