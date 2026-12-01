package me.eneisyou.sp_svc_resume.repository;

import me.eneisyou.sp_svc_resume.entity.ProjectEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * 【L1 文件定位】精选项目作品 Spring Data JPA 仓储接口（JPA 全套 CRUD 教学标杆）
 * <p>
 * - 职责：展示 Spring Data JPA 全部高频用法：
 *   1) 继承自 {@link JpaRepository} 的内置 {@code save} / {@code findById} / {@code existsById} / {@code deleteById}；
 *   2) 方法名自动派生查询（{@link #findBySlug}、{@link #existsBySlug}、{@link #countByHighlightTrue}）；
 *   3) 面向实体类的自定义 JPQL 查询（{@link #searchByKeyword}）。
 * - 教学对照：请与同服务的 MyBatis {@link me.eneisyou.sp_svc_resume.mapper.SkillMapper} 并排阅读，
 *   直观感受「面向实体对象（JPQL / 派生方法）」vs「面向关系表原汁原味 SQL（MyBatis）」的设计差异！
 */
public interface ProjectRepository extends JpaRepository<ProjectEntity, Long> {

    // =========================================================================
    // 【L2 分区一：Spring Data JPA 方法名自动派生查询（零 SQL 样板）】
    // =========================================================================

    /** 【作用】按展示权重 + 主键确定性升序查询全部项目作品（走索引 idx_project_display_order） */
    List<ProjectEntity> findAllByOrderByDisplayOrderAscIdAsc();

    /** 【作用】按 URL 唯一标识查询单个项目（支撑前端局域详情页 /projects/:slug） */
    Optional<ProjectEntity> findBySlug(String slug);

    /**
     * 【作用】存在性快速检查（翻译为轻量 {@code SELECT 1 ... LIMIT 1}，比 {@code findBySlug(...).isPresent()} 少传输整行 TEXT 字段）。
     * 【性质】[JPA 性能最佳实践]
     */
    boolean existsBySlug(String slug);

    /** 【作用】统计精选置顶项目数量（供 {@code ResumeService#getAnalytics} 与 MyBatis 技能统计聚合） */
    long countByHighlightTrue();

    // =========================================================================
    // 【L2 分区二：自定义 JPQL 面向实体检索（启动期语法预检）】
    // =========================================================================

    /**
     * 【作用】自定义 JPQL 查询：按关键词同时模糊匹配标题、摘要与技术栈。
     * 【原理】注意 JPQL 操作的是 Java 实体类名 {@code ProjectEntity} 与属性名 {@code techStackCsv}，
     *         而不是物理表名 {@code t_project} 与列名 {@code tech_stack_csv}；编译/启动阶段 Hibernate 会预先校验语法！
     * 【性质】[Spring Data JPA 规范] 命名参数 {@code :kw} 通过 {@code @Param("kw")} 绑定，自动使用 JDBC PreparedStatement 彻底免疫 SQL 注入。
     */
    // 【注解】@Query：Spring Data JPA 自定义查询声明注解，默认接收面向对象语法的 JPQL（设置 nativeQuery = true 时才为原生 SQL）。
    // 【原理】Hibernate 在启动阶段即将 JPQL 预解析为 AST 并校验全部实体与属性名是否存在，尽早暴露拼写错误（Fail-Fast）。
    // 【联动】已由 ResumeRepositorySliceTest#shouldSearchProjectsByJpqlKeyword 专项切片测试验证大小写不敏感检索。
    @Query("""
            SELECT p FROM ProjectEntity p
            WHERE LOWER(p.title) LIKE LOWER(CONCAT('%', :kw, '%'))
               OR LOWER(p.summary) LIKE LOWER(CONCAT('%', :kw, '%'))
               OR LOWER(COALESCE(p.techStackCsv, '')) LIKE LOWER(CONCAT('%', :kw, '%'))
            ORDER BY p.displayOrder ASC, p.id ASC
            """)
    // 【注解】@Param：Spring Data 参数命名绑定注解（注意包名为 `org.springframework.data.repository.query.Param`，区别于 MyBatis 的 `@Param`！），
    //         将方法形参 `keyword` 绑定至 JPQL 中的命名占位符 `:kw`，由 JDBC PreparedStatement 安全传参防 SQL 注入。
    // 【性质】[Spring Data JPA 规范]
    List<ProjectEntity> searchByKeyword(@Param("kw") String keyword);
}
