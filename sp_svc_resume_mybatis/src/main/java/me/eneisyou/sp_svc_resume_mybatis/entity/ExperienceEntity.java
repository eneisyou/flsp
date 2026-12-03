package me.eneisyou.sp_svc_resume_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 【L1 文件定位】履历时间线纯 MyBatis POJO 持久化实体（映射数据库表 {@code resume.t_experience}，零 JPA 注解）
 * <p>
 * - Lombok 选型对照说明：
 *   本类与 JPA 版本的 {@code ExperienceEntity} 对应完全相同的数据库表结构，但它不贴 {@code @Entity}、也不受 Hibernate 生命周期管理，
 *   不存在懒加载代理对象和持久化上下文哈希陷阱，因此可以安全使用 {@code @Data} + {@code @Builder} + {@code @NoArgsConstructor} + {@code @AllArgsConstructor}
 *   极大简化代码，同时也满足 MyBatis 反射实例化和插入主键回填的可变要求。
 * - 上下游引用：由 {@link me.eneisyou.sp_svc_resume_mybatis.mapper.ExperienceMapper} 按展示权重升序读取，
 *   再由 {@code ResumeMybatisService} 把竖线分隔的亮点文本拆成列表封装为 {@code ResumeContracts.ExperienceDto}。
 */
// 【注解】@Data：Lombok 组合注解，为纯 MyBatis POJO 自动生成全部 getter、setter、equals、hashCode 与 toString；由于不存在 Hibernate 代理和双向懒加载，使用 @Data 简洁且零风险。
@Data
// 【注解】@Builder：Lombok 建造者注解，支持在业务代码或测试中用流畅的链式语法按字段名构建 ExperienceEntity 对象。
@Builder
// 【注解】@NoArgsConstructor：Lombok 无参构造器注解，确保 MyBatis 结果集映射器能够先反射创建一个空的 ExperienceEntity 再把各列值填进去。
@NoArgsConstructor
// 【注解】@AllArgsConstructor：Lombok 全参构造器注解，与 @Builder 配套使用，让编译期生成的建造者类能够一次性把所有字段写入实例。
@AllArgsConstructor
public class ExperienceEntity {

    // =========================================================================
    // 【L2 数据库表 t_experience 对应字段（全局蛇形转驼峰自动映射）】
    // =========================================================================

    /** 数据库自增主键（对应列 id） */
    private Long id;
    /** 履历时间区间文本，例如 "2024 - 至今"（对应列 period） */
    private String period;
    /** 院校、公司或团队名称（对应列 organization） */
    private String organization;
    /** 担任角色或专业方向（对应列 role） */
    private String role;
    /** 前端时间线节点展示的图标名称标识（对应列 icon） */
    private String icon;
    /** 以竖线拼接的多条经历亮点文本（对应列 highlights_csv），Service 返回前端前会重新拆成数组 */
    private String highlightsCsv;
    /** 联动前端 3D 舞台切换镜头特写的机位名称（对应列 camera_preset） */
    private String cameraPreset;
    /** 时间线展示排序权重，数值越小越靠前（对应列 display_order） */
    private int displayOrder;
}
