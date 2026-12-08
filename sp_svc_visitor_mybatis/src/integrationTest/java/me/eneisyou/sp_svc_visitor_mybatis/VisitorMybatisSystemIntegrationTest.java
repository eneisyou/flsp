package me.eneisyou.sp_svc_visitor_mybatis;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.sp_svc_visitor_mybatis.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor_mybatis.mapper.VisitorAuditLogMapper;
import me.eneisyou.sp_svc_visitor_mybatis.service.VisitorService;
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
 * 【文件定位】纯 MyBatis 4.0.1 版访客微服务真实 PostgreSQL 17 容器与双云 HTTP Push 集成测试（sp_svc_visitor_mybatis/src/integrationTest/java/.../VisitorMybatisSystemIntegrationTest.java）
 * <p>
 * - 所属层级：Gradle {@code jvm-test-suite} 独立集成测试套件（{@code src/integrationTest/java}）。
 * - 【作用与原理】
 *   与 {@code sp_svc_visitor_jpa} 中的同名测试保持 1:1 严格对称，在真实 {@code postgres:17-alpine} 容器下验证
 *   纯 MyBatis 注解 SQL、自增主键回填、原子点赞、{@code DataSourceTransactionManager} 的 {@code REQUIRES_NEW} 独立审计提交，
 *   以及 Serverless 入站端点 {@code POST /internal/events/visitor-invite} 的令牌鉴权、多云解码与幂等防重。
 */
@SpringBootTest(properties = {
        "me.eneisyou.sp-svc-visitor.rate-limit-per-minute=2",
        "me.eneisyou.sp-lib-config.messaging.push-token=visitor-mybatis-it-secret"
})
@AutoConfigureMockMvc
@Testcontainers
class VisitorMybatisSystemIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private VisitorService visitorService;

    @Autowired
    private VisitorAuditLogMapper auditLogMapper;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("真实 PostgreSQL 17 下纯 MyBatis 应跑通原子点赞、主键回填与 429 回滚时的 REQUIRES_NEW 独立审计")
    void shouldPersistAtomicLikeAndRequiresNewAuditInRealPostgres() {
        String slug = "mybatis-it-project-" + UUID.randomUUID().toString().substring(0, 8);
        ProjectLikeStatsDto firstLike = visitorService.incrementLike(slug);
        ProjectLikeStatsDto secondLike = visitorService.incrementLike(slug);

        assertThat(firstLike.likeCount()).isEqualTo(1L);
        assertThat(secondLike.likeCount()).isEqualTo(2L);

        String clientKey = "mybatis-it-client-" + UUID.randomUUID().toString().substring(0, 8);
        CreateVisitorMessageRequest req = new CreateVisitorMessageRequest(
                "真库验证访客MyBatis",
                "Osaka Cloud",
                "Principal Architect",
                "mybatis-it@example.com",
                "INTERVIEW_INVITE",
                "来自 Testcontainers 真实 PostgreSQL 17 的纯 MyBatis 访客邀约验证"
        );

        VisitorMessageDto first = visitorService.submitMessage(req, clientKey);
        VisitorMessageDto second = visitorService.submitMessage(req, clientKey);
        assertThat(first.id()).isNotNull();
        assertThat(second.id()).isGreaterThan(first.id());

        assertThatThrownBy(() -> visitorService.submitMessage(req, clientKey))
                .isInstanceOf(BusinessException.class);

        long rejectedAudits = auditLogMapper.findByClientKeyOrderByCreatedAtDescIdDesc(clientKey)
                .stream()
                .filter(log -> "REJECTED_RATE_LIMIT".equals(log.getOutcome()))
                .count();
        assertThat(rejectedAudits).isEqualTo(1L);
    }

    @Test
    @DisplayName("MyBatis 版 HTTP Push 端点应校验令牌、解码 GCP Pub/Sub 与阿里云 EventBridge 并幂等去重")
    void shouldVerifyTokenDecodeMultiCloudPushAndDeduplicate() throws Exception {
        String eventId = "evt-visitor-mybatis-" + UUID.randomUUID();
        String cloudEventJson = """
                {
                  "specversion": "1.0",
                  "id": "%s",
                  "source": "/sp_svc_visitor_mybatis",
                  "type": "me.eneisyou.visitor.message.submitted",
                  "subject": "message/202",
                  "time": "2026-12-09T00:00:00Z",
                  "traceid": "trace-mybatis-it-1",
                  "data": { "messageId": 202, "visitorName": "Aliyun Push" }
                }
                """.formatted(eventId);
        String gcpBase64 = Base64.getEncoder().encodeToString(cloudEventJson.getBytes(StandardCharsets.UTF_8));
        String gcpPushBody = """
                {
                  "message": {
                    "data": "%s",
                    "messageId": "pubsub-msg-002"
                  }
                }
                """.formatted(gcpBase64);

        mockMvc.perform(post("/internal/events/visitor-invite")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpPushBody))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/internal/events/visitor-invite")
                        .queryParam("token", "visitor-mybatis-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpPushBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PROCESSED"))
                .andExpect(jsonPath("$.data.event_id").value(eventId));

        mockMvc.perform(post("/internal/events/visitor-invite")
                        .header("X-Event-Token", "visitor-mybatis-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DUPLICATE_IGNORED"))
                .andExpect(jsonPath("$.data.event_id").value(eventId));
    }
}
