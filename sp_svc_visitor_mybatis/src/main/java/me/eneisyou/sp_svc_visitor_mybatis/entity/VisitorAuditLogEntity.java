package me.eneisyou.sp_svc_visitor_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 【文件定位】访客独立子事务审计流水纯 MyBatis 数据实体（sp_svc_visitor_mybatis/.../entity/VisitorAuditLogEntity.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 持久层数据对象（对应物理表 {@code visitor.t_visitor_audit_log}，不含任何 JPA 注解）。
 * - 【作用与原理】
 *   对应 Liquibase 003 变更集创建的独立审计表，用于在纯 MyBatis + Spring JDBC（{@code DataSourceTransactionManager}）架构下，
 *   保存由 {@code VisitorAuditManager} 在 {@code Propagation.REQUIRES_NEW} 独立子事务中提交的受理与限流拦截记录。
 *   即便外层留言主事务因 429 限流或异常发生回滚，写入本表的审计记录依然完整保留。
 * - 【数据流向】
 *   {@code VisitorAuditManager#recordAudit} 构造本实体 -> {@code VisitorAuditLogMapper#insert} 在独立新连接上写入 {@code t_visitor_audit_log} 并回填主键 {@code id}
 *   -> 运维排查或自动化测试通过 {@code VisitorAuditLogMapper} 按 {@code trace_id} 或 {@code client_key} 查回本实体列表核验。
 * - 【避坑提醒】
 *   审计表用于风控追踪和日志核对，刻意不设 {@code contact} 列，{@code detail} 字段中也严禁拼接访客手机号或邮箱，避免隐私泄漏。
 */
// 【注解】@Data（Lombok 组合注解）：自动生成全部字段的 getter、setter、equals、hashCode 和可读的 toString。
// 【作用与原理】本表不包含任何访客隐私联系方式，输出全部字段既安全又便于排查故障与编写测试断言。
@Data
// 【注解】@Builder（Lombok 建造者注解）：让 VisitorAuditManager 用清晰的链式写法组装动作、结果、来源与追踪编号，防止多个字符串参数传反顺序。
@Builder
// 【注解】@NoArgsConstructor（Lombok）：显式保留无参构造器，供 MyBatis 查询审计表后通过反射实例化对象并填充字段。
// 【规则级别】[框架强制] 搭配 @Builder 时必须显式提供无参构造器，否则 MyBatis 结果集映射会抛出对象构造异常。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（Lombok）：显式提供全参构造器供 @Builder 内部调用，与 @NoArgsConstructor 组成纯 MyBatis 实体的标准写法。
@AllArgsConstructor
public class VisitorAuditLogEntity {

    // 【作用与原理】审计流水自增主键，调用 VisitorAuditLogMapper#insert 后由 JDBC 自动回填，可用于验证独立子事务提交成功。
    private Long id;

    // 【作用与原理】业务动作标识（例如 SUBMIT_MESSAGE），对应数据库列 action。
    private String action;

    // 【作用与原理】处理结果状态（例如 ACCEPTED 或 REJECTED_RATE_LIMIT），对应数据库列 outcome，是核验限流拦截留痕的核心字段。
    private String outcome;

    // 【作用与原理】请求来源客户端标识，经蛇形转驼峰自动对应数据库列 client_key。
    private String clientKey;

    // 【作用与原理】从 Java 25 ScopedValue 读取的全链路追踪编号，自动对应数据库带索引列 trace_id。
    private String traceId;

    // 【作用与原理】脱敏后的中文说明摘要（最长 500 字符，严禁包含访客隐私联系方式），对应数据库列 detail。
    private String detail;

    // 【注解】@Builder.Default（Lombok）：确保通过 builder() 构造对象且未手动指定 createdAt 时自动填入当前 UTC 时间。
    // 【避坑提醒】物理表 t_visitor_audit_log.created_at 定义了非空约束（nullable: false），此默认值可防止漏传时间触发插入失败。
    @Builder.Default
    private Instant createdAt = Instant.now();
}
