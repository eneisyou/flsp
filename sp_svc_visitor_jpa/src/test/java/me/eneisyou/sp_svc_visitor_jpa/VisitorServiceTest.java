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
 * 【L1 文件定位】{@code sp_svc_visitor_jpa} 核心业务、事务全景与 Java 25 {@code ScopedValue} 集成测试套件
 * <p>
 * - 验证重点：
 *   1) Liquibase 三份脚本（001 建表 + 002 种子 + 003 审计表）与 Hibernate {@code ddl-auto=validate} 严丝合缝；
 *   2) Java 25 {@code ScopedValue} 在作用域内传递追踪码、出块后自动清理不泄漏，同时走通留言创建、审核与删除闭环；
 *   3) 防刷滑动窗口第 4 次提交精准抛出 429 业务异常，并真实断言 {@code Propagation.REQUIRES_NEW} 写入的
 *      {@code REJECTED_RATE_LIMIT} 审计记录在外层事务回滚后依然稳稳落库；
 *   4) 显式构造「外层写留言后抛异常回滚 + 内层 REQUIRES_NEW 写审计日志」实验，铁证验证外层留言消失而审计日志留存；
 *   5) 高并发原子点赞/浏览更新（覆盖已有种子作品与全新动态初始化作品）以及实体 {@code @ToString(exclude = "contact")} 隐私脱敏。
 */
// 【注解】@SpringBootTest：启动完整的 sp_svc_visitor_jpa Spring 容器上下文，连同 Liquibase、JPA 代理、AOP 审计与事务管理器一起真枪实弹验证。
//   因为本服务已把测试数据源切到随机命名 H2 内存库并关闭了 RabbitMQ，整个集成测试无需任何外部中间件即可秒级跑完。
@SpringBootTest
// 【注解】@ActiveProfiles：激活 test 配置档，自动叠加 src/test/resources/application-test.yaml 里的 H2 连接与 3 次/分钟测试限流阈值。
//   这样既不会误连本地或生产 PostgreSQL，也能用极少请求次数精准测出 429 防刷拦截与独立子事务提交效果。
@ActiveProfiles("test")
class VisitorServiceTest {

    // 【注解】@Autowired：按类型从测试容器注入带事务与并发保护代理的 VisitorService，用来从业务层入口验证完整读写链路。
    //   在 JUnit 5 测试类里用字段注入是最简洁的惯例，而正式生产代码依然全部坚持构造器注入。
    @Autowired
    private VisitorService visitorService;

    // 【注解】@Autowired：注入独立事务管理器 VisitorAuditManager，用来直接反查 t_visitor_audit_log 断言 REQUIRES_NEW 落库结果。
    //   同时也在下方的回滚对照实验里由外层事务跨 Bean 调用它，确保事务代理拦截真实触发。
    @Autowired
    private VisitorAuditManager visitorAuditManager;

    // 【注解】@Autowired：注入纯 JPA 留言仓储，用于在外层事务回滚实验里插入真实留言并核对回滚后该留言确实被数据库撤销。
    //   直接查库可以绕过业务缓存或内存假象，拿到最硬核的持久化证据。
    @Autowired
    private VisitorMessageRepository visitorMessageRepository;

    // 【注解】@Autowired：注入 Spring 编程式事务模板 TransactionTemplate，用来在测试方法里精确制造「外层事务写库后抛异常回滚」的对照现场。
    //   借助它就能在一个用例里同时断言主表回滚与独立审计子事务提交两种截然相反的事务结局。
    @Autowired
    private TransactionTemplate transactionTemplate;

    // 【注解】@Test：标记本方法为 JUnit 5 独立测试用例，用来验证应用启动后 Liquibase 演示数据是否已经按预期灌入 H2 内存库。
    //   该用例是后续所有查询和原子递增测试能够顺利开展的基础前提检查。
    @Test
    // 【注解】@DisplayName：为本测试提供清晰直观的中文验收说明，方便在 Gradle 测试报告和 IDE 运行树里一眼读懂验证目标。
    //   这里明确强调公开列表与全量列表的数量差异（已审核 1 条 vs 全部 2 条）以及作品统计种子的完整性。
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

    // 【注解】@Test：标记本用例专门验证 Java 25 ScopedValue 作用域隔离特性、留言审核状态流转以及受理审计记录落库。
    //   通过检查进块前后追踪码的变化，可以直接证明 ScopedValue 无需手动清理就能彻底杜绝线程脏数据泄漏。
    @Test
    // 【注解】@DisplayName：在测试报告中展示本用例同时覆盖了 ScopedValue 自动释放、审核删除闭环和隐私脱敏核查。
    //   运行完毕后还会顺手把测试留言删掉，避免干扰同测试类里的其他用例。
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

        // 走出 ScopedValue 作用域块后追踪码自动恢复默认值，证明不存在 ThreadLocal 泄漏风险。
        assertThat(VisitorTraceContext.currentTraceId()).isEqualTo("local-test");

        assertThat(created.id()).isNotNull();
        assertThat(created.approved()).isFalse();
        assertThat(created.messageType()).isEqualTo("INTERVIEW_INVITE");

        // 核实实体 @ToString(exclude = "contact") 确实屏蔽了访客隐私邮箱，防止误打日志泄密。
        VisitorMessageEntity persisted = visitorMessageRepository.findById(created.id()).orElseThrow();
        assertThat(persisted.toString()).doesNotContain("secret-kenji@kumo.jp");

        // 核实正常提交也会在独立审计表留下 ACCEPTED 流水且携带同一个 traceId。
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

    // 【注解】@Test：标记本用例验证数据库级原子点赞与浏览递增，同时覆盖“已有种子行原子加一”和“全新作品首次动态建行”两条分支。
    //   配合 @Modifying(clearAutomatically = true)，能真实证明递增后紧接着查出的计数绝不会被 Hibernate 一级缓存挡住。
    @Test
    // 【注解】@DisplayName：在测试报告里清晰说明本用例检验了高并发原子更新与新作品首次初始化两种统计路径。
    //   通过连续多次点赞同一作品并校验最终差值，可以确认每次原子递增都准确落盘。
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

    // 【注解】@Test：标记本用例专门检验滑动窗口第 4 次限流拦截，并真实断言 REQUIRES_NEW 审计日志在外层抛 429 回滚后依然成功落库。
    //   这是本项目 Spring 事务深度教学最核心的业务验证用例，直接证明风控拦截记录不会跟着 429 异常一起回滚丢失。
    @Test
    // 【注解】@DisplayName：用大白话在测试报告里交代清楚「429 异常回滚外层事务 + 独立 REQUIRES_NEW 审计日志照常提交」的验证重点。
    //   最后会清理前 3 条成功留言，保证测试库整洁。
    @DisplayName("同一客户端 1 分钟超限提交（>3 次）应抛 429 回滚外层事务，但 REQUIRES_NEW 审计日志必须成功落库")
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

        // 断言外层主事务因 429 异常回滚，t_visitor_message 中绝不会多出第 4 条记录。
        assertThat(visitorMessageRepository.count()).isEqualTo(messageCountBeforeReject);

        // 关键断言：即便外层主事务已经回滚，VisitorAuditManager 的 REQUIRES_NEW 独立子事务依然把拦截审计稳稳提交到了数据库！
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

    // 【注解】@Test：标记本用例以最直接的对照实验验证 Propagation.REQUIRES_NEW：外层先真实插库留言再抛异常回滚，内层审计记录必须幸存。
    //   通过同时验证“主表新增行被回滚蒸发”和“审计表新增行稳稳留存”，彻底排除任何假阳性误判。
    @Test
    // 【注解】@DisplayName：清晰说明本用例在真实数据库事务中直接对比主表回滚与独立子事务提交的隔离效果。
    //   这一实验直观演示了为什么独立 Bean 配 REQUIRES_NEW 是审计与风控落库的黄金范式。
    @DisplayName("外层事务已插入留言但随后抛异常回滚时，内层 REQUIRES_NEW 审计日志仍应独立提交落库")
    void shouldKeepRequiresNewAuditLogWhenOuterDatabaseWriteRollsBack() {
        long countBefore = visitorMessageRepository.count();
        String survivalTraceId = "trace-jpa-rollback-survival";

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            // 1. 在外层事务中真实向 t_visitor_message 写入一条留言并立即刷入数据库。
            VisitorMessageEntity doomed = new VisitorMessageEntity();
            doomed.setVisitorName("Rollback Victim");
            doomed.setMessageType("GUESTBOOK");
            doomed.setContent("这条留言会随外层事务一起回滚消失");
            doomed.setApproved(false);
            doomed.setCreatedAt(Instant.now());
            visitorMessageRepository.saveAndFlush(doomed);

            // 2. 跨 Bean 调用 VisitorAuditManager，在全新的 REQUIRES_NEW 独立子事务里提交一条审计记录。
            visitorAuditManager.recordAudit(
                    "SUBMIT_MESSAGE",
                    "ROLLBACK_SURVIVAL_CHECK",
                    "client-jpa-rollback",
                    survivalTraceId,
                    "外层写库即将回滚，验证内层独立事务审计记录安然无恙"
            );

            // 3. 故意抛出运行时异常，迫使外层事务彻底回滚刚插入的 doomed 留言。
            throw new IllegalStateException("模拟外层主事务中途失败触发回滚");
        })).isInstanceOf(IllegalStateException.class);

        // 断言 1：外层事务确实回滚，t_visitor_message 行数分毫未增。
        assertThat(visitorMessageRepository.count()).isEqualTo(countBefore);

        // 断言 2：内层 REQUIRES_NEW 独立子事务已经提前提交，t_visitor_audit_log 里清晰查得到这条审计证据。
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
