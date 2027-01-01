// 声明本类所属包路径，位于纯 Spring Data JPA 简历业务模块的持久化实体（Entity）包下
package me.eneisyou.jaxp.svc_resume_jpa.entity;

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
// 引入 JPA 乐观锁版本号注解，让 Hibernate 自动在 UPDATE 语句附加版本比对与递增
import jakarta.persistence.Version;
// 引入 Lombok 相等性与哈希方法生成注解
import lombok.EqualsAndHashCode;
// 引入 Lombok getter 代码生成注解
import lombok.Getter;
// 引入 Lombok setter 代码生成注解
import lombok.Setter;
// 引入 Lombok toString 代码生成注解
import lombok.ToString;

// 引入 JDK UTC 时间戳类型 Instant，对应数据库 created_at 列
import java.time.Instant;

/**
 * 【文件定位】精选项目作品 Spring Data JPA 持久化实体类（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProjectEntity.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据库持久化实体层（映射物理表 {@code resume.t_project}）。
 * - 【作用与原理】
 *   映射 {@code resume.t_project} 表的全部 15 个字段，并在 {@code version} 字段上标注 JPA {@link Version} 实现 Hibernate 自动乐观锁：
 *   每当受管实体被修改并刷盘（例如 {@code ProjectRepository#saveAndFlush}）时，Hibernate 会自动生成
 *   {@code UPDATE resume.t_project SET ..., version = version + 1 WHERE id = ? AND version = ?}；
 *   若并发期间已有另一笔事务改过该记录导致受影响行数为 {@code 0}，Hibernate 会立即抛出 {@code ObjectOptimisticLockingFailureException}
 *   （并由 {@code spring/lib_config/.../GlobalExceptionHandler.java} 统一转换为 HTTP 409）阻止旧数据静默覆盖新数据。
 * - 【对比学习】JPA {@code @Version} 自动乐观锁 vs MyBatis 手写 CAS 乐观锁：
 *   - 本模块：只需贴 {@code @Version}，SQL 条件、版本号自增与受影响行数检查由 Hibernate 自动接管；
 *   - 对照组 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/ProjectMapper.java}：
 *     由开发者在 {@code updateWithOptimisticLock} 中显式手写 <code>SET ..., version = version + 1 WHERE id = #{id} AND version = #{version}</code> 并判断返回行数是否为 0。
 * - 【调用链路】
 *   物理表由 {@code 001-init-resume-schema.yml} 创建并由 {@code 003-add-project-version-column.yml} 增量追加 {@code version} 列 -&gt;
 *   {@link me.eneisyou.jaxp.svc_resume_jpa.repository.ProjectRepository} 读写本实体 -&gt;
 *   {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java}
 *   转换为对外只读 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java} 中的 {@code ProjectDto}。
 * - 【避坑提醒】
 *   JPA 实体严禁使用 {@code @Data}！本类拆分使用 {@code @Getter} + {@code @Setter} + {@code @ToString} + {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)}
 *   并仅勾选主键 {@code id}，确保修改标题、简介或 {@code @Version} 自动递增后对象哈希值保持稳定。
 */
// 【注解】@Getter（来自 Lombok）：自动生成全部 15 个字段的 getter（布尔字段为 `isHighlight()`）。
@Getter
// 【注解】@Setter（来自 Lombok）：自动生成全部 15 个字段的 setter，供 `ResumeJpaService#applyProjectFields` 修改受管实体。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：仅以主键 `id` 判断相等性与计算哈希值；等效于手工重写 `equals`/`hashCode`。
// 【规则级别】《工程规范》 JPA 实体严禁对可变业务字段或版本号计算 `equals`/`hashCode`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：自动生成可读的字段文本表示，方便测试断言与日志排查。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类受 Hibernate 持久化上下文托管。
@Entity
// 【注解】@Table(name = "t_project", schema = "resume")（来自 Jakarta Persistence）：显式映射到 `resume.t_project` 表，维持业务域 Schema 隔离。
@Table(name = "t_project", schema = "resume")
public class ProjectEntity {

    // =========================================================================
    // 【分区】数据库主键定义（同时作为实体唯一相等性基准）
    // =========================================================================

    // 【注解】@Id（来自 Jakarta Persistence）：声明 `id` 为表 `resume.t_project` 的主键列。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：使用数据库自增主键策略，对齐建表脚本 `autoIncrement: true`。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：仅将主键 `id` 纳入 `equals`/`hashCode`。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【分区】项目内容、技术栈与外链字段（与 001-init-resume-schema.yml 一一对应）
    // =========================================================================

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空且带数据库级唯一约束的 `slug` 列（VARCHAR(80)），与 Service 查重共同防重。
    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `title`（VARCHAR(120)），记录项目主标题。
    @Column(nullable = false, length = 120)
    private String title;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `subtitle`（VARCHAR(180)），记录项目副标题。
    @Column(length = 180)
    private String subtitle;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `category`（VARCHAR(60)），记录项目分类。
    @Column(nullable = false, length = 60)
    private String category;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `summary`（VARCHAR(400)），记录卡片简介。
    @Column(nullable = false, length = 400)
    private String summary;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到 `TEXT` 长文本列 `content`，记录项目详情页正文。
    @Column(columnDefinition = "TEXT")
    private String content;

    // 【注解】@Column（来自 Jakarta Persistence）：把 `coverUrl` 映射到可空列 `cover_url`（VARCHAR(255)）。
    @Column(name = "cover_url", length = 255)
    private String coverUrl;

    // 【注解】@Column（来自 Jakarta Persistence）：把 `techStackCsv` 映射到可空列 `tech_stack_csv`（VARCHAR(400)），存英文逗号拼接的技术栈标签。
    @Column(name = "tech_stack_csv", length = 400)
    private String techStackCsv;

    // 【注解】@Column（来自 Jakarta Persistence）：把 `repoUrl` 映射到可空列 `repo_url`（VARCHAR(255)）。
    @Column(name = "repo_url", length = 255)
    private String repoUrl;

    // 【注解】@Column（来自 Jakarta Persistence）：把 `demoUrl` 映射到可空列 `demo_url`（VARCHAR(255)）。
    @Column(name = "demo_url", length = 255)
    private String demoUrl;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空布尔列 `highlight`，供 `ProjectRepository#countByHighlightTrue` 统计精选作品数。
    @Column(nullable = false)
    private boolean highlight;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空整数列 `display_order`（建有索引 `idx_project_display_order`）。
    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到时间戳列 `created_at`，新建实例时默认填入当前 UTC 时刻。
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    // =========================================================================
    // 【分区】乐观锁并发控制字段（对应 003-add-project-version-column.yml 增量加列）
    // =========================================================================

    // 【注解】@Version（来自 Jakarta Persistence）：
    //   1. 作用与效果：激活 Hibernate 乐观锁；每次更新本实体时自动生成 `SET ..., version = version + 1 WHERE id = ? AND version = ?`，
    //      受影响行数为 0 时抛出 `ObjectOptimisticLockingFailureException` 回滚事务，防止并发写覆盖（Lost Update）。
    //   2. 等效替代：纯 MyBatis 手写带 `AND version = #{version}` 条件的 CAS UPDATE SQL（见 `spring/svc_resume_mybatis/.../ProjectMapper.java`）；
    //      或数据库悲观行锁 `@Lock(LockModeType.PESSIMISTIC_WRITE)`（`SELECT ... FOR UPDATE`，并发吞吐更低）。
    // 【避坑提醒】不要在业务代码中手工 `setVersion(version + 1)`，递增由 Hibernate 自动托管。
    @Version
    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `version`（BIGINT NOT NULL DEFAULT 0），新建记录从 `0L` 起步。
    @Column(nullable = false)
    private Long version = 0L;
}
