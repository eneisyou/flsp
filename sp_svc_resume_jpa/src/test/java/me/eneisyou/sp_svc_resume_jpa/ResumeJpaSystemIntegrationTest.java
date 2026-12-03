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
 * 【L1 文件定位】测试金字塔顶层 —— 纯 Spring Data JPA 版 Testcontainers 真实 PostgreSQL 17 端到端集成测试
 * <p>
 * - 核心价值：拉起一个真实的 {@code postgres:17-alpine} 临时数据库容器，在 100% 生产级 PostgreSQL 引擎上完整跑通
 *   Liquibase 001/002/003 脚本、Hibernate {@code ddl-auto=validate} 实体表结构校验以及 JPQL {@code GROUP BY} 聚合统计，
 *   测试结束后容器自动销毁回收不留垃圾数据。
 * - 离线与无 Docker 友好机制：设置 {@code disabledWithoutDocker = true} 后，当本机未启动 Colima/Docker 时 JUnit 5 会优雅跳过而不是报错，
 *   只要本地或 CI 具备 Docker 环境就会自动执行真实数据库验证。
 */
// 【注解】@SpringBootTest：启动完整生产配置上下文（不启用 test Profile），直接连接下方由 Testcontainers 拉起的真实 PostgreSQL 17 容器。
@SpringBootTest
// 【注解】@Testcontainers：启用 Testcontainers 的 JUnit 5 生命周期扩展，并开启 disabledWithoutDocker = true 保证在无 Docker 环境自动跳过而非构建失败。
@Testcontainers(disabledWithoutDocker = true)
class ResumeJpaSystemIntegrationTest {

    // 【注解】@Container：告诉 Testcontainers 在本测试类开始前启动该静态 PostgreSQL 17 容器，并在全部用例结束后自动停止并清理容器资源。
    @Container
    // 【注解】@ServiceConnection：Spring Boot 3.1 及 4.x 核心测试注解，自动把容器随机分配的 JDBC 地址、账号与密码注入 Spring 数据源，彻底省去手写动态属性代码。
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    // 【注解】@Autowired：注入连接到真实 PostgreSQL 17 测试容器的完整 ResumeJpaService 业务服务实例。
    @Autowired
    private ResumeJpaService resumeService;

    // 【注解】@Test：标记本方法为连接真实 PostgreSQL 17 容器的端到端系统集成测试用例。
    @Test
    // 【注解】@DisplayName：说明本用例在真实 PostgreSQL 17 上验证 Liquibase 迁移与纯 JPA 聚合分析全链路。
    @DisplayName("在真实 PostgreSQL 17 容器中应完整跑通 Liquibase 迁移与纯 JPA JPQL 聚合统计")
    void shouldRunPureJpaStackAgainstRealPostgres() {
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();

        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(4);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();
    }
}
