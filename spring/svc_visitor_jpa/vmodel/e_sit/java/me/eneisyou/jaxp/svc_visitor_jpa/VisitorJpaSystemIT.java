// 声明本集成测试类所属包，与测试引导类 VisitorJpaTestApplication 处于同一根包以便 @SpringBootTest 自动发现
package me.eneisyou.jaxp.svc_visitor_jpa;

// 引入公共不可变作品互动统计 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
// 引入公共不可变访客留言 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 引入公共业务异常类（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java）
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
// 引入访客提交留言/邀约请求入参 record（同模块 dto/CreateVisitorMessageRequest.java）
import me.eneisyou.jaxp.svc_visitor_jpa.dto.CreateVisitorMessageRequest;
// 引入审计表 JPA 仓储接口（同模块 repository/VisitorAuditLogRepository.java），用于直查真实 PostgreSQL 审计记录
import me.eneisyou.jaxp.svc_visitor_jpa.repository.VisitorAuditLogRepository;
// 引入待测纯 JPA 访客核心业务服务（同模块 service/VisitorService.java）
import me.eneisyou.jaxp.svc_visitor_jpa.service.VisitorService;
// 引入 JUnit 5 中文可读用例名注解
import org.junit.jupiter.api.DisplayName;
// 引入 JUnit 5 测试方法标记注解
import org.junit.jupiter.api.Test;
// 引入 Spring 依赖注入注解
import org.springframework.beans.factory.annotation.Autowired;
// 引入 Spring Boot 完整应用上下文测试启动注解
import org.springframework.boot.test.context.SpringBootTest;
// 引入 Spring Boot 4 Testcontainers 服务连接自动注入注解
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
// 引入 Spring Boot 4 WebMVC 测试自动配置注解（负责注册 MockMvc）
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
// 引入 HTTP 媒体类型常量类
import org.springframework.http.MediaType;
// 引入 Spring MVC 进程内模拟 HTTP 客户端，用于测试 /internal/events/visitor-invite 回调端点
import org.springframework.test.web.servlet.MockMvc;
// 引入 Testcontainers 容器字段生命周期管理注解
import org.testcontainers.junit.jupiter.Container;
// 引入 Testcontainers JUnit 5 扩展激活注解
import org.testcontainers.junit.jupiter.Testcontainers;
// 引入 Testcontainers PostgreSQL 专用容器封装类
import org.testcontainers.postgresql.PostgreSQLContainer;

// 引入 UTF-8 字符集常量，用于构造 GCP Pub/Sub Base64 编码载荷
import java.nio.charset.StandardCharsets;
// 引入 JDK Base64 编码器，模拟 GCP Pub/Sub Push 的 message.data 编码格式
import java.util.Base64;
// 引入 JDK UUID 生成器，为每次真库测试生成唯一 slug、clientKey 与 eventId
import java.util.UUID;

// 静态引入 AssertJ 流式值断言与异常断言入口
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
// 静态引入 MockMvc POST 请求构造器与响应断言匹配器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】纯 JPA 版访客业务域模块真实 PostgreSQL 17 容器与双云 HTTP Push 集成测试
 *            （{@code spring/svc_visitor_jpa/vmodel/e_sit/java/me/eneisyou/jaxp/svc_visitor_jpa/VisitorJpaSystemIT.java}）
 *
 * - 所属层级：SIT 阶段 ITa（模块级真实数据库容器集成测试），遵循 Maven 标准命名约定 {@code *IT.java}，
 *   由 {@code pom.xml} 配置的 {@code maven-failsafe-plugin} 在 {@code verify} 阶段执行（PUT 阶段只跑 Surefire {@code *Test.java}，绝不拉起 Docker）。
 * - 【作用与原理】
 *   不启用 {@code test} Profile（加载 {@code vmodel/d_put/resources/application.yml}，开启 Hibernate {@code ddl-auto: validate} 严格校验），
 *   拉起真实 {@code postgres:17-alpine} 容器，端到端验证 H2 无法完整覆盖的生产级核心链路：
 *   1. Liquibase 000/001/002/003 迁移 + Hibernate {@code ddl-auto: validate} 在真实 PostgreSQL 17 上零偏差通过；
 *   2. 数据库级原子 {@code UPDATE like_count = like_count + 1} 点赞递增；
 *   3. {@code Propagation.REQUIRES_NEW} 独立审计子事务在真实 PostgreSQL 连接池下独立提交（第 3 次提交触发 429 回滚时审计留存）；
 *   4. Serverless 回调端点 {@code POST /internal/events/visitor-invite}（{@code event/VisitorEventPushController.java}）的
 *      无令牌 401 拒绝、GCP Pub/Sub Base64 包装体解码（{@code PROCESSED}）与同 {@code eventId} 阿里云直推重放幂等去重（{@code DUPLICATE_IGNORED}）。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_mybatis/vmodel/e_sit/java/me/eneisyou/jaxp/svc_visitor_mybatis/VisitorMybatisSystemIT.java} 1:1 对称。
 */
// 【注解】@SpringBootTest(properties = ...)（来自 Spring Boot Test）：加载默认配置（开启 `ddl-auto: validate`），
//   仅临时覆写限流上限为 2 次/分钟、固定推送校验密钥为 `visitor-it-secret` 便于断言。
@SpringBootTest(properties = {
        "me.eneisyou.jaxp.visitor.rate-limit-per-minute=2",
        "me.eneisyou.jaxp.config.messaging.push-token=visitor-it-secret"
})
// 【注解】@AutoConfigureMockMvc（来自 Spring Boot 4 WebMVC Test）：注册 `MockMvc` 用于测试 HTTP Push 回调协议解码与鉴权。
@AutoConfigureMockMvc
// 【注解】@Testcontainers（来自 Testcontainers JUnit 5）：强制启用真实 Docker 容器生命周期管理，无 Docker 时直接红灯绝不假绿跳过。
@Testcontainers
class VisitorJpaSystemIT {

    // 【注解】@Container（来自 Testcontainers JUnit 5）：声明类级复用静态 PostgreSQL 17 容器，用例全部结束后自动销毁。
    @Container
    // 【注解】@ServiceConnection（来自 Spring Boot 4 Testcontainers）：自动将容器动态映射的 JDBC 连接信息注入 Spring 数据源；
    //   完全替代早期的 `@DynamicPropertySource` 样板代码。
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    // 【注解】@Autowired（来自 Spring Framework）：注入连接真实 PostgreSQL 17 容器的 `VisitorService`。
    @Autowired
    private VisitorService visitorService;

    // 【注解】@Autowired（来自 Spring Framework）：注入 `VisitorAuditLogRepository` 代理，用于直查真实 PostgreSQL 中的独立审计记录。
    @Autowired
    private VisitorAuditLogRepository auditLogRepository;

    // 【注解】@Autowired（来自 Spring Framework）：注入 `MockMvc` 客户端测试双云 HTTP Push 回调端点。
    @Autowired
    private MockMvc mockMvc;

    // =========================================================================
    // 【分区】一、真实 PostgreSQL 17 下的原子点赞、留言提交与 REQUIRES_NEW 独立审计验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证真实 PostgreSQL 17 下原子点赞、自增主键回填与 429 回滚时独立审计留存。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在 SIT 报告中说明本真库测试场景。
    @DisplayName("真实 PostgreSQL 17 下应跑通原子点赞、留言提交与 429 回滚时的 REQUIRES_NEW 独立审计")
    void shouldPersistAtomicLikeAndRequiresNewAuditInRealPostgres() {
        // 1. 生成随机 slug，连续点赞两次验证首次建行（1）与原子加一（2）
        String slug = "pg-it-project-" + UUID.randomUUID().toString().substring(0, 8);
        ProjectLikeStatsDto firstLike = visitorService.incrementLike(slug);
        ProjectLikeStatsDto secondLike = visitorService.incrementLike(slug);

        assertThat(firstLike.likeCount()).isEqualTo(1L);
        assertThat(secondLike.likeCount()).isEqualTo(2L);

        // 2. 在 2 次/分钟限流阈值下连续提交 2 次，验证 PostgreSQL 自增主键递增回填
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

        // 3. 第 3 次提交触发 429 限流并回滚外层主事务，随后核对真实 PostgreSQL 中 REQUIRES_NEW 拦截审计条数为 1
        assertThatThrownBy(() -> visitorService.submitMessage(req, clientKey))
                .isInstanceOf(BusinessException.class);

        long rejectedAudits = auditLogRepository.findByClientKeyOrderByCreatedAtDescIdDesc(clientKey)
                .stream()
                .filter(log -> "REJECTED_RATE_LIMIT".equals(log.getOutcome()))
                .count();
        assertThat(rejectedAudits).isEqualTo(1L);
    }

    // =========================================================================
    // 【分区】二、Serverless HTTP Push 回调令牌鉴权、多云解码与幂等去重验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 `/internal/events/visitor-invite` 的 401 鉴权、GCP Base64 解码与阿里云重放幂等去重。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例覆盖双云 HTTP Push 回调全链路。
    @DisplayName("Serverless HTTP Push 端点应校验令牌、解码 GCP Pub/Sub 与阿里云 EventBridge 并按 eventId 幂等去重")
    void shouldVerifyTokenDecodeMultiCloudPushAndDeduplicate() throws Exception {
        // 构造标准 CloudEvents 1.0 JSON 及其 GCP Pub/Sub Push Base64 包装体
        String eventId = "evt-visitor-jpa-" + UUID.randomUUID();
        String cloudEventJson = """
                {
                  "specversion": "1.0",
                  "id": "%s",
                  "source": "/svc_visitor_jpa",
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

        // 1. 缺令牌或错误令牌必须被 EventPushGuard 拦回 HTTP 401 Unauthorized
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpPushBody))
                .andExpect(status().isUnauthorized());

        // 2. 携带 GCP 查询参数 `?token=...` 推送 Base64 包装体，断言成功解码并首次处理（PROCESSED）
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .queryParam("token", "visitor-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpPushBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PROCESSED"))
                .andExpect(jsonPath("$.data.event_id").value(eventId));

        // 3. 同一 eventId 经阿里云 EventBridge 风格（请求头 `X-Event-Token`）重放时必须幂等跳过（DUPLICATE_IGNORED）并返回 200 ACK
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .header("X-Event-Token", "visitor-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DUPLICATE_IGNORED"))
                .andExpect(jsonPath("$.data.event_id").value(eventId));
    }
}
