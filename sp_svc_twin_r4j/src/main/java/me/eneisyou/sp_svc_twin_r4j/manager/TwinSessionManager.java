package me.eneisyou.sp_svc_twin_r4j.manager;

import lombok.extern.slf4j.Slf4j;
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
 * 【L1 文件定位】数字分身会话持久化管理器（日本及全球企业生产主流路线：{@code StringRedisTemplate} + Jackson 3 JSON + 显式 {@code Duration} TTL）
 * <p>
 * - 为什么日本与全球大多数真实生产项目都偏爱 {@code StringRedisTemplate} + 显式 JSON，而不是 Spring Data Redis 的 {@code @RedisHash}？
 *   1) <b>Key 命名 100% 可控透明</b>：本类严格使用 {@code twin:session:<sessionId>} 这一条干净清晰的规范键，
 *      没有任何框架私下偷偷生成的辅助 Set 索引键或幽灵键（{@code @RedisHash} 默认会为每条记录额外维护全量主键 Set 与 {@code :phantom} 过期副本键，
 *      在高并发业务里极易导致 Redis 内存隐性膨胀，且过期清理高度依赖 Redis Keyspace Notifications 配置）；
 *   2) <b>值内容直观易排查</b>：值就是人类可直接阅读的标准 JSON 字符串，半夜线上值班排查故障时，运维同学直接执行一句
 *      {@code redis-cli GET twin:session:bob@tech.co} 就能一眼看清全部字段，而不需要面对乱码 JDK 字节序列化或晦涩的 Hash 元数据；
 *   3) <b>TTL 过期语义清晰可靠</b>：每次写入直接通过原子命令 {@code opsForValue().set(key, json, Duration.ofMinutes(30))} 一次性同时写入
 *      数据和 30 分钟过期时间，每次新对话到来自动覆盖刷新 TTL，彻底杜绝“值写进去了但 EXPIRE 没执行导致永不过期”的内存泄漏隐患。
 * - 双模高可用设计：
 *   * 当 {@code me.eneisyou.sp-svc-twin.redis-enabled=true} 且容器中存在 {@link StringRedisTemplate} 时，读写外部 Redis 集群；
 *   * 当该开关为 {@code false}（本地开发、单元测试与 Serverless 零中间件模式默认状态）或外部 Redis 发生网络闪断时，
 *     自动平滑降级到进程内 {@link ConcurrentHashMap}，保证数字分身核心对话主链路永不因缓存层异常而中断。
 * - 上下游引用：
 *   * 上游调用方：{@link me.eneisyou.sp_svc_twin_r4j.service.TwinChatService#chat} 在每次对话结束时记录会话轮次；
 *   * 序列化组件：使用 Spring Boot 4.2 默认自动装配的 Jackson 3 {@link JsonMapper}（位于 {@code tools.jackson.databind.json} 包下）。
 */
// 【注解】@Slf4j：Lombok 编译期日志注入注解，自动为本类生成私有的 SLF4J Logger 字段，用于在 Redis 写入失败或反序列化异常时输出清晰的降级告警日志。
@Slf4j
// 【注解】@Component：将本会话管理器注册为 Spring 容器托管的单例组件，供 TwinChatService 构造器注入，同时也便于在集成测试中直接注入核查会话快照。
@Component
public class TwinSessionManager {

    /**
     * 【作用】统一规范 Redis 键前缀，严格遵循「业务域:实体类型:唯一标识」的企业级 Redis 命名约定，便于监控分片与按前缀巡检。
     */
    public static final String KEY_PREFIX = "twin:session:";

    /**
     * 【作用】单会话滑动过期时长固定为 30 分钟，每次访客发起新一轮对话都会重新写入并续期 30 分钟，不活跃会话自动由 Redis 回收内存。
     */
    public static final Duration SESSION_TTL = Duration.ofMinutes(30);

    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final JsonMapper jsonMapper;
    private final boolean redisEnabled;
    // 进程内线程安全内存降级容器：当未开启外部 Redis 或 Redis 短暂不可达时接管会话读写，确保主业务零报错降级运行
    private final ConcurrentHashMap<String, TwinSessionSnapshot> fallbackMemoryStore = new ConcurrentHashMap<>();

    /**
     * 【作用】Spring 容器主构造器，显式注入可选的 {@link StringRedisTemplate}、Spring Boot 4.2 自动装配的 Jackson 3 {@link JsonMapper}
     * 以及 Redis 启用开关，满足多构造器场景下的唯一自动装配约定。
     */
    // 【注解】@Autowired：因为本类同时提供了一个方便纯单元测试使用的两参数构造器，所以必须在主构造器上显式标注 @Autowired，明确指示 Spring 容器优先选用此构造器完成依赖注入。
    @Autowired
    public TwinSessionManager(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            JsonMapper jsonMapper,
            // 【注解】@Value：从 application.yaml 读取 me.eneisyou.sp-svc-twin.redis-enabled 开关，未配置时默认回退为 false，确保无 Redis 环境也能零依赖直接启动。
            @Value("${me.eneisyou.sp-svc-twin.redis-enabled:false}") boolean redisEnabled
    ) {
        this.redisTemplateProvider = redisTemplateProvider;
        this.jsonMapper = jsonMapper != null ? jsonMapper : JsonMapper.builder().build();
        this.redisEnabled = redisEnabled;
    }

    /**
     * 【作用】面向纯 Mockito 单元测试的便捷构造器，内部自动构建默认 Jackson 3 {@link JsonMapper} 实例，无需启动 Spring 容器即可直接验证序列化与内存降级逻辑。
     */
    public TwinSessionManager(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            boolean redisEnabled
    ) {
        this(redisTemplateProvider, JsonMapper.builder().build(), redisEnabled);
    }

    /**
     * 【作用】记录访客与数字分身完成的一次对话轮次，自动累计轮数并刷新 30 分钟滑动 TTL；无论 Redis 是否在线都返回最新的不可变快照。
     */
    public TwinSessionSnapshot recordTurn(String sessionId, String question, String answer) {
        String safeSessionId = normalizeSessionId(sessionId);
        TwinSessionSnapshot previous = findById(safeSessionId).orElse(null);
        int nextTurn = previous == null ? 1 : previous.turnCount() + 1;
        String safeAnswer = answer == null ? "" : answer;
        String preview = safeAnswer.length() > 120 ? safeAnswer.substring(0, 120) + "..." : safeAnswer;

        TwinSessionSnapshot updated = new TwinSessionSnapshot(
                safeSessionId,
                question,
                preview,
                nextTurn,
                Instant.now()
        );

        if (redisEnabled) {
            StringRedisTemplate redisTemplate = redisTemplateProvider != null
                    ? redisTemplateProvider.getIfAvailable()
                    : null;
            if (redisTemplate != null) {
                try {
                    String redisKey = buildRedisKey(safeSessionId);
                    // 使用 Jackson 3 JsonMapper 将不可变 Java 25 Record 序列化为标准可读 JSON 字符串，并原子写入且续期 30 分钟 TTL
                    String payloadJson = jsonMapper.writeValueAsString(updated);
                    redisTemplate.opsForValue().set(redisKey, payloadJson, SESSION_TTL);
                    return updated;
                } catch (Exception ex) {
                    log.warn("[TwinSession][R4J] StringRedisTemplate 写入或序列化失败，已自动降级为本地内存存储 sessionId={} err={}",
                            safeSessionId, ex.getMessage());
                }
            }
        }
        fallbackMemoryStore.put(safeSessionId, updated);
        return updated;
    }

    /**
     * 【作用】按规范会话标识查询最近保存的会话快照；优先尝试从外部 Redis 读取并反序列化 JSON，异常或未启用 Redis 时自动回退本地内存表。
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
                    log.warn("[TwinSession][R4J] StringRedisTemplate 读取或反序列化失败，已自动回退本地内存存储 sessionId={} err={}",
                            safeSessionId, ex.getMessage());
                }
            }
        }
        return Optional.ofNullable(fallbackMemoryStore.get(safeSessionId));
    }

    /**
     * 【作用】按统一企业级命名规范拼接最终 Redis 物理键名（形如 {@code twin:session:bob@tech.co}），方便调用方与测试精准核对键名。
     */
    public String buildRedisKey(String sessionId) {
        return KEY_PREFIX + normalizeSessionId(sessionId);
    }

    private String normalizeSessionId(String sessionId) {
        return (sessionId == null || sessionId.isBlank()) ? "anonymous" : sessionId.trim();
    }
}
