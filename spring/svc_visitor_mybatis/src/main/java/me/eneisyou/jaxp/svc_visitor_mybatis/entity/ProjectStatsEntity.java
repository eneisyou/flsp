// 声明本类所属包路径，位于纯 MyBatis 访客业务模块的持久化实体（Entity）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.entity;

// 引入 Lombok 全参构造器注解，配合 @Builder 使用
import lombok.AllArgsConstructor;
// 引入 Lombok 建造者注解，支持按字段名链式构造新作品的首条统计行
import lombok.Builder;
// 引入 Lombok 数据类组合注解，生成 getter / setter / equals / hashCode / toString
import lombok.Data;
// 引入 Lombok 无参构造器注解，供 MyBatis 结果集映射反射创建空实例
import lombok.NoArgsConstructor;

// 引入 JDK UTC 时间戳类型 Instant，对应数据库 updated_at 列
import java.time.Instant;

/**
 * 【文件定位】项目作品点赞与浏览计数纯 MyBatis 持久化实体类（{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/entity/ProjectStatsEntity.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据库持久化实体层（映射表 {@code visitor.t_project_stats}，零 JPA 注解）。
 * - 【作用与原理】
 *   承载 {@code visitor.t_project_stats} 表（定义见 {@code spring/svc_visitor_mybatis/src/main/resources/db/changelog/visitor/001-init-visitor-schema.yml}）
 *   的榜单查询结果与新作品首次建行入参。
 *   对于已有作品的点赞和浏览累加，绝不通过读取本实体到 Java 内存加 1 再整行写回，而是由
 *   {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/mapper/ProjectStatsMapper.java}
 *   直接执行数据库行锁内原子 {@code UPDATE ... SET like_count = like_count + 1} 语句，避免高并发丢失计数。
 * - 【数据流向】
 *   {@code ProjectStatsMapper} 查询/首次插入 -&gt; 本实体 -&gt; {@code VisitorService#toStatsDto} 转换为只读
 *   {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java} 中的 {@code ProjectLikeStatsDto} 返回前端。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/entity/ProjectStatsEntity.java} 对应同一物理表；
 *   纯 MyBatis 实体无 Hibernate 代理和隐私字段，直接使用 {@code @Data + @Builder} 最简洁且安全。
 */
// 【注解】@Data（来自 Lombok）：自动生成全部 5 个字段的 getter、setter、`equals`、`hashCode` 与 `toString`；
//   等效于 `@Getter + @Setter + @ToString + @EqualsAndHashCode + @RequiredArgsConstructor`。
@Data
// 【注解】@Builder（来自 Lombok）：生成链式 `ProjectStatsEntity.builder()`，供 `VisitorService#incrementLike`/`incrementView` 在新作品首次建行时组装对象；
//   等效于手工编写 Builder 内部类或调用无参构造器加连续 setter。
@Builder
// 【注解】@NoArgsConstructor（来自 Lombok）：生成无参构造器供 MyBatis 解析 JDBC `ResultSet` 时反射实例化空对象；
//   同时使用 `@Builder` + `@AllArgsConstructor` 时必须显式声明，否则无参构造器会被覆盖。
// 【规则级别】《框架强制》 MyBatis 结果映射实体必须具备无参构造器。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（来自 Lombok）：生成 5 参数全参构造器供 `@Builder` 内部 `build()` 调用。
@AllArgsConstructor
public class ProjectStatsEntity {

    /**
     * 数据库自增主键，对应列 {@code visitor.t_project_stats.id}（BIGINT AUTO_INCREMENT）；
     * 执行 {@code ProjectStatsMapper#insert} 后由 {@code @Options(useGeneratedKeys = true)} 自动回填
     */
    private Long id;

    /**
     * 作品唯一短标识（例如 {@code "jaxp-monorepo"}），经全局蛇形转驼峰自动映射列 {@code visitor.t_project_stats.project_slug}（VARCHAR(80) UNIQUE）；
     * 与简历域 {@code resume.t_project.slug} 为跨业务域逻辑关联键（严禁跨 Schema SQL JOIN）
     */
    private String projectSlug;

    /**
     * 累计点赞总数，对应列 {@code visitor.t_project_stats.like_count}（BIGINT NOT NULL）；
     * 已有记录通过 {@code ProjectStatsMapper#incrementLikeCountAtomically} 在数据库内原子加 1
     */
    private long likeCount;

    /**
     * 累计浏览总数，对应列 {@code visitor.t_project_stats.view_count}（BIGINT NOT NULL）；
     * 已有记录通过 {@code ProjectStatsMapper#incrementViewCountAtomically} 在数据库内原子加 1
     */
    private long viewCount;

    // 【注解】@Builder.Default（来自 Lombok）：
    //   1. 作用与效果：使 `ProjectStatsEntity.builder().build()` 在未显式调用 `.updatedAt(...)` 时保留等号右侧默认值 `Instant.now()`，而不是填 `null`。
    //   2. 等效替代：不加该注解而要求所有调用方每次手动传 `.updatedAt(Instant.now())`；加上默认值能防止漏传时间。
    /**
     * 最近一次计数更新的 UTC 时间戳，对应列 {@code visitor.t_project_stats.updated_at}（TIMESTAMP），由 MyBatis 内置 {@code InstantTypeHandler} 自动转换
     */
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
