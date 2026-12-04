package me.eneisyou.sp_svc_resume_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 【文件定位】履历时间线 MyBatis 实体类（sp_svc_resume_mybatis/.../entity/ExperienceEntity.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 数据库持久化实体层（对应表 {@code resume.t_experience}）。
 * - 【作用与原理】
 *   这是一个普通的 Java 数据对象（不含任何 JPA 注解），用于承载 {@code t_experience} 表的每一行记录。
 *   配合 {@code application.yaml} 中的 {@code mybatis.configuration.map-underscore-to-camel-case: true}，
 *   MyBatis 会把数据库的蛇形列名（如 {@code highlights_csv}、{@code camera_preset}、{@code display_order}）自动填入同名驼峰属性。
 * - 【调用链路】
 *   由 {@link me.eneisyou.sp_svc_resume_mybatis.mapper.ExperienceMapper#findAllOrderByDisplayOrder} 查询返回，
 *   再由 {@code ResumeMybatisService} 把竖线分隔的亮点字符串拆成列表，转成对外 {@code ResumeContracts.ExperienceDto}。
 * - 【对比学习】
 *   在 {@code sp_svc_resume_jpa} 中，JPA 实体不能直接贴 {@code @Data}（容易在双向关联或代理对象上引发 {@code hashCode} 错乱或懒加载递归）；
 *   而在 MyBatis 中，查出来的实体只是普通内存对象，脱离数据库连接且没有代理子类，因此可以安全地组合使用 {@code @Data} 与 {@code @Builder}。
 */
// 【注解】@Data（Lombok 组合注解）：自动生成全部字段的 getter、setter、`equals`、`hashCode` 和 `toString`。
// 【规则级别】[架构取舍] 纯 MyBatis 普通实体没有 Hibernate 懒加载代理风险，可以放心使用 `@Data` 减少样板代码。
@Data
// 【注解】@Builder（Lombok 建造者注解）：支持在业务或测试代码里按字段名链式创建 `ExperienceEntity` 对象。
@Builder
// 【注解】@NoArgsConstructor（Lombok 无参构造器注解）：确保 MyBatis 在解析查询结果集时能先反射创建空对象，再逐列调用 setter 赋值。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（Lombok 全参构造器注解）：供 `@Builder` 生成的 `build()` 方法一次性写入全部字段。
@AllArgsConstructor
public class ExperienceEntity {

    // =========================================================================
    // 【分区】数据库表 t_experience 对应字段（自动蛇形转驼峰）
    // =========================================================================

    /** 数据库自增主键（对应列 {@code id}） */
    private Long id;
    /** 履历时间区间文本，例如 "2024 - 至今"（对应列 {@code period}） */
    private String period;
    /** 院校、公司或团队名称（对应列 {@code organization}） */
    private String organization;
    /** 担任的角色或专业方向（对应列 {@code role}） */
    private String role;
    /** 前端时间线节点显示的图标标识（对应列 {@code icon}） */
    private String icon;
    /** 以竖线拼接的多条经历亮点文本（对应列 {@code highlights_csv}），返回前端前会重新拆成字符串列表 */
    private String highlightsCsv;
    /** 通知前端 3D 舞台切换特写镜头的机位名称（对应列 {@code camera_preset}） */
    private String cameraPreset;
    /** 时间线展示排序权重，数值越小越靠前（对应列 {@code display_order}） */
    private int displayOrder;
}
