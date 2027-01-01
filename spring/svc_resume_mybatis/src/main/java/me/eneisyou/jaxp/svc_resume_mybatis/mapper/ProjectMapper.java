// 声明本接口所属包路径，位于纯 MyBatis 简历业务模块的数据访问（Mapper）包下
package me.eneisyou.jaxp.svc_resume_mybatis.mapper;

// 引入项目作品实体类（同模块 entity/ProjectEntity.java），作为查询结果映射目标与写操作入参
import me.eneisyou.jaxp.svc_resume_mybatis.entity.ProjectEntity;
// 引入 MyBatis 删除 SQL 注解
import org.apache.ibatis.annotations.Delete;
// 引入 MyBatis 插入 SQL 注解
import org.apache.ibatis.annotations.Insert;
// 引入 MyBatis 接口标记注解，通知 mybatis-spring-boot-starter 生成动态代理 Bean
import org.apache.ibatis.annotations.Mapper;
// 引入 MyBatis 语句执行选项注解（用于开启自增主键回填）
import org.apache.ibatis.annotations.Options;
// 引入 MyBatis 形参显式命名注解，把形参与 SQL 中的 #{...} 占位符精准绑定
import org.apache.ibatis.annotations.Param;
// 引入 MyBatis 查询 SQL 注解
import org.apache.ibatis.annotations.Select;
// 引入 MyBatis 更新 SQL 注解
import org.apache.ibatis.annotations.Update;

// 引入 JDK List 集合，承载有序列表与模糊搜索结果
import java.util.List;
// 引入 JDK Optional，承载按主键或 slug 查询可能不存在的单条记录结果
import java.util.Optional;

/**
 * 【文件定位】精选项目作品 MyBatis 4.0.1 数据访问接口（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/ProjectMapper.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据访问（Mapper）层（操作表 {@code resume.t_project}）。
 * - 【作用与原理】
 *   承担表 {@code resume.t_project} 的全部数据库操作：有序列表查询、按主键/唯一标识 {@code slug} 查询、轻量查重、
 *   大小写不敏感关键词模糊搜索、自增主键回填插入、手写 CAS 乐观锁更新、按主键删除以及总数/精选数统计。
 * - 【依赖来源】
 *   本接口无手写实现类：启动时由 {@code mybatis-spring-boot-starter} 扫描 {@code @Mapper} 并通过 {@code MapperFactoryBean}
 *   注册为 JDK 动态代理 Bean；主要调用方为 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java}
 *   以及单元测试 {@code spring/svc_resume_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_mybatis/ResumeMybatisServiceTest.java}。
 * - 【对比学习】手写 CAS SQL 乐观锁 vs JPA {@code @Version} 自动乐观锁：
 *   - 在对照组 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProjectEntity.java} 中，只在 {@code version} 字段标注 {@code @Version}，
 *     Hibernate 在刷库时自动附加版本号条件并在冲突时抛出 {@code ObjectOptimisticLockingFailureException}；
 *   - 在本接口 [#updateWithOptimisticLock(ProjectEntity)] 中，乐观锁逻辑完全透明地写在 SQL 里：
 *     <code>UPDATE resume.t_project SET ..., version = version + 1 WHERE id = #{id} AND version = #{version}</code>。
 *     单条 {@code UPDATE} 在数据库行锁保护下具备 Compare-And-Swap 原子性：两个并发请求同时携带旧版本 {@code 0} 更新同一记录时，
 *     先到者将版本改为 {@code 1} 并返回受影响行数 {@code 1}，后到者因 {@code version = 0} 不再匹配而返回 {@code 0}，
 *     {@code ResumeMybatisService#updateProject} 收到 {@code 0} 后立即抛出 HTTP 409 乐观锁冲突异常，防止后写入静默覆盖先写入。
 */
// 【注解】@Mapper（来自 MyBatis）：
//   1. 作用与效果：由 `mybatis-spring-boot-starter` 在启动时创建 JDK 动态代理 Bean 并注册进 Spring 容器。
//   2. 等效替代：在启动类或配置类上声明 `@MapperScan("me.eneisyou.jaxp.svc_resume_mybatis.mapper")`；逐接口标注更利于模块化与 GraalVM AOT。
@Mapper
public interface ProjectMapper {

    // =========================================================================
    // 【分区】一、项目列表查询、唯一标识检索、查重预检与关键词模糊搜索
    // =========================================================================

    /**
     * 【作用与原理】按 {@code display_order} 升序、主键 {@code id} 升序查询全部项目（可利用 {@code idx_project_display_order} 索引保持有序输出）。
     *
     * @return 按展示顺序排列的 {@link ProjectEntity} 列表（定义于同模块 {@code entity/ProjectEntity.java}）
     */
    // 【注解】@Select（来自 MyBatis）：查询 `resume.t_project` 全部 15 列（含乐观锁 `version`），依赖全局驼峰开关自动映射到 `ProjectEntity`；
    //   等效替代为 XML Mapper 中的 `<select id="findAllOrdered">`。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM resume.t_project
            ORDER BY display_order ASC, id ASC
            """)
    List<ProjectEntity> findAllOrdered();

    /**
     * 【作用与原理】按主键精准查询单条项目记录（包含当前最新版本号 {@code version}），供更新前存在性检查与默认期望版本号读取使用。
     *
     * @param id 待查询项目的主键，对应列 {@code resume.t_project.id}（由 {@code ResumeMybatisService#getProjectEntityById} 或 {@code updateProject} 传入）
     * @return 命中时返回包含 {@link ProjectEntity} 的 {@code Optional}，不存在时返回 {@code Optional.empty()}
     */
    // 【注解】@Select（来自 MyBatis）：执行按主键查询的预编译 SQL 并自动包装为 `Optional<ProjectEntity>`；等效替代为 XML `<select id="findById">`。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM resume.t_project
            WHERE id = #{id}
            """)
    Optional<ProjectEntity> findById(
            // 待查询项目主键（对应列 `resume.t_project.id`，类型为 JDK Long，源自 HTTP 路径变量 `{id}` 或测试断言传入）
            // 【注解】@Param("id")（来自 MyBatis）：显式将形参绑定为 `"id"` 供 SQL `#{id}` 引用；等效替代依赖 `-parameters` 隐式形参名。
            @Param("id") Long id
    );

    /**
     * 【作用与原理】按 URL 唯一标识 {@code slug} 查询项目详情，供外部详情接口 <code>GET /api/v1/resume/projects/{slug}</code> 调用。
     *
     * @param slug 项目 URL 唯一标识，对应列 {@code resume.t_project.slug}（源自 {@code ResumeController#getProjectBySlug} 的 {@code @PathVariable String slug}）
     * @return 命中时返回包含 {@link ProjectEntity} 的 {@code Optional}，未找到时返回 {@code Optional.empty()}
     */
    // 【注解】@Select（来自 MyBatis）：使用预编译占位符 `#{slug}` 防止 SQL 注入；等效替代为 XML `<select id="findBySlug">`。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM resume.t_project
            WHERE slug = #{slug}
            """)
    Optional<ProjectEntity> findBySlug(
            // 项目 URL 唯一标识（对应列 `resume.t_project.slug`，类型为 JDK String，源自 HTTP 路径参数 `/projects/{slug}`）
            // 【注解】@Param("slug")（来自 MyBatis）：将形参显式绑定为 `"slug"` 供 SQL `#{slug}` 引用。
            @Param("slug") String slug
    );

    /**
     * 【作用与原理】使用标准 ANSI SQL {@code CASE WHEN COUNT(*) > 0 THEN TRUE ELSE FALSE END} 检查指定 {@code slug} 是否已存在；
     * 只返回单个布尔值，不加载大段 {@code content} 正文，且同时兼容 PostgreSQL 17 和 H2（PostgreSQL 模式）。
     *
     * @param slug 待查重的项目唯一标识，来源于 {@code UpsertProjectRequest#slug}（{@code spring/svc_resume_mybatis/.../dto/UpsertProjectRequest.java}）
     * @return 已存在返回 {@code true}，未被占用返回 {@code false}
     */
    // 【注解】@Select（来自 MyBatis）：执行轻量计数查重查询，供 `ResumeMybatisService#createProject` 与 `updateProject` 在写入前校验 `slug` 唯一性；
    //   等效替代为 XML `<select id="existsBySlug">`。
    @Select("""
            SELECT CASE WHEN COUNT(*) > 0 THEN TRUE ELSE FALSE END
            FROM resume.t_project
            WHERE slug = #{slug}
            """)
    boolean existsBySlug(
            // 待查重的项目唯一标识（对应列 `resume.t_project.slug`，源自 `UpsertProjectRequest.java` 的 `slug` 字段）
            // 【注解】@Param("slug")（来自 MyBatis）：显式绑定为 `"slug"` 供预编译占位符 `#{slug}` 使用。
            @Param("slug") String slug
    );

    /**
     * 【作用与原理】不区分大小写同时检索标题、简介和技术栈标签，语义与 JPA 版 {@code ProjectRepository#searchByKeyword} 保持完全一致。
     * 【避坑提醒】模糊匹配必须写成 <code>CONCAT('%', #{kw}, '%')</code> 走预编译参数，严禁写成 <code>LIKE '%${kw}%'</code>，否则会引入 SQL 注入漏洞。
     *
     * @param keyword 待搜索的关键词字符串（不区分大小写，由调用方或单元测试传入）
     * @return 命中的 {@link ProjectEntity} 有序列表（按 {@code display_order ASC, id ASC} 排序）
     */
    // 【注解】@Select（来自 MyBatis）：使用标准 SQL `LOWER`、`COALESCE`（把空值转空串防 NULL 比较）与 `CONCAT` 兼容 PostgreSQL 17 和 H2；
    //   等效替代为 XML `<select id="searchByKeyword">`。
    @Select("""
            SELECT id, slug, title, subtitle, category, summary, content, cover_url,
                   tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            FROM resume.t_project
            WHERE LOWER(title) LIKE LOWER(CONCAT('%', #{kw}, '%'))
               OR LOWER(summary) LIKE LOWER(CONCAT('%', #{kw}, '%'))
               OR LOWER(COALESCE(tech_stack_csv, '')) LIKE LOWER(CONCAT('%', #{kw}, '%'))
            ORDER BY display_order ASC, id ASC
            """)
    List<ProjectEntity> searchByKeyword(
            // 待匹配的模糊搜索关键词（类型为 JDK String，由调用方或 `ResumeMybatisServiceTest.java` 传入）
            // 【注解】@Param("kw")（来自 MyBatis）：将形参显式命名为短名 `"kw"`，供上方 3 个 `LIKE` 条件中的 `#{kw}` 复用。
            @Param("kw") String keyword
    );

    // =========================================================================
    // 【分区】二、项目新增（自增主键回填）、手写 CAS 乐观锁更新与按主键删除
    // =========================================================================

    /**
     * 【作用与原理】向 {@code resume.t_project} 插入新项目（含初始创建时间 {@code createdAt} 和初始版本号 {@code 0}），
     * 并通过 JDBC 自增键回填机制把数据库生成的主键自动写入入参 {@code entity.id}。
     *
     * @param entity 待插入的项目实体对象（定义于同模块 {@code entity/ProjectEntity.java}），由 {@code ResumeMybatisService#createProject} 构建传入
     * @return 数据库受影响的行数（正常插入成功返回 {@code 1}）
     */
    // 【注解】@Insert（来自 MyBatis）：声明插入全字段的预编译 SQL；等效替代为 XML `<insert id="insert">`。
    @Insert("""
            INSERT INTO resume.t_project (
                slug, title, subtitle, category, summary, content, cover_url,
                tech_stack_csv, repo_url, demo_url, highlight, display_order, created_at, version
            ) VALUES (
                #{slug}, #{title}, #{subtitle}, #{category}, #{summary}, #{content}, #{coverUrl},
                #{techStackCsv}, #{repoUrl}, #{demoUrl}, #{highlight}, #{displayOrder}, #{createdAt}, #{version}
            )
            """)
    // 【注解】@Options（来自 MyBatis）：开启 `useGeneratedKeys = true`，插入完成后把数据库生成的 `id` 列值回填到 `entity.id`；
    //   等效替代为 XML `<insert>` 标签上的同名属性。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(
            // 待插入的项目可变实体对象，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/ProjectEntity.java`，
            // 由 `ResumeMybatisService#createProject` 调用 `buildProjectEntity` 创建
            ProjectEntity entity
    );

    /**
     * 【作用与原理】手写 CAS（Compare-And-Swap）乐观锁更新：仅当数据库行同时满足 <code>id = #{id}</code> 且 <code>version = #{version}</code> 时才写入新值，
     * 并在同一条原子 {@code UPDATE} 语句里把 {@code version} 递增 1。
     * 返回 {@code 1} 表示版本匹配并更新成功；返回 {@code 0} 表示期间已被其他并发请求修改（或记录已删除），
     * {@code ResumeMybatisService#updateProject} 收到 {@code 0} 后立即抛出 HTTP 409 乐观锁冲突异常。
     *
     * @param entity 包含目标主键 {@code id}、最新业务字段以及期望比对版本号 {@code version} 的实体对象（定义于同模块 {@code entity/ProjectEntity.java}）
     * @return 数据库受影响的行数（版本匹配成功返回 {@code 1}，并发冲突或不存在返回 {@code 0}）
     */
    // 【注解】@Update（来自 MyBatis）：手写显式带 `AND version = #{version}` 与 `version = version + 1` 的原子更新 SQL，
    //   与对照组 `svc_resume_jpa` 的 Hibernate `@Version` 自动乐观锁形成直接对照；等效替代为 XML `<update id="updateWithOptimisticLock">`。
    @Update("""
            UPDATE resume.t_project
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
    int updateWithOptimisticLock(
            // 包含主键 `id`、新字段值和期望匹配版本号 `version` 的项目实体，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/ProjectEntity.java`，
            // 由 `ResumeMybatisService#updateProject` 组装传入
            ProjectEntity entity
    );

    /**
     * 【作用与原理】按主键直接执行 {@code DELETE} 并根据受影响行数判断目标是否存在，比“先 {@code SELECT} 再 {@code DELETE}”少一次数据库往返。
     *
     * @param id 待删除项目的主键，对应列 {@code resume.t_project.id}（源自 {@code ResumeController#deleteProject} 或 {@code ResumeModuleApi#deleteProject}）
     * @return 实际删除的行数（成功返回 {@code 1}，记录不存在返回 {@code 0}）
     */
    // 【注解】@Delete（来自 MyBatis）：执行按主键删除的预编译 SQL；等效替代为 XML `<delete id="deleteById">`。
    @Delete("DELETE FROM resume.t_project WHERE id = #{id}")
    int deleteById(
            // 待删除项目主键（对应列 `resume.t_project.id`，类型为 JDK Long，由 `ResumeMybatisService#deleteProject` 传入）
            // 【注解】@Param("id")（来自 MyBatis）：显式绑定为 `"id"` 供 SQL `#{id}` 使用。
            @Param("id") Long id
    );

    // =========================================================================
    // 【分区】三、项目数量统计（供 GET /api/v1/resume/analytics 汇总统计报表使用）
    // =========================================================================

    /**
     * 【作用与原理】统计 {@code resume.t_project} 表中的项目作品总条数。
     *
     * @return 项目总条数
     */
    // 【注解】@Select（来自 MyBatis）：执行 `COUNT(*)` 聚合查询返回 `long`；等效替代为 XML `<select id="countAll">`。
    @Select("SELECT COUNT(*) FROM resume.t_project")
    long countAll();

    /**
     * 【作用与原理】统计 {@code highlight = TRUE} 的精选高亮项目条数，与 JPA 对照组 {@code ProjectRepository#countByHighlightTrue} 完全等价。
     *
     * @return 精选高亮项目条数
     */
    // 【注解】@Select（来自 MyBatis）：使用标准布尔字面量 `TRUE`，同时兼容 PostgreSQL 17 和 H2；等效替代为 XML `<select id="countByHighlightTrue">`。
    @Select("SELECT COUNT(*) FROM resume.t_project WHERE highlight = TRUE")
    long countByHighlightTrue();
}
