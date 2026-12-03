package me.eneisyou.sp_svc_admin_vendor.client;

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
 * - 职责：封装后台对 {@code sp_svc_visitor}（默认端口 8082）的全部读取、留言审核通过与删除操作。
 * - 上下游联动：
 *   * 代理装配：由 {@link me.eneisyou.sp_svc_admin_vendor.config.AdminHttpClientConfig#visitorAdminClient} 显式配备 {@code JdkClientHttpRequestFactory}，
 *     这样发送 HTTP {@code PATCH} 动词时才不会触发传统 {@code HttpURLConnection} 的协议异常；
 *   * 控制器调用：由 {@link me.eneisyou.sp_svc_admin_vendor.controller.VisitorAdminController} 响应 HTMX 局部刷新或传统表单提交。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端根路径注解，统一指向下游访客服务的 "/api/v1/visitor" 接口前缀。
@HttpExchange("/api/v1/visitor")
public interface VisitorAdminClient {

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/visitor/messages/all，拉取包含未审核项在内的全量访客留言与面试邀约列表。
    @GetExchange("/messages/all")
    ApiResponse<List<VisitorMessageDto>> listAllMessages();

    // 【注解】@PatchExchange：声明发送 HTTP PATCH /api/v1/visitor/messages/{id}/approve，仅局部修改单条留言的审核通过状态；
    // 传统 JDK HttpURLConnection 不支持 PATCH 动词，因此必须配合 AdminHttpClientConfig 中的 JdkClientHttpRequestFactory 使用。
    @PatchExchange("/messages/{id}/approve")
    ApiResponse<VisitorMessageDto> approveMessage(
            // 【注解】@PathVariable：将形参 id 填充到路径模板 {id} 中，定位需要审核通过的目标留言记录。
            @PathVariable("id") Long id);

    // 【注解】@DeleteExchange：声明发送 HTTP DELETE /api/v1/visitor/messages/{id}，永久删除指定主键的访客留言记录。
    @DeleteExchange("/messages/{id}")
    ApiResponse<Void> deleteMessage(
            // 【注解】@PathVariable：将形参 id 填充到路径模板 {id} 中，定位需要删除的目标留言记录。
            @PathVariable("id") Long id);

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/visitor/stats，拉取各作品的累计点赞数与浏览量供控制台总览页聚合展示。
    @GetExchange("/stats")
    ApiResponse<List<ProjectLikeStatsDto>> listStats();
}
