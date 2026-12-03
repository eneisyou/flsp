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
 * 【L1 文件定位】访客留言与面试邀约纯 JPA 持久化实体（对应表 {@code visitor.t_visitor_message}）
 * <p>
 * - 业务状态说明：每条访客新提交的留言或面试邀约默认处于 {@code approved = false} 未审核状态，
 *   前台公开接口不会展示它，只有等管理员通过 {@code PATCH /api/v1/visitor/messages/{id}/approve} 审核通过后才对外可见。
 * - 【Lombok + JPA 实战避坑专栏：为什么 JPA 实体绝对禁止直接贴 {@code @Data}？】
 *   <ol>
 *     <li><b>{@code equals/hashCode} 陷阱</b>：{@code @Data} 默认把全部字段都拿来算哈希值；可 JPA 实体字段在业务运行中随时会被改写，
 *         一旦把实体放进 {@code HashSet} 后再修改某字段（例如审核通过把 {@code approved} 改成 {@code true}），对象哈希值变了就再也找不回来了！
 *         而且实体如果包含延迟加载关联字段，还会触发意外查库甚至报 {@code LazyInitializationException}。
 *         正确做法是配合 {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)}，只把主键 {@code id} 纳入比较。</li>
 *     <li><b>{@code toString} 隐私泄漏与死循环陷阱</b>：{@code @Data} 会把所有字段原样拼进字符串，一方面双向关联时容易互相递归引发栈溢出，
 *         另一方面本表里的 {@code contact} 存放着访客邮箱或电话等隐私信息，一旦被日志打印出来就会造成隐私合规事故！
 *         正确做法是显式使用 {@code @ToString(exclude = "contact")}，从源头把敏感字段挡在日志门外。</li>
 *   </ol>
 * - 上下游引用：由 {@code VisitorMessageRepository} 交给 Hibernate 负责读写，并在 {@code VisitorService} 转换成公开 DTO 返回。
 */
// 【注解】@Getter：Lombok 编译期注解，自动为类里每个字段生成标准的读取方法，省去手写大量重复的 getXxx 样板代码。
//   与下面拆开的 @Setter、精准 @EqualsAndHashCode 和脱敏 @ToString 配合，既享受简洁编码又彻底避开 @Data 的各种坑。
@Getter
// 【注解】@Setter：Lombok 编译期注解，自动为实体里的每个可变字段生成修改方法，供 Hibernate 反射赋值和业务层更新审核状态。
//   JPA 规范要求实体类具备可变状态与无参构造器，因此不能像 DTO 那样使用不可变的 Java record。
@Setter
// 【注解】@EqualsAndHashCode：刻意开启 onlyExplicitlyIncluded = true，要求 Lombok 只把明确标了 @EqualsAndHashCode.Include 的字段算进相等判断。
//   这样无论留言内容或审核状态怎么变，只要数据库主键 id 不变，实体在集合与持久化上下文里的身份标识就始终稳定不乱套。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString：自动生成方便排查问题的文本摘要，但通过 exclude = "contact" 强制把访客隐私联系方式排除在外。
//   这样即便开发或排查故障时不小心把整个实体对象打进日志，访客的邮箱、微信号或手机号也绝不会明文泄漏到日志文件里。
@ToString(exclude = "contact")
// 【注解】@Entity：Jakarta Persistence 核心标记注解，告诉 Hibernate 把本类当作数据库表映射的受管持久化实体来追踪生命周期。
//   配合 application.yaml 里的 ddl-auto=validate，服务启动时会逐列核对本类和 Liquibase 建出的真实表结构是否一致。
@Entity
// 【注解】@Table：显式声明本实体对应的物理表名为当前 visitor 模式下的 t_visitor_message，不依赖框架猜表名。
//   与 Liquibase 变更集 001-init-visitor-schema.yaml 创建的表名严丝合缝，确保线上运行与自动化校验零偏差。
@Table(name = "t_visitor_message")
public class VisitorMessageEntity {

    // 【注解】@Id：把 id 字段声明为 t_visitor_message 表的主键列，Hibernate 依靠它在一级缓存里唯一识别每一行记录。
    //   当业务层调用 findById、save 或 deleteById 时，JPA 都会拿这个主键去生成对应的 WHERE id = ? 条件。
    @Id
    // 【注解】@GeneratedValue：配置主键由底层数据库自增列（PostgreSQL BIGSERIAL / H2 IDENTITY）在插入行时自动分配。
    //   业务代码新增留言时只需把 id 留空，调用 save 落库后 Hibernate 会把数据库生成的新编号自动填回这个字段。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include：配合类上的 onlyExplicitlyIncluded = true，声明只有数据库主键 id 参与 equals 和 hashCode 计算。
    //   这样既避免修改普通属性导致 HashSet 找不到对象，也能防止未来新增延迟加载关联字段时被误算进哈希。
    @EqualsAndHashCode.Include
    private Long id;

    // 【注解】@Column：把 Java 驼峰字段 visitorName 对应到数据库蛇形列 visitor_name，且标记为非空、最大 64 字符。
    //   这些长度与非空约束跟 001 建表脚本以及请求体校验保持三方一致，防止启动校验失败或写入超长报错。
    @Column(name = "visitor_name", nullable = false, length = 64)
    private String visitorName;

    // 【注解】@Column：把访客公司字段对应到数据库 company 列（允许为空，最长 120 字符），供前台展示来访背景信息。
    //   若前端提交了纯空白字符串，VisitorService 会先整理成 null 再写入，避免数据库里存一堆无意义的空格。
    @Column(length = 120)
    private String company;

    // 【注解】@Column：把访客职位字段对应到数据库 role 列（允许为空，最长 80 字符），例如面试官、技术经理或架构师。
    //   该字段在审核列表和公开留言墙中都是可选补充展示项，不影响核心提交流程。
    @Column(length = 80)
    private String role;

    // 【注解】@Column：把访客联系方式对应到数据库 contact 列（允许为空，最长 120 字符），方便博主后续私下回复面试邀约。
    //   注意类上已经用 @ToString(exclude = "contact") 做了脱敏屏蔽，避免这份隐私数据随日志输出而外泄。
    @Column(length = 120)
    private String contact;

    // 【注解】@Column：把留言业务类型对应到数据库 message_type 列（非空，最长 32 字符），默认归类为 GUESTBOOK 普通留言。
    //   当数字分身或前端显式提交 INTERVIEW_INVITE 时，业务层会统一转为大写再存入，便于后台按类型区分处理。
    @Column(name = "message_type", nullable = false, length = 32)
    private String messageType = "GUESTBOOK";

    // 【注解】@Column：把留言正文对应到数据库 content 列，强制非空并声明使用 TEXT 长文本列类型以装下最多 2000 字符。
    //   如果不显式写 columnDefinition = "TEXT"，Hibernate 启动校验时可能会按默认 VARCHAR(255) 比对而报列类型不匹配。
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    // 【注解】@Column：把内容安全审核标记对应到数据库 approved 布尔列，默认设为 false 实现严格的先审后发机制。
    //   前台公开接口只查 approved = true 的记录，并借助 001 脚本里的联合索引 idx_visitor_message_approved_created 加速排序。
    @Column(nullable = false)
    private boolean approved = false;

    // 【注解】@Column：把留言创建时间对应到数据库 created_at 时间戳列，统一使用 UTC 零时区 Instant 记录绝对时间点。
    //   使用 Instant 可以彻底避免本地开发机、云端容器和浏览器身处不同时区时出现时间错乱或 8 小时偏移问题。
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();
}
