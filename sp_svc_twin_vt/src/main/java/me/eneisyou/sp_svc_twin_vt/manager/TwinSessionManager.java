package me.eneisyou.sp_svc_twin_vt.manager;

import lombok.extern.slf4j.Slf4j;
import me.eneisyou.sp_svc_twin_vt.context.TwinTraceContext;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【L1 文件定位】数字分身会话持久化管理器（{@code StringRedisTemplate} + Jackson 3 JSON + 显式 {@code Duration} TTL + {@code ScopedValue} 读取）
 * <p>
 * - 为什么日本与全球一线生产团队几乎都倾向于使用 {@code StringRedisTemplate} + 显式 JSON，而不是 Spring Data Redis 的 {@code @RedisHash}？
 *   1) <b>数据结构完全透明、杜绝隐藏索引键</b>：{@code @RedisHash} 会在 Redis 里偷偷写入主键索引 Set 以及用于监听过期的
 *      {@code :phantom} 影子键，一旦生产环境未开启 Keyspace Notifications，就会留下大量永不清理的僵尸索引造成内存泄漏；
 *      而 {@code StringRedisTemplate} 只写入你亲手指定的 {@code twin:session:<sessionId>} 单条字符串键，干净利落零副作用；
 *   2) <b>运维排障一目了然</b>：值内容是 Spring Boot 4.2 默认 Jackson 3 输出的标准可读 JSON，排查线上问题时只需在终端执行
 *      {@code redis-cli GET twin:session:<id>} 就能直接看到 {@code turnCount} 与 {@code lastTraceId} 等明文字段；
 *   3) <b>原子写入与滑动续期一步到位</b>：通过 {@code opsForValue().set(key, json, Duration.ofMinutes(30))} 把数据写入与
 *      30 分钟过期时间合并成单条原子命令，每完成一轮新对话自动覆盖刷新有效期，绝不会出现无 TTL 永久滞留键。
 * - JDK 25 {@link ScopedValue} 联动亮点：
 *   本管理器在 {@link #recordTurn(String, String, String)} 方法签名中完全没有接收 {@code traceId} 参数，
 *   而是直接调用 {@link TwinTraceContext#currentTraceId()} 从当前虚拟线程作用域安全读取并写入快照与告警日志，
 *   完整呈现从 Controller -> Service -> Manager 的零参数污染链路透传！
 * - 上下游引用：
 *   * 上游调用方：{@link me.eneisyou.sp_svc_twin_vt.service.TwinChatService#chat}；
 *   * 链路上下文：{@link TwinTraceContext}；
 *   * 序列化引擎：Spring Boot 4.2 自动装配的 Jackson 3 {@link JsonMapper}。
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期注入 Logger 用于记录附带 traceId 的 Redis 写入或降级告警日志。
@Slf4j
// 【注解】@Component：将本会话管理器注册为 Spring 容器单例 Bean，供 TwinChatService 构造器注入，并支持集成测试直接注入断言会话内容。
@Component
public class TwinSessionManager {

    /**
     * 【作用】企业级规范 Redis 键命名空间前缀，所有数字分身会话统一收口在 {@code twin:session:} 之下便于监控与清理。
     */
    public static final String KEY_PREFIX = "twin:session:";

    /**
     * 【作用】会话滑动有效期固定为 30 分钟，每次访客发起新对话都会重新覆盖写入以实现无感自动续期。
     */
    public static final Duration SESSION_TTL = Duration.ofMinutes(30);

    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final JsonMapper jsonMapper;
    private final boolean redisEnabled;
    // 无外部 Redis 或 Redis 瞬时不可达时的进程内兜底并发 Map，确保本地开发、自动化测试与 Serverless 零依赖模式始终高可用
    private final ConcurrentHashMap<String, TwinSessionSnapshot> fallbackMemoryStore = new ConcurrentHashMap<>();

    /**
     * 【作用】Spring 容器依赖注入主构造器，接收可选的 {@link StringRedisTemplate}、Jackson 3 {@link JsonMapper} 与 Redis 启用开关。
     */
    // 【注解】@Autowired：因为本类额外重载了供纯 Mockito 单元测试直接调用的两参便捷构造器，必须在此显式标注 @Autowired 指引 Spring 选用完整构造器装配依赖。
    @Autowired
    public TwinSessionManager(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            JsonMapper jsonMapper,
            // 【注解】@Value：从 application.yaml 读取 me.eneisyou.sp-svc-twin.redis-enabled 开关，默认 false 走本地内存兜底，开启后即切换真实 Redis 持久化。
            @Value("${me.eneisyou.sp-svc-twin.redis-enabled:false}") boolean redisEnabled
    ) {
        this.redisTemplateProvider = redisTemplateProvider;
        this.jsonMapper = jsonMapper != null ? jsonMapper : JsonMapper.builder().build();
        this.redisEnabled = redisEnabled;
    }

    /**
     * 【作用】面向纯 Mockito 单元测试的便捷构造器，内部直接通过 {@code JsonMapper.builder().build()} 构造 Jackson 3 序列化器。
     */
    public TwinSessionManager(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            boolean redisEnabled
    ) {
        this(redisTemplateProvider, JsonMapper.builder().build(), redisEnabled);
    }

    /**
     * 【作用】记录本轮对话上下文并同步捕获当前 Java 25 {@link ScopedValue} 链路追踪号，同时在启用 Redis 时写入规范键并续期 30 分钟 TTL。
     */
    public TwinSessionSnapshot recordTurn(String sessionId, String question, String answer) {
        String safeSessionId = normalizeSessionId(sessionId);
        // 零形参透传：从当前虚拟线程作用域安全读取由 TwinController 放进去的 traceId，单元测试未设置时自动回退为 "local-test"
        String traceId = TwinTraceContext.currentTraceId();
        TwinSessionSnapshot previous = findById(safeSessionId).orElse(null);
        int nextTurn = previous == null ? 1 : previous.turnCount() + 1;
        String safeAnswer = answer == null ? "" : answer;
        String preview = safeAnswer.length() > 120 ? safeAnswer.substring(0, 120) + "..." : safeAnswer;

        TwinSessionSnapshot updated = new TwinSessionSnapshot(
                safeSessionId,
                question,
                preview,
                nextTurn,
                traceId,
                Instant.now()
        );

        if (redisEnabled) {
            StringRedisTemplate redisTemplate = redisTemplateProvider != null
                    ? redisTemplateProvider.getIfAvailable()
                    : null;
            if (redisTemplate != null) {
                try {
                    String redisKey = buildRedisKey(safeSessionId);
                    String payloadJson = jsonMapper.writeValueAsString(updated);
                    redisTemplate.opsForValue().set(redisKey, payloadJson, SESSION_TTL);
                    return updated;
                } catch (Exception ex) {
                    log.warn("[TwinSession][VT][traceId={}] StringRedisTemplate 写入失败，已自动降级为本地内存存储 sessionId={} err={}",
                            traceId, safeSessionId, ex.getMessage());
                }
            }
        }
        fallbackMemoryStore.put(safeSessionId, updated);
        return updated;
    }

    /**
     * 【作用】按规范会话标识查询最近一次保存的会话快照，优先走 {@link StringRedisTemplate} 读取 JSON 并用 Jackson 3 还原，异常时回落本地内存表。
     */
    public Optional<TwinSessionSnapshot> findById(String sessionId) {
        String safeSessionId = normalizeSessionId(sessionId);
        if (redisEnabled) {
            StringRedisTemplate redisTemplate = redisTemplateProvider != null
                    ? redisTemplateProvider.getIfAvailable()
                    : null;
            if (redisTemplate != null) {
                try {
                    String json = redisTemplate.opsForValue().get(buildRedisKey(safeSessionId));
                    if (json == null || json.isBlank()) {
                        return Optional.empty();
                    }
                    return Optional.of(jsonMapper.readValue(json, TwinSessionSnapshot.class));
                } catch (Exception ex) {
                    log.warn("[TwinSession][VT][traceId={}] StringRedisTemplate 读取失败，已自动回退本地内存存储 sessionId={} err={}",
                            TwinTraceContext.currentTraceId(), safeSessionId, ex.getMessage());
                }
            }
        }
        return Optional.ofNullable(fallbackMemoryStore.get(safeSessionId));
    }

    /**
     * 【作用】拼接遵循规范的 Redis 物理键名（{@code twin:session:<sessionId>}），避免不同调用处手写字符串拼接产生错别字。
     */
    public String buildRedisKey(String sessionId) {
        return KEY_PREFIX + normalizeSessionId(sessionId);
    }

    private String normalizeSessionId(String sessionId) {
        return (sessionId == null || sessionId.isBlank()) ? "anonymous" : sessionId.trim();
    }
}
