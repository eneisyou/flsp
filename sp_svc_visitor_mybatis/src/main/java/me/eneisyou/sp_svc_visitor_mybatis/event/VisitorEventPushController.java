package me.eneisyou.sp_svc_visitor_mybatis.event;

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
 * 【文件定位】Serverless 访客邀约事件 HTTP Push 接收端点（sp_svc_visitor_mybatis/.../event/VisitorEventPushController.java）
 * <p>
 * - 所属层级：访客互动微服务（纯 MyBatis 4.0.1 版）-> Serverless 入站事件消费层（event/）。
 * - 【作用与原理】
 *   与 {@code sp_svc_visitor_jpa} 保持完全对称的 Serverless HTTP Push 消费入口 {@code POST /internal/events/visitor-invite}，
 *   统一支持谷歌云 Pub/Sub Push、阿里云 EventBridge HTTP Target 与本地直推回调，并由公共库 {@code sp_lib_config} 提供
 *   令牌鉴权（401）、双云信封解码与 {@code eventId} 幂等去重；返回 HTTP 200 即向云端 ACK，抛出系统异常（500）即触发云端重试与死信队列。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志记录器 `log`，输出云端事件处理与幂等去重日志。
@Slf4j
// 【注解】@RestController（来自 Spring MVC）：声明内部 JSON HTTP Push 接收控制器。
@RestController
// 【注解】@RequestMapping("/internal/events")（来自 Spring MVC）：统一隔离内部云端推送路径。
@RequestMapping("/internal/events")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：自动注入公共解码器与鉴权幂等守卫。
@RequiredArgsConstructor
public class VisitorEventPushController {

    private final CloudEventPushDecoder pushDecoder;
    private final EventPushGuard pushGuard;

    // =========================================================================
    // 【分区】访客留言与邀约 HTTP Push 回调接口
    // =========================================================================

    /**
     * 【作用与原理】接收多云 HTTP Push 推送的访客邀约事件并执行幂等消费处理。
     */
    // 【注解】@PostMapping("/visitor-invite")（来自 Spring MVC）：映射云端推送回调端点。
    @PostMapping("/visitor-invite")
    public ApiResponse<Map<String, Object>> handleVisitorInvitePush(
            @RequestHeader(value = EventPushGuard.TOKEN_HEADER, required = false) String headerToken,
            @RequestParam(value = "token", required = false) String queryToken,
            @RequestBody String rawPayload
    ) {
        pushGuard.verifyToken(headerToken, queryToken);
        CloudEventEnvelope event = pushDecoder.decode(rawPayload);

        if (!pushGuard.tryAcquireIdempotency(event.id())) {
            log.info("[VisitorPush][MyBatis] 检测到重复投递事件，幂等跳过直接 ACK id={} type={}", event.id(), event.type());
            return ApiResponse.ok(Map.of(
                    "status", "DUPLICATE_IGNORED",
                    "event_id", event.id(),
                    "event_type", event.type()
            ), event.traceId());
        }

        log.info("[VisitorPush][MyBatis] 已成功接收并处理访客邀约 CloudEvent id={} source={} type={} traceId={} data={}",
                event.id(), event.source(), event.type(), event.traceId(), event.data());
        return ApiResponse.ok(Map.of(
                "status", "PROCESSED",
                "event_id", event.id(),
                "event_type", event.type()
        ), event.traceId());
    }
}
