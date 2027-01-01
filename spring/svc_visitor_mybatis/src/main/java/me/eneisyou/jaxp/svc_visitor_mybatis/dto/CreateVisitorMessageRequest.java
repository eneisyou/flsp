// 声明本记录类所属包路径，位于纯 MyBatis 访客业务模块的请求传输对象（DTO）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.dto;

// 引入 Jackson 反序列化别名注解，使同一 record 字段同时兼容蛇形与驼峰 JSON 键名
import com.fasterxml.jackson.annotation.JsonAlias;
// 引入 Jakarta Bean Validation 非空白字符串校验注解
import jakarta.validation.constraints.NotBlank;
// 引入 Jakarta Bean Validation 字符串长度限制注解
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】访客提交留言或面试邀约的 HTTP 请求入参对象（{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/dto/CreateVisitorMessageRequest.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; Web 请求模型（DTO）层（Java 25 不可变 {@code record}）。
 * - 【作用与原理】
 *   定义 {@code POST /api/v1/visitor/messages} 的 JSON 请求体结构与校验约束，并利用 {@code @JsonAlias} 同时兼容：
 *   - React 前端 {@code react/lib_common/src/data/client/jaxpApiClient.js} 提交的蛇形键名（{@code visitor_name}、{@code message_type}）；
 *   - Swagger UI 或调试工具提交的驼峰键名（{@code visitorName}、{@code messageType}）。
 *   同时隔离外部输入与服务端控制的 {@code id}、{@code approved}、{@code createdAt}，防止客户端伪造 {@code approved: true} 绕过后台审核直接公开显示。
 * - 【调用链路】
 *   1. 外部 HTTP 请求：JSON -&gt; {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/controller/VisitorController.java}
 *      的 {@code submitMessage} 上 {@code @Valid @RequestBody} 反序列化并校验（非法时由 {@code spring/lib_config/.../GlobalExceptionHandler.java} 返回 HTTP 400）
 *      -&gt; {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java} 的 {@code submitMessage}；
 *   2. 同进程直调：{@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/ai/TwinResumeAiTools.java} 通过
 *      {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java} 传入 {@code SubmitVisitorMessageCommand} -&gt;
 *      {@code VisitorService#submitMessage(SubmitVisitorMessageCommand, String)} 转为本 {@code record} 复用同一套限流、入库、审计和异步推送流程。
 * - 【对比学习】
 *   - 与对照组 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/dto/CreateVisitorMessageRequest.java} 字段和约束 100% 一致；
 *   - 用 Java 25 原生 {@code record} 替代旧版 Lombok {@code @Value}，零字节码插件依赖且对 Jackson 3 与 GraalVM AOT 更友好。
 */
public record CreateVisitorMessageRequest(
        // 【参数】访客显示姓名；同时接受 JSON 键 `visitorName` 与 `visitor_name`，写入表列 `visitor.t_visitor_message.visitor_name`（VARCHAR(64) NOT NULL）
        // 【注解】@JsonAlias("visitor_name")（来自 Jackson）：
        //   1. 作用与效果：反序列化时除默认驼峰键 `visitorName` 外，也把蛇形键 `visitor_name` 映射到本字段（不影响序列化输出键名）。
        //   2. 等效替代：`@JsonProperty("visitor_name")` 会强制只认蛇形键名并拒绝驼峰键；`@JsonAlias` 可以两种命名都接受。
        @JsonAlias("visitor_name")
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：拒绝 null、空串与纯空白，不合法时由 `GlobalExceptionHandler` 返回 HTTP 400。
        // 【规则级别】《工程规范》 必填校验集中在入口 DTO 声明，避免空值穿透到 Service 或数据库层。
        @NotBlank(message = "访客姓名不能为空")
        // 【注解】@Size(max = 64)（来自 Jakarta Bean Validation）：限制长度不超过 64，对齐 `001-init-visitor-schema.yml` 中 `visitor_name VARCHAR(64)`；
        //   等效于 Hibernate 专有 `@Length(max = 64)`。
        @Size(max = 64, message = "访客姓名不能超过 64 字符")
        String visitorName,

        // 【参数】访客所属公司或组织名称，选填项；纯空白时由 `VisitorService#trimToNull` 转为 `null`，写入 `visitor.t_visitor_message.company`（VARCHAR(120)）
        // 【注解】@Size(max = 120)：非 null 时校验不超过 120 字符，对齐 `t_visitor_message.company VARCHAR(120)`。
        @Size(max = 120)
        String company,

        // 【参数】访客岗位或头衔（如 "Tech Recruiter"），选填项；写入 `visitor.t_visitor_message.role`（VARCHAR(80)）
        // 【注解】@Size(max = 80)：非 null 时校验不超过 80 字符，对齐 `t_visitor_message.role VARCHAR(80)`。
        @Size(max = 80)
        String role,

        // 【参数】访客私密联系方式（邮箱/微信/电话），选填项；写入 `visitor.t_visitor_message.contact`（VARCHAR(120)）供博主回联
        // 【避坑提醒】该字段属于隐私信息，`VisitorMessageEntity` 已用 `@ToString(exclude = "contact")` 禁止日志打印，且绝不进入审计表或 CloudEvent 载荷。
        // 【注解】@Size(max = 120)：非 null 时校验不超过 120 字符，对齐 `t_visitor_message.contact VARCHAR(120)`。
        @Size(max = 120)
        String contact,

        // 【参数】留言业务类型（例如 `"GUESTBOOK"` 或 `"INTERVIEW_INVITE"`），选填项；缺省或空白时由 `VisitorService#normalizeMessageType` 归为 `"GUESTBOOK"`；
        // 写入 `visitor.t_visitor_message.message_type`（VARCHAR(32) NOT NULL）
        // 【注解】@JsonAlias("message_type")（来自 Jackson）：同时接受蛇形键 `message_type` 与驼峰键 `messageType`。
        @JsonAlias("message_type")
        // 【注解】@Size(max = 32)：限制长度不超过 32 字符，对齐 `t_visitor_message.message_type VARCHAR(32)`。
        @Size(max = 32)
        String messageType,

        // 【参数】留言或面试邀约正文内容；写入 `visitor.t_visitor_message.content`（TEXT NOT NULL）
        // 【注解】@NotBlank：强制正文非空白，拦截无意义空提交。
        @NotBlank(message = "留言或邀约内容不能为空")
        // 【注解】@Size(max = 2000)：将正文长度控制在 2000 字符以内，兼顾面试详述需求与防超大请求体内存占用。
        @Size(max = 2000, message = "内容长度不能超过 2000 字符")
        String content
) {
    // Java record 自动提供全参规范构造器与字段访问器，无需额外方法体
}
