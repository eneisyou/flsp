package me.eneisyou.sp_svc_visitor_jpa.repository;

import me.eneisyou.sp_svc_visitor_jpa.entity.VisitorAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 【文件定位】访客独立子事务审计流水 JPA 仓储接口（sp_svc_visitor_jpa/.../repository/VisitorAuditLogRepository.java）
 * <p>
 * - 所属层级：微服务数据访问层（映射表 {@code visitor.t_visitor_audit_log}）。
 * - 【作用与原理】
 *   继承 {@link JpaRepository}，由 Spring Data JPA 在应用启动时自动生成动态代理实现并注册为 Spring Bean，
 *   为独立子事务管理器 {@code VisitorAuditManager} 提供审计记录写入以及按追踪编号、客户端来源和结果状态的检索能力。
 * - 【调用链路】
 *   写入口由 {@code VisitorAuditManager#recordAudit} 在 {@code Propagation.REQUIRES_NEW} 独立子事务中调用 {@code saveAndFlush}；
 *   查询方法由 {@code VisitorAuditManager} 和集成测试 {@code VisitorServiceTest} 调用，用来验证外层事务回滚后审计记录仍保留在数据库中。
 */
public interface VisitorAuditLogRepository extends JpaRepository<VisitorAuditLogEntity, Long> {

    /**
     * 【作用与原理】按请求追踪编号倒序查询关联的审计流水列表，命中联合索引 {@code idx_visitor_audit_log_trace_created}。
     */
    List<VisitorAuditLogEntity> findByTraceIdOrderByCreatedAtDescIdDesc(String traceId);

    /**
     * 【作用与原理】按客户端来源标识倒序查询全部审计记录，便于排查某个来源反复触发 429 限流的历史轨迹。
     */
    List<VisitorAuditLogEntity> findByClientKeyOrderByCreatedAtDescIdDesc(String clientKey);

    /**
     * 【作用与原理】按处理结果代码（如 {@code ACCEPTED} 或 {@code REJECTED_RATE_LIMIT}）统计审计流水条数，便于观察拦截总量。
     */
    long countByOutcome(String outcome);
}
