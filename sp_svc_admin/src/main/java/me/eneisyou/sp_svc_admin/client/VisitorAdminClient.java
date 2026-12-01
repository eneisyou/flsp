package me.eneisyou.sp_svc_admin.client;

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
 * 【L1 文件定位】访客服务管理端声明式 HTTP 客户端（含 {@code @PatchExchange} 审核状态变更）
 * <p>
 * - 上下游联动：
 *   * 底层依赖 {@code AdminHttpClientConfig} 注入的 {@code JdkClientHttpRequestFactory} 才可正常发送 HTTP {@code PATCH}；
 *   * 远端目标：{@code sp_svc_visitor/.../VisitorController}。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端前缀注解，指向访客微服务的 "/api/v1/visitor" 路由前缀
//   - [联动] 由 AdminHttpClientConfig 注入 JdkClientHttpRequestFactory 才能支持下方 @PatchExchange。
@HttpExchange("/api/v1/visitor")
public interface VisitorAdminClient {

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/visitor/messages/all 拉取含未审核项的全量留言列表
    @GetExchange("/messages/all")
    ApiResponse<List<VisitorMessageDto>> listAllMessages();

    /** 【作用】发送 HTTP PATCH 局部更新指定留言为已审核状态 */
    // 【注解】@PatchExchange：声明发送 HTTP PATCH /api/v1/visitor/messages/{id}/approve（局部状态变更）
    //   - [必避坑] 传统 JDK HttpURLConnection 不支持 PATCH 动词，因此 AdminHttpClientConfig 必须显式配置 JdkClientHttpRequestFactory！
    @PatchExchange("/messages/{id}/approve")
    ApiResponse<VisitorMessageDto> approveMessage(
            // 【注解】@PathVariable：将形参 id 替换进 URL 模板 {id} 定位待审核留言
            @PathVariable("id") Long id);

    // 【注解】@DeleteExchange：声明发送 HTTP DELETE /api/v1/visitor/messages/{id} 删除指定留言
    @DeleteExchange("/messages/{id}")
    ApiResponse<Void> deleteMessage(
            // 【注解】@PathVariable：将形参 id 替换进 URL 模板 {id} 定位待删除留言
            @PathVariable("id") Long id);

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/visitor/stats 拉取各项目点赞与浏览统计供控制台总览聚合
    @GetExchange("/stats")
    ApiResponse<List<ProjectLikeStatsDto>> listStats();
}
