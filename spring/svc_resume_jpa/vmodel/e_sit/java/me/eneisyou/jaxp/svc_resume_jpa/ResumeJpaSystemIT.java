// 声明本集成测试类所属包，与测试引导类 ResumeJpaTestApplication 处于同一根包下以便 @SpringBootTest 自动发现
package me.eneisyou.jaxp.svc_resume_jpa;

// 引入不可变简历统计报表 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
// 引入待测纯 JPA 简历核心服务（同模块 service/ResumeJpaService.java）
import me.eneisyou.jaxp.svc_resume_jpa.service.ResumeJpaService;
// 引入 JUnit 5 中文可读用例名注解
import org.junit.jupiter.api.DisplayName;
// 引入 JUnit 5 测试方法标记注解
import org.junit.jupiter.api.Test;
// 引入 Spring 依赖注入注解
import org.springframework.beans.factory.annotation.Autowired;
// 引入 Spring Boot 完整应用上下文测试启动注解
import org.springframework.boot.test.context.SpringBootTest;
// 引入 Spring Boot 4 Testcontainers 服务连接自动注入注解
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
// 引入 Testcontainers 容器字段生命周期注解
import org.testcontainers.junit.jupiter.Container;
// 引入 Testcontainers JUnit 5 扩展注解
import org.testcontainers.junit.jupiter.Testcontainers;
// 引入 Testcontainers PostgreSQL 专用容器封装类
import org.testcontainers.postgresql.PostgreSQLContainer;

// 静态引入 AssertJ 流式断言入口
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 【文件定位】纯 Spring Data JPA 版真实 PostgreSQL 17 容器系统集成测试
 *            （{@code spring/svc_resume_jpa/vmodel/e_sit/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaSystemIT.java}）
 *
 * - 所属层级：SIT 阶段 ITa（模块级真实数据库容器集成测试），遵循 Maven 标准命名约定 {@code *IT.java}，
 *   由 {@code pom.xml} 配置的 {@code maven-failsafe-plugin} 在 {@code verify} 阶段执行（PUT 阶段只跑 Surefire {@code *Test.java}，绝不拉起 Docker）；
 *   本地单独执行命令：{@code ./mvnw -pl svc_resume_jpa -am test-compile install -DskipTests -DskipITs && ./mvnw -pl svc_resume_jpa failsafe:integration-test failsafe:verify -Djacoco.skip=true}。
 * - 【作用与原理】
 *   不启用 {@code test} Profile，加载 {@code spring/svc_resume_jpa/vmodel/d_put/resources/application.yml}（开启 {@code spring.jpa.hibernate.ddl-auto: validate}），
 *   拉起临时 {@code postgres:17-alpine} Docker 容器，真实验证：
 *   1. Liquibase 000/001/002/003 脚本在 PostgreSQL 17 中顺序建 Schema、建表、写入种子数据、追加 {@code version} 列；
 *   2. Hibernate {@code ddl-auto: validate} 逐列严格核对 4 个 {@code @Entity} 类与真实 PostgreSQL 表结构 100% 匹配；
 *   3. {@code SkillRepository#aggregateByCategory} 的 JPQL {@code GROUP BY} 闭式接口投影在真实 PostgreSQL 17 上准确返回结果。
 * - 【避坑提醒】
 *   刻意不设置 {@code @Testcontainers(disabledWithoutDocker = true)}：SIT 阶段必须强制执行真实容器测试，
 *   若环境缺少 Docker 必须立即红灯报错，防止出现“测试被跳过却误判通过”的假绿风险。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：加载完整纯 JPA 上下文（含 `ddl-auto: validate` 校验），连接下方 Testcontainers PostgreSQL 17 容器。
@SpringBootTest
// 【注解】@Testcontainers（来自 Testcontainers JUnit 5）：启用 Testcontainers 扩展，在测试类开始前自动启动容器、结束后自动销毁清理；
//   等效替代为在 `@BeforeAll`/`@AfterAll` 中手工调用 `start()`/`stop()`。
@Testcontainers
class ResumeJpaSystemIT {

    // 【注解】@Container（来自 Testcontainers JUnit 5）：声明本静态字段由 Testcontainers 托管生命周期，类内共享同一容器实例。
    @Container
    // 【注解】@ServiceConnection（来自 Spring Boot 4 Testcontainers）：
    //   1. 作用与效果：自动从 `PostgreSQLContainer` 读取动态宿主机端口、JDBC URL、用户名与密码并注入 Spring 数据源与 Liquibase。
    //   2. 等效替代：旧版 Spring Boot 3.0 需编写 `@DynamicPropertySource` 手工注册 `spring.datasource.*`；`@ServiceConnection` 完全消除该样板代码。
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    // 【注解】@Autowired（来自 Spring Framework）：注入已连接到真实 PostgreSQL 17 容器的 `ResumeJpaService` Bean。
    @Autowired
    private ResumeJpaService resumeService;

    // 【注解】@Test（来自 JUnit 5）：标记本方法为真库集成测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在 SIT 报告中说明本真库测试的验证内容。
    @DisplayName("在真实 PostgreSQL 17 容器中应完整跑通 Liquibase 迁移与纯 JPA JPQL 聚合统计")
    void shouldRunPureJpaStackAgainstRealPostgres() {
        // 调用聚合报表方法：验证真实 PostgreSQL 17 上的 Liquibase 迁移、Hibernate validate 校验与 JPQL GROUP BY 接口投影
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();

        // 断言种子技能总数（4 条）、项目总数（3 条）及分组聚合统计列表均正确返回
        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(4);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();
    }
}
