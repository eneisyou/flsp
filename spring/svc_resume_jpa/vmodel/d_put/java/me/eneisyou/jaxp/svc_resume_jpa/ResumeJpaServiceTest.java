// 声明本测试类所属包，与测试引导类 ResumeJpaTestApplication 处于同一根包下
package me.eneisyou.jaxp.svc_resume_jpa;

// 引入跨模块契约命令对象（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.CreateProjectCommand;
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.UpdateProfileCommand;
// 引入公共不可变个人档案 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
// 引入公共不可变项目作品 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
// 引入公共不可变简历统计报表 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
// 引入公共不可变完整简历聚合包 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 引入公共不可变技能条目 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillDto;
// 引入公共业务异常类（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java）
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
// 引入更新个人档案请求入参（同模块 dto/UpsertProfileRequest.java）
import me.eneisyou.jaxp.svc_resume_jpa.dto.UpsertProfileRequest;
// 引入新增/更新项目请求入参（同模块 dto/UpsertProjectRequest.java）
import me.eneisyou.jaxp.svc_resume_jpa.dto.UpsertProjectRequest;
// 引入新增/更新技能请求入参（同模块 dto/UpsertSkillRequest.java）
import me.eneisyou.jaxp.svc_resume_jpa.dto.UpsertSkillRequest;
// 引入待测纯 JPA 简历核心业务服务（同模块 service/ResumeJpaService.java）
import me.eneisyou.jaxp.svc_resume_jpa.service.ResumeJpaService;
// 引入 JUnit 5 中文可读用例名注解
import org.junit.jupiter.api.DisplayName;
// 引入 JUnit 5 测试方法标记注解
import org.junit.jupiter.api.Test;
// 引入 Spring 依赖注入注解
import org.springframework.beans.factory.annotation.Autowired;
// 引入 Spring Boot 完整应用上下文测试启动注解
import org.springframework.boot.test.context.SpringBootTest;
// 引入 Spring Test Profile 激活注解
import org.springframework.test.context.ActiveProfiles;

// 引入 JDK List 集合接口
import java.util.List;

// 静态引入 AssertJ 流式值断言与异常断言入口
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 【文件定位】纯 Spring Data JPA 业务层集成测试（{@code spring/svc_resume_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaServiceTest.java}）
 *
 * - 所属层级：后端简历业务域模块（JPA 线） -&gt; PUT 阶段离线 Service 层业务集成测试（零 Docker 容器，连接随机 H2 内存库）。
 * - 【作用与原理】
 *   启动完整纯 JPA Spring Boot 上下文（装配 4 个 JPA Repository、{@code ResumeJpaService}、{@code ResumeCacheManager}、
 *   进程内 {@code ApplicationEventPublisher} 与 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java}），
 *   依次验证：四张表示例数据加载、项目 CRUD 与 {@code @Version} 乐观锁冲突拦截、技能 JPQL 动态筛选与聚合报表、以及写后清缓存一致性。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_resume_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_mybatis/ResumeMybatisServiceTest.java}
 *   覆盖完全对称的 4 组业务场景，保证双持久层核心业务规则完全一致。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：启动完整纯 JPA 上下文，验证事务代理、Hibernate 脏检查、缓存代理与 `AuditAspect` 真实联动；
//   等效替代（纯 Mockito 单元测试）无法验证真实 Hibernate 乐观锁与 Liquibase 迁移。
@SpringBootTest
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：启用 `spring/svc_resume_jpa/vmodel/d_put/resources/application-test.yml`，
//   使用带 `${random.uuid}` 的独立 H2 内存库并保持 `messaging.provider: local`。
@ActiveProfiles("test")
class ResumeJpaServiceTest {

    // =========================================================================
    // 【分区】被测业务服务注入
    // =========================================================================

    // 【注解】@Autowired（来自 Spring Framework）：按类型注入被 `@Transactional` 与 `AuditAspect` 代理包裹的 `ResumeJpaService` Bean。
    // 【规则级别】《工程规范》 生产代码应使用构造器注入；JUnit 5 测试类由测试引擎无参实例化，允许字段 `@Autowired`。
    @Autowired
    private ResumeJpaService resumeService;

    // =========================================================================
    // 【分区】一、Liquibase dev 种子数据与四表聚合查询验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 002 种子数据已正确落库且 4 个 JPA 仓储能正确组装完整简历聚合包。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例验证四表聚合数据加载。
    @DisplayName("应正确加载 Liquibase dev 种子数据并通过纯 JPA 装配四表聚合包")
    void shouldLoadSeededResumeBundle() {
        // 调用 Service 获取完整简历数据包（首次未命中缓存时查 4 张表并回填缓存）
        ResumeBundleDto bundle = resumeService.getBundle();

        // 断言档案、履历、技能与核心种子项目均正确加载
        assertThat(bundle.profile()).isNotNull();
        assertThat(bundle.profile().fullName()).isEqualTo("Eneisyou");
        assertThat(bundle.experiences()).hasSizeGreaterThanOrEqualTo(3);
        assertThat(bundle.skills()).hasSizeGreaterThanOrEqualTo(4);
        assertThat(bundle.projects()).extracting(ProjectDto::slug)
                .contains("jaxp-monorepo", "digital-twin-engine");
    }

    // =========================================================================
    // 【分区】二、项目作品全套 JPA CRUD 与 @Version 乐观锁冲突拦截验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证项目新增、重复 `slug` 拦截、`@Version` 正常递增、过期版本 409 拦截与删除全流程。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例覆盖纯 JPA 项目 CRUD 与乐观锁保护。
    @DisplayName("纯 JPA 项目全流程：应支持创建、防重、乐观锁更新/冲突拦截与删除")
    void shouldExecuteFullProjectCrudAndOptimisticLockViaJpa() {
        // 构造新增项目测试入参（定义于同模块 dto/UpsertProjectRequest.java）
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

        // 1. 新增项目并验证数据库自增主键回填以及技术栈 CSV 存取往返无损
        ProjectDto created = resumeService.createProject(createReq);
        assertThat(created.id()).isNotNull();
        assertThat(created.slug()).isEqualTo("jpa-sample-project");
        assertThat(created.techStack()).containsExactly("Java 25", "Spring Data JPA");

        // 2. 用相同 slug 再次创建，断言被 `existsBySlug` 提前拦截抛出带“已存在”提示的 BusinessException
        assertThatThrownBy(() -> resumeService.createProject(createReq))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已存在");

        // 3. 携带初始版本号 0L 执行更新：校验通过后 `saveAndFlush` 触发 Hibernate `@Version` 自动把数据库版本推进至 1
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

        // 4. 模拟并发冲突：后到请求仍携带过期版本号 0L 提交，必须抛出状态码 409 的 BusinessException 阻止覆盖
        assertThatThrownBy(() -> resumeService.updateProject(created.id(), updateReq, 0L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo(409));

        // 5. 删除项目后再次按 slug 查询，断言抛出 404 BusinessException
        resumeService.deleteProject(created.id());
        assertThatThrownBy(() -> resumeService.getProjectBySlug("jpa-sample-project"))
                .isInstanceOf(BusinessException.class);
    }

    // =========================================================================
    // 【分区】三、技能条目纯 JPA CRUD、JPQL 动态筛选与 GROUP BY 聚合报表验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证技能新增、JPQL 动态条件筛选、脏检查更新、GROUP BY 聚合统计与删除全流程。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例覆盖纯 JPA + JPQL 技能矩阵全部功能。
    @DisplayName("纯 JPA 技能全流程：应支持新增、JPQL 动态筛选、脏检查更新、GROUP BY 聚合报表与删除")
    void shouldExecuteFullSkillCrudAndJpqlAnalyticsViaJpa() {
        // 1. 新增技能并确认自增主键回填成功
        SkillDto created = resumeService.createSkill(new UpsertSkillRequest(
                "Database", "Hibernate & Spring Data JPA", 93, "JPQL 动态查询与接口投影统计", 99
        ));
        assertThat(created.id()).isNotNull();
        assertThat(created.name()).isEqualTo("Hibernate & Spring Data JPA");

        // 2. 用分类 "Database" 与最低熟练度 90 执行 JPQL 动态筛选，确认命中新记录
        List<SkillDto> filtered = resumeService.listSkills("Database", 90);
        assertThat(filtered).extracting(SkillDto::id).contains(created.id());

        // 3. 更新技能并验证 Hibernate 脏检查已把最新熟练度和名称持久化
        SkillDto updated = resumeService.updateSkill(created.id(), new UpsertSkillRequest(
                "Database", "Spring Data JPA 4", 96, "面向实体对象与 @Version 乐观锁", 99
        ));
        assertThat(updated.proficiency()).isEqualTo(96);
        assertThat(resumeService.getSkillById(created.id()).name()).isEqualTo("Spring Data JPA 4");

        // 4. 调用 JPQL GROUP BY 聚合报表，断言总数（4 条种子 + 1 条新增 >= 5）和分类统计非空
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();
        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(5);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();

        // 5. 删除技能后再按主键查询，断言抛出 404 BusinessException
        resumeService.deleteSkill(created.id());
        assertThatThrownBy(() -> resumeService.getSkillById(created.id()))
                .isInstanceOf(BusinessException.class);
    }

    // =========================================================================
    // 【分区】四、写后清除声明式缓存一致性验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证更新个人档案后 `ResumeCacheManager#evictResumeBundle` 清空旧缓存并返回最新内容。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证档案修改与缓存清除联动生效。
    @DisplayName("更新个人档案后应触发 ResumeCacheManager 清除旧缓存并返回最新内容")
    void shouldUpdateProfileAndEvictCache() {
        // 读取原始档案并调用一次 getBundle() 预热 `resumeBundle::default` 缓存
        ProfileDto original = resumeService.getProfile();
        resumeService.getBundle();

        // 构造修改 headline 后的更新请求对象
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

        // 更新档案并断言随后调用 getBundle() 立刻读到新标题（证明旧缓存已被清除）
        ProfileDto updated = resumeService.updateProfile(updateReq);
        assertThat(updated.headline()).isEqualTo("Staff Full-Stack Engineer · Pure JPA Edition");
        assertThat(resumeService.getBundle().profile().headline())
                .isEqualTo("Staff Full-Stack Engineer · Pure JPA Edition");

        // 还原初始种子档案，避免影响同上下文其他测试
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

    // =========================================================================
    // 【分区】五、异常分支、空入参归一化与 ResumeModuleApi 跨模块契约重载验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：覆盖项目与技能的 404、slug 冲突、默认版本更新、空技术栈及进程内契约重载分支。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例补齐异常路径与模块契约分支覆盖。
    @DisplayName("纯 JPA 简历服务应覆盖 404、slug 冲突、空 techStack/category 与 ResumeModuleApi 重载分支")
    void shouldCoverResumeJpaEdgeAndContractBranches() {
        // 1. 不存在主键的项目与技能修改/删除均应抛出 404 BusinessException
        UpsertProjectRequest sampleProject = new UpsertProjectRequest(
                "edge-jpa-a", "Edge A", null, "后端", "摘要", "正文",
                null, null, null, null, false, 80
        );
        UpsertSkillRequest sampleSkill = new UpsertSkillRequest("Backend", "Edge Skill", 80, "说明", 80);
        assertThatThrownBy(() -> resumeService.updateProject(999999L, sampleProject, null))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> resumeService.deleteProject(999999L))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> resumeService.updateSkill(999999L, sampleSkill))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> resumeService.deleteSkill(999999L))
                .isInstanceOf(BusinessException.class);

        // 2. 通过 ResumeModuleApi 契约重载创建项目 A（techStack 为 null）并创建项目 B
        ProjectDto createdA = resumeService.createProject(new CreateProjectCommand(
                "edge-jpa-a", "Edge A", null, "后端", "摘要 A", "正文 A",
                null, null, null, null, false, 80
        ));
        ProjectDto createdB = resumeService.createProject(new UpsertProjectRequest(
                "edge-jpa-b", "Edge B", null, "后端", "摘要 B", "正文 B",
                null, List.of("Java"), null, null, false, 81
        ));
        // 断言 null 技术栈被安全归一化为空列表，且两个新项目均出现在查询列表中
        assertThat(createdA.techStack()).isEmpty();
        assertThat(resumeService.listProjects()).extracting(ProjectDto::slug)
                .contains("edge-jpa-a", "edge-jpa-b");

        // 3. 将项目 B 的 slug 改为项目 A 已占用的 slug，断言提前拦截抛出 400 BusinessException
        assertThatThrownBy(() -> resumeService.updateProject(createdB.id(), sampleProject, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已存在");

        // 4. 不传 expectedVersion（null）更新项目 A，断言仅依赖 Hibernate @Version 正常提交
        ProjectDto updatedA = resumeService.updateProject(
                createdA.id(),
                new UpsertProjectRequest("edge-jpa-a", "Edge A2", null, "后端", "摘要 A2", "正文 A2",
                        null, List.of("JPA"), null, null, false, 80),
                null
        );
        assertThat(updatedA.title()).isEqualTo("Edge A2");

        // 5. 传入纯空白 category 与 null minProficiency 查询技能，断言 JPQL 条件放行全量技能
        assertThat(resumeService.listSkills("   ", null)).isNotEmpty();

        // 6. 验证 ResumeModuleApi#updateProfile(UpdateProfileCommand) 重载方法并还原初始档案
        ProfileDto original = resumeService.getProfile();
        ProfileDto changed = resumeService.updateProfile(new UpdateProfileCommand(
                original.fullName(), "Contract Updated Headline", original.bio(),
                original.location(), original.email(), original.githubUrl(),
                original.avatarModelUrl(), original.openToWork()
        ));
        // 断言通过跨模块命令对象更新成功
        assertThat(changed.headline()).isEqualTo("Contract Updated Headline");
        // 立刻还原原始种子档案，避免影响同上下文后续测试
        resumeService.updateProfile(new UpsertProfileRequest(
                original.fullName(), original.headline(), original.bio(),
                original.location(), original.email(), original.githubUrl(),
                original.avatarModelUrl(), original.openToWork()
        ));

        // 7. 清理本用例创建的临时项目
        resumeService.deleteProject(createdA.id());
        resumeService.deleteProject(createdB.id());
    }
}
