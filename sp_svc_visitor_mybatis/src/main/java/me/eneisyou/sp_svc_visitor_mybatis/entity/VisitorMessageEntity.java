package me.eneisyou.sp_svc_visitor_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.Instant;

/**
 * 【L1 文件定位】访客留言与面试邀约纯 MyBatis POJO 实体（对应表 {@code visitor.t_visitor_message}，零 JPA 注解）
 * <p>
 * - 【JPA 实体 vs MyBatis POJO 注解选型深度对照】
 *   1) 在 {@code sp_svc_visitor_jpa} 中，实体被 Hibernate 代理与一级缓存全程接管，因此<b>严禁贴 {@code @Data}</b>，
 *      必须拆写 {@code @Getter + @Setter + @EqualsAndHashCode(onlyExplicitlyIncluded = true)}；
 *   2) 而在本模块（100% 纯 MyBatis）中，对象只是纯粹承载 SQL 结果集与入参的普通 Java POJO，不存在 Hibernate 延迟加载代理
 *      或双向级联关系，所以可以放心地使用 {@code @Data + @Builder + @NoArgsConstructor + @AllArgsConstructor} 享受极简编码！
 *   3) 但即便在纯 MyBatis 里，<b>隐私脱敏红线丝毫不能放松</b>：依然必须显式叠加 {@code @ToString(exclude = "contact")}
 *      覆盖 {@code @Data} 默认生成的 {@code toString()}，彻底防止访客邮箱或手机号被误打进应用日志！
 *   4) 为什么 MyBatis 写实体不能用 Java {@code record}？因为执行 {@code @Insert + @Options(useGeneratedKeys = true)} 时，
 *      MyBatis 需要调用 {@code setId(Long)} 把数据库刚刚分配的自增主键回填进这个对象，不可变的 {@code record} 没法原地回填。
 * - 上下游引用：由 {@code VisitorMessageMapper} 负责读写映射，经 {@code VisitorService} 转为公共契约 {@code VisitorMessageDto} 返回。
 */
// 【注解】@Data：Lombok 组合注解，为无代理负担的纯 MyBatis POJO 一次性生成 getter、setter、equals、hashCode 和默认 toString。
//   其中生成的 setId(Long) 恰好支撑 MyBatis @Options(useGeneratedKeys = true) 在插入留言后把数据库自增主键自动回填进对象。
@Data
// 【注解】@Builder：Lombok 建造者模式注解，让 VisitorService 组装留言对象时可以用链式 builder() 写出字段名清晰、不易传错顺序的构造代码。
//   注意搭配下面的 @NoArgsConstructor 和 @AllArgsConstructor 一起使用，既让 MyBatis 能无参实例化，也让 builder 内部能全参构造。
@Builder
// 【注解】@NoArgsConstructor：Lombok 无参构造器注解，供 MyBatis 结果集对象工厂在查出数据行后先通过反射 new 出空实例，再按列名逐个调用 setter 填值。
//   因为上面加了 @Builder 后编译器不再自动送默认无参构造器，所以纯 MyBatis POJO 必须显式写出本注解。
@NoArgsConstructor
// 【注解】@AllArgsConstructor：Lombok 全参构造器注解，既支撑 @Builder 内部 build() 方法组装对象，也方便单元测试按需快速构造完整样本数据。
//   与 @NoArgsConstructor 配对出现是 Lombok @Builder 搭配 MyBatis 实体最稳妥的标准组合。
@AllArgsConstructor
// 【注解】@ToString：显式覆盖 @Data 自带的 toString() 实现，通过 exclude = "contact" 强制把访客隐私联系方式从输出文本中剔除。
//   这样即便排查故障时直接把整个实体对象传给日志框架打印，访客的邮箱或电话也不会明文泄漏到服务器日志里。
@ToString(exclude = "contact")
public class VisitorMessageEntity {

    // 数据库自增主键，新增插入前为 null，执行 VisitorMessageMapper#insert 后由 JDBC 自增键机制自动回填。
    private Long id;

    // 访客姓名，依托 application.yaml 的 map-underscore-to-camel-case=true 自动对应数据库列 visitor_name。
    private String visitorName;

    // 访客所属公司名称（可为空），对应数据库列 company。
    private String company;

    // 访客职位头衔（可为空），对应数据库列 role。
    private String role;

    // 访客私密联系方式（可为空），对应数据库列 contact，已在类上配置 @ToString(exclude = "contact") 防止日志泄漏。
    private String contact;

    // 【注解】@Builder.Default：告诉 Lombok 在使用 builder() 构建对象且未显式传入 messageType 时，保留右侧默认值 "GUESTBOOK" 而不是填成 null。
    //   如果不加这个注解，Lombok @Builder 会忽略字段初始化表达式导致默认类型丢失。
    @Builder.Default
    private String messageType = "GUESTBOOK";

    // 留言或面试邀约正文内容，对应数据库长文本列 content。
    private String content;

    // 【注解】@Builder.Default：确保通过 builder() 新建留言且未手动指定 approved 时，默认保持 false 未审核状态以落实先审后发规则。
    //   避免因为漏写 @Builder.Default 而造成默认值行为与 new 出来的对象不一致。
    @Builder.Default
    private boolean approved = false;

    // 【注解】@Builder.Default：确保使用 builder() 构建留言且未手传时间时，自动填入当前零时区 Instant 时间戳而不是 null。
    //   MyBatis 4 内置的 InstantTypeHandler 会自动把 Instant 与数据库 TIMESTAMP 列双向转换，无需手写类型处理器。
    @Builder.Default
    private Instant createdAt = Instant.now();
}
