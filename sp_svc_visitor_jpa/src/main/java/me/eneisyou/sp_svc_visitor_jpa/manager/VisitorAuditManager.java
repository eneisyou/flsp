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
 * 【L1 文件定位】访客独立子事务审计管理器（JPA 版，{@code Propagation.REQUIRES_NEW} 核心教学组件）
 * <p>
 * - 职责：把写入 {@code t_visitor_audit_log} 审计表的操作独立封装进一个单独的 Spring Bean，并通过
 *   {@code @Transactional(propagation = Propagation.REQUIRES_NEW)} 保证无论外层业务事务成功提交还是抛异常回滚，
 *   这里的每一条审计流水都能在自己的独立数据库连接上立刻提交落盘。
 * - 【Spring 事务高频面试与生产踩坑：为什么必须拆成独立的 {@code VisitorAuditManager} Bean？】
 *   因为 Spring 的 {@code @Transactional} 是通过动态代理在对象外部套上一层事务拦截逻辑来实现的！
 *   如果你贪图省事，把 {@code recordAudit} 写在 {@code VisitorService} 内部，然后在 {@code submitMessage} 里直接用
 *   {@code this.recordAudit(...)} 调用自己，这次调用根本不会经过 Spring 代理对象，{@code Propagation.REQUIRES_NEW}
 *   会静悄悄地彻底失效！结果外层一抛 429 限流异常回滚，审计日志也会跟着一起回滚消失得无影无踪。
 *   把独立子事务拆进 {@code manager/VisitorAuditManager} 后，调用链必须跨过 Spring 代理进入本 Bean，事务隔离 100% 生效！
 * - 上下游引用：由 {@code VisitorService#submitMessage} 在正常提交或触发 429 限流拦截前调用，底层写入 {@code VisitorAuditLogRepository}。
 */
// 【注解】@Slf4j：Lombok 编译期日志注解，自动生成静态只读日志记录器 log，方便在审计流水写入前后输出追踪码与执行线程信息。
//   开启 Java 25 虚拟线程后，透过这里打印的日志还能直观核对独立子事务是否同样运行在轻量级虚拟线程之上。
@Slf4j
// 【注解】@Component：将本类注册为受 Spring 容器管理的独立单例组件，专门用来隔离开外层 VisitorService 的事务代理边界。
//   正因为它是独立于 VisitorService 之外的另一个 Spring Bean，从 VisitorService 调用它的方法时必定经过事务代理拦截，绝不会出现同类自调用失效。
@Component
// 【注解】@RequiredArgsConstructor：Lombok 编译期注解，为下方唯一的 final 仓储依赖自动生成构造器，让 Spring 在启动时自动完成构造器注入。
//   这样能保证依赖在对象创建后不可更改，也比在字段上到处贴 @Autowired 更清晰易测。
@RequiredArgsConstructor
public class VisitorAuditManager {

    private final VisitorAuditLogRepository auditLogRepository;

    /**
     * 在全新独立的数据库事务里记录一条访客风控或提交审计流水，调用结束即刻提交，不受外层事务成败影响。
     *
     * @param action    业务动作标识（例如 {@code SUBMIT_MESSAGE}）
     * @param outcome   执行结果标识（例如 {@code ACCEPTED} 或 {@code REJECTED_RATE_LIMIT}）
     * @param clientKey 请求来源客户端标识（通常是反代透传后的客户端地址）
     * @param traceId   从 Java 25 {@code ScopedValue} 读取的全链路追踪码
     * @param detail    脱敏后的中文说明（严禁包含访客隐私联系方式）
     * @return 已经独立提交落库并带上数据库自增主键的审计实体
     */
    // 【注解】@Transactional：配置 propagation = Propagation.REQUIRES_NEW 和 rollbackFor = Exception.class，是本服务事务教学的核心亮点。
    //   当外层 VisitorService 已经开启事务 A 并调用本方法时，Spring 事务管理器会先把外层事务 A 暂时挂起，再向连接池借一条新连接开启全新的事务 B；
    //   事务 B 把记录写进 t_visitor_audit_log 并立刻提交释放连接，随后恢复事务 A——哪怕事务 A 紧接着抛出 429 异常回滚，事务 B 的审计记录也已经铁板钉钉落盘！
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

        // 使用 saveAndFlush 立即把 INSERT 发往数据库，确保本独立子事务提交前就完成所有约束校验并拿到真实自增主键。
        VisitorAuditLogEntity saved = auditLogRepository.saveAndFlush(entity);
        log.info("[VisitorAudit][JPA][REQUIRES_NEW] 独立事务审计已落库 id={} action={} outcome={} traceId={} thread={}",
                saved.getId(), saved.getAction(), saved.getOutcome(), saved.getTraceId(), Thread.currentThread());
        return saved;
    }

    /**
     * 按全链路追踪码查询已落库的审计流水列表，供测试或运维排查核对独立子事务是否成功留存记录。
     */
    // 【注解】@Transactional：开启 readOnly = true 只读事务查询审计流水，提示 Hibernate 无需为结果对象维护脏检查快照，
    //   同时避免在只读查询上占用多余的写事务资源，养成读写方法清晰分界的良好工程习惯。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByTraceId(String traceId) {
        return auditLogRepository.findByTraceIdOrderByCreatedAtDescIdDesc(traceId);
    }

    /**
     * 按客户端标识查询该访客名下的全部审计记录，用于验证同一来源反复触发限流后的留痕明细。
     */
    // 【注解】@Transactional：声明本查询方法运行在只读事务中，与写方法形成清晰对照，减少 ORM 快照内存开销并提升查询吞吐。
    //   配合外层的独立子事务写入，方法返回的结果全部来自数据库已经正式提交的真实持久化数据。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByClientKey(String clientKey) {
        return auditLogRepository.findByClientKeyOrderByCreatedAtDescIdDesc(clientKey);
    }

    private String truncate(String raw, int maxLen) {
        if (raw == null || raw.length() <= maxLen) {
            return raw;
        }
        return raw.substring(0, maxLen);
    }
}
