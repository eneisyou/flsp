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
 * 【L1 文件定位】履历时间线 MyBatis 4.0.1 数据访问 Mapper 接口（负责 {@code t_experience} 表显式 SQL 读写）
 * <p>
 * - 核心职责：通过标准 SQL 按展示权重与主键确定性升序读取全部履历节点，同时提供单条查询、新增与删除能力。
 * - 控制变量对照：对应 {@code sp_svc_resume_jpa} 中的 {@code ExperienceRepository}，两者的排序规则完全相同，
 *   确保首屏聚合接口 {@code GET /api/v1/resume/bundle} 返回的时间线顺序一模一样。
 * - 上下游引用：由 {@code ResumeMybatisService#getBundle} 调用，结果集自动映射到纯 POJO {@link ExperienceEntity}。
 */
// 【注解】@Mapper：标记本接口由 MyBatis 自动生成动态代理并注册到 Spring 容器，业务层可直接通过构造器注入调用。
@Mapper
public interface ExperienceMapper {

    // =========================================================================
    // 【L2 履历时间线有序查询与基础读写 SQL】
    // =========================================================================

    /**
     * 【作用】优先按 {@code display_order} 升序、再按主键 {@code id} 升序读取全部履历节点，防止相同权重记录顺序不稳定。
     */
    // 【注解】@Select：直接声明按展示权重和主键双重升序查询 t_experience 的标准 SQL，蛇形列名由全局驼峰配置自动对齐到 ExperienceEntity 属性。
    @Select("""
            SELECT id, period, organization, role, icon,
                   highlights_csv, camera_preset, display_order
            FROM t_experience
            ORDER BY display_order ASC, id ASC
            """)
    List<ExperienceEntity> findAllOrdered();

    /**
     * 【作用】按照主键查询单条履历记录，不存在时返回 {@code Optional.empty()}。
     */
    // 【注解】@Select：按主键查询单条履历记录，利用预编译占位符 #{id} 保障查询安全并支持 Optional 返回类型。
    @Select("""
            SELECT id, period, organization, role, icon,
                   highlights_csv, camera_preset, display_order
            FROM t_experience
            WHERE id = #{id}
            """)
    // 【注解】@Param：来自 MyBatis 的显式参数命名注解，把方法参数名明确指定为 "id" 供上方 SQL 中的 #{id} 准确引用。
    Optional<ExperienceEntity> findById(@Param("id") Long id);

    /**
     * 【作用】新增一条履历记录并自动将数据库生成的自增主键回填到入参对象中。
     */
    // 【注解】@Insert：声明向 t_experience 插入新履历节点的预编译 SQL 语句，返回受影响行数。
    @Insert("""
            INSERT INTO t_experience (
                period, organization, role, icon, highlights_csv, camera_preset, display_order
            ) VALUES (
                #{period}, #{organization}, #{role}, #{icon}, #{highlightsCsv}, #{cameraPreset}, #{displayOrder}
            )
            """)
    // 【注解】@Options：开启数据库自增主键回填机制，插入成功后自动把数据库生成的 id 填入入参对象的 id 属性。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(ExperienceEntity entity);

    /**
     * 【作用】按主键删除单条履历记录，返回受影响行数供调用方确认目标记录是否存在。
     */
    // 【注解】@Delete：声明按主键删除单条履历记录的预编译 SQL 语句，返回数据库实际删除的行数。
    @Delete("DELETE FROM t_experience WHERE id = #{id}")
    // 【注解】@Param：将待删除履历的主键参数显式命名为 "id" 供 SQL 占位符 #{id} 使用。
    int deleteById(@Param("id") Long id);
}
