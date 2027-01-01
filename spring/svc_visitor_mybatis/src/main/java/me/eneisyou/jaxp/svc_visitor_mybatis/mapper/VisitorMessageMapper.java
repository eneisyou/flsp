// 声明本接口所属包路径，位于纯 MyBatis 访客业务模块的数据访问（Mapper）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.mapper;

// 引入访客留言实体类（同模块 entity/VisitorMessageEntity.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.entity.VisitorMessageEntity;
// 引入 MyBatis 删除 SQL 注解
import org.apache.ibatis.annotations.Delete;
// 引入 MyBatis 插入 SQL 注解
import org.apache.ibatis.annotations.Insert;
// 引入 MyBatis 接口标记注解，通知 mybatis-spring-boot-starter 生成动态代理 Bean
import org.apache.ibatis.annotations.Mapper;
// 引入 MyBatis 语句执行选项注解（开启自增主键回填）
import org.apache.ibatis.annotations.Options;
// 引入 MyBatis 形参显式命名注解（注意必须导入 org.apache.ibatis.annotations.Param，勿误导 Spring Data 同名注解）
import org.apache.ibatis.annotations.Param;
// 引入 MyBatis 查询 SQL 注解
import org.apache.ibatis.annotations.Select;
// 引入 MyBatis 更新 SQL 注解
import org.apache.ibatis.annotations.Update;

// 引入 JDK List 集合，承载留言列表查询结果
import java.util.List;
// 引入 JDK Optional，承载按主键查询可能不存在的单条留言结果
import java.util.Optional;

/**
 * 【文件定位】访客留言与面试邀约纯 MyBatis 4.0.1 数据访问接口
 *            （{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/mapper/VisitorMessageMapper.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据访问（Mapper）层（操作表 {@code visitor.t_visitor_message}）。
 * - 【作用与原理】
 *   通过显式注解 SQL 完成 {@code visitor.t_visitor_message} 表的全部操作：公开已审核列表查询、后台全量列表查询、
 *   按主键单查、自增主键回填新增、单条 SQL 定向审核通过、按主键直接删除以及总条数统计。
 *   依赖 {@code mybatis.configuration.map-underscore-to-camel-case: true} 自动把数据库蛇形列填入 {@code VisitorMessageEntity} 驼峰字段。
 * - 【依赖来源】
 *   本接口无手写实现类：应用启动时由 {@code mybatis-spring-boot-starter} 扫描 {@code @Mapper} 生成 JDK 动态代理 Bean，
 *   由 {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java} 通过构造器注入调用，
 *   底层通过 {@code SqlSessionTemplate} 自动参与 {@code DataSourceTransactionManager} 事务。
 * - 【对比学习】
 *   对照组 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/repository/VisitorMessageRepository.java}
 *   审核时需先查出实体改布尔字段再由 Hibernate 脏检查刷整行、删除前需先 {@code existsById}；
 *   本接口 [#approveById(Long)] 与 [#deleteById(Long)] 直接发单条定向 {@code UPDATE} / {@code DELETE} 并根据受影响行数是否为 0 判定 404，SQL 路径更精简。
 * - 【避坑提醒】
 *   【规则级别】《工程规范》 所有 SQL 参数一律使用 <code>#{...}</code> 预编译占位符防 SQL 注入，严禁写成直接拼串的 <code>${...}</code>。
 */
// 【注解】@Mapper（来自 MyBatis）：由 `mybatis-spring-boot-starter` 自动注册动态代理 Bean 进 Spring 容器；
//   等效替代为配置类上的 `@MapperScan("me.eneisyou.jaxp.svc_visitor_mybatis.mapper")`，逐接口标注更利于模块化单体与 AOT。
@Mapper
public interface VisitorMessageMapper {

    // =========================================================================
    // 【分区】一、访客留言查询语句（公开已审核列表、后台全量列表、按主键单查）
    // =========================================================================

    /**
     * 【作用与原理】查询前台公开展示的已审核留言（{@code approved = TRUE}），按 {@code created_at DESC, id DESC} 倒序排列，
     * 命中 {@code 001-init-visitor-schema.yml} 创建的联合索引 {@code idx_visitor_message_approved_created}。
     *
     * @return 按时间倒序排列的已审核 {@link VisitorMessageEntity} 列表
     */
    // 【注解】@Select（来自 MyBatis）：显式列出全部 9 列而不写 `SELECT *`，避免表结构演进引发隐式列顺序问题；等效替代为 XML `<select>`。
    @Select("""
            SELECT id, visitor_name, company, role, contact, message_type, content, approved, created_at
            FROM visitor.t_visitor_message
            WHERE approved = TRUE
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorMessageEntity> findAllApprovedOrdered();

    /**
     * 【作用与原理】查询包含未审核项在内的全量访客留言与面试邀约，专供同进程管理后台
     * {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java} 审核与清理使用；
     * 排序规则与 JPA 版的 {@code findAllByOrderByCreatedAtDescIdDesc} 完全一致。
     *
     * @return 按时间倒序排列的全量 {@link VisitorMessageEntity} 列表
     */
    // 【注解】@Select（来自 MyBatis）：不加 `approved` 条件读取全表留言并按最新提交倒序输出；等效替代为 XML `<select>`。
    @Select("""
            SELECT id, visitor_name, company, role, contact, message_type, content, approved, created_at
            FROM visitor.t_visitor_message
            ORDER BY created_at DESC, id DESC
            """)
    List<VisitorMessageEntity> findAllOrdered();

    /**
     * 【作用与原理】按自增主键精确查询单条留言；查不到时 MyBatis 4 自动返回 {@code Optional.empty()}。
     *
     * @param id 留言主键 ID（对应列 {@code visitor.t_visitor_message.id}，由 {@code VisitorService#approveMessage} 或单元测试传入）
     * @return 命中时返回包含 {@link VisitorMessageEntity} 的 {@code Optional}，不存在时返回 {@code Optional.empty()}
     */
    // 【注解】@Select（来自 MyBatis）：按主键查询单条记录，常用于 `approveById` 更新后回查完整记录转为 DTO；等效替代为 XML `<select>`。
    @Select("""
            SELECT id, visitor_name, company, role, contact, message_type, content, approved, created_at
            FROM visitor.t_visitor_message
            WHERE id = #{id}
            """)
    Optional<VisitorMessageEntity> findById(
            // 待查询留言主键 ID（对应列 `visitor.t_visitor_message.id`，类型为 JDK Long）
            // 【注解】@Param("id")（来自 MyBatis `org.apache.ibatis.annotations.Param`）：显式绑定为 `"id"` 供 `#{id}` 解析；
            //   注意切勿误导入 `org.springframework.data.repository.query.Param`。
            @Param("id") Long id
    );

    // =========================================================================
    // 【分区】二、访客留言新增（主键回填）、定向审核通过、按主键删除与行数统计
    // =========================================================================

    /**
     * 【作用与原理】向 {@code visitor.t_visitor_message} 插入新留言（默认 {@code approved = false}），并立即将数据库生成的自增主键回填到 {@code entity.id}。
     *
     * @param entity 待插入的可变留言实体（定义于同模块 {@code entity/VisitorMessageEntity.java}，由 {@code VisitorService#submitMessage} 构造传入）
     * @return 数据库受影响的行数（正常插入成功返回 {@code 1}）
     */
    // 【注解】@Insert（来自 MyBatis）：声明预编译插入 SQL；等效替代为 XML `<insert id="insert">`。
    @Insert("""
            INSERT INTO visitor.t_visitor_message (visitor_name, company, role, contact, message_type, content, approved, created_at)
            VALUES (#{visitorName}, #{company}, #{role}, #{contact}, #{messageType}, #{content}, #{approved}, #{createdAt})
            """)
    // 【注解】@Options（来自 MyBatis）：开启 JDBC 自增键回填（`useGeneratedKeys = true`），把数据库 `id` 列值写回 `entity.id`；
    //   等效替代为 XML `<insert>` 标签上的同名属性。
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(
            // 待插入的可变留言实体对象，类定义见 `spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/entity/VisitorMessageEntity.java`
            VisitorMessageEntity entity
    );

    /**
     * 【作用与原理】定向将指定主键的留言审核标志置为 {@code TRUE}，只更新单列不触碰其他字段；返回 {@code 0} 表示主键不存在，由 Service 抛 404。
     *
     * @param id 待审核通过的留言主键 ID（对应列 {@code visitor.t_visitor_message.id}，由 {@code VisitorService#approveMessage} 传入）
     * @return 数据库受影响的行数（命中更新返回 {@code 1}，主键不存在返回 {@code 0}）
     */
    // 【注解】@Update（来自 MyBatis）：执行单列定向更新 SQL，执行后 MyBatis 自动清空当前会话一级缓存以保证后续 `findById` 读到最新状态；
    //   等效替代为 XML `<update id="approveById">`。
    @Update("UPDATE visitor.t_visitor_message SET approved = TRUE WHERE id = #{id}")
    int approveById(
            // 待审核通过的留言主键 ID（对应列 `visitor.t_visitor_message.id`，类型为 JDK Long）
            // 【注解】@Param("id")（来自 MyBatis）：显式绑定为 `"id"` 供 `WHERE id = #{id}` 解析。
            @Param("id") Long id
    );

    /**
     * 【作用与原理】按主键直接执行 {@code DELETE} 并根据受影响行数判断记录是否存在（{@code 0} 抛 404），省去删除前先 {@code SELECT} 的多余往返。
     *
     * @param id 待删除的留言主键 ID（对应列 {@code visitor.t_visitor_message.id}，由 {@code VisitorService#deleteMessage} 传入）
     * @return 实际删除的行数（删除成功返回 {@code 1}，记录不存在返回 {@code 0}）
     */
    // 【注解】@Delete（来自 MyBatis）：按主键直接删除单条留言；等效替代为 XML `<delete id="deleteById">`。
    @Delete("DELETE FROM visitor.t_visitor_message WHERE id = #{id}")
    int deleteById(
            // 待删除留言主键 ID（对应列 `visitor.t_visitor_message.id`，类型为 JDK Long）
            // 【注解】@Param("id")（来自 MyBatis）：显式绑定为 `"id"` 供 `#{id}` 解析。
            @Param("id") Long id
    );

    /**
     * 【作用与原理】统计 {@code visitor.t_visitor_message} 表的总记录数，供 {@code VisitorServiceTest.java} 核验外层事务回滚后行数保持不变。
     *
     * @return 留言表总条数
     */
    // 【注解】@Select（来自 MyBatis）：执行轻量 `COUNT(*)` 聚合查询返回 `long`；等效替代为 XML `<select id="countAll">`。
    @Select("SELECT COUNT(*) FROM visitor.t_visitor_message")
    long countAll();
}
