package me.eneisyou.sp_svc_visitor_jpa.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_lib_config.messaging.CloudEventPushDecoder;
import me.eneisyou.sp_lib_config.messaging.EventPushGuard;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 【文件定位】Serverless 访客邀约事件 HTTP Push 接收端点（sp_svc_visitor_jpa/.../event/VisitorEventPushController.java）
 * <p>
 * - 所属层级：访客互动微服务（纯 JPA 版）-> Serverless 入站事件消费层（event/）。
 * - 【作用与原理】
 *   在谷歌云 Cloud Run 与阿里云函数计算 FC 3.0（Custom Container）缩容到 0 的 Serverless 运行模式下，传统后台常驻 TCP 消费者无法在 0 实例时拉取消息；
 *   因此改为暴露标准内部 HTTP Push 端点 {@code POST /internal/events/visitor-invite}：
 *   <ol>
 *     <li>谷歌云 Pub/Sub Push 订阅或阿里云 EventBridge HTTP Target 收到事件后主动 POST 本接口，毫秒级唤醒缩容到 0 的原生容器；</li>
 *     <li>先经 {@link EventPushGuard#verifyToken} 拦截伪造公网请求（未通过返回 HTTP 401）；</li>
 *     <li>再经 {@link CloudEventPushDecoder#decode} 透明解码 GCP Base64、阿里云 EventBridge 或本地 CloudEvents 信封；</li>
 *     <li>通过 {@link EventPushGuard#tryAcquireIdempotency} 按 {@code event.id()} 幂等防重（应对云端 At-Least-Once 至少一次投递）；</li>
 *     <li>返回 HTTP {@code 200 OK} 即向云端平台 ACK 确认消费成功；若内部发生未预期系统异常（HTTP 500），云端平台会自动指数退避重试并转入云端死信队列（DLQ）。</li>
 *   </ol>
 * - 【依赖来源】
 *   {@code pushDecoder} 与 {@code pushGuard} 均由公共自动配置库 {@code sp_lib_config/.../CloudMessagingAutoConfiguration} 自动装配注入。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志记录器 `log`，打印云端推送过来的事件详情与幂等去重结果。
@Slf4j
// 【注解】@RestController（来自 Spring MVC）：声明内部 JSON HTTP Push 接收控制器，返回值与异常统一走 `ApiResponse`。
@RestController
// 【注解】@RequestMapping("/internal/events")（来自 Spring MVC）：把内部云端事件回调路径与对外公开 `/api/v1/**` 接口严格隔离，方便在网关和 CORS 策略里独立管控。
@RequestMapping("/internal/events")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：自动注入公共解码器与鉴权幂等守卫。
@RequiredArgsConstructor
public class VisitorEventPushController {

    private final CloudEventPushDecoder pushDecoder;
    private final EventPushGuard pushGuard;

    // =========================================================================
    // 【分区】访客留言与邀约 HTTP Push 回调接口（兼容 GCP Pub/Sub Push 与阿里云 EventBridge）
    // =========================================================================

    /**
     * 【作用与原理】接收来自 GCP Pub/Sub Push、阿里云 EventBridge HTTP Target 或本地直推的访客邀约事件并执行幂等通知处理。
     */
    // 【注解】@PostMapping("/visitor-invite")（来自 Spring MVC）：映射云端事件推送的目标路径，返回 HTTP 200 代表向云端确认 ACK。
    @PostMapping("/visitor-invite")
    public ApiResponse<Map<String, Object>> handleVisitorInvitePush(
            // 【注解】@RequestHeader（来自 Spring MVC）：读取阿里云 EventBridge 自定义请求头或本地直推携带的 `X-Event-Token`。
            @RequestHeader(value = EventPushGuard.TOKEN_HEADER, required = false) String headerToken,
            // 【注解】@RequestParam（来自 Spring MVC）：兼容 GCP Pub/Sub Push URL 查询参数 `?token=...` 鉴权方式。
            @RequestParam(value = "token", required = false) String queryToken,
            // 【注解】@RequestBody（来自 Spring MVC）：读取原始 JSON 请求体文本交给多云解码器自动识别协议格式。
            @RequestBody String rawPayload
    ) {
        pushGuard.verifyToken(headerToken, queryToken);
        CloudEventEnvelope event = pushDecoder.decode(rawPayload);

        if (!pushGuard.tryAcquireIdempotency(event.id())) {
            log.info("[VisitorPush][JPA] 检测到重复投递事件，幂等跳过直接 ACK id={} type={}", event.id(), event.type());
            return ApiResponse.ok(Map.of(
                    "status", "DUPLICATE_IGNORED",
                    "event_id", event.id(),
                    "event_type", event.type()
            ), event.traceId());
        }

        log.info("[VisitorPush][JPA] 已成功接收并处理访客邀约 CloudEvent id={} source={} type={} traceId={} data={}",
                event.id(), event.source(), event.type(), event.traceId(), event.data());
        return ApiResponse.ok(Map.of(
                "status", "PROCESSED",
                "event_id", event.id(),
                "event_type", event.type()
        ), event.traceId());
    }
}
