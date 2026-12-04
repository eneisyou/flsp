package me.eneisyou.sp_svc_visitor_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.Instant;

/**
 * 【文件定位】访客留言与面试邀约纯 MyBatis 数据实体（sp_svc_visitor_mybatis/.../entity/VisitorMessageEntity.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 持久层数据对象（对应物理表 {@code visitor.t_visitor_message}，不含任何 JPA 注解）。
 * - 【作用与原理】
 *   作为普通 Java POJO 承载 {@code t_visitor_message} 表的读写字段；依靠 {@code application.yaml} 中的
 *   {@code mybatis.configuration.map-underscore-to-camel-case=true}，数据库蛇形列名（如 {@code visitor_name}、{@code message_type}）
 *   会自动对应到本类的驼峰属性。
 * - 【数据流向】
 *   {@code VisitorService#submitMessage} 用 {@code builder()} 组装本实体 -> {@code VisitorMessageMapper#insert} 执行 SQL 写入数据库并回填自增主键 {@code id}
 *   -> 查询或审核时由 {@code VisitorMessageMapper} 将结果集映射回本实体 -> {@code VisitorService#toMessageDto} 转为公共 {@code VisitorMessageDto} 返回前端。
 * - 【对比学习】
 *   1. 与 {@code sp_svc_visitor_jpa} 中的实体选型差异：JPA 实体受 Hibernate 动态代理和一级缓存管理，贴 {@code @Data} 容易引发
 *      {@code equals/hashCode} 错乱或延迟加载触发额外 SQL，必须拆写成 {@code @Getter + @Setter + @EqualsAndHashCode(onlyExplicitlyIncluded = true)}；
 *      而在纯 MyBatis 中，实体只是普通的字段容器，没有代理与级联关系，可以放心使用 {@code @Data + @Builder + @NoArgsConstructor + @AllArgsConstructor}；
 *   2. 为什么 MyBatis 写入实体不能用 Java {@code record}？因为执行 {@code @Insert} 配合 {@code @Options(useGeneratedKeys = true)} 时，
 *      MyBatis 需要调用 {@code setId(Long)} 把数据库刚生成的自增主键写回原对象，不可变的 {@code record} 无法原地修改字段。
 * - 【避坑提醒】
 *   1. 隐私保护不能放松：即使在纯 MyBatis 中使用了 {@code @Data}，也必须显式叠加 {@code @ToString(exclude = "contact")}
 *      覆盖默认 {@code toString()}，防止访客邮箱或手机号在打印日志时明文外泄；
 *   2. 只要给 MyBatis 实体加了 {@code @Builder}，就必须同时显式加上 {@code @NoArgsConstructor} 和 {@code @AllArgsConstructor}，
 *      否则编译器不再自动生成无参构造器，MyBatis 查库反射创建对象时会直接报错。
 */
// 【注解】@Data（Lombok 组合注解）：自动生成全部字段的 getter、setter、equals、hashCode 和默认 toString。
// 【作用与原理】生成的 setId(Long) 正好供 MyBatis 在插入记录后自动回填数据库自增主键。
@Data
// 【注解】@Builder（Lombok 建造者注解）：生成链式 builder()，让业务层按字段名清晰地组装留言对象，避免全参构造器参数传错位置。
@Builder
// 【注解】@NoArgsConstructor（Lombok）：显式生成无参构造器，供 MyBatis 结果集映射时先反射创建空实例，再按列名逐个调用 setter 填值。
// 【规则级别】[框架强制] 配合 @Builder 使用时，MyBatis 实体必须保留无参构造器。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（Lombok）：显式生成全参构造器，支撑 @Builder 内部的 build() 调用，也方便测试构造样本对象。
@AllArgsConstructor
// 【注解】@ToString(exclude = "contact")（Lombok）：覆盖 @Data 默认生成的 toString()，把隐私联系方式 contact 从字符串输出中剔除。
// 【规则级别】[工程规范] 包含用户邮箱、电话等敏感联系方式的实体必须从 toString() 中排除隐私字段，防止误写入服务器日志。
@ToString(exclude = "contact")
public class VisitorMessageEntity {

    // 【作用与原理】数据库自增主键，对应列 id；插入前为 null，执行 VisitorMessageMapper#insert 后由 JDBC 自动回填。
    private Long id;

    // 【作用与原理】访客姓名，经蛇形转驼峰自动对应数据库列 visitor_name。
    private String visitorName;

    // 【作用与原理】访客所属公司名称（选填，可为 null），对应数据库列 company。
    private String company;

    // 【作用与原理】访客职位头衔（选填，可为 null），对应数据库列 role。
    private String role;

    // 【作用与原理】访客私密联系方式（选填，可为 null），对应数据库列 contact，已由 @ToString(exclude = "contact") 禁止打印。
    private String contact;

    // 【注解】@Builder.Default（Lombok）：让 builder() 在调用方未显式传入 messageType 时保留默认值 "GUESTBOOK"，而不是填成 null。
    // 【避坑提醒】忘记加 @Builder.Default 时，Lombok 的 builder 会忽略等号右侧的字段初始值，导致默认留言类型丢失。
    @Builder.Default
    private String messageType = "GUESTBOOK";

    // 【作用与原理】留言或面试邀约正文内容，对应数据库长文本列 content。
    private String content;

    // 【注解】@Builder.Default（Lombok）：确保通过 builder() 新建留言且未手动指定 approved 时默认保持 false（待审核），贯彻先审后展示规则。
    @Builder.Default
    private boolean approved = false;

    // 【注解】@Builder.Default（Lombok）：确保通过 builder() 构建留言且未手动传入时间时默认填入当前 UTC 时间，避免写入 null。
    // 【作用与原理】MyBatis 4 内置 InstantTypeHandler，可直接将 java.time.Instant 与数据库 TIMESTAMP 列双向转换。
    @Builder.Default
    private Instant createdAt = Instant.now();
}
