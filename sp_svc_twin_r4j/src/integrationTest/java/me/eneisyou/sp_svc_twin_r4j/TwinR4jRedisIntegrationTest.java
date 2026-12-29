package me.eneisyou.sp_svc_twin_r4j;

// 导入跨模块纯 Java 契约接口、DTO 与进程内简历更新事件（均定义于 ja_lib_common）
import me.eneisyou.ja_lib_common.api.ResumeModuleApi;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.event.ResumeUpdatedLocalEvent;
// 导入本模块待测的 Redis 会话管理器、快照值对象与简历知识源服务
import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionSnapshot;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService;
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

/// 【文件定位】Resilience4j 版数字分身真实 Redis 7 容器与进程内事件清缓存集成测试（sp_svc_twin_r4j/src/integrationTest/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jRedisIntegrationTest.java）
///
/// - 所属层级：后端 SIT 阶段 ITa（单业务域真容器集成测试层，位于独立 `src/integrationTest` 套件，由 `./gradlew :sp_svc_twin_r4j:integrationTest` 或 `.github/workflows/sit.yaml` 执行）。
/// - 【作用与原理】
///   复用 `src/test` 编译产物中的 `TwinR4jTestApplication` 与 `application.yaml`（通过 `gradle/build-logic/.../me.eneisyou.sit-test.gradle.kts` 单向继承），
///   并通过 Testcontainers 启动真实 `redis:7-alpine` Docker 容器，实证验证两项核心集成能力：
///   1. [#shouldPersistSessionJsonWithTtlInRealRedis()]：[TwinSessionManager] 通过 [StringRedisTemplate] + Jackson 3
///      向真实 Redis 7 写入规范键 `twin:session:<id>` 明文 JSON、递增 `turnCount` 并设置 30 分钟 TTL（`(0, 1800]` 秒），且能无损读回反序列化；
///   2. [#shouldEvictFallbackCacheOnLocalResumeUpdatedEvent()]：同进程发布 [ResumeUpdatedLocalEvent] 时，
///      [TwinKnowledgeService] 自动清空本地 `lastKnownBundle` 内存快照，确保后续下游故障时不返回变更前的旧缓存。
/// - 【多对多关联文件】
///   * 依赖注入来源：`sp_svc_twin_r4j/build.gradle.kts`（`integrationTestImplementation`）、`gradle/build-logic/src/main/kotlin/me.eneisyou.sit-test.gradle.kts`
///   * 复用的测试引导与基础配置：`TwinR4jTestApplication.java`、`sp_svc_twin_r4j/src/test/resources/application.yaml`
///   * 被测核心类：`manager/TwinSessionManager.java`、`service/TwinKnowledgeService.java`
///   * 对照组同类集成测试：`sp_svc_twin_vt/src/integrationTest/java/me/eneisyou/sp_svc_twin_vt/TwinVtRedisIntegrationTest.java`
// 【注解】@SpringBootTest(properties = ...)（来自 Spring Boot Test）：
//   作用与效果：启动测试容器并将 me.eneisyou.sp-svc-twin.redis-enabled 覆写为 true（覆盖 src/test/resources/application.yaml 中的 false），
//   使 manager/TwinSessionManager.java 真正连接下方 Testcontainers 拉起的 Redis 7 容器执行读写。
//   等效说明：与 @TestPropertySource(properties = "...") 等效。
@SpringBootTest(properties = {
        "me.eneisyou.sp-svc-twin.redis-enabled=true"
})
// 【注解】@Testcontainers（来自 Testcontainers JUnit 5 扩展）：
//   作用与效果：自动管理本类中贴有 @Container 的容器生命周期，在测试开始前拉起 Docker 容器并在结束后销毁，避免残留容器。
@Testcontainers
class TwinR4jRedisIntegrationTest {

    // =========================================================================
    // 【分区】Testcontainers 真实 Redis 7 容器声明与动态连接属性注入
    // =========================================================================

    // 【注解】@Container（来自 Testcontainers）：声明为静态类级共享容器，整类运行期间仅启动一次 Redis 7 容器，缩短测试耗时。
    @Container
    // 【注解】@SuppressWarnings("resource")（来自 JDK / 静态检查）：
    //   作用与效果：GenericContainer 实现 AutoCloseable，因生命周期交由 @Testcontainers 扩展自动关闭而非 try-with-resources，显式抑制资源未关闭告警。
    @SuppressWarnings("resource")
    // 作用：启动轻量官方 redis:7-alpine 容器并把容器内 6379 端口映射到宿主机随机可用端口
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    // 【注解】@DynamicPropertySource（来自 Spring Test）：
    //   作用与效果：在容器就绪之后、Spring 初始化 LettuceConnectionFactory 之前回调本静态方法，
    //   将容器宿主机地址与随机映射端口注入 Spring Environment（spring.data.redis.host / port）。
    //   等效说明：若额外引入 spring-boot-testcontainers 与专用 RedisContainer 可改用 @ServiceConnection；此处使用最小化基础 GenericContainer 配合 @DynamicPropertySource 更轻量透明。
    @DynamicPropertySource
    static void registerRedisProperties(
            // 参数含义：Spring Test 在容器上下文初始化前传入的动态属性注册表，用于写入运行时确定的容器主机和随机端口
            DynamicPropertyRegistry registry
    ) {
        // 注册真实 Redis 容器宿主机地址
        registry.add("spring.data.redis.host", redis::getHost);
        // 注册容器内 6379 端口映射到的宿主机随机端口号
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

    // 【注解】@Autowired（来自 Spring Framework）：注入已开启外部 Redis 开关的真实 TwinSessionManager 单例 Bean。
    @Autowired
    private TwinSessionManager sessionManager;

    // 【注解】@Autowired（来自 Spring Framework）：注入套有 Resilience4j 代理且注册了 @EventListener 的 TwinKnowledgeService Bean。
    @Autowired
    private TwinKnowledgeService knowledgeService;

    // 【注解】@Autowired（来自 Spring Framework）：注入 Spring 应用事件发布器，用于模拟 sp_svc_resume_jpa 写库后在同进程发布 ResumeUpdatedLocalEvent。
    @Autowired
    private ApplicationEventPublisher eventPublisher;

    // 【注解】@Autowired（来自 Spring Framework）：注入直连真实 Redis 7 容器的 StringRedisTemplate，用于直接旁路检查原始键、JSON 文本与剩余过期秒数。
    @Autowired
    private StringRedisTemplate redisTemplate;

    // =========================================================================
    // 【分区】真实 Redis 7 持久化与进程内事件清缓存集成测试用例
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证向真实 Redis 7 写入规范键、UTF-8 明文 JSON、递增轮次与 30 分钟 TTL。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收真实 Redis 容器下的会话读写与 TTL 契约。
    @DisplayName("在真实 Redis 7 容器中应写入 twin:session:<id> 明文 JSON 并附带有效 TTL")
    void shouldPersistSessionJsonWithTtlInRealRedis() {
        // 生成唯一随机会话标识，防止不同运行之间键名冲突
        String sessionId = "r4j-it-" + UUID.randomUUID().toString().substring(0, 8);
        // 连续记录 2 轮对话，验证第 2 轮能先从真实 Redis 读回第 1 轮快照并将 turnCount 累加为 2
        TwinSessionSnapshot turn1 = sessionManager.recordTurn(sessionId, "介绍下模块化单体架构", "flsp 采用 sp-app-flsp-jpa 模块化单体架构");
        TwinSessionSnapshot turn2 = sessionManager.recordTurn(sessionId, "托管 Redis 作用", "统一承接缓存、AI 会话与后台 Session");

        // 断言轮次计数按序递增
        assertThat(turn1.turnCount()).isEqualTo(1);
        assertThat(turn2.turnCount()).isEqualTo(2);

        // 绕过业务层直接从真实 Redis 容器读取原始键值字符串与剩余 TTL 秒数
        String redisKey = TwinSessionManager.KEY_PREFIX + sessionId;
        String rawJson = redisTemplate.opsForValue().get(redisKey);
        Long ttlSeconds = redisTemplate.getExpire(redisKey);

        // 断言：Redis 中存储的是明文 UTF-8 JSON（包含最新提问与 "turnCount":2），且 TTL 落在 (0, 1800] 区间
        assertThat(rawJson).isNotBlank().contains("托管 Redis 作用").contains("\"turnCount\":2");
        assertThat(ttlSeconds).isNotNull().isGreaterThan(0L).isLessThanOrEqualTo(1800L);

        // 断言：通过业务读接口 findById 能把 Redis 中的 JSON 无损还原为不可变 TwinSessionSnapshot
        Optional<TwinSessionSnapshot> loaded = sessionManager.findById(sessionId);
        assertThat(loaded).isPresent();
        assertThat(loaded.get().turnCount()).isEqualTo(2);
    }

    // 【注解】@Test（来自 JUnit 5）：验证发布 ResumeUpdatedLocalEvent 后，TwinKnowledgeService 自动清空内存降级快照。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收同进程事件驱动清缓存机制。
    @DisplayName("收到同进程 ResumeUpdatedLocalEvent 时应自动清空内存降级快照")
    void shouldEvictFallbackCacheOnLocalResumeUpdatedEvent() {
        // 第一步：打桩让简历模块先返回一份自定义实时简历，使 TwinKnowledgeService.lastKnownBundle 缓存住该快照
        ResumeBundleDto liveBundle = new ResumeBundleDto(
                new ProfileDto(1L, "Live User", "Engineer", "Bio", "Tokyo", "a@b.com", null, null, true),
                List.of(), List.of(), List.of()
        );
        when(resumeModuleApi.getBundle()).thenReturn(liveBundle);
        assertThat(knowledgeService.loadResumeBundle().bundle().profile().fullName()).isEqualTo("Live User");

        // 第二步：模拟 sp_svc_resume_jpa 更新资料后发布同进程事件，触发 TwinKnowledgeService#onResumeUpdated 清空内存快照
        eventPublisher.publishEvent(ResumeUpdatedLocalEvent.of("sp_svc_resume_jpa", "profile_updated:1"));

        // 第三步：让简历模块随后抛异常；由于内存快照已被清空，必须落入第二级静态兜底（TOOL_FALLBACK_STATIC）而非过期缓存
        when(resumeModuleApi.getBundle()).thenThrow(new RuntimeException("Temporary fault"));
        TwinKnowledgeService.KnowledgeSnapshot fallback = knowledgeService.loadResumeBundle();
        assertThat(fallback.degraded()).isTrue();
        assertThat(fallback.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
    }
}
