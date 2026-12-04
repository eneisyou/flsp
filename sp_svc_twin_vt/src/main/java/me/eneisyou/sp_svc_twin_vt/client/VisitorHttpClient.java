package me.eneisyou.sp_svc_twin_vt.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_vt.dto.TwinVisitorInviteRequest;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * 【文件定位】访客微服务声明式 HTTP 客户端接口（sp_svc_twin_vt/.../client/VisitorHttpClient.java）
 * <p>
 * - 所属层级：后端跨服务客户端层（client/）。
 * - 【作用与原理】
 *   当数字分身识别到面试官的约谈或面试意向时，负责把组装好的 {@link TwinVisitorInviteRequest} 以 HTTP POST JSON
 *   形式发送到下游访客微服务保存，并返回创建后的留言对象。
 * - 【规则级别】[架构取舍] 写入留言属于非幂等写操作，因此本接口刻意不加自动重试注解，防止网络超时但下游已保存成功时重试出重复记录；
 *   调用失败时由上层 {@code TwinChatService} 直接转为温和的邮箱直连指引。
 * - 【依赖来源】
 *   本文件只定义接口，运行时的动态代理对象由 {@link me.eneisyou.sp_svc_twin_vt.config.TwinHttpClientConfig#visitorHttpClient}
 *   通过 {@code HttpServiceProxyFactory} 创建并注册为 Spring 单例 Bean。
 * - 【调用链路】
 *   {@link me.eneisyou.sp_svc_twin_vt.service.TwinChatService} 或 {@link me.eneisyou.sp_svc_twin_vt.ai.TwinResumeAiTools} →
 *   本接口代理 → 下游访客微服务 {@code POST /api/v1/visitor/messages}。
 */
// 【注解】@HttpExchange（来自 Spring Web）：声明式 HTTP 客户端类级路径前缀注解，
//   为本接口下所有方法统一拼上下游访客微服务的 `/api/v1/visitor` 路径前缀。
@HttpExchange("/api/v1/visitor")
public interface VisitorHttpClient {

    /**
     * 【作用与原理】把不可变面试邀约请求对象序列化成 JSON 发往访客微服务保存，并反序列化返回已入库的访客留言详情。
     */
    // 【注解】@PostExchange（来自 Spring Web）：声明该方法对应 `HTTP POST /api/v1/visitor/messages` 写请求。
    @PostExchange("/messages")
    ApiResponse<VisitorMessageDto> submitMessage(
            // 【注解】@RequestBody（来自 Spring Web）：指示底层 `RestClient` 用 Jackson 3 把参数对象序列化成 `application/json` 请求体发送。
            @RequestBody TwinVisitorInviteRequest request
    );
}
