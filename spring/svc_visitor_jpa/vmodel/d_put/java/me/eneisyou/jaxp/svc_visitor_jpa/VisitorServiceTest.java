// 声明本测试类所属包，与测试引导类 VisitorJpaTestApplication 处于同一根包下
package me.eneisyou.jaxp.svc_visitor_jpa;

// 引入公共不可变作品互动统计 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
// 引入公共不可变访客留言 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 引入公共业务异常类（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java）
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
// 引入 Java 25 ScopedValue 追踪上下文工具类（同模块 context/VisitorTraceContext.java）
import me.eneisyou.jaxp.svc_visitor_jpa.context.VisitorTraceContext;
// 引入访客提交留言/邀约请求入参 record（同模块 dto/CreateVisitorMessageRequest.java）
import me.eneisyou.jaxp.svc_visitor_jpa.dto.CreateVisitorMessageRequest;
// 引入独立审计流水 JPA 实体（同模块 entity/VisitorAuditLogEntity.java）
import me.eneisyou.jaxp.svc_visitor_jpa.entity.VisitorAuditLogEntity;
// 引入访客留言 JPA 实体（同模块 entity/VisitorMessageEntity.java）
import me.eneisyou.jaxp.svc_visitor_jpa.entity.VisitorMessageEntity;
// 引入独立子事务审计管理器（同模块 manager/VisitorAuditManager.java）
import me.eneisyou.jaxp.svc_visitor_jpa.manager.VisitorAuditManager;
// 引入访客留言 JPA 仓储接口（同模块 repository/VisitorMessageRepository.java）
import me.eneisyou.jaxp.svc_visitor_jpa.repository.VisitorMessageRepository;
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
// 引入 Spring Test Profile 激活注解
import org.springframework.test.context.ActiveProfiles;
// 引入 Spring 编程式事务模板，用于精准构造“外层写库后抛异常回滚 + 内层 REQUIRES_NEW 提交”对照实验
import org.springframework.transaction.support.TransactionTemplate;

// 引入 JDK UTC 时间戳类型 Instant
import java.time.Instant;
// 引入 JDK List 集合接口
import java.util.List;

// 静态引入 AssertJ 流式值断言与异常断言入口
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 【文件定位】纯 JPA 访客模块核心业务、Spring 事务隔离与 Java 25 {@code ScopedValue} 集成测试
 *            （{@code spring/svc_visitor_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_jpa/VisitorServiceTest.java}）
 *
 * - 所属层级：后端访客互动域模块（JPA 线） -&gt; PUT 阶段离线业务与事务集成测试（零 Docker 容器，连接随机 H2 内存库）。
 * - 【作用与原理】
 *   在完整纯 JPA Spring Boot 上下文中逐项验证 5 大核心行为：
 *   1. Liquibase 000/001/002/003 脚本初始化与 JPA 实体基础查询；
 *   2. Java 25 {@code ScopedValue} 作用域内传递 {@code traceId}、退出自动释放、{@code @ToString(exclude = "contact")} 隐私脱敏、{@code ACCEPTED} 审计与审核/删除；
 *   3. {@code @Modifying(clearAutomatically = true)} 原子点赞与浏览递增（涵盖已有作品大小写归一化与新作品首次建行，确认一级缓存不读旧值）；
 *   4. 滑动窗口第 4 次提交抛出 HTTP 429 回滚外层主事务，而 {@code VisitorAuditManager} 在 {@code REQUIRES_NEW} 子事务中提交的 {@code REJECTED_RATE_LIMIT} 审计记录留存；
 *   5. 通过 {@link TransactionTemplate} 显式构造“外层 {@code saveAndFlush} 后抛异常回滚 + 内层 {@code REQUIRES_NEW} 写审计”实验，验证事务彻底隔离。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_mybatis/VisitorServiceTest.java} 的 5 个用例完全对称。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：启动完整纯 JPA 测试上下文，真实验证 Liquibase、Hibernate、AOP 切面与 `JpaTransactionManager` 协同工作。
@SpringBootTest
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：启用 `spring/svc_visitor_jpa/vmodel/d_put/resources/application-test.yml`，
//   使用随机隔离 H2 内存库并将每分钟限流上限设为 3 次。
@ActiveProfiles("test")
class VisitorServiceTest {

    // 【注解】@Autowired（来自 Spring Framework）：注入带事务、并发限制与审计代理的 `VisitorService` Bean。
    @Autowired
    private VisitorService visitorService;

    // 【注解】@Autowired（来自 Spring Framework）：注入独立事务管理器 `VisitorAuditManager`，用于反查审计表和触发 `REQUIRES_NEW` 对照实验。
    @Autowired
    private VisitorAuditManager visitorAuditManager;

    // 【注解】@Autowired（来自 Spring Framework）：注入 JPA 留言仓储，用于回滚实验直接写库与核对总行数和 `toString` 脱敏。
    @Autowired
    private VisitorMessageRepository visitorMessageRepository;

    // 【注解】@Autowired（来自 Spring Framework）：注入由 Spring Boot 自动基于 `JpaTransactionManager` 注册的编程式事务模板。
    @Autowired
    private TransactionTemplate transactionTemplate;

    // =========================================================================
    // 【分区】一、Liquibase 示例数据加载与 ScopedValue 留言全流程验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 002 种子留言（含已审核与待审核）与项目统计正确加载。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例核验公开列表、全量列表差异以及作品统计初始数据。
    @DisplayName("应加载 Liquibase dev 示例留言（含已审核与待审核）及项目统计")
    void shouldLoadSeededData() {
        List<VisitorMessageDto> approved = visitorService.listApprovedMessages();
        List<VisitorMessageDto> all = visitorService.listAllMessages();

        assertThat(approved).isNotEmpty();
        assertThat(all.size()).isGreaterThan(approved.size());
        assertThat(visitorService.listProjectStats())
                .extracting(ProjectLikeStatsDto::projectSlug)
                .contains("jaxp-monorepo", "digital-twin-engine");
    }

    // 【注解】@Test（来自 JUnit 5）：验证 `ScopedValue` 自动清理、实体 `@ToString` 隐私脱敏、`ACCEPTED` 审计与审核/删除全流程。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例综合验证 `ScopedValue` 与留言生命周期。
    @DisplayName("应支持在 JDK 25 ScopedValue 作用域内提交留言、审核通过、写审计并删除，出块自动清理")
    void shouldSubmitApproveAndDeleteMessageWithScopedValue() {
        // 构造含私密邮箱 `secret-kenji@kumo.jp` 的面试邀约请求
        CreateVisitorMessageRequest request = new CreateVisitorMessageRequest(
                "Kenji Tanaka",
                "Kumo Tech",
                "Staff Architect",
                "secret-kenji@kumo.jp",
                "INTERVIEW_INVITE",
                "希望沟通后端架构师岗位机会"
        );

        // 在 ScopedValue 受控作用域内提交留言，并断言作用域内能准确读取自定义 traceId
        String traceId = "trace-jpa-vt-001";
        VisitorMessageDto created = ScopedValue.where(VisitorTraceContext.TRACE_ID, traceId)
                .call(() -> {
                    assertThat(VisitorTraceContext.currentTraceId()).isEqualTo(traceId);
                    return visitorService.submitMessage(request, "client-jpa-lifecycle");
                });

        // 退出 ScopedValue 代码块后自动恢复默认占位值 `"local-test"`，杜绝串号
        assertThat(VisitorTraceContext.currentTraceId()).isEqualTo("local-test");

        assertThat(created.id()).isNotNull();
        assertThat(created.approved()).isFalse();
        assertThat(created.messageType()).isEqualTo("INTERVIEW_INVITE");

        // 验证 `@ToString(exclude = "contact")` 生效：实体字符串输出绝不含访客隐私邮箱
        VisitorMessageEntity persisted = visitorMessageRepository.findById(created.id()).orElseThrow();
        assertThat(persisted.toString()).doesNotContain("secret-kenji@kumo.jp");

        // 验证独立审计表已记录相同 traceId 的 ACCEPTED 流水
        List<VisitorAuditLogEntity> audits = visitorAuditManager.findByTraceId(traceId);
        assertThat(audits)
                .anySatisfy(audit -> {
                    assertThat(audit.getAction()).isEqualTo("SUBMIT_MESSAGE");
                    assertThat(audit.getOutcome()).isEqualTo("ACCEPTED");
                    assertThat(audit.getClientKey()).isEqualTo("client-jpa-lifecycle");
                });

        // 审核通过后公开列表包含该留言
        VisitorMessageDto approved = visitorService.approveMessage(created.id());
        assertThat(approved.approved()).isTrue();
        assertThat(visitorService.listApprovedMessages())
                .extracting(VisitorMessageDto::id)
                .contains(created.id());

        // 删除后全量列表不再包含该留言
        visitorService.deleteMessage(created.id());
        assertThat(visitorService.listAllMessages())
                .extracting(VisitorMessageDto::id)
                .doesNotContain(created.id());
    }

    // =========================================================================
    // 【分区】二、数据库原子点赞与浏览递增验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证已有种子作品（含大小写归一化）与新作品首次建行的原子递增。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例覆盖已有作品与新作品两条原子递增路径。
    @DisplayName("应支持已有项目与全新项目的原子点赞与浏览递增")
    void shouldIncrementProjectLikesAndViewsAtomically() {
        long beforeLike = visitorService.listProjectStats().stream()
                .filter(item -> "jaxp-monorepo".equals(item.projectSlug()))
                .findFirst()
                .orElseThrow()
                .likeCount();

        // 验证小写与大写 slug 归一化命中同一行并连续加 1（同时验证 `clearAutomatically = true` 不读旧一级缓存）
        ProjectLikeStatsDto likedExisting1 = visitorService.incrementLike("jaxp-monorepo");
        ProjectLikeStatsDto likedExisting2 = visitorService.incrementLike("JAXP-MONOREPO");
        assertThat(likedExisting1.likeCount()).isEqualTo(beforeLike + 1);
        assertThat(likedExisting2.likeCount()).isEqualTo(beforeLike + 2);

        // 对全新作品首次点赞建行并再增浏览量
        ProjectLikeStatsDto likedNew = visitorService.incrementLike("jpa-new-showcase");
        assertThat(likedNew.projectSlug()).isEqualTo("jpa-new-showcase");
        assertThat(likedNew.likeCount()).isEqualTo(1L);
        assertThat(likedNew.viewCount()).isEqualTo(0L);

        ProjectLikeStatsDto viewedNew = visitorService.incrementView("jpa-new-showcase");
        assertThat(viewedNew.likeCount()).isEqualTo(1L);
        assertThat(viewedNew.viewCount()).isEqualTo(1L);
    }

    // =========================================================================
    // 【分区】三、滑动窗口 429 限流与 Propagation.REQUIRES_NEW 独立子事务隔离验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 1 分钟超过 3 次提交抛 429 回滚外层主事务，而 `REQUIRES_NEW` 审计记录独立提交留存。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 429 限流拦截与独立审计留痕。
    @DisplayName("同一客户端 1 分钟超限提交（>3 次）应抛 429 回滚外层事务，但 REQUIRES_NEW 审计日志必须成功保存")
    void shouldEnforceRateLimitAndCommitRequiresNewAuditLogOnRollback() {
        CreateVisitorMessageRequest request = new CreateVisitorMessageRequest(
                "Rate Tester",
                "Test Co",
                "QA",
                "qa@test.dev",
                "GUESTBOOK",
                "JPA 限流与独立子事务测试留言"
        );

        String clientKey = "client-jpa-ratelimit";
        VisitorMessageDto m1 = visitorService.submitMessage(request, clientKey);
        VisitorMessageDto m2 = visitorService.submitMessage(request, clientKey);
        VisitorMessageDto m3 = visitorService.submitMessage(request, clientKey);

        long messageCountBeforeReject = visitorMessageRepository.count();
        String rejectedTraceId = "trace-jpa-rejected-429";

        // 第 4 次提交触发 429 业务异常回滚外层主事务
        assertThatThrownBy(() -> ScopedValue.where(VisitorTraceContext.TRACE_ID, rejectedTraceId)
                .call(() -> visitorService.submitMessage(request, clientKey)))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(429);

        // 断言外层主事务回滚，留言总行数不变
        assertThat(visitorMessageRepository.count()).isEqualTo(messageCountBeforeReject);

        // 断言 REQUIRES_NEW 独立子事务提交的 REJECTED_RATE_LIMIT 审计记录已真实落库
        List<VisitorAuditLogEntity> rejectedAudits = visitorAuditManager.findByTraceId(rejectedTraceId);
        assertThat(rejectedAudits)
                .hasSize(1)
                .first()
                .satisfies(audit -> {
                    assertThat(audit.getId()).isNotNull();
                    assertThat(audit.getAction()).isEqualTo("SUBMIT_MESSAGE");
                    assertThat(audit.getOutcome()).isEqualTo("REJECTED_RATE_LIMIT");
                    assertThat(audit.getClientKey()).isEqualTo(clientKey);
                });

        // 清理前 3 条临时测试留言
        visitorService.deleteMessage(m1.id());
        visitorService.deleteMessage(m2.id());
        visitorService.deleteMessage(m3.id());
    }

    // 【注解】@Test（来自 JUnit 5）：构造最直接的回滚对照实验——外层 `saveAndFlush` 后抛异常回滚，内层 `REQUIRES_NEW` 审计必须幸存。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例在真实数据库事务中直接对比主表回滚与独立子事务提交的隔离效果。
    @DisplayName("外层事务已插入留言但随后抛异常回滚时，内层 REQUIRES_NEW 审计日志仍应独立提交保存")
    void shouldKeepRequiresNewAuditLogWhenOuterDatabaseWriteRollsBack() {
        long countBefore = visitorMessageRepository.count();
        String survivalTraceId = "trace-jpa-rollback-survival";

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            // 1. 在外层事务中真实向 `visitor.t_visitor_message` 刷盘插入一条留言
            VisitorMessageEntity doomed = new VisitorMessageEntity();
            doomed.setVisitorName("Rollback Victim");
            doomed.setMessageType("GUESTBOOK");
            doomed.setContent("这条留言会随外层事务一起回滚消失");
            doomed.setApproved(false);
            doomed.setCreatedAt(Instant.now());
            visitorMessageRepository.saveAndFlush(doomed);

            // 2. 跨 Bean 调用独立审计管理器，在挂起外层后另开 REQUIRES_NEW 子事务提交审计记录
            visitorAuditManager.recordAudit(
                    "SUBMIT_MESSAGE",
                    "ROLLBACK_SURVIVAL_CHECK",
                    "client-jpa-rollback",
                    survivalTraceId,
                    "外层写库即将回滚，验证内层独立事务审计记录安然无恙"
            );

            // 3. 故意抛出运行时异常迫使 JpaTransactionManager 回滚外层主事务
            throw new IllegalStateException("模拟外层主事务中途失败触发回滚");
        })).isInstanceOf(IllegalStateException.class);

        // 断言 1：外层主事务已回滚，留言总行数没有增加
        assertThat(visitorMessageRepository.count()).isEqualTo(countBefore);

        // 断言 2：内层 REQUIRES_NEW 独立子事务已提前提交，审计表完整保留该记录
        List<VisitorAuditLogEntity> survived = visitorAuditManager.findByTraceId(survivalTraceId);
        assertThat(survived)
                .hasSize(1)
                .first()
                .satisfies(audit -> {
                    assertThat(audit.getOutcome()).isEqualTo("ROLLBACK_SURVIVAL_CHECK");
                    assertThat(audit.getClientKey()).isEqualTo("client-jpa-rollback");
                });
    }
}
