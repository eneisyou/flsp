// 声明本类所属包路径，位于纯 MyBatis 简历业务模块的持久化实体（Entity）包下
package me.eneisyou.jaxp.svc_resume_mybatis.entity;

// 引入 Lombok 全参构造器生成注解，配合 @Builder 使用
import lombok.AllArgsConstructor;
// 引入 Lombok 建造者模式代码生成注解，方便按字段名组装实体
import lombok.Builder;
// 引入 Lombok 数据类组合注解，自动生成 getter / setter / equals / hashCode / toString
import lombok.Data;
// 引入 Lombok 无参构造器生成注解，供 MyBatis 结果集映射反射实例化
import lombok.NoArgsConstructor;

/**
 * 【文件定位】技能条目 MyBatis 持久化实体类（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/SkillEntity.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据库持久化实体层（映射表 {@code resume.t_skill}）。
 * - 【作用与原理】
 *   映射 {@code resume.t_skill} 表的每一行技能记录（表结构定义见 {@code spring/svc_resume_mybatis/src/main/resources/db/changelog/resume/001-init-resume-schema.yml}），
 *   供 {@code SkillMapper} 执行有序全量查询、动态条件筛选、新增主键回填与 {@code <script><set>} 动态更新。
 * - 【调用链路】
 *   1. 数据访问：由 {@link me.eneisyou.jaxp.svc_resume_mybatis.mapper.SkillMapper} 读写数据库；
 *   2. 业务组装与转换：由 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java}
 *      从 {@code UpsertSkillRequest} 构建本类入库，并在对外返回前通过 {@code toSkillDto} 转为只读的
 *      {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java} 中的 {@code SkillDto}。
 * - 【对比学习】
 *   - 与 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/SkillEntity.java} 对比：
 *     纯 MyBatis 实体不依赖 JPA 注解且无代理子类，可直接组合 {@code @Data} + {@code @Builder}；
 *   - 与 {@code UpsertSkillRequest}（Java {@code record}）对比：
 *     {@code SkillMapper#insert} 需要在插入后调用 {@code setId(Long)} 原地回填自增主键，因此本类必须是可变普通类。
 */
// 【注解】@Data（来自 Lombok）：
//   1. 作用与效果：编译期自动生成全部 6 个字段的 getter、setter、`equals`、`hashCode` 与 `toString`。
//   2. 等效替代：`@Getter + @Setter + @ToString + @EqualsAndHashCode + @RequiredArgsConstructor` 或手工编写全部方法。
@Data
// 【注解】@Builder（来自 Lombok）：
//   1. 作用与效果：生成 `SkillEntity.builder()` 链式建造者，供 `ResumeMybatisService#createSkill` 和 `updateSkill` 按字段名组装实例。
//   2. 等效替代：手工编写 Builder 类或无参构造后连续调用 setter。
@Builder
// 【注解】@NoArgsConstructor（来自 Lombok）：
//   1. 作用与效果：生成无参构造器 `public SkillEntity()`，供 MyBatis 解析 JDBC `ResultSet` 时先反射创建空实例再逐列赋值。
//   2. 等效替代：手工写出 `public SkillEntity() {}`。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（来自 Lombok）：
//   1. 作用与效果：生成全参构造器供 `@Builder` 内部 `build()` 方法一次性写入全部 6 个字段。
//   2. 等效替代：手工写出 6 个参数的构造器。
@AllArgsConstructor
public class SkillEntity {

    // =========================================================================
    // 【分区】数据库表 resume.t_skill 对应字段（依赖全局蛇形转驼峰映射）
    // =========================================================================

    /**
     * 数据库自增主键，对应列 {@code resume.t_skill.id}（BIGINT AUTO_INCREMENT）；
     * 插入前为 {@code null}，执行 {@code SkillMapper#insert} 后由 JDBC 自增键回填机制自动写入
     */
    private Long id;

    /**
     * 技能所属分类名称（如 {@code "Java / Spring"}、{@code "Cloud & AI"}），对应列 {@code resume.t_skill.category}（VARCHAR(60) NOT NULL）；
     * 同时作为 {@code SkillMapper#aggregateByCategory} 分组聚合的 {@code GROUP BY} 键
     */
    private String category;

    /**
     * 具体技能名称（如 {@code "Java 25 & Spring Boot 4"}），对应列 {@code resume.t_skill.name}（VARCHAR(80) NOT NULL）
     */
    private String name;

    /**
     * 技能熟练度百分比整数（取值范围 0~100），对应列 {@code resume.t_skill.proficiency}（INT NOT NULL）
     */
    private int proficiency;

    /**
     * 技能亮点简短说明，对应列 {@code resume.t_skill.summary}（VARCHAR(255)）
     */
    private String summary;

    /**
     * 技能展示排序权重（数值越小越靠前），对应列 {@code resume.t_skill.display_order}（INT NOT NULL）
     */
    private int displayOrder;
}
