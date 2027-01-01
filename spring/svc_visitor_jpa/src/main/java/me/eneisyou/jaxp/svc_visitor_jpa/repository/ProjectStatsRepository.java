// 声明本接口所属包路径，位于纯 Spring Data JPA 访客业务模块的数据访问（Repository）包下
package me.eneisyou.jaxp.svc_visitor_jpa.repository;

// 引入项目统计 JPA 实体类（同模块 entity/ProjectStatsEntity.java）
import me.eneisyou.jaxp.svc_visitor_jpa.entity.ProjectStatsEntity;
// 引入 Spring Data JPA 通用仓储父接口
import org.springframework.data.jpa.repository.JpaRepository;
// 引入 Spring Data JPA 修改语句标记注解（配合 @Query UPDATE/DELETE 使用并清空 Hibernate 一级缓存）
import org.springframework.data.jpa.repository.Modifying;
// 引入 Spring Data JPA 自定义 JPQL 查询注解
import org.springframework.data.jpa.repository.Query;
// 引入 Spring Data 命名参数绑定注解（注意与 MyBatis 的 org.apache.ibatis.annotations.Param 区分）
import org.springframework.data.repository.query.Param;

// 引入 JDK UTC 时间戳类型 Instant
import java.time.Instant;
// 引入 JDK List 集合
import java.util.List;
// 引入 JDK Optional
import java.util.Optional;

/**
 * 【文件定位】项目作品点赞与浏览统计 Spring Data JPA 仓储接口
 *            （{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/repository/ProjectStatsRepository.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据访问（Repository）层（操作表 {@code visitor.t_project_stats}）。
 * - 【作用与原理】
 *   继承 {@code JpaRepository<ProjectStatsEntity, Long>}，由 Spring Data JPA 自动生成动态代理 Bean 并注册进容器，
 *   提供按 {@code projectSlug} 单查、热度榜单排序查询以及核心的<b>数据库行锁级原子点赞/浏览递增 JPQL</b>。
 * - 【调用链路】
 *   {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java} 调用本接口 -&gt;
 *   Hibernate {@code EntityManager} -&gt; {@code visitor.t_project_stats} 表。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/mapper/ProjectStatsMapper.java} 对比：
 *   两者都在数据库行锁内原子执行 {@code like_count = like_count + 1}；但 JPA 的批量/直接更新 JPQL 会绕过 Hibernate 一级缓存，
 *   因此必须显式声明 {@code @Modifying(clearAutomatically = true)} 自动清空一级缓存，确保紧接其后的 {@code findByProjectSlug}
 *   不会读到更新前的旧计数。
 */
public interface ProjectStatsRepository extends JpaRepository<ProjectStatsEntity, Long> {

    /**
     * 【作用与原理】按作品唯一短标识精准查找统计行，供原子递增之后重新读取最新点赞与浏览总数。
     *
     * @param projectSlug 归一化为小写的作品短标识（对应列 {@code visitor.t_project_stats.project_slug}，由 {@code VisitorService} 传入）
     * @return 命中时返回包含 {@link ProjectStatsEntity} 的 {@code Optional}，不存在时返回 {@code Optional.empty()}
     */
    Optional<ProjectStatsEntity> findByProjectSlug(
            // 归一化后的作品唯一短标识（对应列 `visitor.t_project_stats.project_slug`，类型为 JDK String）
            String projectSlug
    );

    /**
     * 【作用与原理】按累计点赞数降序、点赞数相同时按 {@code projectSlug} 升序查询全部统计榜单，排序规则与 MyBatis 版完全一致。
     *
     * @return 按热度降序排列的 {@link ProjectStatsEntity} 列表
     */
    List<ProjectStatsEntity> findAllByOrderByLikeCountDescProjectSlugAsc();

    /**
     * 【作用与原理】在数据库行锁保护下原子执行点赞数加一并刷新 {@code updatedAt}；返回受影响行数 {@code 1} 表示递增成功，
     * 返回 {@code 0} 表示新作品尚无统计行，需由 {@code VisitorService#incrementLike} 插入首条记录。
     *
     * @param slug 归一化为小写的作品短标识（对应属性 {@code ProjectStatsEntity.projectSlug}）
     * @param now 服务器当前 UTC 时间戳（由 Java 侧统一传入，避开不同数据库时间函数方言差异）
     * @return 数据库受影响的行数（递增成功返回 {@code 1}，记录不存在返回 {@code 0}）
     */
    // 【注解】@Modifying(clearAutomatically = true)（来自 Spring Data JPA）：
    //   1. 作用与效果：声明下方 `@Query` 是 `UPDATE`/`DELETE` 修改操作（而非 `SELECT`），并在语句执行完成后自动调用 `EntityManager#clear()`
    //      清空 Hibernate 一级缓存，防止同一事务后续 `findByProjectSlug` 读到旧缓存值。
    //   2. 等效替代：不加 `clearAutomatically = true` 而在 Service 里手工注入 `EntityManager` 调用 `entityManager.clear()`；注解属性更简洁防遗漏。
    // 【规则级别】《框架强制》 `@Query` 执行更新或删除时必须配合 `@Modifying`，且调用方必须处于活跃 `@Transactional` 事务中。
    @Modifying(clearAutomatically = true)
    // 【注解】@Query（来自 Spring Data JPA）：声明面向实体的 JPQL 原子更新语句，将 `likeCount + 1` 下推给数据库行锁执行；
    //   等效替代为设置 `nativeQuery = true` 写原生 SQL（类似 MyBatis 版）。
    @Query("UPDATE ProjectStatsEntity p SET p.likeCount = p.likeCount + 1, p.updatedAt = :now WHERE p.projectSlug = :slug")
    int incrementLikeCountAtomically(
            // 目标作品短标识（对应属性 `ProjectStatsEntity.projectSlug`，类型为 JDK String，由 `VisitorService#incrementLike` 传入）
            // 【注解】@Param("slug")（来自 Spring Data `org.springframework.data.repository.query.Param`）：绑定到 JPQL 命名占位符 `:slug`；等效于位置参数 `?1`。
            @Param("slug") String slug,
            // 服务器当前 UTC 时间戳（对应属性 `ProjectStatsEntity.updatedAt`，类型为 JDK Instant）
            // 【注解】@Param("now")（来自 Spring Data）：绑定到 JPQL 命名占位符 `:now`；等效于位置参数 `?2`。
            @Param("now") Instant now
    );

    /**
     * 【作用与原理】在数据库行锁内原子执行浏览数加一并刷新 {@code updatedAt}，返回受影响行数（{@code 1} 成功，{@code 0} 需首次建行）。
     *
     * @param slug 归一化为小写的作品短标识（对应属性 {@code ProjectStatsEntity.projectSlug}）
     * @param now 服务器当前 UTC 时间戳
     * @return 数据库受影响的行数（递增成功返回 {@code 1}，记录不存在返回 {@code 0}）
     */
    // 【注解】@Modifying(clearAutomatically = true)（来自 Spring Data JPA）：标记修改语句并在执行后自动清空一级缓存防止读到旧计数。
    @Modifying(clearAutomatically = true)
    // 【注解】@Query（来自 Spring Data JPA）：执行 JPQL 原子递增浏览数语句。
    @Query("UPDATE ProjectStatsEntity p SET p.viewCount = p.viewCount + 1, p.updatedAt = :now WHERE p.projectSlug = :slug")
    int incrementViewCountAtomically(
            // 目标作品短标识（对应属性 `ProjectStatsEntity.projectSlug`，类型为 JDK String，由 `VisitorService#incrementView` 传入）
            // 【注解】@Param("slug")（来自 Spring Data）：绑定到 `:slug` 占位符。
            @Param("slug") String slug,
            // 服务器当前 UTC 时间戳（对应属性 `ProjectStatsEntity.updatedAt`，类型为 JDK Instant）
            // 【注解】@Param("now")（来自 Spring Data）：绑定到 `:now` 占位符。
            @Param("now") Instant now
    );
}
