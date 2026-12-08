package me.eneisyou.sp_svc_twin_r4j;

import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionManager;
import me.eneisyou.sp_svc_twin_r4j.manager.TwinSessionSnapshot;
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
 * 【文件定位】Resilience4j 版数字分身真实 Redis 7 容器与 HTTP Push 缓存失效集成测试（sp_svc_twin_r4j/src/integrationTest/java/.../TwinR4jRedisIntegrationTest.java）
 * <p>
 * - 所属层级：Gradle {@code jvm-test-suite} 独立集成测试套件（{@code src/integrationTest/java}）。
 * - 【作用与原理】
 *   拉起真实 {@code redis:7-alpine} Docker 容器，端到端验证两项核心云原生能力：
 *   <ol>
 *     <li>{@link TwinSessionManager} 使用 {@link StringRedisTemplate} + Jackson 3 把会话 JSON 写入真实 Redis 键
 *         {@code twin:session:<id>}，并正确设置 30 分钟（> 0 秒）滑动过期 TTL；</li>
 *     <li>{@code POST /internal/events/resume-updated} 校验令牌、解码 GCP Pub/Sub Push 与阿里云 EventBridge 信封，
 *         触发内存简历缓存失效并对重复 {@code eventId} 幂等忽略。</li>
 *   </ol>
 */
@SpringBootTest(properties = {
        "me.eneisyou.sp-svc-twin.redis-enabled=true",
        "me.eneisyou.sp-lib-config.messaging.push-token=twin-r4j-it-secret"
})
@AutoConfigureMockMvc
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

    @Autowired
    private TwinSessionManager sessionManager;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("在真实 Redis 7 容器中应写入 twin:session:<id> 明文 JSON 并附带有效 TTL")
    void shouldPersistSessionJsonWithTtlInRealRedis() {
        String sessionId = "r4j-it-" + UUID.randomUUID().toString().substring(0, 8);
        TwinSessionSnapshot turn1 = sessionManager.recordTurn(sessionId, "介绍下微服务架构", "flsp 采用 15 模块平铺式双栈 Monorepo");
        TwinSessionSnapshot turn2 = sessionManager.recordTurn(sessionId, "双云消息如何切换", "基于 CloudEvents + MESSAGING_PROVIDER");

        assertThat(turn1.turnCount()).isEqualTo(1);
        assertThat(turn2.turnCount()).isEqualTo(2);

        String redisKey = TwinSessionManager.KEY_PREFIX + sessionId;
        String rawJson = redisTemplate.opsForValue().get(redisKey);
        Long ttlSeconds = redisTemplate.getExpire(redisKey);

        assertThat(rawJson).isNotBlank().contains("双云消息如何切换").contains("\"turnCount\":2");
        assertThat(ttlSeconds).isNotNull().isGreaterThan(0L).isLessThanOrEqualTo(1800L);

        Optional<TwinSessionSnapshot> loaded = sessionManager.findById(sessionId);
        assertThat(loaded).isPresent();
        assertThat(loaded.get().turnCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("简历更新 HTTP Push 端点应拦截无令牌请求、正确驱逐缓存并按 eventId 幂等去重")
    void shouldEvictCacheViaMultiCloudHttpPushWithIdempotency() throws Exception {
        String eventId = "evt-resume-r4j-" + UUID.randomUUID();
        String cloudEventJson = """
                {
                  "specversion": "1.0",
                  "id": "%s",
                  "source": "/sp_svc_resume_jpa",
                  "type": "me.eneisyou.resume.updated",
                  "subject": "profile",
                  "time": "2026-12-09T00:00:00Z",
                  "traceid": "trace-twin-r4j-1",
                  "data": { "target": "profile", "action": "updated" }
                }
                """.formatted(eventId);
        String gcpBase64 = Base64.getEncoder().encodeToString(cloudEventJson.getBytes(StandardCharsets.UTF_8));
        String gcpEnvelope = """
                { "message": { "data": "%s", "messageId": "pubsub-twin-1" } }
                """.formatted(gcpBase64);

        mockMvc.perform(post("/internal/events/resume-updated")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpEnvelope))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/internal/events/resume-updated")
                        .queryParam("token", "twin-r4j-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpEnvelope))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PROCESSED"))
                .andExpect(jsonPath("$.data.cache_evicted").value(true));

        mockMvc.perform(post("/internal/events/resume-updated")
                        .header("X-Event-Token", "twin-r4j-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DUPLICATE_IGNORED"))
                .andExpect(jsonPath("$.data.cache_evicted").value(false));
    }
}
