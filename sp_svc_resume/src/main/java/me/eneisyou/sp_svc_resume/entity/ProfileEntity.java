package me.eneisyou.sp_svc_resume.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * 【L1 文件定位】个人档案 JPA 持久化实体（对应数据库表 {@code resume.t_profile}）
 * <p>
 * - 持久化分工：本实体与 {@link ExperienceEntity}、{@link ProjectEntity} 共同构成 **Spring Data JPA 独立全流程**。
 * - 上下游引用：
 *   * 表结构源头：{@code db/changelog/changes/001-init-resume-schema.yaml}；
 *   * 仓储接口：{@link me.eneisyou.sp_svc_resume.repository.ProfileRepository}；
 *   * 对外契约：经 {@code ResumeService#toProfileDto} 转换为不可变 {@code ResumeContracts.ProfileDto}。
 */
// 【注解】@Getter：Lombok 编译期 getter 生成注解（配合 @Setter 使用，严禁在 JPA Entity 上贴 @Data！）。
// 【原理/JPA 高频大坑】Lombok @Data 会基于全部字段自动生成 equals/hashCode/toString：
//   1) 实体保存前 id 为 null、保存后 id 变非 null，会导致放入 Set/Map 后哈希值突变；
//   2) 遇到 @OneToMany 双向关联时 toString/hashCode 会触发无限递归 StackOverflowError 或意外 N+1 懒加载！
// 【性质】[JPA + Lombok 强制规范]
@Getter
// 【注解】@Setter：Lombok 编译期 setter 生成注解，允许 ResumeService#updateProfile 修改受管实体属性触发脏检查更新。
@Setter
// 【注解】@Entity：Jakarta Persistence（JPA）核心注解，声明本类为 Hibernate 受管持久化实体并纳入启动期 `ddl-auto: validate` 校验。
// 【性质】[JPA 强制] 实体类必须保留 public/protected 无参构造器（Java 未写显式构造器时自动提供）。
@Entity
// 【注解】@Table：JPA 表映射注解，显式绑定物理表名 `t_profile`（避免 Hibernate 按类名默认推导为 `profile_entity`）。
// 【性质】[生产规范] 始终与 Liquibase 001 建表表名保持严格一致。
@Table(name = "t_profile")
public class ProfileEntity {

    // =========================================================================
    // 【L2 主键定义】
    // =========================================================================

    // 【注解】@Id：JPA 主键声明注解，标记 `id` 为表 `t_profile` 的唯一主键列。
    @Id
    // 【注解】@GeneratedValue：JPA 主键生成策略注解，选用 `GenerationType.IDENTITY` 交由数据库自增列分配 ID。
    // 【原理】IDENTITY 最直观，但会禁用 Hibernate 批量 INSERT 合并（因需立即回查自增 ID）；
    //         本表为低频单条个人档案，IDENTITY 简洁高效；高频批量写入场景可选 SEQUENCE。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // =========================================================================
    // 【L2 个人档案业务列（与 Liquibase 001 约束 1:1 匹配）】
    // =========================================================================

    // 【注解】@Column：JPA 列映射注解，将驼峰字段 `fullName` 绑定为非空蛇形列 `full_name VARCHAR(64)`。
    // 【联动】nullable 与 length 与 Liquibase 001 建表约束 1:1 对齐，供 `ddl-auto: validate` 启动校验。
    @Column(name = "full_name", nullable = false, length = 64)
    private String fullName;

    // 【注解】@Column：映射非空职业定位列 `headline VARCHAR(200)`
    @Column(nullable = false, length = 200)
    private String headline;

    // 【注解】@Column：映射非空长文本简介列 `bio TEXT`（显式指定 columnDefinition 对齐 PostgreSQL TEXT 而非 VARCHAR(255)）
    @Column(nullable = false, columnDefinition = "TEXT")
    private String bio;

    // 【注解】@Column：映射可选所在地列 `location VARCHAR(80)`
    @Column(length = 80)
    private String location;

    // 【注解】@Column：映射可选联系邮箱列 `email VARCHAR(120)`
    @Column(length = 120)
    private String email;

    // 【注解】@Column：映射蛇形 GitHub 地址列 `github_url VARCHAR(255)`
    @Column(name = "github_url", length = 255)
    private String githubUrl;

    // 【注解】@Column：映射蛇形 3D 形象模型地址列 `avatar_model_url VARCHAR(255)`，驱动前端 AvatarStage 加载 .glb
    @Column(name = "avatar_model_url", length = 255)
    private String avatarModelUrl;

    // 【注解】@Column：映射非空布尔列 `open_to_work`，默认 true 表示开放求职机会
    @Column(name = "open_to_work", nullable = false)
    private boolean openToWork = true;

    // 【注解】@Column：映射最近更新时间戳列 `updated_at TIMESTAMP`（默认初始化为当前 UTC Instant）
    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();
}
