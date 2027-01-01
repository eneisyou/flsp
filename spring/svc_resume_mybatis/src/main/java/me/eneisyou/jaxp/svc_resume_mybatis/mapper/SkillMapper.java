// 声明本接口所属包路径，位于纯 MyBatis 简历业务模块的数据访问（Mapper）包下
package me.eneisyou.jaxp.svc_resume_mybatis.mapper;

// 引入不可变技能分类统计记录 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillCategoryStatDto;
// 引入技能实体类（同模块 entity/SkillEntity.java），作为查询映射目标与写操作入参
import me.eneisyou.jaxp.svc_resume_mybatis.entity.SkillEntity;
// 引入 MyBatis 删除 SQL 注解
import org.apache.ibatis.annotations.Delete;
// 引入 MyBatis 插入 SQL 注解
import org.apache.ibatis.annotations.Insert;
// 引入 MyBatis 接口标记注解，通知 mybatis-spring-boot-starter 生成动态代理 Bean
import org.apache.ibatis.annotations.Mapper;
// 引入 MyBatis 语句执行选项注解（用于开启自增主键回填）
import org.apache.ibatis.annotations.Options;
// 引入 MyBatis 形参显式命名注解，将 Java 形参与动态 SQL 条件表达式和 #{...} 占位符绑定
import org.apache.ibatis.annotations.Param;
// 引入 MyBatis 查询 SQL 注解
import org.apache.ibatis.annotations.Select;
// 引入 MyBatis 更新 SQL 注解
import org.apache.ibatis.annotations.Update;

// 引入 JDK List 集合，承载有序技能列表和聚合报表结果
import java.util.List;
// 引入 JDK Optional，承载按主键查询可能不存在的单条记录结果
import java.util.Optional;

/**
 * 【文件定位】技能条目 MyBatis 4.0.1 数据访问接口（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/SkillMapper.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据访问（Mapper）层（操作表 {@code resume.t_skill}）。
 * - 【作用与原理】
 *   承担表 {@code resume.t_skill} 的有序全量读取、单条读取、动态条件筛选、自增主键回填插入、动态 {@code <set>} 更新、
 *   按主键删除以及原生 {@code GROUP BY} 分类聚合统计。
 * - 【依赖来源】
 *   本接口无手写实现类：启动时由 {@code mybatis-spring-boot-starter} 扫描 {@code @Mapper} 并通过 {@code MapperFactoryBean}
 *   注册为 JDK 动态代理 Bean，随后由 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java}
 *   通过构造器自动注入调用。
 * - 【对比学习】与对照组 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/repository/SkillRepository.java} 完成完全一致的业务需求，
 *   同时集中展示 MyBatis 的 3 项典型能力：
 *   1. [#searchByCondition(String, Integer)]：用 {@code <script><where><if>} 按入参动态裁剪过滤条件，对比 JPA 的 {@code JpaSpecificationExecutor}；
 *   2. [#updateDynamic(SkillEntity)]：用 {@code <script><set><if>} 单条 SQL 直接更新并凭受影响行数判断 404，比 JPA 先查再改少一次往返；
 *   3. [#aggregateByCategory()]：用原生 {@code GROUP BY} SQL 按列顺序直接构造不可变 Java 25 {@code record} {@link SkillCategoryStatDto}，对比 JPA 的接口投影。
 */
// 【注解】@Mapper（来自 MyBatis）：
//   1. 作用与效果：指示 MyBatis Spring Boot 4 自动配置为本接口生成动态代理 Bean 并注册进 Spring 容器。
//   2. 等效替代：在启动类或配置类上声明 `@MapperScan("me.eneisyou.jaxp.svc_resume_mybatis.mapper")`；逐接口标注对模块化单体与 AOT 更清晰可控。
@Mapper
public interface SkillMapper {

    // =========================================================================
    // 【分区】一、全量有序查询、单条主键查询与 <script><where><if> 动态条件筛选
    // =========================================================================

    /**
     * 【作用与原理】按 {@code display_order} 升序、主键 {@code id} 升序查询 {@code resume.t_skill} 全表技能列表，供组装完整简历聚合包使用。
     *
     * @return 按展示顺序排列的 {@link SkillEntity} 列表（定义于同模块 {@code entity/SkillEntity.java}）
     */
    // 【注解】@Select（来自 MyBatis）：执行全表有序查询，蛇形列 `display_order` 由全局驼峰开关自动映射到 `displayOrder`；
    //   等效替代为 XML Mapper 中的 `<select id="findAllOrdered">`。
    @Select("""
            SELECT id, category, name, proficiency, summary, display_order
            FROM resume.t_skill
            ORDER BY display_order ASC, id ASC
            """)
    List<SkillEntity> findAllOrdered();

    /**
     * 【作用与原理】按主键查询单条技能记录，不存在时直接返回 {@code Optional.empty()}。
     *
     * @param id 待查询技能主键，对应列 {@code resume.t_skill.id}（源自 {@code ResumeController#getSkillById} 的 {@code @PathVariable Long id}）
     * @return 命中时返回包含 {@link SkillEntity} 的 {@code Optional}，不存在时返回 {@code Optional.empty()}
     */
    // 【注解】@Select（来自 MyBatis）：使用预编译参数 `#{id}` 防止 SQL 注入；等效替代为 XML `<select id="findById">`。
    @Select("""
            SELECT id, category, name, proficiency, summary, display_order
            FROM resume.t_skill
            WHERE id = #{id}
            """)
    Optional<SkillEntity> findById(
            // 待查询技能主键（对应列 `resume.t_skill.id`，类型为 JDK Long，由 `ResumeMybatisService#getSkillById` 传入）
            // 【注解】@Param("id")（来自 MyBatis）：将形参显式命名为 `"id"` 供 SQL `#{id}` 使用；等效替代依赖 `-parameters` 隐式形参名。
            @Param("id") Long id
    );

    /**
     * 【作用与原理】使用 MyBatis {@code <script><where><if>} 动态拼装查询条件：
     * 当两个可选参数均未传入时，{@code <where>} 自动省略整个 {@code WHERE} 子句；当只有第二个条件生效时，{@code <where>} 自动剔除开头多余的 {@code AND}。
     * 【避坑提醒】{@code <script>} 内部按 XML 语法解析，因此大于等于符号 {@code >=} 必须转义写为 {@code &gt;=}，否则启动解析 SQL 时会报错；
     * 同时所有参数值必须使用 <code>#{...}</code> 预编译占位符，严禁写成直接拼接的 <code>${...}</code>。
     *
     * @param category 可选技能分类精准匹配条件（已由 {@code ResumeMybatisService#listSkills} 去除空白并把空串归一化为 {@code null}），对应列 {@code resume.t_skill.category}
     * @param minProficiency 可选最低熟练度下限（{@code Integer} 包装类型，缺省为 {@code null} 时跳过该过滤分支），对应列 {@code resume.t_skill.proficiency}
     * @return 符合筛选条件的 {@link SkillEntity} 有序列表
     */
    // 【注解】@Select（来自 MyBatis）：
    //   1. 作用与效果：外层包裹 `<script>...</script>` 激活 MyBatis XML 动态 SQL 引擎，在运行期根据参数非空情况动态生成预编译 SQL。
    //   2. 等效替代：在独立 `SkillMapper.xml` 文件中写 `<select id="searchByCondition">`，或使用 `@SelectProvider` 配合 Java `SQL` 构建器类编写动态 SQL；
    //      对于条件数量适中的查询，注解内嵌 `<script>` 无需维护额外 XML 文件。
    @Select("""
            <script>
            SELECT id, category, name, proficiency, summary, display_order
            FROM resume.t_skill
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
            // 可选技能分类筛选条件（类型为 JDK String，源自 HTTP 查询参数 `?category=...`，经 `ResumeMybatisService#listSkills` 归一化）
            // 【注解】@Param("category")（来自 MyBatis）：供 OGNL 条件表达式 `category != null and category != ''` 与预编译占位符 `#{category}` 共用。
            @Param("category") String category,
            // 可选最低熟练度下限（类型为 JDK Integer，源自 HTTP 查询参数 `?minProficiency=...`；为 `null` 时整段 `<if>` 分支会被跳过）
            // 【注解】@Param("minProficiency")（来自 MyBatis）：供 OGNL 条件表达式 `minProficiency != null` 与预编译占位符 `#{minProficiency}` 共用。
            @Param("minProficiency") Integer minProficiency
    );

    // =========================================================================
    // 【分区】二、写操作（自增主键回填新增 / <script><set> 动态更新 / 按主键删除）
    // =========================================================================

    /**
     * 【作用与原理】向 {@code resume.t_skill} 插入一条新技能记录，并通过 JDBC 自增键回填机制将生成的 {@code id} 写入入参 {@code entity.id}。
     *
     * @param entity 待插入的技能可变实体对象（定义于同模块 {@code entity/SkillEntity.java}），由 {@code ResumeMybatisService#createSkill} 构建传入
     * @return 数据库受影响的行数（正常插入成功返回 {@code 1}）
     */
    // 【注解】@Insert（来自 MyBatis）：执行全字段插入的预编译 SQL；等效替代为 XML `<insert id="insert">`。
    @Insert("""
            INSERT INTO resume.t_skill (category, name, proficiency, summary, display_order)
            VALUES (#{category}, #{name}, #{proficiency}, #{summary}, #{displayOrder})
            """)
    // 【注解】@Options（来自 MyBatis）：开启 `useGeneratedKeys = true`，插入成功后自动调用 `entity.setId(...)` 回填数据库自增主键；
    //   等效替代为 XML `<insert>` 标签上的同名属性。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(
            // 待插入的技能可变实体对象，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/SkillEntity.java`
            SkillEntity entity
    );

    /**
     * 【作用与原理】使用 {@code <script><set><if>} 动态生成 {@code SET} 子句并自动去除末尾多余逗号；
     * 直接发出单条 {@code UPDATE} 并根据返回的受影响行数（{@code 0} 表示主键不存在）判定 404，比 JPA “先 {@code findById} 再 {@code save}” 少一次数据库往返。
     *
     * @param entity 包含目标主键 {@code id} 和待更新字段的技能实体对象（定义于同模块 {@code entity/SkillEntity.java}），由 {@code ResumeMybatisService#updateSkill} 构建传入
     * @return 数据库受影响的行数（更新成功返回 {@code 1}，主键不存在返回 {@code 0}）
     */
    // 【注解】@Update（来自 MyBatis）：结合 `<script><set>` 动态裁剪非空文本字段并始终更新熟练度与排序权重；
    //   等效替代为 XML `<update id="updateDynamic">` 或 `@UpdateProvider`。
    @Update("""
            <script>
            UPDATE resume.t_skill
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
    int updateDynamic(
            // 包含主键 `id` 及更新后字段值的技能实体对象，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/SkillEntity.java`
            SkillEntity entity
    );

    /**
     * 【作用与原理】按主键直接删除单条技能记录，返回受影响行数供 {@code ResumeMybatisService#deleteSkill} 判断记录是否存在。
     *
     * @param id 待删除技能的主键，对应列 {@code resume.t_skill.id}（源自 {@code ResumeController#deleteSkill} 的 {@code @PathVariable Long id}）
     * @return 实际删除的行数（删除成功返回 {@code 1}，记录不存在返回 {@code 0}）
     */
    // 【注解】@Delete（来自 MyBatis）：执行按主键删除的预编译 SQL；等效替代为 XML `<delete id="deleteById">`。
    @Delete("DELETE FROM resume.t_skill WHERE id = #{id}")
    int deleteById(
            // 待删除技能主键（对应列 `resume.t_skill.id`，类型为 JDK Long，由 `ResumeMybatisService#deleteSkill` 传入）
            // 【注解】@Param("id")（来自 MyBatis）：显式绑定为 `"id"` 供 SQL `#{id}` 使用。
            @Param("id") Long id
    );

    // =========================================================================
    // 【分区】三、统计与原生 GROUP BY 分组聚合报表（直接构造 Java 25 Record）
    // =========================================================================

    /**
     * 【作用与原理】统计 {@code resume.t_skill} 表中的技能总条目数，供 {@code ResumeMybatisService#getAnalytics} 汇总返回。
     *
     * @return 全表技能总条数
     */
    // 【注解】@Select（来自 MyBatis）：执行 `COUNT(*)` 统计全表技能数量；等效替代为 XML `<select id="countAll">`。
    @Select("SELECT COUNT(*) FROM resume.t_skill")
    long countAll();

    /**
     * 【作用与原理】使用原生 SQL 按技能分类分组统计条数、平均熟练度（四舍五入保留 1 位小数）与最高熟练度，并按平均熟练度降序输出；
     * 4 个查询列的顺序和类型与不可变 Java 25 {@code record} {@link SkillCategoryStatDto}
     * （定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java}）的规范构造器参数一一对应，
     * MyBatis 4 可以直接实例化只读 {@code record} 列表，无需额外实体类或手工转换代码。
     * 【避坑提醒】PostgreSQL 17 中双参数 {@code ROUND(x, 1)} 只接受 {@code NUMERIC} 类型（直接传 {@code DOUBLE PRECISION} 会报函数签名不存在错误），
     * 因此必须写成 {@code ROUND(CAST(AVG(proficiency) AS NUMERIC), 1)}，这样在 PostgreSQL 17 和 H2（PostgreSQL 模式）上均能正确运行，
     * 并由 {@code spring/svc_resume_mybatis/vmodel/e_sit/java/me/eneisyou/jaxp/svc_resume_mybatis/ResumeMybatisSystemIT.java} 在真实 PostgreSQL 17 容器中验证。
     *
     * @return 按平均熟练度降序、分类名升序排列的 {@link SkillCategoryStatDto} 统计列表
     */
    // 【注解】@Select（来自 MyBatis）：执行原生 `GROUP BY` 聚合查询并按规范构造器直接映射为 `List<SkillCategoryStatDto>`；
    //   等效替代为 XML 中配合 `<resultMap><constructor>` 显式声明构造器列映射。
    @Select("""
            SELECT category,
                   COUNT(*) AS skill_count,
                   ROUND(CAST(AVG(proficiency) AS NUMERIC), 1) AS avg_proficiency,
                   MAX(proficiency) AS max_proficiency
            FROM resume.t_skill
            GROUP BY category
            ORDER BY avg_proficiency DESC, category ASC
            """)
    List<SkillCategoryStatDto> aggregateByCategory();
}
