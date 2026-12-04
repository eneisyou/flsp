package me.eneisyou.sp_svc_visitor_jpa.repository;

import me.eneisyou.sp_svc_visitor_jpa.entity.ProjectStatsEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 【文件定位】项目作品点赞与浏览统计 JPA 仓储接口（sp_svc_visitor_jpa/.../repository/ProjectStatsRepository.java）
 * <p>
 * - 所属层级：微服务数据访问层（映射表 {@code visitor.t_project_stats}）。
 * - 【作用与原理】
 *   继承 {@link JpaRepository}，提供按作品短标识查询统计、按点赞数降序查询热门榜单，以及最核心的
 *   <b>数据库行锁级原子递增点赞与浏览量</b>方法。应用启动时，Spring Data JPA 会自动扫描本接口、
 *   生成动态代理实现类并注册为 Spring Bean，无需手写实现类或额外标注 {@code @Repository}。
 * - 【调用链路】
 *   由 {@code VisitorService#listProjectStats}、{@code VisitorService#incrementLike} 与 {@code VisitorService#incrementView} 调用；
 *   当原子更新返回受影响行数为 {@code 0}（说明该新作品从未建过统计行）时，业务层再插入初始统计记录。
 * - 【对比学习】
 *   本接口用 JPA 的 {@code @Modifying(clearAutomatically = true) + @Query("UPDATE ...")} 写 JPQL 原子更新；
 *   对照组 {@code sp_svc_visitor_mybatis/.../ProjectStatsMapper.java} 则直接编写原生 SQL 的
 *   {@code UPDATE t_project_stats SET like_count = like_count + 1 ...}。两者在数据库层面都依赖行锁实现原子加一，
 *   但 JPA 版本必须额外处理 Hibernate 一级缓存失效问题（见下方避坑提醒）。
 * - 【避坑提醒】
 *   1. 防高并发丢赞：绝不能写成「先查出实体拿到旧值 42 -> Java 内存算 42+1=43 -> {@code save} 写回 43」，
 *      否则两条并发线程同时读到 42 并各自写回 43 会凭空丢掉 1 个赞；交给数据库执行 {@code like_count = like_count + 1} 才能保证并发不丢数；
 *   2. 必须开启 {@code @Modifying(clearAutomatically = true)}：JPQL 批量更新会绕过 Hibernate 一级缓存直接改数据库，
 *      如果不清空一级缓存，同一事务里紧接着调用 {@link #findByProjectSlug} 可能读回缓存里尚未加一的旧数值。
 */
public interface ProjectStatsRepository extends JpaRepository<ProjectStatsEntity, Long> {

    /**
     * 【作用与原理】按作品短标识精确查找统计行；Spring Data JPA 会根据方法名自动生成按 {@code project_slug} 查询的 SQL。
     */
    Optional<ProjectStatsEntity> findByProjectSlug(String projectSlug);

    /**
     * 【作用与原理】按累计点赞数降序、点赞数相同时按作品短标识升序查询全部统计榜单，确保列表顺序稳定。
     */
    List<ProjectStatsEntity> findAllByOrderByLikeCountDescProjectSlugAsc();

    /**
     * 【作用与原理】利用关系型数据库行级锁原子执行点赞数加一并刷新更新时间，返回受影响行数（1 表示递增成功，0 表示该作品尚未建立统计行）。
     */
    // 【注解】@Modifying(clearAutomatically = true)（来自 Spring Data JPA）：
    //   声明下方 `@Query` 是数据修改语句而非查询语句，并在更新执行完毕后自动清空 Hibernate 一级缓存，
    //   确保同一事务后续再调用 `findByProjectSlug` 时会重新查数据库拿到加一后的最新数值。
    // 【规则级别】[框架强制] 使用 `@Query` 执行 UPDATE/DELETE 时必须配合 `@Modifying`，且调用方必须处于活动事务中。
    @Modifying(clearAutomatically = true)
    // 【注解】@Query（来自 Spring Data JPA）：手写 JPQL 原子递增语句，将加一运算直接交给数据库行锁执行，彻底杜绝并发丢赞。
    @Query("UPDATE ProjectStatsEntity p SET p.likeCount = p.likeCount + 1, p.updatedAt = :now WHERE p.projectSlug = :slug")
    int incrementLikeCountAtomically(
            // 【注解】@Param("slug")（来自 Spring Data）：将方法参数 `slug` 对应到 JPQL 命名占位符 `:slug`。
            // 【对比学习】注意这里导入的是 `org.springframework.data.repository.query.Param`，
            //   与 MyBatis 版导入的 `org.apache.ibatis.annotations.Param` 属于不同框架。
            @Param("slug") String slug,
            // 【注解】@Param("now")（来自 Spring Data）：将外部传入的 UTC 时间戳对应到 `:now`，
            //   避免在 JPQL 中写死数据库方言函数，同时兼容 H2 测试库与 PostgreSQL 生产库。
            @Param("now") Instant now
    );

    /**
     * 【作用与原理】利用数据库行级锁原子执行浏览数加一并刷新更新时间，返回受影响行数（1 表示成功加一，0 表示尚未建立统计行）。
     */
    // 【注解】@Modifying(clearAutomatically = true)（来自 Spring Data JPA）：标识更新操作并在执行后清空 Hibernate 一级缓存，防止读到旧计数。
    @Modifying(clearAutomatically = true)
    // 【注解】@Query（来自 Spring Data JPA）：手写 JPQL 原子更新语句，高并发打开作品详情页时也能准确累加每一次浏览。
    @Query("UPDATE ProjectStatsEntity p SET p.viewCount = p.viewCount + 1, p.updatedAt = :now WHERE p.projectSlug = :slug")
    int incrementViewCountAtomically(
            // 【注解】@Param("slug")（来自 Spring Data）：将已规范化为小写的作品短标识传入 `:slug` 条件占位符。
            @Param("slug") String slug,
            // 【注解】@Param("now")（来自 Spring Data）：将当前 UTC 零时区时间传入 `:now` 刷新 `updated_at` 列。
            @Param("now") Instant now
    );
}
