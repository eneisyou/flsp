package me.eneisyou.sp_svc_visitor_jpa.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】访客提交留言或面试邀约的 HTTP 请求体对象（sp_svc_visitor_jpa/.../dto/CreateVisitorMessageRequest.java）
 * <p>
 * - 所属层级：微服务 Web 入参 DTO 层（Java 25 不可变 {@code record}）。
 * - 【作用与原理】
 *   接收外部 HTTP 请求体 JSON，并在进入业务层之前借助 Jakarta Validation 注解完成非空与最大长度检查。
 *   通过 {@code @JsonAlias} 同时兼容蛇形字段名（{@code visitor_name}、{@code message_type}）和驼峰字段名
 *   （{@code visitorName}、{@code messageType}），让不同命名风格的调用方都能直接调用同一个接口。
 * - 【数据流向】
 *   Flutter 前端 {@code da_pkg_common}（发送蛇形 JSON）或数字分身服务 {@code sp_svc_twin}（发送驼峰 JSON）
 *   -> {@code VisitorController#submitMessage} 通过 {@code @Valid @RequestBody} 反序列化并校验
 *   -> 校验不通过直接由 {@code sp_lib_config/.../GlobalExceptionHandler} 返回 400 错误响应；
 *      校验通过则交给 {@code VisitorService#submitMessage} 转为 {@code VisitorMessageEntity} 写入数据库。
 * - 【对比学习】为什么这里使用 Java 25 原生 {@code record}，而不再用旧版 Lombok {@code @Value}？
 *   在 Java 16 之前，为了让不可变 DTO 自动拥有 {@code private final} 字段、全参构造器、读取方法以及 {@code equals/hashCode/toString}，
 *   通常要写成 Lombok {@code @Value public class CreateVisitorMessageRequest { ... }}。
 *   在 Java 25 中，语言原生 {@code record} 已经把不可变数据载体做成标准语法，不需要 Lombok 修改字节码，
 *   而且 Spring Boot 4 默认使用的 Jackson 3 与 GraalVM 原生编译对 {@code record} 支持更加直接稳定。
 */
public record CreateVisitorMessageRequest(
        // 【注解】@JsonAlias("visitor_name")（来自 Jackson）：在反序列化 JSON 时，除了默认的驼峰字段名 `visitorName` 外，
        //   也能识别 Flutter 前端发送的蛇形字段名 `visitor_name`。
        // 【规则级别】[工程规范] 对外 REST 入参兼容蛇形与驼峰命名，减少前端与内部微服务之间的字段名转换成本。
        @JsonAlias("visitor_name")
        // 【注解】@NotBlank（来自 Jakarta Validation）：要求访客姓名不能为 null，且去掉首尾空格后长度必须大于 0。
        // 【作用与原理】由控制器形参上的 `@Valid` 触发校验，不通过时会抛出参数校验异常并由全局异常处理器转为 400 JSON。
        @NotBlank(message = "访客姓名不能为空")
        // 【注解】@Size(max = 64)（来自 Jakarta Validation）：限制访客姓名最多 64 个字符，与数据库列 `visitor_name VARCHAR(64)` 严格对齐。
        // 【避坑提醒】把长度校验放在控制层入口，可以避免超长文本流到数据库层才触发 SQL 字段截断报错。
        @Size(max = 64, message = "访客姓名不能超过 64 字符")
        String visitorName,

        // 【注解】@Size(max = 120)（来自 Jakarta Validation）：访客所在公司为选填项，填写时限制最长 120 个字符，
        //   与数据库表 `t_visitor_message.company VARCHAR(120)` 保持一致。
        @Size(max = 120)
        String company,

        // 【注解】@Size(max = 80)（来自 Jakarta Validation）：访客职位为选填项，填写时限制最长 80 个字符，
        //   与数据库表 `t_visitor_message.role VARCHAR(80)` 保持一致。
        @Size(max = 80)
        String role,

        // 【注解】@Size(max = 120)（来自 Jakarta Validation）：访客隐私联系方式（邮箱或微信号）为选填项，最长 120 个字符，
        //   与数据库表 `t_visitor_message.contact VARCHAR(120)` 保持一致；写入实体后会在 `toString()` 中屏蔽以防日志泄漏。
        @Size(max = 120)
        String contact,

        // 【注解】@JsonAlias("message_type")（来自 Jackson）：反序列化时同时接受蛇形键名 `message_type` 与驼峰键名 `messageType`。
        @JsonAlias("message_type")
        // 【注解】@Size(max = 32)（来自 Jakarta Validation）：限制留言类型标识（如 `GUESTBOOK` 或 `INTERVIEW_INVITE`）最多 32 个字符，
        //   留空时由 `VisitorService` 自动补全为默认的 `GUESTBOOK`。
        @Size(max = 32)
        String messageType,

        // 【注解】@NotBlank（来自 Jakarta Validation）：强制要求留言或面试邀约正文不能为空白，防止提交无意义的空记录。
        @NotBlank(message = "留言或邀约内容不能为空")
        // 【注解】@Size(max = 2000)（来自 Jakarta Validation）：限制正文长度在 2000 个字符以内，
        //   既足够写清面试邀约详情，也能防止恶意请求发送超大文本消耗服务内存和数据库存储空间。
        @Size(max = 2000, message = "内容长度不能超过 2000 字符")
        String content
) {
}
