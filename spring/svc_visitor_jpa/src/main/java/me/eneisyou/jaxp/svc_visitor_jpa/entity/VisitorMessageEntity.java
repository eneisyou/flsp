// 声明本类所属包路径，位于纯 Spring Data JPA 访客业务模块的持久化实体（Entity）包下
package me.eneisyou.jaxp.svc_visitor_jpa.entity;

// 引入 JPA 列映射注解
import jakarta.persistence.Column;
// 引入 JPA 实体标记注解
import jakarta.persistence.Entity;
// 引入 JPA 主键生成策略注解
import jakarta.persistence.GeneratedValue;
// 引入 JPA 主键生成策略枚举
import jakarta.persistence.GenerationType;
// 引入 JPA 主键字段标记注解
import jakarta.persistence.Id;
// 引入 JPA 物理表与 Schema 映射注解
import jakarta.persistence.Table;
// 引入 Lombok 相等性与哈希方法生成注解
import lombok.EqualsAndHashCode;
// 引入 Lombok getter 代码生成注解
import lombok.Getter;
// 引入 Lombok setter 代码生成注解
import lombok.Setter;
// 引入 Lombok toString 定制注解（用于排除隐私字段 contact）
import lombok.ToString;

// 引入 JDK UTC 时间戳类型 Instant，对应数据库 created_at 列
import java.time.Instant;

/**
 * 【文件定位】访客留言与面试邀约 Spring Data JPA 持久化实体类
 *            （{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/entity/VisitorMessageEntity.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据库持久化实体层（映射表 {@code visitor.t_visitor_message}）。
 * - 【作用与原理】
 *   映射访客留言与私密面试邀约记录（表结构由 {@code spring/svc_visitor_jpa/src/main/resources/db/changelog/visitor/001-init-visitor-schema.yml} 创建）。
 *   新建记录默认处于 {@code approved = false} 待审核状态，须经管理员调用审核接口置为 {@code true} 后才会出现在公开留言墙中。
 * - 【调用链路】
 *   {@link me.eneisyou.jaxp.svc_visitor_jpa.repository.VisitorMessageRepository} 读写本实体 -&gt;
 *   {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java} 转换为对外只读
 *   {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java} 中的 {@code VisitorMessageDto}。
 * - 【避坑提醒】
 *   1. JPA {@code @Entity} 严禁使用 {@code @Data}：修改 {@code approved} 等可变字段会导致全字段 {@code hashCode} 突变，未来新增关联还会触发懒加载或栈溢出；
 *      必须拆写 {@code @Getter}/{@code @Setter}/{@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)} 并仅勾选主键 {@code id}；
 *   2. 必须显式使用 {@code @ToString(exclude = "contact")} 屏蔽访客邮箱/手机号（由 {@code VisitorServiceTest.java} 专门断言守护）。
 */
// 【注解】@Getter（来自 Lombok）：自动生成全部 9 个字段的 getter（布尔字段为 `isApproved()`）。
@Getter
// 【注解】@Setter（来自 Lombok）：自动生成全部 9 个字段的 setter，供 Hibernate 反射装配与业务层修改 `approved` 触发脏检查。
// 【规则级别】《框架强制》 JPA 实体必须具备可变字段和无参构造器，不能写成 Java `record`。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：仅依据主键 `id` 判等，确保审核状态变更后实体哈希身份稳定；
//   等效于手工重写 `equals`/`hashCode`。
// 【规则级别】《工程规范》 JPA 实体严禁使用 `@Data`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString(exclude = "contact")（来自 Lombok）：
//   1. 作用与效果：生成便于排查的 `toString()` 同时强制剔除隐私字段 `contact`，防止邮箱/电话泄露进日志。
//   2. 等效替代：在 `contact` 字段上单独标注 `@ToString.Exclude`（效果完全等价）。
@ToString(exclude = "contact")
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类受 Hibernate 托管，在真实库启动时接受 `ddl-auto: validate` 严格核对。
@Entity
// 【注解】@Table(name = "t_visitor_message", schema = "visitor")（来自 Jakarta Persistence）：显式指定物理表名和 `visitor` Schema。
@Table(name = "t_visitor_message", schema = "visitor")
public class VisitorMessageEntity {

    // 【注解】@Id（来自 Jakarta Persistence）：声明 `id` 为表 `visitor.t_visitor_message` 的主键列。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：交由 PostgreSQL/H2 自增列分配主键并在插入后回填。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：仅将主键 `id` 纳入 `equals`/`hashCode`。
    @EqualsAndHashCode.Include
    private Long id;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `visitor_name`（VARCHAR(64)），对齐 `CreateVisitorMessageRequest.visitorName`。
    @Column(name = "visitor_name", nullable = false, length = 64)
    private String visitorName;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `company`（VARCHAR(120)），纯空白由 Service 清洗为 `null`。
    @Column(length = 120)
    private String company;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `role`（VARCHAR(80)），记录访客岗位头衔。
    @Column(length = 80)
    private String role;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `contact`（VARCHAR(120)），存放访客私密联系方式（已被 `@ToString` 排除）。
    @Column(length = 120)
    private String contact;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `message_type`（VARCHAR(32)），默认值 `"GUESTBOOK"`。
    @Column(name = "message_type", nullable = false, length = 32)
    private String messageType = "GUESTBOOK";

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空长文本列 `content`，显式指定 `columnDefinition = "TEXT"` 对齐 PostgreSQL `TEXT` 列；
    //   （也正因 H2 将 `TEXT` 映射为 `CLOB` 导致与 Hibernate H2 方言校验存在类型差异，离线 H2 测试配置 `application-test.yml` 需设置 `ddl-auto: none`。）
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空布尔列 `approved`，默认 `false` 实现先审后发，配合联合索引 `idx_visitor_message_approved_created`。
    @Column(nullable = false)
    private boolean approved = false;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到时间戳列 `created_at`，默认填入当前 UTC 零时区绝对时刻。
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();
}
