package me.eneisyou.sp_svc_resume.mapper;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 【L1 文件定位】技能条目 MyBatis 持久化模型（对应数据库表 {@code resume.t_skill}）
 * <p>
 * - 持久化分工对照（本项目核心教学设计）：
 *   * {@code t_skill} 表彻底交由 **MyBatis 4.0.1** 独立完成全套增删改查 + 分类聚合统计，完全不使用 JPA {@code @Entity}；
 *   * 从而在同一个 {@code sp_svc_resume} 服务内，把 **MyBatis 完整流程**（{@code SkillRecord + SkillMapper}）
 *     与 **JPA 完整流程**（{@code ProjectEntity + ProjectRepository}）清晰隔离、直接对照！
 * - 为什么这里用普通可写 POJO（Lombok {@code @Data}），而不用不可变的 Java {@code record}？
 *   【原理/MyBatis 关键差异】执行 {@code @Insert} + {@code @Options(useGeneratedKeys = true, keyProperty = "id")} 时，
 *   MyBatis 需要通过反射调用 {@code setId(Long)} 把数据库刚生成的自增主键回填到原入参对象上！
 *   Java {@code record} 字段全是 {@code final} 无法回填，因此 MyBatis 写操作模型必须使用可变 POJO。
 *   【性质】[MyBatis 框架机制约束]
 */
// 【注解】@Data：Lombok 组合注解，为纯 MyBatis POJO 生成 getter/setter/toString/equals/hashCode（无 JPA 代理与关联关系，安全可用）。
// 【原理】MyBatis 执行 `@Insert + @Options(useGeneratedKeys = true)` 时依赖生成的 `setId(Long)` 完成数据库自增主键原地回填。
// 【性质】[MyBatis POJO 最佳实践] 与 JPA Entity 仅允许 `@Getter/@Setter` 形成鲜明对照。
@Data
// 【注解】@Builder：Lombok 建造者模式注解，让 ResumeService#createSkill / updateSkill 可以链式清晰构造 POJO。
@Builder
// 【注解】@NoArgsConstructor：Lombok 无参构造器注解，供 MyBatis 结果集映射器（DefaultObjectFactory）反射实例化对象再按列名注入 setter。
// 【性质】[MyBatis 强制规范] 搭配 @Builder 时必须显式保留无参构造器。
@NoArgsConstructor
// 【注解】@AllArgsConstructor：Lombok 全参构造器注解，支撑 @Builder 内部 `build()` 方法及 MyBatis 按构造器映射。
@AllArgsConstructor
public class SkillRecord {

    // =========================================================================
    // 【L2 数据库表 t_skill 字段映射区（自动蛇形转驼峰）】
    // =========================================================================

    /** 【作用】数据库自增主键（新增插入时为 null，执行 SkillMapper#insert 后由数据库自动回填） */
    private Long id;
    /** 【作用】技能领域分类（如 "Java / Spring"、"Flutter / Dart"、"Cloud & AI"） */
    private String category;
    /** 【作用】具体技能名称 */
    private String name;
    /** 【作用】熟练度百分比（0~100） */
    private int proficiency;
    /** 【作用】技能亮点摘要 */
    private String summary;
    /**
     * 【联动】对应数据库蛇形列 {@code display_order}；
     * 得益于 application.yaml 中开启 {@code mybatis.configuration.map-underscore-to-camel-case: true}，
     * MyBatis 自动完成 {@code display_order <-> displayOrder} 双向映射。
     */
    private int displayOrder;
}
