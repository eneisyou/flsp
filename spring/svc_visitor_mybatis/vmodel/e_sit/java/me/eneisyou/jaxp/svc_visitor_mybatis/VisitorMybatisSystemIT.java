// 声明本集成测试类所属包，与测试引导类 VisitorMybatisTestApplication 保持同包以便 @SpringBootTest 自动发现
package me.eneisyou.jaxp.svc_visitor_mybatis;

// 引入公共不可变作品互动统计 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
// 引入公共不可变访客留言 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 引入公共业务异常类（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java）
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
// 引入访客提交留言/邀约请求入参 record（同模块 dto/CreateVisitorMessageRequest.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.dto.CreateVisitorMessageRequest;
// 引入审计表 MyBatis 映射器（同模块 mapper/VisitorAuditLogMapper.java），用于直查真实 PostgreSQL 中的独立审计记录
import me.eneisyou.jaxp.svc_visitor_mybatis.mapper.VisitorAuditLogMapper;
// 引入待测纯 MyBatis 访客业务核心服务（同模块 service/VisitorService.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.service.VisitorService;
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

// 引入 UTF-8 字符集常量，用于构造 GCP Pub/Sub Push 的 Base64 编码载荷
import java.nio.charset.StandardCharsets;
// 引入 JDK Base64 编码器，模拟 GCP Pub/Sub Push 的 message.data 编码格式
import java.util.Base64;
// 引入 JDK UUID 生成器，为每次真库测试生成唯一 slug、clientKey 与 eventId 避免冲突
import java.util.UUID;

// 静态引入 AssertJ 流式值断言与异常断言入口
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
// 静态引入 MockMvc POST 请求构造器与响应断言匹配器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】纯 MyBatis 4.0.1 版访客业务域模块真实 PostgreSQL 17 容器与双云 HTTP Push 集成测试
 *            （{@code spring/svc_visitor_mybatis/vmodel/e_sit/java/me/eneisyou/jaxp/svc_visitor_mybatis/VisitorMybatisSystemIT.java}）
 *
 * - 所属层级：SIT 阶段 ITa（模块级真实数据库容器集成测试），遵循 Maven 标准命名约定 {@code *IT.java}，
 *   由 {@code pom.xml} 配置的 {@code maven-failsafe-plugin} 在 {@code verify} 阶段执行（PUT 阶段只跑 Surefire {@code *Test.java}，绝不拉起 Docker）。
 * - 【作用与原理】
 *   不启用 {@code test} Profile（加载 {@code vmodel/d_put/resources/application.yml}），拉起真实 {@code postgres:17-alpine} 容器，端到端验证：
 *   1. Liquibase 000/001/002/003 在 PostgreSQL 17 中真实建表与迁移；
 *   2. 纯 MyBatis 原子点赞、自增主键回填、第 3 次提交触发 429 回滚时 {@code DataSourceTransactionManager} 下 {@code REQUIRES_NEW} 独立审计落盘；
 *   3. Serverless 回调端点 {@code POST /internal/events/visitor-invite}（{@code event/VisitorEventPushController.java}）的
 *      无令牌拒绝（401）、GCP Pub/Sub Base64 包装体解码（{@code PROCESSED}）与同 {@code eventId} 阿里云直推重放幂等去重（{@code DUPLICATE_IGNORED}）。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_jpa/vmodel/e_sit/java/me/eneisyou/jaxp/svc_visitor_jpa/VisitorJpaSystemIT.java} 1:1 对称。
 */
// 【注解】@SpringBootTest(properties = ...)（来自 Spring Boot Test）：
//   1. 作用与效果：加载完整纯 MyBatis 测试上下文并临时覆写两项配置——将限流压低为 2 次/分钟、设置固定推送密钥 `visitor-mybatis-it-secret` 供鉴权断言。
//   2. 等效替代：新建单独 `application-it.yml` 配置档并用 `@ActiveProfiles("it")` 激活；少量测试覆写直接写在 `properties` 上更集中直观。
@SpringBootTest(properties = {
        "me.eneisyou.jaxp.visitor.rate-limit-per-minute=2",
        "me.eneisyou.jaxp.config.messaging.push-token=visitor-mybatis-it-secret"
})
// 【注解】@AutoConfigureMockMvc（来自 Spring Boot 4 WebMVC Test）：自动注册 `MockMvc` 用于测试 `/internal/events/visitor-invite` HTTP Push 回调。
@AutoConfigureMockMvc
// 【注解】@Testcontainers（来自 Testcontainers JUnit 5）：强制启用真实 Docker 容器生命周期管理，环境无 Docker 时直接报错绝不假绿跳过。
@Testcontainers
class VisitorMybatisSystemIT {

    // 【注解】@Container（来自 Testcontainers JUnit 5）：声明静态 PostgreSQL 17 容器字段，类内复用，测试结束后自动销毁。
    @Container
    // 【注解】@ServiceConnection（来自 Spring Boot 4 Testcontainers）：自动将容器动态分配的 JDBC URL、用户名与密码注入 Spring 数据源；
    //   完全替代早期的 `@DynamicPropertySource` 样板代码。
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    // 【注解】@Autowired（来自 Spring Framework）：注入连接真实 PostgreSQL 17 容器的 `VisitorService`。
    @Autowired
    private VisitorService visitorService;

    // 【注解】@Autowired（来自 Spring Framework）：注入 `VisitorAuditLogMapper` 代理，用于直接查库核验独立审计落盘条数。
    @Autowired
    private VisitorAuditLogMapper auditLogMapper;

    // 【注解】@Autowired（来自 Spring Framework）：注入 `MockMvc` 客户端测试双云 HTTP Push 回调接口。
    @Autowired
    private MockMvc mockMvc;

    // =========================================================================
    // 【分区】一、真实 PostgreSQL 17 下的原子点赞、主键回填与 REQUIRES_NEW 独立审计验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证真实 PostgreSQL 17 中纯 MyBatis 原子更新与独立子事务审计。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在 SIT 报告中说明本真库测试场景。
    @DisplayName("真实 PostgreSQL 17 下纯 MyBatis 应跑通原子点赞、主键回填与 429 回滚时的 REQUIRES_NEW 独立审计")
    void shouldPersistAtomicLikeAndRequiresNewAuditInRealPostgres() {
        // 1. 生成随机 slug，连续点赞两次验证首次建行（likeCount=1）与原子递增（likeCount=2）
        String slug = "mybatis-it-project-" + UUID.randomUUID().toString().substring(0, 8);
        ProjectLikeStatsDto firstLike = visitorService.incrementLike(slug);
        ProjectLikeStatsDto secondLike = visitorService.incrementLike(slug);

        assertThat(firstLike.likeCount()).isEqualTo(1L);
        assertThat(secondLike.likeCount()).isEqualTo(2L);

        // 2. 在 2 次/分钟限流阈值下连续提交 2 次，验证 PostgreSQL 自增主键递增回填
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

        // 3. 第 3 次提交触发 HTTP 429 回滚外层主事务，随后核对真实 PostgreSQL 中 REQUIRES_NEW 拦截审计条数为 1
        assertThatThrownBy(() -> visitorService.submitMessage(req, clientKey))
                .isInstanceOf(BusinessException.class);

        long rejectedAudits = auditLogMapper.findByClientKeyOrderByCreatedAtDescIdDesc(clientKey)
                .stream()
                .filter(log -> "REJECTED_RATE_LIMIT".equals(log.getOutcome()))
                .count();
        assertThat(rejectedAudits).isEqualTo(1L);
    }

    // =========================================================================
    // 【分区】二、Serverless HTTP Push 回调令牌鉴权、多云解码与幂等去重验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 `/internal/events/visitor-invite` 的 401 鉴权、GCP Base64 解码与重放幂等去重。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例覆盖双云 HTTP Push 回调全链路。
    @DisplayName("MyBatis 版 HTTP Push 端点应校验令牌、解码 GCP Pub/Sub 与阿里云 EventBridge 并幂等去重")
    void shouldVerifyTokenDecodeMultiCloudPushAndDeduplicate() throws Exception {
        // 构造标准 CloudEvents 1.0 JSON 及其 GCP Pub/Sub Push Base64 包装体
        String eventId = "evt-visitor-mybatis-" + UUID.randomUUID();
        String cloudEventJson = """
                {
                  "specversion": "1.0",
                  "id": "%s",
                  "source": "/svc_visitor_mybatis",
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

        // 1. 不带令牌请求必须被 EventPushGuard 拦截返回 HTTP 401 Unauthorized
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpPushBody))
                .andExpect(status().isUnauthorized());

        // 2. 携带 GCP 查询参数 `?token=...` 推送 Base64 包装体，断言成功解码并首次处理（PROCESSED）
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .queryParam("token", "visitor-mybatis-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gcpPushBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PROCESSED"))
                .andExpect(jsonPath("$.data.event_id").value(eventId));

        // 3. 携带阿里云请求头 `X-Event-Token` 重放同一 eventId 的直推 CloudEvent，断言幂等跳过（DUPLICATE_IGNORED）并返回 200 ACK
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .header("X-Event-Token", "visitor-mybatis-it-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DUPLICATE_IGNORED"))
                .andExpect(jsonPath("$.data.event_id").value(eventId));
    }
}
