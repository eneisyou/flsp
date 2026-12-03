package me.eneisyou.sp_svc_visitor_mybatis.mapper;

import me.eneisyou.sp_svc_visitor_mybatis.entity.VisitorMessageEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Optional;

/**
 * 【L1 文件定位】访客留言与面试邀约纯 MyBatis 4.0.1 数据访问映射器（对应表 {@code visitor.t_visitor_message}）
 * <p>
 * - 职责：接管 {@code t_visitor_message} 表的公开已审核列表查询、全量列表查询、单条主键查询、新增留言（含自增主键回填）、
 *   单条 SQL 定向审核通过、按主键删除以及总条数统计。
 * - 【与 JPA 对照亮点】
 *   在审核留言时，JPA 习惯先把整行查成实体再改布尔字段最后等刷新；而本映射器的 {@link #approveById(Long)} 直接发出一条
 *   {@code UPDATE t_visitor_message SET approved = TRUE WHERE id = #{id}}，省去一次多余的实体脏检查流程，SQL 意图直截了当！
 * - 安全规范：所有 SQL 参数一律使用 {@code #{...}} 预编译占位符交给 JDBC 防 SQL 注入，严禁使用字符串直拼的 {@code ${...}}。
 * - 上下游引用：由 {@code VisitorService} 注入并调用，底层共用 Spring JDBC 的 {@code DataSourceTransactionManager} 事务连接。
 */
// 【注解】@Mapper：MyBatis Spring Boot 4 核心标识注解，让启动器在初始化时为本接口自动生成动态代理对象注册进 Spring 容器。
//   把 @Mapper 精准贴在每个映射器接口上比在主启动类扫整个包更干净，也能更好地兼容 Spring Boot 4 AOT 静态编译分析。
@Mapper
public interface VisitorMessageMapper {

    /**
     * 查询前台公开展示用的已审核留言列表，按创建时间与主键双倒序排列，精准走联合索引 {@code idx_visitor_message_approved_created}。
     */
    // 【注解】@Select：直接用 Java 文本块写出清晰标准的查询 SQL，依托配置里的蛇形转驼峰规则自动把各列装进 VisitorMessageEntity。
    //   每一列都显式列出而不是写 SELECT *，既避免未来加列导致意外多拉大字段，也让读写映射关系一目了然。
    @Select("""
            SELECT id, visitor_name, company, role, contact, message_type, content, approved, created_at
            FROM t_visitor_message
            WHERE approved = TRUE
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorMessageEntity> findAllApprovedOrdered();

    /**
     * 查询管理后台审核用的全量访客留言与面试邀约列表（含未审核项），按最新提交时间倒序返回。
     */
    // 【注解】@Select：声明全量留言查询 SQL，不加 approved 过滤条件，专门提供给 sp_svc_admin 管理后台的审核列表页面使用。
    //   排序规则与 JPA 版 findAllByOrderByCreatedAtDescIdDesc 完全一致，保证两套服务返回的记录顺序一模一样。
    @Select("""
            SELECT id, visitor_name, company, role, contact, message_type, content, approved, created_at
            FROM t_visitor_message
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorMessageEntity> findAllOrdered();

    /**
     * 按数据库自增主键精确查询单条留言，查不到时由 MyBatis 4 自动返回 {@link Optional#empty()} 避免空指针隐患。
     */
    // 【注解】@Select：按主键定位单条留言记录，使用预编译占位符 #{id} 彻底隔绝 SQL 注入风险，并直接封装为 Optional 返回。
    //   在审核通过接口更新完成后，业务层会调用本方法查回完整记录转成 DTO 返回给前端展示。
    @Select("""
            SELECT id, visitor_name, company, role, contact, message_type, content, approved, created_at
            FROM t_visitor_message
            WHERE id = #{id}
            """)
    Optional<VisitorMessageEntity> findById(
            // 【注解】@Param：显式把方法形参命名为 id，供上方 SQL 中的 #{id} 精确引用，避免参数顺序或编译选项差异引起歧义。
            //   注意此处是 MyBatis 提供的 org.apache.ibatis.annotations.Param，与 JPA 仓储的 Param 注解包路径不同。
            @Param("id") Long id
    );

    /**
     * 向 {@code t_visitor_message} 插入一条新留言，并把数据库生成的自增主键自动回填到入参对象的 {@code id} 属性中。
     */
    // 【注解】@Insert：声明标准插入 SQL，通过预编译占位符从 VisitorMessageEntity 对象里读取各个字段值写入数据库表。
    //   返回值为受影响行数（正常插入单条记录时返回 1），由调用方校验后继续后续审计与事件发布流程。
    @Insert("""
            INSERT INTO t_visitor_message (visitor_name, company, role, contact, message_type, content, approved, created_at)
            VALUES (#{visitorName}, #{company}, #{role}, #{contact}, #{messageType}, #{content}, #{approved}, #{createdAt})
            """)
    // 【注解】@Options：开启 JDBC 自增主键回填开关（useGeneratedKeys = true），让 MyBatis 插入后立刻把数据库生成的 id 列写回 entity.setId(...)。
    //   这也是 MyBatis 写操作模型必须采用可变 POJO（带 setter）而不能采用全 final 字段 Java record 的根本技术原因。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(VisitorMessageEntity entity);

    /**
     * 定向把指定主键的留言审核标志置为 {@code TRUE}，返回受影响行数（0 表示该编号不存在，业务层据此抛 404）。
     */
    // 【注解】@Update：执行单条定向更新 SQL 直接把目标行的 approved 设为 TRUE，比先查整行再全字段更新更轻量高效。
    //   返回值 0 说明数据库里根本没有这条主键，VisitorService 据此直接抛出标准 404 BusinessException。
    @Update("UPDATE t_visitor_message SET approved = TRUE WHERE id = #{id}")
    int approveById(
            // 【注解】@Param：将待审核留言的主键形参显式命名为 id，让上方 UPDATE 语句里的 WHERE id = #{id} 精准匹配目标行。
            //   配合预编译语句既安全又清晰，在多参数 SQL 中尤其重要。
            @Param("id") Long id
    );

    /**
     * 按主键直接删除指定留言，返回受影响行数（0 表示目标不存在，由业务层抛出 404 业务异常）。
     */
    // 【注解】@Delete：执行按主键删除语句，直接以受影响行数作为目标是否存在的原子判断依据，省去先查 existsById 再删的一次往返。
    //   当返回值等于 0 时，VisitorService 立即抛出 404 异常，行为与 JPA 版对外表现完全一致。
    @Delete("DELETE FROM t_visitor_message WHERE id = #{id}")
    int deleteById(
            // 【注解】@Param：显式声明待删除主键参数名为 id，与 DELETE 语句里的 #{id} 占位符保持一对一清晰对应。
            //   这种显式命名习惯能让团队所有 SQL 映射接口风格高度统一。
            @Param("id") Long id
    );

    /**
     * 统计当前 {@code t_visitor_message} 表中的全部留言条数，便于监控报表以及单元测试核验事务回滚前后行数变化。
     */
    // 【注解】@Select：执行最轻量的 COUNT(*) 聚合查询直接返回表内总行数，供单元测试验证外层事务回滚后确实没有多出脏数据。
    //   MyBatis 会把单行单列的计数结果直接拆箱成基础长整型 long 返回。
    @Select("SELECT COUNT(*) FROM t_visitor_message")
    long countAll();
}
