package me.eneisyou.sp_svc_resume_jpa.repository;

import me.eneisyou.sp_svc_resume_jpa.entity.ProjectEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * 【L1 文件定位】精选项目作品 Spring Data JPA 数据访问仓储接口（负责 {@code t_project} 表全套 CRUD 与模糊搜索）
 * <p>
 * - 核心职责：集中展示 Spring Data JPA 日常开发中最常用的三种数据访问手法：
 *   1) 直接复用 {@link JpaRepository} 内置的 {@code save}、{@code saveAndFlush}、{@code findById}、{@code existsById}、{@code deleteById}；
 *   2) 利用方法名派生查询自动生成简单条件和统计语句（{@link #findBySlug}、{@link #existsBySlug}、{@link #countByHighlightTrue}）；
 *   3) 遇到多字段忽略大小写模糊匹配等复杂场景时，使用面向实体对象的 JPQL {@code @Query}（{@link #searchByKeyword}）。
 * - 控制变量对照：请与 {@code sp_svc_resume_mybatis} 中的 {@code ProjectMapper} 并排阅读，直观感受 Spring Data JPA 面向 Java 实体类
 *   和 MyBatis 面向底层 SQL 表列在代码风格与并发锁实现上的差异。
 */
public interface ProjectRepository extends JpaRepository<ProjectEntity, Long> {

    // =========================================================================
    // 【L2 分区一：Spring Data JPA 方法名自动派生查询（无需手写 SQL 样板）】
    // =========================================================================

    /**
     * 【作用】按展示权重升序、主键升序读取全部精选项目，数据库查询会自动命中 Liquibase 001 创建的 {@code idx_project_display_order} 索引。
     */
    List<ProjectEntity> findAllByOrderByDisplayOrderAscIdAsc();

    /**
     * 【作用】按照 URL 唯一标识 {@code slug} 精确查找单条项目详情，用于支撑前端作品集详情页路由 {@code /projects/:slug}。
     */
    Optional<ProjectEntity> findBySlug(String slug);

    /**
     * 【作用】在新增项目前快速判断目标 {@code slug} 是否已经被占用；相比先查整条实体再判空，本方法只会查询轻量存在标记，不会传输大段正文内容。
     */
    boolean existsBySlug(String slug);

    /**
     * 【作用】统计当前所有标记为精选高亮（{@code highlight = true}）的项目总数，供 {@code ResumeJpaService#getAnalytics} 汇总看板数据使用。
     */
    long countByHighlightTrue();

    // =========================================================================
    // 【L2 分区二：自定义 JPQL 面向对象检索（Hibernate 启动阶段预检语法）】
    // =========================================================================

    /**
     * 【作用】按关键词同时对项目标题、卡片简介以及技术栈列表执行不区分大小写的模糊匹配，并按展示权重有序返回命中项目。
     * 【原理】JPQL 写的是 Java 实体类名 {@code ProjectEntity} 与属性名 {@code techStackCsv}，而不是物理表名 {@code t_project}；
     *         应用启动时 Hibernate 就会提前解析并检查所有属性拼写是否正确，避免拼错字段名埋到线上运行期才暴露。
     */
    // 【注解】@Query：Spring Data JPA 自定义查询声明注解，默认编写面向对象语法的 JPQL 语句；Hibernate 会在容器启动阶段预先校验实体名和属性名是否合法，并生成对应数据库方言的预编译 SQL。
    @Query("""
            SELECT p FROM ProjectEntity p
            WHERE LOWER(p.title) LIKE LOWER(CONCAT('%', :kw, '%'))
               OR LOWER(p.summary) LIKE LOWER(CONCAT('%', :kw, '%'))
               OR LOWER(COALESCE(p.techStackCsv, '')) LIKE LOWER(CONCAT('%', :kw, '%'))
            ORDER BY p.displayOrder ASC, p.id ASC
            """)
    // 【注解】@Param：来自 Spring Data 的命名参数映射注解，把方法形参 keyword 安全填入上方 JPQL 的 :kw 预编译占位符中，底层通过 JDBC PreparedStatement 传参彻底防止 SQL 注入攻击。
    List<ProjectEntity> searchByKeyword(@Param("kw") String keyword);
}
