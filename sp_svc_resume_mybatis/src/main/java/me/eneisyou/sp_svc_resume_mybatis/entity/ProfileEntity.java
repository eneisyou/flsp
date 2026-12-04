package me.eneisyou.sp_svc_resume_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 【文件定位】个人档案 MyBatis 实体类（sp_svc_resume_mybatis/.../entity/ProfileEntity.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 数据库持久化实体层（对应表 {@code resume.t_profile}）。
 * - 【作用与原理】
 *   承载个人档案表的查询结果与写入参数，不依赖任何 JPA 注解；依托 {@code mybatis.configuration.map-underscore-to-camel-case: true}
 *   自动把数据库蛇形列名填入对应驼峰字段。
 * - 【调用链路】
 *   由 {@link me.eneisyou.sp_svc_resume_mybatis.mapper.ProfileMapper} 执行查询、插入和更新，
 *   再由 {@code ResumeMybatisService} 转换成对外只读的 {@code ResumeContracts.ProfileDto}。
 * - 【对比学习】
 *   1. 与 JPA 实体对比：MyBatis 查出的实体是与数据库连接无关的普通对象，没有 Hibernate 代理和懒加载递归隐患，可以安全使用 Lombok {@code @Data}；
 *   2. 与请求 DTO（Java {@code record}）对比：MyBatis 执行 {@code @Insert} 配合 {@code @Options(useGeneratedKeys = true, keyProperty = "id")} 时，
 *      需要在插入完成后调用 {@code setId(Long)} 把数据库自增主键原地写回原对象，而 {@code record} 字段全为 {@code final} 不可改写，
 *      因此数据库写入实体必须采用可变普通类。
 */
// 【注解】@Data（Lombok 组合注解）：自动生成全部字段的 getter、setter、`equals`、`hashCode` 和 `toString`。
@Data
// 【注解】@Builder（Lombok 建造者注解）：让 Service 可以按字段名链式组装 `ProfileEntity`，避免多参数传错顺序。
@Builder
// 【注解】@NoArgsConstructor（Lombok 无参构造器注解）：供 MyBatis 解析 JDBC `ResultSet` 时先通过反射创建空实例，再逐列调用 setter 赋值。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（Lombok 全参构造器注解）：配合 `@Builder` 内部 `build()` 方法按全字段创建实例。
@AllArgsConstructor
public class ProfileEntity {

    // =========================================================================
    // 【分区】数据库表 t_profile 对应字段（自动蛇形转驼峰）
    // =========================================================================

    /** 数据库自增主键（插入新记录前为 {@code null}，执行 {@code ProfileMapper#insert} 后由数据库自动回填） */
    private Long id;
    /** 站主显示姓名（对应列 {@code full_name}） */
    private String fullName;
    /** 一句话职业定位标题（对应列 {@code headline}） */
    private String headline;
    /** 个人详细介绍长文本（对应列 {@code bio}） */
    private String bio;
    /** 所在城市与办公方式（对应列 {@code location}） */
    private String location;
    /** 公开联系电子邮箱（对应列 {@code email}） */
    private String email;
    /** GitHub 开源主页地址（对应列 {@code github_url}） */
    private String githubUrl;
    /** 前端 3D 舞台加载的人物形象模型地址（对应列 {@code avatar_model_url}） */
    private String avatarModelUrl;
    /** 是否处于开放求职沟通状态（对应列 {@code open_to_work}） */
    private boolean openToWork;
    /** 档案最近一次修改的 UTC 时间戳（对应列 {@code updated_at}，由 MyBatis 内置 {@code InstantTypeHandler} 自动转换） */
    private Instant updatedAt;
}
