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

/**
 * 【L1 文件定位】履历时间线 Spring Data JPA 持久化实体（映射数据库表 {@code resume.t_experience}）
 * <p>
 * - 业务作用：存储求学与工作履历节点，支撑前端第二阶段滚动叙事时间线，每条记录都附带 3D 镜头预设机位名称，
 *   让用户滚动浏览不同履历阶段时左侧 3D 舞台能够同步平滑切换视角特写。
 * - Lombok 最佳实践提醒：与 {@link ProfileEntity} 一样，JPA 实体严禁使用 {@code @Data}，必须显式组合 {@code @Getter}、{@code @Setter}、
 *   {@code @ToString} 与 {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)} 并只在主键 {@code id} 上标注 {@code @EqualsAndHashCode.Include}，
 *   防止普通属性变更引起哈希漂移，也避免将来扩展表关联时引发无限递归或隐藏懒加载。
 * - 上下游引用：由 {@link me.eneisyou.sp_svc_resume_jpa.repository.ExperienceRepository} 按排序权重查询，经 {@code ResumeJpaService}
 *   拆分竖线分隔的亮点文本后封装为 {@code ResumeContracts.ExperienceDto} 返回给前端。
 */
// 【注解】@Getter：由 Lombok 在编译期为所有履历字段生成读取方法，避免手写大量重复的 getter 样板代码同时规避 @Data 隐患。
@Getter
// 【注解】@Setter：由 Lombok 在编译期生成赋值方法，供业务更新逻辑和 Hibernate 持久化引擎安全写入字段值。
@Setter
// 【注解】@EqualsAndHashCode：指定 onlyExplicitlyIncluded = true，确保只依据主键 id 判断两个履历实体是否代表同一条数据库记录，不因修改文字内容破坏哈希稳定性。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString：自动生成包含字段名与字段值的日志输出方法，方便在排查测试断言或线上问题时快速查看履历节点内容。
@ToString
// 【注解】@Entity：声明本类受 Jakarta Persistence 与 Hibernate 托管，启动期自动核对本类字段与数据库 t_experience 表结构是否完全吻合。
@Entity
// 【注解】@Table：将本实体明确对应到 Liquibase 001 脚本创建的物理表 t_experience，避免默认按类名推导表名出错。
@Table(name = "t_experience")
public class ExperienceEntity {

    // =========================================================================
    // 【L2 数据库主键定义（同时作为实体唯一相等性基准）】
    // =========================================================================

    // 【注解】@Id：标记 id 为表 t_experience 的主键列，供 Hibernate 唯一追踪每条履历记录。
    @Id
    // 【注解】@GeneratedValue：采用数据库自增主键策略（GenerationType.IDENTITY），插入数据时由 PostgreSQL 或 H2 自动生成递增主键。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include：将主键 id 设为 equals 和 hashCode 的唯一参与字段，严格遵循 JPA 实体相等性安全实践。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【L2 履历时间线业务字段（与 Liquibase 001 建表定义 1:1 对齐）】
    // =========================================================================

    // 【注解】@Column：将履历时间段（如 "2024 - 至今"）映射到非空列 period，最大长度 40 个字符。
    @Column(nullable = false, length = 40)
    private String period;

    // 【注解】@Column：将院校、公司或研发团队名称映射到非空列 organization，最大长度 120 个字符。
    @Column(nullable = false, length = 120)
    private String organization;

    // 【注解】@Column：将担任岗位或专业方向映射到非空列 role，最大长度 120 个字符。
    @Column(nullable = false, length = 120)
    private String role;

    // 【注解】@Column：将前端 Material 图标名称标识映射到选填列 icon，最大长度 64 个字符。
    @Column(length = 64)
    private String icon;

    // 【注解】@Column：把多条经历亮点以竖线分隔拼成单段文本存入 highlights_csv TEXT 列，避免为此再拆一张小表产生多余联表查询，Service 读取时会重新拆成字符串列表。
    @Column(name = "highlights_csv", columnDefinition = "TEXT")
    private String highlightsCsv;

    // 【注解】@Column：映射到蛇形列 camera_preset（最大长度 40），用于告知前端 3D 舞台切换到哪个预设镜头机位，未指定时默认回落到 "orbit_left"。
    @Column(name = "camera_preset", length = 40)
    private String cameraPreset = "orbit_left";

    // 【注解】@Column：将展示排序权重映射到非空整数列 display_order，查询时按数值从小到大排列确保时间线顺序稳定。
    @Column(name = "display_order", nullable = false)
    private int displayOrder;
}
