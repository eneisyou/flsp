// 声明本类所属包路径，位于纯 MyBatis 访客业务模块的事件（event）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.event;

// 引入 Lombok 必需参数构造器注解，自动生成构造器注入公共解码器与守卫
import lombok.RequiredArgsConstructor;
// 引入 Lombok 日志门面生成注解
import lombok.extern.slf4j.Slf4j;
// 引入标准 CloudEvents 1.0 事件信封模型（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/CloudEventEnvelope.java）
import me.eneisyou.jaxp.lib_common.event.CloudEventEnvelope;
// 引入统一 HTTP JSON 响应外层对象（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/ApiResponse.java）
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
// 引入 Spring MVC 控制器路径前缀注解
import org.springframework.web.bind.annotation.RequestMapping;
// 引入 Spring MVC 查询参数读取注解
import org.springframework.web.bind.annotation.RequestParam;
// 引入 Spring MVC REST 控制器组合注解
import org.springframework.web.bind.annotation.RestController;

// 引入 JDK Map 接口，承载 ACK 状态响应体
import java.util.Map;

/**
 * 【文件定位】Serverless 访客邀约事件 HTTP Push 回调接收控制器
 *            （{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPushController.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; Serverless 入站事件消费层（{@code event}）。
 * - 【作用与原理】
 *   暴露内部回调接口 {@code POST /internal/events/visitor-invite}，用于接收由云端事件总线（GCP Pub/Sub Push 订阅，配置见 {@code infra/gcp/messaging.tf}；
 *   或阿里云 EventBridge HTTP Target，配置见 {@code infra/aliyun/messaging.tf}）异步回调推送的访客邀约通知。
 *   处理链路分 3 步：
 *   1. 鉴权：调用 {@code EventPushGuard#verifyToken} 比对请求头 {@code X-Event-Token} 或查询串 {@code ?token=...}，不合法立即抛 HTTP 401；
 *      （注意：本路径已在 {@code spring/lib_config/.../autoconfigure/MonolithApiSecurityAutoConfiguration.java} 中放行 Spring Security 表单登录，改由本守卫专门校验静态推送令牌）；
 *   2. 解码：调用 {@code CloudEventPushDecoder#decode} 自动识别 GCP Pub/Sub Base64 包装体、阿里云 EventBridge 包装体或裸 CloudEvent JSON；
 *   3. 幂等消费与 ACK：调用 {@code EventPushGuard#tryAcquireIdempotency(event.id())} 防至少一次投递导致的重复处理；
 *      返回 HTTP 200 即向云端确认 ACK（不再重试），抛出 5xx 异常则触发云端指数退避重试及死信队列兜底。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPushController.java}
 *   路径、鉴权方式、解码逻辑与响应 JSON 完全一致。
 */
// 【注解】@Slf4j（来自 Lombok）：自动生成静态 `Logger log` 用于输出幂等跳过与事件消费成功日志。
@Slf4j
// 【注解】@RestController（来自 Spring WebMVC）：等价于 `@Controller + @ResponseBody`，所有方法返回值直接经 Jackson 序列化为 JSON；
//   同时受 `spring/lib_config/.../web/GlobalExceptionHandler.java` 统一异常处理保护。
@RestController
// 【注解】@RequestMapping("/internal/events")（来自 Spring WebMVC）：将所有云端内部推送回调隔离在 `/internal/events` 前缀下，与面向前端的 `/api/v1/**` 明确区分。
@RequestMapping("/internal/events")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成 2 参数构造器，由 Spring 自动注入 `lib_config` 自动装配好的解码器与守卫 Bean。
@RequiredArgsConstructor
public class VisitorEventPushController {

    // 双云 HTTP Push 信封解码器（定义于 `spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/CloudEventPushDecoder.java`），
    // 由 `spring/lib_config/.../CloudMessagingAutoConfiguration.java` 自动注册为容器 Bean
    private final CloudEventPushDecoder pushDecoder;

    // HTTP Push 令牌校验与幂等防重守卫（定义于 `spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/EventPushGuard.java`），
    // 由 `spring/lib_config/.../CloudMessagingAutoConfiguration.java` 自动注册为容器 Bean
    private final EventPushGuard pushGuard;

    // =========================================================================
    // 【分区】访客留言与面试邀约 HTTP Push 回调接口
    // =========================================================================

    /**
     * 【作用与原理】接收多云事件总线推送到 {@code POST /internal/events/visitor-invite} 的原始 JSON 载荷，
     * 顺序执行令牌鉴权、双云格式解码、按 {@code event.id()} 幂等去重并输出处理日志，最终返回 HTTP 200 向云端发送 ACK。
     *
     * @param headerToken HTTP 请求头 {@code X-Event-Token} 中的推送密钥（阿里云 EventBridge HTTP Target 使用该请求头；可为 {@code null}）
     * @param queryToken URL 查询参数 {@code ?token=...} 中的推送密钥（GCP Pub/Sub Push Endpoint 使用该查询参数；可为 {@code null}）
     * @param rawPayload 云端事件总线推送过来的原始 JSON 字符串（可能是 GCP Base64 包装、阿里云 EventBridge 包装或直推 CloudEvent JSON）
     * @return 包含处理状态（{@code PROCESSED} 或 {@code DUPLICATE_IGNORED}）、{@code event_id} 与 {@code event_type} 的统一响应，并携带原始 {@code traceId}
     */
    // 【注解】@PostMapping("/visitor-invite")（来自 Spring WebMVC）：映射 `POST /internal/events/visitor-invite`；
    //   等效于 `@RequestMapping(path = "/visitor-invite", method = RequestMethod.POST)`；对应 `infra/gcp/messaging.tf` 与 `infra/aliyun/messaging.tf` 配置的回调地址。
    @PostMapping("/visitor-invite")
    public ApiResponse<Map<String, Object>> handleVisitorInvitePush(
            // 请求头 `X-Event-Token` 携带的推送鉴权密钥（常量 `EventPushGuard.TOKEN_HEADER` 定义于 `spring/lib_config/.../EventPushGuard.java`，类型为可空 JDK String）
            // 【注解】@RequestHeader（来自 Spring WebMVC）：提取指定 HTTP 请求头；`required = false` 允许 GCP Pub/Sub 仅通过下方查询参数传令牌。
            @RequestHeader(value = EventPushGuard.TOKEN_HEADER, required = false) String headerToken,
            // 查询参数 `?token=...` 携带的推送鉴权密钥（类型为可空 JDK String，由 GCP Pub/Sub Push 订阅 URL 拼接传入）
            // 【注解】@RequestParam（来自 Spring WebMVC）：提取 URL 查询参数 `token`；`required = false` 允许阿里云 EventBridge 仅通过上方请求头传令牌。
            @RequestParam(value = "token", required = false) String queryToken,
            // HTTP 请求正文原始 JSON 字符串（不直接让 Spring MVC 反序列化为特定云格式，以便交由 `CloudEventPushDecoder` 兼容双云与本地直推三种信封）
            // 【注解】@RequestBody（来自 Spring WebMVC）：以纯文本 `String` 读取完整 HTTP 请求体。
            @RequestBody String rawPayload
    ) {
        // 1. 校验推送令牌（校验配置见 `spring/lib_config/.../JaxpConfigProperties.java` 的 `pushToken`）；不合法直接抛 HTTP 401 BusinessException
        pushGuard.verifyToken(headerToken, queryToken);
        // 2. 自动兼容解码 GCP Pub/Sub Base64 信封、阿里云 EventBridge 信封或标准 CloudEvent JSON，还原为统一的 CloudEventEnvelope
        CloudEventEnvelope event = pushDecoder.decode(rawPayload);

        // 3. 按全局唯一 `event.id()` 抢占幂等槽位：若已处理过同一事件（云端至少一次投递产生的重试），记录日志并直接返回 200 ACK 避免死循环重试
        if (!pushGuard.tryAcquireIdempotency(event.id())) {
            log.info("[VisitorPush][MyBatis] 检测到重复投递事件，幂等跳过直接 ACK id={} type={}", event.id(), event.type());
            return ApiResponse.ok(Map.of(
                    "status", "DUPLICATE_IGNORED",
                    "event_id", event.id(),
                    "event_type", event.type()
            ), event.traceId());
        }

        // 4. 首次消费成功：输出完整事件溯源日志（未来可在此处接入真实邮件/IM 通知），返回 HTTP 200 告知云端投递完成
        log.info("[VisitorPush][MyBatis] 已成功接收并处理访客邀约 CloudEvent id={} source={} type={} traceId={} data={}",
                event.id(), event.source(), event.type(), event.traceId(), event.data());
        return ApiResponse.ok(Map.of(
                "status", "PROCESSED",
                "event_id", event.id(),
                "event_type", event.type()
        ), event.traceId());
    }
}
