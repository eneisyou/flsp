package me.eneisyou.sp_svc_resume;

import me.eneisyou.sp_svc_resume.entity.ProjectEntity;
import me.eneisyou.sp_svc_resume.repository.ProjectRepository;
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
 * - 职责：只加载 JPA Entity、Repository、DataSource 与 Liquibase（完全不加载 Controller / Service / RabbitMQ / Redis），
 *   以最快速度精准验证复杂 JPQL（{@code searchByKeyword}）以及 {@code @Version} 乐观锁自增机制。
 * - Spring Boot 4 关键变化：
 *   {@code @DataJpaTest} 已迁移至独立包 {@code org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest}，
 *   需要配合 {@code spring-boot-starter-data-jpa-test} 依赖引入。
 * - 自动回滚特性：[框架内置] {@code @DataJpaTest} 自带 {@code @Transactional}，每个测试方法执行完会自动回滚数据库，
 *   彻底免去手动清理测试数据的负担！
 */
// 【注解】@DataJpaTest：Spring Boot 4 JPA 持久层切片测试注解，仅装配 Entity、JpaRepository、DataSource 与 Liquibase（不加载 Web/Service/Cache/MQ）。
// 【原理】内置 `@Transactional` 使每个测试方法执行完毕自动回滚事务，且跳过 `ResumeCacheConfig`，确保极速、零副作用验证持久层行为。
// 【性质】[测试金字塔切片测试最佳实践]
@DataJpaTest
// 【注解】@ActiveProfiles：激活 `application-test.yaml`，使用独立随机 UUID 的 H2（PostgreSQL 模式）内存库执行 Liquibase 迁移。
@ActiveProfiles("test")
class ResumeRepositorySliceTest {

    // =========================================================================
    // 【L2 JPA 仓储切片注入】
    // =========================================================================

    // 【注解】@Autowired：注入由 Spring Data JPA 自动生成的 ProjectRepository 代理 Bean。
    @Autowired
    private ProjectRepository projectRepository;

    // =========================================================================
    // 【L2 持久层核心能力切片用例（JPQL 模糊检索 & @Version 乐观锁）】
    // =========================================================================

    // 【注解】@Test：JUnit 5 测试方法标记注解（在独立自动回滚事务中执行）。
    @Test
    // 【注解】@DisplayName：声明本用例验证自定义 JPQL 大小写不敏感多字段检索能力。
    @DisplayName("JPQL searchByKeyword 应忽略大小写匹配标题、摘要与技术栈")
    void shouldSearchProjectsByJpqlKeyword() {
        // Act：使用小写 "flutter" 检索种子数据中包含 "Flutter Web" 的项目
        List<ProjectEntity> hits = projectRepository.searchByKeyword("flutter");

        // Assert：使用 AssertJ 链式断言提取 slug 集合验证命中核心项目
        assertThat(hits)
                .isNotEmpty()
                .extracting(ProjectEntity::getSlug)
                .contains("flsp-monorepo");
    }

    // 【注解】@Test：标记 JPA @Version 乐观锁版本号自增验证用例
    @Test
    // 【注解】@DisplayName：描述修改受管实体并刷盘后 version 递增的预期
    @DisplayName("修改受管 ProjectEntity 并 flush 时，JPA @Version 乐观锁版本号应自动递增")
    void shouldIncrementOptimisticLockVersionOnUpdate() {
        // Arrange：加载 Liquibase 002 写入的种子项目，记录初始 version（应为 0）
        ProjectEntity entity = projectRepository.findBySlug("flsp-monorepo").orElseThrow();
        Long initialVersion = entity.getVersion();

        // Act：修改实体字段并立即 saveAndFlush 强制刷盘，触发 Hibernate 生成 `SET version = version + 1 WHERE id=? AND version=?`
        entity.setSubtitle("乐观锁版本演进验证");
        ProjectEntity flushed = projectRepository.saveAndFlush(entity);

        // Assert：验证乐观锁版本号精准递增 +1（测试结束后 @DataJpaTest 自动回滚修改）
        assertThat(flushed.getVersion()).isEqualTo(initialVersion + 1);
    }
}
