package me.eneisyou.sp_svc_visitor.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】提交访客留言/面试邀约入参 DTO（同时兼容驼峰与蛇形字段反序列化）
 * <p>
 * - 上下游引用：
 *   * 前端 {@code da_pkg_common/.../CreateVisitorMessagePayload} 发送蛇形 JSON（{@code visitor_name} / {@code message_type}）；
 *   * 后端 {@code sp_svc_twin/.../TwinVisitorInviteRequest} 通过 {@code @HttpExchange} 发送驼峰 JSON（{@code visitorName} / {@code messageType}）。
 */
public record CreateVisitorMessageRequest(
        // 【注解】@JsonAlias：Jackson 反序列化别名注解，允许 JSON 入参同时使用蛇形 "visitor_name" 与默认驼峰 "visitorName"
        //   - 底层机制：仅影响反序列化（读入 JSON）时的字段匹配表，不改变序列化输出字段名（与双向生效的 @JsonProperty 区分）；
        //   - [取舍] 零额外转换层即平滑兼容 Flutter 蛇形契约与内部 Java 微服务驼峰契约。
        @JsonAlias("visitor_name")
        // 【注解】@NotBlank：Jakarta Bean Validation 必填校验（要求非 null 且 trim() 后长度 > 0）
        //   - 底层机制：在 VisitorController#submitMessage 入口经 @Valid 触发，不通过时返回指定 message。
        @NotBlank(message = "访客姓名不能为空")
        // 【注解】@Size：Jakarta Bean Validation 字符长度上限校验（与数据库 t_visitor_message.visitor_name VARCHAR(64) 严格对齐，防 SQL 截断异常）
        @Size(max = 64, message = "访客姓名不能超过 64 字符")
        String visitorName,

        // 【注解】@Size：限制公司名称最长 120 字符（可空，与表字段 company VARCHAR(120) 对齐）
        @Size(max = 120)
        String company,

        // 【注解】@Size：限制访客职位最长 80 字符（可空，与表字段 role VARCHAR(80) 对齐）
        @Size(max = 80)
        String role,

        // 【注解】@Size：限制联系方式最长 120 字符（可空，与表字段 contact VARCHAR(120) 对齐）
        @Size(max = 120)
        String contact,

        // 【注解】@JsonAlias：兼容蛇形 "message_type" 与驼峰 "messageType" 两种入参写法
        @JsonAlias("message_type")
        // 【注解】@Size：限制消息类型标识最长 32 字符（GUESTBOOK / INTERVIEW_INVITE）
        @Size(max = 32)
        String messageType,

        // 【注解】@NotBlank：强制要求留言或面试邀约正文非空白
        @NotBlank(message = "留言或邀约内容不能为空")
        // 【注解】@Size：限制单条正文不超过 2000 字符，防止恶意大报文撑爆存储与网络带宽
        @Size(max = 2000, message = "内容长度不能超过 2000 字符")
        String content
) {
}
