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
 * 【文件定位】访客留言与面试邀约纯 MyBatis 4.0.1 数据访问映射器（sp_svc_visitor_mybatis/.../mapper/VisitorMessageMapper.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 持久层 SQL 映射接口（对应物理表 {@code visitor.t_visitor_message}）。
 * - 【作用与原理】
 *   以纯注解方式直接定义 {@code t_visitor_message} 表的公开已审核列表查询、后台全量列表查询、按主键单条查询、
 *   新增留言（自动回填数据库自增主键）、单条 SQL 定向审核通过、按主键删除以及总条数统计。
 *   依托 {@code application.yaml} 中的 {@code map-underscore-to-camel-case=true}，SQL 查出的蛇形列名自动填入 Java 驼峰字段。
 * - 【依赖来源】
 *   本接口标注 {@code @Mapper}，在应用启动时由 {@code mybatis-spring-boot-starter} 的 {@code MybatisAutoConfiguration}
 *   自动扫描并生成基于 JDK 动态代理的实现类（内部委托 {@code SqlSessionTemplate} 执行 SQL），注册为 Spring 单例 Bean 后注入到
 *   {@code VisitorService}；事务连接与 {@code DataSourceTransactionManager} 自动共享，无需额外手写事务代码。
 * - 【对比学习】
 *   在审核通过留言时，{@code sp_svc_visitor_jpa} 通常先按主键查出实体、修改布尔字段再由 Hibernate 脏检查刷回整行；
 *   而本接口的 {@link #approveById(Long)} 直接执行一条 {@code UPDATE t_visitor_message SET approved = TRUE WHERE id = #{id}}，
 *   {@link #deleteById(Long)} 直接通过受影响行数判断记录是否存在，SQL 路径更直白可控。
 * - 【避坑提醒】
 *   【规则级别】[工程规范] 所有 SQL 参数一律必须使用 {@code #{...}} 预编译占位符（底层转为 JDBC {@code PreparedStatement} 的 {@code ?}），
 *   严禁使用直接拼接字符串的 {@code ${...}}，彻底杜绝 SQL 注入漏洞。
 */
// 【注解】@Mapper（MyBatis）：标记本接口由 MyBatis Spring Boot 4 自动生成代理 Bean 并注册进 Spring 容器。
// 【规则级别】[工程规范] 相比在主启动类写大范围 @MapperScan，直接在每个映射器接口贴 @Mapper 更清晰，也更适配 Spring Boot 4 AOT 编译。
@Mapper
public interface VisitorMessageMapper {

    // =========================================================================
    // 【分区】一、访客留言查询语句（公开已审核列表、后台全量列表、按主键单查、总数统计）
    // =========================================================================

    /**
     * 【作用与原理】查询前台公开展示的已审核留言，按创建时间与主键倒序排列，命中联合索引 {@code idx_visitor_message_approved_created}。
     */
    // 【注解】@Select（MyBatis）：声明静态查询 SQL，显式列出全部字段而不是写 SELECT *，避免表结构变更时误拉取无关大列。
    @Select("""
            SELECT id, visitor_name, company, role, contact, message_type, content, approved, created_at
            FROM t_visitor_message
            WHERE approved = TRUE
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorMessageEntity> findAllApprovedOrdered();

    /**
     * 【作用与原理】查询包含未审核项在内的全量访客留言，供管理后台 {@code sp_svc_admin} 审核使用；
     * 排序规则与 JPA 版本的 {@code findAllByOrderByCreatedAtDescIdDesc} 完全一致。
     */
    // 【注解】@Select（MyBatis）：声明后台全量留言查询 SQL，不加 approved 过滤条件，按最新提交时间倒序输出。
    @Select("""
            SELECT id, visitor_name, company, role, contact, message_type, content, approved, created_at
            FROM t_visitor_message
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorMessageEntity> findAllOrdered();

    /**
     * 【作用与原理】按自增主键精确查询单条留言；查不到时 MyBatis 4 自动返回 {@link Optional#empty()}，避免调用方出现空指针。
     */
    // 【注解】@Select（MyBatis）：按主键查询单条记录，使用预编译占位符 #{id} 防止注入；常用于审核通过后回查最新记录转成 DTO。
    @Select("""
            SELECT id, visitor_name, company, role, contact, message_type, content, approved, created_at
            FROM t_visitor_message
            WHERE id = #{id}
            """)
    Optional<VisitorMessageEntity> findById(
            // 【注解】@Param("id")（MyBatis org.apache.ibatis.annotations.Param）：将方法参数命名为 id，与 SQL 中的 #{id} 精准对应。
            // 【避坑提醒】不要误导入 Spring Data 的 @Param，必须使用 org.apache.ibatis.annotations.Param。
            @Param("id") Long id
    );

    // =========================================================================
    // 【分区】二、访客留言写入、定向审核与删除语句
    // =========================================================================

    /**
     * 【作用与原理】向 {@code t_visitor_message} 插入一条新留言，并在插入完成后立刻把数据库生成的自增主键写回 {@code entity.id}。
     */
    // 【注解】@Insert（MyBatis）：声明标准插入 SQL，所有列值均通过 #{...} 预编译占位符从实体属性安全读取；返回受影响行数（正常为 1）。
    @Insert("""
            INSERT INTO t_visitor_message (visitor_name, company, role, contact, message_type, content, approved, created_at)
            VALUES (#{visitorName}, #{company}, #{role}, #{contact}, #{messageType}, #{content}, #{approved}, #{createdAt})
            """)
    // 【注解】@Options（MyBatis）：开启 JDBC 自动生成主键回填（useGeneratedKeys = true），把数据库返回的 id 列值通过 setId 写回入参实体。
    // 【作用与原理】这也是写操作实体必须采用带 setter 的普通 POJO、而不能用不可变 Java record 的原因。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(VisitorMessageEntity entity);

    /**
     * 【作用与原理】定向将指定主键的留言审核状态更新为 {@code TRUE}，返回受影响行数（0 表示该主键不存在，由业务层抛 404）。
     */
    // 【注解】@Update（MyBatis）：执行单条定向更新 SQL，只改 approved 列，不触碰其他字段；执行后 MyBatis 会自动清空当前会话一级缓存。
    @Update("UPDATE t_visitor_message SET approved = TRUE WHERE id = #{id}")
    int approveById(
            // 【注解】@Param("id")（MyBatis）：将待审核留言的主键形参命名为 id，供 WHERE id = #{id} 引用。
            @Param("id") Long id
    );

    /**
     * 【作用与原理】按主键直接删除指定留言，返回受影响行数（0 表示记录不存在，由业务层直接抛 404，省去先查再删的一次数据库往返）。
     */
    // 【注解】@Delete（MyBatis）：声明按主键删除 SQL，通过受影响行数原子判断目标是否存在。
    @Delete("DELETE FROM t_visitor_message WHERE id = #{id}")
    int deleteById(
            // 【注解】@Param("id")（MyBatis）：将待删除留言的主键形参命名为 id，与 DELETE 语句中的 #{id} 一一对应。
            @Param("id") Long id
    );

    /**
     * 【作用与原理】统计 {@code t_visitor_message} 表的总行数，供运维检查以及单元测试核验外层事务回滚后行数是否保持不变。
     */
    // 【注解】@Select（MyBatis）：执行轻量 COUNT(*) 聚合查询，直接将单行单列结果转为基本类型 long 返回。
    @Select("SELECT COUNT(*) FROM t_visitor_message")
    long countAll();
}
