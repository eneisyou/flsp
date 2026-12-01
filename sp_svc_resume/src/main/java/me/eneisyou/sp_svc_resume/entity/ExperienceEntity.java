package me.eneisyou.sp_svc_resume.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * 【L1 文件定位】履历时间线 JPA 持久化实体（对应数据库表 {@code resume.t_experience}）
 * <p>
 * - 业务联动：支撑前端 Stage 2（滚轮进度 {@code 0.25 -> 1.50}）右侧无卡片 {@code ResumeTimelineOverlay} 时间线，
 *   每条经历附带 {@code cameraPreset} 机位提示，在滚动切换经历时同步驱动左侧 3D 镜头环绕特写。
 * - 上下游引用：
 *   * 仓储：{@link me.eneisyou.sp_svc_resume.repository.ExperienceRepository}；
 *   * 前端镜像：{@code da_pkg_common/.../ExperienceDto}。
 */
// 【注解】@Getter：Lombok 编译期注解，为所有持久化字段自动生成 getter 方法（JPA 实体严禁贴 @Data，以防 hashCode/toString 踩坑）。
// 【性质】[JPA + Lombok 规范]
@Getter
// 【注解】@Setter：Lombok 编译期注解，为实体字段生成 setter 供业务更新与 Hibernate 反射/字节码增强赋值。
@Setter
// 【注解】@Entity：Jakarta Persistence（JPA）核心注解，声明本类为 Hibernate 托管实体并纳入启动期 `ddl-auto: validate` 校验范围。
// 【性质】[JPA 强制] 实体类必须存在无参构造器（本类未定义有参构造器，Java 编译器自动生成默认无参构造器）。
@Entity
// 【注解】@Table：显式指定映射的物理表名 `t_experience`，与 Liquibase 001 建表脚本严格对齐（避免默认映射为 `experience_entity`）。
// 【性质】[生产规范]
@Table(name = "t_experience")
public class ExperienceEntity {

    // =========================================================================
    // 【L2 主键定义】
    // =========================================================================

    // 【注解】@Id：JPA 主键标识注解，声明 `id` 为表 `t_experience` 的主键列。
    @Id
    // 【注解】@GeneratedValue：主键生成策略注解，`GenerationType.IDENTITY` 委托底层数据库自增列（PostgreSQL BIGSERIAL / H2 AUTO_INCREMENT）。
    // 【性质】[JPA 规范] 适用于低频写入表，与 Liquibase `autoIncrement: true` 一一对应。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // =========================================================================
    // 【L2 履历时间线业务列（与 Liquibase 001 严格 1:1 对齐）】
    // =========================================================================

    // 【注解】@Column：JPA 列映射注解，绑定非空定长列 `period VARCHAR(40)`（时间区间如 "2024 - 至今"）。
    // 【原理】Hibernate 启动 `ddl-auto: validate` 时会核对列名、可空性与长度是否与真实表一致。
    @Column(nullable = false, length = 40)
    private String period;

    // 【注解】@Column：映射非空组织/院校名称列 `organization VARCHAR(120)`
    @Column(nullable = false, length = 120)
    private String organization;

    // 【注解】@Column：映射非空岗位/专业角色列 `role VARCHAR(120)`
    @Column(nullable = false, length = 120)
    private String role;

    // 【注解】@Column：映射可选图标标识列 `icon VARCHAR(64)`（供前端渲染时间线节点图标）
    @Column(length = 64)
    private String icon;

    // 【设计取舍】多条核心亮点使用 `|` 分隔存于单列文本（相比拆子表 t_experience_highlight，减少 N+1 联表查询，
    //            在 Service 层通过 splitByDelimiter("\\|") 还原为 JSON List<String> 给前端渲染）。
    // 【注解】@Column：显式映射蛇形变长文本列 `highlights_csv TEXT`（避免默认按 VARCHAR(255) 校验失败）
    @Column(name = "highlights_csv", columnDefinition = "TEXT")
    private String highlightsCsv;

    // 【联动】驱动前端 AvatarStage 的预设机位名（closeup_left / closeup_right / closeup_upward）
    // 【注解】@Column：映射蛇形列 `camera_preset VARCHAR(40)`，缺省机位回退 `"orbit_left"`
    @Column(name = "camera_preset", length = 40)
    private String cameraPreset = "orbit_left";

    // 【注解】@Column：映射非空排序权重列 `display_order INT`，配合 ExperienceRepository 按升序输出
    @Column(name = "display_order", nullable = false)
    private int displayOrder;
}
