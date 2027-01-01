// 声明本接口所属包路径，位于纯 MyBatis 访客业务模块的数据访问（Mapper）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.mapper;

// 引入访客独立审计流水实体类（同模块 entity/VisitorAuditLogEntity.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.entity.VisitorAuditLogEntity;
// 引入 MyBatis 插入 SQL 注解
import org.apache.ibatis.annotations.Insert;
// 引入 MyBatis 接口标记注解，通知 mybatis-spring-boot-starter 生成动态代理 Bean
import org.apache.ibatis.annotations.Mapper;
// 引入 MyBatis 语句执行选项注解（开启自增主键回填）
import org.apache.ibatis.annotations.Options;
// 引入 MyBatis 形参命名注解，绑定参数与 SQL 中的 #{...} 预编译占位符
import org.apache.ibatis.annotations.Param;
// 引入 MyBatis 查询 SQL 注解
import org.apache.ibatis.annotations.Select;

// 引入 JDK List 集合，承载审计流水检索结果
import java.util.List;

/**
 * 【文件定位】访客独立子事务审计流水纯 MyBatis 4.0.1 数据访问接口
 *            （{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/mapper/VisitorAuditLogMapper.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据访问（Mapper）层（操作表 {@code visitor.t_visitor_audit_log}）。
 * - 【作用与原理】
 *   专门服务于 {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/manager/VisitorAuditManager.java}
 *   的 {@code Propagation.REQUIRES_NEW} 独立子事务，负责写入脱敏审计记录并支持按 {@code trace_id}、{@code client_key} 与 {@code outcome} 检索统计。
 * - 【依赖来源】
 *   启动时由 {@code mybatis-spring-boot-starter} 扫描 {@code @Mapper} 生成 JDK 动态代理 Bean 并注入 {@code VisitorAuditManager}（以及集成测试
 *   {@code VisitorMybatisSystemIT.java}）；SQL 执行自动挂载到当前活跃的 JDBC 事务连接（即 {@code REQUIRES_NEW} 新借连接）。
 * - 【避坑提醒】
 *   所有参数（尤其是来自外部 HTTP 请求头 {@code X-Trace-Id} 与 {@code X-Forwarded-For} 的字符串）一律使用 <code>#{...}</code> 预编译占位符，
 *   严禁使用字符串直拼 <code>${...}</code> 防止 SQL 注入。
 */
// 【注解】@Mapper（来自 MyBatis）：由 MyBatis 自动生成动态代理 Bean 并注册进 Spring 容器；等效替代为配置类上的 `@MapperScan`。
@Mapper
public interface VisitorAuditLogMapper {

    // =========================================================================
    // 【分区】一、独立子事务审计写入（自增主键回填）
    // =========================================================================

    /**
     * 【作用与原理】向 {@code visitor.t_visitor_audit_log} 插入一条脱敏审计流水，并把数据库生成的自增主键自动回填到 {@code entity.id}。
     *
     * @param entity 待写入的可变审计流水实体（定义于同模块 {@code entity/VisitorAuditLogEntity.java}，由 {@code VisitorAuditManager#recordAudit} 构造传入）
     * @return 数据库受影响的行数（正常插入成功返回 {@code 1}）
     */
    // 【注解】@Insert（来自 MyBatis）：执行全字段预编译插入 SQL；等效替代为 XML `<insert id="insert">`。
    @Insert("""
            INSERT INTO visitor.t_visitor_audit_log (action, outcome, client_key, trace_id, detail, created_at)
            VALUES (#{action}, #{outcome}, #{clientKey}, #{traceId}, #{detail}, #{createdAt})
            """)
    // 【注解】@Options（来自 MyBatis）：开启 JDBC 自增键回填（`useGeneratedKeys = true`），插入后自动调用 `entity.setId(...)` 写回主键；
    //   等效替代为 XML `<insert>` 标签上的同名属性。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(
            // 待写入 `visitor.t_visitor_audit_log` 的可变审计实体对象，类定义见 `spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/entity/VisitorAuditLogEntity.java`
            VisitorAuditLogEntity entity
    );

    // =========================================================================
    // 【分区】二、按追踪编号、客户端来源与结果状态检索审计流水
    // =========================================================================

    /**
     * 【作用与原理】按全链路追踪编号倒序查询已提交的审计流水，命中 {@code 003-add-visitor-audit-log.yml} 创建的联合索引 {@code idx_visitor_audit_log_trace_created}。
     *
     * @param traceId 待检索的全链路追踪编号（对应列 {@code visitor.t_visitor_audit_log.trace_id}，由 {@code VisitorAuditManager#findByTraceId} 传入）
     * @return 按 {@code created_at DESC, id DESC} 排列的 {@link VisitorAuditLogEntity} 列表
     */
    // 【注解】@Select（来自 MyBatis）：执行按 `trace_id` 过滤的预编译查询 SQL；等效替代为 XML `<select id="findByTraceIdOrderByCreatedAtDescIdDesc">`。
    @Select("""
            SELECT id, action, outcome, client_key, trace_id, detail, created_at
            FROM visitor.t_visitor_audit_log
            WHERE trace_id = #{traceId}
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorAuditLogEntity> findByTraceIdOrderByCreatedAtDescIdDesc(
            // 全链路追踪编号（对应列 `visitor.t_visitor_audit_log.trace_id`，类型为 JDK String，源自请求头 `X-Trace-Id` 或测试自定义追踪号）
            // 【注解】@Param("traceId")（来自 MyBatis）：显式绑定为 `"traceId"` 供 `#{traceId}` 预编译占位符安全传参。
            @Param("traceId") String traceId
    );

    /**
     * 【作用与原理】按客户端来源标识倒序查询该访客名下全部审计流水，方便排查高频刷接口行为或由真库集成测试核验拦截条数。
     *
     * @param clientKey 请求来源客户端标识（对应列 {@code visitor.t_visitor_audit_log.client_key}，由 {@code VisitorAuditManager#findByClientKey} 或集成测试传入）
     * @return 按 {@code created_at DESC, id DESC} 排列的 {@link VisitorAuditLogEntity} 列表
     */
    // 【注解】@Select（来自 MyBatis）：执行按 `client_key` 过滤的预编译查询 SQL；等效替代为 XML `<select>`。
    @Select("""
            SELECT id, action, outcome, client_key, trace_id, detail, created_at
            FROM visitor.t_visitor_audit_log
            WHERE client_key = #{clientKey}
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorAuditLogEntity> findByClientKeyOrderByCreatedAtDescIdDesc(
            // 请求来源客户端标识（对应列 `visitor.t_visitor_audit_log.client_key`，类型为 JDK String）
            // 【注解】@Param("clientKey")（来自 MyBatis）：显式绑定为 `"clientKey"` 供 `#{clientKey}` 预编译占位符解析。
            @Param("clientKey") String clientKey
    );

    /**
     * 【作用与原理】按结果状态统计审计流水总条数（例如统计全表 {@code REJECTED_RATE_LIMIT} 限流拦截次数）。
     *
     * @param outcome 处理结果状态字符串（对应列 {@code visitor.t_visitor_audit_log.outcome}，如 {@code "ACCEPTED"} 或 {@code "REJECTED_RATE_LIMIT"}）
     * @return 命中该结果状态的审计记录总数
     */
    // 【注解】@Select（来自 MyBatis）：执行 `COUNT(*)` 聚合查询直接返回基本类型 `long`；等效替代为 XML `<select id="countByOutcome">`。
    @Select("SELECT COUNT(*) FROM visitor.t_visitor_audit_log WHERE outcome = #{outcome}")
    long countByOutcome(
            // 审计处理结果状态（对应列 `visitor.t_visitor_audit_log.outcome`，类型为 JDK String）
            // 【注解】@Param("outcome")（来自 MyBatis）：显式绑定为 `"outcome"` 供 `#{outcome}` 解析。
            @Param("outcome") String outcome
    );
}
