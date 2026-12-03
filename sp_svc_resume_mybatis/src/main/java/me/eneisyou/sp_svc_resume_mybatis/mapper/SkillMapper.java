package me.eneisyou.sp_svc_resume_mybatis.mapper;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillCategoryStatDto;
import me.eneisyou.sp_svc_resume_mybatis.entity.SkillEntity;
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
 * 【L1 文件定位】技能矩阵 MyBatis 4.0.1 数据访问 Mapper 接口（展示动态 SQL 与原生 GROUP BY 报表直出 Record）
 * <p>
 * - 控制变量对照核心文件：
 *   本接口与 {@code sp_svc_resume_jpa} 中的 {@code SkillRepository} 完成完全一致的业务功能，却集中体现了 MyBatis 最具代表性的三大优势：
 *   1) {@link #searchByCondition} 使用 {@code <script><where><if>} 动态裁剪可选查询条件，不需要把空参数传进数据库里做恒真判断；
 *   2) {@link #updateDynamic} 使用 {@code <script><set><if>} 直接发一条定向 {@code UPDATE}，根据影响行数判断是否存在，比 JPA 少一次前置查询；
 *   3) {@link #aggregateByCategory} 执行原生 {@code GROUP BY} 分组聚合 SQL 并直接通过规范构造器映射为只读 Java 25 Record {@link SkillCategoryStatDto}！
 * - 上下游引用：操作纯 POJO {@link SkillEntity}，由 {@code ResumeMybatisService} 调用，支撑 {@code /api/v1/resume/skills} 与 {@code /analytics}。
 */
// 【注解】@Mapper：声明本接口为 MyBatis 数据访问代理，由 mybatis-spring-boot-starter 在启动期自动注册到 Spring 容器。
@Mapper
public interface SkillMapper {

    // =========================================================================
    // 【L2 分区一：有序全量查询、单条查询与 <script><where><if> 动态条件筛选】
    // =========================================================================

    /**
     * 【作用】按展示权重升序、主键升序查询全部技能条目，用于组装首屏全量简历数据包。
     */
    // 【注解】@Select：使用 Java 文本块编写整洁的多行标准 SQL 查询全表技能列表，蛇形列名 display_order 自动映射为驼峰属性 displayOrder。
    @Select("""
            SELECT id, category, name, proficiency, summary, display_order
            FROM t_skill
            ORDER BY display_order ASC, id ASC
            """)
    List<SkillEntity> findAllOrdered();

    /**
     * 【作用】按主键查询单条技能条目，查无记录时自动返回 {@code Optional.empty()}。
     */
    // 【注解】@Select：按主键精准查询单条技能记录，使用 #{id} 预编译占位符确保零 SQL 注入风险。
    @Select("""
            SELECT id, category, name, proficiency, summary, display_order
            FROM t_skill
            WHERE id = #{id}
            """)
    // 【注解】@Param：显式把查询主键形参命名为 "id" 供上方 SQL 中的 #{id} 占位符精准读取。
    Optional<SkillEntity> findById(@Param("id") Long id);

    /**
     * 【作用】利用 MyBatis 招牌的 {@code <script><where><if>} 引擎按可选分类和可选最低熟练度动态拼接 WHERE 子句；
     *         当两个条件都未传时 {@code <where>} 会自动省掉 WHERE 关键字，当只有第二个条件成立时会自动去掉开头的 AND！
     */
    // 【注解】@Select：用 <script> 标签开启 MyBatis 动态 SQL 解析能力，注意 XML 语法下大于等于符号必须转义写作 &gt;= 以防解析报错。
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
    List<SkillEntity> searchByCondition(
            // 【注解】@Param：将可选分类条件显式命名为 "category"，供上方动态 <if test="category != null ..."> 与 #{category} 共同引用。
            @Param("category") String category,
            // 【注解】@Param：将可选最低熟练度阈值显式命名为 "minProficiency"，为 null 时 MyBatis 会把该过滤分支整段裁剪掉。
            @Param("minProficiency") Integer minProficiency
    );

    // =========================================================================
    // 【L2 分区二：写操作 CRUD（INSERT 主键回填 / 动态 <set> UPDATE / DELETE）】
    // =========================================================================

    /**
     * 【作用】向 {@code t_skill} 插入一条新技能记录，并通过 JDBC 自动把数据库生成的自增主键写回到入参对象 {@code entity.id}。
     */
    // 【注解】@Insert：声明向 t_skill 表插入单条技能记录的预编译 SQL 语句，返回受影响行数（正常插入成功应为 1）。
    @Insert("""
            INSERT INTO t_skill (category, name, proficiency, summary, display_order)
            VALUES (#{category}, #{name}, #{proficiency}, #{summary}, #{displayOrder})
            """)
    // 【注解】@Options：开启数据库自增主键回填功能，将新生成的主键值自动写回到入参 SkillEntity 的 id 字段中。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(SkillEntity entity);

    /**
     * 【作用】使用 {@code <script><set>} 执行动态选择性更新，自动剔除末尾多余逗号；
     *         直接返回受影响行数（若为 0 说明主键不存在），省去 JPA 更新前先查一次数据库的额外网络往返。
     */
    // 【注解】@Update：结合 <script><set> 动态组装 UPDATE 语句，仅更新非空文本字段及最新熟练度与排序权重，返回实际更新的行数。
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
    int updateDynamic(SkillEntity entity);

    /**
     * 【作用】按主键删除单条技能记录，返回受影响行数供 Service 层判断是否需要抛出 404 业务异常。
     */
    // 【注解】@Delete：按主键精准删除 t_skill 表中的单条记录并返回受影响行数。
    @Delete("DELETE FROM t_skill WHERE id = #{id}")
    // 【注解】@Param：显式命名待删除技能主键为 "id"，供 SQL 占位符 #{id} 读取。
    int deleteById(@Param("id") Long id);

    // =========================================================================
    // 【L2 分区三：统计与分组聚合报表（原生 SQL GROUP BY 直接构造 Java Record）】
    // =========================================================================

    /**
     * 【作用】统计当前数据库里的技能总条目数，供 {@code ResumeMybatisService#getAnalytics} 汇总使用。
     */
    // 【注解】@Select：统计 t_skill 全表技能总条数，返回 long 类型结果。
    @Select("SELECT COUNT(*) FROM t_skill")
    long countAll();

    /**
     * 【作用】使用原生 SQL 按技能分类分组统计技能条数、平均熟练度（保留 1 位小数）与最高熟练度，并按平均熟练度降序输出。
     * 【数据库兼容关键细节】PostgreSQL 17 严格要求带小数位参数的 {@code ROUND(x, 1)} 必须接收 {@code NUMERIC} 类型（传入 {@code DOUBLE PRECISION} 会报错），
     *   因此显式写成 {@code ROUND(CAST(AVG(proficiency) AS NUMERIC), 1)}，同时 100% 兼容真实 PostgreSQL 17 与 H2（PostgreSQL 模式）！
     * 【MyBatis 特性】查询列的顺序和类型与不可变 Java 25 Record {@link SkillCategoryStatDto} 规范构造器一一对齐，MyBatis 直接产出只读 DTO 零中间转换。
     */
    // 【注解】@Select：执行原生 GROUP BY 分类聚合查询并直接映射为不可变 Java Record 列表 List<SkillCategoryStatDto>，与 JPA 接口投影方式形成对照。
    @Select("""
            SELECT category,
                   COUNT(*) AS skill_count,
                   ROUND(CAST(AVG(proficiency) AS NUMERIC), 1) AS avg_proficiency,
                   MAX(proficiency) AS max_proficiency
            FROM t_skill
            GROUP BY category
            ORDER BY avg_proficiency DESC, category ASC
            """)
    List<SkillCategoryStatDto> aggregateByCategory();
}
