// 声明本测试类所属包，与测试引导类 VisitorMybatisTestApplication 处于同一根包下
package me.eneisyou.jaxp.svc_visitor_mybatis;

// 引入公共不可变作品互动统计 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
// 引入公共不可变访客留言 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 引入公共业务异常类（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java）
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
// 引入 Java 25 ScopedValue 追踪上下文工具类（同模块 context/VisitorTraceContext.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.context.VisitorTraceContext;
// 引入访客提交留言/邀约请求入参 record（同模块 dto/CreateVisitorMessageRequest.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.dto.CreateVisitorMessageRequest;
// 引入独立审计流水实体类（同模块 entity/VisitorAuditLogEntity.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.entity.VisitorAuditLogEntity;
// 引入访客留言实体类（同模块 entity/VisitorMessageEntity.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.entity.VisitorMessageEntity;
// 引入独立子事务审计管理器（同模块 manager/VisitorAuditManager.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.manager.VisitorAuditManager;
// 引入访客留言 MyBatis 映射器（同模块 mapper/VisitorMessageMapper.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.mapper.VisitorMessageMapper;
// 引入待测访客核心业务服务（同模块 service/VisitorService.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.service.VisitorService;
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
 * 【文件定位】纯 MyBatis 访客模块核心业务、纯 JDBC 事务传播与 {@code ScopedValue} 集成测试
 *            （{@code spring/svc_visitor_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_mybatis/VisitorServiceTest.java}）
 *
 * - 所属层级：后端访客互动域模块（MyBatis 线） -&gt; PUT 阶段离线业务与事务集成测试（零 Docker 容器，连接随机 H2 内存库）。
 * - 【作用与原理】
 *   在完全不含 JPA/Hibernate 的测试容器中，逐项验证 5 大核心能力：
 *   1. Liquibase 000/001/002/003 迁移建表、种子数据写入与 MyBatis 蛇形转驼峰基础查询；
 *   2. Java 25 {@code ScopedValue} 作用域内传递 {@code traceId}、退出作用域自动清理不串号、实体 {@code @ToString(exclude = "contact")} 脱敏、受理审计、审核与删除；
 *   3. MyBatis 数据库行锁原子 {@code @Update} 点赞与浏览递增（涵盖已有种子作品大小写归一化与全新作品首次建行）；
 *   4. 滑动窗口第 4 次提交抛出 HTTP 429 回滚外层主事务，同时 {@code VisitorAuditManager} 在 {@code REQUIRES_NEW} 独立子事务提交的 {@code REJECTED_RATE_LIMIT} 审计记录完好留存；
 *   5. 用 {@link TransactionTemplate} 构造“外层 JDBC 事务插库后抛异常回滚 + 内层 {@code REQUIRES_NEW} 写审计”实验，验证纯 {@code DataSourceTransactionManager} 事务隔离。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_jpa/VisitorServiceTest.java} 的 5 个用例完全对称。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：启动完整纯 MyBatis 测试上下文，验证 Mapper、DataSourceTransactionManager、Liquibase 与切面真实联动。
@SpringBootTest
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：启用 `spring/svc_visitor_mybatis/vmodel/d_put/resources/application-test.yml`，
//   切换至独立随机 H2 内存库并将每分钟限流上限设为 3 次。
@ActiveProfiles("test")
class VisitorServiceTest {

    // 【注解】@Autowired（来自 Spring Framework）：注入受 `@Transactional`、`@ConcurrencyLimit(20)` 与 `@AuditLog` 代理增强的 `VisitorService` Bean。
    @Autowired
    private VisitorService visitorService;

    // 【注解】@Autowired（来自 Spring Framework）：注入受 `REQUIRES_NEW` 事务代理包装的独立审计管理器 `VisitorAuditManager`。
    @Autowired
    private VisitorAuditManager visitorAuditManager;

    // 【注解】@Autowired（来自 Spring Framework）：注入纯 MyBatis 留言映射器代理，用于在回滚实验中直接插库和统计总行数。
    @Autowired
    private VisitorMessageMapper visitorMessageMapper;

    // 【注解】@Autowired（来自 Spring Framework）：注入由 Spring Boot 基于 `DataSourceTransactionManager` 自动注册的编程式事务模板。
    @Autowired
    private TransactionTemplate transactionTemplate;

    // =========================================================================
    // 【分区】一、Liquibase 演示数据加载与基础查询验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 002 种子留言（含已审核与待审核）与项目热度榜单正确加载。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证种子数据与基础查询。
    @DisplayName("应加载 Liquibase dev 种子留言（含已审核与待审核）及项目统计")
    void shouldLoadSeededData() {
        // 读取公开已审核留言与全量留言，核对种子中既有已审核也有待审核条目
        List<VisitorMessageDto> approved = visitorService.listApprovedMessages();
        List<VisitorMessageDto> all = visitorService.listAllMessages();

        assertThat(approved).isNotEmpty();
        assertThat(all.size()).isGreaterThan(approved.size());
        // 核对项目热度统计表包含核心种子作品
        assertThat(visitorService.listProjectStats())
                .extracting(ProjectLikeStatsDto::projectSlug)
                .contains("jaxp-monorepo", "digital-twin-engine");
    }

    // =========================================================================
    // 【分区】二、Java 25 ScopedValue、主键回填、隐私脱敏与留言完整生命周期验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 `ScopedValue` 作用域自动释放、主键回填、`@ToString` 脱敏、`ACCEPTED` 审计与审核/删除闭环。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `ScopedValue` 与留言全生命周期。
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

        // 开启 Java 25 ScopedValue 受控作用域执行提交，并断言作用域内能准确读出 traceId
        String traceId = "trace-mybatis-vt-001";
        VisitorMessageDto created = ScopedValue.where(VisitorTraceContext.TRACE_ID, traceId)
                .call(() -> {
                    assertThat(VisitorTraceContext.currentTraceId()).isEqualTo(traceId);
                    return visitorService.submitMessage(request, "client-mybatis-lifecycle");
                });

        // 退出 ScopedValue 代码块后必须自动恢复默认占位值 `"local-test"`，无内存泄漏与串号风险
        assertThat(VisitorTraceContext.currentTraceId()).isEqualTo("local-test");

        // 断言主键已由 MyBatis 回填、初始待审核且类型保留为 INTERVIEW_INVITE
        assertThat(created.id()).isNotNull();
        assertThat(created.approved()).isFalse();
        assertThat(created.messageType()).isEqualTo("INTERVIEW_INVITE");

        // 回查实体并验证 `@ToString(exclude = "contact")` 生效：隐私邮箱不得出现在 toString() 输出中
        VisitorMessageEntity persisted = visitorMessageMapper.findById(created.id()).orElseThrow();
        assertThat(persisted.toString()).doesNotContain("secret-kenji@kumo.jp");

        // 验证独立审计表已落库相同 traceId 的 ACCEPTED 受理记录
        List<VisitorAuditLogEntity> audits = visitorAuditManager.findByTraceId(traceId);
        assertThat(audits)
                .anySatisfy(audit -> {
                    assertThat(audit.getAction()).isEqualTo("SUBMIT_MESSAGE");
                    assertThat(audit.getOutcome()).isEqualTo("ACCEPTED");
                    assertThat(audit.getClientKey()).isEqualTo("client-mybatis-lifecycle");
                });

        // 审核通过后应立即出现在公开留言列表中
        VisitorMessageDto approved = visitorService.approveMessage(created.id());
        assertThat(approved.approved()).isTrue();
        assertThat(visitorService.listApprovedMessages())
                .extracting(VisitorMessageDto::id)
                .contains(created.id());

        // 删除后全量列表中不再包含该记录
        visitorService.deleteMessage(created.id());
        assertThat(visitorService.listAllMessages())
                .extracting(VisitorMessageDto::id)
                .doesNotContain(created.id());
    }

    // =========================================================================
    // 【分区】三、MyBatis 数据库原子 SQL 点赞与浏览递增验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证已有种子作品（含大小写归一化）与新作品首次建行的原子递增。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证已有与新建项目的原子点赞/浏览递增。
    @DisplayName("应支持已有项目与全新项目的 MyBatis 原子点赞与浏览递增")
    void shouldIncrementProjectLikesAndViewsAtomically() {
        // 读取种子作品 `jaxp-monorepo` 当前点赞基准值
        long beforeLike = visitorService.listProjectStats().stream()
                .filter(item -> "jaxp-monorepo".equals(item.projectSlug()))
                .findFirst()
                .orElseThrow()
                .likeCount();

        // 分别以小写和大写 slug 点赞，验证大小写归一化命中同一行并连续加 1
        ProjectLikeStatsDto likedExisting1 = visitorService.incrementLike("jaxp-monorepo");
        ProjectLikeStatsDto likedExisting2 = visitorService.incrementLike("JAXP-MONOREPO");
        assertThat(likedExisting1.likeCount()).isEqualTo(beforeLike + 1);
        assertThat(likedExisting2.likeCount()).isEqualTo(beforeLike + 2);

        // 对全新作品首次点赞（触发首次建行）并随后增加一次浏览量
        ProjectLikeStatsDto likedNew = visitorService.incrementLike("mybatis-new-showcase");
        assertThat(likedNew.projectSlug()).isEqualTo("mybatis-new-showcase");
        assertThat(likedNew.likeCount()).isEqualTo(1L);
        assertThat(likedNew.viewCount()).isEqualTo(0L);

        ProjectLikeStatsDto viewedNew = visitorService.incrementView("mybatis-new-showcase");
        assertThat(viewedNew.likeCount()).isEqualTo(1L);
        assertThat(viewedNew.viewCount()).isEqualTo(1L);
    }

    // =========================================================================
    // 【分区】四、滑动窗口 429 限流与 REQUIRES_NEW 独立子事务隔离验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证第 4 次提交抛出 429 回滚外层主事务，而 `REQUIRES_NEW` 拦截审计记录独立提交留存。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 429 限流拦截与独立审计留痕。
    @DisplayName("同一客户端 1 分钟超限提交（>3 次）应抛 429 回滚外层事务，但 REQUIRES_NEW 审计日志必须成功写入数据库")
    void shouldEnforceRateLimitAndCommitRequiresNewAuditLogOnRollback() {
        // 构造测试留言请求
        CreateVisitorMessageRequest request = new CreateVisitorMessageRequest(
                "Rate Tester",
                "Test Co",
                "QA",
                "qa@test.dev",
                "GUESTBOOK",
                "MyBatis 限流与独立子事务测试留言"
        );

        // 在测试阈值 3 次/分钟下连续提交 3 次（均应正常成功）
        String clientKey = "client-mybatis-ratelimit";
        VisitorMessageDto m1 = visitorService.submitMessage(request, clientKey);
        VisitorMessageDto m2 = visitorService.submitMessage(request, clientKey);
        VisitorMessageDto m3 = visitorService.submitMessage(request, clientKey);

        // 记录第 4 次提交前的留言表总行数
        long messageCountBeforeReject = visitorMessageMapper.countAll();
        String rejectedTraceId = "trace-mybatis-rejected-429";

        // 第 4 次提交必须在 ScopedValue 作用域内抛出业务码 429 的 BusinessException
        assertThatThrownBy(() -> ScopedValue.where(VisitorTraceContext.TRACE_ID, rejectedTraceId)
                .call(() -> visitorService.submitMessage(request, clientKey)))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(429);

        // 断言外层主事务回滚，留言表总行数没有任何增加
        assertThat(visitorMessageMapper.countAll()).isEqualTo(messageCountBeforeReject);

        // 断言 REQUIRES_NEW 独立子事务写入的 REJECTED_RATE_LIMIT 审计流水已真实提交落库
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

    // 【注解】@Test（来自 JUnit 5）：用 `TransactionTemplate` 构造“外层 JDBC 事务插库后抛异常回滚 + 内层 `REQUIRES_NEW` 写审计”对照实验。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例直接验证外层回滚不影响内层 `REQUIRES_NEW` 独立提交。
    @DisplayName("外层事务已插入留言但随后抛异常回滚时，内层 REQUIRES_NEW 审计日志仍应独立提交写入数据库")
    void shouldKeepRequiresNewAuditLogWhenOuterDatabaseWriteRollsBack() {
        long countBefore = visitorMessageMapper.countAll();
        String survivalTraceId = "trace-mybatis-rollback-survival";

        // 使用编程式事务模板显式开启外层 JDBC 事务，在执行写库和内层独立审计后故意抛运行时异常强制回滚外层
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            // 1. 在外层主事务中真实执行一条 MyBatis INSERT 写入留言
            VisitorMessageEntity doomed = VisitorMessageEntity.builder()
                    .visitorName("Rollback Victim")
                    .messageType("GUESTBOOK")
                    .content("这条留言会随外层 MyBatis 事务一起回滚消失")
                    .approved(false)
                    .createdAt(Instant.now())
                    .build();
            visitorMessageMapper.insert(doomed);

            // 2. 跨 Bean 调用独立审计管理器，在挂起外层后另开 REQUIRES_NEW 子事务提交审计记录
            visitorAuditManager.recordAudit(
                    "SUBMIT_MESSAGE",
                    "ROLLBACK_SURVIVAL_CHECK",
                    "client-mybatis-rollback",
                    survivalTraceId,
                    "外层 MyBatis 写库即将回滚，验证内层独立事务审计记录依然留存"
            );

            // 3. 故意抛出运行时异常触发 DataSourceTransactionManager 回滚外层主事务
            throw new IllegalStateException("模拟外层主事务中途失败触发回滚");
        })).isInstanceOf(IllegalStateException.class);

        // 断言 1：外层留言插入已随主事务回滚彻底撤销，留言总行数不变
        assertThat(visitorMessageMapper.countAll()).isEqualTo(countBefore);

        // 断言 2：内层 REQUIRES_NEW 独立子事务已提交，审计表中可准确查回留存记录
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
