package me.eneisyou.sp_svc_visitor_mybatis.mapper;

import me.eneisyou.sp_svc_visitor_mybatis.entity.VisitorAuditLogEntity;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 【文件定位】访客独立事务审计流水纯 MyBatis 4.0.1 数据访问映射器（sp_svc_visitor_mybatis/.../mapper/VisitorAuditLogMapper.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 持久层 SQL 映射接口（对应物理表 {@code visitor.t_visitor_audit_log}）。
 * - 【作用与原理】
 *   专门服务于独立组件 {@code VisitorAuditManager} 的 {@code Propagation.REQUIRES_NEW} 子事务，
 *   将访客提交受理（{@code ACCEPTED}）与 429 限流拦截（{@code REJECTED_RATE_LIMIT}）记录直接写入审计表，
 *   并提供按追踪编号、客户端来源与结果状态查询审计轨迹的能力。
 * - 【依赖来源】
 *   本接口标注 {@code @Mapper}，在启动时由 {@code MybatisAutoConfiguration} 自动生成动态代理 Bean 并注册到 Spring 容器，
 *   由 {@code VisitorAuditManager} 通过构造器注入调用；执行时会自动使用当前活跃 JDBC 事务（即 {@code REQUIRES_NEW} 新借来的独立连接）。
 * - 【调用链路】
 *   {@code VisitorService#submitMessage} -> {@code VisitorAuditManager#recordAudit}（{@code REQUIRES_NEW} 新事务）
 *   -> {@link #insert(VisitorAuditLogEntity)} 立即写入并提交；测试或运维排查时调用 {@link #findByTraceIdOrderByCreatedAtDescIdDesc(String)} 查回证据。
 * - 【避坑提醒】
 *   所有查询条件与写入值都使用 {@code #{...}} 预编译占位符，能够安全处理来自外部 HTTP 请求头 {@code X-Trace-Id} 和
 *   {@code X-Forwarded-For} 的任意字符串，严禁改用字符串直拼的 {@code ${...}}。
 */
// 【注解】@Mapper（MyBatis）：让 MyBatis Spring Boot 4 自动为本审计映射接口生成代理实现 Bean，供 VisitorAuditManager 注入使用。
@Mapper
public interface VisitorAuditLogMapper {

    // =========================================================================
    // 【分区】一、独立子事务审计写入
    // =========================================================================

    /**
     * 【作用与原理】向 {@code t_visitor_audit_log} 插入一条脱敏审计流水，并将数据库生成的自增主键回填到 {@code entity.id}。
     */
    // 【注解】@Insert（MyBatis）：插入审计表各字段，严禁写入访客联系方式等敏感信息。
    @Insert("""
            INSERT INTO t_visitor_audit_log (action, outcome, client_key, trace_id, detail, created_at)
            VALUES (#{action}, #{outcome}, #{clientKey}, #{traceId}, #{detail}, #{createdAt})
            """)
    // 【注解】@Options（MyBatis）：开启数据库自增主键回填（useGeneratedKeys = true），让返回的实体立刻携带真实数据库主键 id。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(VisitorAuditLogEntity entity);

    // =========================================================================
    // 【分区】二、按追踪编号、客户端与结果状态查询审计流水
    // =========================================================================

    /**
     * 【作用与原理】按全链路追踪编号倒序查询审计流水，命中 Liquibase 003 脚本创建的联合索引 {@code idx_visitor_audit_log_trace_created}。
     */
    // 【注解】@Select（MyBatis）：按 trace_id 检索某次请求留下的全部独立审计记录，测试中用于核验 429 回滚后记录仍真实存在。
    @Select("""
            SELECT id, action, outcome, client_key, trace_id, detail, created_at
            FROM t_visitor_audit_log
            WHERE trace_id = #{traceId}
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorAuditLogEntity> findByTraceIdOrderByCreatedAtDescIdDesc(
            // 【注解】@Param("traceId")（MyBatis）：将追踪编号参数显式命名为 traceId，经预编译占位符传入，杜绝请求头注入风险。
            @Param("traceId") String traceId
    );

    /**
     * 【作用与原理】按客户端来源标识倒序查询该访客名下的全部审计流水，方便统计高频刷接口行为。
     */
    // 【注解】@Select（MyBatis）：按 client_key 过滤并按创建时间与主键倒序返回审计轨迹。
    @Select("""
            SELECT id, action, outcome, client_key, trace_id, detail, created_at
            FROM t_visitor_audit_log
            WHERE client_key = #{clientKey}
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorAuditLogEntity> findByClientKeyOrderByCreatedAtDescIdDesc(
            // 【注解】@Param("clientKey")（MyBatis）：将客户端来源标识命名为 clientKey，安全传入 #{clientKey} 预编译占位符。
            @Param("clientKey") String clientKey
    );

    /**
     * 【作用与原理】按结果状态统计审计流水总数（例如统计全表有多少次 {@code REJECTED_RATE_LIMIT} 限流拦截）。
     */
    // 【注解】@Select（MyBatis）：执行按 outcome 条件过滤的 COUNT(*) 聚合查询，直接返回长整型 long。
    @Select("SELECT COUNT(*) FROM t_visitor_audit_log WHERE outcome = #{outcome}")
    long countByOutcome(
            // 【注解】@Param("outcome")（MyBatis）：将结果状态参数命名为 outcome，对应 WHERE outcome = #{outcome}。
            @Param("outcome") String outcome
    );
}
