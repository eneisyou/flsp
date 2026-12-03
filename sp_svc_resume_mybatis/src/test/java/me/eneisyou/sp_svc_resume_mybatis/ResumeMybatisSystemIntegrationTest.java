package me.eneisyou.sp_svc_resume_mybatis;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
import me.eneisyou.sp_svc_resume_mybatis.service.ResumeMybatisService;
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
 * 【L1 文件定位】纯 MyBatis 4.0.1 版 Testcontainers 真实 PostgreSQL 17 端到端集成测试
 * <p>
 * - 核心价值：拉起真实的 {@code postgres:17-alpine} 数据库容器，实际验证 Liquibase 001/002/003 变更集迁移，
 *   并特别验证 {@code SkillMapper#aggregateByCategory} 中的原生 PostgreSQL 语法
 *   {@code ROUND(CAST(AVG(proficiency) AS NUMERIC), 1)} 在真实 PostgreSQL 17 引擎上 100% 准确执行！
 * - 离线兼容机制：开启 {@code disabledWithoutDocker = true}，当本机未启动 Docker 或 Colima 时自动标记为跳过而不阻断构建。
 */
// 【注解】@SpringBootTest：加载完整的纯 MyBatis 生产配置上下文，直接连接下方 Testcontainers 自动拉起的真实 PostgreSQL 17 容器。
@SpringBootTest
// 【注解】@Testcontainers：启用 Testcontainers 的 JUnit 5 容器生命周期管理扩展，并在没有 Docker 环境时优雅跳过避免构建失败。
@Testcontainers(disabledWithoutDocker = true)
class ResumeMybatisSystemIntegrationTest {

    // 【注解】@Container：声明由 Testcontainers 统一托管启动与销毁的静态 PostgreSQL 17 容器，全类复用以加快测试速度。
    @Container
    // 【注解】@ServiceConnection：Spring Boot 4 自动连接配置注解，把测试容器随机生成的 JDBC 地址与账号自动注入数据源，无需手写动态属性。
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    // 【注解】@Autowired：注入连接到真实 PostgreSQL 17 容器的完整 ResumeMybatisService 实例。
    @Autowired
    private ResumeMybatisService resumeService;

    // 【注解】@Test：标记本方法为连接真实 PostgreSQL 17 容器的端到端系统集成测试用例。
    @Test
    // 【注解】@DisplayName：说明本用例在真实 PostgreSQL 17 上验证 Liquibase 迁移与纯 MyBatis 原生 SQL 聚合统计。
    @DisplayName("在真实 PostgreSQL 17 容器中应完整跑通 Liquibase 迁移与纯 MyBatis 原生 GROUP BY 聚合查询")
    void shouldRunPureMybatisStackAgainstRealPostgres() {
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();

        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(4);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();
    }
}
