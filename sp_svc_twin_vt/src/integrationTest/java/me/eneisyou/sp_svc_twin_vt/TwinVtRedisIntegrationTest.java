package me.eneisyou.sp_svc_twin_vt;

import me.eneisyou.sp_svc_twin_vt.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_vt.manager.TwinSessionSnapshot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】Java 25 虚拟线程版数字分身真实 Redis 7 容器与 HTTP Push 缓存失效集成测试（sp_svc_twin_vt/src/integrationTest/java/.../TwinVtRedisIntegrationTest.java）
 * <p>
 * - 所属层级：Gradle {@code jvm-test-suite} 独立集成测试套件（{@code src/integrationTest/java}）。
 * - 【作用与原理】
 *   与 {@code sp_svc_twin_r4j} 中的 {@code TwinR4jRedisIntegrationTest} 形成 1:1 严格对照，验证开启虚拟线程后
 *   {@link TwinSessionManager} 写入真实 Redis 7 容器的明文 JSON、30 分钟 TTL 续期，以及
 *   {@code POST /internal/events/resume-updated} 的多云推送解码、令牌防伪与幂等去重能力。
 */
@SpringBootTest(properties = {
        "me.eneisyou.sp-svc-twin.redis-enabled=true",
        "me.eneisyou.sp-lib-config.messaging.push-token=twin-vt-it-secret"
})
@AutoConfigureMockMvc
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

    @Autowired
    private TwinSessionManager sessionManager;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private MockMvc mockMvc;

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
    @DisplayName("虚拟线程版简历更新 HTTP Push 端点应校验令牌、驱逐缓存并幂等去重")
    void shouldEvictCacheViaMultiCloudHttpPushWithIdempotency() throws Exception {
        String eventId = "evt-resume-vt-" + UUID.randomUUID();
        String cloudEventJson = """
                {
                  "specversion": "1.0",
                  "id": "%s",
                  "source": "/sp_svc_resume_mybatis",
                  "type": "me.eneisyou.resume.updated",
                  "subject": "project/1",
                  "time": "2026-12-09T00:00:00Z",
                  "traceid": "trace-twin-vt-1",
                  "data": { "target": "project", "action": "deleted" }
                }
                """.formatted(eventId);
        String gcpBase64 = Base64.getEncoder().encodeToString(cloudEventJson.getBytes(StandardCharsets.UTF_8));
        String gcpEnvelope = """
                { "message": { "data": "%s", "messageId": "pubsub-twin-vt-1" } }
                """.formatted(gcpBase64);

        mockMvc.perform(post("/internal/events/resume-updated")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpEnvelope))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/internal/events/resume-updated")
                        .queryParam("token", "twin-vt-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpEnvelope))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PROCESSED"))
                .andExpect(jsonPath("$.data.cache_evicted").value(true));

        mockMvc.perform(post("/internal/events/resume-updated")
                        .header("X-Event-Token", "twin-vt-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DUPLICATE_IGNORED"))
                .andExpect(jsonPath("$.data.cache_evicted").value(false));
    }
}
