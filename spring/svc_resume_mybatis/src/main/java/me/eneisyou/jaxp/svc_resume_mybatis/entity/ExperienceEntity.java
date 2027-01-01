// 声明本类所属包路径，位于纯 MyBatis 简历业务模块的持久化实体（Entity）包下
package me.eneisyou.jaxp.svc_resume_mybatis.entity;

// 引入 Lombok 全参构造器生成注解，配合 @Builder 使用
import lombok.AllArgsConstructor;
// 引入 Lombok 建造者模式代码生成注解，方便按字段名链式组装对象
import lombok.Builder;
// 引入 Lombok 数据类组合注解，一次性生成 getter / setter / equals / hashCode / toString
import lombok.Data;
// 引入 Lombok 无参构造器生成注解，供 MyBatis 反射实例化结果对象
import lombok.NoArgsConstructor;

/**
 * 【文件定位】履历时间线 MyBatis 持久化实体类（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/entity/ExperienceEntity.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据库持久化实体层（映射表 {@code resume.t_experience}）。
 * - 【作用与原理】
 *   本类是一个不依赖任何 JPA / Hibernate 注解的纯 Java 数据对象，用于映射 {@code resume.t_experience} 表的一行记录
 *   （表结构定义见 {@code spring/svc_resume_mybatis/src/main/resources/db/changelog/resume/001-init-resume-schema.yml}）。
 *   在运行期配置 {@code mybatis.configuration.map-underscore-to-camel-case: true}
 *   （配置位置见 {@code spring/app_mybatis/src/main/resources/application.yml} 与 {@code spring/svc_resume_mybatis/vmodel/d_put/resources/application-test.yml}）
 *   开启后，MyBatis 会自动把数据库的蛇形列名（{@code highlights_csv}、{@code camera_preset}、{@code display_order}）映射到本类对应的驼峰字段。
 * - 【调用链路】
 *   1. 数据查询与写入：由 {@link me.eneisyou.jaxp.svc_resume_mybatis.mapper.ExperienceMapper} 读写 {@code resume.t_experience} 表并返回或接收本类实例；
 *   2. 业务转换：由 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java} 的
 *      {@code toExperienceDto(ExperienceEntity)} 把竖线分隔的 {@code highlightsCsv} 拆分为 {@code List<String>}，转换成对外只读的
 *      {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java} 中的 {@code ExperienceDto}。
 * - 【对比学习】
 *   - 与 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/entity/ExperienceEntity.java} 对比：
 *     JPA 实体受 Hibernate 持久化上下文与懒加载代理管理，使用 {@code @Data} 生成基于全字段的 {@code equals/hashCode} 可能引发代理对象判断错乱或递归查询，因此 JPA 实体只用 {@code @Getter/@Setter}；
 *     MyBatis 查询返回的是脱离数据库连接的普通内存对象，不存在代理子类或懒加载关联，可以安全使用 {@code @Data}。
 *   - 与不可变 Java {@code record} 对比：{@code ExperienceMapper#insert} 配置了 {@code @Options(useGeneratedKeys = true, keyProperty = "id")}，
 *     插入完成后需要调用 {@code setId(Long)} 把自增主键原地写回对象，而 {@code record} 字段全为 {@code final} 无法修改，因此持久化实体必须使用可变普通类。
 */
// 【注解】@Data（来自 Lombok）：
//   1. 作用与效果：编译期自动生成全部非静态字段的 getter、setter、`equals`、`hashCode`、`toString` 以及针对 `final` 字段的构造器。
//   2. 等效替代：同时标注 `@Getter + @Setter + @ToString + @EqualsAndHashCode + @RequiredArgsConstructor`，或手工编写所有访问与比较方法；
//      在无 Hibernate 代理的纯 MyBatis 实体上使用 `@Data` 可以大幅减少样板代码。
// 【规则级别】《架构取舍》 纯 MyBatis 实体不涉及 ORM 脏检查和懒加载代理，适合使用 `@Data`。
@Data
// 【注解】@Builder（来自 Lombok）：
//   1. 作用与效果：生成静态方法 `ExperienceEntity.builder()` 及链式建造者类，可按字段名构造实例，避免多参数构造器传错顺序。
//   2. 等效替代：手工编写内部 `Builder` 类，或先 `new ExperienceEntity()` 再连续调用多个 `setXxx(...)`。
@Builder
// 【注解】@NoArgsConstructor（来自 Lombok）：
//   1. 作用与效果：生成公有无参构造器 `public ExperienceEntity()`；MyBatis 映射 JDBC `ResultSet` 时需要先反射调用无参构造器创建空对象，再逐列调用 setter 赋值。
//   2. 等效替代：手工写出 `public ExperienceEntity() {}`；因为同时写了 `@AllArgsConstructor`，Java 编译器不再提供默认无参构造器，故必须显式声明本注解。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（来自 Lombok）：
//   1. 作用与效果：生成包含下方全部 8 个字段的全参构造器，供 `@Builder` 内部 `build()` 方法一次性写入全部属性。
//   2. 等效替代：手工编写 8 个参数的构造器。
@AllArgsConstructor
public class ExperienceEntity {

    // =========================================================================
    // 【分区】数据库表 resume.t_experience 对应字段（依赖全局蛇形转驼峰映射）
    // =========================================================================

    /**
     * 数据库自增主键，对应列 {@code resume.t_experience.id}（BIGINT AUTO_INCREMENT）；
     * 插入前为 {@code null}，执行 {@code ExperienceMapper#insert} 后由 JDBC 自增主键回填机制写入真实 ID
     */
    private Long id;

    /**
     * 履历所属时间区间文本（例如 {@code "2024 - 至今"}），对应列 {@code resume.t_experience.period}（VARCHAR(40) NOT NULL）
     */
    private String period;

    /**
     * 院校、公司或研发团队名称，对应列 {@code resume.t_experience.organization}（VARCHAR(120) NOT NULL）
     */
    private String organization;

    /**
     * 在该阶段担任的岗位角色或专业方向，对应列 {@code resume.t_experience.role}（VARCHAR(120) NOT NULL）
     */
    private String role;

    /**
     * 前端时间线节点展示使用的 Material 图标名（如 {@code "school"}、{@code "cloud"}），对应列 {@code resume.t_experience.icon}（VARCHAR(64)）
     */
    private String icon;

    /**
     * 以竖线 {@code |} 拼接的多条经历亮点原始字符串，对应列 {@code resume.t_experience.highlights_csv}（TEXT）；
     * 由 {@code ResumeMybatisService#toExperienceDto} 按正则 {@code \\|} 拆分为字符串列表返回前端
     */
    private String highlightsCsv;

    /**
     * 供 React 3D 舞台在滚动到本时间线节点时切换特写镜头的机位标识（如 {@code "closeup_left"}），对应列 {@code resume.t_experience.camera_preset}（VARCHAR(40)）
     */
    private String cameraPreset;

    /**
     * 时间线排序权重（数值越小越靠前），对应列 {@code resume.t_experience.display_order}（INT NOT NULL）；
     * {@code ExperienceMapper#findAllOrdered} 依据该列升序排列
     */
    private int displayOrder;
}
