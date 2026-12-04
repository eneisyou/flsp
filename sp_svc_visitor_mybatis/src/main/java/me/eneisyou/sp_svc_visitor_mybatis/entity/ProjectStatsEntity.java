package me.eneisyou.sp_svc_visitor_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 【文件定位】项目作品点赞与浏览计数纯 MyBatis 数据实体（sp_svc_visitor_mybatis/.../entity/ProjectStatsEntity.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 持久层数据对象（对应物理表 {@code visitor.t_project_stats}，不含任何 JPA 注解）。
 * - 【作用与原理】
 *   承载作品热度榜单查询结果以及全新作品首次插入统计行时的入参；
 *   对于已有作品的点赞和浏览累加，不通过本对象在内存里改值再整行更新，而是直接执行 {@code ProjectStatsMapper} 中的数据库原子 {@code @Update} 语句，
 *   防止高并发请求互相覆盖导致点赞数或浏览数丢失。
 * - 【数据流向】
 *   {@code ProjectStatsMapper} 查询或首次建行 -> 本实体对象 -> {@code VisitorService#toStatsDto} 转换为公共 {@code ProjectLikeStatsDto} 返回给前端。
 * - 【对比学习】
 *   与 {@code sp_svc_visitor_jpa} 中的同名实体对应同一张 {@code t_project_stats} 表，区别在于本类没有任何 ORM 映射注解，
 *   所有列名映射完全依靠 MyBatis 蛇形转驼峰规则完成，更加轻巧直观。
 */
// 【注解】@Data（Lombok 组合注解）：自动生成全部 getter、setter、equals、hashCode 和 toString。
// 【作用与原理】本实体既不受 Hibernate 代理管理，也不含访客隐私字段，直接使用 @Data 安全且简洁。
@Data
// 【注解】@Builder（Lombok 建造者注解）：让业务层在首次为全新作品建行时能用链式 builder() 清晰指定 slug、初始计数与时间戳。
@Builder
// 【注解】@NoArgsConstructor（Lombok）：保留无参构造器，供 MyBatis 执行 @Select 查询后通过反射创建实体实例。
// 【规则级别】[框架强制] 搭配 @Builder 使用时必须显式写出，避免 MyBatis 反射实例化失败。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（Lombok）：提供全参构造器以支撑 @Builder 内部 build() 调用，并方便测试直接构造对照对象。
@AllArgsConstructor
public class ProjectStatsEntity {

    // 【作用与原理】数据库自增主键，对应列 id；首次插入新作品统计行时由 MyBatis @Options(useGeneratedKeys = true) 自动回填。
    private Long id;

    // 【作用与原理】作品唯一短标识（如 flsp-monorepo），自动对应数据库唯一键列 project_slug，是访客服务与简历服务的逻辑关联键。
    private String projectSlug;

    // 【作用与原理】累计点赞总数，对应列 like_count；已有记录通过 ProjectStatsMapper#incrementLikeCountAtomically 在数据库内原子加一。
    private long likeCount;

    // 【作用与原理】累计浏览总数，对应列 view_count；已有记录通过 ProjectStatsMapper#incrementViewCountAtomically 在数据库内原子加一。
    private long viewCount;

    // 【注解】@Builder.Default（Lombok）：确保通过 builder() 创建对象且未显式传入 updatedAt 时自动填入当前 UTC 时间，而不是 null。
    // 【作用与原理】MyBatis 内置的 InstantTypeHandler 会自动在 H2 与 PostgreSQL 中完成 Instant 与 TIMESTAMP 的双向转换。
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
