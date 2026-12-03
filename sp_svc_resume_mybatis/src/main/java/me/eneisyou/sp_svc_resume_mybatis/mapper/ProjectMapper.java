package me.eneisyou.sp_svc_resume_mybatis.mapper;

import me.eneisyou.sp_svc_resume_mybatis.entity.ProjectEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Optional;

/**
 * 【L1 文件定位】精选项目作品 MyBatis 4.0.1 数据访问 Mapper 接口（手写 CAS SQL 乐观锁核心对照文件）
 * <p>
 * - 控制变量硬核教学对照（手写 CAS SQL 乐观锁 vs JPA {@code @Version} 自动乐观锁）：
 *   * 在 {@code sp_svc_resume_jpa} 中，开发者只需在实体字段上加 {@code @Version}，Hibernate 会在后台悄悄拼出带版本号条件的更新语句；
 *   * 而在本 MyBatis 接口的 {@link #updateWithOptimisticLock} 方法中，乐观锁的底层原理 100% 透明地呈现在 SQL 里：
 *     {@code UPDATE t_project SET ..., version = version + 1 WHERE id = #{id} AND version = #{version}}！
 *     因为单条 {@code UPDATE} 语句在数据库引擎里天然具备行级原子性（Compare-And-Swap），如果两个并发请求都拿着旧版本 {@code version = 0} 来改，
 *     先到达数据库的那条请求会把版本改成 {@code 1} 并返回影响行数 {@code 1}；后到达的那条请求因为数据库里已经不再是 {@code version = 0}，
 *     更新影响行数必然返回 {@code 0}，此时 {@code ResumeMybatisService} 立刻抛出 409 乐观锁冲突异常阻止数据静默覆盖！
 * - 上下游引用：操作纯 POJO {@link ProjectEntity}，由 {@code ResumeMybatisService} 编排调用，并由 {@code ResumeMybatisServiceTest} 专项验证 CAS 冲突。
 */
// 【注解】@Mapper：告诉 MyBatis Spring Boot 4 启动器为本接口生成动态代理组件并纳入 Spring 容器管理，共享统一的数据源与 JDBC 事务管理器。
@Mapper
public interface ProjectMapper {

    // =========================================================================
    // 【L2 分区一：项目列表、唯一标识检索、存在性预检与关键词模糊查询】
    // =========================================================================

    /**
     * 【作用】按展示权重和主键确定性升序查询全部精选项目，充分利用 {@code idx_project_display_order} 索引。
     */
    // 【注解】@Select：查询全部项目作品并按展示顺序与主键升序排列，MyBatis 自动把蛇形列映射到 ProjectEntity 驼峰字段。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM t_project
            ORDER BY display_order ASC, id ASC
            """)
    List<ProjectEntity> findAllOrdered();

    /**
     * 【作用】按主键查询单条项目记录（包含当前最新乐观锁版本号 {@code version}），查不到返回 {@code Optional.empty()}。
     */
    // 【注解】@Select：根据主键精准读取整条项目记录（含当前 version 版本号），用于更新前的存在性检查与默认版本读取。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM t_project
            WHERE id = #{id}
            """)
    // 【注解】@Param：显式声明方法参数名为 "id"，避免多参数或反射信息缺失时出现占位符找不到的低级错误。
    Optional<ProjectEntity> findById(@Param("id") Long id);

    /**
     * 【作用】按 URL 唯一标识 {@code slug} 查询单条项目详情，支撑前端详情页路由 {@code /projects/:slug}。
     */
    // 【注解】@Select：按唯一业务标识 slug 查询单条项目详情，使用安全预编译参数 #{slug} 杜绝 SQL 注入。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM t_project
            WHERE slug = #{slug}
            """)
    // 【注解】@Param：把 URL 传入的项目标识形参命名为 "slug" 传递给上方 SQL 中的 #{slug} 占位符。
    Optional<ProjectEntity> findBySlug(@Param("slug") String slug);

    /**
     * 【作用】使用标准 ANSI SQL 的 {@code CASE WHEN COUNT(*) > 0} 检查指定 {@code slug} 是否已存在，
     *         同时兼容生产 PostgreSQL 17 与测试内存数据库 H2，并且只返回单个布尔值避免传输大段正文文本。
     */
    // 【注解】@Select：执行轻量的唯一性存在检查，不读取大段 content 文本，直接返回布尔值供新增与改名预检使用。
    @Select("""
            SELECT CASE WHEN COUNT(*) > 0 THEN TRUE ELSE FALSE END
            FROM t_project
            WHERE slug = #{slug}
            """)
    // 【注解】@Param：将待查重的 slug 字符串命名为 "slug" 传入 SQL 预编译占位符。
    boolean existsBySlug(@Param("slug") String slug);

    /**
     * 【作用】按关键词不区分大小写同时检索标题、卡片简介与技术栈列表，与 JPA 版本 {@code ProjectRepository#searchByKeyword} 逻辑 1:1 对齐。
     */
    // 【注解】@Select：通过标准 SQL 的 LOWER 与 CONCAT 函数实现大小写不敏感的多列模糊搜索，兼容 PostgreSQL 与 H2。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM t_project
            WHERE LOWER(title) LIKE LOWER(CONCAT('%', #{kw}, '%'))
               OR LOWER(summary) LIKE LOWER(CONCAT('%', #{kw}, '%'))
               OR LOWER(COALESCE(tech_stack_csv, '')) LIKE LOWER(CONCAT('%', #{kw}, '%'))
            ORDER BY display_order ASC, id ASC
            """)
    // 【注解】@Param：将前端传入的搜索关键字显式命名为 "kw"，供上方三个 LIKE 子句里的 #{kw} 安全引用。
    List<ProjectEntity> searchByKeyword(@Param("kw") String keyword);

    // =========================================================================
    // 【L2 分区二：项目新增（主键回填）、手写 CAS SQL 乐观锁更新与按主键删除】
    // =========================================================================

    /**
     * 【作用】新增一条精选项目记录，并将数据库自增生成的 {@code id} 自动回填到入参对象 {@code entity.id} 上。
     */
    // 【注解】@Insert：向 t_project 表插入新项目记录，写入初始创建时间 created_at 与初始乐观锁版本号 version（通常为 0）。
    @Insert("""
            INSERT INTO t_project (
                slug, title, subtitle, category, summary, content, cover_url,
                tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            ) VALUES (
                #{slug}, #{title}, #{subtitle}, #{category}, #{summary}, #{content}, #{coverUrl},
                #{techStackCsv}, #{repoUrl}, #{demoUrl}, #{highlight}, #{displayOrder}, #{createdAt}, #{version}
            )
            """)
    // 【注解】@Options：开启 JDBC 自增主键回填（useGeneratedKeys = true），让 MyBatis 插入完成后把自增主键写回 entity.id。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(ProjectEntity entity);

    /**
     * 【作用】手写 CAS（Compare-And-Swap）SQL 乐观锁更新：仅当数据库中的主键和旧版本号同时匹配时才执行更新，
     *         并在同一条原子 SQL 中把 {@code version} 加 1！
     * 【返回契约】返回 {@code 1} 代表乐观锁比对成功且更新生效；返回 {@code 0} 代表期间已有其他并发请求修改过该记录（或记录已删除），
     *             调用方 {@code ResumeMybatisService} 收到 {@code 0} 后必须立刻抛出 409 乐观锁冲突异常！
     */
    // 【注解】@Update：显式编写带 WHERE id = #{id} AND version = #{version} 条件的 CAS 乐观锁更新语句，是与 JPA @Version 自动乐观锁对照的核心代码。
    @Update("""
            UPDATE t_project
            SET slug = #{slug},
                title = #{title},
                subtitle = #{subtitle},
                category = #{category},
                summary = #{summary},
                content = #{content},
                cover_url = #{coverUrl},
                tech_stack_csv = #{techStackCsv},
                repo_url = #{repoUrl},
                demo_url = #{demoUrl},
                highlight = #{highlight},
                display_order = #{displayOrder},
                version = version + 1
            WHERE id = #{id} AND version = #{version}
            """)
    int updateWithOptimisticLock(ProjectEntity entity);

    /**
     * 【作用】按主键删除单条项目记录，返回受影响行数（若为 0 说明主键不存在，由 Service 层抛出 404 异常）。
     */
    // 【注解】@Delete：直接按主键执行单条 DELETE 语句，省去一次多余的前置 SELECT 查询，通过影响行数判断是否删除成功。
    @Delete("DELETE FROM t_project WHERE id = #{id}")
    // 【注解】@Param：显式命名待删除项目的主键参数为 "id" 供 SQL 占位符 #{id} 使用。
    int deleteById(@Param("id") Long id);

    // =========================================================================
    // 【L2 分区三：项目数量统计（供 /api/v1/resume/analytics 汇总使用）】
    // =========================================================================

    /**
     * 【作用】统计当前简历库里的项目作品总条数。
     */
    // 【注解】@Select：使用标准聚合函数 COUNT(*) 统计 t_project 全表项目总数。
    @Select("SELECT COUNT(*) FROM t_project")
    long countAll();

    /**
     * 【作用】统计标记为精选置顶（{@code highlight = TRUE}）的项目数量，对标 JPA 的 {@code countByHighlightTrue()}。
     */
    // 【注解】@Select：按布尔列 highlight = TRUE 条件统计精选高亮项目数量，兼容 PostgreSQL 与 H2。
    @Select("SELECT COUNT(*) FROM t_project WHERE highlight = TRUE")
    long countByHighlightTrue();
}
