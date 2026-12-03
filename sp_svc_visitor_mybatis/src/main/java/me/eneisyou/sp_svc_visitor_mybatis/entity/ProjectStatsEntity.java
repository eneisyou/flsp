package me.eneisyou.sp_svc_visitor_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 【L1 文件定位】项目作品点赞与浏览计数纯 MyBatis POJO 实体（对应表 {@code visitor.t_project_stats}，零 JPA 注解）
 * <p>
 * - 职责：承载 {@code t_project_stats} 表的查询结果与首次建行入参；已有作品的点赞和浏览累加全部走
 *   {@code ProjectStatsMapper} 的数据库原子 {@code @Update} 语句，彻底避免并发覆盖丢赞。
 * - 上下游引用：由 {@code ProjectStatsMapper} 读写映射，经 {@code VisitorService} 转为公共契约 {@code ProjectLikeStatsDto} 返回给前端。
 */
// 【注解】@Data：Lombok 组合注解，为纯 MyBatis POJO 一次性生成全部 getter、setter、equals、hashCode 和 toString 方法。
//   由于本实体不受 Hibernate 托管也不含隐私联系方式，贴 @Data 既安全又能把样板代码压缩到极致。
@Data
// 【注解】@Builder：Lombok 建造者注解，让业务层在首次给全新作品初始化统计行时，可以通过链式 builder() 清晰填好 slug、初始计数与时间戳。
//   相比连写四五个 setter 或容易看花眼的全参 new，builder() 让代码意图一目了然。
@Builder
// 【注解】@NoArgsConstructor：保留无参构造器，让 MyBatis 在执行 @Select 把数据库行映射为本类对象时能顺利反射创建实例。
//   凡是搭配 @Builder 的 MyBatis 实体，都必须显式补上无参构造器以防运行期映射报实例化失败。
@NoArgsConstructor
// 【注解】@AllArgsConstructor：提供全参构造器以支撑 @Builder 内部的 build() 调用，也方便单元测试直接构造对照对象。
//   与 @NoArgsConstructor 协同配合，满足 Lombok 编译期生成和 MyBatis 运行期反射的双重要求。
@AllArgsConstructor
public class ProjectStatsEntity {

    // 数据库自增主键，首次插入新项目统计行时由 MyBatis @Options(useGeneratedKeys = true) 自动回填。
    private Long id;

    // 作品短标识（如 flsp-monorepo），靠蛇形转驼峰自动对应数据库唯一键列 project_slug。
    private String projectSlug;

    // 累计点赞总数，自动对应数据库列 like_count，高并发场景下通过 ProjectStatsMapper 原子 SQL 直接递增。
    private long likeCount;

    // 累计浏览总数，自动对应数据库列 view_count，高并发场景下同样通过 ProjectStatsMapper 原子 SQL 直接递增。
    private long viewCount;

    // 【注解】@Builder.Default：保证通过 builder() 构造统计对象但未显式传 updatedAt 时，自动使用当前零时区时间戳而不是留空。
    //   配合 MyBatis 内置的 InstantTypeHandler，可以直接在 H2 和 PostgreSQL 中无缝存取 TIMESTAMP 字段。
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
