package me.eneisyou.sp_svc_twin.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin.dto.TwinVisitorInviteRequest;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * 【L1 文件定位】访客微服务声明式 HTTP 客户端接口（供数字分身代面试官提交邀约）
 * <p>
 * - 上下游联动：
 *   * 代理实例化：{@link me.eneisyou.sp_svc_twin.config.TwinHttpClientConfig#visitorHttpClient}；
 *   * 目标端点：{@code sp_svc_visitor/.../VisitorController#submitMessage}（{@code POST /api/v1/visitor/messages}）。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端前缀注解，统一指向访客微服务的 "/api/v1/visitor" 路由前缀
//   - [联动] 代理 Bean 由 TwinHttpClientConfig#visitorHttpClient 基于 RestClient 装配，baseUrl 来自 VISITOR_SERVICE_URL。
@HttpExchange("/api/v1/visitor")
public interface VisitorHttpClient {

    /**
     * 【作用】通过 HTTP POST 将 {@link TwinVisitorInviteRequest} 序列化为 JSON 发送给访客微服务入库并触发异步事件。
     */
    // 【注解】@PostExchange：声明式 HTTP POST 方法注解，调用下游 POST /api/v1/visitor/messages 创建面试邀约记录
    @PostExchange("/messages")
    ApiResponse<VisitorMessageDto> submitMessage(
            // 【注解】@RequestBody：指示 RestClient 将入参 Java Record 序列化为 application/json 请求体发送给下游服务
            @RequestBody TwinVisitorInviteRequest request);
}
