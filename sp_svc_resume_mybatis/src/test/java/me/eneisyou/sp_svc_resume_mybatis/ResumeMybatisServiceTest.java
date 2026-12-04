package me.eneisyou.sp_svc_resume_mybatis;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.sp_svc_resume_mybatis.dto.UpsertProfileRequest;
import me.eneisyou.sp_svc_resume_mybatis.dto.UpsertProjectRequest;
import me.eneisyou.sp_svc_resume_mybatis.dto.UpsertSkillRequest;
import me.eneisyou.sp_svc_resume_mybatis.entity.ProjectEntity;
import me.eneisyou.sp_svc_resume_mybatis.mapper.ProjectMapper;
import me.eneisyou.sp_svc_resume_mybatis.service.ResumeMybatisService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 【文件定位】纯 MyBatis 4.0.1 版业务层集成测试（sp_svc_resume_mybatis/.../ResumeMybatisServiceTest.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> Service 层集成测试。
 * - 【作用与原理】
 *   启动完整的纯 MyBatis 上下文并连接独立 H2 内存库，依次验证 4 张表示例数据加载、项目增删改查、
 *   手写 CAS 乐观锁版本号递增与 409 冲突拦截、技能动态 SQL 筛选、原生 {@code GROUP BY} 统计以及写后缓存清除一致性。
 * - 【对比学习】
 *   与 {@code sp_svc_resume_jpa} 的 {@code ResumeJpaServiceTest} 一一对应，重点验证
 *   {@link ProjectMapper#updateWithOptimisticLock} 手写 {@code WHERE id = #{id} AND version = #{version}} 的并发防覆盖行为。
 */
// 【注解】@SpringBootTest（Spring Boot 测试注解）：启动完整的纯 MyBatis Spring Boot 上下文，真实加载 4 个 Mapper 动态代理、事务管理与缓存代理。
@SpringBootTest
// 【注解】@ActiveProfiles("test")（Spring Test 注解）：启用 `application-test.yaml`，使用独立随机 H2 内存库并执行 Liquibase 001/002/003 脚本。
@ActiveProfiles("test")
class ResumeMybatisServiceTest {

    // 【注解】@Autowired（Spring 依赖注入注解）：注入受 JDBC 事务和 `@AuditLog` 切面包裹的 `ResumeMybatisService`。
    @Autowired
    private ResumeMybatisService resumeService;

    // 【注解】@Autowired：注入 `ProjectMapper` 动态代理，用于直接核对底层 `version` 字段递增与关键词搜索 SQL。
    @Autowired
    private ProjectMapper projectMapper;

    // =========================================================================
    // 【分区】一、Liquibase 示例数据加载与 4 张表聚合查询验证
    // =========================================================================

    // 【注解】@Test（JUnit 5 注解）：验证 4 个 MyBatis Mapper 正确读取示例数据并组装完整简历数据包。
    @Test
    // 【注解】@DisplayName（JUnit 5 注解）：在测试报告中说明本用例验证示例数据加载结果。
    @DisplayName("应正确加载 Liquibase dev 种子数据并通过纯 MyBatis 装配四表聚合包")
    void shouldLoadSeededResumeBundle() {
        ResumeBundleDto bundle = resumeService.getBundle();

        assertThat(bundle.profile()).isNotNull();
        assertThat(bundle.profile().fullName()).isEqualTo("Eneisyou");
        assertThat(bundle.experiences()).hasSizeGreaterThanOrEqualTo(3);
        assertThat(bundle.skills()).hasSizeGreaterThanOrEqualTo(4);
        assertThat(bundle.projects()).extracting(ProjectDto::slug)
                .contains("flsp-monorepo", "digital-twin-engine");
    }

    // =========================================================================
    // 【分区】二、项目增删改查、模糊搜索与手写 CAS 乐观锁冲突验证
    // =========================================================================

    // 【注解】@Test：验证项目新增主键回填、查重、手写 CAS 乐观锁版本递增与过期版本 409 冲突拦截。
    @Test
    // 【注解】@DisplayName：在测试报告中说明本用例验证项目全流程与手写 CAS 乐观锁。
    @DisplayName("纯 MyBatis 项目全流程：应支持创建、防重、手写 CAS 乐观锁递增与版本冲突拦截、搜索与删除")
    void shouldExecuteProjectCrudAndCasOptimisticLockViaMybatis() {
        UpsertProjectRequest createReq = new UpsertProjectRequest(
                "mybatis-cas-project",
                "MyBatis CAS 示例项目",
                "手写 CAS SQL 乐观锁对照实验",
                "后端",
                "用于验证纯 MyBatis 新增主键回填、手写 CAS 更新与冲突拦截",
                "完整项目描述",
                null,
                List.of("Java 25", "MyBatis 4.0.1"),
                "https://github.com/eneisyou/test",
                null,
                true,
                99
        );

        // 1. 新增项目并确认 `@Options(useGeneratedKeys = true)` 已回填自增主键，且初始版本号为 0
        ProjectDto created = resumeService.createProject(createReq);
        assertThat(created.id()).isNotNull();
        assertThat(created.slug()).isEqualTo("mybatis-cas-project");
        assertThat(created.techStack()).containsExactly("Java 25", "MyBatis 4.0.1");
        assertThat(resumeService.getProjectEntityById(created.id()).getVersion()).isEqualTo(0L);

        // 2. 重复 `slug` 创建必须被 `existsBySlug` 预检拦截并抛出 400 业务异常
        assertThatThrownBy(() -> resumeService.createProject(createReq))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已存在");

        // 3. 首次携带正确旧版本号 0 执行手写 CAS 更新：受影响行数为 1，数据库版本号原子递增为 1
        UpsertProjectRequest updateReq = new UpsertProjectRequest(
                "mybatis-cas-project",
                "MyBatis CAS 示例项目（版本 1）",
                "CAS 更新成功后版本已变更为 1",
                "后端",
                "验证手写 CAS SQL 正常提交",
                "更新后的完整描述",
                null,
                List.of("Java 25", "MyBatis CAS"),
                "https://github.com/eneisyou/test",
                null,
                true,
                99
        );
        ProjectDto updated = resumeService.updateProject(created.id(), updateReq, 0L);
        assertThat(updated.title()).isEqualTo("MyBatis CAS 示例项目（版本 1）");
        assertThat(resumeService.getProjectEntityById(created.id()).getVersion()).isEqualTo(1L);

        // 4. 模拟并发冲突：第二个请求仍携带过期版本号 0 执行 CAS 更新，SQL 返回 0 行并抛出 409 冲突异常
        assertThatThrownBy(() -> resumeService.updateProject(created.id(), updateReq, 0L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo(409));

        // 5. 验证关键词大小写不敏感检索 SQL 与 JPA 版本行为一致
        List<ProjectEntity> searchHits = projectMapper.searchByKeyword("mybatis cas");
        assertThat(searchHits).extracting(ProjectEntity::getSlug).contains("mybatis-cas-project");

        // 6. 按主键删除并确认再次按 `slug` 查询会抛出 404 业务异常
        resumeService.deleteProject(created.id());
        assertThatThrownBy(() -> resumeService.getProjectBySlug("mybatis-cas-project"))
                .isInstanceOf(BusinessException.class);
    }

    // =========================================================================
    // 【分区】三、技能动态 SQL 筛选、动态更新与原生 GROUP BY 统计验证
    // =========================================================================

    // 【注解】@Test：验证技能新增回填主键、`<where><if>` 动态筛选、`<set>` 动态更新、`GROUP BY` 统计与删除。
    @Test
    // 【注解】@DisplayName：在测试报告中说明本用例验证技能 CRUD 与分组聚合统计。
    @DisplayName("纯 MyBatis 技能全流程：应支持主键回填新增、动态筛选、<set> 更新、GROUP BY 聚合报表与删除")
    void shouldExecuteFullSkillCrudAndAnalyticsViaMybatis() {
        SkillDto created = resumeService.createSkill(new UpsertSkillRequest(
                "Database", "MyBatis 4.0", 91, "动态 SQL 与原生 GROUP BY 统计", 99
        ));
        assertThat(created.id()).isNotNull();
        assertThat(created.name()).isEqualTo("MyBatis 4.0");

        List<SkillDto> filtered = resumeService.listSkills("Database", 90);
        assertThat(filtered).extracting(SkillDto::id).contains(created.id());

        SkillDto updated = resumeService.updateSkill(created.id(), new UpsertSkillRequest(
                "Database", "MyBatis 4.0.1", 95, "手写 CAS 乐观锁与纯 SQL 掌控", 99
        ));
        assertThat(updated.proficiency()).isEqualTo(95);
        assertThat(resumeService.getSkillById(created.id()).name()).isEqualTo("MyBatis 4.0.1");

        ResumeAnalyticsDto analytics = resumeService.getAnalytics();
        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(5);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();

        resumeService.deleteSkill(created.id());
        assertThatThrownBy(() -> resumeService.getSkillById(created.id()))
                .isInstanceOf(BusinessException.class);
    }

    // =========================================================================
    // 【分区】四、档案更新后自动清除缓存的一致性验证
    // =========================================================================

    // 【注解】@Test：验证先读缓存、再修改档案后 `ResumeCacheManager` 会清掉旧缓存并返回最新内容。
    @Test
    // 【注解】@DisplayName：在测试报告中说明本用例验证写库后缓存清除一致性。
    @DisplayName("更新个人档案后应触发 ResumeCacheManager 清除旧缓存并返回最新内容")
    void shouldUpdateProfileAndEvictCache() {
        ProfileDto original = resumeService.getProfile();
        resumeService.getBundle();

        UpsertProfileRequest updateReq = new UpsertProfileRequest(
                original.fullName(),
                "Staff Full-Stack Engineer · Pure MyBatis Edition",
                original.bio(),
                original.location(),
                original.email(),
                original.githubUrl(),
                original.avatarModelUrl(),
                original.openToWork()
        );

        ProfileDto updated = resumeService.updateProfile(updateReq);
        assertThat(updated.headline()).isEqualTo("Staff Full-Stack Engineer · Pure MyBatis Edition");
        assertThat(resumeService.getBundle().profile().headline())
                .isEqualTo("Staff Full-Stack Engineer · Pure MyBatis Edition");

        // 还原初始档案数据，避免影响其他测试用例
        resumeService.updateProfile(new UpsertProfileRequest(
                original.fullName(),
                original.headline(),
                original.bio(),
                original.location(),
                original.email(),
                original.githubUrl(),
                original.avatarModelUrl(),
                original.openToWork()
        ));
    }
}
