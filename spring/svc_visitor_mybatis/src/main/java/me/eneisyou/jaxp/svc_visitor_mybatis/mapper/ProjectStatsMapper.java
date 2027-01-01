// 声明本接口所属包路径，位于纯 MyBatis 访客业务模块的数据访问（Mapper）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.mapper;

// 引入项目统计实体类（同模块 entity/ProjectStatsEntity.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.entity.ProjectStatsEntity;
// 引入 MyBatis 插入 SQL 注解
import org.apache.ibatis.annotations.Insert;
// 引入 MyBatis 接口标记注解，通知 mybatis-spring-boot-starter 生成动态代理 Bean
import org.apache.ibatis.annotations.Mapper;
// 引入 MyBatis 语句执行选项注解（用于开启自增主键回填）
import org.apache.ibatis.annotations.Options;
// 引入 MyBatis 形参命名注解，绑定多参数与 SQL 中的 #{...} 占位符
import org.apache.ibatis.annotations.Param;
// 引入 MyBatis 查询 SQL 注解
import org.apache.ibatis.annotations.Select;
// 引入 MyBatis 更新 SQL 注解
import org.apache.ibatis.annotations.Update;

// 引入 JDK UTC 时间戳类型 Instant，传入 updated_at 刷新值
import java.time.Instant;
// 引入 JDK List 集合，承载作品热度榜单结果
import java.util.List;
// 引入 JDK Optional，承载按 project_slug 查询可能不存在的单条统计记录
import java.util.Optional;

/**
 * 【文件定位】项目作品互动统计纯 MyBatis 4.0.1 数据访问接口（{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/mapper/ProjectStatsMapper.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据访问（Mapper）层（操作表 {@code visitor.t_project_stats}）。
 * - 【作用与原理】
 *   承担 {@code visitor.t_project_stats} 表的热度榜单查询、按 {@code project_slug} 单条查询、新作品首次建行，
 *   以及高并发核心能力——<b>数据库行锁内原子递增点赞数与浏览数 SQL</b>。
 * - 【依赖来源】
 *   本接口无手写实现类：应用启动时由 {@code mybatis-spring-boot-starter} 扫描 {@code @Mapper} 并通过 {@code MapperFactoryBean}
 *   注册为 JDK 动态代理 Bean，随后通过构造器注入到
 *   {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java} 中调用。
 * - 【对比学习】
 *   对照组 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/repository/ProjectStatsRepository.java}
 *   必须使用 {@code @Modifying(clearAutomatically = true) + @Query("UPDATE ...")} 并小心清空 Hibernate 一级缓存防读到旧值；
 *   而纯 MyBatis 直接写标准原子 SQL，且 MyBatis 执行 {@code @Update} 后默认刷新当前会话缓存，紧接着调用 [#findByProjectSlug(String)]
 *   天然读到数据库刚刚加 1 后的最新计数。
 * - 【避坑提醒】
 *   1. 严禁写成“先 {@code SELECT} 读出旧值 -&gt; Java 内存 {@code + 1} -&gt; 再 {@code UPDATE} 写回”，高并发虚拟线程下会严重丢赞/丢浏览；
 *   2. 多参数方法必须逐个显式标注 {@code @Param} 并全部使用 <code>#{...}</code> 预编译占位符防 SQL 注入。
 */
// 【注解】@Mapper（来自 MyBatis）：
//   1. 作用与效果：指示 MyBatis Spring Boot 4 自动为本接口生成动态代理 Bean 并注册进 Spring 容器。
//   2. 等效替代：在启动类或配置类上贴 `@MapperScan("me.eneisyou.jaxp.svc_visitor_mybatis.mapper")`；逐接口贴 `@Mapper` 更清晰且对 GraalVM AOT 更友好。
@Mapper
public interface ProjectStatsMapper {

    // =========================================================================
    // 【分区】一、作品热度统计榜单与按 slug 单条查询
    // =========================================================================

    /**
     * 【作用与原理】按累计点赞数降序、作品标识 {@code project_slug} 升序查询全部作品统计榜单，
     * 排序规则与对照组 JPA {@code ProjectStatsRepository#findAllByOrderByLikeCountDescProjectSlugAsc} 完全一致。
     *
     * @return 按热度降序排列的 {@link ProjectStatsEntity} 列表（定义于同模块 {@code entity/ProjectStatsEntity.java}）
     */
    // 【注解】@Select（来自 MyBatis）：执行有序全表查询，蛇形列名经全局驼峰开关自动映射到 `ProjectStatsEntity`；
    //   等效替代为 XML Mapper 中的 `<select id="findAllOrdered">`。
    @Select("""
            SELECT id, project_slug, like_count, view_count, updated_at
            FROM visitor.t_project_stats
            ORDER BY like_count DESC, project_slug ASC
            """)
    List<ProjectStatsEntity> findAllOrdered();

    /**
     * 【作用与原理】按唯一键 {@code project_slug} 精准读取单条作品统计；紧接在原子递增 SQL 之后调用，可立即拿到数据库加 1 后的实时总数。
     *
     * @param slug 归一化为小写的作品短标识（对应列 {@code visitor.t_project_stats.project_slug}，由 {@code VisitorService} 传入）
     * @return 命中时返回包含 {@link ProjectStatsEntity} 的 {@code Optional}，不存在时返回 {@code Optional.empty()}
     */
    // 【注解】@Select（来自 MyBatis）：使用预编译参数 `#{slug}` 命中 `project_slug` 唯一索引查询单行；等效替代为 XML `<select id="findByProjectSlug">`。
    @Select("""
            SELECT id, project_slug, like_count, view_count, updated_at
            FROM visitor.t_project_stats
            WHERE project_slug = #{slug}
            """)
    Optional<ProjectStatsEntity> findByProjectSlug(
            // 归一化后的作品唯一短标识（对应列 `visitor.t_project_stats.project_slug`，类型为 JDK String，由 `VisitorService#incrementLike`/`incrementView` 传入）
            // 【注解】@Param("slug")（来自 MyBatis）：将形参显式绑定为 `"slug"` 供 `WHERE project_slug = #{slug}` 引用。
            @Param("slug") String slug
    );

    // =========================================================================
    // 【分区】二、数据库行锁内高并发原子递增与新作品首次建行
    // =========================================================================

    /**
     * 【作用与原理】在数据库行锁保护下，单条原子 SQL 把 {@code like_count} 加 1 并刷新 {@code updated_at}；
     * 返回受影响行数 {@code 1} 表示递增成功；返回 {@code 0} 表示新作品首次收到点赞，由 {@code VisitorService#incrementLike} 调用 [#insert] 初始化首行。
     *
     * @param slug 归一化后的作品短标识（对应列 {@code visitor.t_project_stats.project_slug}）
     * @param now 本次点赞的服务器当前 UTC 时间戳（由 Java 侧统一传入，避开不同数据库 {@code NOW()} 方言差异）
     * @return 数据库受影响的行数（已存在行递增成功返回 {@code 1}，尚无统计行返回 {@code 0}）
     */
    // 【注解】@Update（来自 MyBatis）：将 `like_count = like_count + 1` 下推至数据库引擎原子执行，消除高并发读-改-写丢失更新；
    //   等效替代为 XML `<update id="incrementLikeCountAtomically">`。
    @Update("UPDATE visitor.t_project_stats SET like_count = like_count + 1, updated_at = #{now} WHERE project_slug = #{slug}")
    int incrementLikeCountAtomically(
            // 目标作品短标识（对应列 `visitor.t_project_stats.project_slug`，类型为 JDK String，由 `VisitorService#incrementLike` 归一化传入）
            // 【注解】@Param("slug")（来自 MyBatis）：多参数方法必须显式命名形参供 `#{slug}` 解析。
            @Param("slug") String slug,
            // 服务器当前 UTC 时间戳（对应列 `visitor.t_project_stats.updated_at`，类型为 JDK Instant，经 MyBatis `InstantTypeHandler` 转 JDBC Timestamp）
            // 【注解】@Param("now")（来自 MyBatis）：显式命名为 `"now"` 供 `#{now}` 解析。
            @Param("now") Instant now
    );

    /**
     * 【作用与原理】在数据库行锁内用单条原子 SQL 将 {@code view_count} 加 1 并刷新 {@code updated_at}，防止并发打开详情页丢浏览计数。
     *
     * @param slug 归一化后的作品短标识（对应列 {@code visitor.t_project_stats.project_slug}）
     * @param now 本次浏览的服务器当前 UTC 时间戳
     * @return 数据库受影响的行数（递增成功返回 {@code 1}，尚无统计行返回 {@code 0}）
     */
    // 【注解】@Update（来自 MyBatis）：执行 `view_count = view_count + 1` 原子更新；等效替代为 XML `<update id="incrementViewCountAtomically">`。
    @Update("UPDATE visitor.t_project_stats SET view_count = view_count + 1, updated_at = #{now} WHERE project_slug = #{slug}")
    int incrementViewCountAtomically(
            // 目标作品短标识（对应列 `visitor.t_project_stats.project_slug`，类型为 JDK String，由 `VisitorService#incrementView` 归一化传入）
            // 【注解】@Param("slug")（来自 MyBatis）：显式绑定为 `"slug"` 供 `WHERE` 条件解析。
            @Param("slug") String slug,
            // 服务器当前 UTC 时间戳（对应列 `visitor.t_project_stats.updated_at`，类型为 JDK Instant）
            // 【注解】@Param("now")（来自 MyBatis）：显式绑定为 `"now"` 供 `updated_at = #{now}` 解析。
            @Param("now") Instant now
    );

    /**
     * 【作用与原理】当从未记录过统计行的新作品首次收到点赞或浏览时，向 {@code visitor.t_project_stats} 插入首行记录并回填自增主键 {@code id}。
     *
     * @param entity 待插入的首条作品统计实体（定义于同模块 {@code entity/ProjectStatsEntity.java}，由 {@code VisitorService} 构建传入）
     * @return 数据库受影响的行数（正常插入成功返回 {@code 1}）
     */
    // 【注解】@Insert（来自 MyBatis）：声明预编译插入语句，配合 `project_slug` 数据库唯一约束防止建出重复行；等效替代为 XML `<insert id="insert">`。
    @Insert("""
            INSERT INTO visitor.t_project_stats (project_slug, like_count, view_count, updated_at)
            VALUES (#{projectSlug}, #{likeCount}, #{viewCount}, #{updatedAt})
            """)
    // 【注解】@Options（来自 MyBatis）：开启 JDBC 自增主键回填（`useGeneratedKeys = true`），插入后把新主键写回 `entity.id`；
    //   等效替代为 XML `<insert>` 标签上的同名属性。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(
            // 待插入的可变统计实体对象，类定义见 `spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/entity/ProjectStatsEntity.java`
            ProjectStatsEntity entity
    );
}
