package me.eneisyou.sp_svc_twin_r4j.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_r4j.dto.TwinVisitorInviteRequest;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * 【文件定位】访客微服务声明式 HTTP 客户端接口（sp_svc_twin_r4j/.../client/VisitorHttpClient.java）
 * <p>
 * - 所属层级：后端远程调用层（client/）。
 * - 【作用与原理】
 *   当面试官在和数字分身对话时提出约谈意向，本接口负责把组装好的 {@link TwinVisitorInviteRequest} 以 HTTP POST
 *   发送给下游访客微服务保存进数据库，并触发访客服务的后续通知流程。
 * - 【依赖来源】
 *   本接口的具体动态代理实例是在 {@link me.eneisyou.sp_svc_twin_r4j.config.TwinHttpClientConfig#visitorHttpClient}
 *   中通过 {@code @Bean} 创建并注册到 Spring 容器的，随后被注入到 {@code TwinChatService} 和 {@code TwinResumeAiTools}。
 * - 【避坑提醒】
 *   新增面试邀约是非幂等的写操作——如果下游其实已经保存成功但网络回包超时，此时若无条件自动重试就会在数据库里制造重复邀约！
 *   因此这里刻意不给本接口加自动重试，失败时在业务层温和提示面试官直接发邮件联系。
 * - 【调用链路】
 *   {@code TwinChatService} / {@code TwinResumeAiTools} → 本接口动态代理 → HTTP {@code POST {visitorUrl}/api/v1/visitor/messages} →
 *   {@code sp_svc_visitor_jpa}（8082）或 {@code sp_svc_visitor_mybatis}（8182）。
 */
// 【注解】@HttpExchange("/api/v1/visitor")（来自 Spring Framework 7）：把本接口的所有远程方法统一挂在下游访客微服务的 `/api/v1/visitor` 路径下。
@HttpExchange("/api/v1/visitor")
public interface VisitorHttpClient {

    /**
     * 【作用与原理】把 {@link TwinVisitorInviteRequest} 序列化为 JSON 发送到访客服务保存，并接收保存后的 {@link VisitorMessageDto}。
     */
    // 【注解】@PostExchange("/messages")（来自 Spring Framework 7）：声明该方法发送 HTTP POST 请求到 `/api/v1/visitor/messages`。
    @PostExchange("/messages")
    ApiResponse<VisitorMessageDto> submitMessage(
            // 【注解】@RequestBody（来自 Spring Web）：告诉 `RestClient` 用 Jackson 3 把这个 Java 25 record 转成 JSON 放进请求体里发送。
            @RequestBody TwinVisitorInviteRequest request
    );
}
