package me.eneisyou.sp_svc_resume_jpa;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
import me.eneisyou.sp_svc_resume_jpa.service.ResumeJpaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 【文件定位】纯 Spring Data JPA 版 Testcontainers 真实 PostgreSQL 17 端到端集成测试（sp_svc_resume_jpa/.../ResumeJpaSystemIntegrationTest.java）
 * <p>
 * - 所属层级：测试金字塔顶层 —— 真实数据库容器系统集成测试。
 * - 【作用与原理】
 *   不启用 {@code test} Profile，直接拉起一个临时的 {@code postgres:17-alpine} Docker 容器，
 *   在真实 PostgreSQL 17 引擎上完整跑通 Liquibase 001/002/003 迁移、Hibernate {@code ddl-auto: validate} 严格结构校验
 *   以及 JPQL {@code GROUP BY} 分组聚合统计；测试结束后容器自动停止并销毁，不留垃圾数据。
 * - 【避坑提醒】
 *   设置 {@code disabledWithoutDocker = true} 后，当开发机未启动 Docker 或 Colima 时 JUnit 5 会自动跳过本测试类而不报构建失败；
 *   只要本地或 CI 环境有可用的 Docker 守护进程，就会自动执行真库端到端验证。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：加载生产默认配置（`application.yaml`，开启 `ddl-auto: validate`），
//   连接下方 Testcontainers 启动的真实 PostgreSQL 17 容器。
@SpringBootTest
// 【注解】@Testcontainers(disabledWithoutDocker = true)（来自 Testcontainers JUnit 5）：
//   启用 Testcontainers 容器生命周期管理；无 Docker 环境时平滑跳过整个测试类。
@Testcontainers(disabledWithoutDocker = true)
class ResumeJpaSystemIntegrationTest {

    // 【注解】@Container（来自 Testcontainers JUnit 5）：声明本静态容器字段在测试类开始前启动、全部用例结束后自动销毁。
    @Container
    // 【注解】@ServiceConnection（来自 Spring Boot Testcontainers）：自动把容器动态分配的 JDBC URL、用户名和密码注入 Spring 数据源配置，
    //   替代早期的 `@DynamicPropertySource` 样板代码。
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    // 【注解】@Autowired（来自 Spring Framework）：注入连接真实 PostgreSQL 17 容器的 `ResumeJpaService` Bean。
    // 【依赖来源】`ResumeJpaService` 定义在 `sp_svc_resume_jpa/.../service/ResumeJpaService.java`，
    //   由 `@SpringBootTest` 完整装配（底层数据源由上方 `@ServiceConnection` 指向容器 PostgreSQL）。
    @Autowired
    private ResumeJpaService resumeService;

    // 【注解】@Test（来自 JUnit 5）：标记在真实 PostgreSQL 17 上验证 Liquibase 与 JPQL 聚合统计的端到端测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例的真库验证目标。
    @DisplayName("在真实 PostgreSQL 17 容器中应完整跑通 Liquibase 迁移与纯 JPA JPQL 聚合统计")
    void shouldRunPureJpaStackAgainstRealPostgres() {
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();

        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(4);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();
    }
}
