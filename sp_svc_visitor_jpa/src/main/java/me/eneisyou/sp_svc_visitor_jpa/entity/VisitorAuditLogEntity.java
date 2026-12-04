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
 * 【文件定位】访客独立子事务审计流水 JPA 实体类（sp_svc_visitor_jpa/.../entity/VisitorAuditLogEntity.java）
 * <p>
 * - 所属层级：微服务数据持久层（映射 PostgreSQL 表 {@code visitor.t_visitor_audit_log}）。
 * - 【作用与原理】
 *   专门存放由 {@code VisitorAuditManager} 在 {@code Propagation.REQUIRES_NEW} 独立子事务中写入的风控与操作审计流水。
 *   当外层主业务方法 {@code VisitorService#submitMessage} 因为触发每分钟防刷限流抛出 429 异常并回滚外层数据库事务时，
 *   写入本表的拦截审计记录运行在另一条独立数据库连接与事务上，已经提前提交保存，不会随着外层主事务一起撤销。
 * - 【调用链路】
 *   由 {@code VisitorAuditManager#recordAudit} 创建并经 {@code VisitorAuditLogRepository} 写入数据库，
 *   测试与运维排查时可通过 {@code traceId} 或 {@code clientKey} 反查完整风控留痕。
 * - 【避坑提醒】
 *   1. 遵循全项目 JPA 实体规范，严禁在实体上直接使用 Lombok {@code @Data}，应显式拆开并仅按主键 {@code id} 计算 {@code equals/hashCode}；
 *   2. 隐私保护底线：本审计表只记录动作类型、结果状态、脱敏客户端标识、追踪编号和简要说明，严禁把访客联系方式 {@code contact} 拼进 {@code detail}。
 */
// 【注解】@Getter（来自 Lombok）：自动生成所有审计字段的读取方法，供业务查询与单元测试断言使用。
@Getter
// 【注解】@Setter（来自 Lombok）：自动生成可变字段的赋值方法，供 `VisitorAuditManager` 填充审计内容以及 Hibernate 反射还原实体。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：仅允许标有 `@EqualsAndHashCode.Include` 的主键 `id`
//   参与对象相等和哈希计算，避免把可变业务文本混进哈希值。
// 【规则级别】[工程规范] JPA 实体统一只按主键判等，严禁使用 `@Data`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：生成清晰的字符串格式便于日志排查与测试失败定位；本实体不包含隐私联系方式，可安全输出。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类为 Hibernate 管理的 JPA 持久化实体。
// 【作用与原理】由于本表与留言主表 `t_visitor_message` 物理分离，外层主事务与内层 `REQUIRES_NEW` 审计子事务同时写入各自的表时不会互相争夺行锁。
@Entity
// 【注解】@Table(name = "t_visitor_audit_log")（来自 Jakarta Persistence）：显式映射到由 Liquibase 变更集 003 创建的审计流水表，
//   JPA 版与 MyBatis 版共同使用这张相同结构的表。
@Table(name = "t_visitor_audit_log")
public class VisitorAuditLogEntity {

    // 【注解】@Id（来自 Jakarta Persistence）：声明 `id` 为审计流水表的主键列。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：交由数据库自增列分配主键，
    //   与变更集 `003-add-visitor-audit-log.yaml` 中的 `autoIncrement: true` 严格一致。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：显式将主键 `id` 加入判等白名单。
    @EqualsAndHashCode.Include
    private Long id;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `action`（最长 64 字符），记录业务动作代码（如 `SUBMIT_MESSAGE`）。
    @Column(name = "action", nullable = false, length = 64)
    private String action;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `outcome`（最长 32 字符），记录处理结果（如 `ACCEPTED` 或 `REJECTED_RATE_LIMIT`）。
    @Column(name = "outcome", nullable = false, length = 32)
    private String outcome;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `client_key`（最长 120 字符），存放请求来源客户端地址，便于排查高频刷接口来源。
    @Column(name = "client_key", length = 120)
    private String clientKey;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `trace_id`（最长 64 字符），存放从 Java 25 `ScopedValue` 读取的请求追踪编号。
    // 【作用与原理】该列建有联合索引 `idx_visitor_audit_log_trace_created`，可将 HTTP 响应、应用日志与数据库审计流水精准串联起来。
    @Column(name = "trace_id", length = 64)
    private String traceId;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `detail`（最长 500 字符），存放脱敏后的简短说明，严禁拼接访客隐私联系方式。
    @Column(name = "detail", length = 500)
    private String detail;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `created_at`，默认记录审计生成时的 UTC 零时区绝对时间，兼容 H2 与 PostgreSQL。
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
