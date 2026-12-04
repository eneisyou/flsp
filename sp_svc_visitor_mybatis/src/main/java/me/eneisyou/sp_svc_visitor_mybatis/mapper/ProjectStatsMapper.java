package me.eneisyou.sp_svc_visitor_mybatis.mapper;

import me.eneisyou.sp_svc_visitor_mybatis.entity.ProjectStatsEntity;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 【文件定位】项目作品互动统计纯 MyBatis 4.0.1 数据访问映射器（sp_svc_visitor_mybatis/.../mapper/ProjectStatsMapper.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 持久层 SQL 映射接口（对应物理表 {@code visitor.t_project_stats}）。
 * - 【作用与原理】
 *   提供作品热度榜单查询、按 {@code project_slug} 单条查询、首次统计行插入，以及本服务的高并发核心能力——
 *   <b>数据库级原子递增点赞数与浏览数 SQL</b>。
 * - 【依赖来源】
 *   本接口标注 {@code @Mapper}，在启动阶段由 {@code MybatisAutoConfiguration} 自动生成动态代理 Bean 并注册进 Spring 容器，
 *   随后通过构造器注入到 {@code VisitorService}；所有 SQL 都在 {@code VisitorService} 开启的 Spring JDBC 事务连接上执行。
 * - 【对比学习】
 *   在 {@code sp_svc_visitor_jpa} 中，为了防止并发点赞丢失，需要额外写 {@code @Modifying(clearAutomatically = true) + @Query("UPDATE ProjectStatsEntity ...")},
 *   并且必须小心一级缓存陈旧问题；
 *   而在纯 MyBatis 中，这里直接写出肉眼可见的标准原子 SQL：{@code UPDATE t_project_stats SET like_count = like_count + 1, updated_at = #{now} WHERE project_slug = #{slug}}，
 *   而且 MyBatis 在执行 {@code @Update} 后默认就会清空当前会话的一级缓存，紧接着调用 {@link #findByProjectSlug(String)} 天然读到数据库刚刚加一后的最新数值。
 * - 【避坑提醒】
 *   1. 切勿改成“先 {@code SELECT} 查出旧计数 -> Java 内存里 {@code + 1} -> 再 {@code UPDATE} 写回”，高并发虚拟线程下多条请求读到同一旧值会导致大量点赞丢失；
 *   2. 多参数方法必须给每个参数都贴上 {@code @Param}，防止编译参数或参数顺序调整导致 SQL 取错值；一律使用 {@code #{...}} 占位符防 SQL 注入。
 */
// 【注解】@Mapper（MyBatis）：指示 MyBatis Spring Boot 4 启动器为本接口自动生成代理 Bean 并注册进 Spring 容器，无需额外写 XML 文件。
@Mapper
public interface ProjectStatsMapper {

    // =========================================================================
    // 【分区】一、作品统计榜单与单条查询
    // =========================================================================

    /**
     * 【作用与原理】按累计点赞数从高到低查询全部作品统计榜单，点赞数相同时按 {@code project_slug} 字母升序稳定排列。
     */
    // 【注解】@Select（MyBatis）：查询全部作品统计，排序规则与 JPA 版本的 findAllByOrderByLikeCountDescProjectSlugAsc 完全一致。
    @Select("""
            SELECT id, project_slug, like_count, view_count, updated_at
            FROM t_project_stats
            ORDER BY like_count DESC, project_slug ASC
            """)
    List<ProjectStatsEntity> findAllOrdered();

    /**
     * 【作用与原理】按作品唯一短标识精确查询统计行；在原子递增之后调用本方法，可以立即读回递增后的实时点赞与浏览总数。
     */
    // 【注解】@Select（MyBatis）：按 project_slug 唯一索引查询单条记录，返回 Optional 方便业务层处理记录不存在的情况。
    @Select("""
            SELECT id, project_slug, like_count, view_count, updated_at
            FROM t_project_stats
            WHERE project_slug = #{slug}
            """)
    Optional<ProjectStatsEntity> findByProjectSlug(
            // 【注解】@Param("slug")（MyBatis）：将作品短标识参数命名为 slug，与 WHERE project_slug = #{slug} 精准匹配。
            @Param("slug") String slug
    );

    // =========================================================================
    // 【分区】二、数据库级高并发原子递增与首次建行
    // =========================================================================

    /**
     * 【作用与原理】在数据库行锁保护下，用单条原子 SQL 把 {@code like_count} 加一并刷新更新时间。
     * 返回受影响行数：1 表示递增成功；0 表示这是全新作品第一次被点赞，随后由 {@code VisitorService} 调用 {@link #insert} 初始化首行。
     */
    // 【注解】@Update（MyBatis）：把 like_count = like_count + 1 下推到数据库行锁内部原子执行，彻底消除高并发并发覆盖丢赞问题。
    @Update("UPDATE t_project_stats SET like_count = like_count + 1, updated_at = #{now} WHERE project_slug = #{slug}")
    int incrementLikeCountAtomically(
            // 【注解】@Param("slug")（MyBatis）：显式命名为 slug，对应 WHERE 条件中的 #{slug} 预编译占位符。
            @Param("slug") String slug,
            // 【注解】@Param("now")（MyBatis）：显式命名为 now，对应 updated_at = #{now}，由 InstantTypeHandler 转为标准 JDBC Timestamp。
            @Param("now") Instant now
    );

    /**
     * 【作用与原理】用单条原子 SQL 把 {@code view_count} 加一并刷新更新时间，防止高并发打开详情页时丢失浏览计数。
     */
    // 【注解】@Update（MyBatis）：在数据库行锁内原子执行 view_count = view_count + 1；返回 0 行说明尚无统计记录，需首次建行。
    @Update("UPDATE t_project_stats SET view_count = view_count + 1, updated_at = #{now} WHERE project_slug = #{slug}")
    int incrementViewCountAtomically(
            // 【注解】@Param("slug")（MyBatis）：显式命名为 slug，定位目标作品统计行。
            @Param("slug") String slug,
            // 【注解】@Param("now")（MyBatis）：显式命名为 now，由 Java 侧统一传入 UTC 时间戳，避免不同数据库 NOW() 函数方言差异。
            @Param("now") Instant now
    );

    /**
     * 【作用与原理】当从未统计过的新作品第一次收到点赞或浏览时，向 {@code t_project_stats} 插入首条统计记录并回填自增主键。
     */
    // 【注解】@Insert（MyBatis）：向 t_project_stats 插入首条统计记录，配合表上的 project_slug 唯一约束防止建出重复行。
    @Insert("""
            INSERT INTO t_project_stats (project_slug, like_count, view_count, updated_at)
            VALUES (#{projectSlug}, #{likeCount}, #{viewCount}, #{updatedAt})
            """)
    // 【注解】@Options（MyBatis）：开启 JDBC 自增主键回填（useGeneratedKeys = true），插入后立刻把数据库分配的 id 填回实体属性。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(ProjectStatsEntity entity);
}
