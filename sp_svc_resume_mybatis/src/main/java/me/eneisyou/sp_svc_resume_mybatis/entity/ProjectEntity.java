package me.eneisyou.sp_svc_resume_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 【L1 文件定位】精选项目作品纯 MyBatis POJO 持久化实体（映射数据库表 {@code resume.t_project}，承载手写 CAS 乐观锁版本号）
 * <p>
 * - 控制变量对照核心焦点：
 *   1) 与 JPA 版本中 {@code ProjectEntity} 的 {@code @Version private Long version} 相比，这里的 {@code version} 只是一个普通 Java 字段，
 *      没有任何自动魔法注解；它的并发防覆盖威力来自 {@link me.eneisyou.sp_svc_resume_mybatis.mapper.ProjectMapper#updateWithOptimisticLock}
 *      里亲手写下的 SQL 条件 {@code SET ..., version = version + 1 WHERE id = #{id} AND version = #{version}}！
 *   2) 同时作为纯 MyBatis POJO，本类脱离 Hibernate 代理与一级缓存管理，完全没有懒加载递归或集合哈希错乱的隐患，
 *      因此可以安全使用 {@code @Data} + {@code @Builder} + {@code @NoArgsConstructor} + {@code @AllArgsConstructor}，
 *      并且保留可变 {@code setId(Long)} 以支撑 {@code @Insert + @Options(useGeneratedKeys = true)} 自动回填数据库自增主键。
 * - 上下游引用：由 {@code ProjectMapper} 负责全套 SQL 读写与手写乐观锁更新，经 {@code ResumeMybatisService} 转换成对外 {@code ProjectDto}。
 */
// 【注解】@Data：Lombok 组合注解，一次性生成全部字段的读取、赋值、判等与字符串输出方法；纯 MyBatis POJO 没有任何 ORM 懒加载关联或代理子类，使用 @Data 既干净又安全。
@Data
// 【注解】@Builder：Lombok 建造者注解，让 ResumeMybatisService 在新增和更新项目时能按字段名清晰地构造实体对象，大幅降低十几个字段传错顺序的风险。
@Builder
// 【注解】@NoArgsConstructor：Lombok 无参构造器注解，供 MyBatis 结果集解析器在读取 t_project 查询结果时通过反射实例化空对象再逐列赋值。
@NoArgsConstructor
// 【注解】@AllArgsConstructor：Lombok 全参构造器注解，供 @Builder 内部 build() 方法直接一次性构造完整的 ProjectEntity 实例。
@AllArgsConstructor
public class ProjectEntity {

    // =========================================================================
    // 【L2 数据库表 t_project 核心字段（蛇形列名由 MyBatis 自动映射为驼峰属性）】
    // =========================================================================

    /** 数据库自增主键（新增插入时为 null，执行 ProjectMapper#insert 后自动回填生成的 ID） */
    private Long id;
    /** URL 友好唯一标识，对应前端详情页路径 /projects/:slug（对应列 slug） */
    private String slug;
    /** 项目主标题（对应列 title） */
    private String title;
    /** 项目副标题（对应列 subtitle） */
    private String subtitle;
    /** 项目技术分类（对应列 category） */
    private String category;
    /** 项目卡片简介摘要（对应列 summary） */
    private String summary;
    /** 项目详情页完整正文（对应列 content） */
    private String content;
    /** 封面图片链接地址（对应列 cover_url） */
    private String coverUrl;
    /** 以逗号拼接的技术栈标签文本（对应列 tech_stack_csv），返回前端前会拆回字符串数组 */
    private String techStackCsv;
    /** 开源代码仓库链接（对应列 repo_url） */
    private String repoUrl;
    /** 在线演示站点链接（对应列 demo_url） */
    private String demoUrl;
    /** 是否为精选高亮作品（对应列 highlight） */
    private boolean highlight;
    /** 展示排序权重，数值越小越靠前（对应列 display_order） */
    private int displayOrder;
    /** 项目创建 UTC 时间戳（对应列 created_at） */
    private Instant createdAt;

    // =========================================================================
    // 【L2 手写 CAS 乐观锁版本号字段（对齐 Liquibase 003 增量演进列 version）】
    // =========================================================================

    /**
     * 手写 CAS 乐观锁版本号：新建项目时初始化为 0，每次调用 {@code ProjectMapper#updateWithOptimisticLock} 时
     * 都作为 WHERE 条件比对当前数据库里的旧版本，匹配成功时数据库会把该值原子加 1，匹配失败则返回影响行数 0 触发 409 冲突异常！
     */
    private Long version;
}
