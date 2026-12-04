package me.eneisyou.sp_svc_resume_jpa;

import me.eneisyou.sp_svc_resume_jpa.entity.ProjectEntity;
import me.eneisyou.sp_svc_resume_jpa.entity.SkillEntity;
import me.eneisyou.sp_svc_resume_jpa.repository.ProjectRepository;
import me.eneisyou.sp_svc_resume_jpa.repository.SkillRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 【文件定位】纯 JPA 持久层切片测试（sp_svc_resume_jpa/.../ResumeJpaRepositorySliceTest.java）
 * <p>
 * - 所属层级：测试金字塔第三层 —— Repository 持久层轻量切片测试（{@code @DataJpaTest}）。
 * - 【作用与原理】
 *   只装配 JPA 实体扫描、Spring Data JPA 仓储接口、H2 数据源和 Liquibase，完全不启动 Controller、Service、Cache 和 RabbitMQ；
 *   启动极快，专门用来验证自定义 JPQL 检索、技能分类 {@code GROUP BY} 接口投影以及 Hibernate {@code @Version} 自动递增版本号。
 *   同时 {@code @DataJpaTest} 默认给每个测试方法套上自动回滚事务，用例结束后数据库改动自动撤销，不会互相污染。
 * - 【避坑提醒】
 *   本切片测试能够顺利启动，正得益于我们把 {@code @EnableCaching} 拆进了独立的 {@code config/ResumeCacheConfig}，
 *   而不是直接贴在 {@code ResumeJpaApplication} 上；否则切片测试不创建 {@code CacheManager} 会直接启动失败。
 */
// 【注解】@DataJpaTest（来自 Spring Boot 4 Data JPA Test）：JPA 持久层切片测试注解，
//   只加载实体、Repository、数据源和 Liquibase，并自带 `@Transactional` 自动回滚。
@DataJpaTest
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：激活 `application-test.yaml`，使用带随机 UUID 的独立 H2 内存库。
@ActiveProfiles("test")
class ResumeJpaRepositorySliceTest {

    // 【注解】@Autowired（来自 Spring Framework）：注入切片容器里的 `ProjectRepository` 代理 Bean。
    // 【依赖来源】`ProjectRepository` 定义在 `sp_svc_resume_jpa/.../repository/ProjectRepository.java`，
    //   由 `@DataJpaTest` 触发 Spring Data JPA 自动生成基于 `SimpleJpaRepository` 的动态代理并注册到切片容器。
    @Autowired
    private ProjectRepository projectRepository;

    // 【注解】@Autowired（来自 Spring Framework）：注入切片容器里的 `SkillRepository` 代理 Bean。
    // 【依赖来源】`SkillRepository` 定义在 `sp_svc_resume_jpa/.../repository/SkillRepository.java`，
    //   由 Spring Data JPA 在切片容器启动时自动生成动态代理（含 JPQL 查询与接口投影代理）并注入。
    @Autowired
    private SkillRepository skillRepository;

    // =========================================================================
    // 【分区】一、ProjectRepository 自定义 JPQL 与 @Version 自动乐观锁测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记在自动回滚事务中验证项目关键词模糊搜索 JPQL 的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `ProjectRepository#searchByKeyword` 忽略大小写匹配多字段。
    @DisplayName("JPQL searchByKeyword 应忽略大小写匹配项目标题、摘要与技术栈")
    void shouldSearchProjectsByJpqlKeyword() {
        List<ProjectEntity> hits = projectRepository.searchByKeyword("flutter");

        assertThat(hits)
                .isNotEmpty()
                .extracting(ProjectEntity::getSlug)
                .contains("flsp-monorepo");
    }

    // 【注解】@Test（来自 JUnit 5）：标记验证 Hibernate 刷盘更新受管实体时自动递增 `@Version` 版本号的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证修改受管 `ProjectEntity` 并 `saveAndFlush` 后 `version` 自动加 1。
    @DisplayName("修改受管 ProjectEntity 并刷盘时，JPA @Version 乐观锁版本号应自动递增")
    void shouldIncrementOptimisticLockVersionOnUpdate() {
        ProjectEntity entity = projectRepository.findBySlug("flsp-monorepo").orElseThrow();
        Long initialVersion = entity.getVersion();

        entity.setSubtitle("纯 JPA @Version 乐观锁版本演进验证");
        ProjectEntity flushed = projectRepository.saveAndFlush(entity);

        assertThat(flushed.getVersion()).isEqualTo(initialVersion + 1);
    }

    // =========================================================================
    // 【分区】二、SkillRepository JPQL 动态条件筛选与 GROUP BY 聚合投影测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记验证 `SkillRepository#searchByCondition` 空参数放行与组合过滤的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 JPQL 可选条件查询在全量与组合筛选场景下均准确。
    @DisplayName("SkillRepository JPQL 动态条件筛选应同时支持全量放行与组合过滤")
    void shouldFilterSkillsByOptionalJpqlConditions() {
        List<SkillEntity> all = skillRepository.searchByCondition(null, null);
        List<SkillEntity> javaHigh = skillRepository.searchByCondition("Java / Spring", 90);

        assertThat(all).hasSizeGreaterThanOrEqualTo(4);
        assertThat(javaHigh)
                .isNotEmpty()
                .allSatisfy(skill -> {
                    assertThat(skill.getCategory()).isEqualTo("Java / Spring");
                    assertThat(skill.getProficiency()).isGreaterThanOrEqualTo(90);
                });
    }

    // 【注解】@Test（来自 JUnit 5）：标记验证 `SkillRepository#aggregateByCategory` 的 JPQL `GROUP BY` 接口投影结果的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 JPQL 分类统计能准确返回条目数、平均与最高熟练度。
    @DisplayName("SkillRepository JPQL GROUP BY 聚合查询应准确产出各技能分类统计投影")
    void shouldAggregateSkillsByCategoryViaJpql() {
        List<SkillRepository.SkillCategoryAggregateProjection> stats = skillRepository.aggregateByCategory();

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
