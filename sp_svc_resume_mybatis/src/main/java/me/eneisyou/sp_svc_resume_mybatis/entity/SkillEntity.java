package me.eneisyou.sp_svc_resume_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 【文件定位】技能条目 MyBatis 实体类（sp_svc_resume_mybatis/.../entity/SkillEntity.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 数据库持久化实体层（对应表 {@code resume.t_skill}）。
 * - 【作用与原理】
 *   映射 {@code t_skill} 表的每一行记录，供 {@code SkillMapper} 执行查询、插入、动态更新以及 {@code GROUP BY} 分类统计。
 * - 【调用链路】
 *   由 {@link me.eneisyou.sp_svc_resume_mybatis.mapper.SkillMapper} 读写数据库，
 *   再由 {@code ResumeMybatisService} 转换成对外只读的 {@code ResumeContracts.SkillDto}。
 * - 【对比学习】
 *   1. 与 JPA 实体相比：这里没有代理增强或双向懒加载关联，使用 Lombok {@code @Data} 安全简洁；
 *   2. 与请求 DTO（Java {@code record}）相比：MyBatis 插入新记录时需要调用 {@code setId(Long)} 原地回填自增主键，因此必须使用可变普通类。
 */
// 【注解】@Data（Lombok 组合注解）：自动生成全部字段的 getter、setter、`equals`、`hashCode` 和 `toString`。
@Data
// 【注解】@Builder（Lombok 建造者注解）：支持在新增和更新技能时按字段名链式组装 `SkillEntity`。
@Builder
// 【注解】@NoArgsConstructor（Lombok 无参构造器注解）：确保 MyBatis 在映射查询结果时能先反射创建空实例再逐列赋值。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（Lombok 全参构造器注解）：配合 `@Builder` 内部 `build()` 方法按全字段创建实例。
@AllArgsConstructor
public class SkillEntity {

    // =========================================================================
    // 【分区】数据库表 t_skill 对应字段（自动蛇形转驼峰）
    // =========================================================================

    /** 数据库自增主键（插入前为 {@code null}，执行 {@code SkillMapper#insert} 后由数据库自动回填） */
    private Long id;
    /** 技能所属分类名称，例如 "Java / Spring"、"Cloud & AI"（对应列 {@code category}） */
    private String category;
    /** 具体技能名称（对应列 {@code name}） */
    private String name;
    /** 技能熟练度百分比，取值范围 0 到 100（对应列 {@code proficiency}） */
    private int proficiency;
    /** 技能亮点一句话摘要（对应列 {@code summary}） */
    private String summary;
    /** 展示排序权重，数值越小越靠前（对应列 {@code display_order}） */
    private int displayOrder;
}
