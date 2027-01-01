// 声明本测试类所属包，与测试引导类 ResumeMybatisTestApplication 位于同一根包下
package me.eneisyou.jaxp.svc_resume_mybatis;

// 引入跨模块契约命令对象（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.CreateProjectCommand;
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.UpdateProfileCommand;
// 引入不可变个人档案 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
// 引入不可变项目作品 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
// 引入不可变简历聚合统计报表 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
// 引入不可变完整简历聚合包 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 引入不可变技能条目 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillDto;
// 引入公共业务异常类（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java）
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
// 引入更新档案请求入参（同模块 dto/UpsertProfileRequest.java）
import me.eneisyou.jaxp.svc_resume_mybatis.dto.UpsertProfileRequest;
// 引入新增/更新项目请求入参（同模块 dto/UpsertProjectRequest.java）
import me.eneisyou.jaxp.svc_resume_mybatis.dto.UpsertProjectRequest;
// 引入新增/更新技能请求入参（同模块 dto/UpsertSkillRequest.java）
import me.eneisyou.jaxp.svc_resume_mybatis.dto.UpsertSkillRequest;
// 引入项目作品实体类（同模块 entity/ProjectEntity.java），用于校验底层 CAS 乐观锁 version 字段
import me.eneisyou.jaxp.svc_resume_mybatis.entity.ProjectEntity;
// 引入项目表 MyBatis Mapper 接口（同模块 mapper/ProjectMapper.java），用于直测模糊搜索 SQL
import me.eneisyou.jaxp.svc_resume_mybatis.mapper.ProjectMapper;
// 引入待测纯 MyBatis 简历核心业务服务（同模块 service/ResumeMybatisService.java）
import me.eneisyou.jaxp.svc_resume_mybatis.service.ResumeMybatisService;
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

// 静态引入 AssertJ 流式值断言入口
import static org.assertj.core.api.Assertions.assertThat;
// 静态引入 AssertJ 异常断言入口
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 【文件定位】纯 MyBatis 4.0.1 版 Service 业务层集成测试（{@code spring/svc_resume_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_mybatis/ResumeMybatisServiceTest.java}）
 *
 * - 所属层级：后端简历业务域模块（MyBatis 线） -&gt; PUT 阶段离线业务逻辑集成测试（零 Docker 容器，连接 H2 内存库）。
 * - 【作用与原理】
 *   启动完整纯 MyBatis Spring Boot 上下文，绕过 HTTP 层直接调用 {@link ResumeMybatisService} 与 {@link ProjectMapper}，依次验证：
 *   1. Liquibase 001/002/003 脚本初始化与 4 张表示例数据聚合加载；
 *   2. 项目新增自增主键回填、重复 {@code slug} 400 拦截、手写 CAS 乐观锁版本 0 -&gt; 1 递增、携带过期版本 0 触发 HTTP 409 冲突拦截、模糊搜索与删除；
 *   3. 技能主键回填新增、{@code <script><where><if>} 动态筛选、{@code <script><set>} 动态更新、原生 {@code GROUP BY} 聚合报表与删除；
 *   4. 个人档案修改后触发 {@code ResumeCacheManager#evictResumeBundle} 清空旧缓存，再次调用 {@code getBundle()} 立即返回最新内容。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_resume_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaServiceTest.java} 形成逐项对照，
 *   重点验证 {@link ProjectMapper#updateWithOptimisticLock} 手写 CAS 乐观锁与 JPA {@code @Version} 具有等价的并发防覆盖保护。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：
//   1. 作用与效果：加载完整纯 MyBatis 上下文，真实装配 4 个 Mapper 动态代理、`@Transactional` JDBC 事务代理、`ResumeCacheManager` 缓存代理和 `@AuditLog` 切面。
//   2. 等效替代：纯 Mockito 单元测试（`@ExtendWith(MockitoExtension.class)`）无法验证真实 SQL 语法、Liquibase 建表和缓存代理生效，因此此处必须启动完整上下文。
@SpringBootTest
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：启用 `spring/svc_resume_mybatis/vmodel/d_put/resources/application-test.yml`，接入独立随机 H2 内存库；
//   等效替代为 `@SpringBootTest(properties = "spring.profiles.active=test")`。
@ActiveProfiles("test")
class ResumeMybatisServiceTest {

    // 【注解】@Autowired（来自 Spring Framework）：注入受事务代理与 `@AuditLog` 切面包裹的 `ResumeMybatisService` 真实 Bean。
    @Autowired
    private ResumeMybatisService resumeService;

    // 【注解】@Autowired（来自 Spring Framework）：注入 `ProjectMapper` 动态代理，用于直接验证 `searchByKeyword` 模糊搜索 SQL。
    @Autowired
    private ProjectMapper projectMapper;

    // =========================================================================
    // 【分区】一、Liquibase 示例数据加载与 4 张表聚合查询验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 002 种子数据已正确落库且 4 个 MyBatis Mapper 能正确组装完整简历聚合包。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例验证四表种子数据加载。
    @DisplayName("应正确加载 Liquibase dev 种子数据并通过纯 MyBatis 装配四表聚合包")
    void shouldLoadSeededResumeBundle() {
        // 调用 Service 读取首屏完整简历数据包（首次未命中缓存时查询 4 张表并回填缓存）
        ResumeBundleDto bundle = resumeService.getBundle();

        // 断言个人档案非空且姓名与 `002-seed-dev-resume-data.yml` 种子数据一致
        assertThat(bundle.profile()).isNotNull();
        assertThat(bundle.profile().fullName()).isEqualTo("Eneisyou");
        // 断言至少加载出 3 条履历记录与 4 条技能记录
        assertThat(bundle.experiences()).hasSizeGreaterThanOrEqualTo(3);
        assertThat(bundle.skills()).hasSizeGreaterThanOrEqualTo(4);
        // 断言项目列表中包含核心种子项目标识
        assertThat(bundle.projects()).extracting(ProjectDto::slug)
                .contains("jaxp-monorepo", "digital-twin-engine");
    }

    // =========================================================================
    // 【分区】二、项目增删改查、模糊搜索与手写 CAS SQL 乐观锁冲突验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证项目新增回填主键、查重、手写 CAS 乐观锁版本递增、并发过期版本 409 拦截、模糊搜索与删除。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例覆盖项目全流程与手写 CAS 乐观锁。
    @DisplayName("纯 MyBatis 项目全流程：应支持创建、防重、手写 CAS 乐观锁递增与版本冲突拦截、搜索与删除")
    void shouldExecuteProjectCrudAndCasOptimisticLockViaMybatis() {
        // 构造新增项目测试入参（定义于同模块 dto/UpsertProjectRequest.java）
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

        // 1. 新增项目并验证 `@Options(useGeneratedKeys = true)` 已回填非空自增主键，技术栈列表已正确拼拆，初始版本号为 0
        ProjectDto created = resumeService.createProject(createReq);
        assertThat(created.id()).isNotNull();
        assertThat(created.slug()).isEqualTo("mybatis-cas-project");
        assertThat(created.techStack()).containsExactly("Java 25", "MyBatis 4.0.1");
        assertThat(resumeService.getProjectEntityById(created.id()).getVersion()).isEqualTo(0L);

        // 2. 用相同 `slug` 再次创建，断言被 `ProjectMapper#existsBySlug` 提前拦截并抛出带“已存在”提示的 BusinessException
        assertThatThrownBy(() -> resumeService.createProject(createReq))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已存在");

        // 3. 首次携带正确旧版本号 0L 执行手写 CAS 更新：受影响行数为 1，数据库版本号原子推进到 1L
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

        // 4. 模拟并发冲突：后到请求仍持有过期版本号 0L 发起更新，CAS SQL 返回 0 行，必须抛出业务码 409 的 BusinessException
        assertThatThrownBy(() -> resumeService.updateProject(created.id(), updateReq, 0L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo(409));

        // 5. 直接调用 ProjectMapper#searchByKeyword 验证大小写不敏感模糊搜索命中目标项目
        List<ProjectEntity> searchHits = projectMapper.searchByKeyword("mybatis cas");
        assertThat(searchHits).extracting(ProjectEntity::getSlug).contains("mybatis-cas-project");

        // 6. 按主键删除该项目，再按 slug 查询确认已不存在（抛出 404 BusinessException）
        resumeService.deleteProject(created.id());
        assertThatThrownBy(() -> resumeService.getProjectBySlug("mybatis-cas-project"))
                .isInstanceOf(BusinessException.class);
    }

    // =========================================================================
    // 【分区】三、技能动态 SQL 筛选、动态 <set> 更新与原生 GROUP BY 聚合报表验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证技能新增回填主键、`<where><if>` 动态筛选、`<set>` 动态更新、原生 `GROUP BY` 统计与删除。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例覆盖技能全流程与聚合统计。
    @DisplayName("纯 MyBatis 技能全流程：应支持主键回填新增、动态筛选、<set> 更新、GROUP BY 聚合报表与删除")
    void shouldExecuteFullSkillCrudAndAnalyticsViaMybatis() {
        // 1. 新增技能并验证自增主键已回填
        SkillDto created = resumeService.createSkill(new UpsertSkillRequest(
                "Database", "MyBatis 4.0", 91, "动态 SQL 与原生 GROUP BY 统计", 99
        ));
        assertThat(created.id()).isNotNull();
        assertThat(created.name()).isEqualTo("MyBatis 4.0");

        // 2. 用分类 "Database" 且熟练度 >= 90 进行动态条件筛选，确认能精确命中刚才新增的记录
        List<SkillDto> filtered = resumeService.listSkills("Database", 90);
        assertThat(filtered).extracting(SkillDto::id).contains(created.id());

        // 3. 执行动态 `<set>` 更新，将技能名与熟练度更新为 95 并二次查库核对
        SkillDto updated = resumeService.updateSkill(created.id(), new UpsertSkillRequest(
                "Database", "MyBatis 4.0.1", 95, "手写 CAS 乐观锁与纯 SQL 掌控", 99
        ));
        assertThat(updated.proficiency()).isEqualTo(95);
        assertThat(resumeService.getSkillById(created.id()).name()).isEqualTo("MyBatis 4.0.1");

        // 4. 调用原生 GROUP BY 聚合报表接口，断言总数（4 条种子 + 1 条新增 >= 5）与分类统计非空
        ResumeAnalyticsDto analytics = resumeService.getAnalytics();
        assertThat(analytics.totalSkills()).isGreaterThanOrEqualTo(5);
        assertThat(analytics.totalProjects()).isGreaterThanOrEqualTo(3);
        assertThat(analytics.categoryStats()).isNotEmpty();

        // 5. 删除测试技能并确认按主键再次查询抛出 404 BusinessException
        resumeService.deleteSkill(created.id());
        assertThatThrownBy(() -> resumeService.getSkillById(created.id()))
                .isInstanceOf(BusinessException.class);
    }

    // =========================================================================
    // 【分区】四、档案更新后自动清除缓存的一致性验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证先读取写入缓存、再修改个人档案后 `ResumeCacheManager#evictResumeBundle` 清掉旧缓存并返回最新内容。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例验证先写库再清缓存的一致性。
    @DisplayName("更新个人档案后应触发 ResumeCacheManager 清除旧缓存并返回最新内容")
    void shouldUpdateProfileAndEvictCache() {
        // 读取初始档案并调用一次 getBundle() 预热 `resumeBundle::default` 缓存条目
        ProfileDto original = resumeService.getProfile();
        resumeService.getBundle();

        // 构造修改 headline 后的更新请求对象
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

        // 执行更新并验证返回值和随后重新调用 getBundle() 拿到的都是最新标题（证明旧缓存已被清除）
        ProfileDto updated = resumeService.updateProfile(updateReq);
        assertThat(updated.headline()).isEqualTo("Staff Full-Stack Engineer · Pure MyBatis Edition");
        assertThat(resumeService.getBundle().profile().headline())
                .isEqualTo("Staff Full-Stack Engineer · Pure MyBatis Edition");

        // 还原初始档案数据，确保同上下文后续测试用例读取到的种子数据不被污染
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

    // 【注解】@Test（来自 JUnit 5）：覆盖项目与技能的 404、slug 冲突、默认版本号更新、空技术栈及进程内契约方法分支。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例补齐异常路径与模块契约分支覆盖。
    @DisplayName("纯 MyBatis 简历服务应覆盖 404、slug 冲突、空 techStack/category 与 ResumeModuleApi 重载分支")
    void shouldCoverResumeMybatisEdgeAndContractBranches() {
        // 1. 不存在主键的项目与技能读写/删除均应抛出 404 BusinessException
        UpsertProjectRequest sampleProject = new UpsertProjectRequest(
                "edge-mybatis-a", "Edge A", null, "后端", "摘要", "正文",
                null, null, null, null, false, 80
        );
        UpsertSkillRequest sampleSkill = new UpsertSkillRequest("Backend", "Edge Skill", 80, "说明", 80);
        assertThatThrownBy(() -> resumeService.getProjectEntityById(999999L))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> resumeService.updateProject(999999L, sampleProject, null))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> resumeService.deleteProject(999999L))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> resumeService.updateSkill(999999L, sampleSkill))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> resumeService.deleteSkill(999999L))
                .isInstanceOf(BusinessException.class);

        // 2. 通过 ResumeModuleApi 契约重载创建项目 A（techStack 为 null），再创建项目 B 验证空技术栈分支与 listProjects()
        ProjectDto createdA = resumeService.createProject(new CreateProjectCommand(
                "edge-mybatis-a", "Edge A", null, "后端", "摘要 A", "正文 A",
                null, null, null, null, false, 80
        ));
        ProjectDto createdB = resumeService.createProject(new UpsertProjectRequest(
                "edge-mybatis-b", "Edge B", null, "后端", "摘要 B", "正文 B",
                null, List.of("Java"), null, null, false, 81
        ));
        // 断言 null 技术栈被安全归一化为空列表，且两个新项目都能在列表查询中查到
        assertThat(createdA.techStack()).isEmpty();
        assertThat(resumeService.listProjects()).extracting(ProjectDto::slug)
                .contains("edge-mybatis-a", "edge-mybatis-b");

        // 3. 将项目 B 的 slug 改为已占用的项目 A slug，断言提前拦截抛出 400 BusinessException
        assertThatThrownBy(() -> resumeService.updateProject(createdB.id(), sampleProject, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已存在");

        // 4. 不传 expectedVersion（null）更新项目 A，断言自动按库内当前版本执行 CAS 更新成功
        ProjectDto updatedA = resumeService.updateProject(
                createdA.id(),
                new UpsertProjectRequest("edge-mybatis-a", "Edge A2", null, "后端", "摘要 A2", "正文 A2",
                        null, List.of("Spring"), null, null, false, 80),
                null
        );
        assertThat(updatedA.title()).isEqualTo("Edge A2");

        // 5. 传入纯空白 category 与 null minProficiency 查询技能，断言动态 SQL 放行全量技能
        assertThat(resumeService.listSkills("   ", null)).isNotEmpty();

        // 6. 验证 ResumeModuleApi#updateProfile(UpdateProfileCommand) 重载方法并还原原档案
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

        // 7. 清理本用例创建的两个临时项目，确保种子数据整洁
        resumeService.deleteProject(createdA.id());
        resumeService.deleteProject(createdB.id());
    }
}
