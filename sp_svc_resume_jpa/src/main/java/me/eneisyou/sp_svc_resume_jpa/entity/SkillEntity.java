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
 * 【L1 文件定位】技能矩阵 Spring Data JPA 持久化实体（映射数据库表 {@code resume.t_skill}）
 * <p>
 * - 控制变量架构演进说明：
 *   在拆分前的混合版 {@code sp_svc_resume} 中，{@code t_skill} 表曾交由 MyBatis 单独管理；拆分后本服务成为 100% 纯 Spring Data JPA 模块，
 *   因此新增本实体类与 {@link me.eneisyou.sp_svc_resume_jpa.repository.SkillRepository}，让技能表的增删改查、多条件动态筛选与分类聚合统计
 *   全部在纯 JPA 与 JPQL 体系内完成，与 {@code sp_svc_resume_mybatis} 中的 {@code SkillEntity} + {@code SkillMapper} 形成完整对比！
 * - Lombok 最佳实践提醒：本实体是 JPA 受管实体，绝对不能使用 {@code @Data}，必须用 {@code @Getter} + {@code @Setter} + {@code @ToString}
 *   + {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)} 并仅在主键 {@code id} 上加 {@code @EqualsAndHashCode.Include}，
 *   避免更新熟练度或技能名称时破坏集合中的对象哈希值。
 * - 上下游引用：建表源为 Liquibase 001 脚本的 {@code t_skill} 表；仓储入口为 {@code SkillRepository}；经 {@code ResumeJpaService} 转换为 {@code SkillDto} 对外输出。
 */
// 【注解】@Getter：Lombok 编译期自动生成所有技能字段的读取方法，既精简代码又避开 @Data 在 JPA 实体上的全字段判等陷阱。
@Getter
// 【注解】@Setter：Lombok 编译期自动生成所有技能字段的赋值方法，方便 Service 层修改受管实体后由 Hibernate 脏检查自动同步到数据库。
@Setter
// 【注解】@EqualsAndHashCode：开启 onlyExplicitlyIncluded = true，强制只用下面标记了 @EqualsAndHashCode.Include 的主键 id 来判断对象相等性，确保技能熟练度修改后哈希值依然稳定。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString：自动生成易读的字符串输出方法，便于在排查测试结果或打印调试日志时直观看到技能分类、名称和熟练度。
@ToString
// 【注解】@Entity：声明本类为 JPA 持久化实体，纳入 Hibernate 管理并在应用启动时通过 ddl-auto=validate 核对表结构是否完全一致。
@Entity
// 【注解】@Table：显式声明对应的物理表名为 t_skill，精准对齐 Liquibase 001 建表脚本，防止默认推导成 skill_entity。
@Table(name = "t_skill")
public class SkillEntity {

    // =========================================================================
    // 【L2 数据库主键定义（同时作为实体唯一相等性基准）】
    // =========================================================================

    // 【注解】@Id：标记 id 为表 t_skill 的唯一主键列，供 Hibernate 在持久化上下文中唯一标识每条技能记录。
    @Id
    // 【注解】@GeneratedValue：采用数据库自增列策略（GenerationType.IDENTITY），新增技能保存后自动回填数据库生成的自增主键。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include：将主键 id 设为 equals 和 hashCode 的唯一计算依据，符合 JPA 实体相等性规范。
    @EqualsAndHashCode.Include
    private Long id;

    // =========================================================================
    // 【L2 技能矩阵核心业务字段（与 Liquibase 001 建表定义 1:1 对齐）】
    // =========================================================================

    // 【注解】@Column：将技能领域分组名称（例如 "Java / Spring"）映射到非空列 category，最大长度为 60 个字符。
    @Column(nullable = false, length = 60)
    private String category;

    // 【注解】@Column：将具体技能名称映射到非空列 name，最大长度为 80 个字符。
    @Column(nullable = false, length = 80)
    private String name;

    // 【注解】@Column：将熟练度百分比（0 到 100 之间）映射到非空整数列 proficiency，默认值设为 85 与建表脚本保持一致。
    @Column(nullable = false)
    private int proficiency = 85;

    // 【注解】@Column：将技能核心亮点摘要映射到选填列 summary，最大长度为 255 个字符。
    @Column(length = 255)
    private String summary;

    // 【注解】@Column：将展示排序权重映射到非空整数列 display_order，查询时按数值从小到大有序返回给前端技能矩阵。
    @Column(name = "display_order", nullable = false)
    private int displayOrder;
}
