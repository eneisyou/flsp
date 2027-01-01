// 声明本接口所属包路径，位于纯 MyBatis 简历业务模块的数据访问（Mapper）包下
package me.eneisyou.jaxp.svc_resume_mybatis.mapper;

// 引入履历时间线实体类（同模块 entity/ExperienceEntity.java），作为查询结果映射目标与插入参数
import me.eneisyou.jaxp.svc_resume_mybatis.entity.ExperienceEntity;
// 引入 MyBatis 删除 SQL 注解
import org.apache.ibatis.annotations.Delete;
// 引入 MyBatis 插入 SQL 注解
import org.apache.ibatis.annotations.Insert;
// 引入 MyBatis 接口标记注解，通知 mybatis-spring-boot-starter 生成动态代理 Bean
import org.apache.ibatis.annotations.Mapper;
// 引入 MyBatis 语句执行选项注解（用于开启自增主键回填）
import org.apache.ibatis.annotations.Options;
// 引入 MyBatis 形参显式命名注解，将 Java 形参与 SQL 中的 #{name} 占位符绑定
import org.apache.ibatis.annotations.Param;
// 引入 MyBatis 查询 SQL 注解
import org.apache.ibatis.annotations.Select;

// 引入 JDK List 集合，承载有序履历列表查询结果
import java.util.List;
// 引入 JDK Optional，承载按主键查询可能不存在的单条记录结果
import java.util.Optional;

/**
 * 【文件定位】履历时间线 MyBatis 4.0.1 数据访问接口（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/ExperienceMapper.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据访问（Mapper）层（操作表 {@code resume.t_experience}）。
 * - 【作用与原理】
 *   使用显式标准 SQL 完成履历时间线的有序全量查询、按主键查询、自增主键回填插入与按主键删除。
 *   所有 SQL 均显式带 Schema 前缀 {@code resume.t_experience}，确保模块化单体共享同一 PostgreSQL 数据源连接池时严格限定在 {@code resume} Schema 内。
 * - 【依赖来源】
 *   本接口没有手写实现类：应用启动时，{@code mybatis-spring-boot-starter}（在 {@code spring/svc_resume_mybatis/pom.xml} 声明）
 *   扫描主包下带 {@code @Mapper} 的接口，通过 {@code MapperFactoryBean} 为本接口生成 JDK 动态代理对象并注册为 Spring Bean，
 *   底层通过 {@code SqlSessionTemplate} 执行 SQL 并自动参与 Spring 的 {@code @Transactional} JDBC 事务；
 *   随后由 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java} 通过构造器注入调用。
 * - 【调用链路】
 *   {@code ResumeController#getBundle}（或同进程 {@code ResumeModuleApi#getBundle}） -&gt; {@code ResumeMybatisService#getBundle}
 *   -&gt; {@code ResumeCacheManager#getOrLoadBundle}（缓存未命中时回调） -&gt; 本接口 [#findAllOrdered()]
 *   -&gt; JDBC 查询 {@code resume.t_experience} -&gt; 映射为 {@link ExperienceEntity} 列表。
 * - 【对比学习】
 *   对应对照组 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/repository/ExperienceRepository.java}，
 *   两边均采用 {@code ORDER BY display_order ASC, id ASC}，保证首屏接口 {@code GET /api/v1/resume/bundle} 返回的时间线顺序完全一致。
 */
// 【注解】@Mapper（来自 MyBatis）：
//   1. 作用与效果：标记本接口为 MyBatis Mapper，Spring Boot 启动时由 `MybatisAutoConfiguration` 自动为其注册 `MapperFactoryBean` 动态代理 Bean。
//   2. 等效替代：在启动类或配置类上统一贴 `@MapperScan("me.eneisyou.jaxp.svc_resume_mybatis.mapper")`（无需逐个写 `@Mapper`）；
//      在多模块单体架构下，逐接口显式标注 `@Mapper` 可避免启动类硬编码扫描路径，也更利于 GraalVM AOT 精准识别。
// 【规则级别】《框架强制》 本项目未配置全局 `@MapperScan`，每个 MyBatis 接口都必须标注 `@Mapper`，否则无法注入到 Service。
@Mapper
public interface ExperienceMapper {

    // =========================================================================
    // 【分区】履历时间线有序查询与基础增删 SQL（全部走 #{...} 预编译参数防注入）
    // =========================================================================

    /**
     * 【作用与原理】先按 {@code display_order} 升序、再按主键 {@code id} 升序查询 {@code resume.t_experience} 全表履历节点，
     * 保证当两条履历排序权重相同时返回顺序仍然确定且可重复。
     *
     * @return 按展示顺序排列的 {@link ExperienceEntity} 列表（定义于同模块 {@code entity/ExperienceEntity.java}）
     */
    // 【注解】@Select（来自 MyBatis）：
    //   1. 作用与效果：将下方 Java 文本块中的 SQL 绑定到本方法；执行后依赖全局 `map-underscore-to-camel-case: true`
    //      将 `highlights_csv`、`camera_preset`、`display_order` 自动填入 `ExperienceEntity` 的驼峰属性。
    //   2. 等效替代：在 XML Mapper 文件（`ExperienceMapper.xml`）中编写 `<select id="findAllOrdered">...</select>`；
    //      对于无复杂嵌套结果映射的清晰 SQL，注解写法与接口方法共处一处，更便于阅读和维护。
    @Select("""
            SELECT id, period, organization, role, icon,
                   highlights_csv, camera_preset, display_order
            FROM resume.t_experience
            ORDER BY display_order ASC, id ASC
            """)
    List<ExperienceEntity> findAllOrdered();

    /**
     * 【作用与原理】按主键查询单条履历记录；记录不存在时 MyBatis 自动返回 {@code Optional.empty()}，避免调用方判空遗漏。
     * 【避坑提醒】SQL 中必须使用 <code>#{id}</code>（编译为 JDBC {@code PreparedStatement} 的 {@code ?} 占位符防 SQL 注入），严禁写成字符串拼接的 <code>${id}</code>。
     *
     * @param id 待查询的履历主键，对应数据库列 {@code resume.t_experience.id}（来源于调用方传入的 {@code Long} 主键值）
     * @return 命中时为包含 {@link ExperienceEntity} 的 {@code Optional}，未命中时为 {@code Optional.empty()}
     */
    // 【注解】@Select（来自 MyBatis）：声明按主键查询单条记录的预编译 SQL，MyBatis 4 原生支持将可空单行结果包装为 `Optional<ExperienceEntity>`；
    //   等效替代为 XML 中的 `<select id="findById">` 配置。
    @Select("""
            SELECT id, period, organization, role, icon,
                   highlights_csv, camera_preset, display_order
            FROM resume.t_experience
            WHERE id = #{id}
            """)
    Optional<ExperienceEntity> findById(
            // 待查询履历主键（对应表列 `resume.t_experience.id`，类型为 JDK Long，由调用方传入）
            // 【注解】@Param("id")（来自 MyBatis）：
            //   1. 作用与效果：显式将当前形参绑定为 MyBatis 参数名 `"id"`，供 SQL 中的 `#{id}` 精确解析。
            //   2. 等效替代：依赖 `put-tool` 开启的 `-parameters` 编译选项自动保留形参名；显式写 `@Param` 可防止重构形参名或切换编译器参数导致 SQL 参数绑定失败。
            @Param("id") Long id
    );

    /**
     * 【作用与原理】向 {@code resume.t_experience} 插入一条新履历记录，并通过 JDBC 自增主键机制把数据库生成的 {@code id} 自动回填到入参 {@code entity.id}。
     * 【避坑提醒】开启 {@code useGeneratedKeys = true} 后，MyBatis 会通过反射调用入参的 {@code setId(Long)}，因此入参必须是可变类 {@link ExperienceEntity}，不能是 {@code record}。
     *
     * @param entity 待插入的履历实体对象（定义于同模块 {@code entity/ExperienceEntity.java}），插入成功后其 {@code id} 字段会被数据库自增主键原地回填
     * @return 数据库受影响的行数（正常插入成功返回 {@code 1}）
     */
    // 【注解】@Insert（来自 MyBatis）：
    //   1. 作用与效果：执行 `INSERT INTO resume.t_experience ...` 预编译插入语句，所有属性均经 `#{...}` 占位符安全传参，返回受影响行数。
    //   2. 等效替代：XML Mapper 中的 `<insert id="insert" useGeneratedKeys="true" keyProperty="id">`。
    @Insert("""
            INSERT INTO resume.t_experience (
                period, organization, role, icon, highlights_csv, camera_preset, display_order
            ) VALUES (
                #{period}, #{organization}, #{role}, #{icon}, #{highlightsCsv}, #{cameraPreset}, #{displayOrder}
            )
            """)
    // 【注解】@Options（来自 MyBatis）：
    //   1. 作用与效果：`useGeneratedKeys = true` 启用 JDBC `Statement.RETURN_GENERATED_KEYS`，插入成功后自动读取数据库 `id` 列（`keyColumn = "id"`）并调用 `entity.setId(...)` 写入 Java 属性（`keyProperty = "id"`）。
    //   2. 等效替代：使用 `@SelectKey` 显式执行 `SELECT currval(...)`（特定数据库方言，移植性差）或 XML `<insert>` 标签上的同名属性；`@Options` 同时兼容 PostgreSQL 17 和 H2。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(
            // 待写入 `resume.t_experience` 的可变履历实体对象，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/ExperienceEntity.java`
            ExperienceEntity entity
    );

    /**
     * 【作用与原理】按主键直接删除单条履历记录，返回受影响行数供调用方判断目标是否存在（{@code 0} 表示主键不存在）。
     *
     * @param id 待删除履历的主键，对应数据库列 {@code resume.t_experience.id}（来源于调用方传入的 {@code Long} 主键值）
     * @return 实际删除的数据库行数（删除成功为 {@code 1}，不存在为 {@code 0}）
     */
    // 【注解】@Delete（来自 MyBatis）：
    //   1. 作用与效果：执行按主键删除的预编译 `DELETE` 语句并返回受影响行数，无需先查再删。
    //   2. 等效替代：XML Mapper 中的 `<delete id="deleteById">`。
    @Delete("DELETE FROM resume.t_experience WHERE id = #{id}")
    int deleteById(
            // 待删除履历的主键（对应表列 `resume.t_experience.id`，类型为 JDK Long，由调用方传入）
            // 【注解】@Param("id")（来自 MyBatis）：将形参显式命名为 `"id"`，与 SQL 中的 `#{id}` 绑定；等效替代依赖 `-parameters` 隐式形参名。
            @Param("id") Long id
    );
}
