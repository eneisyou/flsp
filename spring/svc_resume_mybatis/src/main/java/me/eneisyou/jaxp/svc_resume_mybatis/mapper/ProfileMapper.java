// 声明本接口所属包路径，位于纯 MyBatis 简历业务模块的数据访问（Mapper）包下
package me.eneisyou.jaxp.svc_resume_mybatis.mapper;

// 引入个人档案实体类（同模块 entity/ProfileEntity.java），作为查询结果映射目标与插入/更新入参
import me.eneisyou.jaxp.svc_resume_mybatis.entity.ProfileEntity;
// 引入 MyBatis 插入 SQL 注解
import org.apache.ibatis.annotations.Insert;
// 引入 MyBatis 接口标记注解，通知 mybatis-spring-boot-starter 生成动态代理 Bean
import org.apache.ibatis.annotations.Mapper;
// 引入 MyBatis 语句执行选项注解（用于开启自增主键回填）
import org.apache.ibatis.annotations.Options;
// 引入 MyBatis 查询 SQL 注解
import org.apache.ibatis.annotations.Select;
// 引入 MyBatis 更新 SQL 注解
import org.apache.ibatis.annotations.Update;

// 引入 JDK Optional，承载空表时可能无档案记录的查询结果
import java.util.Optional;

/**
 * 【文件定位】个人档案 MyBatis 4.0.1 数据访问接口（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/ProfileMapper.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据访问（Mapper）层（操作表 {@code resume.t_profile}）。
 * - 【作用与原理】
 *   通过显式 SQL 完成个人档案的首条读取、空表首次插入（并自动回填自增主键）以及按主键定向更新。
 *   所有 SQL 均显式指定 {@code resume.t_profile} Schema 前缀，避免跨 Schema 误操作。
 * - 【依赖来源】
 *   本接口无手写实现类：启动时由 {@code mybatis-spring-boot-starter} 扫描 {@code @Mapper} 并经 {@code MapperFactoryBean}
 *   注册为 JDK 动态代理 Bean，随后由 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java}
 *   通过构造器自动注入调用；列名映射依赖 {@code mybatis.configuration.map-underscore-to-camel-case: true}。
 * - 【对比学习】
 *   在对照组 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/repository/ProfileRepository.java} 中，
 *   只需要声明派生方法名 {@code findFirstByOrderByIdAsc()} 并复用 {@code JpaRepository#save}，由 Hibernate 自动生成 {@code SELECT}/{@code INSERT}/{@code UPDATE}；
 *   在 MyBatis 中需要显式编写每条 SQL，并由 {@code ResumeMybatisService#updateProfile} 手动区分空表插入与已有记录更新，
 *   优点是发往数据库的每一条 SQL 都完全可控且无隐式脏检查。
 */
// 【注解】@Mapper（来自 MyBatis）：
//   1. 作用与效果：指示 MyBatis Spring Boot 4 自动配置为本接口生成动态代理 Bean 并注册进 Spring 容器。
//   2. 等效替代：在配置类或启动类上写 `@MapperScan("me.eneisyou.jaxp.svc_resume_mybatis.mapper")`；逐接口标注 `@Mapper` 更清晰且对 GraalVM AOT 更友好。
@Mapper
public interface ProfileMapper {

    // =========================================================================
    // 【分区】个人档案查询、空表首次插入与按主键定向更新 SQL（全部使用 #{...} 预编译参数）
    // =========================================================================

    /**
     * 【作用与原理】按主键升序读取 {@code resume.t_profile} 中的第一条个人档案记录；空表时直接返回 {@code Optional.empty()}。
     *
     * @return 命中时返回包含 {@link ProfileEntity} 的 {@code Optional}，表为空时返回 {@code Optional.empty()}
     */
    // 【注解】@Select（来自 MyBatis）：
    //   1. 作用与效果：执行 `SELECT ... FROM resume.t_profile ORDER BY id ASC LIMIT 1`，蛇形列名由全局驼峰开关自动映射到 `ProfileEntity`。
    //   2. 等效替代：XML Mapper 中的 `<select id="findFirstOrdered">` 配置。
    @Select("""
            SELECT id, full_name, headline, bio, location, email,
                   github_url, avatar_model_url, open_to_work, updated_at
            FROM resume.t_profile
            ORDER BY id ASC
            LIMIT 1
            """)
    Optional<ProfileEntity> findFirstOrdered();

    /**
     * 【作用与原理】当 {@code resume.t_profile} 尚无档案记录时插入第一条记录，并把数据库生成的自增主键回填到入参 {@code entity.id}。
     * 【避坑提醒】全部字段都使用 <code>#{属性名}</code> 走 JDBC {@code PreparedStatement} 预编译传参，严禁使用直接拼字符串的 <code>${属性名}</code>。
     *
     * @param entity 待插入的个人档案实体对象（定义于同模块 {@code entity/ProfileEntity.java}），插入完成后 {@code id} 会被自动回填
     * @return 数据库受影响的行数（正常插入成功返回 {@code 1}）
     */
    // 【注解】@Insert（来自 MyBatis）：声明向 `resume.t_profile` 插入全字段的预编译 SQL；等效替代为 XML 中的 `<insert id="insert">`。
    @Insert("""
            INSERT INTO resume.t_profile (
                full_name, headline, bio, location, email,
                github_url, avatar_model_url, open_to_work, updated_at
            ) VALUES (
                #{fullName}, #{headline}, #{bio}, #{location}, #{email},
                #{githubUrl}, #{avatarModelUrl}, #{openToWork}, #{updatedAt}
            )
            """)
    // 【注解】@Options（来自 MyBatis）：
    //   1. 作用与效果：开启 JDBC 自增键回填（`useGeneratedKeys = true`），插入成功后把数据库 `id` 列值自动写入入参对象的 `id` 属性。
    //   2. 等效替代：XML `<insert>` 标签上的同名属性，或数据库方言相关的 `@SelectKey`；`@Options` 跨 PostgreSQL 与 H2 通用。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(
            // 待插入的个人档案可变实体对象，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/ProfileEntity.java`，
            // 由 `ResumeMybatisService#updateProfile` 在空表分支构建传入
            ProfileEntity entity
    );

    /**
     * 【作用与原理】按主键 {@code id} 定向更新已存在的个人档案记录的全部可编辑列及最近修改时间 {@code updated_at}。
     *
     * @param entity 包含目标主键 {@code id} 和最新档案字段的实体对象（定义于同模块 {@code entity/ProfileEntity.java}）
     * @return 数据库受影响的行数（正常命中更新返回 {@code 1}，主键不存在返回 {@code 0}）
     */
    // 【注解】@Update（来自 MyBatis）：
    //   1. 作用与效果：执行按 `WHERE id = #{id}` 定位的预编译 `UPDATE` 语句并返回受影响行数。
    //   2. 等效替代：XML Mapper 中的 `<update id="updateById">` 配置。
    @Update("""
            UPDATE resume.t_profile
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
    int updateById(
            // 包含已有主键 `id` 与更新后全部档案字段的实体对象，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/ProfileEntity.java`，
            // 由 `ResumeMybatisService#updateProfile` 在已有记录分支构建传入
            ProfileEntity entity
    );
}
