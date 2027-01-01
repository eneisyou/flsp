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
// 引入 Lombok toString 代码生成注解
import lombok.ToString;

// 引入 JDK UTC 时间戳类型 Instant，对应数据库非空 created_at 列
import java.time.Instant;

/**
 * 【文件定位】访客独立子事务审计流水 Spring Data JPA 持久化实体类
 *            （{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/entity/VisitorAuditLogEntity.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据库持久化实体层（映射表 {@code visitor.t_visitor_audit_log}）。
 * - 【作用与原理】
 *   映射 Liquibase 增量变更集 {@code spring/svc_visitor_jpa/src/main/resources/db/changelog/visitor/003-add-visitor-audit-log.yml}
 *   创建的独立审计流水表，由 {@code manager/VisitorAuditManager.java} 在 {@code Propagation.REQUIRES_NEW} 独立子事务中提交写入；
 *   由于与留言主表 {@code t_visitor_message} 物理分离，外层主事务与内层审计子事务并行写入时互不争夺行锁，且外层回滚不影响本表记录留存。
 * - 【调用链路】
 *   {@code VisitorAuditManager#recordAudit} 实例化并经 {@code VisitorAuditLogRepository#saveAndFlush} 落盘 -&gt;
 *   运维排查与 {@code VisitorServiceTest.java} 按 {@code traceId} / {@code clientKey} 检索验证。
 * - 【避坑提醒】
 *   1. 严格遵守 JPA 实体规范：严禁使用 {@code @Data}，拆写 {@code @Getter}/{@code @Setter}/{@code @ToString} 与 {@code @EqualsAndHashCode(onlyExplicitlyIncluded = true)}；
 *   2. 隐私保护底线：本表刻意不设 {@code contact} 列，{@code detail} 中严禁拼接访客手机号或邮箱。
 */
// 【注解】@Getter（来自 Lombok）：自动生成全部 7 个字段的 getter。
@Getter
// 【注解】@Setter（来自 Lombok）：自动生成全部 7 个字段的 setter，供 `VisitorAuditManager` 填充与 Hibernate 反射赋值。
@Setter
// 【注解】@EqualsAndHashCode(onlyExplicitlyIncluded = true)（来自 Lombok）：限定仅以主键 `id` 判等；等效于手工重写 `equals`/`hashCode`。
// 【规则级别】《工程规范》 JPA 实体严禁对可变业务字段计算 `equals`/`hashCode`。
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// 【注解】@ToString（来自 Lombok）：自动生成清晰文本摘要（本表无隐私列，可安全全字段输出）。
@ToString
// 【注解】@Entity（来自 Jakarta Persistence）：声明本类受 Hibernate 托管，在真实库启动时接受 `ddl-auto: validate` 校验。
@Entity
// 【注解】@Table(name = "t_visitor_audit_log", schema = "visitor")（来自 Jakarta Persistence）：显式指定表名与 `visitor` Schema。
@Table(name = "t_visitor_audit_log", schema = "visitor")
public class VisitorAuditLogEntity {

    // 【注解】@Id（来自 Jakarta Persistence）：声明 `id` 为表 `visitor.t_visitor_audit_log` 的主键列。
    @Id
    // 【注解】@GeneratedValue(strategy = GenerationType.IDENTITY)（来自 Jakarta Persistence）：交由数据库自增列分配主键并回填，对齐 `003-add-visitor-audit-log.yml`。
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // 【注解】@EqualsAndHashCode.Include（来自 Lombok）：将主键 `id` 纳入判等白名单。
    @EqualsAndHashCode.Include
    private Long id;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `action`（VARCHAR(64)），记录业务动作代码（如 `"SUBMIT_MESSAGE"`）。
    @Column(name = "action", nullable = false, length = 64)
    private String action;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空列 `outcome`（VARCHAR(32)），记录处理结果（如 `"ACCEPTED"` 或 `"REJECTED_RATE_LIMIT"`）。
    @Column(name = "outcome", nullable = false, length = 32)
    private String outcome;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `client_key`（VARCHAR(120)），记录请求来源客户端标识。
    @Column(name = "client_key", length = 120)
    private String clientKey;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到带索引列 `trace_id`（VARCHAR(64)），保存来自 Java 25 `ScopedValue` 的全链路追踪号。
    @Column(name = "trace_id", length = 64)
    private String traceId;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到可空列 `detail`（VARCHAR(500)），存脱敏说明摘要，严禁拼接访客联系方式。
    @Column(name = "detail", length = 500)
    private String detail;

    // 【注解】@Column（来自 Jakarta Persistence）：映射到非空时间戳列 `created_at`，默认填入当前 UTC 零时区时刻。
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
