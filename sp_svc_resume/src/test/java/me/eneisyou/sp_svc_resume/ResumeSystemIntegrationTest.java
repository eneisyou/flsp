package me.eneisyou.sp_svc_resume;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
import me.eneisyou.sp_svc_resume.service.ResumeService;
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
 * 【L1 文件定位】测试金字塔顶层 —— Testcontainers 真实 PostgreSQL 17 端到端集成测试
 * <p>
 * - 职责：彻底告别 H2 方言差异（如 PG 特有函数、索引与类型行为），启动一个真实的 {@code postgres:17-alpine}
 *   临时容器，在真实数据库上跑通 Liquibase 001/002/003 + JPA + MyBatis 聚合统计全链路，测完即自动销毁容器！
 * - 为什么写 {@code disabledWithoutDocker = true}？
 *   【性质】[CI/跨环境工程规范] 当本机未启动 Colima/Docker 或处于无 Docker 沙箱环境时，JUnit 5 自动将其标记为
 *   Skipped 而非 Failed；一旦本机启动 Colima（并配置 {@code DOCKER_HOST}），即自动激活全真数据库测试！
 */
// 【注解】@SpringBootTest：启动完整 Spring Boot 生产配置上下文（不激活 H2 test profile，直接对接下方真实 PostgreSQL 容器）。
// 【性质】[端到端系统集成测试规范]
@SpringBootTest
// 【注解】@Testcontainers：激活 Testcontainers JUnit 5 扩展，在测试前后自动拉起与销毁 `@Container` 声明的 Docker 容器。
// 【原理】`disabledWithoutDocker = true` 保证在无 Docker/Colima 的离线环境自动标记为 Skipped 而非报错失败。
// 【性质】[CI/跨环境工程规范]
@Testcontainers(disabledWithoutDocker = true)
class ResumeSystemIntegrationTest {

    // =========================================================================
    // 【L2 真实 PostgreSQL 17 临时容器声明（自动连接注入）】
    // =========================================================================

    /**
     * 【作用】声明受 Testcontainers 托管的静态真实 PostgreSQL 17 容器（全测试类复用同一实例提升执行速度）。
     * 【原理/Spring Boot 3.1+ & 4 核心注解 @ServiceConnection】
     *   自动把容器动态分配的随机 JDBC URL、用户名、密码注入 Spring 的 {@code DataSource} 连接池，
     *   彻底省去旧版手写 {@code @DynamicPropertySource} 的繁琐样板代码！
     * 【性质】[Spring Boot 4 + Testcontainers 2 最佳实践]
     */
    // 【注解】@Container：Testcontainers 生命周期管理注解，声明静态字段 `postgres` 在整个测试类执行前启动、结束后自动销毁回收。
    @Container
    // 【注解】@ServiceConnection：Spring Boot 3.1+/4 自动连接细节发现注解，零配置把容器动态端口与凭证注入为 JdbcConnectionDetails 覆盖数据源。
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    // 【注解】@Autowired：注入连接到真实 PostgreSQL 17 容器的完整 ResumeService Bean。
    @Autowired
    private ResumeService resumeService;

    // =========================================================================
    // 【L2 真实 PostgreSQL 全链路端到端验证】
    // =========================================================================

    // 【注解】@Test：JUnit 5 端到端集成测试用例标记注解。
    @Test
    // 【注解】@DisplayName：描述在真实 PostgreSQL 17 上验证 Liquibase + JPA + MyBatis 联合聚合的预期。
    @DisplayName("在真实 PostgreSQL 17 容器中应完整跑通 Liquibase + JPA + MyBatis 聚合查询")
    void shouldRunFullStackAgainstRealPostgres() {
        // Act：在真实 PG 17 上执行 MyBatis CAST/ROUND/AVG 聚合 SQL + JPA countByHighlightTrue
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();

        // Assert：验证 Liquibase 001/002/003 在真实 PG 上成功迁移且聚合结果准确
        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(4);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();
    }
}
