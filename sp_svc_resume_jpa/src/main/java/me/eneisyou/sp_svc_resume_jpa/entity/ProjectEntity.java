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
 * 【L1 文件定位】精选项目作品 Spring Data JPA 持久化实体（展示 JPA 全套增删改查与 {@code @Version} 自动乐观锁）
 * <p>
 * - 控制变量对照焦点（自动乐观锁 vs 手写 CAS 乐观锁）：
 *   * 在本 JPA 模块中，只需要在 {@code version} 字段上加一个 {@link Version} 注解，Hibernate 就会在每次更新时自动把 SQL 改写成
 *     {@code UPDATE t_project SET ..., version = version + 1 WHERE id = ? AND version = ?}，一旦并发修改导致影响行数为 0 就自动抛异常回滚；
 *   * 而在 {@code sp_svc_resume_mybatis} 模块中，同样的防并发覆盖机制是由开发者在 {@code ProjectMapper#updateWithOptimisticLock} 里亲手编写
 *     带版本号条件的 SQL 并检查影响行数来实现的，两份代码正好形成教科书级的一对一硬核对照！
 * - Lombok 最佳实践提醒：JPA 实体严禁使用 {@code @Data}，这里显式使用 {@code @Getter}、{@code @Setter}、{@code @ToString}
 *   与 {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)}，并只在主键 {@code id} 上标记 {@code @EqualsAndHashCode.Include}，
 *   确保实体在修改标题、摘要或版本号后放入集合依然不会发生哈希漂移。
 * - 上下游引用：表结构由 Liquibase 001 创建并由 003 增量追加 {@code version} 列；仓储入口为 {@link me.eneisyou.sp_svc_resume_jpa.repository.ProjectRepository}。
 */
// 【注解】@Getter：Lombok 编译期为所有项目属性生成读取方法，避免直接贴 @Data 带来的全字段 hashCode 和懒加载风险。
@Getter
// 【注解】@Setter：Lombok 编译期为所有项目属性生成赋值方法，供业务层写入入参并让 Hibernate 通过脏检查追踪改动。
@Setter
// 【注解】@EqualsAndHashCode：通过 onlyExplicitlyIncluded = true 限定仅比较显式勾选的主键 id 字段，避免业务属性修改后实体在 Set 或 Map 中丢失定位。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString：Lombok 编译期生成调试友好的文本描述方法，方便在日志和测试失败输出中直接观察实体状态。
@ToString
// 【注解】@Entity：声明本类为 JPA 受管持久化实体，启动时由 Hibernate 严格核对各字段是否与数据库表 t_project 匹配。
@Entity
// 【注解】@Table：显式指定物理表名为 t_project，与 Liquibase 001 和 003 变更集保持完全一致。
@Table(name = "t_project")
public class ProjectEntity {

    // =========================================================================
    // 【L2 数据库主键定义（同时作为实体唯一相等性基准）】
    // =========================================================================

    // 【注解】@Id：声明 id 字段为数据库表 t_project 的唯一主键列，Hibernate 会以该主键作为一级缓存里追踪项目实体的唯一标识。
    @Id
    // 【注解】@GeneratedValue：指定 GenerationType.IDENTITY，由 PostgreSQL 自增列或 H2 自增列在插入时自动分配唯一主键。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include：仅将数据库主键 id 纳入 equals 和 hashCode 计算，保证 JPA 实体判等安全可靠。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【L2 项目内容、技术栈与外链字段（与 Liquibase 001 建表约束 1:1 对齐）】
    // =========================================================================

    // 【注解】@Column：将 URL 友好标识 slug 映射到非空且数据库级唯一的列（最大长度 80），与 Service 层的 existsBySlug 预检共同组成防重复双保险。
    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    // 【注解】@Column：将项目主标题映射到非空列 title，最大长度为 120 个字符。
    @Column(nullable = false, length = 120)
    private String title;

    // 【注解】@Column：将项目副标题映射到选填列 subtitle，最大长度为 180 个字符。
    @Column(length = 180)
    private String subtitle;

    // 【注解】@Column：将项目所属分类映射到非空列 category，最大长度为 60 个字符。
    @Column(nullable = false, length = 60)
    private String category;

    // 【注解】@Column：将作品集列表卡片简介映射到非空列 summary，最大长度为 400 个字符。
    @Column(nullable = false, length = 400)
    private String summary;

    // 【注解】@Column：将项目详情页完整正文映射到 TEXT 类型列 content，支持较长的架构说明文档。
    @Column(columnDefinition = "TEXT")
    private String content;

    // 【注解】@Column：将封面图链接映射到蛇形列 cover_url，最大长度为 255 个字符。
    @Column(name = "cover_url", length = 255)
    private String coverUrl;

    // 【注解】@Column：将技术栈标签以逗号拼接形式存入 tech_stack_csv 列（最大长度 400），对外返回 DTO 时再拆回字符串数组。
    @Column(name = "tech_stack_csv", length = 400)
    private String techStackCsv;

    // 【注解】@Column：将源码仓库地址映射到蛇形列 repo_url，最大长度为 255 个字符。
    @Column(name = "repo_url", length = 255)
    private String repoUrl;

    // 【注解】@Column：将在线演示链接映射到蛇形列 demo_url，最大长度为 255 个字符。
    @Column(name = "demo_url", length = 255)
    private String demoUrl;

    // 【注解】@Column：将精选置顶标记映射到非空布尔列 highlight，同时支撑 ProjectRepository 按此标记统计精选项目总数。
    @Column(nullable = false)
    private boolean highlight;

    // 【注解】@Column：将排序权重映射到非空整数列 display_order，配合 Liquibase 001 创建的 B-Tree 索引加速列表排序。
    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    // 【注解】@Column：将项目创建时间映射到 created_at 时间戳列，默认记录对象新建时的当前 UTC 时刻。
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    // =========================================================================
    // 【L2 乐观锁并发控制字段（对齐 Liquibase 003 增量演进脚本）】
    // =========================================================================

    // 【注解】@Version：Jakarta Persistence 乐观锁版本号核心注解，告诉 Hibernate 每次执行 UPDATE 时都自动带上 WHERE version = 旧版本 并将版本号加一；
    //        如果在此期间已经有另一笔请求修改了同一条项目，本次更新影响行数会变成 0，Hibernate 便会立刻抛出 ObjectOptimisticLockingFailureException，防止后提交的数据静默覆盖先提交的成果。
    @Version
    // 【注解】@Column：将乐观锁版本号映射到 Liquibase 003 增量追加的非空整数列 version，新建记录时初始版本号为 0。
    @Column(nullable = false)
    private Long version = 0L;
}
