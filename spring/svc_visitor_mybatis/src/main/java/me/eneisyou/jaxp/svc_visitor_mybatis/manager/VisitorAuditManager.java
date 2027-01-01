// 声明本类所属包路径，位于纯 MyBatis 访客业务模块的通用能力管理（Manager）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.manager;

// 引入 Lombok 必需参数构造器注解，自动生成构造器注入 VisitorAuditLogMapper
import lombok.RequiredArgsConstructor;
// 引入 Lombok 日志门面生成注解
import lombok.extern.slf4j.Slf4j;
// 引入访客审计流水实体类（同模块 entity/VisitorAuditLogEntity.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.entity.VisitorAuditLogEntity;
// 引入访客审计流水 MyBatis Mapper 动态代理接口（同模块 mapper/VisitorAuditLogMapper.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.mapper.VisitorAuditLogMapper;
// 引入 Spring 通用组件注册注解
import org.springframework.stereotype.Component;
// 引入 Spring 事务传播行为枚举（本类核心使用 REQUIRES_NEW 挂起外层事务开启全新独立子事务）
import org.springframework.transaction.annotation.Propagation;
// 引入 Spring 声明式事务注解
import org.springframework.transaction.annotation.Transactional;

// 引入 JDK UTC 时间戳类型 Instant，写入审计表非空 created_at 列
import java.time.Instant;
// 引入 JDK List 集合，承载审计流水查询结果
import java.util.List;

/**
 * 【文件定位】访客独立子事务审计管理器（{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/manager/VisitorAuditManager.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 独立事务管理（Manager）层。
 * - 【作用与原理】
 *   在完全不含 JPA/Hibernate 的纯 MyBatis + Spring JDBC（{@code DataSourceTransactionManager}）环境下，
 *   将写入 {@code visitor.t_visitor_audit_log} 表的动作独立拆分到本 Spring Bean 中，并标注
 *   {@code @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)}：
 *   即使外层 {@code VisitorService#submitMessage} 主事务因触发 429 限流或中途异常而整体回滚，
 *   本方法在独立新数据库连接上提交的审计记录依然完整保留在数据库中。
 * - 【依赖来源】
 *   - {@code VisitorAuditLogMapper}：同模块 {@code mapper/VisitorAuditLogMapper.java}，由 {@code mybatis-spring-boot-starter} 自动注册动态代理 Bean；
 *   - 底层事务管理器：由 Spring JDBC 自动装配的 {@code DataSourceTransactionManager}；
 *   - 主要调用方：{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java} 与
 *     {@code spring/svc_visitor_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_mybatis/VisitorServiceTest.java}。
 * - 【调用链路】
 *   {@code VisitorService#submitMessage}（活跃主事务 A，占用连接 1） -&gt; 跨 Bean 调用本类代理对象的 [#recordAudit]
 *   -&gt; Spring 挂起事务 A，向 HikariCP 连接池新借连接 2 开启独立子事务 B -&gt; {@code VisitorAuditLogMapper#insert} 写入并立即 COMMIT 事务 B、归还连接 2
 *   -&gt; 恢复主事务 A（继续使用连接 1）；此时若主事务 A 抛异常回滚，事务 B 已独立落盘不受任何影响。
 * - 【对比学习】
 *   {@code @Transactional} 与 {@code Propagation.REQUIRES_NEW} 是 Spring 统一的 {@code PlatformTransactionManager} 抽象，不依赖 JPA：
 *   对照组 {@code spring/svc_visitor_jpa/.../manager/VisitorAuditManager.java} 由 {@code JpaTransactionManager} 驱动，本类由 {@code DataSourceTransactionManager} 驱动，效果完全一致。
 * - 【避坑提醒】
 *   【规则级别】《框架强制》 严禁把 {@code recordAudit} 合并回 {@code VisitorService} 类内并用 {@code this.recordAudit(...)} 自调用！
 *   同类自调用会绕过 Spring AOP 事务代理，导致 {@code REQUIRES_NEW} 失效，审计记录会随外层主事务一起被回滚删除。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成 `private static final Logger log`，打印独立事务提交后的主键、追踪编号与当前线程。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：将本类注册为独立于 `VisitorService` 的 Spring 单例 Bean，保证跨 Bean 调用必然经过 Spring 事务代理；
//   等效于 `@Service`，但作为纯事务审计管理组件用 `@Component` 更准确。
// 【规则级别】《框架强制》 必须拆分为独立 Bean 才能确保 `REQUIRES_NEW` 代理生效。
@Component
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成单参构造器供 Spring 自动注入 `VisitorAuditLogMapper`。
@RequiredArgsConstructor
public class VisitorAuditManager {

    // 审计表 `visitor.t_visitor_audit_log` 的 MyBatis 动态代理接口（定义于同模块 `mapper/VisitorAuditLogMapper.java`）
    private final VisitorAuditLogMapper auditLogMapper;

    // =========================================================================
    // 【分区】一、独立子事务写入审计流水（Propagation.REQUIRES_NEW）
    // =========================================================================

    /**
     * 【作用与原理】挂起外层事务并在新借的数据库连接上开启全新独立 JDBC 事务，将脱敏审计流水写入
     * {@code visitor.t_visitor_audit_log} 并立即提交，完全隔离外层主事务的成功或回滚状态。
     *
     * @param action    触发审计的业务动作标识（如 {@code "SUBMIT_MESSAGE"}，由 {@code VisitorService#submitMessage} 或测试传入）
     * @param outcome   业务处理结果状态（如 {@code "ACCEPTED"}、{@code "REJECTED_RATE_LIMIT"}，由调用方传入）
     * @param clientKey 请求来源客户端标识（取自 {@code X-Forwarded-For} 首段或远端 IP，由 {@code VisitorService} 规整后传入）
     * @param traceId   从 {@code VisitorTraceContext#currentTraceId()} 读取的全链路追踪编号
     * @param detail    脱敏后的中文说明摘要（超过 500 字符自动截断，严禁包含访客隐私联系方式 {@code contact}）
     * @return 已独立提交并由 MyBatis {@code @Options(useGeneratedKeys = true)} 回填好自增主键的 {@link VisitorAuditLogEntity}
     */
    // 【注解】@Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)（来自 Spring Transactions）：
    //   1. 作用与效果：`propagation = REQUIRES_NEW` 强制挂起外层活跃事务并开启独立新事务，提交/回滚与外层彻底解耦；
    //      `rollbackFor = Exception.class` 确保本子事务自身遇到任何受检或非受检异常时干净回滚。
    //   2. 等效替代：手工注入 `PlatformTransactionManager` 并用 `TransactionTemplate` 设置 `PROPAGATION_REQUIRES_NEW` 编程式执行；
    //      声明式注解配合独立 Bean 写法更简洁直观。
    // 【避坑提醒】`REQUIRES_NEW` 在外层事务未归还连接时会额外占用 1 条数据库连接池连接，
    //   因此本方法必须保持极短执行耗时（只做单表 INSERT），绝不可在此方法内发起外部 HTTP 调用，并配合外层 `@ConcurrencyLimit(20)` 防止连接池饥饿死锁。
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
            // 脱敏中文审计说明（对应列 `visitor.t_visitor_audit_log.detail`，类型为 JDK String，写入前会经 `truncate(detail, 500)` 截断对齐列宽）
            String detail
    ) {
        // 使用 Lombok Builder 组装待写入的审计流水实体（定义于同模块 entity/VisitorAuditLogEntity.java）
        VisitorAuditLogEntity entity = VisitorAuditLogEntity.builder()
                .action(action)
                .outcome(outcome)
                .clientKey(clientKey)
                .traceId(traceId)
                // 防御超长说明触发数据库 VARCHAR(500) 截断报错，导致独立审计子事务失败
                .detail(truncate(detail, 500))
                .createdAt(Instant.now())
                .build();

        // 在独立子事务连接上执行 INSERT，并由 `@Options(useGeneratedKeys = true)` 原地回填数据库自增主键 `entity.id`
        auditLogMapper.insert(entity);
        // 输出包含回填主键、动作、结果、追踪编号与承载线程的结构化日志
        log.info("[VisitorAudit][MyBatis][REQUIRES_NEW] 独立事务审计已写入数据库 id={} action={} outcome={} traceId={} thread={}",
                entity.getId(), entity.getAction(), entity.getOutcome(), entity.getTraceId(), Thread.currentThread());
        // 方法正常返回瞬间，Spring 提交该独立子事务并归还连接 2，再恢复外层主事务
        return entity;
    }

    // =========================================================================
    // 【分区】二、审计流水只读查询方法
    // =========================================================================

    /**
     * 【作用与原理】按全链路追踪编号倒序查询已提交的审计流水，命中联合索引 {@code idx_visitor_audit_log_trace_created}，
     * 供运维按 {@code trace_id} 排查或单元测试核验 429 回滚后的留存证据。
     *
     * @param traceId 全链路追踪编号（对应列 {@code visitor.t_visitor_audit_log.trace_id}，由调用方或 {@code VisitorServiceTest.java} 传入）
     * @return 按 {@code created_at DESC, id DESC} 排列的 {@link VisitorAuditLogEntity} 列表
     */
    // 【注解】@Transactional(readOnly = true)（来自 Spring Transactions）：声明只读 JDBC 事务，向连接与只读从库路由传递只读语义；
    //   等效替代为编程式只读 `TransactionTemplate`。
    // 【规则级别】《工程规范》 所有只读查询方法统一声明 `@Transactional(readOnly = true)`。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByTraceId(
            // 待检索的全链路追踪编号（对应列 `visitor.t_visitor_audit_log.trace_id`，类型为 JDK String，由测试或排障调用方传入）
            String traceId
    ) {
        // 调用 MyBatis 映射器按 trace_id 倒序检索已落库的审计流水
        return auditLogMapper.findByTraceIdOrderByCreatedAtDescIdDesc(traceId);
    }

    /**
     * 【作用与原理】按客户端来源标识倒序查询该访客触发的全部审计流水，便于排查高频刷接口客户端行为。
     *
     * @param clientKey 请求来源客户端标识（对应列 {@code visitor.t_visitor_audit_log.client_key}，由调用方传入）
     * @return 按 {@code created_at DESC, id DESC} 排列的 {@link VisitorAuditLogEntity} 列表
     */
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务读取已提交的审计轨迹。
    @Transactional(readOnly = true)
    public List<VisitorAuditLogEntity> findByClientKey(
            // 待检索的客户端来源标识（对应列 `visitor.t_visitor_audit_log.client_key`，类型为 JDK String）
            String clientKey
    ) {
        // 调用 MyBatis 映射器按 client_key 倒序检索审计记录
        return auditLogMapper.findByClientKeyOrderByCreatedAtDescIdDesc(clientKey);
    }

    // 内部安全截断辅助方法：把审计说明严格限制在数据库列宽 `VARCHAR(500)` 以内，防止超长文案撑爆独立审计子事务
    private String truncate(
            // 待写入的原始审计说明文本（可为 null）
            String raw,
            // 数据库列允许的最大字符长度（此处固定传入 500，对应 `003-add-visitor-audit-log.yml` 的 `detail VARCHAR(500)`）
            int maxLen
    ) {
        // 空值或未超限时直接原样返回
        if (raw == null || raw.length() <= maxLen) {
            return raw;
        }
        // 超出上限时截取前 maxLen 个字符
        return raw.substring(0, maxLen);
    }
}
