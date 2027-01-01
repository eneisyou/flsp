// 声明本类所属包路径，位于纯 Spring Data JPA 简历业务模块的持久化实体（Entity）包下
package me.eneisyou.jaxp.svc_resume_jpa.entity;

// 引入 JPA 列映射注解，用于显式指定数据库列名、非空约束、长度和列类型
import jakarta.persistence.Column;
// 引入 JPA 实体标记注解，将本类交由 Hibernate 持久化上下文托管
import jakarta.persistence.Entity;
// 引入 JPA 主键生成策略注解
import jakarta.persistence.GeneratedValue;
// 引入 JPA 主键生成策略枚举（本类选用数据库自增 IDENTITY）
import jakarta.persistence.GenerationType;
// 引入 JPA 主键字段标记注解
import jakarta.persistence.Id;
// 引入 JPA 物理表与 Schema 映射注解
import jakarta.persistence.Table;
// 引入 Lombok 相等性与哈希方法生成注解（配合 onlyExplicitlyIncluded 仅按主键判等）
import lombok.EqualsAndHashCode;
// 引入 Lombok getter 代码生成注解
import lombok.Getter;
// 引入 Lombok setter 代码生成注解
import lombok.Setter;
// 引入 Lombok toString 代码生成注解
import lombok.ToString;

/**
 * 【文件定位】履历时间线 Spring Data JPA 持久化实体类（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ExperienceEntity.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据库持久化实体层（映射物理表 {@code resume.t_experience}）。
 * - 【作用与原理】
 *   映射 {@code resume.t_experience} 表的一行履历记录（表结构由 {@code spring/svc_resume_jpa/src/main/resources/db/changelog/resume/001-init-resume-schema.yml} 创建），
 *   支撑前端滚动时间线展示；每条记录附带 3D 镜头机位预设（{@code cameraPreset}），滚动经过该阶段时供 React 舞台切换特写视角。
 *   在真实 PostgreSQL 运行环境（{@code spring.jpa.hibernate.ddl-auto: validate}）下，Hibernate 会在启动时逐列核对本实体与物理表结构是否一致。
 * - 【调用链路】
 *   {@link me.eneisyou.jaxp.svc_resume_jpa.repository.ExperienceRepository} 按 {@code displayOrder ASC, id ASC} 查询返回本实体列表 -&gt;
 *   {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 的 {@code toExperienceDto}
 *   把竖线拼接的 {@code highlightsCsv} 拆成 {@code List<String>} 并转为对外只读的
 *   {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java} 中的 {@code ExperienceDto}。
 * - 【对比学习与避坑提醒】
 *   对比纯 MyBatis 版 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/ExperienceEntity.java}：
 *   JPA 实体严禁使用 Lombok {@code @Data}！因为 {@code @Data} 会把所有可变业务字段纳入 {@code equals}/{@code hashCode}，放入 {@code Set}/{@code Map} 后一旦修改字段或持久化回填主键会导致哈希变化，
 *   而且未来若新增双向关联字段还会在 {@code toString}/{@code hashCode} 中触发懒加载甚至无限递归。因此 JPA 实体必须拆分使用 {@code @Getter} + {@code @Setter} + {@code @ToString}
 *   + {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)}，且仅勾选主键 {@code id}。
 */
// 【注解】@Getter（来自 Lombok）：编译期为所有字段生成 getter 方法；等效于手工编写 8 个 `getXxx()` 方法。
@Getter
// 【注解】@Setter（来自 Lombok）：编译期为所有字段生成 setter 方法，供 Hibernate 反射赋值和业务层修改；等效于手工编写 8 个 `setXxx(...)` 方法。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：
//   1. 作用与效果：强制生成的 `equals` 与 `hashCode` 只比较下方显式标注了 `@EqualsAndHashCode.Include` 的主键 `id`。
//   2. 等效替代：手工重写 `equals`/`hashCode` 仅对比 `Objects.equals(id, other.id)`；拆开写法避开了 `@Data` 全字段判等的缺陷。
// 【规则级别】《工程规范》 JPA 实体不得对可变业务字段计算 `equals`/`hashCode`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：编译期生成包含各字段值的 `toString()` 方便日志排错；未来若有懒加载关联字段可配合 `@ToString.Exclude` 排除。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：
//   1. 作用与效果：声明本类受 JPA / Hibernate 实体管理器托管，默认 JPQL 实体名为类名 `ExperienceEntity`，启动时接受 `ddl-auto: validate` 校验。
//   2. 等效替代：无（`@Entity` 是 JPA 规范唯一的实体注册注解；可通过 `@Entity(name = "...")` 自定义 JPQL 别名）。
@Entity
// 【注解】@Table(name = "t_experience", schema = "resume")（来自 Jakarta Persistence）：
//   1. 作用与效果：把本实体显式绑定到 `resume` Schema 下的 `t_experience` 表，保证模块化单体单连接池下严格隔离业务域 Schema。
//   2. 等效替代：若省略 `@Table`，Hibernate 默认映射到当前默认 Schema（通常是 `public`）下同名蛇形表 `experience_entity`，会直接导致表找不到。
@Table(name = "t_experience", schema = "resume")
public class ExperienceEntity {

    // =========================================================================
    // 【分区】数据库主键定义（同时作为实体唯一相等性基准）
    // =========================================================================

    // 【注解】@Id（来自 Jakarta Persistence）：标记 `id` 为表 `resume.t_experience` 的主键列，供 Hibernate 一级缓存唯一追踪本实体。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：
    //   1. 作用与效果：把主键值生成交给数据库自增列（PostgreSQL `BIGSERIAL`/Identity 或 H2 `AUTO_INCREMENT`），插入后自动回填到 `id`。
    //   2. 等效替代：`GenerationType.SEQUENCE`（配合 `@SequenceGenerator`，适合需要 JDBC 批量插入合并的场景）或 `GenerationType.AUTO`（交由方言猜测，跨库行为不稳定）；
    //      本表在 `001-init-resume-schema.yml` 中采用 `autoIncrement: true`，因此 `IDENTITY` 与表结构完全匹配。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：显式把主键 `id` 纳入 `equals`/`hashCode` 计算。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【分区】履历时间线业务字段（与 001-init-resume-schema.yml 建表定义一一对应）
    // =========================================================================

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `period`（VARCHAR(40)）；省略 `name` 时默认取同名字段 `period`。
    @Column(nullable = false, length = 40)
    private String period;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `organization`（VARCHAR(120)），记录院校、公司或研发团队名称。
    @Column(nullable = false, length = 120)
    private String organization;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `role`（VARCHAR(120)），记录岗位角色或专业方向。
    @Column(nullable = false, length = 120)
    private String role;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `icon`（VARCHAR(64)），记录前端 Material 图标名称。
    @Column(length = 64)
    private String icon;

    // 【注解】@Column（来自 Jakarta Persistence）：显式指定列名 `highlights_csv` 且 `columnDefinition = "TEXT"` 对齐 PostgreSQL `TEXT` 列，
    //   存放以竖线 `|` 拼接的多条经历亮点文本，由 `ResumeJpaService#toExperienceDto` 拆回字符串列表。
    @Column(name = "highlights_csv", columnDefinition = "TEXT")
    private String highlightsCsv;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到列 `camera_preset`（VARCHAR(40)），默认初始化为 `"orbit_left"`，对齐建表脚本默认值。
    @Column(name = "camera_preset", length = 40)
    private String cameraPreset = "orbit_left";

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空整数列 `display_order`，供 `ExperienceRepository#findAllByOrderByDisplayOrderAscIdAsc` 排序使用。
    @Column(name = "display_order", nullable = false)
    private int displayOrder;
}
