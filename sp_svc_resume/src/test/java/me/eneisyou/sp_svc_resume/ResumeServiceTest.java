package me.eneisyou.sp_svc_resume;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.sp_svc_resume.dto.UpsertProfileRequest;
import me.eneisyou.sp_svc_resume.dto.UpsertProjectRequest;
import me.eneisyou.sp_svc_resume.dto.UpsertSkillRequest;
import me.eneisyou.sp_svc_resume.service.ResumeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 【L1 文件定位】Service 业务闭环测试（同场验证 JPA 项目 CRUD + MyBatis 技能 CRUD + 缓存失效 + 聚合报表）
 * <p>
 * - 运行模式：激活 {@code test} Profile，使用内存 H2（PostgreSQL 兼容模式）+ 完整 Liquibase 001/002/003 变更集，
 *   无需外部 Docker 即可验证整条业务 Service -> CacheManager -> JPA/MyBatis 链路。
 */
// 【注解】@SpringBootTest：启动完整 Spring Boot 业务上下文，同时装配 JPA 仓储、MyBatis SkillMapper、ResumeCacheManager 与 @AuditLog 切面。
// 【性质】[Service 层全链路集成测试规范]
@SpringBootTest
// 【注解】@ActiveProfiles：激活 `src/test/resources/application-test.yaml`，无缝切换 H2（PostgreSQL 模式）+ Liquibase 并关闭外部 MQ。
@ActiveProfiles("test")
class ResumeServiceTest {

    // =========================================================================
    // 【L2 被测业务服务注入】
    // =========================================================================

    // 【注解】@Autowired：注入受 Spring 事务与审计代理包裹的 ResumeService 实例。
    @Autowired
    private ResumeService resumeService;

    // =========================================================================
    // 【L2 分区一：种子数据聚合加载验证（JPA + MyBatis 联合读取）】
    // =========================================================================

    // 【注解】@Test：JUnit 5 测试用例标记注解。
    @Test
    // 【注解】@DisplayName：声明本用例验证 Liquibase 002 dev 种子数据与四表聚合包加载。
    @DisplayName("应正确加载 Liquibase dev 种子数据（含 JPA 三表 + MyBatis 技能表）")
    void shouldLoadSeededResumeBundle() {
        // Act：首次调用走回源查询并写入 simple 缓存
        ResumeBundleDto bundle = resumeService.getBundle();

        // Assert：核对档案、履历、技能（MyBatis）与精选项目（JPA）四部分均完整就绪
        assertThat(bundle.profile()).isNotNull();
        assertThat(bundle.profile().fullName()).isEqualTo("Eneisyou");
        assertThat(bundle.experiences()).hasSizeGreaterThanOrEqualTo(3);
        assertThat(bundle.skills()).hasSizeGreaterThanOrEqualTo(4);
        assertThat(bundle.projects()).extracting(ProjectDto::slug)
                .contains("flsp-monorepo", "digital-twin-engine");
    }

    // =========================================================================
    // 【L2 分区二：双持久层对照全套 CRUD 闭环（JPA vs MyBatis）】
    // =========================================================================

    // 【注解】@Test：标记 JPA 项目完整 CRUD 与唯一约束拦截用例
    @Test
    // 【注解】@DisplayName：描述 JPA 创建、查询、防重与删除闭环
    @DisplayName("JPA 独立全流程：应支持创建、查询、拦截重复 slug 并删除项目作品")
    void shouldCreateAndDeleteProjectViaJpa() {
        UpsertProjectRequest request = new UpsertProjectRequest(
                "test-sample-project",
                "测试示例项目",
                "Spring Boot 4 JPA 闭环验证",
                "后端",
                "用于验证 JPA 创建、查询与删除闭环",
                "完整项目描述",
                null,
                List.of("Java 25", "Spring Boot 4"),
                "https://github.com/eneisyou/test",
                null,
                true,
                99
        );

        // 1) 创建并验证主键回填及 techStack CSV 编解码往返一致
        ProjectDto created = resumeService.createProject(request);
        assertThat(created.id()).isNotNull();
        assertThat(created.slug()).isEqualTo("test-sample-project");
        assertThat(created.techStack()).containsExactly("Java 25", "Spring Boot 4");

        // 2) 验证唯一 slug 冲突被业务层 existsBySlug 预检拦截并抛出 BusinessException
        assertThatThrownBy(() -> resumeService.createProject(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已存在");

        // 3) 按 slug 查询验证落库可读
        ProjectDto fetched = resumeService.getProjectBySlug("test-sample-project");
        assertThat(fetched.title()).isEqualTo("测试示例项目");

        // 4) 删除并验证再次查询抛出 404 BusinessException
        resumeService.deleteProject(created.id());
        assertThatThrownBy(() -> resumeService.getProjectBySlug("test-sample-project"))
                .isInstanceOf(BusinessException.class);
    }

    // 【注解】@Test：标记 MyBatis 技能完整 CRUD、动态 SQL 与聚合报表闭环用例
    @Test
    // 【注解】@DisplayName：描述 MyBatis 新增主键回填、动态筛选、更新、报表与删除闭环
    @DisplayName("MyBatis 独立全流程：应支持技能新增（主键回填）、动态筛选、更新、聚合报表与删除")
    void shouldExecuteFullSkillCrudAndAnalyticsViaMyBatis() {
        // 1. 新增（验证 @Insert + @Options 主键回填）
        SkillDto created = resumeService.createSkill(new UpsertSkillRequest(
                "Database", "MyBatis 4.0", 91, "动态 SQL 与报表统计", 99
        ));
        assertThat(created.id()).isNotNull();
        assertThat(created.name()).isEqualTo("MyBatis 4.0");

        // 2. 动态条件筛选（验证 <script><where><if>）
        List<SkillDto> filtered = resumeService.listSkills("Database", 90);
        assertThat(filtered).extracting(SkillDto::id).contains(created.id());

        // 3. 动态选择性更新（验证 <script><set>）
        SkillDto updated = resumeService.updateSkill(created.id(), new UpsertSkillRequest(
                "Database", "MyBatis 4.0.1", 95, "与 JPA 同事务混用", 99
        ));
        assertThat(updated.proficiency()).isEqualTo(95);
        assertThat(resumeService.getSkillById(created.id()).name()).isEqualTo("MyBatis 4.0.1");

        // 4. 聚合统计报表（验证 MyBatis GROUP BY + JPA count 联合）
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();
        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(5);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();

        // 5. 删除并验证 404
        resumeService.deleteSkill(created.id());
        assertThatThrownBy(() -> resumeService.getSkillById(created.id()))
                .isInstanceOf(BusinessException.class);
    }

    // =========================================================================
    // 【L2 分区三：Cache-Aside 写后缓存失效一致性验证】
    // =========================================================================

    // 【注解】@Test：标记更新个人档案后驱动 ResumeCacheManager#evictResumeBundle 生效的用例
    @Test
    // 【注解】@DisplayName：说明本用例验证更新档案后整包缓存失效并返回最新数据
    @DisplayName("更新个人档案后应触发 ResumeCacheManager 缓存失效并返回最新数据")
    void shouldUpdateProfileAndEvictCache() {
        // Arrange：先读取初始档案备份，供测试结束还原现场
        ProfileDto original = resumeService.getProfile();
        UpsertProfileRequest updateReq = new UpsertProfileRequest(
                original.fullName(),
                "Staff Full-Stack Engineer · Java 25 & Flutter",
                original.bio(),
                original.location(),
                original.email(),
                original.githubUrl(),
                original.avatarModelUrl(),
                original.openToWork()
        );

        // Act & Assert：更新档案并验证此前已缓存的 getBundle() 确实被 evict，能够读到更新后的 headline
        ProfileDto updated = resumeService.updateProfile(updateReq);
        assertThat(updated.headline()).isEqualTo("Staff Full-Stack Engineer · Java 25 & Flutter");
        assertThat(resumeService.getBundle().profile().headline())
                .isEqualTo("Staff Full-Stack Engineer · Java 25 & Flutter");

        // Teardown：恢复初始种子数据避免影响其他用例断言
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
