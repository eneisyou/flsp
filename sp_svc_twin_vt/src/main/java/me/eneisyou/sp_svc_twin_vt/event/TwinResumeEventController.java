package me.eneisyou.sp_svc_twin_vt.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_lib_config.messaging.CloudEventPushDecoder;
import me.eneisyou.sp_lib_config.messaging.EventPushGuard;
import me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 【文件定位】简历变更 Serverless HTTP Push 缓存刷新端点（sp_svc_twin_vt/.../event/TwinResumeEventController.java）
 * <p>
 * - 所属层级：AI 数字分身微服务（Java 25 虚拟线程版）-> Serverless 入站事件消费层（event/）。
 * - 【作用与原理】
 *   与 {@code sp_svc_twin_r4j} 完全对称的 Serverless HTTP Push 消费入口 {@code POST /internal/events/resume-updated}：
 *   同时兼容谷歌云 Pub/Sub Push、阿里云 EventBridge HTTP Target 与本地直推回调，在虚拟线程中完成令牌校验、
 *   双云信封解码、{@code eventId} 幂等去重并清空 {@link TwinKnowledgeService} 的本地简历快照。
 * - 【对比学习】
 *   本接口天然契合 Cloud Run 与阿里云函数计算 FC 3.0（Custom Container）的按请求缩容到 0 模式——没有变更事件时不占用任何后台连接与 CPU，
 *   有事件到达时由云端推送瞬间唤醒 GraalVM 原生容器完成刷新并返回 HTTP 200 ACK。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志对象 `log`，记录简历更新事件接收与缓存清理日志。
@Slf4j
// 【注解】@RestController（来自 Spring MVC）：声明内部 JSON 事件接收控制器。
@RestController
// 【注解】@RequestMapping("/internal/events")（来自 Spring MVC）：隔离内部云端推送路径。
@RequestMapping("/internal/events")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：自动注入知识源服务、多云解码器与鉴权幂等守卫。
@RequiredArgsConstructor
public class TwinResumeEventController {

    private final TwinKnowledgeService knowledgeService;
    private final CloudEventPushDecoder pushDecoder;
    private final EventPushGuard pushGuard;

    // =========================================================================
    // 【分区】简历更新 HTTP Push 回调入口（触发本地简历快照失效）
    // =========================================================================

    /**
     * 【作用与原理】接收简历变更 CloudEvent，通过鉴权与幂等防重后立即失效 {@link TwinKnowledgeService} 的本地简历快照。
     */
    // 【注解】@PostMapping("/resume-updated")（来自 Spring MVC）：接收云端推送回调并返回 HTTP 200 ACK。
    @PostMapping("/resume-updated")
    public ApiResponse<Map<String, Object>> onResumeUpdatedPush(
            @RequestHeader(value = EventPushGuard.TOKEN_HEADER, required = false) String headerToken,
            @RequestParam(value = "token", required = false) String queryToken,
            @RequestBody String rawPayload
    ) {
        pushGuard.verifyToken(headerToken, queryToken);
        CloudEventEnvelope event = pushDecoder.decode(rawPayload);

        if (!pushGuard.tryAcquireIdempotency(event.id())) {
            log.info("[TwinResumePush][VT] 重复简历变更事件已幂等忽略 id={} source={}", event.id(), event.source());
            return ApiResponse.ok(Map.of(
                    "status", "DUPLICATE_IGNORED",
                    "event_id", event.id(),
                    "cache_evicted", false
            ), event.traceId());
        }

        knowledgeService.evictCache();
        log.info("[TwinResumePush][VT] 收到简历更新 CloudEvent id={} source={} subject={}，已清空本地简历快照缓存",
                event.id(), event.source(), event.subject());
        return ApiResponse.ok(Map.of(
                "status", "PROCESSED",
                "event_id", event.id(),
                "cache_evicted", true
        ), event.traceId());
    }
}
