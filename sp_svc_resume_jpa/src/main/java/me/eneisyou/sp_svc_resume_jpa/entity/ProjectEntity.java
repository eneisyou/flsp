package me.eneisyou.sp_svc_resume_jpa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

/**
 * 【文件定位】精选项目作品 Spring Data JPA 实体类（sp_svc_resume_jpa/.../entity/ProjectEntity.java）
 * <p>
 * - 所属层级：持久层数据库实体（映射物理表 {@code resume.t_project}）。
 * - 【作用与原理】
 *   映射精选项目作品表的全部字段，并通过 {@link Version} 注解演示 JPA/Hibernate 原生自动乐观锁：
 *   每当受管实体被修改并刷盘时，Hibernate 会自动把更新语句改写成
 *   {@code UPDATE t_project SET ..., version = version + 1 WHERE id = ? AND version = ?}；
 *   如果并发期间另一笔请求已抢先改过这条记录，本次 {@code WHERE} 条件匹配行数为 0，Hibernate 会立即抛出
 *   {@code ObjectOptimisticLockingFailureException} 阻止后提交的数据静默覆盖先提交的成果。
 * - 【对比学习】JPA {@code @Version} 自动乐观锁 vs MyBatis 手写 CAS 乐观锁：
 *   * 在本 JPA 模块中，只需给 {@code version} 字段贴上 {@code @Version}，SQL 条件拼装、版本号加 1 和影响行数检查全由 Hibernate 自动接管；
 *   * 在 {@code sp_svc_resume_mybatis} 模块中，同样的防并发覆盖需要开发者在 {@code ProjectMapper#updateWithOptimisticLock}
 *     里手动编写 {@code SET version = version + 1 WHERE id = #{id} AND version = #{expectedVersion}} 并检查返回值是否为 0。
 * - 【调用链路】
 *   表结构由 Liquibase {@code 001-init-resume-schema.yaml} 创建，并由 {@code 003-add-project-version-column.yaml} 增量追加 {@code version} 列 ->
 *   {@link me.eneisyou.sp_svc_resume_jpa.repository.ProjectRepository} 负责持久化读写 ->
 *   {@code ResumeJpaService} 转换为 {@code ResumeContracts.ProjectDto} 返回给上层。
 * - 【避坑提醒】
 *   JPA 实体严禁使用 Lombok {@code @Data}！这里显式拆分 {@code @Getter}、{@code @Setter}、{@code @ToString}
 *   与 {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)}，并只在主键 {@code id} 上标记 {@code @EqualsAndHashCode.Include}，
 *   确保修改标题、摘要或乐观锁版本号递增后，对象在 {@code Set}/{@code Map} 中的哈希值依然稳定不变。
 */
// 【注解】@Getter（来自 Lombok）：编译期为所有字段生成 getter 方法，避开 `@Data` 的全字段判等和懒加载风险。
@Getter
// 【注解】@Setter（来自 Lombok）：编译期为所有字段生成 setter 方法，供 `ResumeJpaService` 写入入参并触发 Hibernate 脏检查。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：限定仅比较显式勾选的主键 `id`，防止修改普通属性或版本号导致哈希漂移。
// 【规则级别】[工程规范] JPA 实体必须只按主键或稳定业务键判等，严禁使用 `@Data`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：编译期生成便于排查日志和测试断言的文本输出方法。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类为 JPA 受管持久化实体，启动时由 Hibernate 校验与 `t_project` 表的结构一致性。
@Entity
// 【注解】@Table(name = "t_project")（来自 Jakarta Persistence）：显式指定对应的物理表名为 `t_project`，与 Liquibase 001 和 003 脚本对齐。
@Table(name = "t_project")
public class ProjectEntity {

    // =========================================================================
    // 【分区】数据库主键定义（同时作为实体唯一相等性基准）
    // =========================================================================

    // 【注解】@Id（来自 Jakarta Persistence）：声明 `id` 为表 `t_project` 的唯一主键列，作为 Hibernate 一级缓存追踪实体的唯一标识。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：插入时由 PostgreSQL 或 H2 的自增列自动生成并回填主键。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：仅将主键 `id` 纳入 `equals` 和 `hashCode` 计算。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【分区】项目内容、技术栈与外链字段（与 Liquibase 001 建表定义一一对应）
    // =========================================================================

    // 【注解】@Column（来自 Jakarta Persistence）：将 URL 唯一路径标识 `slug` 映射到非空且带数据库级唯一约束的列（最长 80），与 Service 层的 `existsBySlug` 预检共同防重。
    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    // 【注解】@Column（来自 Jakarta Persistence）：将项目主标题映射到非空列 `title`，最大长度 120。
    @Column(nullable = false, length = 120)
    private String title;

    // 【注解】@Column（来自 Jakarta Persistence）：将项目副标题映射到选填列 `subtitle`，最大长度 180。
    @Column(length = 180)
    private String subtitle;

    // 【注解】@Column（来自 Jakarta Persistence）：将项目所属分类映射到非空列 `category`，最大长度 60。
    @Column(nullable = false, length = 60)
    private String category;

    // 【注解】@Column（来自 Jakarta Persistence）：将列表卡片简介映射到非空列 `summary`，最大长度 400。
    @Column(nullable = false, length = 400)
    private String summary;

    // 【注解】@Column（来自 Jakarta Persistence）：将详情页长正文映射到 `TEXT` 列 `content`。
    @Column(columnDefinition = "TEXT")
    private String content;

    // 【注解】@Column（来自 Jakarta Persistence）：将封面图链接映射到列 `cover_url`，最大长度 255。
    @Column(name = "cover_url", length = 255)
    private String coverUrl;

    // 【注解】@Column（来自 Jakarta Persistence）：将技术栈标签按逗号拼接存入 `tech_stack_csv` 列（最大长度 400），转为 DTO 时再拆回字符串数组。
    @Column(name = "tech_stack_csv", length = 400)
    private String techStackCsv;

    // 【注解】@Column（来自 Jakarta Persistence）：将源码仓库链接映射到列 `repo_url`，最大长度 255。
    @Column(name = "repo_url", length = 255)
    private String repoUrl;

    // 【注解】@Column（来自 Jakarta Persistence）：将在线演示链接映射到列 `demo_url`，最大长度 255。
    @Column(name = "demo_url", length = 255)
    private String demoUrl;

    // 【注解】@Column（来自 Jakarta Persistence）：将精选置顶标记映射到非空布尔列 `highlight`，供 `ProjectRepository#countByHighlightTrue` 统计精选项目数量。
    @Column(nullable = false)
    private boolean highlight;

    // 【注解】@Column（来自 Jakarta Persistence）：将排序权重映射到非空整数列 `display_order`，配合 Liquibase 001 创建的 `idx_project_display_order` 索引加速排序查询。
    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    // 【注解】@Column（来自 Jakarta Persistence）：将创建时间映射到 `created_at` 时间戳列，默认记录对象创建时的 UTC 时刻。
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    // =========================================================================
    // 【分区】乐观锁并发控制字段（对齐 Liquibase 003 增量加列脚本）
    // =========================================================================

    // 【注解】@Version（来自 Jakarta Persistence）：声明 `version` 为乐观锁版本号列。
    // 【作用与原理】每次更新本实体时，Hibernate 自动在 SQL 中加上 `WHERE version = 旧版本号` 并把列值加 1；
    //   若期间已被其他事务修改导致影响行数为 0，立刻抛出乐观锁冲突异常并回滚，彻底防止并发写覆盖（Lost Update）。
    // 【避坑提醒】不要在业务代码里手工 `setVersion(version + 1)`，版本号递增必须交给 Hibernate 自己管理，否则容易破坏乐观锁比对基准。
    @Version
    // 【注解】@Column（来自 Jakarta Persistence）：映射到 Liquibase 003 增量追加的非空列 `version`，新建记录默认从 `0L` 起步。
    @Column(nullable = false)
    private Long version = 0L;
}
