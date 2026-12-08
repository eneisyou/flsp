package me.eneisyou.sp_lib_config.messaging;

import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import me.eneisyou.sp_lib_config.properties.SpLibConfigProperties;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【文件定位】HTTP Push 事件端点安全鉴权与幂等防重守卫（sp_lib_config/.../messaging/EventPushGuard.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> Serverless 入站事件防线组件。
 * - 【作用与原理】
 *   在谷歌云 Cloud Run 与阿里云函数计算 FC 3.0（Custom Container）上使用 HTTP Push 消费事件时，必须同时守住两条生产底线：
 *   <ol>
 *     <li><b>防公网伪造推送（鉴权校验 {@link #verifyToken}）</b>：
 *         一旦配置了 {@code me.eneisyou.sp-lib-config.messaging.push-token}（环境变量 {@code EVENT_PUSH_TOKEN}），
 *         入站请求必须在请求头 {@code X-Event-Token} 或查询参数 {@code ?token=...} 中携带完全匹配的口令，
 *         否则直接抛出 {@link BusinessException}（HTTP 401）；且使用 {@link MessageDigest#isEqual} 做常量时间比对防计时攻击；</li>
 *     <li><b>防重复消费（幂等守卫 {@link #tryAcquireIdempotency}）</b>：
 *         GCP Pub/Sub 与阿里云 EventBridge 均承诺「<b>At-Least-Once（至少一次投递）</b>」，网络抖动时同一条 {@code event.id()}
 *         可能被再次推送；本守卫在内存窗口（默认保留 1 小时，最多 10,000 条防内存溢出）里记录已处理的事件 ID：
 *         首次出现返回 {@code true} 放行业务处理，重复到达返回 {@code false} 让控制器直接返回 {@code 200 OK} 幂等确认即可。</li>
 *   </ol>
 * - 【依赖来源】由 {@link me.eneisyou.sp_lib_config.autoconfigure.CloudMessagingAutoConfiguration} 自动装配为单例 Bean。
 * - 【避坑提醒】多实例高并发关键资金/订单场景应将幂等表下沉至 Redis {@code SETNX} 或数据库唯一约束；
 *   对于本项目“清缓存 / 记录访客通知日志”这类低频 Serverless 场景，单实例内存防重窗口（配合业务天然幂等）已足够轻快可靠。
 */
public class EventPushGuard {

    public static final String TOKEN_HEADER = "X-Event-Token";
    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(1);
    private static final int MAX_TRACKED_EVENTS = 10_000;

    private final SpLibConfigProperties.Messaging messaging;
    private final ConcurrentHashMap<String, Instant> processedEventIds = new ConcurrentHashMap<>();

    public EventPushGuard(SpLibConfigProperties.Messaging messaging) {
        this.messaging = messaging;
    }

    /**
     * 【作用与原理】校验云端事件推送请求携带的共享口令；
     * 本地开发或单元测试未配置 {@code pushToken} 时自动放行，配置了 {@code pushToken} 时严格要求匹配否则抛 HTTP 401。
     */
    public void verifyToken(String headerToken, String queryToken) {
        String expected = messaging.pushToken();
        if (expected.isBlank()) {
            return;
        }
        String candidate = (headerToken != null && !headerToken.isBlank()) ? headerToken.trim()
                : (queryToken != null ? queryToken.trim() : "");
        boolean matched = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                candidate.getBytes(StandardCharsets.UTF_8)
        );
        if (!matched) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "无效的事件推送鉴权令牌");
        }
    }

    /**
     * 【作用与原理】尝试登记一条事件 ID 的消费权：
     * <ul>
     *   <li>首次见到该 {@code eventId}（或上次记录已过 1 小时窗口）→ 登记并返回 {@code true}（允许执行业务逻辑）；</li>
     *   <li>窗口期内已经处理过该 {@code eventId} → 返回 {@code false}（调用方应跳过重复业务并直接返回 HTTP 200 ACK）。</li>
     * </ul>
     */
    public boolean tryAcquireIdempotency(String eventId) {
        if (eventId == null || eventId.isBlank()) {
            return true;
        }
        Instant now = Instant.now();
        evictExpiredIfNeeded(now);

        Instant previous = processedEventIds.putIfAbsent(eventId, now);
        if (previous == null) {
            return true;
        }
        if (previous.plus(IDEMPOTENCY_TTL).isBefore(now)) {
            return processedEventIds.replace(eventId, previous, now);
        }
        return false;
    }

    /**
     * 【作用与原理】清空内存幂等记录，仅用于自动化测试在用例之间重置状态。
     */
    public void clearIdempotencyStore() {
        processedEventIds.clear();
    }

    private void evictExpiredIfNeeded(Instant now) {
        if (processedEventIds.size() < MAX_TRACKED_EVENTS) {
            return;
        }
        Instant threshold = now.minus(IDEMPOTENCY_TTL);
        for (Map.Entry<String, Instant> entry : processedEventIds.entrySet()) {
            if (entry.getValue().isBefore(threshold)) {
                processedEventIds.remove(entry.getKey(), entry.getValue());
            }
        }
    }
}
