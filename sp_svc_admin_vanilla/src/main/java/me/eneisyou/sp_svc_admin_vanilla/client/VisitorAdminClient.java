package me.eneisyou.sp_svc_admin_vanilla.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PatchExchange;

import java.util.List;

/**
 * 【L1 文件定位】访客服务管理端声明式 HTTP 客户端（覆盖 GET / PATCH / DELETE 审核与统计接口）
 * <p>
 * - 职责：封装后台对 {@code sp_svc_visitor}（默认端口 8082）的全量留言读取、审核公开、删除与点赞统计拉取。
 * - 上下游联动：
 *   * 依赖 {@link me.eneisyou.sp_svc_admin_vanilla.config.AdminHttpClientConfig} 注入 {@code JdkClientHttpRequestFactory} 以原生支持 HTTP PATCH；
 *   * 由 {@link me.eneisyou.sp_svc_admin_vanilla.controller.VisitorAdminController} 响应浏览器原生 {@code fetch()} 或传统表单提交。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端根路径注解，统一指向访客微服务的 "/api/v1/visitor" 路由前缀。
@HttpExchange("/api/v1/visitor")
public interface VisitorAdminClient {

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/visitor/messages/all，获取含未审核项在内的全量访客留言列表。
    @GetExchange("/messages/all")
    ApiResponse<List<VisitorMessageDto>> listAllMessages();

    // 【注解】@PatchExchange：声明发送 HTTP PATCH /api/v1/visitor/messages/{id}/approve，局部更新留言审核状态为已公开；
    // 需依赖现代 JdkClientHttpRequestFactory 才能避免传统 HttpURLConnection 不支持 PATCH 动词的协议异常。
    @PatchExchange("/messages/{id}/approve")
    ApiResponse<VisitorMessageDto> approveMessage(
            // 【注解】@PathVariable：将形参 id 替换进 URL 模板 {id} 定位待审核留言。
            @PathVariable("id") Long id);

    // 【注解】@DeleteExchange：声明发送 HTTP DELETE /api/v1/visitor/messages/{id}，永久删除指定留言记录。
    @DeleteExchange("/messages/{id}")
    ApiResponse<Void> deleteMessage(
            // 【注解】@PathVariable：将形参 id 替换进 URL 模板 {id} 定位待删除留言。
            @PathVariable("id") Long id);

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/visitor/stats，拉取各项目点赞与浏览量统计供控制台总览聚合。
    @GetExchange("/stats")
    ApiResponse<List<ProjectLikeStatsDto>> listStats();
}
