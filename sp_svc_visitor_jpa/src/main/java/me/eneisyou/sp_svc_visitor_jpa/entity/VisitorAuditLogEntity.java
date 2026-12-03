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
 * 【L1 文件定位】访客独立子事务审计流水纯 JPA 实体（对应表 {@code visitor.t_visitor_audit_log}）
 * <p>
 * - 核心教学角色：专门用来演示 Spring 事务传播行为 {@code Propagation.REQUIRES_NEW} 的真实生产价值。
 *   当外层主业务方法 {@code VisitorService#submitMessage} 因为触发防刷限流而抛出 429 业务异常、导致外层数据库事务
 *   整体回滚时，由独立 Bean {@code VisitorAuditManager} 在新事务里写入本表的审计流水依然能稳稳落库留证，绝不随外层一起撤销！
 * - 隐私安全约束：本表只记录操作类型、处理结果、脱敏客户端键、全链路追踪码与简短说明，绝对不记录访客的隐私联系方式 {@code contact}。
 * - 上下游引用：由 {@code VisitorAuditLogRepository} 持久化，由 {@code VisitorAuditManager} 在独立新事务里调用写入。
 */
// 【注解】@Getter：Lombok 编译期注解，自动为审计流水的全部属性生成 getter 方法，供测试断言和后台审计查询直接读取字段值。
//   按照全项目 JPA 实体规范，坚持不用 @Data，而是分别组合精细可控的 Lombok 注解。
@Getter
// 【注解】@Setter：Lombok 编译期注解，为审计记录的可变属性生成 setter 方法，供 VisitorAuditManager 组装审计条目时赋值。
//   Hibernate 在从数据库查询审计流水还原成 Java 对象时，也会依赖这些字段存取能力与默认无参构造器。
@Setter
// 【注解】@EqualsAndHashCode：开启 onlyExplicitlyIncluded = true，只以数据库自增主键 id 作为对象相等和哈希计算依据。
//   这样能确保审计实体在持久化和集合操作中的身份语义完全清晰，杜绝把全部属性混进哈希值引发的隐患。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString：自动生成结构化字符串便于日志打印和单元测试失败时直观查看审计明细，本实体不含隐私联系方式可放心输出。
//   配合 @EqualsAndHashCode 的严格策略，构成了安全、克制的 JPA 实体 Lombok 标准模板。
@ToString
// 【注解】@Entity：声明本类为 JPA 持久化实体，交由 Hibernate 映射并校验表结构，确保与 003 号 Liquibase 迁移脚本保持一致。
//   注意本表和 t_visitor_message 是两张完全独立的表，因此外层事务与内层 REQUIRES_NEW 事务并发写入时不会产生行锁冲突。
@Entity
// 【注解】@Table：显式指明本实体对应 visitor 模式下的物理表 t_visitor_audit_log，由 Liquibase 变更集 003 统一建表。
//   JPA 版和 MyBatis 版都往这张同构表里写审计流水，方便读者对比两种持久层下 REQUIRES_NEW 的一致表现。
@Table(name = "t_visitor_audit_log")
public class VisitorAuditLogEntity {

    // 【注解】@Id：指定 id 为审计流水表的主键列，每一条无论成功还是被限流拦截的审计记录都会获得独立递增的编号。
    //   在单元测试里通过查证这条主键对应的记录依然存在于数据库中，就能铁证如山地证明 REQUIRES_NEW 独立提交生效。
    @Id
    // 【注解】@GeneratedValue：配置主键由底层数据库自增列（IDENTITY）自动生成，与 003 脚本里的 autoIncrement 保持一致。
    //   每次调用 VisitorAuditManager#recordAudit 落库返回后，实体上的 id 字段都会立刻带上真实数据库主键值。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include：把主键 id 显式加入相等判断白名单，贯彻 JPA 实体只按主键判等的稳健规范。
    //   其余文本和时间戳字段均不参与哈希计算，保证对象在持久化前后语义一致。
    @EqualsAndHashCode.Include
    private Long id;

    // 【注解】@Column：把操作动作标识对应到数据库 action 列（非空，最长 64 字符），例如 SUBMIT_MESSAGE 表示提交留言动作。
    //   统一的大写动作码方便后续在数据库里按接口类型分组统计被拦截的异常流量。
    @Column(name = "action", nullable = false, length = 64)
    private String action;

    // 【注解】@Column：把操作结果状态对应到数据库 outcome 列（非空，最长 32 字符），例如 ACCEPTED 或 REJECTED_RATE_LIMIT。
    //   测试代码会重点按这个字段筛选 REJECTED_RATE_LIMIT，验证外层回滚后被拒审计记录是否依然留存。
    @Column(name = "outcome", nullable = false, length = 32)
    private String outcome;

    // 【注解】@Column：把请求来源客户端标识对应到数据库 client_key 列（允许为空，最长 120 字符），通常存放去代理后的客户端地址。
    //   当某客户端高频刷接口触发 429 拦截时，运营人员可以凭这一列快速定位来源并评估是否需要加入黑名单。
    @Column(name = "client_key", length = 120)
    private String clientKey;

    // 【注解】@Column：把从 Java 25 ScopedValue 读出的全链路追踪码对应到数据库 trace_id 列（允许为空，最长 64 字符）。
    //   该列建有联合索引 idx_visitor_audit_log_trace_created，能把接口响应、应用日志和审计表记录精准串成一条完整证据链。
    @Column(name = "trace_id", length = 64)
    private String traceId;

    // 【注解】@Column：把脱敏后的中文审计说明对应到数据库 detail 列（允许为空，最长 500 字符），简要描述触发原因或落库主键。
    //   写入前由业务层确保不拼接访客邮箱、手机号等隐私信息，守住生产环境数据合规底线。
    @Column(name = "detail", length = 500)
    private String detail;

    // 【注解】@Column：把审计记录生成时的 UTC 时间戳对应到数据库 created_at 列（强制非空），便于按时间倒序回溯风控现场。
    //   默认在对象构造时取当前系统零时区时间，既兼容 H2 测试库也兼容生产 PostgreSQL。
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
