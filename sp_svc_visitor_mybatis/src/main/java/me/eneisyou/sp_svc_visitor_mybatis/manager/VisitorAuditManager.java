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
 * 【文件定位】访客独立子事务审计管理器（sp_svc_visitor_mybatis/.../manager/VisitorAuditManager.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 独立事务管理组件层（{@code Propagation.REQUIRES_NEW} 核心组件）。
 * - 【作用与原理】
 *   在完全不含 JPA/Hibernate 的纯 MyBatis + Spring JDBC（{@code DataSourceTransactionManager}）环境中，
 *   将写入 {@code t_visitor_audit_log} 表的逻辑封装在独立于 {@code VisitorService} 之外的 Spring Bean 中，
 *   配合 {@code @Transactional(propagation = Propagation.REQUIRES_NEW)} 实现“外层主事务回滚，内层审计记录仍然独立提交”。
 * - 【依赖来源】
 *   1. 本类标注 {@code @Component}，由启动类的包扫描自动注册为 Spring 单例 Bean，并由 Spring 事务代理包装后注入到 {@code VisitorService}；
 *   2. 构造器依赖的 {@link VisitorAuditLogMapper} 定义在 {@code mapper/VisitorAuditLogMapper.java}，
 *      因贴有 {@code @Mapper}，在应用启动时由 MyBatis Spring Boot 4 自动配置生成动态代理 Bean 并注册到容器；
 *   3. 底层事务管理器由 {@code mybatis-spring-boot-starter} 间接引入的 Spring JDBC 自动配置注册为 {@code DataSourceTransactionManager}。
 * - 【调用链路】
 *   {@code VisitorService#submitMessage}（运行在主事务 A 中）-> 跨 Bean 调用本类代理对象的 {@link #recordAudit}
 *   -> Spring 挂起事务 A 的连接，向连接池新借一条连接开启事务 B -> {@code VisitorAuditLogMapper#insert} 写入并立即提交事务 B
 *   -> 恢复事务 A；此时就算外层抛 429 异常回滚事务 A，事务 B 写入的审计记录依然完好保存在数据库中。
 * - 【对比学习】
 *   {@code @Transactional} 和 {@code Propagation.REQUIRES_NEW} 属于 Spring 的通用事务抽象（{@code PlatformTransactionManager}），
 *   并不依赖 JPA：在 {@code sp_svc_visitor_jpa} 里由 {@code JpaTransactionManager} 执行，在本模块里由轻量的 {@code DataSourceTransactionManager} 执行，
 *   两者的事务挂起、新借连接与独立提交效果完全一致。
 * - 【避坑提醒】
 *   【规则级别】[框架强制] 绝对不能把 {@code recordAudit} 方法直接写回 {@code VisitorService} 内部并通过 {@code this.recordAudit(...)} 调用！
 *   同类内部直接调用会绕过 Spring 生成的事务代理对象，导致 {@code REQUIRES_NEW} 彻底失效，审计记录会跟着外层事务一起回滚消失。
 */
// 【注解】@Slf4j（Lombok）：编译期自动生成 private static final Logger log，用于打印独立子事务审计写入后的主键、追踪编号与当前线程。
@Slf4j
// 【注解】@Component（Spring Framework）：将本类注册为独立于 VisitorService 的 Spring 单例 Bean，确保跨 Bean 调用必定经过事务代理。
// 【规则级别】[框架强制] 独立子事务方法拆入单独 Bean，是防止同类自调用导致 @Transactional 失效的标准做法。
@Component
// 【注解】@RequiredArgsConstructor（Lombok）：为下方的 final 字段 auditLogMapper 自动生成单参构造器，供 Spring 启动时执行构造器注入。
@RequiredArgsConstructor
public class VisitorAuditManager {

    // 【依赖来源】由 MyBatis 自动扫描 mapper/VisitorAuditLogMapper.java 上的 @Mapper 后创建的代理 Bean，经构造器自动注入。
    private final VisitorAuditLogMapper auditLogMapper;

    // =========================================================================
    // 【分区】一、独立子事务写入审计流水（REQUIRES_NEW）
    // =========================================================================

    /**
     * 【作用与原理】在全新的独立 JDBC 数据库事务中写入一条访客审计流水并立即提交，完全不受外层主业务事务回滚的影响。
     * 【数据流向】参数组装为 {@link VisitorAuditLogEntity}（{@code detail} 截断在 500 字符以内）
     * -> {@link VisitorAuditLogMapper#insert} 插入数据库并回填自增 {@code id} -> 事务提交并返回实体。
     *
     * @param action    业务动作标识（如 {@code SUBMIT_MESSAGE}）
     * @param outcome   执行结果标识（如 {@code ACCEPTED} 或 {@code REJECTED_RATE_LIMIT}）
     * @param clientKey 请求来源客户端标识
     * @param traceId   从 Java 25 {@code ScopedValue} 读取的全链路追踪编号
     * @param detail    脱敏后的中文说明（严禁包含访客隐私联系方式）
     * @return 已独立提交并由 MyBatis 回填好自增主键的审计实体
     */
    // 【注解】@Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)（Spring 事务注解）：
    //   1. propagation = REQUIRES_NEW：无论外层是否已有活跃事务，都先挂起外层事务，另借一条连接开启全新独立事务；
    //   2. rollbackFor = Exception.class：明确规定遇到任何受检或非受检异常都回滚本子事务本身，不留半截脏状态。
    // 【避坑提醒】REQUIRES_NEW 会在外层事务尚未归还连接时额外占用一条数据库连接，因此务必保持本方法短平快，切忌在内部调用耗时外部网络接口，
    //   高并发下也要配合连接池大小与 @ConcurrencyLimit 控制并发，防止连接池被内外层互相等待耗尽。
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
        log.info("[VisitorAudit][MyBatis][REQUIRES_NEW] 独立事务审计已写入数据库 id={} action={} outcome={} traceId={} thread={}",
                entity.getId(), entity.getAction(), entity.getOutcome(), entity.getTraceId(), Thread.currentThread());
        return entity;
    }

    // =========================================================================
    // 【分区】二、审计流水只读查询方法
    // =========================================================================

    /**
     * 【作用与原理】按全链路追踪编号倒序查询已提交的审计流水，供运维排查或自动化测试核验独立子事务留存证据。
     */
    // 【注解】@Transactional(readOnly = true)（Spring 事务注解）：标记为只读事务，向 JDBC 连接与读写分离代理传递只读提示。
    // 【规则级别】[工程规范] 纯查询方法统一声明只读事务，使读写边界一目了然。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByTraceId(String traceId) {
        return auditLogMapper.findByTraceIdOrderByCreatedAtDescIdDesc(traceId);
    }

    /**
     * 【作用与原理】按客户端来源标识倒序查询该访客触发的全部审计流水，便于排查高频刷接口行为。
     */
    // 【注解】@Transactional(readOnly = true)（Spring 事务注解）：以只读事务执行查询，只读取已真实提交的数据。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByClientKey(String clientKey) {
        return auditLogMapper.findByClientKeyOrderByCreatedAtDescIdDesc(clientKey);
    }

    /**
     * 【作用与原理】将审计摘要裁剪到数据库列宽 {@code VARCHAR(500)} 以内，避免超长文本导致独立审计事务插入失败。
     */
    private String truncate(String raw, int maxLen) {
        if (raw == null || raw.length() <= maxLen) {
            return raw;
        }
        return raw.substring(0, maxLen);
    }
}
