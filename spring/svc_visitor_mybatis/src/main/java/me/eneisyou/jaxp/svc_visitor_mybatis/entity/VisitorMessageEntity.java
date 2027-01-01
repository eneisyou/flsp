// 声明本类所属包路径，位于纯 MyBatis 访客业务模块的持久化实体（Entity）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.entity;

// 引入 Lombok 全参构造器注解，配合 @Builder 使用
import lombok.AllArgsConstructor;
// 引入 Lombok 建造者注解，支持按字段名清晰组装留言实体
import lombok.Builder;
// 引入 Lombok 数据类组合注解，生成 getter / setter / equals / hashCode / toString
import lombok.Data;
// 引入 Lombok 无参构造器注解，供 MyBatis 结果集映射反射创建空对象
import lombok.NoArgsConstructor;
// 引入 Lombok toString 定制注解，用于覆盖 @Data 默认实现并排除敏感隐私字段 contact
import lombok.ToString;

// 引入 JDK UTC 时间戳类型 Instant，对应数据库 created_at 列
import java.time.Instant;

/**
 * 【文件定位】访客留言与面试邀约纯 MyBatis 持久化实体类（{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/entity/VisitorMessageEntity.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 数据库持久化实体层（映射表 {@code visitor.t_visitor_message}，零 JPA 注解）。
 * - 【作用与原理】
 *   承载 {@code visitor.t_visitor_message} 表（定义见 {@code spring/svc_visitor_mybatis/src/main/resources/db/changelog/visitor/001-init-visitor-schema.yml}）
 *   的全部读写列；在 {@code mybatis.configuration.map-underscore-to-camel-case: true} 开启后，
 *   数据库蛇形列名（{@code visitor_name}、{@code message_type}、{@code created_at}）自动填入本类同名驼峰属性。
 * - 【数据流向】
 *   {@code VisitorService#submitMessage} 用 {@code builder()} 组装本实体 -&gt; {@code VisitorMessageMapper#insert} 写入数据库并经 {@code @Options(useGeneratedKeys = true)}
 *   原地回填自增主键 {@code id} -&gt; 查询或审核后由 {@code VisitorService#toMessageDto} 转为对外只读 {@code VisitorMessageDto}
 *   （定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java}）。
 * - 【对比学习】
 *   1. 与对照组 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/entity/VisitorMessageEntity.java} 对比：
 *      JPA 实体不能用 {@code @Data}（防 Hibernate 代理与哈希漂移），而纯 MyBatis 实体是脱离连接的普通对象，可使用 {@code @Data + @Builder}；
 *   2. 与请求 {@code CreateVisitorMessageRequest}（Java {@code record}）对比：MyBatis 插入后需要通过 {@code setId(Long)} 原地回填自增主键，
 *      不可变的 {@code record} 无法修改字段，因此数据库实体必须采用可变类。
 * - 【避坑提醒】
 *   1. 必须叠加 {@code @ToString(exclude = "contact")} 覆盖 {@code @Data} 的默认 {@code toString()}，防止访客隐私邮箱/电话被日志打印外泄
 *      （由 {@code VisitorServiceTest.java} 中的 {@code assertThat(persisted.toString()).doesNotContain(...)} 严格断言守护）；
 *   2. 使用 {@code @Builder} 时必须同时提供 {@code @NoArgsConstructor} 与 {@code @AllArgsConstructor}，否则 MyBatis 查库反射实例化报错。
 */
// 【注解】@Data（来自 Lombok）：生成全部 9 个字段的 getter（布尔字段为 `isApproved()`）、setter、`equals`、`hashCode` 与默认 `toString`；
//   生成的 `setId(Long)` 供 MyBatis 插入后原地回填数据库自增主键。
@Data
// 【注解】@Builder（来自 Lombok）：生成链式 `VisitorMessageEntity.builder()`，方便 `VisitorService#submitMessage` 按字段名组装实例。
@Builder
// 【注解】@NoArgsConstructor（来自 Lombok）：保留无参构造器供 MyBatis 映射 `ResultSet` 时先反射创建空实例再逐列赋值。
// 【规则级别】《框架强制》 搭配 `@Builder` 时 MyBatis 实体必须显式声明无参构造器。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（来自 Lombok）：生成全参构造器供 `@Builder` 内部 `build()` 调用。
@AllArgsConstructor
// 【注解】@ToString(exclude = "contact")（来自 Lombok）：
//   1. 作用与效果：覆盖 `@Data` 默认生成的 `toString()`，将敏感隐私字段 `contact` 排除出字符串输出，防止误打进日志系统。
//   2. 等效替代：在 `contact` 字段上单独贴 `@ToString.Exclude`（效果完全等价，且字段改名时不易写错字符串）；或手工重写 `toString()`。
// 【规则级别】《工程规范》 含有用户邮箱、电话等隐私联系方式的实体必须在 `toString()` 中屏蔽该字段。
@ToString(exclude = "contact")
public class VisitorMessageEntity {

    /**
     * 数据库自增主键，对应列 {@code visitor.t_visitor_message.id}（BIGINT AUTO_INCREMENT）；
     * 插入前为 {@code null}，执行 {@code VisitorMessageMapper#insert} 后由 JDBC 自动回填
     */
    private Long id;

    /**
     * 访客显示姓名，经蛇形转驼峰自动映射列 {@code visitor.t_visitor_message.visitor_name}（VARCHAR(64) NOT NULL）
     */
    private String visitorName;

    /**
     * 访客所属公司名称（选填，可为 {@code null}），对应列 {@code visitor.t_visitor_message.company}（VARCHAR(120)）
     */
    private String company;

    /**
     * 访客职位头衔（选填，可为 {@code null}），对应列 {@code visitor.t_visitor_message.role}（VARCHAR(80)）
     */
    private String role;

    /**
     * 访客私密联系方式（选填，可为 {@code null}），对应列 {@code visitor.t_visitor_message.contact}（VARCHAR(120)）；
     * 已通过类顶部的 {@code @ToString(exclude = "contact")} 禁止输出到日志
     */
    private String contact;

    // 【注解】@Builder.Default（来自 Lombok）：使 `builder()` 未显式传 `messageType` 时保留默认 `"GUESTBOOK"`，否则 Lombok 会忽略字段初始化表达式而填入 `null`。
    /**
     * 留言业务类型标识（默认 {@code "GUESTBOOK"}，面试邀约传 {@code "INTERVIEW_INVITE"}），自动映射列 {@code visitor.t_visitor_message.message_type}（VARCHAR(32) NOT NULL）
     */
    @Builder.Default
    private String messageType = "GUESTBOOK";

    /**
     * 留言或面试邀约正文长文本，对应列 {@code visitor.t_visitor_message.content}（TEXT NOT NULL）
     */
    private String content;

    // 【注解】@Builder.Default（来自 Lombok）：确保通过 `builder()` 新建留言且未传 `approved` 时默认保持 `false`（待审核），贯彻先审后展示原则。
    /**
     * 管理员审核状态标志（{@code false} 待审核，{@code true} 已通过可公开展示），对应列 {@code visitor.t_visitor_message.approved}（BOOLEAN NOT NULL）
     */
    @Builder.Default
    private boolean approved = false;

    // 【注解】@Builder.Default（来自 Lombok）：确保通过 `builder()` 构建且未传时间时默认填入当前 UTC 时间，避免写入 `null`。
    /**
     * 留言提交的 UTC 时间戳，自动映射列 {@code visitor.t_visitor_message.created_at}（TIMESTAMP），由 MyBatis 内置 {@code InstantTypeHandler} 转换
     */
    @Builder.Default
    private Instant createdAt = Instant.now();
}
