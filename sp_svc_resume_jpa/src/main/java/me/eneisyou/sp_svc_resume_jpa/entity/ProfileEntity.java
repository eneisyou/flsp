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
 * 【L1 文件定位】个人档案 Spring Data JPA 持久化实体（映射数据库表 {@code resume.t_profile}）
 * <p>
 * - 业务作用：保存站主个人名片、一句话职业定位、个人简介、联系方式以及前端 3D 形象模型的路径，供首屏聚合接口和档案编辑接口读写。
 * - Lombok 最佳实践教学（为什么 JPA 实体绝对不能使用 {@code @Data}？）：
 *   1) {@code @Data} 会把所有普通业务字段都算进 {@code equals} 和 {@code hashCode} 里，一旦实体放进 {@code Set} 或 {@code Map} 后修改了姓名或简介，
 *      或者对象刚新建时主键为 {@code null}、落库后主键变成自增数字，对象的哈希值就会发生突变，导致集合再也查不到这个对象；
 *   2) 如果实体将来新增了 {@code @OneToMany} 或 {@code @ManyToOne} 双向关联，{@code @Data} 自动生成的 {@code toString} 和 {@code hashCode}
 *      还会触发双方互相调用引发 {@code StackOverflowError}，甚至在打印日志时意外触发大量隐藏的懒加载查询；
 *   3) 因此 JPA 实体必须拆开写 {@code @Getter} + {@code @Setter} + {@code @ToString} + {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)}，
 *      并且只把 {@code @EqualsAndHashCode.Include} 标在主键 {@code id} 上，把对象相等性严格锁定在数据库主键维度！
 * - 上下游引用：表结构由 Liquibase 001 脚本创建，由 {@link me.eneisyou.sp_svc_resume_jpa.repository.ProfileRepository} 负责持久化读写，
 *   对外返回前会经 {@code ResumeJpaService} 转换为不可变契约 {@code ResumeContracts.ProfileDto}。
 */
// 【注解】@Getter：Lombok 编译期自动为本类所有字段生成读取方法（如 getFullName），只生成读取器而不会像 @Data 那样偷偷生成危险的全字段 equals 和 hashCode。
@Getter
// 【注解】@Setter：Lombok 编译期自动为本类所有字段生成赋值方法（如 setHeadline），让 ResumeJpaService 在事务内直接修改受管实体字段，从而触发 Hibernate 脏检查自动生成 UPDATE 语句。
@Setter
// 【注解】@EqualsAndHashCode：显式开启 onlyExplicitlyIncluded = true，强制 Lombok 只把下面明确标了 @EqualsAndHashCode.Include 的主键 id 纳入相等性和哈希计算，彻底杜绝修改普通字段导致集合哈希错乱的问题。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString：Lombok 编译期生成便于调试与日志排查的字符串输出方法；如果未来本类新增延迟加载的关联集合字段，可以配合 @ToString.Exclude 轻松排除掉而不影响当前标量字段打印。
@ToString
// 【注解】@Entity：Jakarta Persistence 核心实体声明注解，告诉 Hibernate 本类直接对应一张数据库表，并在应用启动时接受 spring.jpa.hibernate.ddl-auto=validate 的表结构一致性检查。
@Entity
// 【注解】@Table：显式指定本实体映射到的物理数据库表名为 t_profile，避免 Hibernate 按照类名默认推导成 profile_entity 而和 Liquibase 建出的表对不上。
@Table(name = "t_profile")
public class ProfileEntity {

    // =========================================================================
    // 【L2 数据库主键定义（同时作为实体唯一相等性基准）】
    // =========================================================================

    // 【注解】@Id：声明 id 字段是数据库表 t_profile 的唯一主键列，Hibernate 会以该主键作为一级缓存里识别实体对象的唯一钥匙。
    @Id
    // 【注解】@GeneratedValue：配置主键生成策略为 GenerationType.IDENTITY，表示新增记录时把主键分配完全交给底层数据库自增列（PostgreSQL BIGSERIAL 或 H2 AUTO_INCREMENT）生成。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include：明确指定只有主键 id 参与 equals 和 hashCode 计算，与类上的 @EqualsAndHashCode(onlyExplicitlyIncluded = true) 配合实现 JPA 实体安全判等。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【L2 个人名片业务字段（列名、可空性与长度全部与 Liquibase 001 建表脚本严格一致）】
    // =========================================================================

    // 【注解】@Column：把 Java 驼峰属性 fullName 映射到数据库蛇形列 full_name，并声明不可为空且最大长度 64，供 Hibernate 启动时校验表结构。
    @Column(name = "full_name", nullable = false, length = 64)
    private String fullName;

    // 【注解】@Column：将个人职业定位映射到非空列 headline，最大长度 200 个字符，与前端名片区展示标题和建表脚本一致。
    @Column(nullable = false, length = 200)
    private String headline;

    // 【注解】@Column：将个人详细介绍映射到非空的长文本列 bio，显式声明 columnDefinition = "TEXT" 以准确对齐 PostgreSQL 的 TEXT 类型而非默认 VARCHAR(255)。
    @Column(nullable = false, columnDefinition = "TEXT")
    private String bio;

    // 【注解】@Column：将所在城市或办公方式映射到选填列 location，最大长度为 80 个字符。
    @Column(length = 80)
    private String location;

    // 【注解】@Column：将公开联系邮箱映射到选填列 email，最大长度为 120 个字符。
    @Column(length = 120)
    private String email;

    // 【注解】@Column：把驼峰字段 githubUrl 显式映射到蛇形列 github_url，最大长度为 255 个字符。
    @Column(name = "github_url", length = 255)
    private String githubUrl;

    // 【注解】@Column：把驼峰字段 avatarModelUrl 显式映射到蛇形列 avatar_model_url，存储前端 3D 舞台要加载的 .glb 模型路径，最大长度 255。
    @Column(name = "avatar_model_url", length = 255)
    private String avatarModelUrl;

    // 【注解】@Column：把求职状态开关映射到非空布尔列 open_to_work，新建实体时默认初始化为 true 表示当前开放求职交流。
    @Column(name = "open_to_work", nullable = false)
    private boolean openToWork = true;

    // 【注解】@Column：将最近一次更新档案的 UTC 时间戳映射到 updated_at 列，默认初始化为对象创建时的当前时刻。
    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();
}
