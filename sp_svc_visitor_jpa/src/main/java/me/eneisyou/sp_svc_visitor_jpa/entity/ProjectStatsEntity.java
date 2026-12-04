package me.eneisyou.sp_svc_visitor_jpa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

/**
 * 【文件定位】项目作品点赞与浏览计数 JPA 实体类（sp_svc_visitor_jpa/.../entity/ProjectStatsEntity.java）
 * <p>
 * - 所属层级：微服务数据持久层（映射 PostgreSQL 表 {@code visitor.t_project_stats}）。
 * - 【作用与原理】
 *   负责记录每个作品的累计点赞数和浏览数，并与简历服务中的项目文本内容拆开存放：
 *   简历项目正文属于极少修改、适合长久缓存的读多写少数据，而点赞和浏览计数随时都在高频写入。
 *   将统计表独立存放在访客服务下并只靠 {@code projectSlug} 逻辑关联，能够避免访客高频点赞反复清空简历服务的页面缓存。
 * - 【调用链路】
 *   由 {@code ProjectStatsRepository} 读写，再由 {@code VisitorService#listProjectStats}、
 *   {@code VisitorService#incrementLike} 与 {@code VisitorService#incrementView} 转为 {@code ProjectLikeStatsDto} 返回给前端。
 * - 【避坑提醒】
 *   1. JPA 实体类严禁使用 Lombok {@code @Data}：{@code @Data} 会把所有字段纳入 {@code equals/hashCode}，
 *      而本实体的 {@code likeCount}、{@code viewCount} 和 {@code updatedAt} 会高频变化，放入集合后修改字段会导致哈希值变化而再也查不到对象。
 *      因此这里改用 {@code @Getter}、{@code @Setter}、{@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)} 只按主键 {@code id} 判等；
 *   2. 对已有作品的点赞和浏览加一不要走「查出实体 -> {@code setLikeCount(old + 1)} -> {@code save}」，
 *      而应调用 {@code ProjectStatsRepository} 中的数据库级原子 {@code UPDATE}，防止高并发下计数覆盖丢失。
 */
// 【注解】@Getter（来自 Lombok）：在编译期为所有字段生成标准读取方法，保持 JPA 实体代码简洁。
@Getter
// 【注解】@Setter（来自 Lombok）：在编译期为所有可变字段生成修改方法，供首次初始化统计行以及 Hibernate 反射装配对象使用。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：强制只将标有 `@EqualsAndHashCode.Include` 的主键 `id`
//   纳入相等性与哈希计算，确保即使计数列高频变化，实体在内存集合中的哈希身份依然稳定。
// 【规则级别】[工程规范] 所有 JPA 实体必须拆开使用精细可控的 Lombok 注解，禁止直接贴 `@Data`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：自动生成可读字符串便于日志排查；本实体不含访客隐私信息，因此可以安全输出全部字段。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类是由 Hibernate 托管的 JPA 持久化实体。
// 【作用与原理】配合生产环境 `application.yaml` 的 `ddl-auto: validate`，应用启动时会核对本类字段映射与 Liquibase 所建物理表是否一致。
@Entity
// 【注解】@Table(name = "t_project_stats")（来自 Jakarta Persistence）：显式指定映射的物理表名为 `visitor` 模式下的 `t_project_stats`，
//   与 Liquibase 变更集 `001-init-visitor-schema.yaml` 保持一致。
@Table(name = "t_project_stats")
public class ProjectStatsEntity {

    // 【注解】@Id（来自 Jakarta Persistence）：声明 `id` 为 `t_project_stats` 表的主键列。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：采用数据库自增列生成主键值，
    //   与 Liquibase 建表脚本中的 `autoIncrement: true` 严格匹配，首次插入新作品统计行时由 PostgreSQL 或 H2 自动分配编号。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：配合类上的 `onlyExplicitlyIncluded = true`，指定只有主键 `id` 参与相等性比较。
    @EqualsAndHashCode.Include
    private Long id;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到 `project_slug` 列，设置非空、唯一约束且最大长度 80 个字符。
    // 【作用与原理】作为与简历服务松耦合关联的唯一业务键，保证每个作品只有一行统计记录，并防止并发首次初始化时插入重复行。
    @Column(name = "project_slug", nullable = false, unique = true, length = 80)
    private String projectSlug;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `like_count`，初始值为 `0L`。
    // 【作用与原理】采用基本类型 `long` 避免空指针与装箱开销；已有记录的递增直接由仓储层的原子 SQL 完成。
    @Column(name = "like_count", nullable = false)
    private long likeCount = 0L;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `view_count`，初始值为 `0L`，与点赞数同表存放方便前端一次查询带回。
    @Column(name = "view_count", nullable = false)
    private long viewCount = 0L;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到 `updated_at` 时间戳列，记录最近一次点赞或浏览的 UTC 零时区时间。
    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();
}
