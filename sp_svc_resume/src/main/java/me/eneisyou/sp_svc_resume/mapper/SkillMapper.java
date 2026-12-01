package me.eneisyou.sp_svc_resume.mapper;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillCategoryStatDto;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Optional;

/**
 * 【L1 文件定位】技能矩阵 MyBatis 4.0.1 独立全套 CRUD + 聚合统计 Mapper（与 JPA {@code ProjectRepository} 形成核心对照）
 * <p>
 * - 职责：全权接管 {@code t_skill} 表的查列表、按条件动态筛选、单条查询、新增（含主键回填）、动态选择性更新、
 *   按主键删除以及 {@code GROUP BY} 分类聚合统计。
 * - 为什么在同一个 Spring Boot 服务中可以安全混用 JPA 与 MyBatis？
 *   【原理】两者在底层自动共用 Spring Boot 装配的同一个 {@code DataSource}（HikariCP 连接池）与同一个
 *   {@code PlatformTransactionManager}！因此当 {@code ResumeService} 标注 {@code @Transactional} 时，
 *   JPA 写操作与 MyBatis 写操作同处一个数据库事务中，任何一方抛异常双方同时原子回滚。
 * - 上下游引用：
 *   * 依赖配置：{@code application.yaml} 中的 {@code mybatis.configuration.map-underscore-to-camel-case: true}；
 *   * 调用方：{@code ResumeService}（业务编排）与 {@code ResumeController}（{@code /api/v1/resume/skills} & {@code /analytics}）；
 *   * 建表源：{@code db/changelog/changes/001-init-resume-schema.yaml} 中的 {@code t_skill} 表。
 */
// 【注解】@Mapper：MyBatis 核心标记注解，指示 `mybatis-spring-boot-starter` 在启动期扫描本接口并生成 MapperProxy 动态代理 Bean 注册进 Spring 容器。
// 【原理/与 @MapperScan 的取舍】直接贴在接口上比在主类贴 `@MapperScan` 颗粒度更精准、无误扫普通接口风险，且对 Spring Boot 4 AOT 静态分析更友好。
// 【性质】[MyBatis Spring Boot 4 推荐规范]
// 【联动】底层共享 Spring Boot 装配的 HikariCP DataSource 与 PlatformTransactionManager，与 JPA 同事务原子回滚。
@Mapper
public interface SkillMapper {

    // =========================================================================
    // 【L2 分区一：基础与动态条件查询（SELECT / <script><where><if>）】
    // =========================================================================

    /**
     * 【作用】全量有序查询（对应前端 Stage 4「02 技能矩阵」展示）。
     * 【原理】直接编写标准 SQL，列名 {@code display_order} 由驼峰自动映射绑定到 {@link SkillRecord#getDisplayOrder()}。
     */
    // 【注解】@Select：MyBatis 注解式查询声明，直接将 Java 文本块（Text Block）中的标准 SQL 绑定到当前方法。
    // 【原理】MyBatis 解析结果集 ResultSet 后，借助 application.yaml 的 `map-underscore-to-camel-case: true` 自动将 `display_order` 映射至 `SkillRecord.displayOrder`。
    // 【性质】[MyBatis 规范] 简单至中等复杂度 SQL 用注解 + Java 文本块比分散 XML 更直观易维护。
    @Select("""
            SELECT id, category, name, proficiency, summary, display_order
            FROM t_skill
            ORDER BY display_order ASC, id ASC
            """)
    List<SkillRecord> findAllOrdered();

    /**
     * 【作用】按主键查询单条技能记录。
     * 【原理】MyBatis 3.5+/4 原生支持返回 {@link Optional}，查无记录时自动返回 {@code Optional.empty()} 而非 null。
     * 【安全强制】占位符必须使用 {@code #{id}}（预编译 PreparedStatement 参数绑定），严禁使用 {@code ${id}}（字符串直拼会导致 SQL 注入）！
     */
    // 【注解】@Select：绑定按主键单条查询 SQL，返回 Optional 避免调用方空指针
    @Select("""
            SELECT id, category, name, proficiency, summary, display_order
            FROM t_skill
            WHERE id = #{id}
            """)
    // 【注解】@Param：MyBatis 参数命名绑定注解，将形参显式命名为 `"id"` 供 SQL 中的 `#{id}`（PreparedStatement 占位符）精确引用。
    // 【原理】在多参数或动态 `<if test="...">` 表达式中，显式 @Param 彻底消除按位置 `param1/arg0` 绑定的脆弱性。
    // 【性质】[MyBatis 安全与可读性最佳实践]
    Optional<SkillRecord> findById(@Param("id") Long id);

    /**
     * 【作用】MyBatis 招牌能力 —— {@code <script>} 动态条件 SQL 检索（按可选分类 + 可选最低熟练度组合过滤）。
     * 【原理】{@code <where>} 标签极其智能：如果内部所有 {@code <if>} 都不成立，自动省略整个 {@code WHERE} 关键字；
     *         如果第一个成立的条件自带前导 {@code AND}，{@code <where>} 会自动裁剪掉多余的 {@code AND}！
     * 【教学对照】这是 MyBatis 相比 JPA 方法名派生查询最具优势的典型场景——多可选条件动态拼装既直观又无冗余 SQL。
     */
    // 【注解】@Select：包裹 `<script>` 启用 MyBatis OGNL 动态 SQL 引擎（注意 XML 语义下 `>=` 必须转义为 `&gt;=`）
    @Select("""
            <script>
            SELECT id, category, name, proficiency, summary, display_order
            FROM t_skill
            <where>
                <if test="category != null and category != ''">
                    AND category = #{category}
                </if>
                <if test="minProficiency != null">
                    AND proficiency &gt;= #{minProficiency}
                </if>
            </where>
            ORDER BY display_order ASC, id ASC
            </script>
            """)
    List<SkillRecord> searchByCondition(
            // 【注解】@Param：显式绑定动态 SQL `<if test="category != null ...">` 与 `#{category}` 的分类参数
            @Param("category") String category,
            // 【注解】@Param：显式绑定动态 SQL `<if test="minProficiency != null">` 与 `#{minProficiency}` 的最低熟练度阈值
            @Param("minProficiency") Integer minProficiency
    );

    // =========================================================================
    // 【L2 分区二：写操作 CRUD（INSERT 主键回填 / 动态 <set> UPDATE / DELETE）】
    // =========================================================================

    /**
     * 【作用】新增一条技能记录，并把数据库生成的自增主键自动回填到入参 {@code record.id}。
     * 【原理】{@code @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")} 调用 JDBC
     *         {@code Statement.RETURN_GENERATED_KEYS} 获取刚插入的自增主键值并写入 POJO，
     *         返回值 {@code int} 为受影响行数（成功应为 1）。
     * 【性质】[MyBatis 新增标准范式]
     */
    // 【注解】@Insert：MyBatis 新增语句声明注解，将 POJO 各属性通过安全占位符 `#{...}` 写入 `t_skill` 表，返回受影响行数。
    @Insert("""
            INSERT INTO t_skill (category, name, proficiency, summary, display_order)
            VALUES (#{category}, #{name}, #{proficiency}, #{summary}, #{displayOrder})
            """)
    // 【注解】@Options：MyBatis 语句执行选项注解，开启 `useGeneratedKeys = true` 并在插入后自动把 DB 自增列 `keyColumn="id"` 回填至 `record.setId(...)`（`keyProperty="id"`）。
    // 【性质】[MyBatis 写链路强制搭配] 也是 SkillRecord 必须采用可变 POJO 而非不可变 Record 的直接原因。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(SkillRecord record);

    /**
     * 【作用】动态选择性更新（只更新非 null 字段，{@code <set>} 标签会自动裁剪末尾多余逗号）。
     * 【教学对照】相比 JPA 的「先 SELECT 查出实体 -> 修改字段 -> 等事务提交脏检查生成 UPDATE」，
     *             MyBatis 直接执行单条定向 UPDATE，少一次数据库往返查询，精准可控。
     */
    // 【注解】@Update：MyBatis 更新语句声明注解，结合 `<script><set>` 动态生成仅包含非空字段的定向 UPDATE SQL，返回受影响行数（0 表示目标不存在）。
    @Update("""
            <script>
            UPDATE t_skill
            <set>
                <if test="category != null">category = #{category},</if>
                <if test="name != null">name = #{name},</if>
                proficiency = #{proficiency},
                <if test="summary != null">summary = #{summary},</if>
                display_order = #{displayOrder}
            </set>
            WHERE id = #{id}
            </script>
            """)
    int updateDynamic(SkillRecord record);

    /**
     * 【作用】按主键精准删除单条技能记录，返回受影响行数（0 表示该 ID 不存在，由 Service 抛出 404 BusinessException）。
     */
    // 【注解】@Delete：MyBatis 删除语句声明注解，按主键精准删除 `t_skill` 行并返回受影响行数供 Service 校验 404。
    @Delete("DELETE FROM t_skill WHERE id = #{id}")
    // 【注解】@Param：显式绑定待删除技能主键参数 `#{id}`
    int deleteById(@Param("id") Long id);

    // =========================================================================
    // 【L2 分区三：统计与分组聚合报表（GROUP BY 直出 Java Record）】
    // =========================================================================

    /**
     * 【作用】统计技能总数（供 {@code ResumeService#getAnalytics} 汇总）。
     */
    // 【注解】@Select：执行 `COUNT(*)` 统计全表技能总条目数
    @Select("SELECT COUNT(*) FROM t_skill")
    long countAll();

    /**
     * 【作用】原生 SQL 分组聚合报表：按技能分类统计技能数量、平均熟练度与最高熟练度。
     * 【原理】MyBatis 3.5+/4 原生支持直接通过规范构造器映射不可变 Java 25 {@code record}（{@link SkillCategoryStatDto}），
     *         SQL 列的顺序与别名与 Record 字段顺序一一对应即可零转换直接产出只读统计 DTO！
     * 【性质】[MyBatis 报表查询最佳实践]
     */
    // 【注解】@Select：执行按分类 GROUP BY 聚合查询，直接映射为只读 Java Record 列表 `List<SkillCategoryStatDto>`
    @Select("""
            SELECT category,
                   COUNT(*) AS skill_count,
                   ROUND(AVG(CAST(proficiency AS DOUBLE PRECISION)), 1) AS avg_proficiency,
                   MAX(proficiency) AS max_proficiency
            FROM t_skill
            GROUP BY category
            ORDER BY avg_proficiency DESC, category ASC
            """)
    List<SkillCategoryStatDto> aggregateByCategory();
}
