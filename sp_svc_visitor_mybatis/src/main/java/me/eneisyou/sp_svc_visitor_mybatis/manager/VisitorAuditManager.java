package me.eneisyou.sp_svc_visitor_mybatis.manager;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.sp_svc_visitor_mybatis.entity.VisitorAuditLogEntity;
import me.eneisyou.sp_svc_visitor_mybatis.mapper.VisitorAuditLogMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * 【L1 文件定位】访客独立子事务审计管理器（纯 MyBatis 版，{@code Propagation.REQUIRES_NEW} 核心教学组件）
 * <p>
 * - 职责：在没有任何 JPA/Hibernate 依赖的纯 MyBatis + Spring JDBC（{@code DataSourceTransactionManager}）环境下，
 *   把写入 {@code t_visitor_audit_log} 审计表的动作独立封装进一个单独的 Spring Bean，并通过
 *   {@code @Transactional(propagation = Propagation.REQUIRES_NEW)} 实现“外层主事务回滚，内层审计事务照常提交”。
 * - 【跨持久层事务原理教学】
 *   很多初学者误以为 {@code @Transactional} 和 {@code Propagation.REQUIRES_NEW} 必须配 JPA 才能用——其实完全不是！
 *   Spring 事务抽象（{@code PlatformTransactionManager}）与持久层彻底解耦：JPA 版底层由 {@code JpaTransactionManager}
 *   驱动，而本纯 MyBatis 版底层由轻量的 {@code DataSourceTransactionManager} 驱动；只要同样把独立子事务放在独立 Bean
 *   里避免同类自调用，{@code REQUIRES_NEW} 挂起外层连接、新借连接独立提交的机制一模一样、100% 生效！
 * - 上下游引用：由 {@code VisitorService#submitMessage} 跨 Bean 调用，底层通过 {@link VisitorAuditLogMapper} 执行 SQL 插入与查询。
 */
// 【注解】@Slf4j：Lombok 编译期日志注解，生成 SLF4J 日志记录器用于输出每条独立子事务审计落盘后的主键、追踪码与虚拟线程名。
//   便于在运行日志里直观对照 JPA 版与 MyBatis 版在 REQUIRES_NEW 下的完全一致行为。
@Slf4j
// 【注解】@Component：将本类注册为独立于 VisitorService 之外的 Spring 单例 Bean，从架构层面彻底杜绝同类内部 this 调用绕过事务代理的经典坑。
//   只要调用方经由 Spring 注入的 visitorAuditManager 引用来调用下方方法，@Transactional(REQUIRES_NEW) 代理拦截就必然触发。
@Component
// 【注解】@RequiredArgsConstructor：Lombok 编译期注解，为唯一的 final 依赖 auditLogMapper 自动生成构造器，让 Spring 在启动时完成构造器注入。
//   保证映射器依赖不可变，也让本类在编写单元测试时清晰可控。
@RequiredArgsConstructor
public class VisitorAuditManager {

    private final VisitorAuditLogMapper auditLogMapper;

    /**
     * 在全新独立的 JDBC 数据库事务里写入一条访客审计流水并立刻提交，不受外层主业务事务回滚影响。
     *
     * @param action    业务动作标识（如 {@code SUBMIT_MESSAGE}）
     * @param outcome   执行结果标识（如 {@code ACCEPTED} 或 {@code REJECTED_RATE_LIMIT}）
     * @param clientKey 请求来源客户端标识
     * @param traceId   从 Java 25 {@code ScopedValue} 读取的全链路追踪码
     * @param detail    脱敏后的中文说明（严禁包含访客隐私联系方式）
     * @return 已经独立提交落库并由 MyBatis 回填好自增主键的审计实体
     */
    // 【注解】@Transactional：显式配置 propagation = Propagation.REQUIRES_NEW 与 rollbackFor = Exception.class，驱动独立子事务提交。
    //   外层 VisitorService 已经开启 JDBC 事务 A 时，DataSourceTransactionManager 会先挂起事务 A 的数据库连接，
    //   再从 HikariCP 借一条新连接开启事务 B 写入 t_visitor_audit_log 并马上提交归还；随后外层事务 A 即使抛 429 异常回滚，这条审计记录也已经安全落盘！
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public VisitorAuditLogEntity recordAudit(
            String action,
            String outcome,
            String clientKey,
            String traceId,
            String detail
    ) {
        VisitorAuditLogEntity entity = VisitorAuditLogEntity.builder()
                .action(action)
                .outcome(outcome)
                .clientKey(clientKey)
                .traceId(traceId)
                .detail(truncate(detail, 500))
                .createdAt(Instant.now())
                .build();

        auditLogMapper.insert(entity);
        log.info("[VisitorAudit][MyBatis][REQUIRES_NEW] 独立事务审计已落库 id={} action={} outcome={} traceId={} thread={}",
                entity.getId(), entity.getAction(), entity.getOutcome(), entity.getTraceId(), Thread.currentThread());
        return entity;
    }

    /**
     * 按全链路追踪码查询已提交落库的审计流水列表，供测试或运维核查独立子事务留存证据。
     */
    // 【注解】@Transactional：将纯查询方法显式标记为 readOnly = true 只读事务，在 JDBC 层会把连接设置为只读提示并规范事务边界。
    //   虽然 MyBatis 没有 Hibernate 一级脏检查快照，但数据库与只读路由代理依然能从只读事务标记中获益。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByTraceId(String traceId) {
        return auditLogMapper.findByTraceIdOrderByCreatedAtDescIdDesc(traceId);
    }

    /**
     * 按客户端来源键查询该访客名下的全部审计流水，方便追踪高频请求来源。
     */
    // 【注解】@Transactional：使用只读事务模式执行客户端审计流水查询，与上方写方法形成清晰的读写事务边界分层。
    //   返回的全部记录均为数据库里已经真实提交的数据。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByClientKey(String clientKey) {
        return auditLogMapper.findByClientKeyOrderByCreatedAtDescIdDesc(clientKey);
    }

    private String truncate(String raw, int maxLen) {
        if (raw == null || raw.length() <= maxLen) {
            return raw;
        }
        return raw.substring(0, maxLen);
    }
}
