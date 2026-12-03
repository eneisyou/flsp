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
 * 【L1 文件定位】{@code sp_svc_visitor_mybatis} 核心业务、纯 JDBC 事务全景与 Java 25 {@code ScopedValue} 集成测试套件
 * <p>
 * - 验证重点：
 *   1) 在 100% 无 JPA/Hibernate 依赖的前提下，Liquibase 三份脚本与 MyBatis 4.0.1 注解映射全线跑通；
 *   2) Java 25 {@code ScopedValue} 作用域内传递追踪码、出块后自动回收不泄漏，完整覆盖留言提交、审核、删除与隐私脱敏；
 *   3) 滑动窗口第 4 次提交精准抛 429 业务异常回滚外层事务，同时真实断言 {@code VisitorAuditManager} 通过
 *      {@code Propagation.REQUIRES_NEW} 在纯 JDBC 事务下写入的 {@code REJECTED_RATE_LIMIT} 审计流水依然稳稳落库；
 *   4) 显式构造「外层 JDBC 事务插库留言后抛异常回滚 + 内层 REQUIRES_NEW 写审计日志」对照实验，铁证验证事务隔离；
 *   5) MyBatis 原子 {@code @Update} 点赞与浏览递增（同时验证已有种子作品与全新动态初始化作品）。
 */
// 【注解】@SpringBootTest：启动完整的 sp_svc_visitor_mybatis 应用上下文，验证 MyBatis 映射器、Spring JDBC 事务管理器、Liquibase 与 AOP 切面协同工作。
//   由于测试环境使用随机 UUID 命名的 H2 内存库并关闭了外部 RabbitMQ，整个测试套件不依赖 Docker 即可毫秒级执行。
@SpringBootTest
// 【注解】@ActiveProfiles：激活 test 配置档，自动加载 src/test/resources/application-test.yaml 里的 H2 数据源和 3 次/分钟限流阈值。
//   确保测试数据与本地 PostgreSQL 彻底隔离，并能用 4 次提交精准测出 429 防刷拦截与独立子事务留存。
@ActiveProfiles("test")
class VisitorServiceTest {

    // 【注解】@Autowired：注入受 Spring 事务与并发保护代理包装的 VisitorService，端到端验证纯 MyBatis 业务层全部能力。
    //   测试类字段注入简洁明了，与生产代码坚持构造器注入的规范互不冲突。
    @Autowired
    private VisitorService visitorService;

    // 【注解】@Autowired：注入独立子事务审计管理器 VisitorAuditManager，用于在断言阶段反查 t_visitor_audit_log 核验 REQUIRES_NEW 落库结果。
    //   同时也在下方的回滚对照实验中由外层事务跨 Bean 调用它，确保代理拦截链真实走通。
    @Autowired
    private VisitorAuditManager visitorAuditManager;

    // 【注解】@Autowired：注入纯 MyBatis 留言映射器，用来在回滚实验里执行真实 INSERT 与 COUNT(*) 查库，拿到最直接的持久化证据。
    //   直接查库能彻底验证外层 JDBC 事务回滚确实撤销了主表写入。
    @Autowired
    private VisitorMessageMapper visitorMessageMapper;

    // 【注解】@Autowired：注入基于 DataSourceTransactionManager 的 Spring 编程式事务模板，用来制造「外层插库后抛异常回滚」的精确对照实验。
    //   借助它可以在同一个测试方法里把外层回滚与内层 REQUIRES_NEW 独立提交的对比效果展现得清清楚楚。
    @Autowired
    private TransactionTemplate transactionTemplate;

    // 【注解】@Test：标记本用例检验 Liquibase 001/002/003 脚本是否成功建表并灌入演示数据，以及 MyBatis 蛇形转驼峰映射是否准确。
    //   验证已审核留言列表与全量留言列表的数量关系，并核对作品统计种子记录已就位。
    @Test
    // 【注解】@DisplayName：在测试报告中直观展示本用例验证 Liquibase 演示种子与 MyBatis 基础查询能力。
    //   这同时也是验证纯 MyBatis 启动与数据库迁移零冲突的第一道关口。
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

    // 【注解】@Test：标记本用例覆盖 Java 25 ScopedValue 作用域隔离、MyBatis 主键自动回填、实体隐私脱敏、受理审计记录以及审核删除闭环。
    //   退出作用域块后立即检查追踪码是否恢复默认，证明不存在老式 ThreadLocal 遗忘清理的泄漏隐患。
    @Test
    // 【注解】@DisplayName：说明本用例端到端验证 ScopedValue 自动释放、主键回填、隐私脱敏与留言审核删除全流程。
    //   测试结尾顺手清理新建留言，保持内存库状态整洁。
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

        // 退出 ScopedValue 代码块后自动恢复默认追踪码，零泄漏风险。
        assertThat(VisitorTraceContext.currentTraceId()).isEqualTo("local-test");

        assertThat(created.id()).isNotNull();
        assertThat(created.approved()).isFalse();
        assertThat(created.messageType()).isEqualTo("INTERVIEW_INVITE");

        // 验证纯 MyBatis POJO 上叠加的 @ToString(exclude = "contact") 生效，隐私邮箱不会被拼进日志字符串。
        VisitorMessageEntity persisted = visitorMessageMapper.findById(created.id()).orElseThrow();
        assertThat(persisted.toString()).doesNotContain("secret-kenji@kumo.jp");

        // 验证正常提交同步写入了带相同 traceId 的 ACCEPTED 审计流水。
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

    // 【注解】@Test：标记本用例检验 MyBatis 原子 @Update 点赞与浏览递增，分别覆盖已有种子作品与全新作品首次建行两种分支。
    //   同时传入大小写不同的同一 slug，确认业务层规范化后命中同一行并连续原子加一。
    @Test
    // 【注解】@DisplayName：在测试报告中说明本用例验证已有项目与全新项目的 MyBatis 原子点赞和浏览递增。
    //   确保每一次原子更新都能立刻被后续查询读到最新结果。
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

    // 【注解】@Test：标记本用例验证第 4 次超限提交精准抛出 429 业务异常回滚外层事务，同时真实断言 REQUIRES_NEW 审计流水照常落库。
    //   这证明即便完全脱离 JPA/Hibernate，仅靠纯 MyBatis 与 Spring JDBC 事务管理器同样能完美运行独立子事务隔离。
    @Test
    // 【注解】@DisplayName：用大白话清楚展示本用例验证「429 限流导致外层事务回滚 + REQUIRES_NEW 审计记录依然提交落库」。
    //   用例收尾后会删除前 3 条成功留言，避免影响其他统计断言。
    @DisplayName("同一客户端 1 分钟超限提交（>3 次）应抛 429 回滚外层事务，但 REQUIRES_NEW 审计日志必须成功落库")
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

        // 断言外层主事务因 429 异常回滚，留言表总数维持不变。
        assertThat(visitorMessageMapper.countAll()).isEqualTo(messageCountBeforeReject);

        // 核心断言：VisitorAuditManager 通过 REQUIRES_NEW 独立子事务提交的拦截审计记录必须稳稳留在 t_visitor_audit_log 中！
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

    // 【注解】@Test：标记本用例以最直观的数据库写入对照实验验证纯 MyBatis 下的 REQUIRES_NEW：外层真插一条留言再抛异常回滚，审计日志依然留存。
    //   两条断言分别核对主表回滚撤销与审计表提交留存，零水分证实独立子事务行为。
    @Test
    // 【注解】@DisplayName：在测试报告中明确标注本用例验证纯 JDBC 外层写库回滚时，内层 REQUIRES_NEW 审计日志仍独立提交。
    //   与 JPA 版同名用例完全对称，方便直接对照两套持久层的事务一致性。
    @DisplayName("外层事务已插入留言但随后抛异常回滚时，内层 REQUIRES_NEW 审计日志仍应独立提交落库")
    void shouldKeepRequiresNewAuditLogWhenOuterDatabaseWriteRollsBack() {
        long countBefore = visitorMessageMapper.countAll();
        String survivalTraceId = "trace-mybatis-rollback-survival";

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            // 1. 在外层 JDBC 事务中用 MyBatis 真实插入一条留言记录。
            VisitorMessageEntity doomed = VisitorMessageEntity.builder()
                    .visitorName("Rollback Victim")
                    .messageType("GUESTBOOK")
                    .content("这条留言会随外层 MyBatis 事务一起回滚消失")
                    .approved(false)
                    .createdAt(Instant.now())
                    .build();
            visitorMessageMapper.insert(doomed);

            // 2. 跨 Bean 调用 VisitorAuditManager，在独立 REQUIRES_NEW 子事务里把审计记录写死落盘。
            visitorAuditManager.recordAudit(
                    "SUBMIT_MESSAGE",
                    "ROLLBACK_SURVIVAL_CHECK",
                    "client-mybatis-rollback",
                    survivalTraceId,
                    "外层 MyBatis 写库即将回滚，验证内层独立事务审计记录依然留存"
            );

            // 3. 故意抛出运行时异常，让 Spring JDBC 事务管理器把外层刚插入的 doomed 留言彻底回滚掉。
            throw new IllegalStateException("模拟外层主事务中途失败触发回滚");
        })).isInstanceOf(IllegalStateException.class);

        // 断言 1：外层留言插入已随回滚撤销，t_visitor_message 行数没有增加。
        assertThat(visitorMessageMapper.countAll()).isEqualTo(countBefore);

        // 断言 2：内层 REQUIRES_NEW 独立子事务已经提前提交，t_visitor_audit_log 中能够稳稳查回该审计记录。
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
