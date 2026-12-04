package me.eneisyou.sp_svc_visitor_jpa.manager;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.sp_svc_visitor_jpa.entity.VisitorAuditLogEntity;
import me.eneisyou.sp_svc_visitor_jpa.repository.VisitorAuditLogRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * 【文件定位】访客独立子事务审计管理器（sp_svc_visitor_jpa/.../manager/VisitorAuditManager.java）
 * <p>
 * - 所属层级：微服务独立事务管理层（{@code Propagation.REQUIRES_NEW} 核心组件）。
 * - 【作用与原理】
 *   将写入审计表 {@code t_visitor_audit_log} 的数据库操作抽离到一个独立的 Spring Bean 中，
 *   并在 {@link #recordAudit} 上声明 {@code @Transactional(propagation = Propagation.REQUIRES_NEW)}。
 *   当外层业务方法 {@code VisitorService#submitMessage} 因为触发防刷限流抛出 429 异常、导致外层事务整体回滚时，
 *   本方法已经在新开启的独立数据库连接和事务中将拦截审计记录提交保存，绝不会跟着外层事务一起撤销。
 * - 【依赖来源】
 *   通过构造器注入 {@link VisitorAuditLogRepository}（定义在同模块 {@code repository/VisitorAuditLogRepository.java}，
 *   应用启动时由 Spring Data JPA 自动生成代理实现类并注册为 Spring Bean）。
 * - 【调用链路】
 *   {@code VisitorService#submitMessage}（外层事务 A）
 *   -> 跨 Bean 经由 Spring 事务代理调用本类 {@link #recordAudit}（挂起事务 A，开启独立事务 B 并立即提交，再恢复事务 A）
 *   -> {@link VisitorAuditLogRepository#saveAndFlush} 写入 {@code visitor.t_visitor_audit_log}。
 * - 【避坑提醒】为什么 {@code REQUIRES_NEW} 必须写在独立的 {@code VisitorAuditManager} Bean 里，而不能写在 {@code VisitorService} 内部？
 *   因为 Spring 的 {@code @Transactional} 依靠动态代理对象在方法外部拦截调用来管理事务。
 *   如果把 {@code recordAudit} 直接写在 {@code VisitorService} 里并用 {@code this.recordAudit(...)} 内部自调用，
 *   调用会绕过 Spring 动态代理对象，导致 {@code Propagation.REQUIRES_NEW} 彻底失效！外层一抛 429 回滚，审计记录也会跟着消失。
 *   拆成独立的 {@code VisitorAuditManager} 后，每次调用都必须穿过 Spring 代理边界，独立子事务才能稳定生效。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成 `private static final Logger log`，用于记录独立子事务提交后的主键、追踪编号与当前虚拟线程。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：将本类注册为独立于 `VisitorService` 的 Spring 单例 Bean。
// 【规则级别】[框架强制] 只有作为独立的 Spring Bean 被其他 Bean 调用，Spring AOP 事务代理才能拦截进入并执行 `REQUIRES_NEW` 挂起与新建事务逻辑。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：为唯一的 `final` 字段 `auditLogRepository` 自动生成构造器，交给 Spring 完成构造器注入。
@RequiredArgsConstructor
public class VisitorAuditManager {

    // 【依赖来源】定义在 `sp_svc_visitor_jpa/.../repository/VisitorAuditLogRepository.java`，由 Spring Data JPA 启动时自动代理并注册进容器。
    private final VisitorAuditLogRepository auditLogRepository;

    // =========================================================================
    // 【分区】一、独立子事务写入审计流水（REQUIRES_NEW）
    // =========================================================================

    /**
     * 【作用与原理】在一个全新独立的数据库事务中写入一条风控或操作审计记录，并在返回前立即提交保存，不受外层事务提交或回滚影响。
     *
     * @param action    业务动作代码（例如 {@code SUBMIT_MESSAGE}）
     * @param outcome   执行结果代码（例如 {@code ACCEPTED} 或 {@code REJECTED_RATE_LIMIT}）
     * @param clientKey 请求来源客户端标识（通常为提取后的真实客户端地址）
     * @param traceId   从 Java 25 {@code ScopedValue} 读取的当前请求追踪编号
     * @param detail    脱敏后的中文说明（严禁包含访客隐私联系方式）
     * @return 已在独立子事务中提交保存并带有数据库自增主键的审计实体
     */
    // 【注解】@Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)（来自 Spring Framework）：
    //   要求 Spring 事务管理器先把外层事务 A 暂时挂起，从连接池再借一条新连接开启全新的事务 B；
    //   事务 B 写入审计表并立刻提交释放连接，之后再恢复外层事务 A。即使事务 A 紧接着抛出 429 异常回滚，事务 B 的记录也已安全保存在数据库中。
    // 【避坑提醒】高并发场景下，每层 `REQUIRES_NEW` 会额外占用一条数据库连接池连接，因此在 `VisitorService#submitMessage` 上
    //   配合了 `@ConcurrencyLimit(20)` 控制并发上限，防止同时挂起过多外层事务导致连接池耗尽死锁。
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public VisitorAuditLogEntity recordAudit(
            String action,
            String outcome,
            String clientKey,
            String traceId,
            String detail
    ) {
        VisitorAuditLogEntity entity = new VisitorAuditLogEntity();
        entity.setAction(action);
        entity.setOutcome(outcome);
        entity.setClientKey(clientKey);
        entity.setTraceId(traceId);
        entity.setDetail(truncate(detail, 500));
        entity.setCreatedAt(Instant.now());

        // 【作用与原理】调用 `saveAndFlush` 立即向数据库发出 INSERT 语句，确保在独立子事务提交前就完成约束检查并拿到自增主键。
        VisitorAuditLogEntity saved = auditLogRepository.saveAndFlush(entity);
        log.info("[VisitorAudit][JPA][REQUIRES_NEW] 独立事务审计已落库 id={} action={} outcome={} traceId={} thread={}",
                saved.getId(), saved.getAction(), saved.getOutcome(), saved.getTraceId(), Thread.currentThread());
        return saved;
    }

    // =========================================================================
    // 【分区】二、只读查询审计流水（按追踪编号或客户端来源反查）
    // =========================================================================

    /**
     * 【作用与原理】按请求追踪编号查询已经提交保存的审计流水列表（按时间倒序），用于集成测试核验或线上排查风控过程。
     */
    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：声明本查询方法运行在只读事务中，
    //   提示 Hibernate 跳过脏检查快照创建，降低查询时的内存与 CPU 开销。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByTraceId(String traceId) {
        return auditLogRepository.findByTraceIdOrderByCreatedAtDescIdDesc(traceId);
    }

    /**
     * 【作用与原理】按客户端来源标识查询该访客名下的全部审计记录，用于核对同一来源触发限流后的完整记录。
     */
    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：开启只读事务查询已提交的审计记录，与上方写方法形成清晰的读写边界。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByClientKey(String clientKey) {
        return auditLogRepository.findByClientKeyOrderByCreatedAtDescIdDesc(clientKey);
    }

    /**
     * 【作用与原理】安全截断超长说明文本，避免写入长度超过数据库列 `detail VARCHAR(500)` 上限导致审计写入失败。
     */
    private String truncate(String raw, int maxLen) {
        if (raw == null || raw.length() <= maxLen) {
            return raw;
        }
        return raw.substring(0, maxLen);
    }
}
