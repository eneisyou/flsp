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
 * 【文件定位】访客服务管理端声明式 HTTP 客户端接口（sp_svc_admin_vanilla/.../client/VisitorAdminClient.java）
 * <p>
 * - 所属层级：后端远程调用层（client/）。
 * - 【作用与原理】
 *   声明管理后台调用下游 {@code sp_svc_visitor}（默认端口 8082）所需的全部接口，覆盖全量留言读取（含未审核记录）、
 *   审核公开（HTTP PATCH）、永久删除（HTTP DELETE）以及项目点赞与浏览量统计读取。
 * - 【依赖来源】
 *   由 {@link me.eneisyou.sp_svc_admin_vanilla.config.AdminHttpClientConfig#visitorAdminClient(String)}
 *   通过配置了 {@code JdkClientHttpRequestFactory} 的 {@code RestClient} 创建动态代理 Bean 并注册进 Spring 容器。
 * - 【调用链路】
 *   <ul>
 *     <li>只读查询（{@code listAllMessages}、{@code listStats}）：经由 {@link me.eneisyou.sp_svc_admin_vanilla.service.AdminGatewayService} 叠加 Spring 7 {@code @Retryable} 自动重试；</li>
 *     <li>审核与删除操作（{@code approveMessage}、{@code deleteMessage}）：由 {@link me.eneisyou.sp_svc_admin_vanilla.controller.VisitorAdminController} 直接调用，同时服务原生 {@code fetch()} 异步请求与无 JS 传统表单提交。</li>
 *   </ul>
 * - 【避坑提醒】
 *   下方的 {@code @PatchExchange} 会发出标准 HTTP {@code PATCH} 请求；JDK 旧版 {@code HttpURLConnection} 不认识 {@code PATCH} 动词会直接抛出协议异常，
 *   因此必须在 {@code AdminHttpClientConfig} 中显式为 {@code RestClient} 装配 {@code JdkClientHttpRequestFactory}（基于 JDK 11+ {@code java.net.http.HttpClient}）。
 */
// 【注解】@HttpExchange("/api/v1/visitor")（来自 Spring Framework Web）：声明式 HTTP 客户端根路径注解，
//   为本接口的所有远程调用方法统一添加 "/api/v1/visitor" 路径前缀。
@HttpExchange("/api/v1/visitor")
public interface VisitorAdminClient {

    // =========================================================================
    // 【分区】一、访客留言审核与管理接口
    // =========================================================================

    /**
     * 【作用与原理】拉取包含“待审核”和“已公开”在内的全量访客留言及面试邀约列表，供后台审核页与总览页统计使用。
     */
    // 【注解】@GetExchange("/messages/all")（来自 Spring Framework Web）：声明向下游发送 HTTP GET /api/v1/visitor/messages/all 管理端全量查询请求。
    @GetExchange("/messages/all")
    ApiResponse<List<VisitorMessageDto>> listAllMessages();

    /**
     * 【作用与原理】把指定主键的访客留言状态局部更新为“已审核公开”，让前台 Flutter 展示端可以看到该留言。
     */
    // 【注解】@PatchExchange("/messages/{id}/approve")（来自 Spring Framework Web）：声明向下游发送 HTTP PATCH /api/v1/visitor/messages/{id}/approve 局部更新请求。
    @PatchExchange("/messages/{id}/approve")
    ApiResponse<VisitorMessageDto> approveMessage(
            // 【注解】@PathVariable("id")（来自 Spring Framework Web）：把形参 id 的数值填入路径模板 {id} 中，定位需要审核通过的留言记录。
            @PathVariable("id") Long id);

    /**
     * 【作用与原理】永久删除下游访客服务中指定主键的留言或面试邀约记录。
     */
    // 【注解】@DeleteExchange("/messages/{id}")（来自 Spring Framework Web）：声明向下游发送 HTTP DELETE /api/v1/visitor/messages/{id} 删除请求。
    @DeleteExchange("/messages/{id}")
    ApiResponse<Void> deleteMessage(
            // 【注解】@PathVariable("id")（来自 Spring Framework Web）：把形参 id 的数值填入路径模板 {id} 中，定位需要删除的留言记录。
            @PathVariable("id") Long id);

    // =========================================================================
    // 【分区】二、作品集互动统计读取接口
    // =========================================================================

    /**
     * 【作用与原理】拉取全部项目的累计点赞与浏览统计列表，供后台总览仪表盘汇总“作品累计获赞”指标卡片。
     */
    // 【注解】@GetExchange("/stats")（来自 Spring Framework Web）：声明向下游发送 HTTP GET /api/v1/visitor/stats 统计查询请求。
    @GetExchange("/stats")
    ApiResponse<List<ProjectLikeStatsDto>> listStats();
}
