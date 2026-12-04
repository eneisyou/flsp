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
 * 【文件定位】技能矩阵 Spring Data JPA 实体类（sp_svc_resume_jpa/.../entity/SkillEntity.java）
 * <p>
 * - 所属层级：持久层数据库实体（映射物理表 {@code resume.t_skill}）。
 * - 【对比学习】
 *   在早期的混合版简历服务中，{@code t_skill} 表曾由 MyBatis 单独操作；拆分成对照双服务后，
 *   本服务保持 100% 纯 Spring Data JPA，因此用本实体类搭配 {@link me.eneisyou.sp_svc_resume_jpa.repository.SkillRepository}
 *   在纯 JPA + JPQL 体系内完成技能增删改查、多条件可选筛选与分类聚合统计，
 *   与 {@code sp_svc_resume_mybatis} 中的 {@code SkillEntity} + {@code SkillMapper} 形成一一对应。
 * - 【调用链路】
 *   物理表由 Liquibase {@code 001-init-resume-schema.yaml} 创建 ->
 *   {@code SkillRepository} 读写本实体 -> {@code ResumeJpaService} 转换为不可变的 {@code SkillDto} 对外输出。
 * - 【避坑提醒】
 *   本类是 JPA 实体，严禁使用 Lombok {@code @Data}，必须显式组合 {@code @Getter}、{@code @Setter}、{@code @ToString}
 *   和 {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)} 并只在主键 {@code id} 上加 {@code @EqualsAndHashCode.Include}，
 *   防止修改技能熟练度或名称后实体在集合里的哈希值发生变化。
 */
// 【注解】@Getter（来自 Lombok）：编译期自动生成所有技能字段的 getter 方法，避开 `@Data` 在 JPA 实体上的判等隐患。
@Getter
// 【注解】@Setter（来自 Lombok）：编译期自动生成所有字段的 setter 方法，方便 `ResumeJpaService` 修改受管实体后触发 Hibernate 脏检查。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：强制只用下方标注 `@EqualsAndHashCode.Include` 的主键 `id` 判断对象相等性。
// 【规则级别】[工程规范] JPA 实体严禁对可变业务字段计算 `equals`/`hashCode`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：自动生成便于调试与日志输出的字符串表示。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类为 JPA 实体，启动时由 Hibernate 按 `ddl-auto=validate` 校验与 `t_skill` 表结构一致。
@Entity
// 【注解】@Table(name = "t_skill")（来自 Jakarta Persistence）：显式指定物理表名为 `t_skill`，避免默认按类名推导成 `skill_entity`。
@Table(name = "t_skill")
public class SkillEntity {

    // =========================================================================
    // 【分区】数据库主键定义（同时作为实体唯一相等性基准）
    // =========================================================================

    // 【注解】@Id（来自 Jakarta Persistence）：标记 `id` 为表 `t_skill` 的唯一主键列，供 Hibernate 在一级缓存中唯一识别每条技能。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：采用数据库自增列策略，保存后自动回填数据库生成的自增主键。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：将主键 `id` 设为 `equals` 和 `hashCode` 的唯一依据。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【分区】技能矩阵核心业务字段（与 Liquibase 001 建表定义一一对应）
    // =========================================================================

    // 【注解】@Column（来自 Jakarta Persistence）：把技能分类名称（例如 `"Java / Spring"`）映射到非空列 `category`，最大长度 60。
    @Column(nullable = false, length = 60)
    private String category;

    // 【注解】@Column（来自 Jakarta Persistence）：把具体技能名称映射到非空列 `name`，最大长度 80。
    @Column(nullable = false, length = 80)
    private String name;

    // 【注解】@Column（来自 Jakarta Persistence）：把熟练度百分比（0~100）映射到非空整数列 `proficiency`，默认值为 85 与建表脚本一致。
    @Column(nullable = false)
    private int proficiency = 85;

    // 【注解】@Column（来自 Jakarta Persistence）：把技能要点简介映射到选填列 `summary`，最大长度 255。
    @Column(length = 255)
    private String summary;

    // 【注解】@Column（来自 Jakarta Persistence）：把展示排序权重映射到非空整数列 `display_order`，查询时按数值从小到大有序返回。
    @Column(name = "display_order", nullable = false)
    private int displayOrder;
}
