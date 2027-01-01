// 声明本集成测试类所属包，与测试引导类 ResumeMybatisTestApplication 保持同包以便 @SpringBootTest 自动定位配置锚点
package me.eneisyou.jaxp.svc_resume_mybatis;

// 引入简历统计报表不可变 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
// 引入待测纯 MyBatis 简历核心服务（同模块 service/ResumeMybatisService.java）
import me.eneisyou.jaxp.svc_resume_mybatis.service.ResumeMybatisService;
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
// 引入 Testcontainers 容器字段生命周期管理注解
import org.testcontainers.junit.jupiter.Container;
// 引入 Testcontainers JUnit 5 扩展激活注解
import org.testcontainers.junit.jupiter.Testcontainers;
// 引入 Testcontainers PostgreSQL 专用容器封装类
import org.testcontainers.postgresql.PostgreSQLContainer;

// 静态引入 AssertJ 流式断言入口
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 【文件定位】纯 MyBatis 4.0.1 版真实 PostgreSQL 17 容器系统集成测试
 *            （{@code spring/svc_resume_mybatis/vmodel/e_sit/java/me/eneisyou/jaxp/svc_resume_mybatis/ResumeMybatisSystemIT.java}）
 *
 * - 所属层级：SIT 阶段 ITa（模块级真实数据库容器集成测试），遵循 Maven 标准命名约定 {@code *IT.java}，
 *   由 {@code pom.xml} 配置的 {@code maven-failsafe-plugin} 在 {@code verify} 阶段执行（PUT 阶段只跑 Surefire {@code *Test.java}，绝不拉起 Docker）；
 *   本地单独执行命令：{@code ./mvnw -pl svc_resume_mybatis -am test-compile install -DskipTests -DskipITs && ./mvnw -pl svc_resume_mybatis failsafe:integration-test failsafe:verify -Djacoco.skip=true}。
 * - 【作用与原理】
 *   自动拉起真实 {@code postgres:17-alpine} Docker 容器，使用 {@code spring/svc_resume_mybatis/vmodel/d_put/resources/application.yml}（未激活 {@code test} Profile，因此不走 H2），
 *   真实执行 Liquibase 000/001/002/003 脚本建 Schema、建表、灌种子数据、加乐观锁列，并专门验证
 *   {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/SkillMapper.java} 的
 *   {@code aggregateByCategory()} 中 PostgreSQL 严格类型函数 {@code ROUND(CAST(AVG(proficiency) AS NUMERIC), 1)} 在真实 PostgreSQL 17 引擎中正常返回结果。
 * - 【避坑提醒】
 *   刻意不配置 {@code @Testcontainers(disabledWithoutDocker = true)}：SIT 阶段要求真实容器必须全部跑通，
 *   若运行环境缺少 Docker 必须立刻红灯报错，防止出现“测试被跳过却误判通过”的假绿现象。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：
//   1. 作用与效果：加载完整纯 MyBatis Spring 应用上下文（使用 `vmodel/d_put/resources/application.yml`），连接下方 Testcontainers 启动的真实 PostgreSQL 17。
//   2. 等效替代：无（测试真实 Liquibase + MyBatis + PostgreSQL 交互需要完整数据源与自动装配上下文）。
@SpringBootTest
// 【注解】@Testcontainers（来自 Testcontainers JUnit 5）：
//   1. 作用与效果：注册 `TestcontainersExtension`，在测试类初始化前自动启动下方带 `@Container` 的静态容器并在类结束后自动销毁容器。
//   2. 等效替代：在 `@BeforeAll` / `@AfterAll` 生命周期方法里手工调用 `postgres.start()` 与 `postgres.stop()`；使用注解可自动处理异常退出后的容器清理。
@Testcontainers
class ResumeMybatisSystemIT {

    // 【注解】@Container（来自 Testcontainers JUnit 5）：
    //   1. 作用与效果：声明本静态字段由 Testcontainers 统一托管启停；声明为 `static` 可在类内所有测试方法之间复用同一容器实例以大幅缩短耗时。
    //   2. 等效替代：手工编写 `@BeforeAll` 启动逻辑。
    @Container
    // 【注解】@ServiceConnection（来自 Spring Boot 4 Testcontainers）：
    //   1. 作用与效果：Spring Boot 自动从 `PostgreSQLContainer` 实例读取动态映射的随机宿主机端口、JDBC URL、用户名与密码，
    //      直接覆盖生成 `JdbcConnectionDetails` 供数据源和 Liquibase 使用。
    //   2. 等效替代：旧版 Spring Boot 3.0 写法需要手写 `@DynamicPropertySource static void props(DynamicPropertyRegistry r)` 逐项注册
    //      `spring.datasource.url/username/password`；`@ServiceConnection` 在 Boot 3.1+/4.x 中完全替代该样板代码。
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    // 【注解】@Autowired（来自 Spring Framework）：注入已连接到真实 PostgreSQL 17 容器的 `ResumeMybatisService` Bean。
    @Autowired
    private ResumeMybatisService resumeService;

    // 【注解】@Test（来自 JUnit 5）：标记本方法为真库集成测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在 SIT 报告中清晰展示本真库验证目标。
    @DisplayName("在真实 PostgreSQL 17 容器中应完整跑通 Liquibase 迁移与纯 MyBatis 原生 GROUP BY 聚合查询")
    void shouldRunPureMybatisStackAgainstRealPostgres() {
        // 调用聚合统计方法：触发真实 PostgreSQL 17 执行 SkillMapper#countAll、SkillMapper#aggregateByCategory、
        // ProjectMapper#countAll 与 ProjectMapper#countByHighlightTrue
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();

        // 断言种子技能总数（002 迁移写入 4 条）与种子项目总数（002 迁移写入 3 条）正确落库并可读
        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(4);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        // 断言原生 GROUP BY + ROUND(CAST(AVG(...) AS NUMERIC), 1) 在真实 PostgreSQL 17 下成功构造出非空统计列表
        assertThat(analytics.categoryStats()).isNotEmpty();
    }
}
