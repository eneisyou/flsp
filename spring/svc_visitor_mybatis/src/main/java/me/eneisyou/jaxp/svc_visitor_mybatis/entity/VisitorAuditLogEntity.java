// 声明本类所属包路径，位于纯 MyBatis 访客业务模块的持久化实体（Entity）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.entity;

// 引入 Lombok 全参构造器注解，配合 @Builder 使用
import lombok.AllArgsConstructor;
// 引入 Lombok 建造者注解，避免 6 个字符串/时间字段按位置传错顺序
import lombok.Builder;
// 引入 Lombok 数据类组合注解，自动生成 getter / setter / equals / hashCode / toString
import lombok.Data;
// 引入 Lombok 无参构造器注解，供 MyBatis 结果集映射反射实例化
import lombok.NoArgsConstructor;

// 引入 JDK UTC 时间戳类型 Instant，对应数据库 created_at 非空列
import java.time.Instant;

/**
 * 【文件定位】访客独立子事务审计流水纯 MyBatis 持久化实体类（{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/entity/VisitorAuditLogEntity.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据库持久化实体层（映射表 {@code visitor.t_visitor_audit_log}，零 JPA 注解）。
 * - 【作用与原理】
 *   映射 Liquibase 增量变更集 {@code spring/svc_visitor_mybatis/src/main/resources/db/changelog/visitor/003-add-visitor-audit-log.yml}
 *   创建的独立审计流水表，用于记录 {@code VisitorAuditManager#recordAudit} 在 {@code Propagation.REQUIRES_NEW} 独立子事务中提交的
 *   受理（{@code ACCEPTED}）与 429 限流拦截（{@code REJECTED_RATE_LIMIT}）审计证据；即使外层留言主事务因限流或异常回滚，本表记录依然留存。
 * - 【数据流向】
 *   {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/manager/VisitorAuditManager.java} 构造本实体
 *   -&gt; {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/mapper/VisitorAuditLogMapper.java} 在独立新连接插入并回填自增 {@code id}
 *   -&gt; 测试或运维排查按 {@code trace_id} / {@code client_key} 查回本实体列表核验。
 * - 【避坑提醒】
 *   本表用于风控审计与日志排障，刻意不设 {@code contact} 字段，且 {@code detail} 中严禁拼接访客手机号或邮箱，防止隐私外泄。
 */
// 【注解】@Data（来自 Lombok）：生成全部 7 个字段的 getter、setter、`equals`、`hashCode` 与可读 `toString`（本表无隐私字段，全量输出便于排错）；
//   等效于 `@Getter + @Setter + @ToString + @EqualsAndHashCode + @RequiredArgsConstructor`。
@Data
// 【注解】@Builder（来自 Lombok）：支持链式按字段名构造审计实体，防止多个连续 `String` 参数传错位置。
@Builder
// 【注解】@NoArgsConstructor（来自 Lombok）：显式保留无参构造器，供 MyBatis 结果集映射反射实例化空对象。
// 【规则级别】《框架强制》 配合 `@Builder` 使用时必须显式声明无参构造器，否则 MyBatis 查询反序列化报错。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（来自 Lombok）：显式提供全参构造器供 `@Builder` 内部 `build()` 方法使用。
@AllArgsConstructor
public class VisitorAuditLogEntity {

    /**
     * 审计流水数据库自增主键，对应列 {@code visitor.t_visitor_audit_log.id}（BIGINT AUTO_INCREMENT）；
     * 执行 {@code VisitorAuditLogMapper#insert} 后由 JDBC 自动回填，可用于验证独立子事务提交成功
     */
    private Long id;

    /**
     * 触发审计的业务动作标识（如 {@code "SUBMIT_MESSAGE"}），对应列 {@code visitor.t_visitor_audit_log.action}（VARCHAR(64) NOT NULL）
     */
    private String action;

    /**
     * 业务处理结果状态（如 {@code "ACCEPTED"} 或 {@code "REJECTED_RATE_LIMIT"}），对应列 {@code visitor.t_visitor_audit_log.outcome}（VARCHAR(32) NOT NULL）
     */
    private String outcome;

    /**
     * 请求来源客户端标识（取自 {@code X-Forwarded-For} 首段或远端 IP），自动映射列 {@code visitor.t_visitor_audit_log.client_key}（VARCHAR(120)）
     */
    private String clientKey;

    /**
     * 从 Java 25 {@code ScopedValue} 读取的全链路追踪编号，自动映射带索引列 {@code visitor.t_visitor_audit_log.trace_id}（VARCHAR(64)）
     */
    private String traceId;

    /**
     * 脱敏后的中文说明摘要（由 {@code VisitorAuditManager#truncate} 截断在 500 字符内，严禁含联系方式），对应列 {@code visitor.t_visitor_audit_log.detail}（VARCHAR(500)）
     */
    private String detail;

    // 【注解】@Builder.Default（来自 Lombok）：确保通过 `builder()` 构建时未显式传 `createdAt` 也能自动填入当前 UTC 时间；
    //   表列 `t_visitor_audit_log.created_at` 具有 `NOT NULL` 约束，保留此默认值可防漏传导致 SQL 报错。
    /**
     * 审计流水写入的 UTC 时间戳，对应列 {@code visitor.t_visitor_audit_log.created_at}（TIMESTAMP NOT NULL）
     */
    @Builder.Default
    private Instant createdAt = Instant.now();
}
