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

/**
 * 【文件定位】技能条目 Spring Data JPA 持久化实体类（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/SkillEntity.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据库持久化实体层（映射物理表 {@code resume.t_skill}）。
 * - 【作用与原理】
 *   映射 {@code resume.t_skill} 表的每一行技能记录（表结构由 {@code spring/svc_resume_jpa/src/main/resources/db/changelog/resume/001-init-resume-schema.yml} 创建），
 *   配合 {@link me.eneisyou.jaxp.svc_resume_jpa.repository.SkillRepository} 在纯 JPA + JPQL 体系内完成技能增删改查、
 *   多条件动态过滤与 {@code GROUP BY} 分类聚合统计。
 * - 【调用链路】
 *   {@code SkillRepository} 读写本实体 -&gt; {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java}
 *   转换为对外只读 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java} 中的 {@code SkillDto}。
 * - 【对比学习与避坑提醒】
 *   - 与 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/SkillEntity.java} 形成双持久层一一对照；
 *   - 作为 JPA 受管实体，严禁使用 Lombok {@code @Data}，必须拆写 {@code @Getter}、{@code @Setter}、{@code @ToString} 与
 *     {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)} 并仅包含主键 {@code id}，避免修改熟练度或名称导致集合哈希值变化。
 */
// 【注解】@Getter（来自 Lombok）：编译期自动生成全部 6 个字段的 getter 方法。
@Getter
// 【注解】@Setter（来自 Lombok）：编译期自动生成全部 6 个字段的 setter 方法，供 `ResumeJpaService#applySkillFields` 修改受管实体触发 Hibernate 脏检查。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：限定仅以主键 `id` 判断相等性与计算哈希值；等效于手工重写 `equals`/`hashCode`。
// 【规则级别】《工程规范》 JPA 实体严禁对可变业务字段计算 `equals`/`hashCode`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：自动生成便于日志排查的文本输出方法。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类受 Hibernate 托管，启动时在真实库上接受 `ddl-auto: validate` 校验。
@Entity
// 【注解】@Table(name = "t_skill", schema = "resume")（来自 Jakarta Persistence）：显式指定物理表名和 `resume` Schema。
@Table(name = "t_skill", schema = "resume")
public class SkillEntity {

    // =========================================================================
    // 【分区】数据库主键定义（同时作为实体唯一相等性基准）
    // =========================================================================

    // 【注解】@Id（来自 Jakarta Persistence）：标记 `id` 为表 `resume.t_skill` 的主键列。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：使用数据库自增主键策略并在保存后自动回填主键。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：仅将主键 `id` 纳入 `equals`/`hashCode`。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【分区】技能核心业务字段（与 001-init-resume-schema.yml 建表定义一一对应）
    // =========================================================================

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `category`（VARCHAR(60)），同时作为 `SkillRepository#aggregateByCategory` 的分组字段。
    @Column(nullable = false, length = 60)
    private String category;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `name`（VARCHAR(80)），记录具体技能名称。
    @Column(nullable = false, length = 80)
    private String name;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空整数列 `proficiency`（0~100），默认初始化为 85 对齐建表脚本默认值。
    @Column(nullable = false)
    private int proficiency = 85;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `summary`（VARCHAR(255)），记录技能亮点简短说明。
    @Column(length = 255)
    private String summary;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空整数列 `display_order`，用于列表有序展示。
    @Column(name = "display_order", nullable = false)
    private int displayOrder;
}
