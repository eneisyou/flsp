package me.eneisyou.sp_svc_visitor_mybatis;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.sp_svc_visitor_mybatis.context.VisitorTraceContext;
import me.eneisyou.sp_svc_visitor_mybatis.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor_mybatis.entity.VisitorAuditLogEntity;
import me.eneisyou.sp_svc_visitor_mybatis.entity.VisitorMessageEntity;
import me.eneisyou.sp_svc_visitor_mybatis.manager.VisitorAuditManager;
import me.eneisyou.sp_svc_visitor_mybatis.mapper.VisitorMessageMapper;
import me.eneisyou.sp_svc_visitor_mybatis.service.VisitorService;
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
 * 【文件定位】访客互动微服务核心业务、纯 JDBC 事务与 {@code ScopedValue} 集成测试（sp_svc_visitor_mybatis/.../VisitorServiceTest.java）
 * <p>
 * - 所属层级：访客互动微服务（纯 MyBatis 版）-> 业务与事务集成测试层。
 * - 【作用与原理】
 *   在完全不含 JPA/Hibernate 的测试容器中，逐项验证以下 5 大核心能力：
 *   <ol>
 *     <li>Liquibase 001/002/003 迁移脚本建表、演示数据写入及 MyBatis 蛇形转驼峰基础查询；</li>
 *     <li>Java 25 {@code ScopedValue} 作用域内传递追踪编号、退出作用域自动释放不泄漏，以及隐私字段脱敏、留言审核与删除流程；</li>
 *     <li>MyBatis 数据库原子 {@code @Update} 点赞与浏览递增（同时覆盖已有演示作品与首次建行的新作品）；</li>
 *     <li>滑动窗口第 4 次提交精准抛出 429 业务异常回滚外层事务，同时证实 {@code VisitorAuditManager} 通过 {@code REQUIRES_NEW}
 *         独立子事务写入的 {@code REJECTED_RATE_LIMIT} 审计记录依然完好保存在数据库中；</li>
 *     <li>通过 {@link TransactionTemplate} 显式构造“外层 JDBC 事务插库后抛异常回滚 + 内层 {@code REQUIRES_NEW} 写审计”对照实验，
 *         验证纯 MyBatis 下的独立子事务隔离效果。</li>
 *   </ol>
 * - 【依赖来源】
 *   测试类通过 {@code @SpringBootTest} 与 {@code @ActiveProfiles("test")} 启动完整 Spring 容器，直接注入经代理增强的
 *   {@link VisitorService}、{@link VisitorAuditManager}、MyBatis 代理 {@link VisitorMessageMapper}
 *   以及 Spring Boot 自动基于 {@code DataSourceTransactionManager} 注册的 {@link TransactionTemplate}。
 * - 【对比学习】
 *   与 {@code sp_svc_visitor_jpa} 中的同名测试套件测试用例一一对称，用来证实纯 MyBatis + Spring JDBC 事务管理器
 *   能够提供与 JPA 版本完全等价的业务行为与事务传播保证。
 */
// 【注解】@SpringBootTest（Spring Boot Test）：启动完整的纯 MyBatis 应用上下文，验证映射器、JDBC 事务管理器、Liquibase 与切面协同工作。
@SpringBootTest
// 【注解】@ActiveProfiles("test")（Spring Test）：加载 src/test/resources/application-test.yaml，切换至随机 H2 内存库并将限流上限设为 3 次/分钟。
@ActiveProfiles("test")
class VisitorServiceTest {

    // 【注解】@Autowired（Spring Framework）：注入受事务、并发限制与审计切面代理包装的 VisitorService Bean。
    // 【依赖来源】定义在 service/VisitorService.java（@Service）。
    @Autowired
    private VisitorService visitorService;

    // 【注解】@Autowired（Spring Framework）：注入独立子事务审计管理器，用于核验 REQUIRES_NEW 独立提交结果及开展回滚对照实验。
    // 【依赖来源】定义在 manager/VisitorAuditManager.java（@Component）。
    @Autowired
    private VisitorAuditManager visitorAuditManager;

    // 【注解】@Autowired（Spring Framework）：注入纯 MyBatis 留言映射器，用于在回滚对照实验里直接插库与统计表行数。
    // 【依赖来源】定义在 mapper/VisitorMessageMapper.java，由 MyBatis 自动生成动态代理 Bean 注册。
    @Autowired
    private VisitorMessageMapper visitorMessageMapper;

    // 【注解】@Autowired（Spring Framework）：注入编程式事务模板，用来在测试里构造“外层先插库、再抛异常回滚”的精准场景。
    // 【依赖来源】由 Spring Boot 的 TransactionAutoConfiguration 基于 DataSourceTransactionManager 自动注册。
    @Autowired
    private TransactionTemplate transactionTemplate;

    // =========================================================================
    // 【分区】一、Liquibase 演示数据加载与基础查询测试
    // =========================================================================

    // 【注解】@Test（JUnit 5）：检验 Liquibase 001/002/003 脚本建表与写入开发演示数据，以及 MyBatis 蛇形转驼峰映射。
    @Test
    // 【注解】@DisplayName（JUnit 5）：在测试报告中说明本用例验证演示留言与作品统计加载。
    @DisplayName("应加载 Liquibase dev 种子留言（含已审核与待审核）及项目统计")
    void shouldLoadSeededData() {
        List<VisitorMessageDto> approved = visitorService.listApprovedMessages();
        List<VisitorMessageDto> all = visitorService.listAllMessages();

        assertThat(approved).isNotEmpty();
        assertThat(all.size()).isGreaterThan(approved.size());
        assertThat(visitorService.listProjectStats())
                .extracting(ProjectLikeStatsDto::projectSlug)
                .contains("flsp-monorepo", "digital-twin-engine");
    }

    // =========================================================================
    // 【分区】二、Java 25 ScopedValue、主键回填、隐私脱敏与留言全流程测试
    // =========================================================================

    // 【注解】@Test（JUnit 5）：验证 ScopedValue 作用域隔离与自动释放、主键自动回填、@ToString 脱敏、受理审计记录及审核删除流程。
    @Test
    // 【注解】@DisplayName（JUnit 5）：说明本用例端到端验证 ScopedValue 与留言生命周期全流程。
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

        String traceId = "trace-mybatis-vt-001";
        VisitorMessageDto created = ScopedValue.where(VisitorTraceContext.TRACE_ID, traceId)
                .call(() -> {
                    assertThat(VisitorTraceContext.currentTraceId()).isEqualTo(traceId);
                    return visitorService.submitMessage(request, "client-mybatis-lifecycle");
                });

        // 退出 ScopedValue 代码块后自动恢复默认占位值，不存在 ThreadLocal 忘记清理引起的线程串号问题。
        assertThat(VisitorTraceContext.currentTraceId()).isEqualTo("local-test");

        assertThat(created.id()).isNotNull();
        assertThat(created.approved()).isFalse();
        assertThat(created.messageType()).isEqualTo("INTERVIEW_INVITE");

        // 验证纯 MyBatis 实体上的 @ToString(exclude = "contact") 生效，访客隐私邮箱不会出现在字符串输出中。
        VisitorMessageEntity persisted = visitorMessageMapper.findById(created.id()).orElseThrow();
        assertThat(persisted.toString()).doesNotContain("secret-kenji@kumo.jp");

        // 验证正常提交已同步写入携带相同 traceId 的 ACCEPTED 审计记录。
        List<VisitorAuditLogEntity> audits = visitorAuditManager.findByTraceId(traceId);
        assertThat(audits)
                .anySatisfy(audit -> {
                    assertThat(audit.getAction()).isEqualTo("SUBMIT_MESSAGE");
                    assertThat(audit.getOutcome()).isEqualTo("ACCEPTED");
                    assertThat(audit.getClientKey()).isEqualTo("client-mybatis-lifecycle");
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
    // 【分区】三、MyBatis 数据库原子 SQL 点赞与浏览递增测试
    // =========================================================================

    // 【注解】@Test（JUnit 5）：检验已有演示作品（含大小写归一化）与全新首次建行作品的原子点赞与浏览递增。
    @Test
    // 【注解】@DisplayName（JUnit 5）：说明本用例验证已有项目与新项目的原子点赞与浏览递增。
    @DisplayName("应支持已有项目与全新项目的 MyBatis 原子点赞与浏览递增")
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

        ProjectLikeStatsDto likedNew = visitorService.incrementLike("mybatis-new-showcase");
        assertThat(likedNew.projectSlug()).isEqualTo("mybatis-new-showcase");
        assertThat(likedNew.likeCount()).isEqualTo(1L);
        assertThat(likedNew.viewCount()).isEqualTo(0L);

        ProjectLikeStatsDto viewedNew = visitorService.incrementView("mybatis-new-showcase");
        assertThat(viewedNew.likeCount()).isEqualTo(1L);
        assertThat(viewedNew.viewCount()).isEqualTo(1L);
    }

    // =========================================================================
    // 【分区】四、防刷限流 429 与 REQUIRES_NEW 独立子事务隔离验证测试
    // =========================================================================

    // 【注解】@Test（JUnit 5）：检验第 4 次超限提交抛 429 回滚外层事务的同时，REQUIRES_NEW 审计记录依然成功提交保存。
    @Test
    // 【注解】@DisplayName（JUnit 5）：说明本用例验证超限 429 外层回滚与 REQUIRES_NEW 独立审计留存。
    @DisplayName("同一客户端 1 分钟超限提交（>3 次）应抛 429 回滚外层事务，但 REQUIRES_NEW 审计日志必须成功写入数据库")
    void shouldEnforceRateLimitAndCommitRequiresNewAuditLogOnRollback() {
        CreateVisitorMessageRequest request = new CreateVisitorMessageRequest(
                "Rate Tester",
                "Test Co",
                "QA",
                "qa@test.dev",
                "GUESTBOOK",
                "MyBatis 限流与独立子事务测试留言"
        );

        String clientKey = "client-mybatis-ratelimit";
        VisitorMessageDto m1 = visitorService.submitMessage(request, clientKey);
        VisitorMessageDto m2 = visitorService.submitMessage(request, clientKey);
        VisitorMessageDto m3 = visitorService.submitMessage(request, clientKey);

        long messageCountBeforeReject = visitorMessageMapper.countAll();
        String rejectedTraceId = "trace-mybatis-rejected-429";

        assertThatThrownBy(() -> ScopedValue.where(VisitorTraceContext.TRACE_ID, rejectedTraceId)
                .call(() -> visitorService.submitMessage(request, clientKey)))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(429);

        // 断言外层主事务因 429 异常回滚，留言表总数保持不变。
        assertThat(visitorMessageMapper.countAll()).isEqualTo(messageCountBeforeReject);

        // 断言 VisitorAuditManager 通过 REQUIRES_NEW 独立子事务提交的拦截记录稳稳保存在 t_visitor_audit_log 中。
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

    // 【注解】@Test（JUnit 5）：直接构造“外层 JDBC 事务真实插库后抛异常回滚 + 内层 REQUIRES_NEW 写审计”对照实验，验证事务彻底隔离。
    @Test
    // 【注解】@DisplayName（JUnit 5）：说明本用例验证外层插库回滚时，内层 REQUIRES_NEW 审计日志仍独立提交。
    @DisplayName("外层事务已插入留言但随后抛异常回滚时，内层 REQUIRES_NEW 审计日志仍应独立提交写入数据库")
    void shouldKeepRequiresNewAuditLogWhenOuterDatabaseWriteRollsBack() {
        long countBefore = visitorMessageMapper.countAll();
        String survivalTraceId = "trace-mybatis-rollback-survival";

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            // 1. 在外层 JDBC 事务中通过 MyBatis 真实插入一条留言记录。
            VisitorMessageEntity doomed = VisitorMessageEntity.builder()
                    .visitorName("Rollback Victim")
                    .messageType("GUESTBOOK")
                    .content("这条留言会随外层 MyBatis 事务一起回滚消失")
                    .approved(false)
                    .createdAt(Instant.now())
                    .build();
            visitorMessageMapper.insert(doomed);

            // 2. 跨 Bean 调用 VisitorAuditManager，在独立的 REQUIRES_NEW 子事务中写入审计记录并立即提交。
            visitorAuditManager.recordAudit(
                    "SUBMIT_MESSAGE",
                    "ROLLBACK_SURVIVAL_CHECK",
                    "client-mybatis-rollback",
                    survivalTraceId,
                    "外层 MyBatis 写库即将回滚，验证内层独立事务审计记录依然留存"
            );

            // 3. 故意抛出运行时异常，让 Spring JDBC 事务管理器把外层刚插入的留言记录彻底回滚撤销。
            throw new IllegalStateException("模拟外层主事务中途失败触发回滚");
        })).isInstanceOf(IllegalStateException.class);

        // 断言 1：外层留言插入已随回滚撤销，t_visitor_message 总行数没有增加。
        assertThat(visitorMessageMapper.countAll()).isEqualTo(countBefore);

        // 断言 2：内层 REQUIRES_NEW 独立子事务已提前提交，t_visitor_audit_log 中能够准确查回该条审计记录。
        List<VisitorAuditLogEntity> survived = visitorAuditManager.findByTraceId(survivalTraceId);
        assertThat(survived)
                .hasSize(1)
                .first()
                .satisfies(audit -> {
                    assertThat(audit.getOutcome()).isEqualTo("ROLLBACK_SURVIVAL_CHECK");
                    assertThat(audit.getClientKey()).isEqualTo("client-mybatis-rollback");
                });
    }
}
