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
 * 【文件定位】数字分身会话持久化管理器（sp_svc_twin_vt/.../manager/TwinSessionManager.java）
 * <p>
 * - 所属层级：后端通用能力管理层（manager/），专门负责对接外部 Redis 缓存并处理故障降级。
 * - 【作用与原理】
 *   负责把每位访客与数字分身的最近一轮问答快照保存起来，并在每次新提问时自动续期 30 分钟：
 *   1. 当 {@code me.eneisyou.sp-svc-twin.redis-enabled=true} 且容器中存在 {@link StringRedisTemplate} 时，
 *      用 Jackson 3 的 {@link JsonMapper} 把 {@link TwinSessionSnapshot} 转成人类可读的标准 JSON，
 *      写入规范键 {@code twin:session:<sessionId>} 并通过一条原子命令同时设置 30 分钟过期时间；
 *   2. 当开关关闭（本地开发或无中间件模式默认状态）或外部 Redis 发生断网闪断时，
 *      自动切回进程内的 {@link ConcurrentHashMap}，确保对话主流程绝不因缓存故障而报错；
 *   3. 在 {@link #recordTurn} 中不额外接收 {@code traceId} 形参，直接调用 {@link TwinTraceContext#currentTraceId()}
 *      从当前 Java 25 虚拟线程的 {@code ScopedValue} 作用域安全读取本次请求追踪号并写进快照和告警日志。
 * - 【对比学习】
 *   1. <b>相比 {@code sp_svc_twin_r4j}</b>：两套模块统一采用 {@code StringRedisTemplate} + Jackson 3 JSON 的生产主流方案，
 *      本模块额外借助 Java 25 {@code ScopedValue} 在 {@link TwinSessionSnapshot} 中无参数记录 {@code lastTraceId}，方便从 Redis 反向检索日志；
 *   2. <b>为什么真实生产项目几乎都用 {@code StringRedisTemplate} + 显式 JSON，而不是 Spring Data Redis 的 {@code @RedisHash}？</b>
 *      <ul>
 *        <li><b>Key 命名 100% 透明可控</b>：这里只写入 {@code twin:session:<id>} 一条干净的键，不会像 {@code @RedisHash}
 *            那样在背后偷偷多建一堆全量主键 Set 索引和 {@code :phantom} 幽灵过期键，避免 Redis 内存莫名膨胀；</li>
 *        <li><b>运维排查直观</b>：值就是明文 UTF-8 JSON，线上值班执行 {@code redis-cli GET twin:session:bob@tech.co} 就能直接看清 {@code turnCount} 与 {@code lastTraceId}；</li>
 *        <li><b>过期时间原子生效</b>：通过 {@code set(key, json, SESSION_TTL)} 一次性完成写入和设过期时间，杜绝忘设过期导致内存泄漏。</li>
 *      </ul>
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code redisTemplateProvider}：由 {@code spring-boot-starter-data-redis} 自动配置注册的 {@link StringRedisTemplate}，
 *         这里用 {@link ObjectProvider} 包装成可选注入，防止无 Redis 环境启动报错；</li>
 *     <li>{@code jsonMapper}：Spring Boot 4.2 自动装配的 Jackson 3 核心序列化器（位于 {@code tools.jackson.databind.json} 包下）；</li>
 *     <li>{@code redisEnabled}：通过 {@code @Value} 读取 {@code application.yaml} 中的 {@code me.eneisyou.sp-svc-twin.redis-enabled}。</li>
 *   </ul>
 * - 【调用链路】
 *   {@code TwinController#chat}（写入 {@code ScopedValue}）→ {@code TwinChatService#chat} 每轮回答生成后调用 {@link #recordTurn} →
 *   内部读取 {@link TwinTraceContext#currentTraceId()} 并写入 Redis 或本地内存降级表 →
 *   后续轮次和集成测试可通过 {@link #findById} 读取最新轮次、回答预览与 {@code lastTraceId}。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期生成静态日志字段 `log`，用于在 Redis 读写失败并切回内存兜底时打印带 `traceId` 的告警。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：将本管理器注册为 Spring 容器单例 Bean，供 `TwinChatService` 构造器注入和集成测试直接断言。
@Component
public class TwinSessionManager {

    // =========================================================================
    // 【分区】Redis 键前缀、过期时长常量与注入依赖字段
    // =========================================================================

    /**
     * 【作用与原理】统一的 Redis 键前缀，遵守“业务模块:数据类型:唯一编号”的常见命名习惯，便于线上按前缀监控和清理。
     */
    public static final String KEY_PREFIX = "twin:session:";

    /**
     * 【作用与原理】单次会话的滑动过期时长为 30 分钟；每次收到同一位访客的新提问都会覆盖写入并重新计时 30 分钟。
     */
    public static final Duration SESSION_TTL = Duration.ofMinutes(30);

    // 【依赖来源】可选的 `StringRedisTemplate` 提供者（由 Spring Data Redis 自动装配，未启用或测试时允许为空）
    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    // 【依赖来源】Spring Boot 4.2 自动装配的 Jackson 3 `JsonMapper` 单例 Bean
    private final JsonMapper jsonMapper;
    // 【依赖来源】来自 `application.yaml` 的布尔开关，决定是否真正访问外部 Redis
    private final boolean redisEnabled;
    // 【作用与原理】本地进程内线程安全内存降级表：当未开启外部 Redis 或 Redis 短暂不可达时接管会话读写，保障主业务不断线
    private final ConcurrentHashMap<String, TwinSessionSnapshot> fallbackMemoryStore = new ConcurrentHashMap<>();

    // =========================================================================
    // 【分区】构造器（Spring 容器主构造器 + 纯单元测试便捷构造器）
    // =========================================================================

    /**
     * 【作用与原理】供 Spring 容器自动注入使用的主构造器。
     * 【避坑提醒】因为本类同时重载了下面那个两参数的测试构造器，如果这里不显式写 {@code @Autowired}，
     * Spring 启动时就不知道该选哪一个构造器来创建 Bean，会直接启动失败！
     */
    // 【注解】@Autowired（来自 Spring Framework）：在多构造器类中明确指定由 Spring 使用当前构造器完成依赖注入。
    // 【规则级别】[框架强制] 只有一个构造器时可省略 `@Autowired`；一旦存在多个构造器，必须用 `@Autowired` 指明主构造器。
    @Autowired
    public TwinSessionManager(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            JsonMapper jsonMapper,
            // 【注解】@Value（来自 Spring Framework）：读取 `me.eneisyou.sp-svc-twin.redis-enabled`，未配置时默认 `false`。
            @Value("${me.eneisyou.sp-svc-twin.redis-enabled:false}") boolean redisEnabled
    ) {
        this.redisTemplateProvider = redisTemplateProvider;
        this.jsonMapper = jsonMapper != null ? jsonMapper : JsonMapper.builder().build();
        this.redisEnabled = redisEnabled;
    }

    /**
     * 【作用与原理】供纯 Mockito 单元测试直接 {@code new} 的两参数便捷构造器，内部自动创建默认 Jackson 3 {@link JsonMapper}。
     */
    public TwinSessionManager(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            boolean redisEnabled
    ) {
        this(redisTemplateProvider, JsonMapper.builder().build(), redisEnabled);
    }

    // =========================================================================
    // 【分区】会话写入、查询与键名拼接方法
    // =========================================================================

    /**
     * 【作用与原理】记录一次最新问答，同时从 Java 25 {@link TwinTraceContext} 自动读取当前请求追踪号，
     * 把历史轮次加 1、截取不超过 120 字的回答预览，并优先写入 Redis（同步刷新 30 分钟 TTL）；
     * 如果未开启 Redis 或写入抛异常，则自动保存到本地内存表并把新快照返回给调用方。
     * 【数据流向】会话标识 + 问题 + 回答 + {@code ScopedValue} 追踪号 → 查旧轮次算出 {@code nextTurn} →
     * 组装不可变 {@link TwinSessionSnapshot} → Jackson 3 转 JSON 写入 {@code twin:session:<id>}（失败则写入 {@code fallbackMemoryStore}）→ 返回新快照。
     */
    public TwinSessionSnapshot recordTurn(String sessionId, String question, String answer) {
        String safeSessionId = normalizeSessionId(sessionId);
        // 无需多传形参：直接从当前虚拟线程作用域安全读取由 TwinController 放进去的 traceId，单测未设置时自动返回 "local-test"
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
                    // 用 Jackson 3 把 Java 25 record 转成标准 JSON 字符串，并通过单条原子命令写入数据及 30 分钟过期时间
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
     * 【作用与原理】根据规范会话编号查询最近保存的快照；优先读 Redis 并用 Jackson 3 解析 JSON，未开 Redis 或读失败时自动回退本地内存表。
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
     * 【作用与原理】按统一命名规范拼接最终 Redis 物理键名（例如 {@code twin:session:bob@tech.co}），方便调用方和测试核对。
     */
    public String buildRedisKey(String sessionId) {
        return KEY_PREFIX + normalizeSessionId(sessionId);
    }

    private String normalizeSessionId(String sessionId) {
        return (sessionId == null || sessionId.isBlank()) ? "anonymous" : sessionId.trim();
    }
}
