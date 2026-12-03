package me.eneisyou.sp_svc_twin_r4j.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_r4j.dto.TwinVisitorInviteRequest;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * 【L1 文件定位】访客微服务声明式 HTTP 客户端接口（供数字分身代面试官发起正式面试邀约）
 * <p>
 * - 职责：将数字分身对话中识别出的面试邀约请求，通过标准化 REST POST 接口可靠投递到下游访客微服务持久化并触发异步通知事件。
 * - 幂等性架构提醒：由于本接口执行的是创建数据库记录的非幂等写操作，因此刻意不对其叠加无条件自动重试，避免在“下游已入库但回包超时”的边界场景下产生重复邀约。
 * - 上下游引用：
 *   * 动态代理装配方：{@link me.eneisyou.sp_svc_twin_r4j.config.TwinHttpClientConfig#visitorHttpClient}；
 *   * 业务调用方：{@link me.eneisyou.sp_svc_twin_r4j.service.TwinChatService} 与 {@link me.eneisyou.sp_svc_twin_r4j.ai.TwinResumeAiTools}；
 *   * 远端目标端点：访客微服务对外暴露的 {@code POST /api/v1/visitor/messages} 接口。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端类级路径前缀注解，将本接口所有远程调用统一锚定在下游访客微服务的 "/api/v1/visitor" 路由前缀下。
@HttpExchange("/api/v1/visitor")
public interface VisitorHttpClient {

    /**
     * 【作用】将 {@link TwinVisitorInviteRequest} 序列化为 JSON 发送给访客微服务入库，并返回已持久化的访客留言契约对象。
     */
    // 【注解】@PostExchange：声明式 HTTP POST 请求方法注解，指示代理向 "/api/v1/visitor/messages" 发起写请求以登记一条新的面试邀约记录。
    @PostExchange("/messages")
    ApiResponse<VisitorMessageDto> submitMessage(
            // 【注解】@RequestBody：指示 RestClient 在发送 HTTP POST 请求前，使用 Jackson 3 将本不可变 Record 入参完整序列化为 application/json 请求体。
            @RequestBody TwinVisitorInviteRequest request
    );
}
