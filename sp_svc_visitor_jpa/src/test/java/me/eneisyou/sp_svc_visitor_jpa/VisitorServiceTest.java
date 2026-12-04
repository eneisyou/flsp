package me.eneisyou.sp_svc_visitor_jpa;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.sp_svc_visitor_jpa.context.VisitorTraceContext;
import me.eneisyou.sp_svc_visitor_jpa.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor_jpa.entity.VisitorAuditLogEntity;
import me.eneisyou.sp_svc_visitor_jpa.entity.VisitorMessageEntity;
import me.eneisyou.sp_svc_visitor_jpa.manager.VisitorAuditManager;
import me.eneisyou.sp_svc_visitor_jpa.repository.VisitorMessageRepository;
import me.eneisyou.sp_svc_visitor_jpa.service.VisitorService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 【文件定位】{@code sp_svc_visitor_jpa} 核心业务、Spring 事务隔离与 Java 25 {@code ScopedValue} 集成测试（sp_svc_visitor_jpa/.../VisitorServiceTest.java）
 * <p>
 * - 所属层级：微服务业务层与数据持久层集成测试。
 * - 【作用与原理】
 *   在 H2 内存库和完整 Spring 容器环境下，端到端验证本模块最核心的五项业务与事务行为：
 *   1. Liquibase 三份脚本（001 建表 + 002 示例数据 + 003 审计表）正确初始化且实体读写正常；
 *   2. Java 25 {@code ScopedValue} 在作用域内传递追踪编号、退出代码块后自动清理不泄漏，并验证实体 {@code @ToString(exclude = "contact")} 屏蔽隐私联系方式；
 *   3. 数据库原子点赞与浏览递增（同时覆盖已有示例作品与首次动态建行的新作品，并验证 {@code clearAutomatically = true} 不读旧缓存）；
 *   4. 滑动窗口第 4 次提交精准抛出 429 业务异常并回滚外层事务，但 {@code REQUIRES_NEW} 写入的 {@code REJECTED_RATE_LIMIT} 审计流水依然保存到数据库；
 *   5. 显式对照实验：外层事务先真实向留言表插入数据再抛异常回滚，内层跨 Bean 调用的 {@code REQUIRES_NEW} 审计记录依然完整保留。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code visitorService}：同模块 {@code service/VisitorService.java}（含事务、并发与审计代理）；</li>
 *     <li>{@code visitorAuditManager}：同模块 {@code manager/VisitorAuditManager.java}（独立 {@code REQUIRES_NEW} 事务 Bean）；</li>
 *     <li>{@code visitorMessageRepository}：Spring Data JPA 启动时为 {@code repository/VisitorMessageRepository.java} 生成的代理 Bean；</li>
 *     <li>{@code transactionTemplate}：Spring Boot 事务自动配置（{@code TransactionAutoConfiguration}）基于 JPA {@code PlatformTransactionManager} 自动注册的编程式事务模板 Bean。</li>
 *   </ul>
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：启动完整的 Spring 容器上下文，连同 Liquibase、JPA 代理、AOP 审计切面与事务管理器一起真实验证。
@SpringBootTest
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：激活 `application-test.yaml`，使用随机隔离的 H2 内存库并将每分钟限流上限设为 3 次。
@ActiveProfiles("test")
class VisitorServiceTest {

    // 【注解】@Autowired（来自 Spring Framework）：注入带事务与并发代理的 `VisitorService` 业务 Bean。
    @Autowired
    private VisitorService visitorService;

    // 【注解】@Autowired（来自 Spring Framework）：注入独立事务管理器 `VisitorAuditManager`，用于反查审计表及在对照实验里跨 Bean 触发 `REQUIRES_NEW`。
    @Autowired
    private VisitorAuditManager visitorAuditManager;

    // 【注解】@Autowired（来自 Spring Framework）：注入 JPA 留言仓储，直接查库验证回滚后留言行数未增加以及实体 `toString` 脱敏效果。
    @Autowired
    private VisitorMessageRepository visitorMessageRepository;

    // 【注解】@Autowired（来自 Spring Framework）：注入由 Spring Boot 自动配置的 `TransactionTemplate`，用于精确构造外层写库后抛异常回滚的实验场景。
    @Autowired
    private TransactionTemplate transactionTemplate;

    // =========================================================================
    // 【分区】一、Liquibase 示例数据与 ScopedValue 留言全流程测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证应用启动后 Liquibase 002 示例数据是否已正确写入 H2 内存库。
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
                .contains("flsp-monorepo", "digital-twin-engine");
    }

    // 【注解】@Test（来自 JUnit 5）：验证 Java 25 `ScopedValue` 作用域自动释放、实体隐私脱敏、正常审计记录与留言审核删除全流程。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例综合验证 `ScopedValue` 自动清理、审计记录与留言生命周期操作。
    @DisplayName("应支持在 JDK 25 ScopedValue 作用域内提交留言、审核通过、写审计并删除，出块自动清理")
    void shouldSubmitApproveAndDeleteMessageWithScopedValue() {
        CreateVisitorMessageRequest request = new CreateVisitorMessageRequest(
                "Kenji Tanaka",
                "Kumo Tech",
                "Staff Architect",
                "secret-kenji@kumo.jp",
                "INTERVIEW_INVITE",
                "希望沟通后端架构师岗位机会"
        );

        String traceId = "trace-jpa-vt-001";
        VisitorMessageDto created = ScopedValue.where(VisitorTraceContext.TRACE_ID, traceId)
                .call(() -> {
                    assertThat(VisitorTraceContext.currentTraceId()).isEqualTo(traceId);
                    return visitorService.submitMessage(request, "client-jpa-lifecycle");
                });

        // 【作用与原理】退出 `ScopedValue` 代码块后追踪编号自动恢复默认值 `"local-test"`，证明不会像 `ThreadLocal` 那样遗留脏数据。
        assertThat(VisitorTraceContext.currentTraceId()).isEqualTo("local-test");

        assertThat(created.id()).isNotNull();
        assertThat(created.approved()).isFalse();
        assertThat(created.messageType()).isEqualTo("INTERVIEW_INVITE");

        // 【作用与原理】验证实体上的 `@ToString(exclude = "contact")` 确实屏蔽了访客隐私邮箱，防止误打日志泄密。
        VisitorMessageEntity persisted = visitorMessageRepository.findById(created.id()).orElseThrow();
        assertThat(persisted.toString()).doesNotContain("secret-kenji@kumo.jp");

        // 【作用与原理】验证正常提交也在独立审计表留下了 `ACCEPTED` 流水，并且携带了同一个 `traceId`。
        List<VisitorAuditLogEntity> audits = visitorAuditManager.findByTraceId(traceId);
        assertThat(audits)
                .anySatisfy(audit -> {
                    assertThat(audit.getAction()).isEqualTo("SUBMIT_MESSAGE");
                    assertThat(audit.getOutcome()).isEqualTo("ACCEPTED");
                    assertThat(audit.getClientKey()).isEqualTo("client-jpa-lifecycle");
                });

        VisitorMessageDto approved = visitorService.approveMessage(created.id());
        assertThat(approved.approved()).isTrue();
        assertThat(visitorService.listApprovedMessages())
                .extracting(VisitorMessageDto::id)
                .contains(created.id());

        visitorService.deleteMessage(created.id());
        assertThat(visitorService.listAllMessages())
                .extracting(VisitorMessageDto::id)
                .doesNotContain(created.id());
    }

    // =========================================================================
    // 【分区】二、数据库原子点赞与浏览递增测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证已有作品的原子加一（含大小写归一化）以及全新作品首次动态初始化统计行。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例覆盖已有作品与新作品两条原子递增路径。
    @DisplayName("应支持已有项目与全新项目的原子点赞与浏览递增")
    void shouldIncrementProjectLikesAndViewsAtomically() {
        long beforeLike = visitorService.listProjectStats().stream()
                .filter(item -> "flsp-monorepo".equals(item.projectSlug()))
                .findFirst()
                .orElseThrow()
                .likeCount();

        ProjectLikeStatsDto likedExisting1 = visitorService.incrementLike("flsp-monorepo");
        ProjectLikeStatsDto likedExisting2 = visitorService.incrementLike("FLSP-MONOREPO");
        assertThat(likedExisting1.likeCount()).isEqualTo(beforeLike + 1);
        assertThat(likedExisting2.likeCount()).isEqualTo(beforeLike + 2);

        ProjectLikeStatsDto likedNew = visitorService.incrementLike("jpa-new-showcase");
        assertThat(likedNew.projectSlug()).isEqualTo("jpa-new-showcase");
        assertThat(likedNew.likeCount()).isEqualTo(1L);
        assertThat(likedNew.viewCount()).isEqualTo(0L);

        ProjectLikeStatsDto viewedNew = visitorService.incrementView("jpa-new-showcase");
        assertThat(viewedNew.likeCount()).isEqualTo(1L);
        assertThat(viewedNew.viewCount()).isEqualTo(1L);
    }

    // =========================================================================
    // 【分区】三、滑动窗口限流与 Propagation.REQUIRES_NEW 独立子事务留存对照测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 1 分钟超过 3 次提交抛出 429 回滚外层主事务，而独立子事务审计记录依然完整保存。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 429 限流回滚外层事务时，`REQUIRES_NEW` 审计流水必须独立提交保存。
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

        assertThatThrownBy(() -> ScopedValue.where(VisitorTraceContext.TRACE_ID, rejectedTraceId)
                .call(() -> visitorService.submitMessage(request, clientKey)))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(429);

        // 【作用与原理】确认外层主事务因 429 异常回滚，留言表行数保持不变，不会多出第 4 条记录。
        assertThat(visitorMessageRepository.count()).isEqualTo(messageCountBeforeReject);

        // 【作用与原理】确认独立 Bean `VisitorAuditManager` 的 `REQUIRES_NEW` 子事务已经提前提交，拦截审计记录稳稳留在数据库中。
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

        visitorService.deleteMessage(m1.id());
        visitorService.deleteMessage(m2.id());
        visitorService.deleteMessage(m3.id());
    }

    // 【注解】@Test（来自 JUnit 5）：构造最直接的回滚对照实验——外层真实插入留言后抛异常回滚，内层 `REQUIRES_NEW` 审计记录必须幸存。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例在真实数据库事务中直接对比主表回滚与独立子事务提交的隔离效果。
    @DisplayName("外层事务已插入留言但随后抛异常回滚时，内层 REQUIRES_NEW 审计日志仍应独立提交保存")
    void shouldKeepRequiresNewAuditLogWhenOuterDatabaseWriteRollsBack() {
        long countBefore = visitorMessageRepository.count();
        String survivalTraceId = "trace-jpa-rollback-survival";

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            // 1. 在外层事务中真实向 `t_visitor_message` 插入一条留言并立即发出 SQL 刷入数据库。
            VisitorMessageEntity doomed = new VisitorMessageEntity();
            doomed.setVisitorName("Rollback Victim");
            doomed.setMessageType("GUESTBOOK");
            doomed.setContent("这条留言会随外层事务一起回滚消失");
            doomed.setApproved(false);
            doomed.setCreatedAt(Instant.now());
            visitorMessageRepository.saveAndFlush(doomed);

            // 2. 跨 Bean 调用 `VisitorAuditManager`，在全新的 `REQUIRES_NEW` 独立子事务中提交一条审计记录。
            visitorAuditManager.recordAudit(
                    "SUBMIT_MESSAGE",
                    "ROLLBACK_SURVIVAL_CHECK",
                    "client-jpa-rollback",
                    survivalTraceId,
                    "外层写库即将回滚，验证内层独立事务审计记录安然无恙"
            );

            // 3. 故意抛出运行时异常，迫使外层事务彻底回滚刚插入的 `doomed` 留言。
            throw new IllegalStateException("模拟外层主事务中途失败触发回滚");
        })).isInstanceOf(IllegalStateException.class);

        // 【作用与原理】断言 1：外层事务确实回滚，`t_visitor_message` 行数没有增加。
        assertThat(visitorMessageRepository.count()).isEqualTo(countBefore);

        // 【作用与原理】断言 2：内层 `REQUIRES_NEW` 独立子事务已经提前提交，`t_visitor_audit_log` 中完整保留了这条审计记录。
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
