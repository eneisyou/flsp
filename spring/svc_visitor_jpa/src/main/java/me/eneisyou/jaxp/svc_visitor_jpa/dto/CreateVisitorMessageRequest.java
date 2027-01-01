// 声明本记录类所属包路径，位于纯 Spring Data JPA 访客业务模块的请求传输对象（DTO）包下
package me.eneisyou.jaxp.svc_visitor_jpa.dto;

// 引入 Jackson 反序列化别名注解，使同一 record 字段同时兼容蛇形与驼峰 JSON 键名
import com.fasterxml.jackson.annotation.JsonAlias;
// 引入 Jakarta Bean Validation 非空白字符串校验注解
import jakarta.validation.constraints.NotBlank;
// 引入 Jakarta Bean Validation 字符串长度限制注解
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】访客提交留言或面试邀约的 HTTP 请求入参对象（{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/dto/CreateVisitorMessageRequest.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; Web 请求模型（DTO）层（Java 25 不可变 {@code record}）。
 * - 【作用与原理】
 *   定义 {@code POST /api/v1/visitor/messages} 的 JSON 请求体结构与校验规则，并借助 {@code @JsonAlias} 同时兼容：
 *   - React 前端 {@code react/lib_common/src/data/client/jaxpApiClient.js} 发送的蛇形键名（{@code visitor_name}、{@code message_type}）；
 *   - Swagger UI 或调试工具发送的驼峰键名（{@code visitorName}、{@code messageType}）。
 *   同时彻底隔离外部入参与内部持久化实体 {@code VisitorMessageEntity} 的 {@code id}/{@code approved}/{@code createdAt} 字段，防止伪造审核通过状态。
 * - 【调用链路】
 *   1. 外部 HTTP 请求：JSON -&gt; {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/controller/VisitorController.java}
 *      的 {@code @Valid @RequestBody} 反序列化并校验（非法由 {@code spring/lib_config/.../GlobalExceptionHandler.java} 返回 HTTP 400）
 *      -&gt; {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java}；
 *   2. 同进程直调：{@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/ai/TwinResumeAiTools.java} 经
 *      {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java} 传入 {@code SubmitVisitorMessageCommand} -&gt;
 *      {@code VisitorService#submitMessage(SubmitVisitorMessageCommand, String)} 转为本 {@code record} 复用同一套写入流程。
 * - 【对比学习】
 *   - 与对照组 {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/dto/CreateVisitorMessageRequest.java} 100% 一致；
 *   - 使用 Java 25 原生 {@code record} 替代旧版 Lombok {@code @Value}，零字节码改写且对 Jackson 3 与 GraalVM AOT 更加友好。
 */
public record CreateVisitorMessageRequest(
        // 【参数】访客显示姓名；兼容 JSON 键 `visitorName` 与 `visitor_name`，写入表列 `visitor.t_visitor_message.visitor_name`（VARCHAR(64) NOT NULL）
        // 【注解】@JsonAlias("visitor_name")（来自 Jackson）：反序列化时同时识别蛇形键 `visitor_name` 与驼峰键 `visitorName`；
        //   相比 `@JsonProperty("visitor_name")` 会拒绝驼峰键，`@JsonAlias` 可同时服务两类调用方。
        @JsonAlias("visitor_name")
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：禁止 null、空串及纯空白，不合法时转 HTTP 400。
        @NotBlank(message = "访客姓名不能为空")
        // 【注解】@Size(max = 64)（来自 Jakarta Bean Validation）：限制最大 64 字符，对齐 `001-init-visitor-schema.yml` 列宽；等效于 Hibernate 专有 `@Length(max = 64)`。
        @Size(max = 64, message = "访客姓名不能超过 64 字符")
        String visitorName,

        // 【参数】访客所属公司名称，选填项；纯空白由 `VisitorService#trimToNull` 转为 `null`，写入 `visitor.t_visitor_message.company`（VARCHAR(120)）
        // 【注解】@Size(max = 120)：非 null 时限制最大 120 字符，对齐 `t_visitor_message.company VARCHAR(120)`。
        @Size(max = 120)
        String company,

        // 【参数】访客岗位或头衔，选填项；写入 `visitor.t_visitor_message.role`（VARCHAR(80)）
        // 【注解】@Size(max = 80)：非 null 时限制最大 80 字符，对齐 `t_visitor_message.role VARCHAR(80)`。
        @Size(max = 80)
        String role,

        // 【参数】访客私密联系方式（邮箱/微信号/电话），选填项；写入 `visitor.t_visitor_message.contact`（VARCHAR(120)），
        // 已在 `VisitorMessageEntity` 通过 `@ToString(exclude = "contact")` 屏蔽，绝不进入审计表或外部事件
        // 【注解】@Size(max = 120)：非 null 时限制最大 120 字符，对齐 `t_visitor_message.contact VARCHAR(120)`。
        @Size(max = 120)
        String contact,

        // 【参数】留言业务类型（如 `"GUESTBOOK"`、`"INTERVIEW_INVITE"`），选填项；缺省时由 `VisitorService` 补为 `"GUESTBOOK"`，写入 `visitor.t_visitor_message.message_type`（VARCHAR(32)）
        // 【注解】@JsonAlias("message_type")（来自 Jackson）：同时识别蛇形键 `message_type` 与驼峰键 `messageType`。
        @JsonAlias("message_type")
        // 【注解】@Size(max = 32)：限制最大 32 字符，对齐 `t_visitor_message.message_type VARCHAR(32)`。
        @Size(max = 32)
        String messageType,

        // 【参数】留言或面试邀约正文长文本；写入 `visitor.t_visitor_message.content`（TEXT NOT NULL）
        // 【注解】@NotBlank：强制正文不能为空白。
        @NotBlank(message = "留言或邀约内容不能为空")
        // 【注解】@Size(max = 2000)：限制正文不超过 2000 字符，防止超大请求体消耗内存与存储。
        @Size(max = 2000, message = "内容长度不能超过 2000 字符")
        String content
) {
    // Java record 自动生成全参规范构造器与字段访问器，无需额外方法体
}
