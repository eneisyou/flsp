package me.eneisyou.sp_svc_visitor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * 【L1 文件定位】访客留言与面试邀约 JPA 实体（对应 {@code visitor.t_visitor_message}）
 * <p>
 * - 审核状态机：{@code approved} 默认 {@code false}（先审后发，防垃圾广告污染简历首页）；
 *   管理员在 {@code sp_svc_admin} 后台点击通过后触发 {@code PATCH /api/v1/visitor/messages/{id}/approve} 置为 {@code true}。
 */
// 【注解】@Getter：Lombok 编译期注解，为所有字段自动生成 getter（JPA 实体推荐用 @Getter/@Setter 替代 @Data，避免 equals/toString 坑）
@Getter
// 【注解】@Setter：Lombok 编译期注解，为实体可变属性生成 setter
@Setter
// 【注解】@Entity：声明本类为 JPA 持久化实体，纳入 Hibernate 一级缓存与脏检查（Dirty Checking）管理
@Entity
// 【注解】@Table：绑定物理表 visitor.t_visitor_message（由 Liquibase 001-init-visitor-schema.yaml 创建）
@Table(name = "t_visitor_message")
public class VisitorMessageEntity {

    // 【注解】@Id：声明数据库主键字段
    @Id
    // 【注解】@GeneratedValue：委托底层数据库自增主键列（IDENTITY）生成唯一 ID
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 【注解】@Column：映射必填访客姓名列 visitor_name（VARCHAR(64) NOT NULL）
    @Column(name = "visitor_name", nullable = false, length = 64)
    private String visitorName;

    // 【注解】@Column：映射访客所属公司列 company（可空，最长 120 字符）
    @Column(length = 120)
    private String company;

    // 【注解】@Column：映射访客职位列 role（可空，最长 80 字符）
    @Column(length = 80)
    private String role;

    // 【注解】@Column：映射联系方式列 contact（可空，最长 120 字符）
    @Column(length = 120)
    private String contact;

    /** 【作用】业务类型枚举字符串：{@code GUESTBOOK}（公开留言）或 {@code INTERVIEW_INVITE}（面试邀约） */
    // 【注解】@Column：映射消息类型列 message_type（非空，最长 32 字符，默认 GUESTBOOK）
    @Column(name = "message_type", nullable = false, length = 32)
    private String messageType = "GUESTBOOK";

    // 【注解】@Column：映射留言正文列 content（非空，指定数据库 TEXT 长文本类型以容纳最多 2000 字符）
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    /** 【作用】内容安全审核标志，配合复合索引 {@code idx_visitor_message_approved_created} 加速前台公开列表查询 */
    // 【注解】@Column：映射审核状态布尔列 approved（非空，默认 false 实现先审后发）
    @Column(nullable = false)
    private boolean approved = false;

    // 【注解】@Column：映射留言创建时间列 created_at（UTC Instant）
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();
}
