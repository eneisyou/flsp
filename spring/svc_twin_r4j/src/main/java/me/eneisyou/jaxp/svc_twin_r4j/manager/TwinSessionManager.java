package me.eneisyou.jaxp.svc_twin_r4j.manager;

// 导入 Lombok 日志注解，编译期自动生成 private static final Logger log 字段
import lombok.extern.slf4j.Slf4j;
// 导入 Spring 可选依赖延迟提供器接口，允许在关闭 Redis 或纯单测环境中安全注入空提供器而不阻断启动
import org.springframework.beans.factory.ObjectProvider;
// 导入 Spring 依赖注入注解，用于在存在多个构造器时明确指定容器主构造器
import org.springframework.beans.factory.annotation.Autowired;
// 导入 Spring 配置属性注入注解，用于读取 me.eneisyou.jaxp.twin.redis-enabled 布尔开关
import org.springframework.beans.factory.annotation.Value;
// 导入 Spring Data Redis 专用于 UTF-8 字符串键值的操作模板（不附加 Java 原生二进制序列化头）
import org.springframework.data.redis.core.StringRedisTemplate;
// 导入 Spring 通用组件注解，将本管理器注册为容器单例 Bean
import org.springframework.stereotype.Component;
// 导入 Jackson 3（Spring Boot 4.2 默认版本）的核心 JSON 映射器，位于 tools.jackson.databind.json 包下
import tools.jackson.databind.json.JsonMapper;

// 导入 Java 标准时间段与 UTC 时间戳类型
import java.time.Duration;
import java.time.Instant;
// 导入 Java 标准 Optional 容器，明确表达按 sessionId 查询可能不存在历史快照
import java.util.Optional;
// 导入线程安全哈希表，作为关闭外部 Redis 或 Redis 临时故障时的本地内存降级存储
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【文件定位】数字分身短期会话持久化管理器（spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/manager/TwinSessionManager.java）
 *
 * - 所属层级：后端 AI 数字分身域（Resilience4j 路线）-&gt; 通用能力管理层（{@code manager/}），封装 Redis 读写与本地内存降级逻辑。
 * - 【作用与原理】
 *   负责为每位访客持久化最近一轮问答快照，并在每次新提问时将过期时间续期为 30 分钟：
 *   1. 当配置 {@code me.eneisyou.jaxp.twin.redis-enabled=true} 且容器中存在 {@link StringRedisTemplate} 时，
 *      使用 Jackson 3 的 {@link JsonMapper} 将 {@link TwinSessionSnapshot} 序列化为明文 UTF-8 JSON，
 *      通过 {@code opsForValue().set(key, json, SESSION_TTL)} 以单条 Redis 原子命令（{@code SET ... PX}）同时完成写入与 30 分钟过期设置；
 *   2. 当开关为 {@code false}（如零容器离线单测）或外部 Redis 网络超时/闪断抛异常时，自动回退到进程内 {@link ConcurrentHashMap}，
 *      保证数字分身问答主流程不因缓存故障报错。
 * - 【对比学习】
 *   1. <b>对比对照组 `spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/manager/TwinSessionManager.java`</b>：
 *      两套模块的 Redis 键规范、TTL 与降级策略完全对称；区别在于 {@code svc_twin_vt} 额外从 Java 25 {@code ScopedValue} 读取 {@code lastTraceId} 写入快照，而本类仅存 5 个业务字段；
 *   2. <b>为什么选 `StringRedisTemplate` + 显式 JSON，而不是 Spring Data Redis `@RedisHash` Repository？</b>
 *      - <b>键空间可控</b>：只写入 {@code twin:session:<id>} 单个键，不产生 {@code @RedisHash} 背后附带的全量主键 Set 索引和 {@code :phantom} 幽灵过期键；
 *      - <b>运维可直接排查</b>：值为标准 UTF-8 JSON，{@code redis-cli GET twin:session:<id>} 可直接阅读全部字段；
 *      - <b>TTL 原子写入</b>：写入与设 30 分钟过期时间在单条命令中完成，杜绝永久残留键。
 * - 【多对多关联文件】
 *   * 配置开关来源：
 *     - 生产总装：{@code spring/app_jpa/src/main/resources/application.yml}（<code>me.eneisyou.jaxp.twin.redis-enabled: ${TWIN_REDIS_ENABLED:true}</code>）
 *     - 离线单测：{@code spring/svc_twin_r4j/vmodel/d_put/resources/application.yml}（{@code redis-enabled: false}）
 *     - 真容器集成测试：{@code spring/svc_twin_r4j/vmodel/e_sit/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jRedisIT.java}（显式覆写为 {@code true}）
 *   * 上游调用方：{@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java}（{@code chat()} 末尾调用 {@code recordTurn()}）
 *   * 关联值对象：{@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/manager/TwinSessionSnapshot.java}
 */
// 【注解】@Slf4j（来自 Lombok）：
//   作用与效果：在编译阶段自动生成 private static final Logger log = LoggerFactory.getLogger(TwinSessionManager.class)。
//   等效说明：与手写 SLF4J Logger 声明完全等效，用于输出 Redis 故障降级告警日志。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：
//   作用与效果：声明本类为 Spring 托管单例 Bean，容器启动时自动扫描并实例化，供 service/TwinChatService.java 构造器注入及集成测试 @Autowired 注入。
//   等效说明：底层与 @Service、@Repository 等效；本类属于对接外部缓存与降级的通用能力管理层（manager/），按分层语义使用 @Component。
@Component
public class TwinSessionManager {

    // =========================================================================
    // 【分区】Redis 物理键前缀常量、过期时长常量与注入依赖字段
    // =========================================================================

    /**
     * 【作用与原理】统一的 Redis 键名前缀，遵循“业务域:资源类型:唯一标识”命名规范（最终键形如 {@code twin:session:bob@tech.co}），
     * 在云托管 Redis（阿里云 Tair）中与 {@code jaxp:cache:}（简历缓存）和 {@code jaxp:session}（管理台登录态）严格隔离。
     */
    public static final String KEY_PREFIX = "twin:session:";

    /**
     * 【作用与原理】单次会话的滑动过期时长为 30 分钟（1800 秒）；同一访客每次新提问都会覆盖旧值并重新计时 30 分钟。
     */
    public static final Duration SESSION_TTL = Duration.ofMinutes(30);

    // 作用：保存可选的 StringRedisTemplate 延迟提供器（来源为 spring-boot-starter-data-redis 自动装配）；
    // 使用 ObjectProvider 包装后，在未配置 Redis 或纯单测传入 null 时不会阻断启动。
    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;

    // 作用：保存 Jackson 3 核心序列化器（来源为 Spring Boot 4.2 自动装配的 tools.jackson.databind.json.JsonMapper Bean）；
    // Jackson 3 读写方法抛出非受检 JacksonException，可直接由外层 catch (Exception) 统一降级。
    private final JsonMapper jsonMapper;

    // 作用：保存是否启用外部 Redis 的运行期布尔开关（读取自配置项 me.eneisyou.jaxp.twin.redis-enabled）。
    private final boolean redisEnabled;

    // 作用：进程内线程安全降级存储表（键为规范化后的 sessionId，值为最新 TwinSessionSnapshot）；
    // 仅在 redisEnabled == false、容器中无 StringRedisTemplate 或 Redis 读写抛出异常时接管会话数据。
    private final ConcurrentHashMap<String, TwinSessionSnapshot> fallbackMemoryStore = new ConcurrentHashMap<>();

    // =========================================================================
    // 【分区】构造器（Spring 容器注入主构造器 + 纯单元测试便捷构造器）
    // =========================================================================

    /**
     * 【作用与原理】供 Spring 容器自动装配 Bean 时调用的三参数主构造器。
     * 【避坑提醒】由于下方重载了一个供纯单元测试使用的两参数构造器，此处必须显式标注 {@code @Autowired}，
     * 否则 Spring 在存在多个构造器时无法抉择应调用哪一个，会直接导致启动失败。
     *
     * @param redisTemplateProvider 来自 {@code spring-boot-starter-data-redis} 自动配置的可选 {@link StringRedisTemplate} 提供器（允许返回 {@code null}）
     * @param jsonMapper            来自 Spring Boot 4.2 自动配置的 Jackson 3 {@link JsonMapper} 单例 Bean（为 {@code null} 时自动构建默认实例兜底）
     * @param redisEnabled          来自配置项 {@code me.eneisyou.jaxp.twin.redis-enabled}（定义于 {@code spring/app_jpa/src/main/resources/application.yml} 或 {@code spring/svc_twin_r4j/vmodel/d_put/resources/application.yml}）的布尔开关，未配置时默认 {@code false}
     */
    // 【注解】@Autowired（来自 Spring Framework）：
    //   作用与效果：明确指定 Spring 容器实例化 TwinSessionManager 时必须使用本 3 参数构造器完成依赖注入。
    //   等效说明：单构造器类可省略本注解，也可改用 Jakarta 标准注解 @Inject 达到同等效果。
    //   【规则级别】《框架强制》 多构造器 Bean 类必须使用 @Autowired 指定唯一主构造器。
    @Autowired
    public TwinSessionManager(
            // 参数含义：可选的 StringRedisTemplate 延迟提供器，来源为 Spring Data Redis 自动配置（测试中可传 mock 或 null）
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            // 参数含义：Jackson 3 JSON 序列化器，来源为 Spring Boot 4.2 自动配置（为 null 时内部以 JsonMapper.builder().build() 兜底）
            JsonMapper jsonMapper,
            // 【注解】@Value（来自 Spring Framework）：
            //   作用与效果：从 Spring Environment 解析配置键 me.eneisyou.jaxp.twin.redis-enabled；冒号后的 false 为未配置时的默认值。
            //   等效说明：等价于编写 @ConfigurationProperties 绑定类；此处仅 1 个布尔开关，使用 @Value 更简洁。
            // 参数含义：是否启用外部 Redis 持久化会话快照的布尔开关（生产默认 true，单测默认 false）
            @Value("${me.eneisyou.jaxp.twin.redis-enabled:false}") boolean redisEnabled
    ) {
        // 保存可选 Redis 模板提供器引用
        this.redisTemplateProvider = redisTemplateProvider;
        // 保存 Jackson 3 映射器；外部手动构造传入 null 时兜底创建默认映射器避免空指针
        this.jsonMapper = jsonMapper != null ? jsonMapper : JsonMapper.builder().build();
        // 保存外部 Redis 开关状态
        this.redisEnabled = redisEnabled;
    }

    /**
     * 【作用与原理】供纯 Mockito 单元测试（如 {@code spring/svc_twin_r4j/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jChatServiceTest.java}）
     * 直接 {@code new TwinSessionManager(null, false)} 使用的便捷构造器，内部自动创建默认 Jackson 3 {@link JsonMapper}。
     *
     * @param redisTemplateProvider 可选的 {@link StringRedisTemplate} 提供器（纯内存单测传 {@code null}）
     * @param redisEnabled          是否开启外部 Redis 读写（纯内存单测传 {@code false}，Mock Redis 单测传 {@code true}）
     */
    public TwinSessionManager(
            // 参数含义：可选的 StringRedisTemplate 提供器（通常由单元测试传入 null 或 Mockito 替身）
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            // 参数含义：是否启用外部 Redis 分支的测试开关
            boolean redisEnabled
    ) {
        // 委托调用主构造器，并自动构造默认的 Jackson 3 JsonMapper 实例
        this(redisTemplateProvider, JsonMapper.builder().build(), redisEnabled);
    }

    // =========================================================================
    // 【分区】会话快照写入、查询与物理键名拼接方法
    // =========================================================================

    /**
     * 【作用与原理】记录访客刚刚完成的这一轮问答：
     * 1. 清洗会话标识并通过 [#findById(String)] 读取上一轮快照，计算递增后的 {@code turnCount}（首次为 1）；
     * 2. 将超过 120 字符的回答正文截断为预览摘要，组装不可变 {@link TwinSessionSnapshot}；
     * 3. 若已开启 Redis 且 {@code StringRedisTemplate} 可用，则序列化为明文 JSON 并连同 30 分钟 TTL 原子写入 Redis；
     *    否则（或 Redis 写入抛异常时）打印告警日志并写入进程内 {@code fallbackMemoryStore}，保证问答不中断。
     *
     * @param sessionId 访客会话标识（由 {@code service/TwinChatService.java#resolveSessionKey} 按“联系方式 → 姓名 → web-guest”计算后传入）
     * @param question  本轮访客输入的原始提问文本（来自 {@code dto/TwinChatRequest.java#question}）
     * @param answer    本轮数字分身生成的完整回答正文（来自 {@code service/TwinChatService.java#chat}）
     * @return 刚刚写入完成（或已降级落入本地内存表）的最新 {@link TwinSessionSnapshot} 对象
     */
    public TwinSessionSnapshot recordTurn(
            // 参数含义：访客会话标识后缀，来自 service/TwinChatService.java#resolveSessionKey（空值将在下方规范化为 "anonymous"）
            String sessionId,
            // 参数含义：访客本轮原始提问内容，来自 dto/TwinChatRequest.java 的 question 字段
            String question,
            // 参数含义：数字分身本轮生成的完整回答正文，来自 service/TwinChatService.java#chat 的输出
            String answer
    ) {
        // 第一步：清洗会话标识，避免 null 或空白生成非法 Redis 键名
        String safeSessionId = normalizeSessionId(sessionId);
        // 第二步：先查询上一轮快照（不存在时为 null），用于累加对话轮次计数
        TwinSessionSnapshot previous = findById(safeSessionId).orElse(null);
        // 无历史记录则记为第 1 轮，否则在历史轮次基础上加 1
        int nextTurn = previous == null ? 1 : previous.turnCount() + 1;
        // 防御性处理 null 回答，防止后续 length() / substring() 空指针
        String safeAnswer = answer == null ? "" : answer;
        // 超过 120 字符时仅保留前 120 字符并附加 "..."，控制 Redis 单键存储体积
        String preview = safeAnswer.length() > 120 ? safeAnswer.substring(0, 120) + "..." : safeAnswer;

        // 第三步：组装本轮全新的不可变会话快照（5 字段版本，定义见 manager/TwinSessionSnapshot.java）
        TwinSessionSnapshot updated = new TwinSessionSnapshot(
                safeSessionId,
                question,
                preview,
                nextTurn,
                Instant.now()
        );

        // 第四步：当外部 Redis 开关为 true 时，优先走 StringRedisTemplate + Jackson 3 写入 Redis
        if (redisEnabled) {
            // 安全获取容器中已装配的 StringRedisTemplate；不可用时返回 null
            StringRedisTemplate redisTemplate = redisTemplateProvider != null
                    ? redisTemplateProvider.getIfAvailable()
                    : null;
            if (redisTemplate != null) {
                try {
                    // 拼接最终物理键名，形如 "twin:session:bob@tech.co"
                    String redisKey = buildRedisKey(safeSessionId);
                    // 用 Jackson 3 将 Java 25 record 序列化为明文 UTF-8 JSON 字符串
                    String payloadJson = jsonMapper.writeValueAsString(updated);
                    // 单条原子命令同时完成写入键值与刷新 30 分钟过期时间（1800 秒）
                    redisTemplate.opsForValue().set(redisKey, payloadJson, SESSION_TTL);
                    // Redis 写入成功，直接返回最新快照
                    return updated;
                } catch (Exception ex) {
                    // Redis 断连、超时或序列化异常时打印告警，继续走本地内存降级表而不中断用户对话
                    log.warn("[TwinSession][R4J] StringRedisTemplate 写入或序列化失败，已自动降级为本地内存存储 sessionId={} err={}",
                            safeSessionId, ex.getMessage());
                }
            }
        }
        // 第五步：未开启 Redis、无模板 Bean 或 Redis 异常时写入进程内线程安全降级表
        fallbackMemoryStore.put(safeSessionId, updated);
        // 返回本次生成的最新快照
        return updated;
    }

    /**
     * 【作用与原理】按会话标识查询最近保存的 {@link TwinSessionSnapshot}：
     * 1. 当开启 Redis 且 {@code StringRedisTemplate} 可用时，优先读取键 {@code twin:session:<id>} 的明文 JSON 并反序列化；
     *    注意：如果 Redis 正常响应但返回 {@code null} 或空白（首次访问或已过期），直接返回 {@code Optional.empty()}，不会再去查本地降级表；
     * 2. 只有当 Redis 读取/反序列化抛异常，或者未开启 Redis / 无模板 Bean 时，才回退读取进程内 {@code fallbackMemoryStore}。
     *
     * @param sessionId 访客会话标识（由 {@code #recordTurn} 内部或单元测试/集成测试断言时传入）
     * @return 包含最近会话快照的 {@link Optional}；若不存在记录则返回 {@code Optional.empty()}
     */
    public Optional<TwinSessionSnapshot> findById(
            // 参数含义：待查询的访客会话标识后缀（与写入时传入的 sessionId 一致，空值自动规范化为 "anonymous"）
            String sessionId
    ) {
        // 先执行与写入阶段一致的会话标识清洗，保证查写命中同一键名
        String safeSessionId = normalizeSessionId(sessionId);
        // 开启外部 Redis 时优先从 Redis 读取
        if (redisEnabled) {
            // 按需获取 StringRedisTemplate，不可用时返回 null
            StringRedisTemplate redisTemplate = redisTemplateProvider != null
                    ? redisTemplateProvider.getIfAvailable()
                    : null;
            if (redisTemplate != null) {
                try {
                    // 执行 Redis GET 读取明文 JSON 字符串
                    String json = redisTemplate.opsForValue().get(buildRedisKey(safeSessionId));
                    // 键不存在或值为空说明是新访客或已过 30 分钟 TTL，直接返回空 Optional
                    if (json == null || json.isBlank()) {
                        return Optional.empty();
                    }
                    // 用 Jackson 3 将 JSON 字符串反序列化为不可变 TwinSessionSnapshot 对象
                    return Optional.of(jsonMapper.readValue(json, TwinSessionSnapshot.class));
                } catch (Exception ex) {
                    // Redis 读取失败或反序列化异常时打印告警，回退读取本地内存表
                    log.warn("[TwinSession][R4J] StringRedisTemplate 读取或反序列化失败，已自动降级为本地内存存储 sessionId={} err={}",
                            safeSessionId, ex.getMessage());
                }
            }
        }
        // 未开启 Redis 或 Redis 异常时，从进程内 ConcurrentHashMap 查询并返回 Optional 包装结果
        return Optional.ofNullable(fallbackMemoryStore.get(safeSessionId));
    }

    /**
     * 【作用与原理】按统一命名规范将业务会话标识拼接为完整 Redis 物理键名（{@code twin:session:<normalizedId>}），
     * 供内部读写与测试类（如 {@code TwinR4jRedisIT}）复用。
     *
     * @param sessionId 原始访客会话标识
     * @return 带 {@code twin:session:} 前缀的完整 Redis 物理键名
     */
    public String buildRedisKey(
            // 参数含义：原始访客会话标识，将先经过 normalizeSessionId 清洗再拼接 KEY_PREFIX
            String sessionId
    ) {
        // 拼接固定前缀 "twin:session:" 与清洗后的会话标识
        return KEY_PREFIX + normalizeSessionId(sessionId);
    }

    // 作用：清洗会话标识，将 null 或空白字符串统一兜底为 "anonymous"，非空字符串去除首尾空格。
    private String normalizeSessionId(
            // 参数含义：待清洗的原始会话标识字符串（允许为 null 或纯空格）
            String sessionId
    ) {
        // 空白输入兜底为 "anonymous"，其余返回 trim() 后的结果
        return (sessionId == null || sessionId.isBlank()) ? "anonymous" : sessionId.trim();
    }
}
