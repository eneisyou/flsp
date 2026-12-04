package me.eneisyou.sp_svc_resume_jpa.repository;

import me.eneisyou.sp_svc_resume_jpa.entity.ProjectEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * 【文件定位】精选项目作品 Spring Data JPA 仓储接口（sp_svc_resume_jpa/.../repository/ProjectRepository.java）
 * <p>
 * - 所属层级：数据访问层（Repository，操作物理表 {@code resume.t_project}）。
 * - 【作用与原理】
 *   由 Spring Data JPA 自动生成实现代理并注册为 Spring Bean，集中展示 JPA 日常开发最常用的三种查询方式：
 *   1. 直接复用 {@link JpaRepository} 内置方法（{@code save}、{@code saveAndFlush}、{@code findById}、{@code existsById}、{@code deleteById}）；
 *   2. 使用方法名派生查询自动生成简单条件查询与计数（{@link #findBySlug}、{@link #existsBySlug}、{@link #countByHighlightTrue}）；
 *   3. 遇到多字段忽略大小写模糊检索等复杂条件时，使用面向实体类的 JPQL {@code @Query}（{@link #searchByKeyword}）。
 * - 【调用链路】
 *   {@code ResumeJpaService}（项目 CRUD 与统计报表）及 {@code ResumeJpaRepositorySliceTest}
 *   -> 本接口的 Spring Data JPA 代理 Bean -> Hibernate -> {@code t_project} 表。
 * - 【对比学习】
 *   可与 {@code sp_svc_resume_mybatis} 的 {@code ProjectMapper} 并排对比：JPA 面向 Java 实体类名和属性名写 JPQL，
 *   并在 {@code saveAndFlush} 时自动配合 {@code @Version} 执行乐观锁更新；MyBatis 则面向物理表名和列名直接手写 SQL 与 CAS 更新条件。
 */
public interface ProjectRepository extends JpaRepository<ProjectEntity, Long> {

    // =========================================================================
    // 【分区】一、方法名自动派生查询（无需手写 SQL 或 JPQL）
    // =========================================================================

    /**
     * 【作用与原理】按展示权重升序、主键升序查询全部精选项目；查询可利用 Liquibase 001 创建的 {@code idx_project_display_order} 索引加速排序。
     */
    List<ProjectEntity> findAllByOrderByDisplayOrderAscIdAsc();

    /**
     * 【作用与原理】按 URL 唯一标识 {@code slug} 精确查询单个项目详情，用于支撑前端详情页路由 {@code /projects/:slug}。
     */
    Optional<ProjectEntity> findBySlug(String slug);

    /**
     * 【作用与原理】在新增或修改 {@code slug} 前快速判断目标标识是否已被占用；相比查出整条实体再判空，只查轻量存在标记即可，避免拉取大段 {@code content} 正文。
     */
    boolean existsBySlug(String slug);

    /**
     * 【作用与原理】统计所有精选置顶项目（{@code highlight = true}）的数量，供 {@code ResumeJpaService#getAnalytics} 汇总看板数据。
     */
    long countByHighlightTrue();

    // =========================================================================
    // 【分区】二、自定义 JPQL 面向对象检索（Hibernate 启动阶段预检语法）
    // =========================================================================

    /**
     * 【作用与原理】
     * 按关键词同时在项目标题、卡片简介和技术栈 CSV 中执行忽略大小写的模糊搜索，并按展示权重有序返回命中项目。
     * JPQL 书写的是 Java 实体类名 {@code ProjectEntity} 与属性名 {@code techStackCsv}，而不是物理表名 {@code t_project}；
     * Hibernate 在容器启动阶段就会提前校验语法和属性名拼写，拼错字段会立刻在启动时报错，不会拖到线上调用时才暴露。
     */
    // 【注解】@Query（来自 Spring Data JPA）：声明自定义 JPQL 查询（默认 `nativeQuery = false`），
    //   由 Hibernate 在启动期解析并按目标数据库方言（PostgreSQL 或 H2）生成预编译 SQL。
    @Query("""
            SELECT p FROM ProjectEntity p
            WHERE LOWER(p.title) LIKE LOWER(CONCAT('%', :kw, '%'))
               OR LOWER(p.summary) LIKE LOWER(CONCAT('%', :kw, '%'))
               OR LOWER(COALESCE(p.techStackCsv, '')) LIKE LOWER(CONCAT('%', :kw, '%'))
            ORDER BY p.displayOrder ASC, p.id ASC
            """)
    // 【注解】@Param("kw")（来自 Spring Data）：把方法形参 `keyword` 对应到上方 JPQL 的命名占位符 `:kw`，
    //   底层经 JDBC `PreparedStatement` 传参，彻底防止 SQL 注入。
    List<ProjectEntity> searchByKeyword(@Param("kw") String keyword);
}
