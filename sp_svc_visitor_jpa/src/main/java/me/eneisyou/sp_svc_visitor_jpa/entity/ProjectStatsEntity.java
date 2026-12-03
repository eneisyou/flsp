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
 * 【L1 文件定位】项目作品点赞与浏览计数纯 JPA 实体（对应表 {@code visitor.t_project_stats}）
 * <p>
 * - 微服务读写分离设计说明：简历服务里的项目正文属于“很少改动、极高频读取”的缓存友好型数据，
 *   而点赞和浏览量属于“随时都在递增”的高频写入数据。把统计表独立放在访客服务下、仅用 {@code projectSlug}
 *   逻辑关联而不建跨库物理外键，就能确保访客疯狂点赞时绝不会反复冲掉简历服务的整包缓存。
 * - 高并发点赞防丢设计：本实体的点赞和浏览累加在 {@code ProjectStatsRepository} 里采用数据库原子
 *   {@code UPDATE ... SET like_count = like_count + 1} 语句，彻底杜绝“先查出旧值再内存加一写回”导致的并发覆盖丢赞。
 * - 上下游引用：由 {@code ProjectStatsRepository} 读写，经 {@code VisitorService} 转为 {@code ProjectLikeStatsDto} 返回。
 */
// 【注解】@Getter：Lombok 编译期注解，为所有统计字段自动生成读取方法，避免手写冗余 getter 并保持 JPA 实体代码清爽。
//   严格遵循 JPA 实体不用 @Data 的原则，把 getter、setter、equals/hashCode 与 toString 拆开精准控制。
@Getter
// 【注解】@Setter：Lombok 编译期注解，为每个可变字段生成赋值方法，用于首次初始化新项目统计行以及给 Hibernate 反射装配数据。
//   已有项目的点赞和浏览累加会直接走数据库原子 UPDATE，不会走实体的 setLikeCount 去冒并发覆盖的风险。
@Setter
// 【注解】@EqualsAndHashCode：显式指定 onlyExplicitlyIncluded = true，仅把主键 id 纳入对象相等与哈希计算。
//   这样可以保证即便点赞数、浏览数和更新时间高频变化，实体在内存集合中的哈希身份依然稳定可靠。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString：自动生成包含项目标识、点赞数和浏览数的可读字符串，本实体不包含任何用户隐私字段，因此可安全全量输出排查问题。
//   相比直接贴 @Data，显式声明 @ToString 能清楚表达这是经过隐私审查的有意选择。
@ToString
// 【注解】@Entity：声明本类是受 Hibernate 生命周期管理的 JPA 持久化实体，启动时会参与表结构与列类型一致性校验。
//   任何字段名或列约束的改动都会在应用启动阶段立刻对照 Liquibase 建好的物理表检查，避免运行时才突然炸错。
@Entity
// 【注解】@Table：明确指定本实体映射到当前 visitor 模式下的 t_project_stats 统计表，与 001 建表脚本保持完全一致。
//   由于 JPA 版与 MyBatis 版共用同一张表，保持表名和列名精确对齐是两个服务无冲突互换的前提。
@Table(name = "t_project_stats")
public class ProjectStatsEntity {

    // 【注解】@Id：声明 id 为 t_project_stats 表的主键列，Hibernate 依靠这个主键定位和追踪每一条项目统计记录。
    //   配合下方的自增主键策略，首次给一个从未统计过的新作品点赞时会自动分配唯一编号。
    @Id
    // 【注解】@GeneratedValue：把主键生成策略设为 IDENTITY，完全交给 PostgreSQL 或 H2 的自增列在插入行时自动生成。
    //   这种写法结构直观且与 Liquibase 的 autoIncrement: true 定义严格匹配，免去额外维护数据库序列对象的麻烦。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include：声明只有主键 id 参与实体相等性比较，避免高频变化的计数列破坏集合哈希稳定性。
    //   这是遵循 Lombok + JPA 实体最佳实践的统一规范，与同包其他实体保持完全一致。
    @EqualsAndHashCode.Include
    private Long id;

    // 【注解】@Column：把项目短标识对应到数据库 project_slug 列，设置非空、唯一索引且最长 80 字符。
    //   它作为与简历服务的松耦合业务键，既保证每个作品只存一行统计记录，又能防止并发首次创建时插出重复行。
    @Column(name = "project_slug", nullable = false, unique = true, length = 80)
    private String projectSlug;

    // 【注解】@Column：把累计点赞数对应到数据库 like_count 列，非空且初始值为 0，在点赞接口里由数据库原子加一更新。
    //   采用基础长整型 long 可以避免不必要的装箱开销和空指针判断，也能轻松装下海量计数。
    @Column(name = "like_count", nullable = false)
    private long likeCount = 0L;

    // 【注解】@Column：把累计浏览数对应到数据库 view_count 列，非空且初始值为 0，在浏览接口里同样采用数据库原子加一更新。
    //   与点赞数分离存放于同一行内，前端展示作品卡片时一次查询就能把两个互动指标全部带回。
    @Column(name = "view_count", nullable = false)
    private long viewCount = 0L;

    // 【注解】@Column：把最近一次点赞或浏览的 UTC 时间戳对应到数据库 updated_at 列，方便运营排查统计数据的活跃时间。
    //   每次执行原子 UPDATE 递增计数时，都会同步把当前 Instant 写进这一列。
    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();
}
