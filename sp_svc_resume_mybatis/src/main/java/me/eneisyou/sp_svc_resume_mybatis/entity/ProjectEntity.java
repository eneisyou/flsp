package me.eneisyou.sp_svc_resume_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 【文件定位】精选项目作品 MyBatis 实体类（sp_svc_resume_mybatis/.../entity/ProjectEntity.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 数据库持久化实体层（对应表 {@code resume.t_project}）。
 * - 【作用与原理】
 *   映射 {@code t_project} 表的全部字段，包括用于并发防覆盖的乐观锁版本号 {@code version}。
 *   执行 {@code ProjectMapper#insert} 时需要通过 {@code setId(Long)} 原地回填自增主键，因此必须是可变类而不是 {@code record}。
 * - 【调用链路】
 *   由 {@link me.eneisyou.sp_svc_resume_mybatis.mapper.ProjectMapper} 负责 SQL 读写与带版本号条件的更新，
 *   再由 {@code ResumeMybatisService} 把逗号分隔的技术栈字符串拆成列表，转成对外 {@code ResumeContracts.ProjectDto}。
 * - 【对比学习】
 *   在 {@code sp_svc_resume_jpa} 中，{@code ProjectEntity} 的 {@code version} 字段贴有 {@code @Version}，由 Hibernate 自动拼装条件并递增；
 *   在本模块中，{@code version} 只是一个普通 {@code Long} 字段，乐观锁检查完全依靠
 *   {@code ProjectMapper#updateWithOptimisticLock} 手写的 {@code SET ..., version = version + 1 WHERE id = #{id} AND version = #{version}} 来完成。
 */
// 【注解】@Data（Lombok 组合注解）：自动生成全部字段的 getter、setter、`equals`、`hashCode` 和 `toString`。
@Data
// 【注解】@Builder（Lombok 建造者注解）：让 Service 在字段较多的情况下按字段名链式创建实例，避免位置传错。
@Builder
// 【注解】@NoArgsConstructor（Lombok 无参构造器注解）：供 MyBatis 解析查询结果集时反射创建空对象再逐列赋值。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（Lombok 全参构造器注解）：配合 `@Builder` 内部 `build()` 方法一次性构造完整对象。
@AllArgsConstructor
public class ProjectEntity {

    // =========================================================================
    // 【分区】一、数据库表 t_project 核心业务字段（自动蛇形转驼峰）
    // =========================================================================

    /** 数据库自增主键（新增插入前为 {@code null}，执行 {@code ProjectMapper#insert} 后自动回填） */
    private Long id;
    /** URL 友好唯一标识，对应前端详情页路径 {@code /projects/:slug}（对应列 {@code slug}） */
    private String slug;
    /** 项目主标题（对应列 {@code title}） */
    private String title;
    /** 项目副标题（对应列 {@code subtitle}） */
    private String subtitle;
    /** 项目技术分类（对应列 {@code category}） */
    private String category;
    /** 项目卡片简介摘要（对应列 {@code summary}） */
    private String summary;
    /** 项目详情页完整正文（对应列 {@code content}） */
    private String content;
    /** 封面图片链接地址（对应列 {@code cover_url}） */
    private String coverUrl;
    /** 以逗号拼接的技术栈标签文本（对应列 {@code tech_stack_csv}），返回前端前会拆回字符串列表 */
    private String techStackCsv;
    /** 开源代码仓库链接（对应列 {@code repo_url}） */
    private String repoUrl;
    /** 在线演示站点链接（对应列 {@code demo_url}） */
    private String demoUrl;
    /** 是否为精选高亮作品（对应列 {@code highlight}） */
    private boolean highlight;
    /** 展示排序权重，数值越小越靠前（对应列 {@code display_order}） */
    private int displayOrder;
    /** 项目创建 UTC 时间戳（对应列 {@code created_at}） */
    private Instant createdAt;

    // =========================================================================
    // 【分区】二、手写 CAS 乐观锁版本号字段（对应 Liquibase 003 新增列 version）
    // =========================================================================

    /**
     * 【作用与原理】手写 CAS 乐观锁版本号：新建项目时初始值为 {@code 0L}，每次更新时把它放进 {@code WHERE} 条件比对数据库当前版本；
     * 若版本一致，数据库会把该列原子加 1 并返回受影响行数 1；若已被并发修改，受影响行数为 0，Service 会抛出 409 冲突异常。
     */
    private Long version;
}
