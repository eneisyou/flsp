// 声明本接口所属包路径，位于纯 Spring Data JPA 访客业务模块的数据访问（Repository）包下
package me.eneisyou.jaxp.svc_visitor_jpa.repository;

// 引入访客独立审计流水 JPA 实体类（同模块 entity/VisitorAuditLogEntity.java）
import me.eneisyou.jaxp.svc_visitor_jpa.entity.VisitorAuditLogEntity;
// 引入 Spring Data JPA 通用仓储父接口，内置 saveAndFlush / findById / count 等方法
import org.springframework.data.jpa.repository.JpaRepository;

// 引入 JDK List 集合，承载审计流水查询结果
import java.util.List;

/**
 * 【文件定位】访客独立子事务审计流水 Spring Data JPA 仓储接口
 *            （{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/repository/VisitorAuditLogRepository.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据访问（Repository）层（操作表 {@code visitor.t_visitor_audit_log}）。
 * - 【作用与原理】
 *   继承 {@code JpaRepository<VisitorAuditLogEntity, Long>}，由 Spring Data JPA 自动生成动态代理 Bean 并注册进容器，
 *   专门服务于 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/manager/VisitorAuditManager.java}
 *   的 {@code Propagation.REQUIRES_NEW} 独立子事务落盘与运维/测试审计轨迹检索。
 * - 【对比学习】
 *   对照组 {@code spring/svc_visitor_mybatis/.../mapper/VisitorAuditLogMapper.java} 手写 {@code @Insert} 与 {@code @Select}；
 *   本接口直接复用 {@code JpaRepository#saveAndFlush} 与方法名派生查询，代码更精简。
 */
public interface VisitorAuditLogRepository extends JpaRepository<VisitorAuditLogEntity, Long> {

    /**
     * 【作用与原理】按全链路追踪编号倒序查询已提交的审计流水，命中 {@code 003-add-visitor-audit-log.yml} 创建的联合索引 {@code idx_visitor_audit_log_trace_created}。
     *
     * @param traceId 待检索的全链路追踪编号（对应列 {@code visitor.t_visitor_audit_log.trace_id}，由 {@code VisitorAuditManager#findByTraceId} 传入）
     * @return 按 {@code createdAt DESC, id DESC} 排列的 {@link VisitorAuditLogEntity} 列表
     */
    List<VisitorAuditLogEntity> findByTraceIdOrderByCreatedAtDescIdDesc(
            // 全链路追踪编号（对应属性 `VisitorAuditLogEntity.traceId`，类型为 JDK String）
            String traceId
    );

    /**
     * 【作用与原理】按客户端来源标识倒序查询该访客名下全部审计流水，供排查高频刷接口来源或真库集成测试核验。
     *
     * @param clientKey 待检索的客户端来源标识（对应列 {@code visitor.t_visitor_audit_log.client_key}，由 {@code VisitorAuditManager} 或集成测试传入）
     * @return 按 {@code createdAt DESC, id DESC} 排列的 {@link VisitorAuditLogEntity} 列表
     */
    List<VisitorAuditLogEntity> findByClientKeyOrderByCreatedAtDescIdDesc(
            // 客户端来源标识（对应属性 `VisitorAuditLogEntity.clientKey`，类型为 JDK String）
            String clientKey
    );

    /**
     * 【作用与原理】按处理结果状态（如 {@code "ACCEPTED"} 或 {@code "REJECTED_RATE_LIMIT"}）统计审计流水总条数。
     *
     * @param outcome 处理结果状态字符串（对应列 {@code visitor.t_visitor_audit_log.outcome}）
     * @return 符合该结果状态的审计记录总数
     */
    long countByOutcome(
            // 审计处理结果状态（对应属性 `VisitorAuditLogEntity.outcome`，类型为 JDK String）
            String outcome
    );
}
