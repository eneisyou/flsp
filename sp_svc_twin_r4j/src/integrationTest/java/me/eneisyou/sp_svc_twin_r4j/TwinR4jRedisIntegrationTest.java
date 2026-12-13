package me.eneisyou.sp_svc_twin_r4j;

import me.eneisyou.ja_lib_common.api.ResumeModuleApi;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.event.ResumeUpdatedLocalEvent;
import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionSnapshot;
import me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/// 【文件定位】Resilience4j 版数字分身真实 Redis 7 容器与进程内缓存刷新集成测试（sp_svc_twin_r4j/src/integrationTest/java/.../TwinR4jRedisIntegrationTest.java）
///
/// - 所属层级：Gradle `jvm-test-suite` 独立集成测试套件（`src/integrationTest/java`）。
/// - 【作用与原理】
///   拉起真实 `redis:7-alpine` Docker 容器，验证两项核心能力：
///   1. [TwinSessionManager] 使用 [StringRedisTemplate] + Jackson 3 把会话 JSON 写入真实 Redis 键
///      `twin:session:<id>` 并附带 30 分钟滑动过期 TTL；
///   2. 同进程发布 [ResumeUpdatedLocalEvent] 时，[TwinKnowledgeService] 自动清空本地降级快照。
@SpringBootTest(properties = {
        "me.eneisyou.sp-svc-twin.redis-enabled=true"
})
@Testcontainers
class TwinR4jRedisIntegrationTest {

    @Container
    @SuppressWarnings("resource")
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void registerRedisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getFirstMappedPort());
    }

    @MockitoBean
    private ResumeModuleApi resumeModuleApi;

    @MockitoBean
    private VisitorModuleApi visitorModuleApi;

    @Autowired
    private TwinSessionManager sessionManager;

    @Autowired
    private TwinKnowledgeService knowledgeService;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    @DisplayName("在真实 Redis 7 容器中应写入 twin:session:<id> 明文 JSON 并附带有效 TTL")
    void shouldPersistSessionJsonWithTtlInRealRedis() {
        String sessionId = "r4j-it-" + UUID.randomUUID().toString().substring(0, 8);
        TwinSessionSnapshot turn1 = sessionManager.recordTurn(sessionId, "介绍下模块化单体架构", "flsp 采用 sp-app-flsp-jpa 模块化单体架构");
        TwinSessionSnapshot turn2 = sessionManager.recordTurn(sessionId, "托管 Redis 作用", "统一承接缓存、AI 会话与后台 Session");

        assertThat(turn1.turnCount()).isEqualTo(1);
        assertThat(turn2.turnCount()).isEqualTo(2);

        String redisKey = TwinSessionManager.KEY_PREFIX + sessionId;
        String rawJson = redisTemplate.opsForValue().get(redisKey);
        Long ttlSeconds = redisTemplate.getExpire(redisKey);

        assertThat(rawJson).isNotBlank().contains("托管 Redis 作用").contains("\"turnCount\":2");
        assertThat(ttlSeconds).isNotNull().isGreaterThan(0L).isLessThanOrEqualTo(1800L);

        Optional<TwinSessionSnapshot> loaded = sessionManager.findById(sessionId);
        assertThat(loaded).isPresent();
        assertThat(loaded.get().turnCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("收到同进程 ResumeUpdatedLocalEvent 时应自动清空内存降级快照")
    void shouldEvictFallbackCacheOnLocalResumeUpdatedEvent() {
        ResumeBundleDto liveBundle = new ResumeBundleDto(
                new ProfileDto(1L, "Live User", "Engineer", "Bio", "Tokyo", "a@b.com", null, null, true),
                List.of(), List.of(), List.of()
        );
        when(resumeModuleApi.getBundle()).thenReturn(liveBundle);
        assertThat(knowledgeService.loadResumeBundle().bundle().profile().fullName()).isEqualTo("Live User");

        eventPublisher.publishEvent(ResumeUpdatedLocalEvent.of("sp_svc_resume_jpa", "profile_updated:1"));

        when(resumeModuleApi.getBundle()).thenThrow(new RuntimeException("Temporary fault"));
        TwinKnowledgeService.KnowledgeSnapshot fallback = knowledgeService.loadResumeBundle();
        assertThat(fallback.degraded()).isTrue();
        assertThat(fallback.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
    }
}
