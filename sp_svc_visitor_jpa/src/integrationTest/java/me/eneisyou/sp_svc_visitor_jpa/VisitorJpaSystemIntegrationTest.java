package me.eneisyou.sp_svc_visitor_jpa;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.sp_svc_visitor_jpa.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor_jpa.repository.VisitorAuditLogRepository;
import me.eneisyou.sp_svc_visitor_jpa.service.VisitorService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】纯 JPA 版访客微服务真实 PostgreSQL 17 容器与双云 HTTP Push 集成测试（sp_svc_visitor_jpa/src/integrationTest/java/.../VisitorJpaSystemIntegrationTest.java）
 * <p>
 * - 所属层级：Gradle {@code jvm-test-suite} 独立集成测试套件（{@code src/integrationTest/java}）。
 * - 【作用与原理】
 *   在真实 {@code postgres:17-alpine} 容器上验证 H2 内存库无法完全模拟的生产级核心链路：
 *   <ol>
 *     <li>Liquibase 建表迁移 + Hibernate {@code ddl-auto: validate} 在真实 PostgreSQL 17 引擎上零偏差通过；</li>
 *     <li>数据库级原子 {@code UPDATE like_count = like_count + 1} 点赞递增；</li>
 *     <li>{@code Propagation.REQUIRES_NEW} 独立审计子事务在真实 PostgreSQL 连接池下独立提交（外层主事务因 429 限流回滚时审计记录依然保留）；</li>
 *     <li>Serverless 入站端点 {@code POST /internal/events/visitor-invite} 对谷歌云 Pub/Sub Base64 信封、阿里云 EventBridge 信封、
 *         非法令牌 401 拦截以及相同 {@code eventId} 幂等去重的端到端校验。</li>
 *   </ol>
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：加载生产默认配置（开启 ddl-auto: validate），仅覆写限流阈值与内部 Push 校验口令便于测试断言。
@SpringBootTest(properties = {
        "me.eneisyou.sp-svc-visitor.rate-limit-per-minute=2",
        "me.eneisyou.sp-lib-config.messaging.push-token=visitor-it-secret"
})
// 【注解】@AutoConfigureMockMvc（来自 Spring Boot 4 WebMVC Test）：注册 MockMvc 验证 HTTP Push 端点协议编解码与状态码。
@AutoConfigureMockMvc
// 【注解】@Testcontainers（来自 Testcontainers JUnit 5）：强制拉起真实 PostgreSQL 17 容器，禁止无 Docker 时假绿跳过。
@Testcontainers
class VisitorJpaSystemIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private VisitorService visitorService;

    @Autowired
    private VisitorAuditLogRepository auditLogRepository;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("真实 PostgreSQL 17 下应跑通原子点赞、留言提交与 429 回滚时的 REQUIRES_NEW 独立审计")
    void shouldPersistAtomicLikeAndRequiresNewAuditInRealPostgres() {
        String slug = "pg-it-project-" + UUID.randomUUID().toString().substring(0, 8);
        ProjectLikeStatsDto firstLike = visitorService.incrementLike(slug);
        ProjectLikeStatsDto secondLike = visitorService.incrementLike(slug);

        assertThat(firstLike.likeCount()).isEqualTo(1L);
        assertThat(secondLike.likeCount()).isEqualTo(2L);

        String clientKey = "pg-it-client-" + UUID.randomUUID().toString().substring(0, 8);
        CreateVisitorMessageRequest req = new CreateVisitorMessageRequest(
                "真库验证访客",
                "Tokyo Tech",
                "Staff Engineer",
                "pg-it@example.com",
                "INTERVIEW_INVITE",
                "来自 Testcontainers 真实 PostgreSQL 17 的访客邀约验证"
        );

        VisitorMessageDto first = visitorService.submitMessage(req, clientKey);
        VisitorMessageDto second = visitorService.submitMessage(req, clientKey);
        assertThat(first.id()).isNotNull();
        assertThat(second.id()).isGreaterThan(first.id());

        // 第 3 次提交触发每分钟 2 次的 429 限流并回滚外层事务，但 REQUIRES_NEW 审计子事务应独立提交留存
        assertThatThrownBy(() -> visitorService.submitMessage(req, clientKey))
                .isInstanceOf(BusinessException.class);

        long rejectedAudits = auditLogRepository.findByClientKeyOrderByCreatedAtDescIdDesc(clientKey)
                .stream()
                .filter(log -> "REJECTED_RATE_LIMIT".equals(log.getOutcome()))
                .count();
        assertThat(rejectedAudits).isEqualTo(1L);
    }

    @Test
    @DisplayName("Serverless HTTP Push 端点应校验令牌、解码 GCP Pub/Sub 与阿里云 EventBridge 并按 eventId 幂等去重")
    void shouldVerifyTokenDecodeMultiCloudPushAndDeduplicate() throws Exception {
        String eventId = "evt-visitor-jpa-" + UUID.randomUUID();
        String cloudEventJson = """
                {
                  "specversion": "1.0",
                  "id": "%s",
                  "source": "/sp_svc_visitor_jpa",
                  "type": "me.eneisyou.visitor.message.submitted",
                  "subject": "message/101",
                  "time": "2026-12-09T00:00:00Z",
                  "traceid": "trace-pg-it-1",
                  "data": { "messageId": 101, "visitorName": "GCP Push" }
                }
                """.formatted(eventId);
        String gcpBase64 = Base64.getEncoder().encodeToString(cloudEventJson.getBytes(StandardCharsets.UTF_8));
        String gcpPushBody = """
                {
                  "message": {
                    "data": "%s",
                    "messageId": "pubsub-msg-001"
                  },
                  "subscription": "projects/demo/subscriptions/visitor-push"
                }
                """.formatted(gcpBase64);

        // 1. 缺令牌或错误令牌必须被 401 拦截，防止公网伪造云端推送
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpPushBody))
                .andExpect(status().isUnauthorized());

        // 2. 携带合法查询参数 ?token=...（GCP Pub/Sub Push 常见模式）首次消费返回 PROCESSED
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .queryParam("token", "visitor-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpPushBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PROCESSED"))
                .andExpect(jsonPath("$.data.event_id").value(eventId));

        // 3. 同一 eventId 经阿里云 EventBridge 风格（携带 X-Event-Token 头）再次投递时必须幂等忽略返回 DUPLICATE_IGNORED
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .header("X-Event-Token", "visitor-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DUPLICATE_IGNORED"))
                .andExpect(jsonPath("$.data.event_id").value(eventId));
    }
}
