package me.eneisyou.sp_svc_twin_vt.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_vt.dto.TwinVisitorInviteRequest;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * 【L1 文件定位】访客微服务声明式 HTTP 客户端接口（供虚拟线程路线数字分身代发面试邀约）
 * <p>
 * - 职责：当对话编排服务或 Spring AI 函数工具识别出面试官的约谈意向时，将 {@link TwinVisitorInviteRequest} 投递到下游访客微服务持久化。
 * - 幂等性架构规范：创建留言记录属于非幂等写操作，因此本接口不叠加自动重试，失败时在业务层直接转为温和的邮箱联系指引，杜绝重复建单。
 * - 上下游引用：
 *   * 代理装配方：{@link me.eneisyou.sp_svc_twin_vt.config.TwinHttpClientConfig#visitorHttpClient}；
 *   * 业务调用方：{@link me.eneisyou.sp_svc_twin_vt.service.TwinChatService} 与 {@link me.eneisyou.sp_svc_twin_vt.ai.TwinResumeAiTools}；
 *   * 远端目标端点：访客微服务对外暴露的 {@code POST /api/v1/visitor/messages} 接口。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端类级前缀注解，将本接口所有方法统一路由至下游访客微服务的 "/api/v1/visitor" 路径下。
@HttpExchange("/api/v1/visitor")
public interface VisitorHttpClient {

    /**
     * 【作用】将不可变邀约请求对象序列化为 JSON 发送给访客微服务入库，并返回已生成的持久化访客留言对象。
     */
    // 【注解】@PostExchange：声明式 HTTP POST 方法注解，指示 RestClient 代理向 "/api/v1/visitor/messages" 发起写请求创建面试邀约。
    @PostExchange("/messages")
    ApiResponse<VisitorMessageDto> submitMessage(
            // 【注解】@RequestBody：指示底层 RestClient 使用 Spring Boot 4 默认的 Jackson 3 将本入参完整序列化为 application/json 请求体。
            @RequestBody TwinVisitorInviteRequest request
    );
}
