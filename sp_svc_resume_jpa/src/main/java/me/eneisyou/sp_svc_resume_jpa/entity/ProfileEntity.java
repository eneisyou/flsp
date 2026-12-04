package me.eneisyou.sp_svc_resume_jpa.entity;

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
 * 【文件定位】个人档案 Spring Data JPA 实体类（sp_svc_resume_jpa/.../entity/ProfileEntity.java）
 * <p>
 * - 所属层级：持久层数据库实体（映射物理表 {@code resume.t_profile}）。
 * - 【作用与原理】
 *   保存站主个人名片、一句话职业定位、个人简介、联系方式和前端 3D 形象模型地址，
 *   由 Hibernate 在事务内追踪字段变更并在提交时自动生成 {@code INSERT}/{@code UPDATE} 语句。
 * - 【调用链路】
 *   物理表由 Liquibase {@code 001-init-resume-schema.yaml} 创建 ->
 *   {@link me.eneisyou.sp_svc_resume_jpa.repository.ProfileRepository} 负责读写本实体 ->
 *   {@code ResumeJpaService} 将本实体转换成不可变的 {@code ResumeContracts.ProfileDto} 返回给上层。
 * - 【避坑提醒】为什么 JPA {@code @Entity} 绝对不能使用 Lombok {@code @Data}？
 *   1. {@code @Data} 会把所有普通字段算进 {@code equals} 和 {@code hashCode}；实体放进 {@code Set} 或 {@code Map} 后，
 *      只要修改姓名/简介，或刚新建时主键为 {@code null}、写入数据库后拿到自增主键，哈希值就会突变，导致集合再也查不到这个对象；
 *   2. 如果实体以后增加了 {@code @OneToMany} / {@code @ManyToOne} 双向关联，{@code @Data} 生成的 {@code toString} 和
 *      {@code hashCode} 还会互相递归引发 {@code StackOverflowError}，或者在打日志时意外触发大量隐藏的懒加载查询；
 *   3. 因此 JPA 实体必须拆开写 {@code @Getter} + {@code @Setter} + {@code @ToString} +
 *      {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)}，并只把 {@code @EqualsAndHashCode.Include} 标在主键 {@code id} 上。
 */
// 【注解】@Getter（来自 Lombok）：编译期自动为本类全部字段生成 getter 方法（如 `getFullName()`），避免手写样板代码，也不引入 `@Data` 的判等隐患。
@Getter
// 【注解】@Setter（来自 Lombok）：编译期自动生成 setter 方法（如 `setHeadline(...)`），让 `ResumeJpaService` 在事务内直接修改受管实体字段，触发 Hibernate 脏检查自动发出 `UPDATE`。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：强制只用下方明确标注 `@EqualsAndHashCode.Include` 的主键 `id` 参与相等性与哈希计算，防止修改普通字段破坏集合定位。
// 【规则级别】[工程规范] JPA 实体类应只基于主键或不可变业务键定义 `equals`/`hashCode`，严禁使用 `@Data`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：编译期生成便于日志和调试阅读的字符串方法；未来若新增懒加载关联字段，可配合 `@ToString.Exclude` 安全排除。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类是受 JPA / Hibernate 管理的数据库实体，启动时会接受 `spring.jpa.hibernate.ddl-auto=validate` 的表结构一致性校验。
@Entity
// 【注解】@Table(name = "t_profile")（来自 Jakarta Persistence）：显式指定对应的物理表名为 `t_profile`，避免 Hibernate 默认按类名推导出 `profile_entity` 而与 Liquibase 建表脚本对不上。
@Table(name = "t_profile")
public class ProfileEntity {

    // =========================================================================
    // 【分区】数据库主键定义（同时作为实体唯一相等性基准）
    // =========================================================================

    // 【注解】@Id（来自 Jakarta Persistence）：声明 `id` 为表 `t_profile` 的主键列，Hibernate 用它在持久化上下文一级缓存中唯一识别实体对象。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：使用数据库自增主键策略，插入时由 PostgreSQL `BIGSERIAL` 或 H2 `AUTO_INCREMENT` 自动分配并回填主键。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：显式指定仅主键 `id` 参与 `equals` 和 `hashCode` 计算。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【分区】个人名片业务字段（与 Liquibase 001 建表定义一一对应）
    // =========================================================================

    // 【注解】@Column（来自 Jakarta Persistence）：把驼峰字段 `fullName` 映射到非空列 `full_name`，最大长度 64，与 `001-init-resume-schema.yaml` 保持一致。
    @Column(name = "full_name", nullable = false, length = 64)
    private String fullName;

    // 【注解】@Column（来自 Jakarta Persistence）：将个人职业定位映射到非空列 `headline`，最大长度 200。
    @Column(nullable = false, length = 200)
    private String headline;

    // 【注解】@Column（来自 Jakarta Persistence）：将个人简介映射到非空长文本列 `bio`，显式声明 `columnDefinition = "TEXT"` 对齐 PostgreSQL `TEXT` 列而非默认的 `VARCHAR(255)`。
    @Column(nullable = false, columnDefinition = "TEXT")
    private String bio;

    // 【注解】@Column（来自 Jakarta Persistence）：将所在城市或办公方式映射到选填列 `location`，最大长度 80。
    @Column(length = 80)
    private String location;

    // 【注解】@Column（来自 Jakarta Persistence）：将公开联系邮箱映射到选填列 `email`，最大长度 120。
    @Column(length = 120)
    private String email;

    // 【注解】@Column（来自 Jakarta Persistence）：将驼峰字段 `githubUrl` 映射到列 `github_url`，最大长度 255。
    @Column(name = "github_url", length = 255)
    private String githubUrl;

    // 【注解】@Column（来自 Jakarta Persistence）：将驼峰字段 `avatarModelUrl` 映射到列 `avatar_model_url`（最大长度 255），保存前端 3D 舞台加载的 `.glb` 模型路径。
    @Column(name = "avatar_model_url", length = 255)
    private String avatarModelUrl;

    // 【注解】@Column（来自 Jakarta Persistence）：将求职开关映射到非空布尔列 `open_to_work`，新建对象默认初始化为 `true`。
    @Column(name = "open_to_work", nullable = false)
    private boolean openToWork = true;

    // 【注解】@Column（来自 Jakarta Persistence）：将最近修改时间映射到 `updated_at` 时间戳列，默认记录对象创建时的当前 UTC 时刻。
    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();
}
