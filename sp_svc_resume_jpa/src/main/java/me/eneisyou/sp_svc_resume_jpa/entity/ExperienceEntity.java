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
 * 【文件定位】履历时间线 Spring Data JPA 实体类（sp_svc_resume_jpa/.../entity/ExperienceEntity.java）
 * <p>
 * - 所属层级：持久层数据库实体（映射物理表 {@code resume.t_experience}）。
 * - 【作用与原理】
 *   存储教育背景与工作履历节点，支撑前端第二阶段滚动时间线；每条记录附带 3D 镜头预设名称（{@code cameraPreset}），
 *   用户在页面滚动经过不同履历阶段时，左侧 3D 舞台会同步平滑切换机位特写。
 * - 【调用链路】
 *   物理表由 Liquibase {@code 001-init-resume-schema.yaml} 创建 ->
 *   {@link me.eneisyou.sp_svc_resume_jpa.repository.ExperienceRepository} 按排序权重查询本实体 ->
 *   {@code ResumeJpaService#getBundle} 拆分竖线分隔的亮点文本后转换成 {@code ResumeContracts.ExperienceDto} 返回给前端。
 * - 【避坑提醒】
 *   JPA 实体严禁使用 Lombok {@code @Data}：必须拆开使用 {@code @Getter}、{@code @Setter}、{@code @ToString}
 *   和 {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)}，并只在主键 {@code id} 上标注 {@code @EqualsAndHashCode.Include}，
 *   防止修改普通字段导致集合哈希值变化，也避免以后增加关联表时触发无限递归或隐藏懒加载。
 */
// 【注解】@Getter（来自 Lombok）：编译期自动生成所有履历字段的 getter 方法，既省样板代码又避开 `@Data` 的陷阱。
@Getter
// 【注解】@Setter（来自 Lombok）：编译期自动生成所有字段的 setter 方法，供 Hibernate 反射赋值和业务层更新使用。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：仅依据下方标记了 `@EqualsAndHashCode.Include` 的主键 `id` 判断实体相等性。
// 【规则级别】[工程规范] JPA 实体不得对全部业务字段生成 `equals`/`hashCode`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：自动生成可读的字段文本描述，方便测试失败或日志排查时直接查看履历内容。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类受 JPA / Hibernate 托管，启动时自动核对字段与表结构是否一致。
@Entity
// 【注解】@Table(name = "t_experience")（来自 Jakarta Persistence）：明确对应到物理表 `t_experience`，避免默认按类名推导表名出错。
@Table(name = "t_experience")
public class ExperienceEntity {

    // =========================================================================
    // 【分区】数据库主键定义（同时作为实体唯一相等性基准）
    // =========================================================================

    // 【注解】@Id（来自 Jakarta Persistence）：标记 `id` 为表 `t_experience` 的主键列，供 Hibernate 唯一追踪每条履历记录。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：插入数据时交给 PostgreSQL 或 H2 的自增列自动生成递增主键。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：把主键 `id` 设为 `equals` 和 `hashCode` 的唯一参与字段。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【分区】履历时间线业务字段（与 Liquibase 001 建表定义一一对应）
    // =========================================================================

    // 【注解】@Column（来自 Jakarta Persistence）：把时间段（如 `"2024 - 至今"`）映射到非空列 `period`，最大长度 40。
    @Column(nullable = false, length = 40)
    private String period;

    // 【注解】@Column（来自 Jakarta Persistence）：把院校、公司或团队名称映射到非空列 `organization`，最大长度 120。
    @Column(nullable = false, length = 120)
    private String organization;

    // 【注解】@Column（来自 Jakarta Persistence）：把岗位名称或专业方向映射到非空列 `role`，最大长度 120。
    @Column(nullable = false, length = 120)
    private String role;

    // 【注解】@Column（来自 Jakarta Persistence）：把前端 Material 图标名称映射到选填列 `icon`，最大长度 64。
    @Column(length = 64)
    private String icon;

    // 【注解】@Column（来自 Jakarta Persistence）：把多条经历亮点用竖线 `|` 拼成单段文本存入 `highlights_csv` `TEXT` 列，
    //   省去为少量亮点文本单独拆表与联表查询的开销；`ResumeJpaService` 读取时会按 `\\|` 拆回字符串列表。
    @Column(name = "highlights_csv", columnDefinition = "TEXT")
    private String highlightsCsv;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到列 `camera_preset`（最大长度 40），指示前端 3D 舞台切换的镜头机位，默认值为 `"orbit_left"`。
    @Column(name = "camera_preset", length = 40)
    private String cameraPreset = "orbit_left";

    // 【注解】@Column（来自 Jakarta Persistence）：把排序权重映射到非空整数列 `display_order`，查询时按从小到大排序确保时间线顺序稳定。
    @Column(name = "display_order", nullable = false)
    private int displayOrder;
}
