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
 * 【文件定位】技能条目 MyBatis 4.0.1 数据访问接口（sp_svc_resume_mybatis/.../mapper/SkillMapper.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 数据访问（Mapper）层（操作表 {@code t_skill}）。
 * - 【作用与原理】
 *   负责技能列表的有序读取、动态条件筛选、新增主键回填、动态字段更新、删除以及按分类聚合统计。
 * - 【依赖来源】
 *   应用启动时，{@code mybatis-spring-boot-starter} 扫描本接口上的 {@code @Mapper}，通过 {@code MapperFactoryBean}
 *   创建 JDK 动态代理 Bean 注册进 Spring 容器，再经构造器注入到 {@code ResumeMybatisService} 中调用。
 * - 【对比学习】本接口与 {@code sp_svc_resume_jpa} 的 {@code SkillRepository} 完成完全相同的需求，集中展示 MyBatis 的 3 项优势：
 *   1. {@link #searchByCondition} 使用 {@code <script><where><if>} 动态裁剪未传入的可选过滤条件；
 *   2. {@link #updateDynamic} 使用 {@code <script><set><if>} 直接发一条更新 SQL，通过受影响行数判断是否存在，比 JPA 少一次前置查询；
 *   3. {@link #aggregateByCategory} 执行原生 {@code GROUP BY} 分组聚合 SQL，并直接按规范构造器生成只读 Java 25 {@code record} {@link SkillCategoryStatDto}。
 */
// 【注解】@Mapper（MyBatis 核心注解）：通知 `mybatis-spring-boot-starter` 通过 `MapperFactoryBean` 创建动态代理 Bean 并注册进 Spring 容器。
@Mapper
public interface SkillMapper {

    // =========================================================================
    // 【分区】一、全量有序查询、单条查询与 <script><where><if> 动态条件筛选
    // =========================================================================

    /**
     * 【作用与原理】按展示权重升序、主键升序查询全部技能条目，用于组装完整简历数据包。
     */
    // 【注解】@Select（MyBatis 查询注解）：查询全表技能列表，`display_order` 等蛇形列名由全局配置自动填入 `SkillEntity` 驼峰属性。
    @Select("""
            SELECT id, category, name, proficiency, summary, display_order
            FROM t_skill
            ORDER BY display_order ASC, id ASC
            """)
    List<SkillEntity> findAllOrdered();

    /**
     * 【作用与原理】按主键查询单条技能记录，不存在时直接返回 {@code Optional.empty()}。
     */
    // 【注解】@Select（MyBatis 查询注解）：按主键查询单条技能记录，使用 `#{id}` 预编译占位符防止 SQL 注入。
    @Select("""
            SELECT id, category, name, proficiency, summary, display_order
            FROM t_skill
            WHERE id = #{id}
            """)
    // 【注解】@Param("id")（MyBatis 参数命名注解）：显式命名主键形参为 `"id"` 供 SQL 中的 `#{id}` 引用。
    Optional<SkillEntity> findById(@Param("id") Long id);

    /**
     * 【作用与原理】使用 MyBatis 的 {@code <script><where><if>} 动态拼接查询条件：当两个条件都未传时自动省略 {@code WHERE}，
     * 当只有第二个条件生效时自动去掉开头多余的 {@code AND}。
     * 【避坑提醒】在 {@code <script>} XML 语法中，大于等于符号 {@code >=} 必须转义写成 {@code &gt;=}，否则 XML 解析器会报语法错误；
     * 同时所有条件值必须写成 {@code #{...}} 预编译占位符，严禁写成直接拼接的 {@code ${...}}。
     */
    // 【注解】@Select（MyBatis 查询注解）：配合 `<script>` 标签启用动态 SQL 解析，根据入参是否为空裁剪筛选条件。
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
            // 【注解】@Param("category")（MyBatis 参数命名注解）：命名可选分类条件，供 `<if test="category != null ...">` 和 `#{category}` 共用。
            @Param("category") String category,
            // 【注解】@Param("minProficiency")（MyBatis 参数命名注解）：命名可选最低熟练度条件，为 null 时该过滤分支会被整段跳过。
            @Param("minProficiency") Integer minProficiency
    );

    // =========================================================================
    // 【分区】二、写操作（新增主键回填 / 动态 <set> 更新 / 按主键删除）
    // =========================================================================

    /**
     * 【作用与原理】向 {@code t_skill} 插入一条新技能记录，并把数据库自增生成的主键自动回填到入参 {@code entity.id}。
     */
    // 【注解】@Insert（MyBatis 插入注解）：声明插入单条技能记录的预编译 SQL，返回受影响行数（成功应为 1）。
    @Insert("""
            INSERT INTO t_skill (category, name, proficiency, summary, display_order)
            VALUES (#{category}, #{name}, #{proficiency}, #{summary}, #{displayOrder})
            """)
    // 【注解】@Options（MyBatis 执行选项注解）：开启 `useGeneratedKeys = true`，插入完成后自动调用 `setId` 把新主键写回入参对象。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(SkillEntity entity);

    /**
     * 【作用与原理】使用 {@code <script><set>} 动态拼装更新列并自动清除末尾多余逗号；
     * 直接根据受影响行数（{@code 0} 表示主键不存在）决定是否抛出 404，比 JPA 更新前先查一次数据库少一次网络往返。
     */
    // 【注解】@Update（MyBatis 更新注解）：结合 `<script><set>` 动态更新非空文本字段以及熟练度与排序权重，返回受影响行数。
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
     * 【作用与原理】按主键删除单条技能记录，返回受影响行数供 Service 判断目标是否存在。
     */
    // 【注解】@Delete（MyBatis 删除注解）：按主键精准删除 `t_skill` 中的单条记录。
    @Delete("DELETE FROM t_skill WHERE id = #{id}")
    // 【注解】@Param("id")（MyBatis 参数命名注解）：显式命名待删除技能主键为 `"id"` 供 `#{id}` 使用。
    int deleteById(@Param("id") Long id);

    // =========================================================================
    // 【分区】三、统计与分组聚合报表（原生 GROUP BY 直接构造 Java Record）
    // =========================================================================

    /**
     * 【作用与原理】统计当前技能表的总条目数，供 {@code ResumeMybatisService#getAnalytics} 汇总返回。
     */
    // 【注解】@Select（MyBatis 查询注解）：执行 `COUNT(*)` 统计全表技能总条数。
    @Select("SELECT COUNT(*) FROM t_skill")
    long countAll();

    /**
     * 【作用与原理】使用原生 SQL 按技能分类分组统计条数、平均熟练度（保留 1 位小数）和最高熟练度，并按平均熟练度降序输出；
     * 查询列顺序与不可变 Java 25 {@code record} {@link SkillCategoryStatDto} 的规范构造器参数一一对应，MyBatis 可以直接构造只读结果列表，无需额外转换代码。
     * 【避坑提醒】PostgreSQL 17 中带小数位参数的 {@code ROUND(x, 1)} 只接受 {@code NUMERIC} 类型（直接传 {@code DOUBLE PRECISION} 会报函数不存在），
     * 因此必须写成 {@code ROUND(CAST(AVG(proficiency) AS NUMERIC), 1)}，这样在 PostgreSQL 17 和 H2（PostgreSQL 模式）上都能稳定运行。
     */
    // 【注解】@Select（MyBatis 查询注解）：执行原生 `GROUP BY` 聚合查询并直接映射为 `List<SkillCategoryStatDto>`，与 JPA 接口投影形成对照。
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
