// 声明本类所属包路径，位于纯 MyBatis 简历业务模块的持久化实体（Entity）包下
package me.eneisyou.sp_svc_resume_mybatis.entity;

// 引入 Lombok 全参构造器生成注解，配合 @Builder 使用
import lombok.AllArgsConstructor;
// 引入 Lombok 建造者模式代码生成注解，避免 15 个字段按位置传参出错
import lombok.Builder;
// 引入 Lombok 数据类组合注解，自动生成 getter / setter / equals / hashCode / toString
import lombok.Data;
// 引入 Lombok 无参构造器生成注解，供 MyBatis 结果集映射反射实例化
import lombok.NoArgsConstructor;

// 引入 JDK UTC 时间戳类型 Instant，对应数据库 created_at 列
import java.time.Instant;

/// 【文件定位】精选项目作品 MyBatis 持久化实体类（`sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/entity/ProjectEntity.java`）
///
/// - 所属层级：简历业务域模块（MyBatis 线，静态装入 `sp_app_flsp_mybatis`） -> 数据库持久化实体层（映射表 `resume.t_project`）。
/// - 【作用与原理】
///   映射 `resume.t_project` 表的全部 15 个字段，包含用于并发防覆盖的手写 CAS 乐观锁版本号 `version`
///   （表结构见 `sp_svc_resume_mybatis/src/main/resources/db/changelog/resume/001-init-resume-schema.yaml`
///   与 `sp_svc_resume_mybatis/src/main/resources/db/changelog/resume/003-add-project-version-column.yaml`）。
///   因为 `ProjectMapper#insert` 需要在插入后调用 `setId(Long)` 原地回填自增主键，且更新成功后
///   `ResumeMybatisService#updateProject` 需要推进 `version`，所以必须采用可变普通类而非 Java `record`。
/// - 【调用链路】
///   1. 数据访问：由 [me.eneisyou.sp_svc_resume_mybatis.mapper.ProjectMapper] 执行查询、模糊检索、插入、手写 CAS 乐观锁更新和删除；
///   2. 业务处理：由 `sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/service/ResumeMybatisService.java`
///      组装本类入库，并在对外返回前通过 `toProjectDto` 把 `techStackCsv` 按逗号拆分为 `List<String>` 转为只读
///      `ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java` 中的 `ProjectDto`。
/// - 【对比学习】
///   在 `sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/entity/ProjectEntity.java` 中，`version` 字段标注了 JPA `@Version`，
///   Hibernate 在事务提交时会自动把 `AND version = ?` 与 `version = version + 1` 拼进 SQL 并在冲突时抛出 `ObjectOptimisticLockingFailureException`；
///   而在本模块中，`version` 不带任何框架注解，完全依靠 `ProjectMapper#updateWithOptimisticLock` 中显式编写的
///   `SET ..., version = version + 1 WHERE id = #{id} AND version = #{version}` 实现原子比对与递增。
// 【注解】@Data（来自 Lombok）：
//   1. 作用与效果：编译期自动生成全部 15 个字段的 getter（布尔字段为 `isHighlight()`）、setter、`equals`、`hashCode` 与 `toString`。
//   2. 等效替代：`@Getter + @Setter + @ToString + @EqualsAndHashCode + @RequiredArgsConstructor` 或手工编写全部方法。
@Data
// 【注解】@Builder（来自 Lombok）：
//   1. 作用与效果：生成静态 `ProjectEntity.builder()` 链式建造者，供 `ResumeMybatisService#buildProjectEntity` 按字段名清晰赋值，避免 15 个字段位置传错。
//   2. 等效替代：手工编写 Builder 内部类，或无参构造后连续调用 15 次 setter。
@Builder
// 【注解】@NoArgsConstructor（来自 Lombok）：
//   1. 作用与效果：生成无参构造器 `public ProjectEntity()`，供 MyBatis 解析 JDBC `ResultSet` 时反射实例化空对象再逐列赋值。
//   2. 等效替代：手工写出 `public ProjectEntity() {}`。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（来自 Lombok）：
//   1. 作用与效果：生成 15 参数全参构造器供 `@Builder` 内部 `build()` 方法调用。
//   2. 等效替代：手工写出 15 个参数的构造器。
@AllArgsConstructor
public class ProjectEntity {

    // =========================================================================
    // 【分区】一、数据库表 resume.t_project 核心业务字段（依赖全局蛇形转驼峰映射）
    // =========================================================================

    /// 数据库自增主键，对应列 `resume.t_project.id`（BIGINT AUTO_INCREMENT）；
    /// 插入前为 `null`，执行 `ProjectMapper#insert` 后由 JDBC 自动回填
    private Long id;

    /// URL 唯一路径标识（例如 `"flsp-monorepo"`），对应前端详情页路径 `/projects/:slug`，对应列 `resume.t_project.slug`（VARCHAR(80) UNIQUE）
    private String slug;

    /// 项目主标题，对应列 `resume.t_project.title`（VARCHAR(120) NOT NULL）
    private String title;

    /// 项目副标题，对应列 `resume.t_project.subtitle`（VARCHAR(180)）
    private String subtitle;

    /// 项目技术分类标签（如 `"全栈架构"`），对应列 `resume.t_project.category`（VARCHAR(60) NOT NULL）
    private String category;

    /// 项目列表卡片摘要，对应列 `resume.t_project.summary`（VARCHAR(400) NOT NULL）
    private String summary;

    /// 项目详情页完整长文本正文，对应列 `resume.t_project.content`（TEXT）
    private String content;

    /// 项目封面图片链接地址，对应列 `resume.t_project.cover_url`（VARCHAR(255)）
    private String coverUrl;

    /// 以英文逗号 `,` 拼接的技术栈标签原始字符串，对应列 `resume.t_project.tech_stack_csv`（VARCHAR(400)）；
    /// 写入前由 `ResumeMybatisService#buildProjectEntity` 拼接，返回前端前由 `ResumeMybatisService#toProjectDto` 拆回字符串列表
    private String techStackCsv;

    /// 开源代码仓库地址，对应列 `resume.t_project.repo_url`（VARCHAR(255)）
    private String repoUrl;

    /// 在线演示地址，对应列 `resume.t_project.demo_url`（VARCHAR(255)）
    private String demoUrl;

    /// 是否设为精选高亮作品，对应列 `resume.t_project.highlight`（BOOLEAN NOT NULL）；
    /// `ProjectMapper#countByHighlightTrue` 据此统计精选项目总数
    private boolean highlight;

    /// 项目列表展示排序权重（数值越小越靠前），对应列 `resume.t_project.display_order`（INT NOT NULL，建有索引 `idx_project_display_order`）
    private int displayOrder;

    /// 项目首次创建的 UTC 时间戳，对应列 `resume.t_project.created_at`（TIMESTAMP）
    private Instant createdAt;

    // =========================================================================
    // 【分区】二、手写 CAS 乐观锁版本号字段（对应 Liquibase 003 增量变更列 version）
    // =========================================================================

    /// 【作用与原理】手写 CAS（Compare-And-Swap）乐观锁版本号，对应列 `resume.t_project.version`（BIGINT NOT NULL DEFAULT 0）。
    /// 新增项目时由 `ResumeMybatisService#createProject` 初始化为 `0L`；更新时放入 `ProjectMapper#updateWithOptimisticLock`
    /// 的 `WHERE id = #{id} AND version = #{version}` 条件中进行原子比对，版本匹配则数据库原子加 1 并返回受影响行数 1，
    /// 版本不匹配则返回 0 行，Service 据此抛出 HTTP 409 乐观锁冲突异常。
    private Long version;
}
