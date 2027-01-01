package me.eneisyou.jaxp.lib_config.messaging;

// 导入纯 Java 公共契约库中的统一业务异常与错误码（鉴权失败抛出 401 UNAUTHORIZED）
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
import me.eneisyou.jaxp.lib_common.exception.ErrorCode;
// 导入公共配置属性类，读取 messaging.pushToken 共享口令
import me.eneisyou.jaxp.lib_config.properties.JaxpConfigProperties;

// 导入 UTF-8 字符集、常量时间字节比对工具 MessageDigest、时间窗口与线程安全并发哈希表
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【文件定位】HTTP Push 事件端点安全鉴权与幂等防重守卫（spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/EventPushGuard.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; Serverless 入站回调安全与幂等组件。
 * - 【作用与原理】
 *   双静态模块化单体的 {@code /internal/events/visitor-invite} 端点暴露在云平台 HTTP 入口之下（由 {@code MonolithApiSecurityAutoConfiguration}
 *   放行以便 GCP Pub/Sub 和阿里云 EventBridge 回调），因此由本类守住两道生产安全与可靠性底线：
 *   1. <b>防公网伪造推送（[#verifyToken]）</b>：
 *      一旦配置了 {@code me.eneisyou.jaxp.config.messaging.push-token}（环境变量 {@code EVENT_PUSH_TOKEN}），
 *      入站请求必须在请求头 {@code X-Event-Token} 或查询参数 {@code ?token=...} 中携带完全匹配的口令，否则抛出 HTTP 401；
 *      内部使用 [MessageDigest#isEqual(byte[], byte[])] 做常量时间比对，防止通过响应时间差逐字节猜测口令的计时攻击（Timing Attack）；
 *   2. <b>防重复消费（[#tryAcquireIdempotency]）</b>：
 *      GCP Pub/Sub 与阿里云 EventBridge 均为「至少一次投递（At-Least-Once）」，网络抖动时会重推相同 {@code event.id()}；
 *      本类通过 {@code ConcurrentHashMap} 维护 1 小时有效期、最多 10,000 条的去重记录：首次见到返回 {@code true} 执行业务，
 *      窗口期内重复到达返回 {@code false}，控制器直接返回 HTTP 200 ACK 确认即可，不重复触发下游通知。
 * - 【多对多关联文件】
 *   - 注册入口：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java 中的 eventPushGuard()
 *   - 配置属性来源：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java（Messaging.pushToken）
 *   - 云端口令注入方：infra/gcp/services.tf（EVENT_PUSH_TOKEN）与 infra/aliyun/services.tf（EVENT_PUSH_TOKEN）
 *   - 入站控制器调用方：
 *     1. spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPushController.java
 *     2. spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPushController.java
 *   - 本地直推配套附带同一请求头：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/LocalDomainEventPublisher.java
 *   - 单元测试验证：spring/lib_config/vmodel/d_put/java/me/eneisyou/jaxp/lib_config/AutoConfigurationTest.java 中的 shouldEnforceTokenAuthAndIdempotency()
 * - 【演进边界说明】高并发多实例资金/订单扣款场景应把幂等表下沉至 Redis {@code SETNX} 或数据库唯一键；
 *   本项目的访客邀约日志/通知属于低频 Serverless 场景，进程内有界窗口配合业务天然幂等足够轻快可靠。
 */
public class EventPushGuard {

    // 作用：约定的入站鉴权请求头名称，同时被 LocalDomainEventPublisher（发送方）和 VisitorEventPushController（接收方）引用。
    public static final String TOKEN_HEADER = "X-Event-Token";
    // 作用：已消费事件 ID 的内存去重保留窗口（1 小时，足以覆盖 GCP Pub/Sub 和阿里云 EventBridge 的短时重推）。
    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(1);
    // 作用：内存去重表触发惰性清理的容量阈值（上限 10,000 条，防止长期运行导致堆内存无限增长）。
    private static final int MAX_TRACKED_EVENTS = 10_000;

    // 作用：持有 messaging 配置以读取期望的共享口令 pushToken。
    private final JaxpConfigProperties.Messaging messaging;
    // 作用：线程安全并发映射，记录「eventId -> 首次消费 UTC 时刻」，支持虚拟线程高并发无锁竞争访问。
    private final ConcurrentHashMap<String, Instant> processedEventIds = new ConcurrentHashMap<>();

    /**
     * 【作用与原理】单参构造器，由 {@code CloudMessagingAutoConfiguration#eventPushGuard} 注入配置实例。
     */
    public EventPushGuard(
            // 【参数】由 `CloudMessagingAutoConfiguration#eventPushGuard` 注入的消息子配置对象（读取 `pushToken` 共享验签口令）
            JaxpConfigProperties.Messaging messaging
    ) {
        this.messaging = messaging;
    }

    /**
     * 【作用与原理】校验入站云推送请求携带的共享口令（优先读取 {@code X-Event-Token} 请求头，其次读取 {@code ?token=} 查询参数）。
     * 当未配置 {@code pushToken}（本地开发或纯单元测试）时直接放行；配置了 {@code pushToken} 且不匹配时抛出 HTTP 401 {@link BusinessException}。
     */
    public void verifyToken(
            // 【参数】入站 HTTP 请求头 `X-Event-Token` 中的令牌值（来自 `VisitorEventPushController` 的 `@RequestHeader`，优先采用，可为 `null`）
            String headerToken,
            // 【参数】入站 URL 查询参数 `?token=...` 中的令牌值（来自 `VisitorEventPushController` 的 `@RequestParam`，GCP Pub/Sub 推送常用，可为 `null`）
            String queryToken
    ) {
        // 读取配置中的期望口令（已由 JaxpConfigProperties 去除首尾空白）
        String expected = messaging.pushToken();
        // 未配置口令时处于本地开发宽容模式，直接放行
        if (expected.isBlank()) {
            return;
        }
        // 优先取 HTTP Header 里的令牌（阿里云 EventBridge/本地直推常用）；未提供 Header 时回退取 URL Query 参数（GCP Pub/Sub Push 常用）
        String candidate = (headerToken != null && !headerToken.isBlank()) ? headerToken.trim()
                : (queryToken != null ? queryToken.trim() : "");
        // 使用 JDK 密码学常量时间比较函数对比 UTF-8 字节数组，避免 String.equals() 遇首字节不同即提前返回引发计时侧信道攻击
        boolean matched = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                candidate.getBytes(StandardCharsets.UTF_8)
        );
        // 校验不通过直接抛出 HTTP 401 业务异常，由 GlobalExceptionHandler 统一输出 JSON 错误
        if (!matched) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "无效的事件推送鉴权令牌");
        }
    }

    /**
     * 【作用与原理】以原子并发操作尝试获取指定 {@code eventId} 的本次消费权：
     * - 首次见到该 {@code eventId}，或上次记录已超过 1 小时 TTL -&gt; 登记当前时刻并返回 {@code true}（允许执行业务）；
     * - 1 小时窗口内已被消费过 -&gt; 返回 {@code false}（控制器跳过业务并直接回 HTTP 200 告知云端停止重试）。
     */
    public boolean tryAcquireIdempotency(
            // 【参数】当前解码得到的标准 CloudEvent 唯一编号 `event.id()`（来自 `CloudEventPushDecoder#decode`），用于 1 小时窗口去重
            String eventId
    ) {
        // 若事件缺失 ID，不阻断正常处理（兜底放行）
        if (eventId == null || eventId.isBlank()) {
            return true;
        }
        Instant now = Instant.now();
        // 当记录条数达到阈值时先清理已超过 1 小时的历史键，保证内存占用有界
        evictExpiredIfNeeded(now);

        // 原子操作：仅当 key 不存在时写入 now 并返回 null；若并发线程已抢先写入则返回旧时间戳
        Instant previous = processedEventIds.putIfAbsent(eventId, now);
        if (previous == null) {
            return true;
        }
        // 若旧记录已超过 1 小时窗口，使用 CAS 原子替换 replace(key, expectedOld, newVal) 防止两个并发线程同时抢到消费权
        if (previous.plus(IDEMPOTENCY_TTL).isBefore(now)) {
            return processedEventIds.replace(eventId, previous, now);
        }
        // 窗口期内已处理过，判定为云端重复投递
        return false;
    }

    /**
     * 【作用与原理】清空全部内存幂等记录，仅用于自动化测试在用例之间重置环境状态。
     */
    public void clearIdempotencyStore() {
        processedEventIds.clear();
    }

    // 作用：当去重映射达到 MAX_TRACKED_EVENTS 阈值时，遍历清除所有早于「当前时间 - 1 小时」的过期条目。
    private void evictExpiredIfNeeded(
            // 【参数】当前判定时刻的 UTC `Instant`，用于计算 `now - IDEMPOTENCY_TTL` 过期清理阈值
            Instant now
    ) {
        if (processedEventIds.size() < MAX_TRACKED_EVENTS) {
            return;
        }
        Instant threshold = now.minus(IDEMPOTENCY_TTL);
        for (Map.Entry<String, Instant> entry : processedEventIds.entrySet()) {
            if (entry.getValue().isBefore(threshold)) {
                // 使用双参 remove(key, expectedValue) 仅在值未被并发刷新时才删除，避免误删刚刚重新激活的新记录
                processedEventIds.remove(entry.getKey(), entry.getValue());
            }
        }
    }
}
