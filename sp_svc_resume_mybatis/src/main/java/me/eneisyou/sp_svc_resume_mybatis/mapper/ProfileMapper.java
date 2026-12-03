package me.eneisyou.sp_svc_resume_mybatis.mapper;

import me.eneisyou.sp_svc_resume_mybatis.entity.ProfileEntity;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Optional;

/**
 * 【L1 文件定位】个人档案 MyBatis 4.0.1 数据访问 Mapper 接口（负责 {@code t_profile} 表显式 SQL 读写）
 * <p>
 * - 核心职责：通过清晰直观的标准 SQL 完成站主个人档案的查询、首次插入（自动回填自增主键）以及按主键更新。
 * - 控制变量对照：对比 {@code sp_svc_resume_jpa} 中只需写一个方法名 {@code findFirstByOrderByIdAsc()} 就能自动生成 SQL 的
 *   {@code ProfileRepository}，MyBatis 需要显式写出每条 {@code SELECT}、{@code INSERT} 与 {@code UPDATE}，换来的是对发出的每一句 SQL
 *   都有 100% 透明的掌控力，没有任何隐藏的脏检查或意外语句。
 * - 上下游引用：依赖 {@code application.yaml} 中开启的 {@code mybatis.configuration.map-underscore-to-camel-case: true}
 *   自动把数据库蛇形列映射到 {@link ProfileEntity} 驼峰字段；由 {@code ResumeMybatisService} 直接调用。
 */
// 【注解】@Mapper：MyBatis Spring Boot 4 核心标识注解，通知框架在启动阶段扫描本接口并生成动态代理对象注册进 Spring 容器，比在主类全局加 @MapperScan 更精准且更适配 AOT 静态编译。
@Mapper
public interface ProfileMapper {

    // =========================================================================
    // 【L2 显式 SQL 查询与写入操作（全预编译 #{...} 参数杜绝 SQL 注入）】
    // =========================================================================

    /**
     * 【作用】按主键从小到大取出第一条个人档案记录，查不到时由 MyBatis 直接返回 {@code Optional.empty()} 避免空指针风险。
     */
    // 【注解】@Select：声明本方法执行的标准 SQL 查询语句，MyBatis 会自动将结果集里的 full_name、github_url 等蛇形列填充到 ProfileEntity 对应的驼峰属性中。
    @Select("""
            SELECT id, full_name, headline, bio, location, email,
                   github_url, avatar_model_url, open_to_work, updated_at
            FROM t_profile
            ORDER BY id ASC
            LIMIT 1
            """)
    Optional<ProfileEntity> findFirstOrdered();

    /**
     * 【作用】当档案表尚为空时首次插入个人名片，并由 JDBC 自动回填数据库生成的自增主键到入参 {@code entity.id}。
     */
    // 【注解】@Insert：声明向 t_profile 表写入新记录的预编译 SQL 语句，全部使用 #{属性名} 占位符由 JDBC PreparedStatement 安全传参。
    @Insert("""
            INSERT INTO t_profile (
                full_name, headline, bio, location, email,
                github_url, avatar_model_url, open_to_work, updated_at
            ) VALUES (
                #{fullName}, #{headline}, #{bio}, #{location}, #{email},
                #{githubUrl}, #{avatarModelUrl}, #{openToWork}, #{updatedAt}
            )
            """)
    // 【注解】@Options：开启 JDBC 自增主键回填开关（useGeneratedKeys = true），告诉 MyBatis 插入完成后把数据库刚生成的 id 列值写回到入参对象的 id 属性中。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(ProfileEntity entity);

    /**
     * 【作用】根据主键精准更新已有的个人档案字段，返回受影响的行数（正常更新成功返回 1）。
     */
    // 【注解】@Update：声明按主键更新 t_profile 全部名片字段的定向 SQL 语句，比 ORM 脏检查模式更直观可控，执行完直接返回受影响行数。
    @Update("""
            UPDATE t_profile
            SET full_name = #{fullName},
                headline = #{headline},
                bio = #{bio},
                location = #{location},
                email = #{email},
                github_url = #{githubUrl},
                avatar_model_url = #{avatarModelUrl},
                open_to_work = #{openToWork},
                updated_at = #{updatedAt}
            WHERE id = #{id}
            """)
    int updateById(ProfileEntity entity);
}
