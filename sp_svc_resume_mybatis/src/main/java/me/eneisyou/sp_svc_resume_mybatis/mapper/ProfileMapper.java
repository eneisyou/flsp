package me.eneisyou.sp_svc_resume_mybatis.mapper;

import me.eneisyou.sp_svc_resume_mybatis.entity.ProfileEntity;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Optional;

/**
 * 【文件定位】个人档案 MyBatis 4.0.1 数据访问接口（sp_svc_resume_mybatis/.../mapper/ProfileMapper.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 数据访问（Mapper）层（操作表 {@code t_profile}）。
 * - 【作用与原理】
 *   通过显式 SQL 完成个人档案的首条读取、首次插入（自动回填自增主键）以及按主键定向更新。
 * - 【依赖来源】
 *   应用启动时，{@code mybatis-spring-boot-starter} 发现本接口上的 {@code @Mapper} 注解，通过 {@code MapperFactoryBean}
 *   为它创建 JDK 动态代理 Bean 并交给 Spring 容器，随后经构造器注入到 {@code ResumeMybatisService} 中调用；
 *   结果集映射依赖 {@code application.yaml} 中开启的 {@code map-underscore-to-camel-case: true}。
 * - 【对比学习】
 *   在 {@code sp_svc_resume_jpa} 中，{@code ProfileRepository} 只需要声明方法名 {@code findFirstByOrderByIdAsc()} 即可由框架自动生成 SQL；
 *   而在 MyBatis 中需要手写每条 {@code SELECT}、{@code INSERT}、{@code UPDATE}，代码略多一点，但发往数据库的每一条 SQL 都完全透明可控，
 *   不会出现隐藏的脏检查或意外查询。
 */
// 【注解】@Mapper（MyBatis 核心注解）：通知 MyBatis Spring Boot 4 启动器在启动期通过 `MapperFactoryBean`
//   为本接口生成 JDK 动态代理 Bean 并注册进 Spring 容器，比在启动类上全局贴 `@MapperScan` 更精准且更利于 AOT 编译。
@Mapper
public interface ProfileMapper {

    // =========================================================================
    // 【分区】个人档案查询、新增与定向更新 SQL（全部使用 #{...} 预编译参数防注入）
    // =========================================================================

    /**
     * 【作用与原理】按主键升序取出第一条个人档案记录；表为空时 MyBatis 直接返回 {@code Optional.empty()}。
     */
    // 【注解】@Select（MyBatis 查询注解）：声明读取第一条档案的 SQL，`full_name`、`github_url` 等蛇形列自动填入 `ProfileEntity` 的驼峰属性。
    @Select("""
            SELECT id, full_name, headline, bio, location, email,
                   github_url, avatar_model_url, open_to_work, updated_at
            FROM t_profile
            ORDER BY id ASC
            LIMIT 1
            """)
    Optional<ProfileEntity> findFirstOrdered();

    /**
     * 【作用与原理】当 {@code t_profile} 尚无记录时插入第一条个人档案，并把数据库生成的自增主键写回到入参 {@code entity.id}。
     * 【避坑提醒】所有参数必须写成 {@code #{属性名}} 走 JDBC {@code PreparedStatement} 预编译传参，严禁使用字符串直接拼接的 {@code ${属性名}}。
     */
    // 【注解】@Insert（MyBatis 插入注解）：声明向 `t_profile` 插入新记录的预编译 SQL，返回受影响行数。
    @Insert("""
            INSERT INTO t_profile (
                full_name, headline, bio, location, email,
                github_url, avatar_model_url, open_to_work, updated_at
            ) VALUES (
                #{fullName}, #{headline}, #{bio}, #{location}, #{email},
                #{githubUrl}, #{avatarModelUrl}, #{openToWork}, #{updatedAt}
            )
            """)
    // 【注解】@Options（MyBatis 执行选项注解）：开启 `useGeneratedKeys = true`，在插入完成后把数据库自增生成的 `id` 列值回填到入参对象的 `id` 属性。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(ProfileEntity entity);

    /**
     * 【作用与原理】按主键直接更新已有的个人档案字段，并返回数据库受影响的行数（正常更新成功返回 1）。
     */
    // 【注解】@Update（MyBatis 更新注解）：声明按主键更新 `t_profile` 全部可编辑列的定向 SQL 语句。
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
