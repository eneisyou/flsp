package me.eneisyou.sp_svc_resume.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * 【L1 文件定位】精选项目作品 JPA 持久化实体（JPA 完整 CRUD + {@code @Version} 乐观锁教学标杆）
 * <p>
 * - 持久化分工对照：
 *   * 本实体（{@code t_project}）完整示范 **Spring Data JPA** 生态：自动表映射、脏检查（Dirty Checking）、
 *     {@link Version} 乐观锁防并发覆盖、派生方法查询与 JPQL {@code @Query}；
 *   * 同服务内的 {@code SkillRecord} + {@code SkillMapper}（{@code t_skill}）完整示范 **MyBatis 4.0.1** 全套 CRUD。
 * - 上下游引用：
 *   * 表结构与演进：{@code 001-init-resume-schema.yaml} + {@code 003-add-project-version-column.yaml}（新增 version 列）；
 *   * 仓储接口：{@link me.eneisyou.sp_svc_resume.repository.ProjectRepository}；
 *   * 切片测试：{@code ResumeRepositorySliceTest}（验证 {@code @DataJpaTest} 与乐观锁版本号自增）。
 */
// 【注解】@Getter：Lombok 编译期 getter 生成注解（JPA 实体严禁使用 @Data，避免 equals/hashCode/toString 陷阱）。
// 【性质】[JPA + Lombok 规范]
@Getter
// 【注解】@Setter：Lombok 编译期 setter 生成注解，供 ResumeService 写入字段并由 Hibernate 脏检查自动同步至数据库。
@Setter
// 【注解】@Entity：Jakarta Persistence（JPA）核心注解，声明本类为受管实体，启动时由 Hibernate 校验与 `t_project` 表结构一致。
// 【性质】[JPA 强制]
@Entity
// 【注解】@Table：显式映射物理表名 `t_project`，精准对齐 Liquibase 001 与 003 变更集。
@Table(name = "t_project")
public class ProjectEntity {

    // =========================================================================
    // 【L2 主键定义】
    // =========================================================================

    // 【注解】@Id：声明 `id` 为表 `t_project` 的数据库主键列。
    @Id
    // 【注解】@GeneratedValue：采用数据库自增主键策略（`GenerationType.IDENTITY`），与 PostgreSQL BIGSERIAL / H2 自增列匹配。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // =========================================================================
    // 【L2 项目核心内容与外链字段（对齐 Liquibase 001）】
    // =========================================================================

    // 【注解】@Column：JPA 列映射注解，绑定非空唯一列 `slug VARCHAR(80)`，既在 DB 层防并发重复写入，又支撑前端 `/projects/:slug` 局域路由。
    // 【性质】[数据完整性约束] 与 Service 层 `existsBySlug` 预检构成双层防线。
    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    // 【注解】@Column：映射非空项目主标题列 `title VARCHAR(120)`
    @Column(nullable = false, length = 120)
    private String title;

    // 【注解】@Column：映射可选项目副标题列 `subtitle VARCHAR(180)`
    @Column(length = 180)
    private String subtitle;

    // 【注解】@Column：映射非空项目分类列 `category VARCHAR(60)`
    @Column(nullable = false, length = 60)
    private String category;

    // 【注解】@Column：映射非空项目卡片摘要列 `summary VARCHAR(400)`
    @Column(nullable = false, length = 400)
    private String summary;

    // 【注解】@Column：映射详情正文长文本列 `content TEXT`（显式声明 columnDefinition 对齐 PostgreSQL TEXT）
    @Column(columnDefinition = "TEXT")
    private String content;

    // 【注解】@Column：映射蛇形封面图地址列 `cover_url VARCHAR(255)`
    @Column(name = "cover_url", length = 255)
    private String coverUrl;

    // 【注解】@Column：映射技术栈 CSV 存储列 `tech_stack_csv VARCHAR(400)`（Service 层按逗号拆分为 List<String>）
    @Column(name = "tech_stack_csv", length = 400)
    private String techStackCsv;

    // 【注解】@Column：映射代码仓库链接列 `repo_url VARCHAR(255)`
    @Column(name = "repo_url", length = 255)
    private String repoUrl;

    // 【注解】@Column：映射在线演示链接列 `demo_url VARCHAR(255)`
    @Column(name = "demo_url", length = 255)
    private String demoUrl;

    // 【注解】@Column：映射非空布尔列 `highlight`（标识是否为精选置顶项目，支撑 ProjectRepository#countByHighlightTrue）
    @Column(nullable = false)
    private boolean highlight;

    // 【注解】@Column：映射非空排序权重列 `display_order`（建有 B-Tree 索引 `idx_project_display_order` 加速有序查询）
    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    // 【注解】@Column：映射项目创建时间戳列 `created_at TIMESTAMP`（默认初始化为当前 UTC 时间）
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    // =========================================================================
    // 【L2 并发控制字段（对齐 Liquibase 003 增量演进变更集）】
    // =========================================================================

    /**
     * 【作用】JPA 乐观锁（Optimistic Locking）版本号字段。
     * 【原理】每次执行 UPDATE 时，Hibernate 自动在 SQL 中拼上
     *         {@code UPDATE t_project SET ..., version = version + 1 WHERE id = ? AND version = ?}；
     *         若两个管理员同时打开编辑页并先后提交，后提交者因数据库 version 已变化导致更新行数为 0，
     *         Hibernate 立刻抛出 {@code ObjectOptimisticLockingFailureException} 阻止「静默覆盖丢失更新」！
     * 【性质】[JPA 企业并发最佳实践] 对应 Liquibase 003 变更集新增的 {@code version BIGINT NOT NULL DEFAULT 0} 列。
     */
    // 【注解】@Version：JPA 乐观锁版本号核心注解，驱动 Hibernate 在每次 UPDATE 时自动校验并自增版本号防并发覆盖。
    // 【联动】已由 Liquibase 003 增量加列，并由 ResumeRepositorySliceTest#shouldIncrementOptimisticLockVersionOnUpdate 验证生效。
    @Version
    // 【注解】@Column：映射非空版本号列 `version BIGINT NOT NULL DEFAULT 0`
    @Column(nullable = false)
    private Long version = 0L;
}
