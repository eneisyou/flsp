package me.eneisyou.sp_svc_visitor_jpa.repository;

import me.eneisyou.sp_svc_visitor_jpa.entity.VisitorAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 【L1 文件定位】访客独立事务审计流水纯 JPA 仓储接口（对应表 {@code visitor.t_visitor_audit_log}）
 * <p>
 * - 职责：专门配合 {@code VisitorAuditManager} 的 {@code Propagation.REQUIRES_NEW} 独立子事务，把风控拦截和
 *   正常提交的审计流水持久化到 {@code t_visitor_audit_log}，并提供按追踪码、客户端标识与结果状态的检索能力。
 * - 上下游引用：写入口由 {@code VisitorAuditManager#recordAudit} 调用；查询方法在集成测试和后台排查中被用来验证
 *   「外层主事务因 429 限流或异常回滚，但内层独立事务审计记录依然完整落库」这一核心行为。
 */
public interface VisitorAuditLogRepository extends JpaRepository<VisitorAuditLogEntity, Long> {

    /**
     * 按全链路追踪码反查所有相关审计流水（按时间倒序排列），用于验证某次带 {@code ScopedValue} 追踪码的请求是否留下审计证据。
     */
    List<VisitorAuditLogEntity> findByTraceIdOrderByCreatedAtDescIdDesc(String traceId);

    /**
     * 按客户端来源标识查询该访客的全部审计轨迹，方便在测试或运维排查中核对被 429 拦截的历史记录。
     */
    List<VisitorAuditLogEntity> findByClientKeyOrderByCreatedAtDescIdDesc(String clientKey);

    /**
     * 按结果状态码（例如 {@code ACCEPTED} 或 {@code REJECTED_RATE_LIMIT}）统计审计流水条数，便于监控异常拦截总量。
     */
    long countByOutcome(String outcome);
}
