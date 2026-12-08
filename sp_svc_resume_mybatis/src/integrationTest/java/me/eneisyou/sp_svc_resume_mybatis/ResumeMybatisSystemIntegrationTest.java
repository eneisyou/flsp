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
 * 【文件定位】纯 MyBatis 4.0.1 版真实 PostgreSQL 17 容器集成测试（sp_svc_resume_mybatis/src/integrationTest/java/.../ResumeMybatisSystemIntegrationTest.java）
 * <p>
 * - 所属层级：Gradle {@code jvm-test-suite} 独立集成测试套件（{@code src/integrationTest/java}，执行 {@code ./gradlew integrationTest}）。
 * - 【作用与原理】
 *   启动真实的 {@code postgres:17-alpine} Docker 容器，完整验证 Liquibase 001/002/003 迁移以及
 *   {@code SkillMapper#aggregateByCategory} 中的原生 PostgreSQL 函数
 *   {@code ROUND(CAST(AVG(proficiency) AS NUMERIC), 1)} 在真实数据库引擎中正确运行。
 * - 【避坑提醒】
 *   已彻底移除 {@code disabledWithoutDocker = true}：本套件只会在显式执行 {@code integrationTest} / {@code check} 时运行，
 *   CI 环境中如果 Docker 不可用必须直接红灯报错，严防“假绿跳过”。
 */
// 【注解】@SpringBootTest（Spring Boot 测试注解）：加载完整的纯 MyBatis 生产配置上下文，连接下方 Testcontainers 拉起的真实 PostgreSQL 容器。
@SpringBootTest
// 【注解】@Testcontainers（Testcontainers JUnit 5 扩展注解）：强制启用真实 Docker 容器生命周期管理。
@Testcontainers
class ResumeMybatisSystemIntegrationTest {

    // 【注解】@Container（Testcontainers 注解）：声明由 Testcontainers 管理的静态 PostgreSQL 17 容器，全类复用以加快执行速度。
    @Container
    // 【注解】@ServiceConnection（Spring Boot 4 测试注解）：自动把测试容器动态分配的 JDBC 地址、用户名和密码注入 Spring 数据源。
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    // 【注解】@Autowired（Spring 依赖注入注解）：注入连接到真实 PostgreSQL 17 容器的 `ResumeMybatisService`。
    @Autowired
    private ResumeMybatisService resumeService;

    // 【注解】@Test（JUnit 5 注解）：验证真实 PostgreSQL 17 上的 Liquibase 迁移与原生 `GROUP BY` 统计查询。
    @Test
    // 【注解】@DisplayName（JUnit 5 注解）：在测试报告中展示本系统集成测试的中文说明。
    @DisplayName("在真实 PostgreSQL 17 容器中应完整跑通 Liquibase 迁移与纯 MyBatis 原生 GROUP BY 聚合查询")
    void shouldRunPureMybatisStackAgainstRealPostgres() {
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();

        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(4);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();
    }
}
