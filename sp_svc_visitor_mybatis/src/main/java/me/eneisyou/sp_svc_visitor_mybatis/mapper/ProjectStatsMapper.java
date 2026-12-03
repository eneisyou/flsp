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
 * 【L1 文件定位】项目互动统计纯 MyBatis 4.0.1 数据访问映射器（对应表 {@code visitor.t_project_stats}）
 * <p>
 * - 职责：提供作品热度榜单查询、按 {@code project_slug} 单条查询、首次统计行插入，以及本服务的高并发重点能力——
 *   <b>数据库级原子递增点赞与浏览量 SQL</b>。
 * - 【高并发原子点赞防丢失对照亮点】
 *   相比 JPA 需要贴 {@code @Modifying(clearAutomatically = true) + @Query("UPDATE ProjectStatsEntity ...")},
 *   纯 MyBatis 在这里直接写出肉眼可见的标准原子 SQL：{@code UPDATE t_project_stats SET like_count = like_count + 1, updated_at = #{now} WHERE project_slug = #{slug}}！
 *   并且 MyBatis 在执行 {@code @Update} 后默认会自动清空当前会话的一级缓存，因此紧接着再查 {@link #findByProjectSlug(String)}
 *   天然就能拿到数据库刚刚加一后的真实最新计数，毫无缓存陈旧隐患。
 * - 上下游引用：由 {@code VisitorService#incrementLike}、{@code incrementView} 与 {@code listProjectStats} 直接调用。
 */
// 【注解】@Mapper：将本接口交给 MyBatis 自动生成代理 Bean 并纳入 Spring 依赖注入体系，无需额外编写 XML 映射文件。
//   所有 SQL 直接与 Java 方法紧贴在一起，开发者看一眼接口就能掌握本模块对 t_project_stats 发出的全部真实语句。
@Mapper
public interface ProjectStatsMapper {

    /**
     * 按累计点赞数从高到低查询全部作品统计榜单，点赞数相同时按作品标识字母正序排列以保持顺序稳定。
     */
    // 【注解】@Select：直接写出热门作品榜单查询 SQL，自动把蛇形列 project_slug、like_count、view_count、updated_at 映射回驼峰实体。
    //   排序逻辑与 JPA 版 findAllByOrderByLikeCountDescProjectSlugAsc 完全一致，确保两套对照组输出顺序分毫不差。
    @Select("""
            SELECT id, project_slug, like_count, view_count, updated_at
            FROM t_project_stats
            ORDER BY like_count DESC, project_slug ASC
            """)
    List<ProjectStatsEntity> findAllOrdered();

    /**
     * 按作品唯一短标识精确查询对应的统计行，用于原子加一后读取最新点赞与浏览总数。
     */
    // 【注解】@Select：按 project_slug 唯一索引查询单条作品统计记录，返回 Optional 让业务层用函数式风格优雅处理不存在情形。
    //   因为前置的 @Update 会自动清空当前会话缓存，紧跟着调用本方法一定会去数据库拿到最新的实时数值。
    @Select("""
            SELECT id, project_slug, like_count, view_count, updated_at
            FROM t_project_stats
            WHERE project_slug = #{slug}
            """)
    Optional<ProjectStatsEntity> findByProjectSlug(
            // 【注解】@Param：把作品短标识形参命名为 slug，让上方 WHERE 条件里的预编译占位符 #{slug} 精准取到对应参数值。
            //   业务层传入前已经完成去空格和全小写规范化，确保唯一键匹配准确无误。
            @Param("slug") String slug
    );

    /**
     * 核心高并发防丢赞 SQL：在数据库行锁保护下以单条原子语句把 {@code like_count} 加一并刷新更新时间。
     * 返回受影响行数（1 表示递增成功；0 表示这是全新作品第一次被点赞，业务层随后调用 {@link #insert} 初始化首行）。
     */
    // 【注解】@Update：声明数据库级原子点赞递增 SQL，直接在数据库引擎内部完成 like_count = like_count + 1 计算。
    //   这种方式彻底消灭了高并发虚拟线程下「两条线程同时查出旧值 42、各自内存加一写回 43 导致丢赞」的经典竞态 Bug。
    @Update("UPDATE t_project_stats SET like_count = like_count + 1, updated_at = #{now} WHERE project_slug = #{slug}")
    int incrementLikeCountAtomically(
            // 【注解】@Param：把方法参数 slug 显式命名为 slug，对应到原子 UPDATE 语句里的 WHERE project_slug = #{slug} 条件。
            //   多参数 MyBatis 方法坚持全部显式贴 @Param，能彻底避免因参数顺序调整导致的 SQL 填错值故障。
            @Param("slug") String slug,
            // 【注解】@Param：把当前 UTC 时间戳 now 显式命名为 now，对应到 SQL 里的 updated_at = #{now}，随点赞原子同步刷新活跃时间。
            //   由 MyBatis 内置 InstantTypeHandler 转为标准 JDBC Timestamp，在 H2 与 PostgreSQL 下行为完全一致。
            @Param("now") Instant now
    );

    /**
     * 数据库级原子递增浏览量 SQL：单条语句把 {@code view_count} 加一并同步更新时间戳，防止并发打开详情页丢浏览数。
     */
    // 【注解】@Update：声明数据库级原子浏览量递增 SQL，把 view_count = view_count + 1 交给数据库行锁原子执行并返回受影响行数。
    //   返回 0 行时代表该作品还没有初始化过统计记录，由业务层补插一条 viewCount=1 的初始行。
    @Update("UPDATE t_project_stats SET view_count = view_count + 1, updated_at = #{now} WHERE project_slug = #{slug}")
    int incrementViewCountAtomically(
            // 【注解】@Param：把作品标识参数显式命名为 slug，供上方原子更新语句中的 #{slug} 占位符定位目标记录行。
            //   与点赞方法保持完全对称的参数命名规范，阅读和对照成本极低。
            @Param("slug") String slug,
            // 【注解】@Param：把当前零时区时间戳显式命名为 now，供 SQL 中的 updated_at = #{now} 同步更新最后访问时间。
            //   无需依赖不同数据库的 NOW() 方言差异，保证测试库和生产库行为一致。
            @Param("now") Instant now
    );

    /**
     * 当某个从未统计过的新作品第一次收到点赞或浏览时，插入它的初始统计记录并把自增主键自动回填进实体对象。
     */
    // 【注解】@Insert：为新作品向 t_project_stats 写入第一条统计行，所有值均通过预编译占位符安全传入。
    //   物理表在 project_slug 上建有唯一约束，能作为最后一道防线兜底避免重复建行。
    @Insert("""
            INSERT INTO t_project_stats (project_slug, like_count, view_count, updated_at)
            VALUES (#{projectSlug}, #{likeCount}, #{viewCount}, #{updatedAt})
            """)
    // 【注解】@Options：开启 JDBC 自动生成主键回填（useGeneratedKeys = true），插入完成后立刻把数据库分配的 id 填回实体属性。
    //   这样上层拿到返回对象时即可直接拥有完整的数据库持久化状态。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(ProjectStatsEntity entity);
}
