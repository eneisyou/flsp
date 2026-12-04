package me.eneisyou.sp_svc_visitor_jpa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

/**
 * 【文件定位】访客留言与面试邀约 JPA 持久化实体类（sp_svc_visitor_jpa/.../entity/VisitorMessageEntity.java）
 * <p>
 * - 所属层级：微服务数据持久层（映射 PostgreSQL 表 {@code visitor.t_visitor_message}）。
 * - 【作用与原理】
 *   映射访客提交的公开留言与私密面试邀约记录。新创建的留言默认处于 {@code approved = false} 待审核状态，
 *   不会出现在前台公开接口中，必须由管理员调用审核接口将其改为 {@code approved = true} 后才对外展示。
 * - 【调用链路】
 *   由 {@code VisitorMessageRepository} 交由 Hibernate 执行增删改查，并由 {@code VisitorService} 转换为
 *   {@code ja_lib_common} 中定义的 {@code VisitorMessageDto} 对外输出。
 * - 【避坑提醒】为什么 JPA {@code @Entity} 严禁直接使用 Lombok {@code @Data}？
 *   1. {@code equals/hashCode} 陷阱：{@code @Data} 会把类里的全部字段拿来计算哈希值，而 JPA 实体的字段（如 {@code approved}）
 *      在业务流程中随时可能被修改；一旦实体放进 {@code HashSet} 后修改字段，哈希值改变会导致再也找不回该对象。
 *      若实体未来新增延迟加载的关联字段，调用 {@code hashCode()} 还会意外触发查库甚至抛出 {@code LazyInitializationException}。
 *      因此必须用 {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)}，只把主键 {@code id} 纳入比较；
 *   2. {@code toString} 隐私泄漏与递归风险：{@code @Data} 生成的 {@code toString()} 会输出所有字段，
 *      如果直接打印本实体，{@code contact} 字段中保存的访客邮箱或手机号就会明文泄露到服务器日志中（双向关联时还会导致栈溢出）。
 *      因此必须显式使用 {@code @ToString(exclude = "contact")}，从源头把隐私字段排除在日志输出之外。
 */
// 【注解】@Getter（来自 Lombok）：自动为全部属性生成标准读取方法，减少样板代码。
@Getter
// 【注解】@Setter（来自 Lombok）：自动为可变属性生成修改方法，供 Hibernate 反射赋值和业务层修改审核状态使用。
// 【规则级别】[框架强制] JPA 实体要求具备可变状态与无参构造器，因此不能像 DTO 那样写成不可变的 Java `record`。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：限定只按标了 `@EqualsAndHashCode.Include` 的主键 `id`
//   判断实体是否相等，确保留言审核状态改变后集合中的对象身份依然稳定。
// 【规则级别】[工程规范] JPA 实体严禁使用 `@Data`，必须将 getter/setter/equals/toString 拆开显式控制。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString(exclude = "contact")（来自 Lombok）：生成方便排查问题的文本摘要，但强制排除隐私字段 `contact`，
//   防止访客邮箱、微信号或手机号意外输出到日志文件中（`VisitorServiceTest` 对此有专门断言验证）。
@ToString(exclude = "contact")
// 【注解】@Entity（来自 Jakarta Persistence）：标记本类为受 Hibernate 托管的 JPA 持久化实体，
//   启动时会在生产环境配合 `ddl-auto: validate` 逐列核对实体与 Liquibase 建好的物理表是否一致。
@Entity
// 【注解】@Table(name = "t_visitor_message")（来自 Jakarta Persistence）：显式指定对应的物理表名为 `t_visitor_message`，
//   与 Liquibase 变更集 `001-init-visitor-schema.yaml` 保持一致。
@Table(name = "t_visitor_message")
public class VisitorMessageEntity {

    // 【注解】@Id（来自 Jakarta Persistence）：声明 `id` 为 `t_visitor_message` 表的主键列，Hibernate 靠它在一级缓存中唯一识别每条记录。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：使用底层数据库自增列
    //   （PostgreSQL `BIGSERIAL` / H2 `IDENTITY`）生成主键；新增保存时无需手动赋值，插入后 Hibernate 会把数据库生成的主键回填到这里。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：只将主键 `id` 纳入 `equals` 与 `hashCode` 计算。
    @EqualsAndHashCode.Include
    private Long id;

    // 【注解】@Column（来自 Jakarta Persistence）：把驼峰字段 `visitorName` 映射到蛇形列 `visitor_name`，非空且最长 64 字符，
    //   与建表脚本和请求体 `@Size(max = 64)` 保持一致。
    @Column(name = "visitor_name", nullable = false, length = 64)
    private String visitorName;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `company`（最长 120 字符），存放访客所在公司；纯空白输入会被业务层转为 `null`。
    @Column(length = 120)
    private String company;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `role`（最长 80 字符），存放访客职位（如技术经理或招聘负责人）。
    @Column(length = 80)
    private String role;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `contact`（最长 120 字符），存放访客联系方式供博主私下回复；
    //   已在类顶部的 `@ToString(exclude = "contact")` 中排除，防止日志泄密。
    @Column(length = 120)
    private String contact;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `message_type`（最长 32 字符），默认值为 `"GUESTBOOK"`，
    //   面试邀约场景由业务层统一转成大写 `"INTERVIEW_INVITE"` 后存入。
    @Column(name = "message_type", nullable = false, length = 32)
    private String messageType = "GUESTBOOK";

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空长文本列 `content`，显式声明 `columnDefinition = "TEXT"` 以容纳最多 2000 字符。
    // 【避坑提醒】PostgreSQL 下如果不显式声明 `columnDefinition = "TEXT"`，Hibernate 校验可能按默认 `VARCHAR(255)` 比对报错；
    //   而在 H2 测试库中 H2 会把 `TEXT` 映射成 `CLOB`，这正是 `application-test.yaml` 需要设置 `ddl-auto: none` 的直接原因。
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空布尔列 `approved`，默认 `false` 实现先审核后展示；
    //   配合 001 脚本里的联合索引 `idx_visitor_message_approved_created` 加速前台公开列表查询。
    @Column(nullable = false)
    private boolean approved = false;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到时间戳列 `created_at`，使用 UTC 零时区 `Instant` 记录绝对时间点，
    //   避免开发机、服务器与浏览器处于不同时区时产生时间偏移。
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();
}
