package me.eneisyou.sp_svc_resume_mybatis.mapper;

import me.eneisyou.sp_svc_resume_mybatis.entity.ExperienceEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Optional;

/**
 * 【文件定位】履历时间线 MyBatis 4.0.1 数据访问接口（sp_svc_resume_mybatis/.../mapper/ExperienceMapper.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 数据访问（Mapper）层（操作表 {@code t_experience}）。
 * - 【作用与原理】
 *   通过显式标准 SQL 按排序权重和主键升序查询履历节点，并提供按主键查询、新增和删除功能。
 * - 【依赖来源】
 *   本接口本身没有手写实现类。应用启动时，{@code mybatis-spring-boot-starter} 的自动配置扫描主包下所有带 {@code @Mapper} 的接口，
 *   通过 {@code MapperFactoryBean} 为本接口生成 JDK 动态代理对象并注册为 Spring Bean（底层由 {@code SqlSessionTemplate} 统一执行 SQL 并参与 Spring 事务），
 *   随后通过构造器自动注入到 {@code ResumeMybatisService} 中使用。
 * - 【调用链路】
 *   {@code ResumeController#getBundle} -> {@code ResumeCacheManager#loadBundle} -> {@code ResumeMybatisService#loadFullBundleFromDb}
 *   -> 本接口 {@link #findAllOrdered()} -> JDBC 查询 {@code t_experience} -> 映射为 {@link ExperienceEntity} 列表。
 * - 【对比学习】
 *   对应 {@code sp_svc_resume_jpa} 中的 {@code ExperienceRepository}，两者的排序条件均为 {@code display_order ASC, id ASC}，
 *   保证首屏接口 {@code GET /api/v1/resume/bundle} 返回的时间线顺序完全一致。
 */
// 【注解】@Mapper（MyBatis 核心注解）：标记本接口需要由 MyBatis 自动配置通过 `MapperFactoryBean` 创建 JDK 动态代理 Bean 并注册进 Spring 容器。
// 【规则级别】[框架强制] 在未使用全局 `@MapperScan` 时，每个 Mapper 接口都必须贴上 `@Mapper`，否则无法被注入到 Service。
@Mapper
public interface ExperienceMapper {

    // =========================================================================
    // 【分区】履历时间线有序查询与基础增删 SQL
    // =========================================================================

    /**
     * 【作用与原理】先按 {@code display_order} 升序、再按主键 {@code id} 升序查询全部履历节点，确保相同权重记录的返回顺序稳定。
     */
    // 【注解】@Select（MyBatis 查询注解）：声明直接执行的 SQL 查询语句；蛇形列名会依靠 `application.yaml` 的驼峰配置自动填入 `ExperienceEntity` 对应字段。
    @Select("""
            SELECT id, period, organization, role, icon,
                   highlights_csv, camera_preset, display_order
            FROM t_experience
            ORDER BY display_order ASC, id ASC
            """)
    List<ExperienceEntity> findAllOrdered();

    /**
     * 【作用与原理】按主键查询单条履历记录，查不到时 MyBatis 直接返回 {@code Optional.empty()}，避免调用方手动判空。
     * 【避坑提醒】SQL 中使用 {@code #{id}} 会编译为 JDBC {@code PreparedStatement} 的 {@code ?} 参数占位符，能彻底防范 SQL 注入；
     * 严禁改写成直接字符串拼接的 {@code ${id}}。
     */
    // 【注解】@Select（MyBatis 查询注解）：按主键查询单条记录，支持直接返回 `Optional<ExperienceEntity>`。
    @Select("""
            SELECT id, period, organization, role, icon,
                   highlights_csv, camera_preset, display_order
            FROM t_experience
            WHERE id = #{id}
            """)
    // 【注解】@Param("id")（MyBatis 参数命名注解）：明确指定参数名称为 `"id"`，供 SQL 中的 `#{id}` 准确匹配；
    //   虽然根构建脚本已开启 `-parameters` 保留源码形参名，但显式写 `@Param` 可以防止后续改形参名或换编译配置时出错。
    Optional<ExperienceEntity> findById(@Param("id") Long id);

    /**
     * 【作用与原理】向 {@code t_experience} 插入一条新履历，并把数据库生成的自增主键自动写回到入参 {@code entity.id}。
     * 【避坑提醒】开启 {@code useGeneratedKeys = true} 后，MyBatis 会通过反射调用入参的 {@code setId(Long)} 方法回填主键，
     * 因此入参必须是普通可变实体类，不能是不可变的 Java {@code record}。
     */
    // 【注解】@Insert（MyBatis 插入注解）：声明插入语句，全部字段使用 `#{属性名}` 预编译传参，返回数据库受影响的行数。
    @Insert("""
            INSERT INTO t_experience (
                period, organization, role, icon, highlights_csv, camera_preset, display_order
            ) VALUES (
                #{period}, #{organization}, #{role}, #{icon}, #{highlightsCsv}, #{cameraPreset}, #{displayOrder}
            )
            """)
    // 【注解】@Options（MyBatis 执行选项注解）：开启 JDBC 自增主键回填（`useGeneratedKeys = true`），
    //   插入成功后自动把数据库 `id` 列生成的值写入入参对象的 `id` 属性。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(ExperienceEntity entity);

    /**
     * 【作用与原理】按主键删除单条履历记录，返回实际删除的行数，方便调用方判断目标是否存在。
     */
    // 【注解】@Delete（MyBatis 删除注解）：声明按主键删除单条记录的预编译 SQL 语句。
    @Delete("DELETE FROM t_experience WHERE id = #{id}")
    // 【注解】@Param("id")（MyBatis 参数命名注解）：将待删除的主键命名为 `"id"`，对应 SQL 中的 `#{id}`。
    int deleteById(@Param("id") Long id);
}
