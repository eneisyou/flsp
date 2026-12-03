package me.eneisyou.sp_svc_resume_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 【L1 文件定位】技能矩阵纯 MyBatis POJO 持久化实体（映射数据库表 {@code resume.t_skill}，零 JPA 注解）
 * <p>
 * - Lombok 选型对比教学（纯 MyBatis POJO vs JPA Entity vs Java Record）：
 *   1) 与 JPA 实体严禁 {@code @Data} 不同，MyBatis POJO 只是单纯承载 SQL 查询列和写入参数的普通内存对象，不存在代理增强、
 *      持久化上下文脏检查或双向懒加载递归风险，因此可以直接使用 {@code @Data} 一站式生成全部样板方法；
 *   2) 与请求 DTO 使用不可变 Java {@code record} 不同，MyBatis 在执行新增插入后需要通过 {@code setId(Long)} 把数据库自增主键原地写回原对象，
 *      因此持久化写模型必须使用可变 POJO，而不能使用全字段只读的 {@code record}。
 * - 上下游引用：由 {@link me.eneisyou.sp_svc_resume_mybatis.mapper.SkillMapper} 负责全套增删改查与动态筛选，
 *   经 {@code ResumeMybatisService} 转换成对外不可变契约 {@code ResumeContracts.SkillDto}。
 */
// 【注解】@Data：Lombok 组合注解，自动为纯 MyBatis POJO 生成全部 getter、setter、equals、hashCode 与 toString，同时满足 MyBatis 插入后调用 setId 回填自增主键的要求。
@Data
// 【注解】@Builder：Lombok 建造者模式注解，方便 ResumeMybatisService 在新增和更新技能时以可读性极高的链式方式赋值。
@Builder
// 【注解】@NoArgsConstructor：Lombok 无参构造器注解，保证 MyBatis 默认对象工厂可以通过反射先创建空对象再填充结果集各列。
@NoArgsConstructor
// 【注解】@AllArgsConstructor：Lombok 全参构造器注解，供 @Builder 内部的 build() 方法按全部属性一次性构造 SkillEntity 实例。
@AllArgsConstructor
public class SkillEntity {

    // =========================================================================
    // 【L2 数据库表 t_skill 对应字段（依靠全局驼峰开关自动对齐蛇形列名）】
    // =========================================================================

    /** 数据库自增主键（插入前为 null，执行 SkillMapper#insert 后由数据库自动回填） */
    private Long id;
    /** 技能所属领域分组名称，例如 "Java / Spring"、"Cloud & AI"（对应列 category） */
    private String category;
    /** 具体技能名称（对应列 name） */
    private String name;
    /** 技能熟练度百分比，取值范围 0 到 100（对应列 proficiency） */
    private int proficiency;
    /** 技能核心亮点一句话摘要（对应列 summary） */
    private String summary;
    /** 技能在矩阵中的展示排序权重，数值越小越靠前（对应列 display_order） */
    private int displayOrder;
}
