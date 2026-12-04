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
 * 【文件定位】精选项目作品 MyBatis 4.0.1 数据访问接口（sp_svc_resume_mybatis/.../mapper/ProjectMapper.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 数据访问（Mapper）层（操作表 {@code t_project}）。
 * - 【作用与原理】
 *   负责项目作品的有序查询、按主键/唯一标识检索、模糊搜索、新增主键回填、手写 CAS 乐观锁更新、删除及数量统计。
 * - 【依赖来源】
 *   本接口不写任何实现类。启动时由 {@code mybatis-spring-boot-starter} 扫描 {@code @Mapper}，通过 {@code MapperFactoryBean}
 *   生成 JDK 动态代理 Bean 注册到 Spring 容器，并由 {@code ResumeMybatisService} 通过构造器注入调用。
 * - 【对比学习】手写 CAS SQL 乐观锁 vs JPA {@code @Version} 自动乐观锁：
 *   <ul>
 *     <li>在 {@code sp_svc_resume_jpa} 中，开发者只在实体字段贴 {@code @Version}，Hibernate 会在提交事务时自动在 SQL 后追加版本号条件并自增；</li>
 *     <li>在本接口的 {@link #updateWithOptimisticLock} 中，乐观锁的底层原理完全显式写在 SQL 里：
 *         {@code UPDATE t_project SET ..., version = version + 1 WHERE id = #{id} AND version = #{version}}。
 *         因为单条 {@code UPDATE} 在数据库引擎里具备行级原子性（Compare-And-Swap），当两个并发请求都携带旧版本 {@code 0} 修改同一条项目时，
 *         先执行的那条会把版本号改为 {@code 1} 并返回受影响行数 {@code 1}；后执行的那条因条件不再匹配而返回 {@code 0}，
 *         {@code ResumeMybatisService} 收到 {@code 0} 后立即抛出 409 乐观锁冲突异常，防止后写入覆盖先写入。</li>
 *   </ul>
 */
// 【注解】@Mapper（MyBatis 核心注解）：由 `mybatis-spring-boot-starter` 自动通过 `MapperFactoryBean` 生成 JDK 动态代理 Bean 注册进 Spring 容器。
@Mapper
public interface ProjectMapper {

    // =========================================================================
    // 【分区】一、项目列表查询、唯一标识检索、查重预检与关键词模糊搜索
    // =========================================================================

    /**
     * 【作用与原理】按展示权重升序、主键升序查询全部项目，可利用 {@code idx_project_display_order} 索引保持有序输出。
     */
    // 【注解】@Select（MyBatis 查询注解）：查询全部项目字段（含乐观锁版本号 `version`），由全局驼峰开关自动映射到 `ProjectEntity`。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM t_project
            ORDER BY display_order ASC, id ASC
            """)
    List<ProjectEntity> findAllOrdered();

    /**
     * 【作用与原理】按主键查询单条项目记录（包含当前最新版本号 {@code version}），查不到时返回 {@code Optional.empty()}。
     */
    // 【注解】@Select（MyBatis 查询注解）：按主键精准读取项目记录，供更新前的存在性检查与默认版本号读取使用。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM t_project
            WHERE id = #{id}
            """)
    // 【注解】@Param("id")（MyBatis 参数命名注解）：显式命名主键形参为 `"id"`，避免依赖编译器 `-parameters` 开关。
    Optional<ProjectEntity> findById(@Param("id") Long id);

    /**
     * 【作用与原理】按 URL 唯一标识 {@code slug} 查询项目详情，供前端详情页 {@code /projects/:slug} 调用。
     */
    // 【注解】@Select（MyBatis 查询注解）：使用预编译参数 `#{slug}` 查询单条项目详情，杜绝 SQL 注入。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM t_project
            WHERE slug = #{slug}
            """)
    // 【注解】@Param("slug")（MyBatis 参数命名注解）：把路径参数命名为 `"slug"` 传给 SQL 中的 `#{slug}`。
    Optional<ProjectEntity> findBySlug(@Param("slug") String slug);

    /**
     * 【作用与原理】用标准 ANSI SQL 的 {@code CASE WHEN COUNT(*) > 0} 检查 {@code slug} 是否已存在，
     * 同时兼容 PostgreSQL 17 和 H2，而且只返回单个布尔值，不需要传输大段正文内容。
     */
    // 【注解】@Select（MyBatis 查询注解）：执行轻量查重查询，供新增和修改 `slug` 时提前发现重复冲突。
    @Select("""
            SELECT CASE WHEN COUNT(*) > 0 THEN TRUE ELSE FALSE END
            FROM t_project
            WHERE slug = #{slug}
            """)
    // 【注解】@Param("slug")（MyBatis 参数命名注解）：把待查重标识命名为 `"slug"` 传入预编译占位符。
    boolean existsBySlug(@Param("slug") String slug);

    /**
     * 【作用与原理】不区分大小写同时匹配标题、简介和技术栈标签，逻辑与 JPA 版 {@code ProjectRepository#searchByKeyword} 完全一致。
     * 【避坑提醒】这里用标准 SQL 函数 {@code CONCAT('%', #{kw}, '%')} 配合 {@code #{kw}} 预编译占位符拼出模糊模式，
     * 绝对不能写成 {@code LIKE '%${kw}%'}，因为 {@code ${}} 会直接把用户输入拼进 SQL 导致严重 SQL 注入漏洞。
     */
    // 【注解】@Select（MyBatis 查询注解）：用 `LOWER`、`COALESCE` 和 `CONCAT` 实现兼容 PostgreSQL 与 H2 的大小写不敏感模糊搜索。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM t_project
            WHERE LOWER(title) LIKE LOWER(CONCAT('%', #{kw}, '%'))
               OR LOWER(summary) LIKE LOWER(CONCAT('%', #{kw}, '%'))
               OR LOWER(COALESCE(tech_stack_csv, '')) LIKE LOWER(CONCAT('%', #{kw}, '%'))
            ORDER BY display_order ASC, id ASC
            """)
    // 【注解】@Param("kw")（MyBatis 参数命名注解）：将搜索关键词命名为 `"kw"`，供上方 3 个 `LIKE` 条件中的 `#{kw}` 复用。
    List<ProjectEntity> searchByKeyword(@Param("kw") String keyword);

    // =========================================================================
    // 【分区】二、项目新增（自增主键回填）、手写 CAS 乐观锁更新与删除
    // =========================================================================

    /**
     * 【作用与原理】向 {@code t_project} 插入新项目记录，写入初始创建时间和初始版本号 {@code 0}，并自动把自增主键回填到 {@code entity.id}。
     */
    // 【注解】@Insert（MyBatis 插入注解）：声明插入全部项目字段的预编译 SQL，返回受影响行数。
    @Insert("""
            INSERT INTO t_project (
                slug, title, subtitle, category, summary, content, cover_url,
                tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            ) VALUES (
                #{slug}, #{title}, #{subtitle}, #{category}, #{summary}, #{content}, #{coverUrl},
                #{techStackCsv}, #{repoUrl}, #{demoUrl}, #{highlight}, #{displayOrder}, #{createdAt}, #{version}
            )
            """)
    // 【注解】@Options（MyBatis 执行选项注解）：开启 JDBC 自增主键回填（`useGeneratedKeys = true`），把数据库新生成的 `id` 写入 `entity.id`。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(ProjectEntity entity);

    /**
     * 【作用与原理】手写 CAS（Compare-And-Swap）SQL 乐观锁更新：只有在数据库里同时满足 {@code id = #{id}} 且 {@code version = #{version}}
     * 时才写入新字段，并在同一条原子 SQL 中把 {@code version} 加 1。
     * 返回 {@code 1} 表示版本一致且更新成功；返回 {@code 0} 表示期间已有其他并发请求改过该记录（或记录已不存在），
     * 调用方 {@code ResumeMybatisService} 收到 {@code 0} 后必须立刻抛出 409 乐观锁冲突异常。
     */
    // 【注解】@Update（MyBatis 更新注解）：手写带 `WHERE id = #{id} AND version = #{version}` 条件的乐观锁更新语句，与 JPA `@Version` 形成直接对照。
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
     * 【作用与原理】按主键直接删除单条项目记录，返回实际删除的行数；若为 {@code 0} 说明记录不存在，由 Service 层抛出 404 异常。
     */
    // 【注解】@Delete（MyBatis 删除注解）：直接发一条 `DELETE` 语句并根据受影响行数判断是否存在，比先查再删少一次数据库往返。
    @Delete("DELETE FROM t_project WHERE id = #{id}")
    // 【注解】@Param("id")（MyBatis 参数命名注解）：将待删除的主键参数命名为 `"id"` 传给 `#{id}`。
    int deleteById(@Param("id") Long id);

    // =========================================================================
    // 【分区】三、项目数量统计（供 /api/v1/resume/analytics 汇总使用）
    // =========================================================================

    /**
     * 【作用与原理】统计 {@code t_project} 表中的项目作品总数。
     */
    // 【注解】@Select（MyBatis 查询注解）：执行 `COUNT(*)` 统计全部项目数量。
    @Select("SELECT COUNT(*) FROM t_project")
    long countAll();

    /**
     * 【作用与原理】统计标记为精选高亮（{@code highlight = TRUE}）的项目数量，对应 JPA 版的 {@code countByHighlightTrue()}。
     */
    // 【注解】@Select（MyBatis 查询注解）：按布尔条件统计精选项目数，兼容 PostgreSQL 与 H2。
    @Select("SELECT COUNT(*) FROM t_project WHERE highlight = TRUE")
    long countByHighlightTrue();
}
