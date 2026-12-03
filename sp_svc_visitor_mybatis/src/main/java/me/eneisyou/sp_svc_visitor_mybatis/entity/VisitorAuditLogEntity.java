package me.eneisyou.sp_svc_visitor_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 【L1 文件定位】访客独立子事务审计流水纯 MyBatis POJO 实体（对应表 {@code visitor.t_visitor_audit_log}，零 JPA 注解）
 * <p>
 * - 核心教学角色：与 {@code sp_svc_visitor_jpa} 一样，本类对应 Liquibase 003 号变更集创建的独立审计表，
 *   用来在纯 MyBatis + Spring JDBC {@code DataSourceTransactionManager} 架构下，演示 {@code Propagation.REQUIRES_NEW}
 *   如何在外层主事务因 429 限流或异常回滚时，依然把独立审计流水稳稳落盘留证。
 * - 上下游引用：由 {@code VisitorAuditLogMapper} 执行 SQL 插入与查询，由独立 Bean {@code VisitorAuditManager} 在新事务里调用。
 */
// 【注解】@Data：Lombok 组合注解，为纯 MyBatis 审计 POJO 生成全套 getter、setter、equals、hashCode 和可读的 toString 方法。
//   本表刻意不存任何访客隐私联系方式，因此直接输出全部字段既安全又方便测试断言与故障排查。
@Data
// 【注解】@Builder：Lombok 建造者注解，让 VisitorAuditManager 拼装审计记录时能用清晰的链式语法传入动作、结果、来源与追踪码。
//   减少手写冗长 setter 块的同时，也杜绝了多个字符串参数位置写反的低级失误。
@Builder
// 【注解】@NoArgsConstructor：显式提供无参构造器，供 MyBatis 结果集映射引擎在查询审计表后通过反射实例化 POJO 并填充各列字段。
//   缺少它会导致 MyBatis 查库封装对象时抛出对象工厂构造异常，因此与 @Builder 务必成对出现。
@NoArgsConstructor
// 【注解】@AllArgsConstructor：显式提供全参构造器供 @Builder 内部调用，与 @NoArgsConstructor 共同构成纯 MyBatis POJO 的标准 Lombok 组合。
//   所有字段通过蛇形转驼峰配置自动和 t_visitor_audit_log 物理表列名一一对应。
@AllArgsConstructor
public class VisitorAuditLogEntity {

    // 审计流水自增主键，调用 VisitorAuditLogMapper#insert 后由 JDBC 自动回填，用于证实独立子事务落库成功。
    private Long id;

    // 业务动作标识（如 SUBMIT_MESSAGE），对应数据库列 action。
    private String action;

    // 处理结果状态（如 ACCEPTED 或 REJECTED_RATE_LIMIT），对应数据库列 outcome，是验证独立事务留痕的关键筛选字段。
    private String outcome;

    // 请求来源客户端标识，自动对应数据库蛇形列 client_key。
    private String clientKey;

    // 从 Java 25 ScopedValue 读取出的全链路追踪码，自动对应数据库带索引列 trace_id。
    private String traceId;

    // 脱敏后的中文说明（严禁包含访客隐私联系方式），对应数据库列 detail。
    private String detail;

    // 【注解】@Builder.Default：保证通过 builder() 创建审计流水且未手动指定创建时间时，自动填入当前零时区 Instant 而不至于触发非空约束报错。
    //   物理表 t_visitor_audit_log.created_at 设为非空，本默认值确保任何途径构造的对象都能安全入库。
    @Builder.Default
    private Instant createdAt = Instant.now();
}
