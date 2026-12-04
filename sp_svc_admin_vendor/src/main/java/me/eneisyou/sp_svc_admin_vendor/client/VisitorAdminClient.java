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
 * 【文件定位】访客服务管理端声明式 HTTP 客户端接口（sp_svc_admin_vendor/.../client/VisitorAdminClient.java）
 * <p>
 * - 所属层级：后端远程调用客户端层（client/）。
 * - 【作用与原理】
 *   集中声明后台对 {@code sp_svc_visitor}（默认端口 8082）的全部读取、留言审核通过（PATCH）和删除（DELETE）请求。
 * - 【依赖来源】
 *   本接口的运行期代理对象由
 *   {@link me.eneisyou.sp_svc_admin_vendor.config.AdminHttpClientConfig#visitorAdminClient(String)} 创建并注册进 Spring 容器。
 *   创建时显式指定了 {@code JdkClientHttpRequestFactory}，使下面的 {@code @PatchExchange} 能够稳定发送标准 HTTP {@code PATCH} 请求。
 * - 【调用链路】
 *   <ul>
 *     <li>只读查询（{@code listAllMessages}、{@code listStats}）由 {@link me.eneisyou.sp_svc_admin_vendor.service.AdminGatewayService} 加上 {@code @Retryable} 重试后调用；</li>
 *     <li>审核与删除操作（{@code approveMessage}、{@code deleteMessage}）由 {@link me.eneisyou.sp_svc_admin_vendor.controller.VisitorAdminController} 直接调用，服务于 HTMX 局部更新和传统表单提交两条路径。</li>
 *   </ul>
 */
// 【注解】@HttpExchange（来自 Spring Framework Web Service）：声明本接口为声明式 HTTP 客户端，所有方法统一使用 "/api/v1/visitor" 路径前缀。
@HttpExchange("/api/v1/visitor")
public interface VisitorAdminClient {

    // =========================================================================
    // 【分区】一、访客留言查询、审核通过与删除接口
    // =========================================================================

    /**
     * 【作用与原理】向访客服务发送 {@code GET /api/v1/visitor/messages/all}，拉取包含待审核和已公开状态的全部留言与面试邀约。
     */
    // 【注解】@GetExchange（来自 Spring Framework）：声明该方法发送 HTTP GET 请求到 "/api/v1/visitor/messages/all"。
    @GetExchange("/messages/all")
    ApiResponse<List<VisitorMessageDto>> listAllMessages();

    /**
     * 【作用与原理】向访客服务发送 {@code PATCH /api/v1/visitor/messages/{id}/approve}，只把单条留言的审核状态改为已通过，并返回更新后的留言详情。
     * 【避坑提醒】传统 JDK 的 {@code HttpURLConnection} 不支持 {@code PATCH} 方法，必须配合 {@code AdminHttpClientConfig} 里的 {@code JdkClientHttpRequestFactory} 使用。
     */
    // 【注解】@PatchExchange（来自 Spring Framework）：声明该方法发送 HTTP PATCH 请求到 "/api/v1/visitor/messages/{id}/approve"。
    @PatchExchange("/messages/{id}/approve")
    ApiResponse<VisitorMessageDto> approveMessage(
            // 【注解】@PathVariable（来自 Spring Web）：把参数 id 填入路径模板中的 {id} 占位符，指明要审核通过的留言主键。
            @PathVariable("id") Long id);

    /**
     * 【作用与原理】向访客服务发送 {@code DELETE /api/v1/visitor/messages/{id}}，永久删除指定主键的访客留言。
     */
    // 【注解】@DeleteExchange（来自 Spring Framework）：声明该方法发送 HTTP DELETE 请求到 "/api/v1/visitor/messages/{id}"。
    @DeleteExchange("/messages/{id}")
    ApiResponse<Void> deleteMessage(
            // 【注解】@PathVariable（来自 Spring Web）：把参数 id 填入路径模板中的 {id} 占位符，指明要删除的留言主键。
            @PathVariable("id") Long id);

    // =========================================================================
    // 【分区】二、作品互动点赞与浏览统计查询接口
    // =========================================================================

    /**
     * 【作用与原理】向访客服务发送 {@code GET /api/v1/visitor/stats}，拉取各作品的累计点赞数和浏览量，供控制台首页汇总展示。
     */
    // 【注解】@GetExchange（来自 Spring Framework）：声明该方法发送 HTTP GET 请求到 "/api/v1/visitor/stats"。
    @GetExchange("/stats")
    ApiResponse<List<ProjectLikeStatsDto>> listStats();
}
