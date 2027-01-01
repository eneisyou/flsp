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
 * 【文件定位】个人档案 Spring Data JPA 持久化实体类（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProfileEntity.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据库持久化实体层（映射物理表 {@code resume.t_profile}）。
 * - 【作用与原理】
 *   映射 {@code resume.t_profile} 表的个人档案记录（表结构由 {@code spring/svc_resume_jpa/src/main/resources/db/changelog/resume/001-init-resume-schema.yml} 创建），
 *   由 Hibernate 持久化上下文追踪受管实体的字段变化，在事务提交或调用 {@code ProfileRepository#save} 时自动决定发 {@code INSERT} 还是脏检查 {@code UPDATE}。
 * - 【调用链路】
 *   {@link me.eneisyou.jaxp.svc_resume_jpa.repository.ProfileRepository} 负责读写本实体 -&gt;
 *   {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java}
 *   将本实体转换为不可变只读 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java} 中的 {@code ProfileDto} 输出。
 * - 【避坑提醒】为什么 JPA {@code @Entity} 严禁贴 Lombok {@code @Data}？
 *   1. {@code @Data} 会把所有普通可变字段算入 {@code equals}/{@code hashCode}，把实体放进 {@code Set}/{@code Map} 后修改姓名/简介或回填自增主键都会导致哈希漂移；
 *   2. 未来若新增 {@code @OneToMany}/{@code @ManyToOne} 双向关联，{@code @Data} 的 {@code toString}/{@code hashCode} 还会引发无限递归 {@code StackOverflowError} 或触发意外懒加载查询；
 *   3. 因此必须显式拆写 {@code @Getter} + {@code @Setter} + {@code @ToString} + {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)} 并只包含主键 {@code id}。
 */
// 【注解】@Getter（来自 Lombok）：自动生成全部 10 个字段的 getter（布尔字段为 `isOpenToWork()`）；等效于手工编写 getter。
@Getter
// 【注解】@Setter（来自 Lombok）：自动生成全部 10 个字段的 setter，供 `ResumeJpaService#updateProfile` 直接修改受管实体触发 Hibernate 脏检查。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：限定仅以主键 `id` 计算相等性与哈希值；等效于手工重写 `equals`/`hashCode` 仅比对 `id`。
// 【规则级别】《工程规范》 JPA 实体严禁对可变业务字段计算 `equals`/`hashCode`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：自动生成可读的字段文本描述，便于调试日志排错。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类受 Hibernate 托管，启动时在真实库上接受 `ddl-auto: validate` 校验。
@Entity
// 【注解】@Table(name = "t_profile", schema = "resume")（来自 Jakarta Persistence）：显式指定物理表名和 `resume` Schema，维持模块化单体 Schema 隔离。
@Table(name = "t_profile", schema = "resume")
public class ProfileEntity {

    // =========================================================================
    // 【分区】数据库主键定义（同时作为实体唯一相等性基准）
    // =========================================================================

    // 【注解】@Id（来自 Jakarta Persistence）：声明 `id` 为表 `resume.t_profile` 的主键列。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：交由 PostgreSQL/H2 自增列分配主键并在插入后回填；
    //   等效替代为 `SEQUENCE`（需另建序列），此处与 `001-init-resume-schema.yml` 的 `autoIncrement: true` 严格匹配。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：指定仅主键 `id` 参与 `equals`/`hashCode`。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【分区】个人档案业务字段（与 001-init-resume-schema.yml 建表定义一一对应）
    // =========================================================================

    // 【注解】@Column（来自 Jakarta Persistence）：把驼峰属性 `fullName` 映射到非空列 `full_name`（VARCHAR(64)）。
    @Column(name = "full_name", nullable = false, length = 64)
    private String fullName;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `headline`（VARCHAR(200)），记录职业定位标题。
    @Column(nullable = false, length = 200)
    private String headline;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空长文本列 `bio`，显式声明 `columnDefinition = "TEXT"` 对齐数据库 `TEXT` 列。
    @Column(nullable = false, columnDefinition = "TEXT")
    private String bio;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `location`（VARCHAR(80)），记录所在城市和办公模式。
    @Column(length = 80)
    private String location;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `email`（VARCHAR(120)），记录公开联系邮箱。
    @Column(length = 120)
    private String email;

    // 【注解】@Column（来自 Jakarta Persistence）：把 `githubUrl` 映射到可空列 `github_url`（VARCHAR(255)）。
    @Column(name = "github_url", length = 255)
    private String githubUrl;

    // 【注解】@Column（来自 Jakarta Persistence）：把 `avatarModelUrl` 映射到可空列 `avatar_model_url`（VARCHAR(255)），记录前端 3D 形象模型路径。
    @Column(name = "avatar_model_url", length = 255)
    private String avatarModelUrl;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空布尔列 `open_to_work`，默认初始化为 `true` 对齐建表脚本默认值。
    @Column(name = "open_to_work", nullable = false)
    private boolean openToWork = true;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到时间戳列 `updated_at`，记录最近修改的 UTC 时刻。
    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();
}
