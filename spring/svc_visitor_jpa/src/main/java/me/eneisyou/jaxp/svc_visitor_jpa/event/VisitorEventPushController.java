// 声明本类所属包路径，位于纯 Spring Data JPA 访客业务模块的事件（event）包下
package me.eneisyou.jaxp.svc_visitor_jpa.event;

// 引入 Lombok 必需参数构造器注解，自动生成构造器注入公共解码器与守卫
import lombok.RequiredArgsConstructor;
// 引入 Lombok 日志门面生成注解
import lombok.extern.slf4j.Slf4j;
// 引入标准 CloudEvents 1.0 事件信封（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/CloudEventEnvelope.java）
import me.eneisyou.jaxp.lib_common.event.CloudEventEnvelope;
// 引入全局统一 HTTP JSON 响应外层包装对象（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/ApiResponse.java）
import me.eneisyou.jaxp.lib_common.model.ApiResponse;
// 引入双云 HTTP Push 载荷解码器（定义于 spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/CloudEventPushDecoder.java）
import me.eneisyou.jaxp.lib_config.messaging.CloudEventPushDecoder;
// 引入 HTTP Push 令牌鉴权与 eventId 幂等去重守卫（定义于 spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/EventPushGuard.java）
import me.eneisyou.jaxp.lib_config.messaging.EventPushGuard;
// 引入 Spring MVC HTTP POST 路由映射注解
import org.springframework.web.bind.annotation.PostMapping;
// 引入 Spring MVC 原始请求正文读取注解
import org.springframework.web.bind.annotation.RequestBody;
// 引入 Spring MVC 请求头参数读取注解
import org.springframework.web.bind.annotation.RequestHeader;
// 引入 Spring MVC 控制器统一路径前缀注解
import org.springframework.web.bind.annotation.RequestMapping;
// 引入 Spring MVC 查询参数读取注解
import org.springframework.web.bind.annotation.RequestParam;
// 引入 Spring MVC REST 控制器组合注解
import org.springframework.web.bind.annotation.RestController;

// 引入 JDK Map 接口，承载 ACK 状态响应载荷
import java.util.Map;

/**
 * 【文件定位】Serverless 访客邀约事件 HTTP Push 回调接收控制器
 *            （{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPushController.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; Serverless 入站事件消费层（{@code event}）。
 * - 【作用与原理】
 *   在阿里云 FC 3.0 与 GCP Cloud Run 支持缩容至 0 的 Serverless 运行模式下，暴露内部 HTTP Push 回调接口
 *   {@code POST /internal/events/visitor-invite} 替代传统常驻 TCP 消费者：
 *   1. 云端事件总线（{@code infra/aliyun/messaging.tf} 阿里云 EventBridge HTTP Target 或 {@code infra/gcp/messaging.tf} GCP Pub/Sub Push）
 *      收到访客邀约事件后主动 POST 本端点并按需唤醒容器；
 *   2. 经 {@link EventPushGuard#verifyToken} 校验请求头 {@code X-Event-Token} 或查询串 {@code ?token=...}（非法返回 HTTP 401；
 *      本路径已在 {@code spring/lib_config/.../autoconfigure/MonolithApiSecurityAutoConfiguration.java} 中免除表单登录鉴权）；
 *   3. 经 {@link CloudEventPushDecoder#decode} 兼容解码 GCP Base64 信封、阿里云 EventBridge 信封或裸 CloudEvent JSON；
 *   4. 经 {@link EventPushGuard#tryAcquireIdempotency} 按 {@code event.id()} 幂等去重，返回 HTTP 200 即向云端发送 ACK，
 *      发生 5xx 系统异常则触发云端指数退避重试及死信队列（DLQ）。
 * - 【依赖来源】
 *   {@code pushDecoder} 与 {@code pushGuard} 均由 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java} 自动装配注入。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志记录器 `log`，打印云端事件消费与幂等去重轨迹。
@Slf4j
// 【注解】@RestController（来自 Spring WebMVC）：等价于 `@Controller + @ResponseBody`，所有方法返回值直接序列化为 JSON。
@RestController
// 【注解】@RequestMapping("/internal/events")（来自 Spring WebMVC）：将内部事件回调路径与对外 `/api/v1/**` 严格隔离，便于网关与安全策略独立管控。
@RequestMapping("/internal/events")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成 2 参数构造器，由 Spring 自动注入解码器与守卫 Bean。
@RequiredArgsConstructor
public class VisitorEventPushController {

    // 双云 HTTP Push 载荷解码器（定义于 `spring/lib_config/.../messaging/CloudEventPushDecoder.java`），由 `CloudMessagingAutoConfiguration` 注册
    private final CloudEventPushDecoder pushDecoder;

    // 推送令牌鉴权与幂等去重守卫（定义于 `spring/lib_config/.../messaging/EventPushGuard.java`），由 `CloudMessagingAutoConfiguration` 注册
    private final EventPushGuard pushGuard;

    // =========================================================================
    // 【分区】访客留言与面试邀约 HTTP Push 回调接口（兼容阿里云 EventBridge 与 GCP Pub/Sub）
    // =========================================================================

    /**
     * 【作用与原理】接收云端事件总线推送到 {@code POST /internal/events/visitor-invite} 的原始 JSON，顺序执行令牌鉴权、
     * 多云协议解码、按 {@code event.id()} 幂等防重并返回 HTTP 200 ACK。
     *
     * @param headerToken HTTP 请求头 {@code X-Event-Token} 中的推送密钥（阿里云 EventBridge HTTP Target 或本地直推使用；可为 {@code null}）
     * @param queryToken URL 查询参数 {@code ?token=...} 中的推送密钥（GCP Pub/Sub Push 订阅 URL 使用；可为 {@code null}）
     * @param rawPayload 云端事件总线推送的原始 JSON 正文字符串
     * @return 包含处理状态（{@code PROCESSED} / {@code DUPLICATE_IGNORED}）、{@code event_id} 与 {@code event_type} 的统一响应，并携带原始 {@code traceId}
     */
    // 【注解】@PostMapping("/visitor-invite")（来自 Spring WebMVC）：映射 `POST /internal/events/visitor-invite`；
    //   等效于 `@RequestMapping(path = "/visitor-invite", method = RequestMethod.POST)`。
    @PostMapping("/visitor-invite")
    public ApiResponse<Map<String, Object>> handleVisitorInvitePush(
            // 请求头 `X-Event-Token` 携带的推送鉴权密钥（常量 `EventPushGuard.TOKEN_HEADER` 定义于 `spring/lib_config/.../EventPushGuard.java`，类型为可空 JDK String）
            // 【注解】@RequestHeader（来自 Spring WebMVC）：提取指定请求头，`required = false` 兼容仅用 `?token=` 传参的 GCP Push。
            @RequestHeader(value = EventPushGuard.TOKEN_HEADER, required = false) String headerToken,
            // 查询参数 `?token=...` 携带的推送鉴权密钥（类型为可空 JDK String）
            // 【注解】@RequestParam（来自 Spring WebMVC）：提取 URL 查询参数 `token`，`required = false` 兼容仅用请求头传参的阿里云 EventBridge。
            @RequestParam(value = "token", required = false) String queryToken,
            // 原始 HTTP 请求正文 JSON 字符串，交由 `CloudEventPushDecoder` 按多云格式动态解析
            // 【注解】@RequestBody（来自 Spring WebMVC）：原样读取完整 HTTP 请求正文文本。
            @RequestBody String rawPayload
    ) {
        // 1. 校验推送密钥（读取自 `JaxpConfigProperties.messaging.pushToken`），非法时直接抛 HTTP 401 BusinessException
        pushGuard.verifyToken(headerToken, queryToken);
        // 2. 自动兼容解码 GCP Base64、阿里云 EventBridge 或标准裸 CloudEvent JSON
        CloudEventEnvelope event = pushDecoder.decode(rawPayload);

        // 3. 按全局唯一 `event.id()` 执行幂等抢占：应对云端至少一次投递产生的重放消息，跳过重复业务并直接返回 200 ACK
        if (!pushGuard.tryAcquireIdempotency(event.id())) {
            log.info("[VisitorPush][JPA] 检测到重复投递事件，幂等跳过直接 ACK id={} type={}", event.id(), event.type());
            return ApiResponse.ok(Map.of(
                    "status", "DUPLICATE_IGNORED",
                    "event_id", event.id(),
                    "event_type", event.type()
            ), event.traceId());
        }

        // 4. 首次消费成功：输出完整事件溯源日志并返回 HTTP 200 告知云端平台 ACK
        log.info("[VisitorPush][JPA] 已成功接收并处理访客邀约 CloudEvent id={} source={} type={} traceId={} data={}",
                event.id(), event.source(), event.type(), event.traceId(), event.data());
        return ApiResponse.ok(Map.of(
                "status", "PROCESSED",
                "event_id", event.id(),
                "event_type", event.type()
        ), event.traceId());
    }
}
