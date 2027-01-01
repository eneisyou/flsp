// 声明本接口所属包路径，位于纯 Spring Data JPA 简历业务模块的数据访问（Repository）包下
package me.eneisyou.jaxp.svc_resume_jpa.repository;

// 引入项目作品 JPA 实体类（同模块 entity/ProjectEntity.java）
import me.eneisyou.jaxp.svc_resume_jpa.entity.ProjectEntity;
// 引入 Spring Data JPA 通用仓储父接口，提供 save / saveAndFlush / findById / existsById / deleteById / count
import org.springframework.data.jpa.repository.JpaRepository;
// 引入 Spring Data JPA 自定义查询注解（默认 JPQL，可设 nativeQuery = true 改写原生 SQL）
import org.springframework.data.jpa.repository.Query;
// 引入 Spring Data 命名参数绑定注解，将形参与 JPQL 中的 `:param` 绑定
import org.springframework.data.repository.query.Param;

// 引入 JDK List 集合，承载项目列表与模糊搜索结果
import java.util.List;
// 引入 JDK Optional，承载按 slug 查询可能不存在的单条项目结果
import java.util.Optional;

/**
 * 【文件定位】精选项目作品 Spring Data JPA 仓储接口（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/repository/ProjectRepository.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据访问（Repository）层（操作物理表 {@code resume.t_project}）。
 * - 【作用与原理】
 *   继承 {@code JpaRepository<ProjectEntity, Long>}，由 Spring Data JPA 自动生成动态代理 Bean 并注册进容器，
 *   完整演示 JPA 日常开发最常用的 3 种数据访问方式：
 *   1. 复用 {@link JpaRepository} 内置方法：{@code save}、{@code saveAndFlush}（配合 {@code @Version} 立即触发乐观锁 UPDATE）、{@code findById}、{@code existsById}、{@code deleteById}、{@code count}；
 *   2. 方法名派生查询：[#findAllByOrderByDisplayOrderAscIdAsc()]、[#findBySlug(String)]、[#existsBySlug(String)]、[#countByHighlightTrue()]；
 *   3. 自定义面向对象 JPQL 查询：[#searchByKeyword(String)]（启动期即由 Hibernate 校验语法与字段名）。
 * - 【调用链路】
 *   {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 与持久层切片测试
 *   {@code spring/svc_resume_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaRepositorySliceTest.java}
 *   -&gt; 本接口动态代理 -&gt; Hibernate {@code EntityManager} -&gt; {@code resume.t_project} 表。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/ProjectMapper.java} 并排对照：
 *   JPA 面向 Java 实体类名和属性名写 JPQL，并依靠 {@code @Version} + {@code saveAndFlush} 自动校验乐观锁；
 *   MyBatis 面向物理表名与列名手写显式 SQL 和 CAS 乐观锁更新条件。
 */
public interface ProjectRepository extends JpaRepository<ProjectEntity, Long> {

    // =========================================================================
    // 【分区】一、方法名自动派生查询（无需手写 SQL 或 JPQL）
    // =========================================================================

    /**
     * 【作用与原理】按 {@code displayOrder} 升序、主键 {@code id} 升序查询全部项目作品，可命中 {@code idx_project_display_order} 索引。
     *
     * @return 按展示顺序排列的 {@link ProjectEntity} 列表（定义于同模块 {@code entity/ProjectEntity.java}）
     */
    List<ProjectEntity> findAllByOrderByDisplayOrderAscIdAsc();

    /**
     * 【作用与原理】按 URL 唯一标识 {@code slug} 精准读取单条项目详情，供 {@code ResumeJpaService#getProjectBySlug} 与切片测试使用。
     *
     * @param slug 项目 URL 唯一标识，对应实体属性 {@code ProjectEntity.slug}（源自 {@code ResumeController#getProjectBySlug} 的 {@code @PathVariable String slug}）
     * @return 命中时返回包含 {@link ProjectEntity} 的 {@code Optional}，不存在时返回 {@code Optional.empty()}
     */
    Optional<ProjectEntity> findBySlug(
            // 项目 URL 唯一标识（对应列 `resume.t_project.slug`，类型为 JDK String，由 `ResumeJpaService#getProjectBySlug` 或切片测试传入）
            String slug
    );

    /**
     * 【作用与原理】轻量检查目标 {@code slug} 是否已被其他项目占用；相比 {@code findBySlug} 只查询存在标记，避免把整条 {@code content} 长正文加载到内存。
     *
     * @param slug 待查重的项目唯一标识（源自 {@code UpsertProjectRequest.java} 的 {@code slug} 字段）
     * @return 已存在返回 {@code true}，未被占用返回 {@code false}
     */
    boolean existsBySlug(
            // 待查重的项目唯一标识（对应列 `resume.t_project.slug`，类型为 JDK String，由 `ResumeJpaService#createProject`/`updateProject` 传入）
            String slug
    );

    /**
     * 【作用与原理】统计 {@code highlight = true} 的精选高亮项目条数，供 {@code ResumeJpaService#getAnalytics} 汇总报表使用。
     *
     * @return 精选高亮项目总数
     */
    long countByHighlightTrue();

    // =========================================================================
    // 【分区】二、自定义 JPQL 多字段模糊检索（Hibernate 启动期预检语法）
    // =========================================================================

    /**
     * 【作用与原理】不区分大小写同时匹配项目标题、简介摘要与技术栈 CSV，按 {@code displayOrder ASC, id ASC} 排序返回；
     * JPQL 直接写 Java 实体类名 {@code ProjectEntity} 与属性名 {@code techStackCsv}，Hibernate 启动时会提前解析语法，拼错属性名立刻暴露。
     *
     * @param keyword 待搜索的关键词字符串（不区分大小写，由业务调用方或 {@code ResumeJpaRepositorySliceTest.java} 传入）
     * @return 命中的 {@link ProjectEntity} 有序列表
     */
    // 【注解】@Query（来自 Spring Data JPA）：
    //   1. 作用与效果：声明自定义 JPQL 查询（`nativeQuery` 默认 `false`），由 Hibernate 根据当前数据库方言（PostgreSQL 17 或 H2）翻译为预编译 SQL。
    //   2. 等效替代：设置 `@Query(value = "SELECT ... FROM resume.t_project ...", nativeQuery = true)` 改写原生 SQL，或使用 `JpaSpecificationExecutor` 编写 Criteria API；
    //      标准 JPQL 兼具跨库方言可移植性与启动期属性名校验优势。
    @Query("""
            SELECT p FROM ProjectEntity p
            WHERE LOWER(p.title) LIKE LOWER(CONCAT('%', :kw, '%'))
               OR LOWER(p.summary) LIKE LOWER(CONCAT('%', :kw, '%'))
               OR LOWER(COALESCE(p.techStackCsv, '')) LIKE LOWER(CONCAT('%', :kw, '%'))
            ORDER BY p.displayOrder ASC, p.id ASC
            """)
    List<ProjectEntity> searchByKeyword(
            // 待匹配的模糊搜索关键词（类型为 JDK String，由调用方或 `ResumeJpaRepositorySliceTest.java` 传入）
            // 【注解】@Param("kw")（来自 Spring Data）：
            //   1. 作用与效果：将形参 `keyword` 绑定到上方 JPQL 的命名参数 `:kw`（底层走 JDBC `PreparedStatement` 防 SQL 注入）。
            //   2. 等效替代：使用位置参数 `?1`（无需 `@Param`，但多处复用同一个参数时命名参数 `:kw` 可读性明显更好）。
            @Param("kw") String keyword
    );
}
