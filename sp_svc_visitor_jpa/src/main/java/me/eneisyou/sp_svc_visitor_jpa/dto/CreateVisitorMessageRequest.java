package me.eneisyou.sp_svc_visitor_jpa.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】访客提交留言或面试邀约的 HTTP 请求体 DTO（Java 25 不可变 {@code record}）
 * <p>
 * - 职责：接收前端表单和数字分身服务发来的 JSON 提交数据，并在进入业务层之前自动完成非空与长度校验，
 *   同时兼容蛇形命名（{@code visitor_name} / {@code message_type}）与驼峰命名（{@code visitorName} / {@code messageType}）。
 * - 上下游引用：
 *   * 上游调用方：Flutter 前端 {@code da_pkg_common} 发送蛇形字段 JSON，数字分身 {@code sp_svc_twin} 发送驼峰字段 JSON；
 *   * 下游消费方：经由 {@code VisitorController#submitMessage} 的 {@code @Valid @RequestBody} 校验放行后交给 {@code VisitorService}。
 * <p>
 * - 【现代 Java 25 {@code record} vs 旧版 Lombok {@code @Value} 写法对照教学】
 *   在 Java 16 之前，为了让请求 DTO 保持“构造后不可篡改、自带 equals/hashCode/toString”，大家常写 Lombok {@code @Value}：
 *   <pre>{@code
 *   // 旧版等价写法（依赖 Lombok 编译期改写字节码生成 private final 字段、全参构造器、getter、equals、hashCode、toString）：
 *   @Value
 *   public class CreateVisitorMessageRequest {
 *       @JsonAlias("visitor_name") @NotBlank @Size(max = 64) String visitorName;
 *       @Size(max = 120) String company;
 *       @Size(max = 80) String role;
 *       @Size(max = 120) String contact;
 *       @JsonAlias("message_type") @Size(max = 32) String messageType;
 *       @NotBlank @Size(max = 2000) String content;
 *   }
 *   }</pre>
 *   现在升级到 Java 25 后，语言原生 {@code record} 已经把不可变数据载体做成标准语法：不需要 Lombok 介入，
 *   Jackson 3 对 {@code record} 规范构造器原生支持且对 GraalVM 原生镜像最友好，所以所有只读请求体和事件对象都首选 {@code record}。
 */
public record CreateVisitorMessageRequest(
        // 【注解】@JsonAlias：告诉 Jackson 在把请求 JSON 反序列化成对象时，除了默认的驼峰字段名 visitorName 之外，
        //   也同样认出前端 Flutter 传来的蛇形字段名 visitor_name，这样两端不用各写一套转换代码就能无缝互通。
        @JsonAlias("visitor_name")
        // 【注解】@NotBlank：Jakarta 参数校验注解，要求访客姓名既不能是 null，去掉首尾空格后也不能是空字符串。
        //   它在请求刚进入 VisitorController#submitMessage 时被 @Valid 触发，不合规会被全局异常处理器直接拦下返回 400。
        @NotBlank(message = "访客姓名不能为空")
        // 【注解】@Size：限制访客姓名最长不超过 64 个字符，长度上限与数据库表 t_visitor_message.visitor_name 完全一致，
        //   把超长垃圾输入提前挡在控制层门外，避免流到数据库层才爆出字段截断 SQL 异常。
        @Size(max = 64, message = "访客姓名不能超过 64 字符")
        String visitorName,

        // 【注解】@Size：访客所在公司是选填字段，但只要填了就不能超过 120 个字符，与表结构里的 company VARCHAR(120) 严格对齐，
        //   防止异常长字符串穿透到持久层引发不必要的数据库报错。
        @Size(max = 120)
        String company,

        // 【注解】@Size：访客职位同样是选填字段，最大长度控制在 80 个字符以内，与数据库表字段 role VARCHAR(80) 保持一致，
        //   确保入库时不会触发列宽溢出问题。
        @Size(max = 80)
        String role,

        // 【注解】@Size：访客隐私联系方式（如邮箱或微信号）允许留空，填写时限制在 120 个字符以内以匹配数据库 contact 列宽度，
        //   并且落库后在实体 toString 中会被刻意屏蔽，防止敏感联系方式意外打进服务器日志。
        @Size(max = 120)
        String contact,

        // 【注解】@JsonAlias：允许外部调用方在 JSON 里传蛇形键名 message_type，或者按 Java 习惯传驼峰键名 messageType，
        //   让 Flutter 移动端和内部 Spring 微服务都可以用各自最顺手的命名风格直接调用同一接口。
        @JsonAlias("message_type")
        // 【注解】@Size：限制留言业务类型标识（例如 GUESTBOOK 或 INTERVIEW_INVITE）最长 32 个字符，
        //   与数据库列 message_type VARCHAR(32) 对齐，留空时业务层会自动补成默认的 GUESTBOOK。
        @Size(max = 32)
        String messageType,

        // 【注解】@NotBlank：强制要求留言或面试邀约的正文不能为空白，因为没有实质内容的提交毫无业务意义，
        //   一旦校验不通过会直接把中文提示语封装进统一错误信封返回给前端表单展示。
        @NotBlank(message = "留言或邀约内容不能为空")
        // 【注解】@Size：把单条留言正文限制在 2000 个字符以内，既能容纳详尽的面试邀约说明，
        //   又能有效防止恶意脚本发送几兆超大文本把服务内存和数据库磁盘撑爆。
        @Size(max = 2000, message = "内容长度不能超过 2000 字符")
        String content
) {
}
