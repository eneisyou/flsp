package me.eneisyou.sp_svc_twin_vt;

import me.eneisyou.ja_lib_common.api.ResumeModuleApi;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.event.ResumeUpdatedLocalEvent;
import me.eneisyou.sp_svc_twin_vt.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_vt.manager.TwinSessionSnapshot;
import me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService;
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

/// 【文件定位】Java 25 虚拟线程版数字分身真实 Redis 7 容器与进程内缓存刷新集成测试（sp_svc_twin_vt/src/integrationTest/java/.../TwinVtRedisIntegrationTest.java）
@SpringBootTest(properties = {
        "me.eneisyou.sp-svc-twin.redis-enabled=true"
})
@Testcontainers
class TwinVtRedisIntegrationTest {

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
    @DisplayName("在真实 Redis 7 容器中虚拟线程版应写入 twin:session:<id> 明文 JSON 并附带有效 TTL")
    void shouldPersistSessionJsonWithTtlInRealRedis() {
        String sessionId = "vt-it-" + UUID.randomUUID().toString().substring(0, 8);
        TwinSessionSnapshot turn1 = sessionManager.recordTurn(sessionId, "虚拟线程优势", "Java 25 虚拟线程降低阻塞 I/O 开销");
        TwinSessionSnapshot turn2 = sessionManager.recordTurn(sessionId, "ScopedValue 作用", "不可变结构化上下文安全透传 traceId");

        assertThat(turn1.turnCount()).isEqualTo(1);
        assertThat(turn2.turnCount()).isEqualTo(2);

        String redisKey = TwinSessionManager.KEY_PREFIX + sessionId;
        String rawJson = redisTemplate.opsForValue().get(redisKey);
        Long ttlSeconds = redisTemplate.getExpire(redisKey);

        assertThat(rawJson).isNotBlank().contains("ScopedValue 作用").contains("\"turnCount\":2");
        assertThat(ttlSeconds).isNotNull().isGreaterThan(0L).isLessThanOrEqualTo(1800L);

        Optional<TwinSessionSnapshot> loaded = sessionManager.findById(sessionId);
        assertThat(loaded).isPresent();
        assertThat(loaded.get().turnCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("虚拟线程版收到同进程 ResumeUpdatedLocalEvent 时应自动清空内存降级快照")
    void shouldEvictFallbackCacheOnLocalResumeUpdatedEvent() {
        ResumeBundleDto liveBundle = new ResumeBundleDto(
                new ProfileDto(1L, "Live VT User", "Engineer", "Bio", "Tokyo", "a@b.com", null, null, true),
                List.of(), List.of(), List.of()
        );
        when(resumeModuleApi.getBundle()).thenReturn(liveBundle);
        assertThat(knowledgeService.loadResumeBundle().bundle().profile().fullName()).isEqualTo("Live VT User");

        eventPublisher.publishEvent(ResumeUpdatedLocalEvent.of("sp_svc_resume_mybatis", "project_updated:1"));

        when(resumeModuleApi.getBundle()).thenThrow(new RuntimeException("Temporary fault"));
        TwinKnowledgeService.KnowledgeSnapshot fallback = knowledgeService.loadResumeBundle();
        assertThat(fallback.degraded()).isTrue();
        assertThat(fallback.toolUsed()).isEqualTo(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
    }
}
