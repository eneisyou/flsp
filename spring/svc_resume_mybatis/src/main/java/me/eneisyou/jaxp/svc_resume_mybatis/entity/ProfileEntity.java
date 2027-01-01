// 声明本类所属包路径，位于纯 MyBatis 简历业务模块的持久化实体（Entity）包下
package me.eneisyou.jaxp.svc_resume_mybatis.entity;

// 引入 Lombok 全参构造器生成注解，配合 @Builder 使用
import lombok.AllArgsConstructor;
// 引入 Lombok 建造者模式代码生成注解，方便按字段名组装实体
import lombok.Builder;
// 引入 Lombok 数据类组合注解，自动生成 getter / setter / equals / hashCode / toString
import lombok.Data;
// 引入 Lombok 无参构造器生成注解，供 MyBatis 结果集映射反射实例化
import lombok.NoArgsConstructor;

// 引入 JDK UTC 时间戳类型 Instant，对应数据库 TIMESTAMP 列
import java.time.Instant;

/**
 * 【文件定位】个人档案 MyBatis 持久化实体类（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/ProfileEntity.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据库持久化实体层（映射表 {@code resume.t_profile}）。
 * - 【作用与原理】
 *   映射 {@code resume.t_profile} 表的一行个人档案记录（表结构定义见 {@code spring/svc_resume_mybatis/src/main/resources/db/changelog/resume/001-init-resume-schema.yml}）。
 *   不带任何 JPA 注解；借助 {@code mybatis.configuration.map-underscore-to-camel-case: true}，
 *   MyBatis 会把 {@code full_name}、{@code github_url}、{@code avatar_model_url}、{@code open_to_work}、{@code updated_at} 等蛇形列名自动填入同名驼峰属性。
 * - 【调用链路】
 *   1. 数据访问：由 {@link me.eneisyou.jaxp.svc_resume_mybatis.mapper.ProfileMapper} 执行 {@code findFirstOrdered}、{@code insert}、{@code updateById}；
 *   2. 业务组装与转换：由 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java}
 *      从 {@code UpsertProfileRequest} 构建本类入库，并在读取后通过 {@code toProfileDto} 转为不可变的
 *      {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java} 中的 {@code ProfileDto}。
 * - 【对比学习】
 *   - 与 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ProfileEntity.java} 对比：
 *     纯 MyBatis 实体无 Hibernate 懒加载代理和持久化上下文脏检查，可安全使用 {@code @Data}；
 *   - 与请求 {@code UpsertProfileRequest}（Java {@code record}）对比：
 *     {@code ProfileMapper#insert} 声明了 {@code @Options(useGeneratedKeys = true, keyProperty = "id")}，
 *     插入完成后需要通过 {@code setId(Long)} 把数据库自增主键原地写回原对象，因此持久化实体必须为可变普通类而非 {@code record}。
 */
// 【注解】@Data（来自 Lombok）：
//   1. 作用与效果：编译期自动生成全部 10 个字段的 getter（布尔字段为 `isOpenToWork()`）、setter、`equals`、`hashCode` 与 `toString`。
//   2. 等效替代：`@Getter + @Setter + @ToString + @EqualsAndHashCode + @RequiredArgsConstructor` 或手工编写全部方法。
@Data
// 【注解】@Builder（来自 Lombok）：
//   1. 作用与效果：生成静态 `ProfileEntity.builder()` 链式构建入口，供 `ResumeMybatisService#updateProfile` 按字段名安全组装对象。
//   2. 等效替代：手工编写内部 Builder 类或通过无参构造器加连续 setter 赋值。
@Builder
// 【注解】@NoArgsConstructor（来自 Lombok）：
//   1. 作用与效果：生成无参构造器 `public ProfileEntity()`，供 MyBatis 解析 JDBC `ResultSet` 时先反射创建空实例再逐列赋值。
//   2. 等效替代：手工写出 `public ProfileEntity() {}`。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（来自 Lombok）：
//   1. 作用与效果：生成全参构造器供 `@Builder` 的 `build()` 方法一次性写入全部 10 个字段。
//   2. 等效替代：手工写出包含全部 10 个参数的构造器。
@AllArgsConstructor
public class ProfileEntity {

    // =========================================================================
    // 【分区】数据库表 resume.t_profile 对应字段（依赖全局蛇形转驼峰映射）
    // =========================================================================

    /**
     * 数据库自增主键，对应列 {@code resume.t_profile.id}（BIGINT AUTO_INCREMENT）；
     * 空表首次插入前为 {@code null}，执行 {@code ProfileMapper#insert} 后由 JDBC 自增键回填机制自动写入
     */
    private Long id;

    /**
     * 站主公开显示姓名，对应列 {@code resume.t_profile.full_name}（VARCHAR(64) NOT NULL）
     */
    private String fullName;

    /**
     * 一句话个人职业定位标题，对应列 {@code resume.t_profile.headline}（VARCHAR(200) NOT NULL）
     */
    private String headline;

    /**
     * 个人详细介绍正文，对应列 {@code resume.t_profile.bio}（TEXT NOT NULL）
     */
    private String bio;

    /**
     * 所在城市及办公模式（如 {@code "Tokyo / Remote"}），对应列 {@code resume.t_profile.location}（VARCHAR(80)）
     */
    private String location;

    /**
     * 公开联系电子邮箱，对应列 {@code resume.t_profile.email}（VARCHAR(120)）
     */
    private String email;

    /**
     * GitHub 开源主页地址，对应列 {@code resume.t_profile.github_url}（VARCHAR(255)）
     */
    private String githubUrl;

    /**
     * 前端 3D 舞台加载的人物形象模型地址，对应列 {@code resume.t_profile.avatar_model_url}（VARCHAR(255)）
     */
    private String avatarModelUrl;

    /**
     * 是否处于开放求职沟通状态，对应列 {@code resume.t_profile.open_to_work}（BOOLEAN NOT NULL）
     */
    private boolean openToWork;

    /**
     * 个人档案最近一次修改的 UTC 时间戳，对应列 {@code resume.t_profile.updated_at}（TIMESTAMP）；
     * MyBatis 4 内置 {@code InstantTypeHandler} 会自动完成 JDBC {@code Timestamp} 与 {@code java.time.Instant} 的双向转换
     */
    private Instant updatedAt;
}
