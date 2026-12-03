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
 * 【L1 文件定位】项目互动统计纯 Spring Data JPA 仓储接口（对应表 {@code visitor.t_project_stats}）
 * <p>
 * - 职责：提供按作品短标识查询统计、按点赞数降序展示热门榜单，以及最核心的<b>数据库级原子递增点赞与浏览量</b>方法。
 * - 【高并发原子点赞防丢失教学重点】
 *   新手写点赞功能常犯的错是「先查出实体拿到旧值 42 -> Java 内存算 42+1=43 -> save 写回 43」。
 *   一旦两个访客在同一毫秒点下点赞，两条线程同时读到 42 并各自写回 43，数据库最终只加了 1 次，凭空丢掉 1 个赞！
 *   本接口改用 JPQL 原子语句 {@code UPDATE ProjectStatsEntity p SET p.likeCount = p.likeCount + 1 ...}，
 *   把加一运算直接交给数据库行锁原子完成，无论几百条虚拟线程同时点赞都不会丢哪怕一个赞！
 * - 上下游引用：由 {@code VisitorService#incrementLike} 与 {@code VisitorService#incrementView} 调用；
 *   若原子更新返回 0 行（说明这个新作品第一次被点赞），业务层再补充插入一条初始计数记录。
 */
public interface ProjectStatsRepository extends JpaRepository<ProjectStatsEntity, Long> {

    /**
     * 按作品短标识精确查找对应的统计记录，用于原子递增之后重新读出最新计数，或者校验某作品是否已有统计行。
     */
    Optional<ProjectStatsEntity> findByProjectSlug(String projectSlug);

    /**
     * 按累计点赞数从高到低查询全部作品榜单（点赞数打平时按作品标识字母正序排列，保证列表顺序确定不抖动）。
     */
    List<ProjectStatsEntity> findAllByOrderByLikeCountDescProjectSlugAsc();

    /**
     * 在数据库内部以行级锁原子执行点赞数加一，返回实际更新到的行数（1 表示成功加一，0 表示该作品尚未初始化统计行）。
     */
    // 【注解】@Modifying：告诉 Spring Data JPA 下方 @Query 是一条修改数据的 UPDATE 语句而不是查询语句，需按更新流程执行并返回受影响行数。
    //   刻意开启 clearAutomatically = true，是因为 JPQL 批量更新会绕过 Hibernate 一级缓存直接改数据库；执行完立刻清空一级缓存，
    //   才能保证紧接着在同一事务里调用 findByProjectSlug 时去数据库读出真正加一后的最新数值，而不会读到旧缓存里的陈旧数字！
    @Modifying(clearAutomatically = true)
    // 【注解】@Query：声明一条手写的 JPQL 原子更新语句，让数据库在单条 SQL 里直接完成 like_count = like_count + 1 和更新时间刷新。
    //   这种写法把并发递增的计算权交给关系型数据库行锁，彻底消除传统「先查出来、Java 内存加一、再存回去」引发的高并发丢赞事故。
    @Query("UPDATE ProjectStatsEntity p SET p.likeCount = p.likeCount + 1, p.updatedAt = :now WHERE p.projectSlug = :slug")
    int incrementLikeCountAtomically(
            // 【注解】@Param：把 Java 方法参数 slug 明确对应到上面 JPQL 语句里的命名占位符 :slug，避免改参数顺序时传错条件值。
            //   注意此处导入的是 Spring Data 的 Param 注解，与 MyBatis 版导入的 org.apache.ibatis.annotations.Param 属于不同框架。
            @Param("slug") String slug,
            // 【注解】@Param：把调用方传入的当前零时区时间戳 now 明确对应到 JPQL 语句里的命名占位符 :now，同步刷新 updated_at 列。
            //   让统计记录里的最后更新时间与本次点赞动作在同一条原子 SQL 中一起落盘，省去多余的二次更新。
            @Param("now") Instant now
    );

    /**
     * 在数据库内部以行级锁原子执行浏览数加一，返回实际更新到的行数（1 表示递增成功，0 表示该作品还未建初始行）。
     */
    // 【注解】@Modifying：声明本方法执行的是修改数据库的更新操作，并通过 clearAutomatically = true 在更新完成后清空 Hibernate 一级缓存。
    //   如果不加 clearAutomatically = true，同一事务里先查过该实体再执行这条 JPQL 更新后，后续再查就会读出缓存里没加一的老数据。
    @Modifying(clearAutomatically = true)
    // 【注解】@Query：手写 JPQL 原子递增语句，直接让数据库把目标作品的 viewCount 在原值基础上加一并写入最新时间戳。
    //   无论前台有多少访客在同一瞬间打开同一个作品详情页，数据库都能准确无误地把每一次浏览全部累计下来。
    @Query("UPDATE ProjectStatsEntity p SET p.viewCount = p.viewCount + 1, p.updatedAt = :now WHERE p.projectSlug = :slug")
    int incrementViewCountAtomically(
            // 【注解】@Param：把方法形参 slug 明确对应到 JPQL 中的命名占位符 :slug，用来精准定位需要增加浏览量的那一行作品记录。
            //   业务层在传入之前已经做过 trim 和全小写规范化，保证大小写混写不会错误建出两条重复统计。
            @Param("slug") String slug,
            // 【注解】@Param：把当前 UTC 时间戳 now 明确对应到 JPQL 中的命名占位符 :now，随浏览量递增一并更新最近活跃时间。
            //   使用外部传入的 Instant 而不是在 SQL 里写死数据库方言函数，能同时完美兼容 H2 测试库与 PostgreSQL 生产库。
            @Param("now") Instant now
    );
}
