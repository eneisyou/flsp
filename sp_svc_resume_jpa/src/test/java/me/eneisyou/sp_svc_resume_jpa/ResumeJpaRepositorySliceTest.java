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
 * 【L1 文件定位】测试金字塔第三层 —— 纯 JPA 持久层切片测试（{@code @DataJpaTest}）
 * <p>
 * - 核心价值：只启动 JPA 实体扫描、四个 Repository、数据源与 Liquibase，完全跳过 Controller、Service、Cache 和 RabbitMQ，
 *   能够以极快的速度验证自定义 JPQL 检索、技能分类分组聚合投影以及 Hibernate {@code @Version} 自动乐观锁版本号递增！
 * - 架构呼应：本切片测试能够顺利启动，正得益于我们把 {@code @EnableCaching} 拆到了独立的 {@code ResumeCacheConfig} 中，
 *   而不是贴在 {@code ResumeJpaApplication} 启动类上；同时每个测试方法结束后框架都会自动回滚数据库改动，做到零残留。
 */
// 【注解】@DataJpaTest：Spring Boot 4 专属 JPA 持久层切片测试注解，仅装配实体映射、Spring Data JPA 仓储与 Liquibase，并且自带事务自动回滚机制。
@DataJpaTest
// 【注解】@ActiveProfiles：激活 test 配置文件使用带随机 UUID 的独立 H2 内存数据库，避免与其他测试上下文争夺同一内存库。
@ActiveProfiles("test")
class ResumeJpaRepositorySliceTest {

    // 【注解】@Autowired：注入由 Spring Data JPA 自动生成代理实现的 ProjectRepository 仓储实例。
    @Autowired
    private ProjectRepository projectRepository;

    // 【注解】@Autowired：注入用于验证 JPQL 动态过滤与 GROUP BY 分类聚合投影的 SkillRepository 仓储实例。
    @Autowired
    private SkillRepository skillRepository;

    // =========================================================================
    // 【L2 分区一：ProjectRepository 自定义 JPQL 与 @Version 自动乐观锁验证】
    // =========================================================================

    // 【注解】@Test：标记本方法在独立自动回滚事务中验证项目模糊搜索 JPQL。
    @Test
    // 【注解】@DisplayName：说明本用例验证 ProjectRepository#searchByKeyword 忽略大小写匹配多字段。
    @DisplayName("JPQL searchByKeyword 应忽略大小写匹配项目标题、摘要与技术栈")
    void shouldSearchProjectsByJpqlKeyword() {
        List<ProjectEntity> hits = projectRepository.searchByKeyword("flutter");

        assertThat(hits)
                .isNotEmpty()
                .extracting(ProjectEntity::getSlug)
                .contains("flsp-monorepo");
    }

    // 【注解】@Test：标记本方法验证 Hibernate 在刷盘更新受管实体时自动递增 @Version 乐观锁版本号。
    @Test
    // 【注解】@DisplayName：说明本用例验证修改受管 ProjectEntity 并 saveAndFlush 后 version 自动加一。
    @DisplayName("修改受管 ProjectEntity 并刷盘时，JPA @Version 乐观锁版本号应自动递增")
    void shouldIncrementOptimisticLockVersionOnUpdate() {
        ProjectEntity entity = projectRepository.findBySlug("flsp-monorepo").orElseThrow();
        Long initialVersion = entity.getVersion();

        entity.setSubtitle("纯 JPA @Version 乐观锁版本演进验证");
        ProjectEntity flushed = projectRepository.saveAndFlush(entity);

        assertThat(flushed.getVersion()).isEqualTo(initialVersion + 1);
    }

    // =========================================================================
    // 【L2 分区二：SkillRepository JPQL 动态条件过滤与 GROUP BY 聚合投影验证】
    // =========================================================================

    // 【注解】@Test：标记本方法验证 SkillRepository#searchByCondition 在传参与不传参时的动态过滤表现。
    @Test
    // 【注解】@DisplayName：说明本用例验证纯 JPA JPQL 动态条件筛选在空参数和组合参数下均准确。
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

    // 【注解】@Test：标记本方法验证 SkillRepository#aggregateByCategory 的 JPQL GROUP BY 接口投影结果。
    @Test
    // 【注解】@DisplayName：说明本用例验证纯 JPA GROUP BY 分类统计能准确算出数量、平均与最高熟练度。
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
