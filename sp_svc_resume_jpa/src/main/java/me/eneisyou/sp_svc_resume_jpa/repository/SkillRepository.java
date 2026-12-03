package me.eneisyou.sp_svc_resume_jpa.repository;

import me.eneisyou.sp_svc_resume_jpa.entity.SkillEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 【L1 文件定位】技能矩阵 Spring Data JPA 数据访问仓储接口（负责 {@code t_skill} 表全套 CRUD、JPQL 动态筛选与分组聚合统计）
 * <p>
 * - 控制变量对照核心文件：
 *   本接口专门对标 {@code sp_svc_resume_mybatis} 中的 {@code SkillMapper}，用 100% 纯 Spring Data JPA + JPQL 完成完全等价的两大高阶能力：
 *   1) 多条件可选过滤（{@link #searchByCondition}）：当调用方不传分类或最低熟练度时，利用 JPQL 的 {@code (:param IS NULL OR ...)} 短路逻辑动态放行；
 *      对比 MyBatis 使用 {@code <script><where><if>} 拼装动态 SQL，两种写法各有千秋；
 *   2) 分类分组聚合统计（{@link #aggregateByCategory}）：使用 JPQL {@code GROUP BY} 搭配 Spring Data 接口投影（Closed Interface Projection），
 *      在单次数据库查询里算出每个技能分类的数量、平均熟练度与最高熟练度，完美支撑 {@code GET /api/v1/resume/analytics} 接口！
 * - 上下游引用：操作 {@link SkillEntity} 实体；由 {@code ResumeJpaService} 调用并转换成对外统一的 {@code SkillDto} 与 {@code SkillCategoryStatDto}。
 */
public interface SkillRepository extends JpaRepository<SkillEntity, Long> {

    // =========================================================================
    // 【L2 分区一：全量有序查询与 JPQL 可选多条件动态筛选】
    // =========================================================================

    /**
     * 【作用】按展示权重升序、主键升序读取全部技能条目，供首屏聚合接口 {@code GET /api/v1/resume/bundle} 渲染技能矩阵。
     */
    List<SkillEntity> findAllByOrderByDisplayOrderAscIdAsc();

    /**
     * 【作用】支持按可选的技能分类和可选的最低熟练度阈值组合筛选技能列表；如果某个入参传入 {@code null}，则对应的过滤条件自动跳过。
     * 【原理】Service 层会先把空白字符串规整成 {@code null} 再传入本方法，因此 JPQL 只需判断 {@code :category IS NULL OR s.category = :category}，
     *         同时兼容 H2 内存数据库和真实 PostgreSQL 17 的参数类型推断，不会因为空参数在 PostgreSQL 上报错。
     */
    // 【注解】@Query：声明基于 SkillEntity 实体的动态条件 JPQL 查询，用 (:param IS NULL OR ...) 模拟可选过滤条件，与 MyBatis 的 <where><if> 动态标签形成直接对比。
    @Query("""
            SELECT s FROM SkillEntity s
            WHERE (:category IS NULL OR s.category = :category)
              AND (:minProficiency IS NULL OR s.proficiency >= :minProficiency)
            ORDER BY s.displayOrder ASC, s.id ASC
            """)
    List<SkillEntity> searchByCondition(
            // 【注解】@Param：将可选的技能分类参数安全传递给 JPQL 中的 :category 占位符，由 JDBC 预编译机制防止任何 SQL 注入风险。
            @Param("category") String category,
            // 【注解】@Param：将可选的最低熟练度门槛安全传递给 JPQL 中的 :minProficiency 占位符，为 null 时自动放行全部熟练度记录。
            @Param("minProficiency") Integer minProficiency
    );

    // =========================================================================
    // 【L2 分区二：JPQL GROUP BY 分类聚合报表 + Spring Data 接口投影】
    // =========================================================================

    /**
     * 【作用】按技能分类分组统计每个方向的技能条目数量、平均熟练度与最高熟练度，并按平均熟练度从高到低排序输出。
     * 【为什么采用 Spring Data 接口投影而不是在 JPQL 里直接调用 {@code ROUND(..., 1)}？】
     *   因为 PostgreSQL 17 严格要求两位参数的 {@code ROUND} 只能接收 {@code NUMERIC} 类型，而 JPQL 的 {@code AVG} 返回 {@code Double}，
     *   不同数据库对 {@code ROUND} 的方言规则存在差异；改用接口投影直接接住标准 JPQL 的 {@code COUNT / AVG / MAX}，再在 Service 层统一做四舍五入保留 1 位小数，
     *   既能保证 H2 测试库与真实 PostgreSQL 17 表现 100% 一致，又避免 GraalVM 原生镜像反射内部嵌套 Record 构造器的问题。
     */
    // 【注解】@Query：使用标准面向对象 JPQL 执行 GROUP BY 分组聚合，并将每个统计列的别名（AS category / skillCount / avgProficiency / maxProficiency）精确匹配到下方接口投影的 getter 方法名上。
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
     * 【作用】Spring Data JPA 闭式接口投影（Closed Interface Projection），用来安全接收 {@link #aggregateByCategory()} 的单行分组聚合结果。
     * 【原理】Spring Data 在运行期为本接口生成轻量代理对象，直接按查询结果中的列别名返回对应字段值，不额外创建完整实体对象，内存占用极低。
     */
    interface SkillCategoryAggregateProjection {

        /** 返回当前分组的技能分类名称（对应 SELECT 中的 AS category） */
        String getCategory();

        /** 返回该分类下的技能条目总数（对应 SELECT 中的 AS skillCount） */
        Long getSkillCount();

        /** 返回该分类下所有技能熟练度的原始浮点平均值（对应 SELECT 中的 AS avgProficiency） */
        Double getAvgProficiency();

        /** 返回该分类下的最高熟练度数值（对应 SELECT 中的 AS maxProficiency） */
        Integer getMaxProficiency();
    }
}
