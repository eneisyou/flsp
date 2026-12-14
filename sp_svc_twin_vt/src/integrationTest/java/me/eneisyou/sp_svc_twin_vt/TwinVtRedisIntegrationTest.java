package me.eneisyou.sp_svc_twin_vt;

// 导入跨模块纯 Java 契约接口、DTO 与进程内简历更新事件（均定义于 ja_lib_common）
import me.eneisyou.ja_lib_common.api.ResumeModuleApi;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.event.ResumeUpdatedLocalEvent;
// 导入本模块待测的 Redis 会话管理器、快照值对象与简历知识源服务
import me.eneisyou.sp_svc_twin_vt.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_vt.manager.TwinSessionSnapshot;
import me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService;
// 导入 JUnit 5 注解
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
// 导入 Spring Boot 容器测试、事件发布器、Redis 模板、动态属性注册与 Mockito 替身注解
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
// 导入 Testcontainers 通用容器与 JUnit 5 生命周期管理注解（依赖仅在 integrationTestImplementation 生效）
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

// 导入标准集合、Optional 与随机 UUID 工具
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// 静态导入 AssertJ 断言与 Mockito 打桩方法
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/// 【文件定位】Java 25 虚拟线程版数字分身真实 Redis 7 容器与进程内事件清缓存集成测试（sp_svc_twin_vt/src/integrationTest/java/me/eneisyou/sp_svc_twin_vt/TwinVtRedisIntegrationTest.java）
///
/// - 所属层级：后端 SIT 阶段 ITa（单业务域真容器集成测试层，位于独立 `src/integrationTest` 套件，由 `./gradlew :sp_svc_twin_vt:integrationTest` 或 `.github/workflows/sit.yaml` 执行）。
/// - 【作用与原理】
///   复用 `src/test` 编译产物中的 `TwinVtTestApplication` 与 `application.yaml`（通过 `gradle/build-logic/.../me.eneisyou.sit-test.gradle.kts` 单向继承），
///   并通过 Testcontainers 启动真实 `redis:7-alpine` Docker 容器，验证两项无法靠纯内存单测完全覆盖的真实集成行为：
///   1. [#shouldPersistSessionJsonWithTtlInRealRedis()]：向真实 Redis 7 连续写入 2 轮对话后，直接用 `StringRedisTemplate` 读取物理键
///      `twin:session:<id>` 的原始 UTF-8 JSON 与剩余过期秒数（TTL 须落在 `(0, 1800]` 区间），再验证 `TwinSessionManager#findById` 无损反序列化；
///   2. [#shouldEvictFallbackCacheOnLocalResumeUpdatedEvent()]：模拟简历模块发布同进程 [ResumeUpdatedLocalEvent]，
///      验证 `TwinKnowledgeService#onResumeUpdated` 自动触发并清空 `lastKnownBundle` 内存快照（随后下游故障时直接落入静态兜底而非旧缓存）。
/// - 【多对多关联文件】
///   * 依赖注入来源：`sp_svc_twin_vt/build.gradle.kts`（`integrationTestImplementation`）、`gradle/build-logic/src/main/kotlin/me.eneisyou.sit-test.gradle.kts`
///   * 复用的测试引导与基础配置：`sp_svc_twin_vt/src/test/java/me/eneisyou/sp_svc_twin_vt/TwinVtTestApplication.java`、`sp_svc_twin_vt/src/test/resources/application.yaml`
///   * 被测核心类：`manager/TwinSessionManager.java`、`service/TwinKnowledgeService.java`
///   * 对照组同类集成测试：`sp_svc_twin_r4j/src/integrationTest/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jRedisIntegrationTest.java`
// 【注解】@SpringBootTest(properties = ...)（来自 Spring Boot Test）：
//   作用与效果：启动测试容器，并以最高优先级覆写配置项 me.eneisyou.sp-svc-twin.redis-enabled=true（覆盖 src/test/resources/application.yaml 里的 false），
//   使 manager/TwinSessionManager.java 真正走 StringRedisTemplate 读写下方 Testcontainers 启动的 Redis 7 容器。
//   等效说明：也可通过 @TestPropertySource(properties = "...") 实现同等覆写效果，写在 @SpringBootTest 内更紧凑。
@SpringBootTest(properties = {
        "me.eneisyou.sp-svc-twin.redis-enabled=true"
})
// 【注解】@Testcontainers（来自 Testcontainers JUnit 5 扩展）：
//   作用与效果：接管本类中贴有 @Container 的静态或实例容器字段，在测试类启动前自动拉起 Docker 容器并在测试结束后自动停止销毁。
//   等效说明：等价于手动在 @BeforeAll / @AfterAll 中调用 redis.start() 与 redis.stop()，使用声明式注解可避免异常退出时容器泄漏。
@Testcontainers
class TwinVtRedisIntegrationTest {

    // =========================================================================
    // 【分区】Testcontainers 真实 Redis 7 容器声明与动态连接属性注入
    // =========================================================================

    // 【注解】@Container（来自 Testcontainers）：标记该静态字段由 @Testcontainers 扩展在整类运行前启动一次、运行完销毁，供类内全部用例共享以提速。
    @Container
    // 【注解】@SuppressWarnings("resource")（来自 JDK / 静态检查）：
    //   作用与效果：GenericContainer 实现了 AutoCloseable，由于生命周期交由 @Testcontainers 自动关闭而非 try-with-resources，显式抑制资源未关闭告警。
    @SuppressWarnings("resource")
    // 作用：拉起轻量级官方 redis:7-alpine 容器并映射容器内部 6379 端口到宿主机随机可用端口，避免与本机可能运行的 6379 冲突
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    // 【注解】@DynamicPropertySource（来自 Spring Test）：
    //   作用与效果：在 Testcontainers 容器启动之后、Spring 容器刷新创建 LettuceConnectionFactory 之前回调本静态方法，
    //   把容器的真实宿主机地址与随机映射端口动态注入 Spring Environment 的 spring.data.redis.host / port。
    //   等效说明：在引入 spring-boot-testcontainers 与专用 RedisContainer 时可改用 @ServiceConnection 注解；
    //   本模块为了最小化测试依赖仅使用基础 GenericContainer("redis:7-alpine")，通过 @DynamicPropertySource 注入更清晰可控。
    @DynamicPropertySource
    static void registerRedisProperties(
            // 参数含义：Spring Test 在上下文初始化前传入的动态属性注册表，用于写入运行时才确定的容器主机与随机映射端口
            DynamicPropertyRegistry registry
    ) {
        // 注册真实 Redis 容器地址（通常为 localhost 或 Docker 宿主机 IP）
        registry.add("spring.data.redis.host", redis::getHost);
        // 注册容器内部 6379 端口在宿主机映射到的随机端口号
        registry.add("spring.data.redis.port", () -> redis.getFirstMappedPort());
    }

    // =========================================================================
    // 【分区】跨模块契约替身与容器注入的待测 Bean
    // =========================================================================

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Boot 4）：提供跨模块简历契约替身 Bean，用于模拟先成功拉取简历再触发故障的场景。
    @MockitoBean
    private ResumeModuleApi resumeModuleApi;

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Boot 4）：提供跨模块访客契约替身 Bean，满足上下文依赖装配要求。
    @MockitoBean
    private VisitorModuleApi visitorModuleApi;

    // 【注解】@Autowired（来自 Spring Framework）：注入已启用外部 Redis（redisEnabled = true）的真实 TwinSessionManager 单例 Bean。
    @Autowired
    private TwinSessionManager sessionManager;

    // 【注解】@Autowired（来自 Spring Framework）：注入受代理保护且已注册 @EventListener 的 TwinKnowledgeService Bean。
    @Autowired
    private TwinKnowledgeService knowledgeService;

    // 【注解】@Autowired（来自 Spring Framework）：注入 Spring 应用事件发布器，用于模拟简历模块写库后在同进程发布 ResumeUpdatedLocalEvent。
    @Autowired
    private ApplicationEventPublisher eventPublisher;

    // 【注解】@Autowired（来自 Spring Framework）：注入直连真实 Redis 7 容器的 StringRedisTemplate，用于直接旁路校验原始物理键、JSON 文本与剩余 TTL。
    @Autowired
    private StringRedisTemplate redisTemplate;

    // =========================================================================
    // 【分区】真实 Redis 7 持久化与进程内事件清缓存集成测试用例
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证向真实 Redis 7 写入规范键、UTF-8 JSON、递增轮次与 30 分钟有效 TTL。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收真实 Redis 容器下的会话读写与 TTL 契约。
    @DisplayName("在真实 Redis 7 容器中虚拟线程版应写入 twin:session:<id> 明文 JSON 并附带有效 TTL")
    void shouldPersistSessionJsonWithTtlInRealRedis() {
        // 生成唯一随机会话标识，防止多次执行间键名碰撞
        String sessionId = "vt-it-" + UUID.randomUUID().toString().substring(0, 8);
        // 连续记录 2 轮对话，验证第 2 轮会先从真实 Redis 读回第 1 轮快照并将 turnCount 累加为 2
        TwinSessionSnapshot turn1 = sessionManager.recordTurn(sessionId, "虚拟线程优势", "Java 25 虚拟线程降低阻塞 I/O 开销");
        TwinSessionSnapshot turn2 = sessionManager.recordTurn(sessionId, "ScopedValue 作用", "不可变结构化上下文安全透传 traceId");

        // 断言返回快照中的轮次计数正确递增
        assertThat(turn1.turnCount()).isEqualTo(1);
        assertThat(turn2.turnCount()).isEqualTo(2);

        // 直接使用 StringRedisTemplate 绕过业务封装查询真实 Redis 容器中的原始字符串与剩余秒数
        String redisKey = TwinSessionManager.KEY_PREFIX + sessionId;
        String rawJson = redisTemplate.opsForValue().get(redisKey);
        Long ttlSeconds = redisTemplate.getExpire(redisKey);

        // 断言：Redis 中存的是人类可读明文 JSON（含最新提问和 "turnCount":2），且 TTL 已生效（0 < ttl <= 1800 秒）
        assertThat(rawJson).isNotBlank().contains("ScopedValue 作用").contains("\"turnCount\":2");
        assertThat(ttlSeconds).isNotNull().isGreaterThan(0L).isLessThanOrEqualTo(1800L);

        // 断言：通过业务读接口 findById 能把 Redis 中的 JSON 完整还原为不可变 TwinSessionSnapshot
        Optional<TwinSessionSnapshot> loaded = sessionManager.findById(sessionId);
        assertThat(loaded).isPresent();
        assertThat(loaded.get().turnCount()).isEqualTo(2);
    }

    // 【注解】@Test（来自 JUnit 5）：验证发布 ResumeUpdatedLocalEvent 后，TwinKnowledgeService 自动清空内存降级快照。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收同进程事件驱动清缓存机制。
    @DisplayName("虚拟线程版收到同进程 ResumeUpdatedLocalEvent 时应自动清空内存降级快照")
    void shouldEvictFallbackCacheOnLocalResumeUpdatedEvent() {
        // 第一步：打桩让简历模块先成功返回一份自定义实时简历，从而在 TwinKnowledgeService.lastKnownBundle 中写入内存快照
        ResumeBundleDto liveBundle = new ResumeBundleDto(
                new ProfileDto(1L, "Live VT User", "Engineer", "Bio", "Tokyo", "a@b.com", null, null, true),
                List.of(), List.of(), List.of()
        );
        when(resumeModuleApi.getBundle()).thenReturn(liveBundle);
        assertThat(knowledgeService.loadResumeBundle().bundle().profile().fullName()).isEqualTo("Live VT User");

        // 第二步：模拟 sp_svc_resume_mybatis 更新项目后发布同进程本地事件，触发 TwinKnowledgeService#onResumeUpdated 清空内存快照
        eventPublisher.publishEvent(ResumeUpdatedLocalEvent.of("sp_svc_resume_mybatis", "project_updated:1"));

        // 第三步：让下游简历模块随后抛出故障；若内存快照已被正确清空，则必然退回第二级静态兜底（TOOL_FALLBACK_STATIC），而不是旧缓存（TOOL_FALLBACK_CACHE）
        when(resumeModuleApi.getBundle()).thenThrow(new RuntimeException("Temporary fault"));
        TwinKnowledgeService.KnowledgeSnapshot fallback = knowledgeService.loadResumeBundle();
        assertThat(fallback.degraded()).isTrue();
        assertThat(fallback.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
    }
}
