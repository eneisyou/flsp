package me.eneisyou.sp_svc_visitor_mybatis.mapper;

import me.eneisyou.sp_svc_visitor_mybatis.entity.VisitorAuditLogEntity;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 【L1 文件定位】访客独立事务审计流水纯 MyBatis 4.0.1 数据访问映射器（对应表 {@code visitor.t_visitor_audit_log}）
 * <p>
 * - 职责：专门服务于独立 Bean {@code VisitorAuditManager} 的 {@code Propagation.REQUIRES_NEW} 子事务，
 *   把访客提交受理与 429 限流拦截流水直接写入 {@code t_visitor_audit_log}，并提供按追踪码、客户端键和结果状态的查询能力。
 * - 上下游引用：写入方法由 {@code VisitorAuditManager#recordAudit} 在新事务内调用；查询方法供测试断言和风控排查使用。
 */
// 【注解】@Mapper：指示 MyBatis Spring Boot 4 自动为本审计映射接口生成代理实现并注入到 VisitorAuditManager 中。
//   底层直接复用 Spring 管理的 JDBC 连接，配合 @Transactional(propagation = Propagation.REQUIRES_NEW) 能够独立借取新连接并立即提交。
@Mapper
public interface VisitorAuditLogMapper {

    /**
     * 向 {@code t_visitor_audit_log} 插入一条审计流水，并把数据库分配的自增主键回填到入参实体的 {@code id} 属性中。
     */
    // 【注解】@Insert：声明审计表插入 SQL，记录操作动作、执行结果、脱敏来源客户端、链路追踪码、说明文本与生成时间。
    //   严禁在任何列中写入访客的隐私联系方式，确保审计流水既满足风控追溯要求又符合隐私合规规范。
    @Insert("""
            INSERT INTO t_visitor_audit_log (action, outcome, client_key, trace_id, detail, created_at)
            VALUES (#{action}, #{outcome}, #{clientKey}, #{traceId}, #{detail}, #{createdAt})
            """)
    // 【注解】@Options：开启数据库自增主键回填（useGeneratedKeys = true），让插入后返回的 VisitorAuditLogEntity 立刻带有真实数据库主键 id。
    //   在自动化测试中校验 id 非空且能按 traceId 反查回来，就能充分证实 REQUIRES_NEW 子事务确实已完成提交。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(VisitorAuditLogEntity entity);

    /**
     * 按全链路追踪码倒序查询对应的审计流水列表，命中 003 脚本创建的联合索引 {@code idx_visitor_audit_log_trace_created}。
     */
    // 【注解】@Select：按 trace_id 精准检索某次请求在独立子事务中落盘的全部审计记录，并按时间和主键倒序排列。
    //   在验证 429 限流回滚实验时，测试代码就是通过这个查询方法确认 REJECTED_RATE_LIMIT 审计记录依然稳稳留在库里。
    @Select("""
            SELECT id, action, outcome, client_key, trace_id, detail, created_at
            FROM t_visitor_audit_log
            WHERE trace_id = #{traceId}
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorAuditLogEntity> findByTraceIdOrderByCreatedAtDescIdDesc(
            // 【注解】@Param：显式把全链路追踪码形参命名为 traceId，供上方 SQL 的 WHERE trace_id = #{traceId} 精确取值。
            //   采用预编译占位符传入字符串，彻底杜绝来自请求头 X-Trace-Id 的潜在注入威胁。
            @Param("traceId") String traceId
    );

    /**
     * 按客户端来源键倒序查询该访客触发过的所有审计流水，便于运维统计高频刷接口的来源行为。
     */
    // 【注解】@Select：按 client_key 过滤并倒序返回该客户端名下的全部受理与拦截审计轨迹，供排查和断言核对。
    //   各列经蛇形转驼峰自动组装成 VisitorAuditLogEntity 列表，代码干净直接。
    @Select("""
            SELECT id, action, outcome, client_key, trace_id, detail, created_at
            FROM t_visitor_audit_log
            WHERE client_key = #{clientKey}
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorAuditLogEntity> findByClientKeyOrderByCreatedAtDescIdDesc(
            // 【注解】@Param：把客户端来源标识形参显式命名为 clientKey，与 SQL 中的 #{clientKey} 占位符一一对应。
            //   同样完全走 JDBC 预编译参数机制，安全处理来自代理请求头的任意字符串。
            @Param("clientKey") String clientKey
    );

    /**
     * 按结果状态码统计审计流水总数（例如统计全表有多少次 {@code REJECTED_RATE_LIMIT} 拦截记录）。
     */
    // 【注解】@Select：执行按 outcome 分组过滤的 COUNT(*) 统计查询，方便快速评估某个时间段内防刷拦截的总体规模。
    //   结果直接以基础长整型 long 返回给调用方，无需创建额外包装对象。
    @Select("SELECT COUNT(*) FROM t_visitor_audit_log WHERE outcome = #{outcome}")
    long countByOutcome(
            // 【注解】@Param：将审计结果状态形参命名为 outcome，供上方 WHERE outcome = #{outcome} 条件精准引用。
            //   常用取值包括 ACCEPTED、REJECTED_RATE_LIMIT 以及回滚测试专用标记。
            @Param("outcome") String outcome
    );
}
