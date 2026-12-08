package me.eneisyou.sp_svc_twin_r4j.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_lib_config.messaging.CloudEventPushDecoder;
import me.eneisyou.sp_lib_config.messaging.EventPushGuard;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 【文件定位】简历变更 Serverless HTTP Push 缓存刷新端点（sp_svc_twin_r4j/.../event/TwinResumeEventController.java）
 * <p>
 * - 所属层级：AI 数字分身微服务（Resilience4j 平台线程版）-> Serverless 入站事件消费层（event/）。
 * - 【作用与原理】
 *   当简历微服务写库成功后通过 {@code DomainEventPublisher} 发出 {@code me.eneisyou.resume.updated} CloudEvent，
 *   谷歌云 Pub/Sub Push、阿里云 EventBridge HTTP Target 或本地直推会向本接口 {@code POST /internal/events/resume-updated}
 *   发起推送；本控制器在通过令牌鉴权、多云信封解码和 {@code eventId} 幂等检查后，立即调用 {@link TwinKnowledgeService#evictCache()}
 *   清空本地内存里的旧简历快照，保证下一次访客提问拿到最新简历数据。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code knowledgeService}：同模块 {@code service/TwinKnowledgeService.java}；</li>
 *     <li>{@code pushDecoder} / {@code pushGuard}：公共自动配置库 {@code sp_lib_config/.../CloudMessagingAutoConfiguration} 自动注册。</li>
 *   </ul>
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志对象 `log`，记录缓存失效时间与事件来源。
@Slf4j
// 【注解】@RestController（来自 Spring MVC）：声明内部 JSON 事件接收控制器。
@RestController
// 【注解】@RequestMapping("/internal/events")（来自 Spring MVC）：与对外 `/api/v1/twin/**` 路径分离，便于网关与安全规则隔离。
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
    // 【注解】@PostMapping("/resume-updated")（来自 Spring MVC）：接收云端事件推送并返回 HTTP 200 确认 ACK。
    @PostMapping("/resume-updated")
    public ApiResponse<Map<String, Object>> onResumeUpdatedPush(
            @RequestHeader(value = EventPushGuard.TOKEN_HEADER, required = false) String headerToken,
            @RequestParam(value = "token", required = false) String queryToken,
            @RequestBody String rawPayload
    ) {
        pushGuard.verifyToken(headerToken, queryToken);
        CloudEventEnvelope event = pushDecoder.decode(rawPayload);

        if (!pushGuard.tryAcquireIdempotency(event.id())) {
            log.info("[TwinResumePush][R4J] 重复简历变更事件已幂等忽略 id={} source={}", event.id(), event.source());
            return ApiResponse.ok(Map.of(
                    "status", "DUPLICATE_IGNORED",
                    "event_id", event.id(),
                    "cache_evicted", false
            ), event.traceId());
        }

        knowledgeService.evictCache();
        log.info("[TwinResumePush][R4J] 收到简历更新 CloudEvent id={} source={} subject={}，已清空本地简历快照缓存",
                event.id(), event.source(), event.subject());
        return ApiResponse.ok(Map.of(
                "status", "PROCESSED",
                "event_id", event.id(),
                "cache_evicted", true
        ), event.traceId());
    }
}
