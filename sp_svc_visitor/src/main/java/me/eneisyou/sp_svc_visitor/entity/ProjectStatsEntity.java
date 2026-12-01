package me.eneisyou.sp_svc_visitor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * 【L1 文件定位】项目作品点赞与浏览计数 JPA 实体（对应 {@code visitor.t_project_stats}）
 * <p>
 * - 微服务边界设计：为什么把点赞/浏览统计放在 {@code sp_svc_visitor} 而不是 {@code sp_svc_resume}？
 *   【原理】简历项目本身是极低频更新、极高频缓存的“读密集型”数据；点赞与浏览是“高频写”互动数据。
 *   按读写特征拆库后，高频点赞写入绝不会击穿或反复失效 {@code sp_svc_resume} 的 Redis 整包缓存！
 *   两者仅通过松耦合逻辑键 {@code projectSlug} 关联，不做跨库物理外键。
 *   【性质】[微服务领域拆分最佳实践]
 */
// 【注解】@Getter：Lombok 编译期注解，为所有字段自动生成标准 getter 方法，消除实体类样板代码
//   - [规范] JPA 实体刻意不用 @Data（@Data 自动生成的 equals/hashCode/toString 会触发懒加载异常或代理比较 Bug），只用 @Getter + @Setter。
@Getter
// 【注解】@Setter：Lombok 编译期注解，为所有非 final 字段自动生成 setter 方法，供业务层更新计数与时间戳
@Setter
// 【注解】@Entity：Jakarta Persistence（JPA）核心注解，声明本类为受 Hibernate 生命周期管理的持久化实体
//   - 底层机制：结合 application.yaml 的 ddl-auto: validate，启动时会逐字段校验实体与 Liquibase 建好的表结构是否完全一致。
@Entity
// 【注解】@Table：显式绑定本实体映射到当前 Schema（visitor）下的物理表名 t_project_stats
@Table(name = "t_project_stats")
public class ProjectStatsEntity {

    // 【注解】@Id：声明本字段为数据库表的主键（Primary Key）
    @Id
    // 【注解】@GeneratedValue：配置主键生成策略为 GenerationType.IDENTITY（委托 PostgreSQL BIGSERIAL / H2 自增列生成）
    //   - [取舍] 相比 SEQUENCE 策略可减少额外序列对象管理，贴合单行写入且简单直观的统计表场景。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 【注解】@Column：映射字段到列 project_slug（非空、唯一索引约束、最长 80 字符），作为与 sp_svc_resume 项目的松耦合逻辑外键
    @Column(name = "project_slug", nullable = false, unique = true, length = 80)
    private String projectSlug;

    // 【注解】@Column：映射点赞计数列 like_count（非空，默认从 0 累加）
    @Column(name = "like_count", nullable = false)
    private long likeCount = 0L;

    // 【注解】@Column：映射浏览计数列 view_count（非空，默认从 0 累加）
    @Column(name = "view_count", nullable = false)
    private long viewCount = 0L;

    // 【注解】@Column：映射最后更新时间戳列 updated_at（统一使用 UTC Instant，规避跨时区漂移）
    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();
}
