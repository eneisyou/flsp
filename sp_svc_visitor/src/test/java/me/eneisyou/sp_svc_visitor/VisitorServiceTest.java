package me.eneisyou.sp_svc_visitor;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.sp_svc_visitor.context.VisitorTraceContext;
import me.eneisyou.sp_svc_visitor.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor.service.VisitorService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 【L1 文件定位】sp_svc_visitor 核心业务与 JDK 25 ScopedValue / 限流全链路测试
 * <p>
 * - 验证要点：Liquibase 种子加载、先审后发状态流转、点赞/浏览动态初始化、窗口限流 429 拦截、
 *   以及 JDK 25 {@link ScopedValue} 绑定与退出作用域自动释放特性。
 */
// 【注解】@SpringBootTest：Spring Boot 全容器集成测试注解，加载完整的 Spring 应用上下文（含 Liquibase、JPA、AOP 与虚拟线程配置）
//   - 底层机制：自动向上查找同包/父包的 @SpringBootApplication（即 VisitorApplication），配合 H2 内存库实现零外部中间件端到端验证。
@SpringBootTest
// 【注解】@ActiveProfiles：激活 "test" Spring Profile，自动叠加加载 src/test/resources/application-test.yaml
//   - [联动] 覆盖 PostgreSQL 为随机 H2 内存库，并将限流阈值降至 3 次/分钟便于精准断言 429。
@ActiveProfiles("test")
class VisitorServiceTest {

    // 【注解】@Autowired：在 JUnit 5 测试类中按类型从 Spring 测试上下文自动注入被测的 VisitorService 代理 Bean
    //   - [规范] 业务代码推荐构造器注入，测试类字段使用 @Autowired 是 JUnit 5 + Spring Test 的简洁惯用法。
    @Autowired
    private VisitorService visitorService;

    // 【注解】@Test：JUnit 5 核心测试方法标识注解，由 JUnit Jupiter 引擎自动发现并执行
    @Test
    // 【注解】@DisplayName：为测试用例指定人类可读的中文验收描述，直接在 Gradle/IDE 测试报告中呈现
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

    // 【注解】@Test：验证 JDK 25 ScopedValue 绑定/自动释放与留言“创建->审核->删除”完整状态机
    @Test
    // 【注解】@DisplayName：标注 ScopedValue 作用域与留言生命周期测试名称
    @DisplayName("应支持在 JDK 25 ScopedValue 作用域内提交留言、审核通过并删除，出块自动解绑")
    void shouldSubmitApproveAndDeleteMessageWithScopedValue() {
        CreateVisitorMessageRequest request = new CreateVisitorMessageRequest(
                "Kenji Tanaka",
                "Kumo Tech",
                "Staff Architect",
                "kenji@kumo.jp",
                "INTERVIEW_INVITE",
                "希望沟通后端架构师岗位机会"
        );

        // 验证 ScopedValue 作用域内可见指定 traceId，且正常完成事务提交 + 虚拟线程异步事件派发
        VisitorMessageDto created = ScopedValue.where(VisitorTraceContext.TRACE_ID, "trace-vt-001")
                .call(() -> {
                    assertThat(VisitorTraceContext.currentTraceId()).isEqualTo("trace-vt-001");
                    return visitorService.submitMessage(request, "client-lifecycle");
                });
        // 验证出块后 ScopedValue 自动解绑（零 ThreadLocal 内存泄漏）
        assertThat(VisitorTraceContext.currentTraceId()).isEqualTo("local-test");

        assertThat(created.id()).isNotNull();
        assertThat(created.approved()).isFalse();
        assertThat(created.messageType()).isEqualTo("INTERVIEW_INVITE");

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

    // 【注解】@Test：验证项目点赞/浏览首次动态创建记录与计数自增逻辑
    @Test
    // 【注解】@DisplayName：标注项目互动计数测试名称
    @DisplayName("应支持项目点赞和浏览计数累加及首次动态初始化")
    void shouldIncrementProjectLikesAndViews() {
        ProjectLikeStatsDto liked = visitorService.incrementLike("new-showcase-project");
        assertThat(liked.projectSlug()).isEqualTo("new-showcase-project");
        assertThat(liked.likeCount()).isEqualTo(1L);

        ProjectLikeStatsDto viewed = visitorService.incrementView("new-showcase-project");
        assertThat(viewed.viewCount()).isEqualTo(1L);
    }

    // 【注解】@Test：验证单客户端滑动窗口超限（第 4 次提交）精准抛出 429 BusinessException
    @Test
    // 【注解】@DisplayName：标注 1 分钟滑动窗口限流测试名称
    @DisplayName("同一客户端在 1 分钟窗口内超限提交（>3 次）应抛出 429 业务异常")
    void shouldEnforceRateLimit() {
        CreateVisitorMessageRequest request = new CreateVisitorMessageRequest(
                "Rate Tester",
                "Test Co",
                "QA",
                "qa@test.dev",
                "GUESTBOOK",
                "限流测试留言"
        );

        VisitorMessageDto m1 = visitorService.submitMessage(request, "client-ratelimit");
        VisitorMessageDto m2 = visitorService.submitMessage(request, "client-ratelimit");
        VisitorMessageDto m3 = visitorService.submitMessage(request, "client-ratelimit");

        assertThatThrownBy(() -> visitorService.submitMessage(request, "client-ratelimit"))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(429);

        visitorService.deleteMessage(m1.id());
        visitorService.deleteMessage(m2.id());
        visitorService.deleteMessage(m3.id());
    }
}
