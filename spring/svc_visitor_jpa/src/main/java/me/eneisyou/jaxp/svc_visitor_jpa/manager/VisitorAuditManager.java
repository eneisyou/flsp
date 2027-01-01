// 声明本类所属包路径，位于纯 Spring Data JPA 访客业务模块的通用能力管理（Manager）包下
package me.eneisyou.jaxp.svc_visitor_jpa.manager;

// 引入 Lombok 必需参数构造器注解，自动生成构造器注入 VisitorAuditLogRepository
import lombok.RequiredArgsConstructor;
// 引入 Lombok 日志门面生成注解
import lombok.extern.slf4j.Slf4j;
// 引入审计流水 JPA 实体类（同模块 entity/VisitorAuditLogEntity.java）
import me.eneisyou.jaxp.svc_visitor_jpa.entity.VisitorAuditLogEntity;
// 引入审计流水 JPA 仓储接口（同模块 repository/VisitorAuditLogRepository.java）
import me.eneisyou.jaxp.svc_visitor_jpa.repository.VisitorAuditLogRepository;
// 引入 Spring 通用组件注册注解
import org.springframework.stereotype.Component;
// 引入 Spring 事务传播行为枚举（本类使用 REQUIRES_NEW 挂起外层事务并开启独立子事务）
import org.springframework.transaction.annotation.Propagation;
// 引入 Spring 声明式事务注解
import org.springframework.transaction.annotation.Transactional;

// 引入 JDK UTC 时间戳类型 Instant，写入审计表非空 created_at 列
import java.time.Instant;
// 引入 JDK List 集合，承载审计流水检索结果
import java.util.List;

/**
 * 【文件定位】访客独立子事务审计管理器（{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/manager/VisitorAuditManager.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 独立事务管理（Manager）层。
 * - 【作用与原理】
 *   将写入 {@code visitor.t_visitor_audit_log} 表的操作拆到独立于 {@code VisitorService} 之外的 Spring Bean 中，
 *   并在 [#recordAudit] 上标注 {@code @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)}：
 *   即使外层 {@code VisitorService#submitMessage} 主事务因触发 429 限流或异常回滚，本方法在独立新数据库连接上
 *   经 {@code JpaTransactionManager} 提交的审计记录依然完整保留。
 * - 【依赖来源】
 *   - {@code auditLogRepository}：同模块 {@code repository/VisitorAuditLogRepository.java}，由 Spring Data JPA 启动时自动生成动态代理 Bean；
 *   - 主要调用方：{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java} 与
 *     {@code spring/svc_visitor_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_jpa/VisitorServiceTest.java}。
 * - 【避坑提醒】
 *   【规则级别】《框架强制》 绝不能把 {@code recordAudit} 合并回 {@code VisitorService} 内部并用 {@code this.recordAudit(...)} 自调用！
 *   同类内部自调用会绕过 Spring 动态代理对象，导致 {@code Propagation.REQUIRES_NEW} 静默失效，外层一回滚审计记录就会一起丢失。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志记录器 `log`，输出独立事务落库后的主键、追踪编号与当前线程。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：注册为独立于 `VisitorService` 的 Spring 单例 Bean，保证跨 Bean 调用必经事务代理；
//   等效于 `@Service`，作为纯事务管理基础设施组件用 `@Component` 更准确。
// 【规则级别】《框架强制》 独立 Bean 隔离是保证 `REQUIRES_NEW` 代理生效的前提。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成单参构造器供 Spring 自动注入 `VisitorAuditLogRepository`。
@RequiredArgsConstructor
public class VisitorAuditManager {

    // 审计表 `visitor.t_visitor_audit_log` 的 JPA 仓储代理（定义于同模块 `repository/VisitorAuditLogRepository.java`）
    private final VisitorAuditLogRepository auditLogRepository;

    // =========================================================================
    // 【分区】一、独立子事务写入审计流水（Propagation.REQUIRES_NEW）
    // =========================================================================

    /**
     * 【作用与原理】挂起外层事务并在独立新数据库连接上开启全新 JPA 事务，调用 {@code saveAndFlush} 立即发出 {@code INSERT}
     * 写入 {@code visitor.t_visitor_audit_log} 并于方法返回时提交，与外层主事务的提交或回滚彻底隔离。
     *
     * @param action    业务动作标识（如 {@code "SUBMIT_MESSAGE"}，由 {@code VisitorService#submitMessage} 或测试传入）
     * @param outcome   处理结果标识（如 {@code "ACCEPTED"} 或 {@code "REJECTED_RATE_LIMIT"}）
     * @param clientKey 请求来源客户端标识（取自 {@code X-Forwarded-For} 首段或远端 IP）
     * @param traceId   从 {@code VisitorTraceContext#currentTraceId()} 读取的全链路追踪编号
     * @param detail    脱敏后的中文说明（超过 500 字符自动截断，严禁包含访客隐私联系方式 {@code contact}）
     * @return 已在独立子事务中提交并回填好数据库自增主键的 {@link VisitorAuditLogEntity}
     */
    // 【注解】@Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)（来自 Spring Transactions）：
    //   1. 作用与效果：先挂起外层事务 A，向 HikariCP 新借一条连接开启独立事务 B；事务 B 提交归还连接后再恢复事务 A。
    //   2. 等效替代：使用 `TransactionTemplate` 显式设置 `PROPAGATION_REQUIRES_NEW` 编程式执行；注解配合独立 Bean 更清晰易维护。
    // 【避坑提醒】每层 `REQUIRES_NEW` 会额外占用 1 条数据库连接，需配合外层 `@ConcurrencyLimit(20)` 防止高并发耗尽连接池。
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public VisitorAuditLogEntity recordAudit(
            // 业务动作标识（对应列 `visitor.t_visitor_audit_log.action`，类型为 JDK String，如 `"SUBMIT_MESSAGE"`）
            String action,
            // 处理结果状态（对应列 `visitor.t_visitor_audit_log.outcome`，类型为 JDK String，如 `"ACCEPTED"` 或 `"REJECTED_RATE_LIMIT"`）
            String outcome,
            // 请求来源客户端标识（对应列 `visitor.t_visitor_audit_log.client_key`，类型为 JDK String，由 `VisitorService#submitMessage` 传入）
            String clientKey,
            // 全链路追踪编号（对应列 `visitor.t_visitor_audit_log.trace_id`，类型为 JDK String，源自 `VisitorTraceContext.java`）
            String traceId,
            // 脱敏中文审计说明（对应列 `visitor.t_visitor_audit_log.detail`，类型为 JDK String，写入前经 `truncate(detail, 500)` 对齐列宽）
            String detail
    ) {
        // 构造待持久化的 JPA 审计实体（定义于同模块 entity/VisitorAuditLogEntity.java）
        VisitorAuditLogEntity entity = new VisitorAuditLogEntity();
        entity.setAction(action);
        entity.setOutcome(outcome);
        entity.setClientKey(clientKey);
        entity.setTraceId(traceId);
        // 安全截断到 500 字符以内，防止超长文案导致独立审计事务插库失败
        entity.setDetail(truncate(detail, 500));
        entity.setCreatedAt(Instant.now());

        // 调用 saveAndFlush 立即发出 INSERT SQL，在方法返回前完成约束检查并拿到数据库自增主键
        VisitorAuditLogEntity saved = auditLogRepository.saveAndFlush(entity);
        log.info("[VisitorAudit][JPA][REQUIRES_NEW] 独立事务审计已落库 id={} action={} outcome={} traceId={} thread={}",
                saved.getId(), saved.getAction(), saved.getOutcome(), saved.getTraceId(), Thread.currentThread());
        return saved;
    }

    // =========================================================================
    // 【分区】二、审计流水只读查询方法
    // =========================================================================

    /**
     * 【作用与原理】按全链路追踪编号倒序查询已提交的审计流水，命中联合索引 {@code idx_visitor_audit_log_trace_created}。
     *
     * @param traceId 待检索的全链路追踪编号（对应列 {@code visitor.t_visitor_audit_log.trace_id}，由排障或单元测试传入）
     * @return 按 {@code created_at DESC, id DESC} 排列的 {@link VisitorAuditLogEntity} 列表
     */
    // 【注解】@Transactional(readOnly = true)（来自 Spring Transactions）：开启只读事务，提示 Hibernate 跳过脏检查快照创建。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByTraceId(
            // 全链路追踪编号（对应列 `visitor.t_visitor_audit_log.trace_id`，类型为 JDK String）
            String traceId
    ) {
        return auditLogRepository.findByTraceIdOrderByCreatedAtDescIdDesc(traceId);
    }

    /**
     * 【作用与原理】按客户端来源标识倒序查询该访客名下全部审计流水，方便排查高频刷接口来源。
     *
     * @param clientKey 待检索的客户端来源标识（对应列 {@code visitor.t_visitor_audit_log.client_key}）
     * @return 按 {@code created_at DESC, id DESC} 排列的 {@link VisitorAuditLogEntity} 列表
     */
    // 【注解】@Transactional(readOnly = true)：开启只读事务读取已提交的审计记录。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByClientKey(
            // 请求来源客户端标识（对应列 `visitor.t_visitor_audit_log.client_key`，类型为 JDK String）
            String clientKey
    ) {
        return auditLogRepository.findByClientKeyOrderByCreatedAtDescIdDesc(clientKey);
    }

    // 内部安全截断辅助方法：把说明文字限制在 `detail VARCHAR(500)` 列宽内
    private String truncate(
            // 待写入的原始审计说明文本（可为 null）
            String raw,
            // 数据库列最大允许字符数（固定传 500，对应 `003-add-visitor-audit-log.yml`）
            int maxLen
    ) {
        if (raw == null || raw.length() <= maxLen) {
            return raw;
        }
        return raw.substring(0, maxLen);
    }
}
