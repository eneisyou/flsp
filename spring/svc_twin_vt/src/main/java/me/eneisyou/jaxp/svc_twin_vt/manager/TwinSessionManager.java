package me.eneisyou.jaxp.svc_twin_vt.manager;

// 导入 Lombok 日志注解，编译期自动生成 private static final Logger log 字段
import lombok.extern.slf4j.Slf4j;
// 导入本模块的 Java 25 ScopedValue 追踪上下文工具，用于无形参读取当前请求的 traceId
import me.eneisyou.jaxp.svc_twin_vt.context.TwinTraceContext;
// 导入 Spring 可选依赖延迟提供器接口，允许在未启用 Redis 的离线环境中安全注入空提供器而不阻断启动
import org.springframework.beans.factory.ObjectProvider;
// 导入 Spring 依赖注入注解，用于在存在多个重载构造器时明确指定主构造器
import org.springframework.beans.factory.annotation.Autowired;
// 导入 Spring 配置属性注入注解，用于读取 me.eneisyou.jaxp.twin.redis-enabled 布尔开关
import org.springframework.beans.factory.annotation.Value;
// 导入 Spring Data Redis 专用于 UTF-8 字符串键值的操作模板（不附加 Java 原生二进制序列化头）
import org.springframework.data.redis.core.StringRedisTemplate;
// 导入 Spring 通用组件注解，将本管理器注册为容器单例 Bean
import org.springframework.stereotype.Component;
// 导入 Jackson 3（Spring Boot 4.2 默认版本）的核心 JSON 映射器，位于 tools.jackson.databind.json 包下
import tools.jackson.databind.json.JsonMapper;

// 导入 Java 标准时间段类型，定义 30 分钟会话滑动过期时长
import java.time.Duration;
// 导入 Java 标准 UTC 时间戳类型，记录本轮会话快照写入时刻
import java.time.Instant;
// 导入 Java 标准 Optional 容器，明确表达按 sessionId 查询时可能不存在历史记录
import java.util.Optional;
// 导入线程安全哈希表，作为关闭外部 Redis 或 Redis 临时不可达时的进程内降级存储
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【文件定位】数字分身短期会话持久化管理器（spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/manager/TwinSessionManager.java）
 *
 * - 所属层级：后端 AI 数字分身域（虚拟线程路线）-&gt; 通用能力管理层（{@code manager/}），封装 Redis 读写与本地内存降级逻辑。
 * - 【作用与原理】
 *   为每位访客维护最近一轮数字分身问答快照，并在每次新提问时将过期时间重新续期为 30 分钟：
 *   1. 当配置 {@code me.eneisyou.jaxp.twin.redis-enabled=true} 且容器内存在 {@link StringRedisTemplate} 时，
 *      使用 Jackson 3 的 {@link JsonMapper} 将 {@link TwinSessionSnapshot} 序列化为明文 UTF-8 JSON 字符串，
 *      并通过 {@code opsForValue().set(key, json, SESSION_TTL)} 以单条 Redis 原子命令（{@code SET ... PX}）同时完成写入与 30 分钟过期设置；
 *   2. 当开关为 {@code false}（如零容器离线单测）或外部 Redis 网络闪断抛异常时，自动回退到进程内 {@link ConcurrentHashMap}，
 *      保证问答主流程不会因为会话缓存故障而报错中断；
 *   3. 在 [#recordTurn(String, String, String)] 中无需额外接收 {@code traceId} 形参，而是直接通过 {@link TwinTraceContext#currentTraceId()}
 *      读取当前 Java 25 虚拟线程 {@code ScopedValue} 作用域中绑定的追踪号，同时写入快照 {@code lastTraceId} 字段与异常告警日志。
 * - 【对比学习】
 *   1. <b>对比对照组 `spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/manager/TwinSessionManager.java`</b>：
 *      两套模块均采用 {@code StringRedisTemplate} + Jackson 3 明文 JSON 方案；区别在于本类结合 Java 25 {@code ScopedValue} 在快照中记录 {@code lastTraceId}；
 *   2. <b>为什么生产中选 `StringRedisTemplate` + 显式 JSON，而不是 Spring Data Redis `@RedisHash` Repository？</b>
 *      - <b>键空间可控</b>：本方案只写入 {@code twin:session:<id>} 单个键，不会像 {@code @RedisHash} 那样额外创建全局主键 Set 索引键和 {@code :phantom} 幽灵过期键；
 *      - <b>运维可直接排查</b>：值为标准 UTF-8 JSON，在 {@code redis-cli} 中执行 {@code GET twin:session:<id>} 即可直接读出 {@code turnCount} 与 {@code lastTraceId}；
 *      - <b>TTL 原子写入</b>：通过 {@code set(key, payloadJson, SESSION_TTL)} 一步完成写入和设置 TTL，不会出现写入成功但设过期失败导致的永久滞留键。
 * - 【多对多关联文件】
 *   * 配置开关来源：
 *     - 生产总装：{@code spring/app_mybatis/src/main/resources/application.yml}（<code>me.eneisyou.jaxp.twin.redis-enabled: ${TWIN_REDIS_ENABLED:true}</code>）
 *     - 离线单测：{@code spring/svc_twin_vt/vmodel/d_put/resources/application.yml}（{@code redis-enabled: false}）
 *     - 真容器集成测试：{@code spring/svc_twin_vt/vmodel/e_sit/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtRedisIT.java}（显式覆写为 {@code true}）
 *   * 上游调用方：{@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinChatService.java}（{@code chat()} 末尾调用 {@code recordTurn()}）
 *   * 关联值对象与上下文：
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/manager/TwinSessionSnapshot.java}
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/context/TwinTraceContext.java}
 */
// 【注解】@Slf4j（来自 Lombok）：
//   作用与效果：在编译阶段自动向本类注入 private static final org.slf4j.Logger log = LoggerFactory.getLogger(TwinSessionManager.class)。
//   等效说明：与手写 SLF4J Logger 声明完全等效；使用 @Slf4j 可减少重复样板代码且避免复制粘贴类时写错 Logger 所属类名。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：
//   作用与效果：声明本类为 Spring 托管单例 Bean，容器启动时自动扫描并实例化，供 service/TwinChatService.java 构造器注入及测试类 @Autowired 注入。
//   等效说明：在功能上与 @Service、@Repository 等效（后两者均以 @Component 为元注解）；本类属于对接外部缓存与降级的通用能力管理层（manager/），按分层语义使用 @Component 最贴切。
@Component
public class TwinSessionManager {

    // =========================================================================
    // 【分区】Redis 物理键前缀常量、过期时长常量与注入依赖字段
    // =========================================================================

    /**
     * 【作用与原理】统一的 Redis 键名前缀，遵循“业务域:资源类型:唯一标识”命名规范（最终键形如 {@code twin:session:bob@tech.co}），
     * 便于在云托管 Redis 中与 {@code jaxp:cache:}（简历缓存）和 {@code jaxp:session}（管理台登录态）彻底隔离。
     */
    public static final String KEY_PREFIX = "twin:session:";

    /**
     * 【作用与原理】单次会话的滑动过期时长为 30 分钟（1800 秒）；同一访客每次发送新提问时都会覆盖旧值并重新计时 30 分钟。
     */
    public static final Duration SESSION_TTL = Duration.ofMinutes(30);

    // 作用：保存可选的 StringRedisTemplate 延迟提供器（来源为 spring-boot-starter-data-redis 自动装配）；
    // 使用 ObjectProvider 包装后，在未配置 Redis 或纯 Mockito 单测传入 null 时不会导致容器启动失败。
    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;

    // 作用：保存 Jackson 3 核心序列化器（来源为 Spring Boot 4.2 自动装配的 tools.jackson.databind.json.JsonMapper Bean）；
    // Jackson 3 的 writeValueAsString / readValue 抛出非受检 JacksonException，可直接由外层 catch (Exception) 统一降级。
    private final JsonMapper jsonMapper;

    // 作用：保存是否启用外部 Redis 的运行期布尔开关（读取自配置项 me.eneisyou.jaxp.twin.redis-enabled）。
    private final boolean redisEnabled;

    // 作用：进程内线程安全降级存储表（键为规范化后的 sessionId，值为最新 TwinSessionSnapshot）；
    // 仅在 redisEnabled == false、容器中无 StringRedisTemplate 或 Redis 读写抛出异常时接管数据。
    private final ConcurrentHashMap<String, TwinSessionSnapshot> fallbackMemoryStore = new ConcurrentHashMap<>();

    // =========================================================================
    // 【分区】构造器（Spring 容器注入主构造器 + 纯单元测试便捷构造器）
    // =========================================================================

    /**
     * 【作用与原理】供 Spring 容器自动装配 Bean 时调用的三参数主构造器。
     * 【避坑提醒】本类下方还提供了一个供纯单元测试直接 {@code new} 的两参数重载构造器；
     * 一旦类内存在多个构造器，必须使用 {@code @Autowired} 明确标出主构造器，否则 Spring 启动时会因为无法抉择构造器而报错。
     *
     * @param redisTemplateProvider 来自 {@code spring-boot-starter-data-redis} 自动配置的可选 {@link StringRedisTemplate} 提供器（在无 Redis 场景下允许返回 {@code null}）
     * @param jsonMapper            来自 Spring Boot 4.2 自动配置的 Jackson 3 {@link JsonMapper} 单例 Bean（若调用方显式传入 {@code null} 则内部兜底构建默认实例）
     * @param redisEnabled          来自配置项 {@code me.eneisyou.jaxp.twin.redis-enabled}（定义于 {@code spring/app_mybatis/src/main/resources/application.yml} 或 {@code spring/svc_twin_vt/vmodel/d_put/resources/application.yml}）的开关值，未配置时默认 {@code false}
     */
    // 【注解】@Autowired（来自 Spring Framework）：
    //   作用与效果：向 Spring 容器显式声明应使用当前 3 参数构造器实例化 TwinSessionManager 并完成参数注入。
    //   等效说明：类内仅有唯一构造器时可省略 @Autowired（Spring 4.3+ 自动推断）；也可改用 Jakarta 标准注解 @Inject 达到同等效果。
    //   【规则级别】《框架强制》 当类存在多个构造器时，必须通过 @Autowired 指定唯一主构造器。
    @Autowired
    public TwinSessionManager(
            // 参数含义：可选的 StringRedisTemplate 延迟提供器，来源为 Spring Data Redis 自动配置（测试中可传 mock 或 null）
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            // 参数含义：Jackson 3 JSON 序列化器，来源为 Spring Boot 4.2 自动配置（为 null 时自动用 JsonMapper.builder().build() 兜底）
            JsonMapper jsonMapper,
            // 【注解】@Value（来自 Spring Framework）：
            //   作用与效果：从 Spring Environment 解析配置键 me.eneisyou.jaxp.twin.redis-enabled；冒号后的 false 为默认值，未配置该键时自动取 false。
            //   等效说明：等价于编写 @ConfigurationProperties(prefix = "me.eneisyou.jaxp.twin") 绑定类（如 spring/lib_config/.../properties/JaxpConfigProperties.java）；此处本模块仅此 1 个自定义配置项，使用 @Value 更简洁直接。
            // 参数含义：是否启用外部 Redis 持久化会话快照的布尔开关（生产默认 true，单测默认 false）
            @Value("${me.eneisyou.jaxp.twin.redis-enabled:false}") boolean redisEnabled
    ) {
        // 保存可选 Redis 模板提供器引用
        this.redisTemplateProvider = redisTemplateProvider;
        // 保存 Jackson 3 映射器；如果外部手动 new 时传入了 null，则创建一个默认配置的新实例防止空指针
        this.jsonMapper = jsonMapper != null ? jsonMapper : JsonMapper.builder().build();
        // 保存是否访问外部 Redis 的开关状态
        this.redisEnabled = redisEnabled;
    }

    /**
     * 【作用与原理】供纯 Mockito 单元测试（如 {@code spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtChatServiceTest.java}）
     * 直接 {@code new TwinSessionManager(null, false)} 使用的便捷构造器，自动创建一个默认的 Jackson 3 {@link JsonMapper}。
     *
     * @param redisTemplateProvider 可选的 {@link StringRedisTemplate} 提供器（纯内存单元测试可直接传 {@code null}）
     * @param redisEnabled          是否开启外部 Redis 读写（纯内存单测传 {@code false}，Mock Redis 单测传 {@code true}）
     */
    public TwinSessionManager(
            // 参数含义：可选的 StringRedisTemplate 提供器（通常由纯单元测试传入 null 或 mock 对象）
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            // 参数含义：布尔开关，决定本测试实例是否尝试走 StringRedisTemplate 分支
            boolean redisEnabled
    ) {
        // 委托给主构造器，自动构造默认的 Jackson 3 JsonMapper 实例
        this(redisTemplateProvider, JsonMapper.builder().build(), redisEnabled);
    }

    // =========================================================================
    // 【分区】会话快照写入、查询与物理键名拼接方法
    // =========================================================================

    /**
     * 【作用与原理】记录访客刚刚完成的这一轮问答：
     * 1. 规范化会话标识，并直接从 Java 25 {@code ScopedValue}（{@link TwinTraceContext#currentTraceId()}）读取当前请求的 {@code traceId}；
     * 2. 先通过 [#findById(String)] 查询上一轮快照以计算递增后的 {@code turnCount}（首次为 1）；
     * 3. 将超过 120 个字符的回答截断为摘要预览，构造新的不可变 {@link TwinSessionSnapshot}；
     * 4. 若已开启 Redis 且 {@code StringRedisTemplate} 可用，则序列化为 JSON 并连同 30 分钟 TTL 原子写入 Redis；
     *    否则（或 Redis 写入报错时）打印带 {@code traceId} 的告警日志并写入进程内 {@code fallbackMemoryStore}，确保调用不失败。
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
            // 参数含义：数字分身本轮生成的完整回答正文，来自 service/TwinChatService.java#chat 的大模型或规则引擎输出
            String answer
    ) {
        // 第一步：统一清洗会话标识，防止 null 或纯空格拼接出非法 Redis 键名
        String safeSessionId = normalizeSessionId(sessionId);
        // 第二步：直接从当前虚拟线程的 ScopedValue 作用域读取由 controller/TwinController.java#chat 绑定的 traceId；
        // 若当前处于未经过控制器的单元测试或后台线程中，自动返回默认值 "local-test"
        String traceId = TwinTraceContext.currentTraceId();
        // 第三步：读取该会话已有的上一轮快照（不存在时为 null），用于累加对话轮次计数
        TwinSessionSnapshot previous = findById(safeSessionId).orElse(null);
        // 若没有历史记录则从第 1 轮开始计数，否则在上一轮次数基础上加 1
        int nextTurn = previous == null ? 1 : previous.turnCount() + 1;
        // 防御性处理 null 回答，避免后续调用 length() / substring() 抛出 NullPointerException
        String safeAnswer = answer == null ? "" : answer;
        // 超过 120 字符时仅保留前 120 字符并附加 "..."，限制单个 Redis 会话键的值大小
        String preview = safeAnswer.length() > 120 ? safeAnswer.substring(0, 120) + "..." : safeAnswer;

        // 第四步：组装本轮全新的不可变会话快照（定义见 manager/TwinSessionSnapshot.java）
        TwinSessionSnapshot updated = new TwinSessionSnapshot(
                safeSessionId,
                question,
                preview,
                nextTurn,
                traceId,
                Instant.now()
        );

        // 第五步：当外部 Redis 开关为 true 时，优先走 StringRedisTemplate + Jackson 3 写入 Redis
        if (redisEnabled) {
            // 安全获取容器中已装配的 StringRedisTemplate；容器未提供时返回 null
            StringRedisTemplate redisTemplate = redisTemplateProvider != null
                    ? redisTemplateProvider.getIfAvailable()
                    : null;
            if (redisTemplate != null) {
                try {
                    // 拼接最终物理键名，形如 "twin:session:bob@tech.co"
                    String redisKey = buildRedisKey(safeSessionId);
                    // 用 Jackson 3 将不可变 record 序列化为明文 UTF-8 JSON 字符串
                    String payloadJson = jsonMapper.writeValueAsString(updated);
                    // 通过单条原子命令写入键值并同步设置 30 分钟滑动过期时间（1800 秒）
                    redisTemplate.opsForValue().set(redisKey, payloadJson, SESSION_TTL);
                    // Redis 写入成功，直接返回最新快照
                    return updated;
                } catch (Exception ex) {
                    // Redis 不可达、超时或序列化异常时，记录带 traceId 的告警日志，继续向下走本地内存表兜底而不中断用户对话
                    log.warn("[TwinSession][VT][traceId={}] StringRedisTemplate 写入失败，已自动降级为本地内存存储 sessionId={} err={}",
                            traceId, safeSessionId, ex.getMessage());
                }
            }
        }
        // 第六步：未开启 Redis、容器无模板 Bean 或 Redis 写入失败时，写入本地线程安全内存表作为降级存储
        fallbackMemoryStore.put(safeSessionId, updated);
        // 返回本次构造的最新会话快照
        return updated;
    }

    /**
     * 【作用与原理】按会话标识查询最近一次保存的 {@link TwinSessionSnapshot}：
     * 1. 当开启 Redis 且 {@code StringRedisTemplate} 可用时，优先从 Redis 读取键 {@code twin:session:<id>} 的明文 JSON 并反序列化；
     *    注意：如果 Redis 正常响应但键不存在（返回 {@code null} 或空白），说明是首次会话或已过 30 分钟 TTL，方法直接返回 {@code Optional.empty()}，不会再去查本地降级表；
     * 2. 只有当 Redis 读取或反序列化抛出异常、或者未开启 Redis / 无模板 Bean 时，才回退读取进程内 {@code fallbackMemoryStore}。
     *
     * @param sessionId 访客会话标识（可由本类 {@code #recordTurn} 内部调用，或由集成测试断言时传入）
     * @return 包含最近会话快照的 {@link Optional}；若不存在记录则返回 {@code Optional.empty()}
     */
    public Optional<TwinSessionSnapshot> findById(
            // 参数含义：要查询的访客会话标识后缀（与写入时传入的 sessionId 一致，空值自动规范化为 "anonymous"）
            String sessionId
    ) {
        // 先执行与写入阶段完全一致的会话标识清洗，确保查写命中同一个键
        String safeSessionId = normalizeSessionId(sessionId);
        // 开启外部 Redis 时优先从 Redis 读取
        if (redisEnabled) {
            // 按需获取 StringRedisTemplate，不可用时返回 null
            StringRedisTemplate redisTemplate = redisTemplateProvider != null
                    ? redisTemplateProvider.getIfAvailable()
                    : null;
            if (redisTemplate != null) {
                try {
                    // 执行 Redis GET 命令读取明文 JSON 字符串
                    String json = redisTemplate.opsForValue().get(buildRedisKey(safeSessionId));
                    // 键不存在或值为空时，说明 Redis 中无有效会话（新访客或已过期），直接返回空 Optional
                    if (json == null || json.isBlank()) {
                        return Optional.empty();
                    }
                    // 用 Jackson 3 将 JSON 字符串还原为不可变 TwinSessionSnapshot 对象
                    return Optional.of(jsonMapper.readValue(json, TwinSessionSnapshot.class));
                } catch (Exception ex) {
                    // Redis 读取失败或旧数据 JSON 解析失败时，打印带 ScopedValue traceId 的告警并回退查询本地降级表
                    log.warn("[TwinSession][VT][traceId={}] StringRedisTemplate 读取失败，已自动回退本地内存存储 sessionId={} err={}",
                            TwinTraceContext.currentTraceId(), safeSessionId, ex.getMessage());
                }
            }
        }
        // 未启用 Redis 或 Redis 异常时，从进程内 ConcurrentHashMap 查询并返回 Optional 包装结果
        return Optional.ofNullable(fallbackMemoryStore.get(safeSessionId));
    }

    /**
     * 【作用与原理】按统一命名规范将业务会话标识拼接为完整 Redis 物理键名（{@code twin:session:<normalizedId>}），
     * 供内部读写与测试类（如 {@code TwinVtRedisIT}）统一复用，避免多处硬编码拼接规则产生不一致。
     *
     * @param sessionId 原始访客会话标识
     * @return 带 {@code twin:session:} 前缀的完整 Redis 物理键名
     */
    public String buildRedisKey(
            // 参数含义：原始访客会话标识，将先经过 normalizeSessionId 清洗后再拼接 KEY_PREFIX
            String sessionId
    ) {
        // 拼接固定前缀 "twin:session:" 与去空白清洗后的会话标识
        return KEY_PREFIX + normalizeSessionId(sessionId);
    }

    // 作用：清洗会话标识，将 null 或纯空白字符串统一兜底为 "anonymous"，非空字符串去除首尾空格，防止生成非法键名。
    private String normalizeSessionId(
            // 参数含义：待清洗的原始会话标识字符串（允许为 null 或空白）
            String sessionId
    ) {
        // 空白输入回退为固定标识 "anonymous"，其余返回去掉首尾空白后的字符串
        return (sessionId == null || sessionId.isBlank()) ? "anonymous" : sessionId.trim();
    }
}
