package me.eneisyou.sp_svc_twin.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【L1 文件定位】数字分身会话存储弹性门面（Redis {@code @RedisHash} 优先 + 无 Redis 内存降级）
 * <p>
 * - 职责：为 {@code TwinChatService} 屏蔽外部 Redis 是否在线的差异：
 *   * 开启 {@code me.eneisyou.redis.enabled=true}（如本地 Docker Compose / 云端 Memorystore）时，
 *     读写 {@link TwinSessionRedisRepository} 持久化到真实 Redis Hash 并自动享受 TTL 过期；
 *   * 未开启或 Redis 瞬断时，优雅回落到进程内 {@link ConcurrentHashMap}，保证单元测试与零中间件演示 100% 可用！
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期注入 Logger 用于输出 Redis 降级告警
@Slf4j
// 【注解】@Component：注册本弹性会话存储门面为 Spring 容器单例 Bean，供 TwinChatService 注入调用
@Component
public class TwinSessionStore {

    private static final long DEFAULT_TTL_SECONDS = 1800L;

    private final ObjectProvider<TwinSessionRedisRepository> redisRepositoryProvider;
    private final boolean redisEnabled;
    // 【降级容器】无外部 Redis 或 Redis 瞬时不可达时的进程内兜底存储，保障单测与零中间件 Serverless 模式高可用
    private final ConcurrentHashMap<String, TwinSessionRedisEntity> fallbackMemoryStore = new ConcurrentHashMap<>();

    public TwinSessionStore(
            ObjectProvider<TwinSessionRedisRepository> redisRepositoryProvider,
            // 【注解】@Value：注入 me.eneisyou.redis.enabled 开关（默认 false 走内存降级；设 REDIS_ENABLED=true 走真实 @RedisHash 持久化）
            @Value("${me.eneisyou.redis.enabled:false}") boolean redisEnabled
    ) {
        this.redisRepositoryProvider = redisRepositoryProvider;
        this.redisEnabled = redisEnabled;
    }

    /**
     * 【作用】记录一次访客与数字分身的对话轮次，返回更新后的会话快照。
     */
    public TwinSessionRedisEntity recordTurn(String sessionId, String question, String answer) {
        String safeSessionId = (sessionId == null || sessionId.isBlank()) ? "anonymous" : sessionId.trim();
        TwinSessionRedisEntity previous = findById(safeSessionId).orElse(null);
        int nextTurn = previous == null ? 1 : previous.getTurnCount() + 1;
        String preview = answer.length() > 120 ? answer.substring(0, 120) + "..." : answer;

        TwinSessionRedisEntity updated = TwinSessionRedisEntity.builder()
                .sessionId(safeSessionId)
                .lastQuestion(question)
                .lastAnswerPreview(preview)
                .turnCount(nextTurn)
                .updatedAt(Instant.now())
                .ttlSeconds(DEFAULT_TTL_SECONDS)
                .build();

        if (redisEnabled) {
            TwinSessionRedisRepository repo = redisRepositoryProvider.getIfAvailable();
            if (repo != null) {
                try {
                    return repo.save(updated);
                } catch (Exception ex) {
                    log.warn("[TwinSession] Redis @RedisHash 写入失败，已自动降级为内存存储 err={}", ex.getMessage());
                }
            }
        }
        fallbackMemoryStore.put(safeSessionId, updated);
        return updated;
    }

    /**
     * 【作用】查询指定会话上下文（供多轮问答或单元测试断言）。
     */
    public Optional<TwinSessionRedisEntity> findById(String sessionId) {
        if (redisEnabled) {
            TwinSessionRedisRepository repo = redisRepositoryProvider.getIfAvailable();
            if (repo != null) {
                try {
                    return repo.findById(sessionId);
                } catch (Exception ex) {
                    log.warn("[TwinSession] Redis @RedisHash 读取失败，回退内存存储 err={}", ex.getMessage());
                }
            }
        }
        return Optional.ofNullable(fallbackMemoryStore.get(sessionId));
    }
}
