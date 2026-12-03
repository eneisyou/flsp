package me.eneisyou.sp_svc_resume_jpa;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertProfileRequest;
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertProjectRequest;
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertSkillRequest;
import me.eneisyou.sp_svc_resume_jpa.service.ResumeJpaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 【L1 文件定位】测试金字塔第一层 —— 纯 Spring Data JPA 业务闭环测试（Service 层全链路验证）
 * <p>
 * - 测试范围：激活 {@code test} 配置文件连接独立 H2 内存库并执行 Liquibase 001/002/003 脚本，
 *   一口气验证四张表的纯 JPA 聚合读取、项目作品 CRUD 与乐观锁冲突拦截、技能矩阵 JPQL 动态筛选与分类聚合报表，
 *   以及档案更新后驱动 {@code ResumeCacheManager} 清除旧缓存的数据一致性。
 * - 控制变量对照：本测试类验证的每一项业务场景，都在 {@code sp_svc_resume_mybatis} 的 {@code ResumeMybatisServiceTest} 中有 1:1 等价用例。
 */
// 【注解】@SpringBootTest：启动完整的 Spring Boot 应用上下文，将全部 4 个 JPA 仓储、业务服务、声明式缓存管理器与 @AuditLog 审计切面一次性装配就绪。
@SpringBootTest
// 【注解】@ActiveProfiles：指定激活 src/test/resources/application-test.yaml，把数据库切换成带随机名称的 H2 内存库并关闭 RabbitMQ 广播。
@ActiveProfiles("test")
class ResumeJpaServiceTest {

    // =========================================================================
    // 【L2 被测业务服务注入】
    // =========================================================================

    // 【注解】@Autowired：在 JUnit 5 测试类中注入由 Spring 事务与审计代理包裹的 ResumeJpaService 实例（测试类由框架无参构造，允许使用字段注入）。
    @Autowired
    private ResumeJpaService resumeService;

    // =========================================================================
    // 【L2 分区一：Liquibase dev 种子数据与四表聚合查询验证】
    // =========================================================================

    // 【注解】@Test：标记本方法为一个由 JUnit 5 测试引擎独立调度执行的自动化测试用例。
    @Test
    // 【注解】@DisplayName：在 Gradle 与 IDE 测试报告中展示清晰的中文业务测试说明，方便快速定位验证目标。
    @DisplayName("应正确加载 Liquibase dev 种子数据并通过纯 JPA 装配四表聚合包")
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
    // 【L2 分区二：项目作品全套 JPA CRUD 与 @Version 乐观锁冲突防线验证】
    // =========================================================================

    // 【注解】@Test：标记本方法用于验证项目新增、重复 slug 拦截、乐观锁更新与冲突拦截以及删除闭环。
    @Test
    // 【注解】@DisplayName：声明本用例验证纯 JPA 项目作品全生命周期和乐观锁并发保护。
    @DisplayName("纯 JPA 项目全流程：应支持创建、防重、乐观锁更新/冲突拦截与删除")
    void shouldExecuteFullProjectCrudAndOptimisticLockViaJpa() {
        UpsertProjectRequest createReq = new UpsertProjectRequest(
                "jpa-sample-project",
                "JPA 示例项目",
                "Spring Boot 4 纯 JPA 闭环验证",
                "后端",
                "用于验证纯 JPA 创建、乐观锁更新与删除闭环",
                "完整项目描述",
                null,
                List.of("Java 25", "Spring Data JPA"),
                "https://github.com/eneisyou/test",
                null,
                true,
                99
        );

        // 1) 创建项目并确认自增主键生成以及技术栈 CSV 编解码往返一致
        ProjectDto created = resumeService.createProject(createReq);
        assertThat(created.id()).isNotNull();
        assertThat(created.slug()).isEqualTo("jpa-sample-project");
        assertThat(created.techStack()).containsExactly("Java 25", "Spring Data JPA");

        // 2) 使用相同 slug 再次创建，应被业务预检拦截并抛出 400 BusinessException
        assertThatThrownBy(() -> resumeService.createProject(createReq))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已存在");

        // 3) 携带初始版本号 0 执行更新应成功，同时 Hibernate @Version 将数据库版本号推进至 1
        UpsertProjectRequest updateReq = new UpsertProjectRequest(
                "jpa-sample-project",
                "JPA 示例项目（已更新）",
                "版本号已递增至 1",
                "后端",
                "验证乐观锁正常提交",
                "更新后的完整描述",
                null,
                List.of("Java 25", "Hibernate"),
                "https://github.com/eneisyou/test",
                null,
                true,
                99
        );
        ProjectDto updated = resumeService.updateProject(created.id(), updateReq, 0L);
        assertThat(updated.title()).isEqualTo("JPA 示例项目（已更新）");

        // 4) 模拟另一名管理员仍拿着过期的旧版本号 0 提交修改，必须触发 409 乐观锁冲突阻止覆盖
        assertThatThrownBy(() -> resumeService.updateProject(created.id(), updateReq, 0L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo(409));

        // 5) 删除项目后再次按 slug 查询应抛出 404 BusinessException
        resumeService.deleteProject(created.id());
        assertThatThrownBy(() -> resumeService.getProjectBySlug("jpa-sample-project"))
                .isInstanceOf(BusinessException.class);
    }

    // =========================================================================
    // 【L2 分区三：技能矩阵纯 JPA CRUD、JPQL 动态条件过滤与 GROUP BY 聚合报表验证】
    // =========================================================================

    // 【注解】@Test：标记本方法用于验证纯 JPA 技能表增删改查、JPQL 动态条件检索与分类统计报表。
    @Test
    // 【注解】@DisplayName：声明本用例验证纯 JPA + JPQL 技能矩阵完整能力。
    @DisplayName("纯 JPA 技能全流程：应支持新增、JPQL 动态筛选、脏检查更新、GROUP BY 聚合报表与删除")
    void shouldExecuteFullSkillCrudAndJpqlAnalyticsViaJpa() {
        // 1) 新增技能并验证自增主键已由 JPA 返回
        SkillDto created = resumeService.createSkill(new UpsertSkillRequest(
                "Database", "Hibernate & Spring Data JPA", 93, "JPQL 动态查询与接口投影统计", 99
        ));
        assertThat(created.id()).isNotNull();
        assertThat(created.name()).isEqualTo("Hibernate & Spring Data JPA");

        // 2) 使用 JPQL 动态条件筛选（同时传分类与最低熟练度）验证能精准命中刚新增的记录
        List<SkillDto> filtered = resumeService.listSkills("Database", 90);
        assertThat(filtered).extracting(SkillDto::id).contains(created.id());

        // 3) 修改技能条目并核对更新后的熟练度与名称已持久化
        SkillDto updated = resumeService.updateSkill(created.id(), new UpsertSkillRequest(
                "Database", "Spring Data JPA 4", 96, "面向实体对象与 @Version 乐观锁", 99
        ));
        assertThat(updated.proficiency()).isEqualTo(96);
        assertThat(resumeService.getSkillById(created.id()).name()).isEqualTo("Spring Data JPA 4");

        // 4) 查询纯 JPQL GROUP BY 分类聚合报表并核对技能总数、项目总数与分类明细
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();
        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(5);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();

        // 5) 删除技能后再次查询应抛出 404 业务异常
        resumeService.deleteSkill(created.id());
        assertThatThrownBy(() -> resumeService.getSkillById(created.id()))
                .isInstanceOf(BusinessException.class);
    }

    // =========================================================================
    // 【L2 分区四：写后清除声明式缓存一致性验证】
    // =========================================================================

    // 【注解】@Test：标记本方法用于验证修改个人档案后会触发 ResumeCacheManager 清除整包缓存。
    @Test
    // 【注解】@DisplayName：声明本用例验证个人档案更新与缓存清除联动生效。
    @DisplayName("更新个人档案后应触发 ResumeCacheManager 清除旧缓存并返回最新内容")
    void shouldUpdateProfileAndEvictCache() {
        ProfileDto original = resumeService.getProfile();
        // 先调用一次聚合查询把旧档案放进缓存，确保后续断言真正测到了缓存清除效果
        resumeService.getBundle();

        UpsertProfileRequest updateReq = new UpsertProfileRequest(
                original.fullName(),
                "Staff Full-Stack Engineer · Pure JPA Edition",
                original.bio(),
                original.location(),
                original.email(),
                original.githubUrl(),
                original.avatarModelUrl(),
                original.openToWork()
        );

        ProfileDto updated = resumeService.updateProfile(updateReq);
        assertThat(updated.headline()).isEqualTo("Staff Full-Stack Engineer · Pure JPA Edition");
        assertThat(resumeService.getBundle().profile().headline())
                .isEqualTo("Staff Full-Stack Engineer · Pure JPA Edition");

        // 测试收尾时还原种子档案，防止污染同测试类里的其他用例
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
