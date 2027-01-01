// 声明本类所属包路径，位于纯 Spring Data JPA 访客业务模块的持久化实体（Entity）包下
package me.eneisyou.jaxp.svc_visitor_jpa.entity;

// 引入 JPA 列映射注解
import jakarta.persistence.Column;
// 引入 JPA 实体标记注解
import jakarta.persistence.Entity;
// 引入 JPA 主键生成策略注解
import jakarta.persistence.GeneratedValue;
// 引入 JPA 主键生成策略枚举
import jakarta.persistence.GenerationType;
// 引入 JPA 主键字段标记注解
import jakarta.persistence.Id;
// 引入 JPA 物理表与 Schema 映射注解
import jakarta.persistence.Table;
// 引入 Lombok 相等性与哈希方法生成注解
import lombok.EqualsAndHashCode;
// 引入 Lombok getter 代码生成注解
import lombok.Getter;
// 引入 Lombok setter 代码生成注解
import lombok.Setter;
// 引入 Lombok toString 代码生成注解
import lombok.ToString;

// 引入 JDK UTC 时间戳类型 Instant，对应数据库 updated_at 列
import java.time.Instant;

/**
 * 【文件定位】项目作品点赞与浏览计数 Spring Data JPA 持久化实体类
 *            （{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/entity/ProjectStatsEntity.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据库持久化实体层（映射表 {@code visitor.t_project_stats}）。
 * - 【作用与原理】
 *   存储每个作品的高频可变点赞数与浏览数，与 {@code resume.t_project} 的低频静态项目正文分 Schema 隔离，
 *   仅凭 {@code projectSlug} 做逻辑关联（严禁跨 Schema SQL JOIN），防止高频点赞反复击穿简历域的 Redis 首屏缓存。
 * - 【调用链路】
 *   {@link me.eneisyou.jaxp.svc_visitor_jpa.repository.ProjectStatsRepository} 负责榜单查询、首次建行与原子 JPQL 更新 -&gt;
 *   {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java} 转为只读
 *   {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java} 中的 {@code ProjectLikeStatsDto}。
 * - 【避坑提醒】
 *   1. JPA 实体严禁使用 {@code @Data}：本实体的 {@code likeCount}/{@code viewCount}/{@code updatedAt} 高频变化，必须拆写 {@code @Getter}/{@code @Setter}/{@code @ToString}
 *      与 {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)} 并仅按主键 {@code id} 判等；
 *   2. 已有作品的点赞/浏览加一必须调用 {@code ProjectStatsRepository} 的 {@code @Modifying(clearAutomatically = true)} 原子 JPQL，
 *      严禁先查出实体在 Java 内存加 1 再 {@code save} 导致并发丢失更新。
 */
// 【注解】@Getter（来自 Lombok）：自动生成全部 5 个字段的 getter；等效于手写 getter 方法。
@Getter
// 【注解】@Setter（来自 Lombok）：自动生成全部 5 个字段的 setter，供首次初始化建行与 Hibernate 反射装配使用。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：限定仅以主键 `id` 计算相等性与哈希值；等效于手工重写 `equals`/`hashCode`。
// 【规则级别】《工程规范》 所有 JPA 实体严禁使用 `@Data`，必须仅按主键或不可变业务键判等。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：生成可读字符串便于日志排错（本实体不含隐私字段，全字段输出安全）。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类受 Hibernate 托管，在真实库启动时接受 `ddl-auto: validate` 校验。
@Entity
// 【注解】@Table(name = "t_project_stats", schema = "visitor")（来自 Jakarta Persistence）：显式指定物理表名和 `visitor` Schema，维持模块化单体 Schema 隔离。
@Table(name = "t_project_stats", schema = "visitor")
public class ProjectStatsEntity {

    // 【注解】@Id（来自 Jakarta Persistence）：声明 `id` 为表 `visitor.t_project_stats` 的主键列。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：交由 PostgreSQL/H2 自增列生成并回填主键，
    //   与 `001-init-visitor-schema.yml` 的 `autoIncrement: true` 严格匹配；等效替代为 `SEQUENCE`（需另建序列）。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：将主键 `id` 设为 `equals`/`hashCode` 唯一依据。
    @EqualsAndHashCode.Include
    private Long id;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空且带数据库唯一约束的 `project_slug` 列（VARCHAR(80)），防止并发首次建行插出重复记录。
    @Column(name = "project_slug", nullable = false, unique = true, length = 80)
    private String projectSlug;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `like_count`，使用基本类型 `long` 初始值 `0L` 避免空指针与装箱开销。
    @Column(name = "like_count", nullable = false)
    private long likeCount = 0L;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `view_count`，初始值 `0L`。
    @Column(name = "view_count", nullable = false)
    private long viewCount = 0L;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到时间戳列 `updated_at`，默认填入当前 UTC 零时区时刻。
    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();
}
