package me.eneisyou.sp_svc_visitor_mybatis.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】访客提交留言或面试邀约的 HTTP 请求体 DTO（sp_svc_visitor_mybatis/.../dto/CreateVisitorMessageRequest.java）
 * <p>
 * - 所属层级：访客互动微服务（MyBatis 版）-> 接口请求数据模型层（Java 25 不可变 {@code record}）。
 * - 【作用与原理】
 *   定义 {@code POST /api/v1/visitor/messages} 的请求 JSON 结构与字段校验规则，同时兼容前端发送的蛇形字段名
 *   （如 {@code visitor_name}、{@code message_type}）以及内部微服务发送的驼峰字段名（如 {@code visitorName}、{@code messageType}）。
 * - 【调用链路】
 *   HTTP 请求 JSON -> {@code VisitorController#submitMessage} 的 {@code @Valid @RequestBody} 反序列化并校验
 *   -> 若不合法由 {@code sp_lib_config/.../web/GlobalExceptionHandler} 直接返回 400 统一错误响应
 *   -> 校验通过后传入 {@code VisitorService#submitMessage} 组装为 {@code VisitorMessageEntity} 写入数据库。
 * - 【对比学习】
 *   1. 与 {@code sp_svc_visitor_jpa} 中的同名请求类字段与校验规则完全一致，确保客户端在 8082 与 8182 端口切换时无需修改请求体；
 *   2. Java 25 原生 {@code record} 替代旧版 Lombok {@code @Value}：早期 Java 8/11 需要写 {@code @Value public class CreateVisitorMessageRequest}
 *      依靠编译期插件生成不可变字段、全参构造、getter、equals、hashCode 和 toString；
 *      现在直接使用 {@code record} 由 Java 编译器原生生成，既不依赖 Lombok 插件，也对 Jackson 3 与 GraalVM 原生编译更加友好。
 */
public record CreateVisitorMessageRequest(
        // 【注解】@JsonAlias("visitor_name")（Jackson 反序列化别名注解）：除默认字段名 visitorName 外，同时接受蛇形键名 visitor_name。
        // 【作用与原理】一份请求模型即可同时服务 Flutter 前端（蛇形 JSON）和内部 Spring 微服务（驼峰 JSON），无需维护两套请求类。
        @JsonAlias("visitor_name")
        // 【注解】@NotBlank（Jakarta Bean Validation）：要求访客姓名不能为 null，且去掉首尾空格后长度必须大于 0。
        // 【规则级别】[工程规范] 在接口入口挡住空白无效提交，由 GlobalExceptionHandler 统一返回 HTTP 400 与中文提示。
        @NotBlank(message = "访客姓名不能为空")
        // 【注解】@Size(max = 64)（Jakarta Bean Validation）：限制访客姓名不超过 64 个字符，与表 t_visitor_message.visitor_name 列宽一致。
        // 【避坑提醒】入口长度校验能避免超长文本穿透到 MyBatis SQL 执行阶段才抛出数据库字段截断异常。
        @Size(max = 64, message = "访客姓名不能超过 64 字符")
        String visitorName,

        // 【注解】@Size(max = 120)（Jakarta Bean Validation）：公司名称允许留空，填写时不超过 120 个字符，对齐物理列 company VARCHAR(120)。
        // 【作用与原理】若前端传入纯空格，下游 VisitorService#trimToNull 会将其规整为 null 后再存入数据库。
        @Size(max = 120)
        String company,

        // 【注解】@Size(max = 80)（Jakarta Bean Validation）：访客职位允许留空，填写时不超过 80 个字符，对齐物理列 role VARCHAR(80)。
        @Size(max = 80)
        String role,

        // 【注解】@Size(max = 120)（Jakarta Bean Validation）：访客联系方式为选填隐私信息，上限 120 个字符，对齐物理列 contact VARCHAR(120)。
        // 【避坑提醒】该字段存入数据库供博主回联，但在实体类已通过 @ToString(exclude = "contact") 排除，且绝不放入消息事件与审计详情。
        @Size(max = 120)
        String contact,

        // 【注解】@JsonAlias("message_type")（Jackson 反序列化别名注解）：同时识别蛇形键名 message_type 与驼峰键名 messageType。
        // 【作用与原理】调用方不传或传空时，VisitorService 会默认归类为普通留言 GUESTBOOK。
        @JsonAlias("message_type")
        // 【注解】@Size(max = 32)（Jakarta Bean Validation）：限制留言类型标识不超过 32 个字符（如 GUESTBOOK 或 INTERVIEW_INVITE），匹配表列宽。
        @Size(max = 32)
        String messageType,

        // 【注解】@NotBlank（Jakarta Bean Validation）：强制要求留言或面试邀约正文不能为空白，避免产生无意义空记录。
        @NotBlank(message = "留言或邀约内容不能为空")
        // 【注解】@Size(max = 2000)（Jakarta Bean Validation）：将正文上限设为 2000 个字符，既满足详细面试沟通需要，又防止超大请求体消耗内存。
        @Size(max = 2000, message = "内容长度不能超过 2000 字符")
        String content
) {
}
