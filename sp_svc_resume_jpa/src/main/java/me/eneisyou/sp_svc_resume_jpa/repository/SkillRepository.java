package me.eneisyou.sp_svc_resume_jpa.repository;

import me.eneisyou.sp_svc_resume_jpa.entity.SkillEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 【文件定位】技能矩阵 Spring Data JPA 仓储接口（sp_svc_resume_jpa/.../repository/SkillRepository.java）
 * <p>
 * - 所属层级：数据访问层（Repository，操作物理表 {@code resume.t_skill}）。
 * - 【作用与原理】
 *   由 Spring Data JPA 自动生成动态代理 Bean 并注册到容器，完整覆盖技能表的增删改查、
 *   JPQL 可选多条件过滤（{@link #searchByCondition}）和 JPQL {@code GROUP BY} 分类统计投影（{@link #aggregateByCategory}）。
 * - 【调用链路】
 *   {@code ResumeJpaService}（首屏聚合、技能 CRUD、条件查询、统计报表）及 {@code ResumeJpaRepositorySliceTest}
 *   -> 本接口的 Spring Data JPA 代理 Bean -> Hibernate -> {@code t_skill} 表。
 * - 【对比学习】本接口与 {@code sp_svc_resume_mybatis} 中的 {@code SkillMapper} 一一对照：
 *   1. 动态条件查询：这里在 JPQL 中写 {@code (:param IS NULL OR ...)} 放行未传条件，MyBatis 则用 {@code <script><where><if>} 动态拼装 SQL；
 *   2. 分类分组统计：这里用 JPQL {@code GROUP BY} 搭配 Spring Data 闭式接口投影接收统计列，MyBatis 则直接把 SQL 聚合列映射进统计结果对象。
 */
public interface SkillRepository extends JpaRepository<SkillEntity, Long> {

    // =========================================================================
    // 【分区】一、全量有序查询与 JPQL 可选多条件动态筛选
    // =========================================================================

    /**
     * 【作用与原理】按展示权重升序、主键升序读取全部技能条目，供 {@code GET /api/v1/resume/bundle} 组装首屏技能矩阵。
     */
    List<SkillEntity> findAllByOrderByDisplayOrderAscIdAsc();

    /**
     * 【作用与原理】
     * 按可选的技能分类和可选的最低熟练度门槛组合筛选技能列表；某个入参传 {@code null} 时，对应的过滤条件自动跳过。
     * {@code ResumeJpaService} 会先将空白字符串整理成 {@code null} 再传入本方法，因此 JPQL 只需判断
     * {@code :category IS NULL OR s.category = :category}，既简洁又兼容 H2 和 PostgreSQL 17 的参数类型推断。
     */
    // 【注解】@Query（来自 Spring Data JPA）：声明基于 `SkillEntity` 的可选条件 JPQL 查询，与 MyBatis 的 `<where><if>` 动态标签形成直接对比。
    @Query("""
            SELECT s FROM SkillEntity s
            WHERE (:category IS NULL OR s.category = :category)
              AND (:minProficiency IS NULL OR s.proficiency >= :minProficiency)
            ORDER BY s.displayOrder ASC, s.id ASC
            """)
    List<SkillEntity> searchByCondition(
            // 【注解】@Param("category")（来自 Spring Data）：把可选技能分类安全传入 JPQL 占位符 `:category`，防止 SQL 注入。
            @Param("category") String category,
            // 【注解】@Param("minProficiency")（来自 Spring Data）：把可选最低熟练度传入 `:minProficiency`，传 `null` 时自动放行全部记录。
            @Param("minProficiency") Integer minProficiency
    );

    // =========================================================================
    // 【分区】二、JPQL GROUP BY 分类聚合统计与 Spring Data 接口投影
    // =========================================================================

    /**
     * 【作用与原理】
     * 按技能分类分组统计每个方向的技能条目数、平均熟练度与最高熟练度，并按平均熟练度从高到低排序输出，
     * 在单次数据库查询里完成汇总，支撑 {@code GET /api/v1/resume/analytics} 统计接口。
     * 【避坑提醒】为什么使用 Spring Data 接口投影并在 Service 层四舍五入，而不在 JPQL 里直接写 {@code ROUND(AVG(...), 1)}？
     * 因为 PostgreSQL 17 要求双参数 {@code ROUND(numeric, int)} 只接受 {@code NUMERIC} 类型，而 JPQL 的 {@code AVG} 返回 {@code Double}，
     * 不同数据库方言对 {@code ROUND} 的行为不统一；改用接口投影直接接住标准 JPQL 的 {@code COUNT / AVG / MAX} 后在 Java 层统一保留 1 位小数，
     * 既能让 H2 与 PostgreSQL 17 结果完全一致，也能避免 GraalVM 原生构建反射内部嵌套 Record 构造器的问题。
     */
    // 【注解】@Query（来自 Spring Data JPA）：执行标准 JPQL `GROUP BY` 分组统计，
    //   通过列别名（`AS category` / `skillCount` / `avgProficiency` / `maxProficiency`）与下方接口投影的 getter 方法名一一对应。
    @Query("""
            SELECT s.category AS category,
                   COUNT(s) AS skillCount,
                   AVG(s.proficiency) AS avgProficiency,
                   MAX(s.proficiency) AS maxProficiency
            FROM SkillEntity s
            GROUP BY s.category
            ORDER BY AVG(s.proficiency) DESC, s.category ASC
            """)
    List<SkillCategoryAggregateProjection> aggregateByCategory();

    /**
     * 【作用与原理】
     * Spring Data JPA 闭式接口投影（Closed Interface Projection），用来轻量接收 {@link #aggregateByCategory()} 的单行聚合统计结果。
     * 运行期 Spring Data 会为本接口生成代理对象，按查询列别名直接返回对应统计值，不实例化完整实体对象，内存开销更低。
     */
    interface SkillCategoryAggregateProjection {

        /** 返回当前分组的技能分类名称（对应 SELECT 中的 {@code AS category}）。 */
        String getCategory();

        /** 返回该分类下的技能条目总数（对应 SELECT 中的 {@code AS skillCount}）。 */
        Long getSkillCount();

        /** 返回该分类下熟练度的原始浮点平均值（对应 SELECT 中的 {@code AS avgProficiency}）。 */
        Double getAvgProficiency();

        /** 返回该分类下的最高熟练度（对应 SELECT 中的 {@code AS maxProficiency}）。 */
        Integer getMaxProficiency();
    }
}
