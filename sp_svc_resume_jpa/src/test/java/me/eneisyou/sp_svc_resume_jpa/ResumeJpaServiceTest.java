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
 * 【文件定位】纯 Spring Data JPA 业务层全链路集成测试（sp_svc_resume_jpa/.../ResumeJpaServiceTest.java）
 * <p>
 * - 所属层级：测试金字塔第一层 —— Service 层业务集成测试（基于独立 H2 内存库 + Liquibase 完整迁移）。
 * - 【作用与原理】
 *   通过 {@code @SpringBootTest} 与 {@code @ActiveProfiles("test")} 启动完整 Spring 容器并连接独立 H2 内存库，
 *   依次验证：四张 JPA 表的聚合读取、项目作品 CRUD 与 {@code @Version} 乐观锁防并发覆盖、
 *   技能矩阵 JPQL 动态筛选与分类统计报表，以及档案更新后驱动 {@code ResumeCacheManager} 清除旧缓存的数据一致性。
 * - 【对比学习】
 *   本测试类覆盖的每一项业务场景，在 {@code sp_svc_resume_mybatis} 的 {@code ResumeMybatisServiceTest} 中都有一一对应的等价用例，
 *   用于验证两套持久层引擎的业务行为完全一致。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：加载完整应用上下文，将 4 个 JPA 仓储、`ResumeJpaService`、
//   `ResumeCacheManager`、`ResumeEventPublisher` 以及 `sp_lib_config` 的 `AuditAspect` 全部装配就绪。
@SpringBootTest
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：激活 `src/test/resources/application-test.yaml`，
//   使用带随机 UUID 的隔离 H2 内存库并保持 MESSAGING_PROVIDER=local 本地事件模式。
@ActiveProfiles("test")
class ResumeJpaServiceTest {

    // =========================================================================
    // 【分区】被测业务服务注入
    // =========================================================================

    // 【注解】@Autowired（来自 Spring Framework）：按类型把容器里被事务代理和审计切面包裹的 `ResumeJpaService` Bean 注入测试类字段。
    // 【依赖来源】`ResumeJpaService` 定义在 `sp_svc_resume_jpa/.../service/ResumeJpaService.java`，
    //   类上标注 `@Service`，由 `@SpringBootTest` 触发组件扫描并完成构造器注入（6 个底层依赖）后注册进测试容器。
    // 【规则级别】[工程规范] 生产代码推荐构造器注入，JUnit 5 测试类由测试框架无参实例化，允许直接使用字段 `@Autowired`。
    @Autowired
    private ResumeJpaService resumeService;

    // =========================================================================
    // 【分区】一、Liquibase dev 种子数据与四表聚合查询测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记这是一个独立运行的自动化测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在 Gradle 和 IDE 测试报告中显示中文测试说明。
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
    // 【分区】二、项目作品全套 JPA CRUD 与 @Version 乐观锁冲突拦截测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记验证项目创建、防重、乐观锁更新与冲突拦截以及删除完整流程的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：描述本用例的测试范围与预期行为。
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

        // 1. 新增项目，确认数据库自增主键回填以及技术栈 CSV 存取往返一致
        ProjectDto created = resumeService.createProject(createReq);
        assertThat(created.id()).isNotNull();
        assertThat(created.slug()).isEqualTo("jpa-sample-project");
        assertThat(created.techStack()).containsExactly("Java 25", "Spring Data JPA");

        // 2. 用相同 slug 重复创建，应被业务预检拦截并抛出 BusinessException
        assertThatThrownBy(() -> resumeService.createProject(createReq))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已存在");

        // 3. 携带初始版本号 0 更新应成功，同时 Hibernate @Version 自动把数据库版本递增为 1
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

        // 4. 模拟另一位编辑仍拿着过期旧版本号 0 提交，必须抛出状态码 409 的冲突异常阻止覆盖
        assertThatThrownBy(() -> resumeService.updateProject(created.id(), updateReq, 0L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo(409));

        // 5. 删除项目后再按 slug 查询，应抛出 404 BusinessException
        resumeService.deleteProject(created.id());
        assertThatThrownBy(() -> resumeService.getProjectBySlug("jpa-sample-project"))
                .isInstanceOf(BusinessException.class);
    }

    // =========================================================================
    // 【分区】三、技能矩阵纯 JPA CRUD、JPQL 动态筛选与 GROUP BY 聚合报表测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记验证纯 JPA 技能表增删改查、JPQL 动态条件查询与分类统计的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：描述本用例验证纯 JPA + JPQL 技能矩阵完整功能。
    @DisplayName("纯 JPA 技能全流程：应支持新增、JPQL 动态筛选、脏检查更新、GROUP BY 聚合报表与删除")
    void shouldExecuteFullSkillCrudAndJpqlAnalyticsViaJpa() {
        // 1. 新增技能并验证自增主键已由 JPA 返回
        SkillDto created = resumeService.createSkill(new UpsertSkillRequest(
                "Database", "Hibernate & Spring Data JPA", 93, "JPQL 动态查询与接口投影统计", 99
        ));
        assertThat(created.id()).isNotNull();
        assertThat(created.name()).isEqualTo("Hibernate & Spring Data JPA");

        // 2. 用 JPQL 动态条件筛选（同时传分类和最低熟练度），验证能准确命中刚新增的记录
        List<SkillDto> filtered = resumeService.listSkills("Database", 90);
        assertThat(filtered).extracting(SkillDto::id).contains(created.id());

        // 3. 更新技能条目，确认 Hibernate 脏检查已把新名称与熟练度写入数据库
        SkillDto updated = resumeService.updateSkill(created.id(), new UpsertSkillRequest(
                "Database", "Spring Data JPA 4", 96, "面向实体对象与 @Version 乐观锁", 99
        ));
        assertThat(updated.proficiency()).isEqualTo(96);
        assertThat(resumeService.getSkillById(created.id()).name()).isEqualTo("Spring Data JPA 4");

        // 4. 查询纯 JPQL GROUP BY 分类统计报表，核对技能总数、项目总数和分类明细
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();
        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(5);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();

        // 5. 删除技能后再按主键查询，应抛出 404 BusinessException
        resumeService.deleteSkill(created.id());
        assertThatThrownBy(() -> resumeService.getSkillById(created.id()))
                .isInstanceOf(BusinessException.class);
    }

    // =========================================================================
    // 【分区】四、写后清除声明式缓存一致性测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记验证更新个人档案后会触发 `ResumeCacheManager` 清空旧缓存的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：描述本用例验证档案修改与缓存清除联动生效。
    @DisplayName("更新个人档案后应触发 ResumeCacheManager 清除旧缓存并返回最新内容")
    void shouldUpdateProfileAndEvictCache() {
        ProfileDto original = resumeService.getProfile();
        // 先查一次完整简历包把旧档案写进缓存，确保后面的断言真正验证了缓存失效逻辑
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

        // 用例结束前还原初始种子档案，避免影响同测试类里的其他用例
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
