// 声明本接口所属包路径，位于纯 Spring Data JPA 简历业务模块的数据访问（Repository）包下
package me.eneisyou.jaxp.svc_resume_jpa.repository;

// 引入技能条目 JPA 实体类（同模块 entity/SkillEntity.java）
import me.eneisyou.jaxp.svc_resume_jpa.entity.SkillEntity;
// 引入 Spring Data JPA 通用仓储父接口，提供 save / findById / existsById / deleteById / count
import org.springframework.data.jpa.repository.JpaRepository;
// 引入 Spring Data JPA 自定义 JPQL 查询注解
import org.springframework.data.jpa.repository.Query;
// 引入 Spring Data 命名参数绑定注解
import org.springframework.data.repository.query.Param;

// 引入 JDK List 集合，承载有序技能列表和分类聚合统计投影列表
import java.util.List;

/**
 * 【文件定位】技能条目 Spring Data JPA 仓储接口（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/repository/SkillRepository.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据访问（Repository）层（操作物理表 {@code resume.t_skill}）。
 * - 【作用与原理】
 *   继承 {@code JpaRepository<SkillEntity, Long>}，由 Spring Data JPA 自动生成动态代理 Bean 并注册进容器，
 *   涵盖全量有序查询、JPQL 可选多条件过滤（[#searchByCondition(String, Integer)]）以及 JPQL {@code GROUP BY} 闭式接口投影统计（[#aggregateByCategory()]）。
 * - 【调用链路】
 *   {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 与持久层切片测试
 *   {@code spring/svc_resume_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaRepositorySliceTest.java}
 *   -&gt; 本接口动态代理 -&gt; Hibernate -&gt; {@code resume.t_skill} 表。
 * - 【对比学习】与对照组 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/SkillMapper.java} 一一对照：
 *   1. 动态多条件查询：本接口在 JPQL 中写 {@code (:param IS NULL OR ...)} 短路放行未传参数；MyBatis 用 {@code <script><where><if>} 动态裁剪 SQL 子句；
 *   2. 分组聚合统计：本接口用 JPQL {@code GROUP BY} + 闭式接口投影 {@code SkillCategoryAggregateProjection} 并在 Service 四舍五入；
 *      MyBatis 则用原生 SQL {@code ROUND(CAST(AVG(proficiency) AS NUMERIC), 1)} 直接按构造器映射为 Java 25 {@code record} {@code SkillCategoryStatDto}。
 */
public interface SkillRepository extends JpaRepository<SkillEntity, Long> {

    // =========================================================================
    // 【分区】一、全量有序查询与 JPQL 可选多条件动态筛选
    // =========================================================================

    /**
     * 【作用与原理】按 {@code displayOrder} 升序、主键 {@code id} 升序读取全表技能列表，供 {@code ResumeJpaService#getBundle} 组装首屏数据。
     *
     * @return 按展示顺序排列的 {@link SkillEntity} 列表（定义于同模块 {@code entity/SkillEntity.java}）
     */
    List<SkillEntity> findAllByOrderByDisplayOrderAscIdAsc();

    /**
     * 【作用与原理】按可选的技能分类和可选的最低熟练度下限组合过滤技能列表：任一入参为 {@code null} 时，
     * {@code (:param IS NULL OR ...)} 恒为真从而放行该维度的全部记录。
     * {@code ResumeJpaService#listSkills} 会在调用前把空白字符串归一化为 {@code null}，确保空串和未传表现一致，且兼容 PostgreSQL 17 与 H2 的参数类型推断。
     *
     * @param category 可选技能分类精确匹配条件（已归一化为 {@code null} 或去首尾空格字符串，源自 {@code ResumeController#listSkills}）
     * @param minProficiency 可选最低熟练度下限（{@code Integer} 包装类型，为 {@code null} 时跳过筛选，源自 {@code ResumeController#listSkills}）
     * @return 符合筛选条件的 {@link SkillEntity} 有序列表
     */
    // 【注解】@Query（来自 Spring Data JPA）：
    //   1. 作用与效果：声明基于实体类 `SkillEntity` 的可选多条件 JPQL 查询，所有条件经 `:category` / `:minProficiency` 预编译传参。
    //   2. 等效替代：让本接口额外继承 `JpaSpecificationExecutor<SkillEntity>` 并用 Criteria API 动态拼接 `Predicate`；
    //      条件数量仅有 2 个时，单条 JPQL 比编写 `Specification` 模板更直观简洁。
    @Query("""
            SELECT s FROM SkillEntity s
            WHERE (:category IS NULL OR s.category = :category)
              AND (:minProficiency IS NULL OR s.proficiency >= :minProficiency)
            ORDER BY s.displayOrder ASC, s.id ASC
            """)
    List<SkillEntity> searchByCondition(
            // 可选技能分类精准匹配条件（对应列 `resume.t_skill.category`，类型为可空 JDK String，由 `ResumeJpaService#listSkills` 归一化传入）
            // 【注解】@Param("category")（来自 Spring Data）：绑定到上方 JPQL 命名占位符 `:category`，防止 SQL 注入；等效于位置参数 `?1`。
            @Param("category") String category,
            // 可选最低熟练度下限（对应列 `resume.t_skill.proficiency`，类型为可空 JDK Integer，由 `ResumeJpaService#listSkills` 传入）
            // 【注解】@Param("minProficiency")（来自 Spring Data）：绑定到上方 JPQL 命名占位符 `:minProficiency`；等效于位置参数 `?2`。
            @Param("minProficiency") Integer minProficiency
    );

    // =========================================================================
    // 【分区】二、JPQL GROUP BY 分类聚合统计与 Spring Data 闭式接口投影
    // =========================================================================

    /**
     * 【作用与原理】按技能分类分组计算每个方向的技能条数、平均熟练度（原始浮点值）与最高熟练度，
     * 按平均熟练度降序、分类名升序输出，单次数据库查询完成汇总，支撑 {@code GET /api/v1/resume/analytics}。
     * 【避坑提醒】为什么使用闭式接口投影并在 {@code ResumeJpaService#roundToOneDecimal} 统一保留 1 位小数，
     * 而不在 JPQL 里写 {@code ROUND(AVG(...), 1)} 或 {@code SELECT new ...SkillCategoryStatDto(...)}？
     * 1. PostgreSQL 17 要求双参数 {@code ROUND(numeric, int)} 必须传 {@code NUMERIC}，而 JPQL {@code AVG} 返回 {@code Double}，不同数据库方言对 JPQL {@code ROUND} 表现不统一；
     * 2. 在 Java 层做四舍五入能确保 H2 与 PostgreSQL 17 精度 100% 一致，同时避免 JPQL 构造器表达式在 GraalVM 原生构建期对嵌套 {@code record} 产生额外反射元数据负担。
     *
     * @return 按平均熟练度降序排列的 {@link SkillCategoryAggregateProjection} 接口投影列表
     */
    // 【注解】@Query（来自 Spring Data JPA）：
    //   1. 作用与效果：执行标准 JPQL `GROUP BY` 聚合查询，通过列别名（`category`/`skillCount`/`avgProficiency`/`maxProficiency`）
    //      与下方闭式接口投影的 getter 方法名一一匹配。
    //   2. 等效替代：使用 JPQL 构造器表达式 `SELECT new full.pkg.Dto(...)` 或 `nativeQuery = true` 原生 SQL；接口投影最轻量且跨库最稳妥。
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
     * 【作用与原理】Spring Data JPA 闭式接口投影（Closed Interface Projection），用于轻量承载 [#aggregateByCategory()] 的单行分组统计结果。
     * 运行期 Spring Data 自动生成代理实现按列别名返回字段值，不实例化完整 JPA 实体，降低内存占用。
     * 消费方：{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 的 {@code getAnalytics()}。
     */
    interface SkillCategoryAggregateProjection {

        /**
         * 返回当前分组的技能分类名称（映射上方 SELECT 中的 {@code AS category}）
         */
        String getCategory();

        /**
         * 返回该分类下的技能条目总数（映射上方 SELECT 中的 {@code AS skillCount}）
         */
        Long getSkillCount();

        /**
         * 返回该分类下熟练度的原始浮点平均值（映射上方 SELECT 中的 {@code AS avgProficiency}，由 Service 四舍五入保留 1 位小数）
         */
        Double getAvgProficiency();

        /**
         * 返回该分类下的最高熟练度（映射上方 SELECT 中的 {@code AS maxProficiency}）
         */
        Integer getMaxProficiency();
    }
}
