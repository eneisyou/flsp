// 声明本切片测试类所属包，与测试引导类 ResumeJpaTestApplication 处于同一根包下
package me.eneisyou.jaxp.svc_resume_jpa;

// 引入项目作品 JPA 实体类（同模块 entity/ProjectEntity.java）
import me.eneisyou.jaxp.svc_resume_jpa.entity.ProjectEntity;
// 引入技能条目 JPA 实体类（同模块 entity/SkillEntity.java）
import me.eneisyou.jaxp.svc_resume_jpa.entity.SkillEntity;
// 引入待测项目 JPA 仓储接口（同模块 repository/ProjectRepository.java）
import me.eneisyou.jaxp.svc_resume_jpa.repository.ProjectRepository;
// 引入待测技能 JPA 仓储接口（同模块 repository/SkillRepository.java）
import me.eneisyou.jaxp.svc_resume_jpa.repository.SkillRepository;
// 引入 JUnit 5 中文可读用例名注解
import org.junit.jupiter.api.DisplayName;
// 引入 JUnit 5 测试方法标记注解
import org.junit.jupiter.api.Test;
// 引入 Spring 依赖注入注解
import org.springframework.beans.factory.annotation.Autowired;
// 引入 Spring Boot 4 Data JPA 持久层切片测试注解
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
// 引入 Spring Test Profile 激活注解
import org.springframework.test.context.ActiveProfiles;

// 引入 JDK List 集合接口
import java.util.List;

// 静态引入 AssertJ 流式断言入口
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 【文件定位】纯 JPA 持久层切片测试（{@code spring/svc_resume_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaRepositorySliceTest.java}）
 *
 * - 所属层级：后端简历业务域模块（JPA 线） -&gt; PUT 阶段持久层轻量切片测试（{@code @DataJpaTest}）。
 * - 【作用与原理】
 *   仅装配 JPA {@code @Entity} 扫描、Spring Data JPA Repository 代理、H2 数据源与 Liquibase，完全跳过 Controller、Service、
 *   CacheManager 与 AOP 切面，启动开销最小；专门验证：
 *   1. {@code ProjectRepository#searchByKeyword} 多字段忽略大小写 JPQL；
 *   2. {@code ProjectEntity} 上 {@code @Version} 在 {@code saveAndFlush} 时由 Hibernate 自动把版本号加 1；
 *   3. {@code SkillRepository#searchByCondition} 空参数放行与组合过滤 JPQL；
 *   4. {@code SkillRepository#aggregateByCategory} 的 JPQL {@code GROUP BY} 闭式接口投影结果。
 *   {@code @DataJpaTest} 内置 {@code @Transactional}，每个测试方法执行完会自动回滚事务，天然防止脏数据污染其他用例。
 * - 【避坑提醒】
 *   本切片测试能正常启动，得益于 {@code @EnableCaching} 被拆进了独立配置类 {@code config/ResumeCacheConfig.java}，
 *   没有直接写在引导类 {@code ResumeJpaTestApplication.java}（或生产 {@code JaxpJpaApplication.java}）上；
 *   {@code @DataJpaTest} 只扫描 JPA 组件而不装配 {@code CacheManager}，因此会自动跳过 {@code ResumeCacheConfig} 不会报错。
 */
// 【注解】@DataJpaTest（来自 Spring Boot 4 Data JPA Test）：
//   1. 作用与效果：仅加载持久层切片上下文（`EntityManager`、`JpaRepository`、数据源、Liquibase），且元注解包含 `@Transactional` 实现用例结束自动回滚。
//   2. 等效替代：使用 `@SpringBootTest` + `@Transactional` 也能跑通相同断言，但会多加载整个 WebMVC、Service 和 Cache 上下文，启动更慢且无法隔离验证持久层独立性。
@DataJpaTest
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：激活 `spring/svc_resume_jpa/vmodel/d_put/resources/application-test.yml`，
//   使用带 `${random.uuid}` 的独立 H2 内存库并加载 001/002/003 Liquibase 脚本；等效替代为 `@DataJpaTest(properties = "spring.profiles.active=test")`。
@ActiveProfiles("test")
class ResumeJpaRepositorySliceTest {

    // 【注解】@Autowired（来自 Spring Framework）：注入切片上下文中由 Spring Data JPA 动态生成的 `ProjectRepository` 代理 Bean。
    @Autowired
    private ProjectRepository projectRepository;

    // 【注解】@Autowired（来自 Spring Framework）：注入切片上下文中由 Spring Data JPA 动态生成的 `SkillRepository` 代理 Bean。
    @Autowired
    private SkillRepository skillRepository;

    // =========================================================================
    // 【分区】一、ProjectRepository 自定义 JPQL 与 @Version 自动乐观锁验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 `ProjectRepository#searchByKeyword` 忽略大小写匹配项目标题、简介与技术栈列。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例验证 JPQL 模糊检索。
    @DisplayName("JPQL searchByKeyword 应忽略大小写匹配项目标题、摘要与技术栈")
    void shouldSearchProjectsByJpqlKeyword() {
        // 用全小写 "react" 搜索（002 种子中存的是 "React Web"），验证 LOWER(...) 大小写不敏感匹配
        List<ProjectEntity> hits = projectRepository.searchByKeyword("react");

        // 断言命中列表非空且包含核心种子项目 "jaxp-monorepo"
        assertThat(hits)
                .isNotEmpty()
                .extracting(ProjectEntity::getSlug)
                .contains("jaxp-monorepo");
    }

    // 【注解】@Test（来自 JUnit 5）：验证修改受管 `ProjectEntity` 并调用 `saveAndFlush` 后 Hibernate `@Version` 自动递增 1。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 JPA `@Version` 自动递增行为。
    @DisplayName("修改受管 ProjectEntity 并刷盘时，JPA @Version 乐观锁版本号应自动递增")
    void shouldIncrementOptimisticLockVersionOnUpdate() {
        // 按 slug 取出受管实体并记录修改前的初始版本号
        ProjectEntity entity = projectRepository.findBySlug("jaxp-monorepo").orElseThrow();
        Long initialVersion = entity.getVersion();

        // 修改副标题并立刻刷盘，迫使 Hibernate 在当前方法内发出带 `version = version + 1` 的 UPDATE 语句
        entity.setSubtitle("纯 JPA @Version 乐观锁版本演进验证");
        ProjectEntity flushed = projectRepository.saveAndFlush(entity);

        // 断言 Hibernate 已将版本号原子推进为 initialVersion + 1（方法结束后 @DataJpaTest 自动回滚还原库数据）
        assertThat(flushed.getVersion()).isEqualTo(initialVersion + 1);
    }

    // =========================================================================
    // 【分区】二、SkillRepository JPQL 动态条件筛选与 GROUP BY 闭式接口投影验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 `SkillRepository#searchByCondition` 双 null 全量放行与组合条件过滤均准确。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 JPQL 可选多条件过滤。
    @DisplayName("SkillRepository JPQL 动态条件筛选应同时支持全量放行与组合过滤")
    void shouldFilterSkillsByOptionalJpqlConditions() {
        // 传入 (null, null) 验证两个可选条件全部放行，返回全表种子数据
        List<SkillEntity> all = skillRepository.searchByCondition(null, null);
        // 传入 ("Java / Spring", 90) 验证同时按分类与熟练度下限组合过滤
        List<SkillEntity> javaHigh = skillRepository.searchByCondition("Java / Spring", 90);

        // 断言全量查询命中全部 4 条种子技能
        assertThat(all).hasSizeGreaterThanOrEqualTo(4);
        // 断言组合筛选结果非空且每条记录均满足分类与熟练度条件
        assertThat(javaHigh)
                .isNotEmpty()
                .allSatisfy(skill -> {
                    assertThat(skill.getCategory()).isEqualTo("Java / Spring");
                    assertThat(skill.getProficiency()).isGreaterThanOrEqualTo(90);
                });
    }

    // 【注解】@Test（来自 JUnit 5）：验证 `SkillRepository#aggregateByCategory` 的 JPQL `GROUP BY` 闭式接口投影结果。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 JPQL 分类统计投影的各项聚合指标。
    @DisplayName("SkillRepository JPQL GROUP BY 聚合查询应准确产出各技能分类统计投影")
    void shouldAggregateSkillsByCategoryViaJpql() {
        // 执行 JPQL GROUP BY 分组统计，拿到 Spring Data 自动生成的闭式接口投影代理列表
        List<SkillRepository.SkillCategoryAggregateProjection> stats = skillRepository.aggregateByCategory();

        // 断言聚合列表非空，且 "Java / Spring" 分组（002 种子含 92 与 88 两条）的计数、均值与最大值准确无误
        assertThat(stats).isNotEmpty();
        assertThat(stats)
                .filteredOn(item -> "Java / Spring".equals(item.getCategory()))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.getSkillCount()).isGreaterThanOrEqualTo(2L);
                    assertThat(item.getAvgProficiency()).isGreaterThanOrEqualTo(88.0);
                    assertThat(item.getMaxProficiency()).isGreaterThanOrEqualTo(92);
                });
    }
}
