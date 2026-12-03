package me.eneisyou.sp_svc_visitor_mybatis.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】访客提交留言或面试邀约的 HTTP 请求体 DTO（Java 25 不可变 {@code record}，MyBatis 版）
 * <p>
 * - 职责：与 {@code sp_svc_visitor_jpa} 保持 100% 相同的接口入参定义和校验规则，同时兼容前端蛇形 JSON 与内部服务驼峰 JSON，
 *   确保客户端在 8082（JPA）与 8182（MyBatis）之间切换端口时不需要改动任何一行请求代码。
 * - 上下游引用：由 {@code VisitorController#submitMessage} 经 {@code @Valid @RequestBody} 校验后交给 {@code VisitorService}。
 * <p>
 * - 【现代 Java 25 {@code record} vs 旧版 Lombok {@code @Value} 写法对照教学】
 *   在早期 Java 8/11 项目里，为了写一个不可变请求 DTO，往往依赖 Lombok 的 {@code @Value} 注解：
 *   <pre>{@code
 *   // 旧版等价写法（Lombok 编译期把所有字段改成 private final，并生成全参构造器、getter、equals、hashCode、toString）：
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
 *   在 Java 25 里，语言自带的 {@code record} 原生提供完全一样的不可变值对象语义，不再依赖编译期注解插件，
 *   而且 Jackson 3 与 GraalVM 原生镜像对 {@code record} 的支持都是头等公民。
 */
public record CreateVisitorMessageRequest(
        // 【注解】@JsonAlias：告诉 Jackson 在解析请求 JSON 时既能识别驼峰键 visitorName，也能识别 Flutter 前端发来的蛇形键 visitor_name。
        //   这样只需要一个请求对象就能同时服务跨端前端和内部 Spring 微服务，避免多写一层重复适配 DTO。
        @JsonAlias("visitor_name")
        // 【注解】@NotBlank：Jakarta 参数校验注解，要求访客姓名非空且去掉首尾空格后至少包含一个有效字符。
        //   校验不通过时会由全局异常处理器直接拦截并返回状态码 400 和清晰的中文错误提示。
        @NotBlank(message = "访客姓名不能为空")
        // 【注解】@Size：把访客姓名限制在 64 个字符以内，与数据库表 t_visitor_message.visitor_name 列宽保持严格一致，
        //   防止超长脏数据穿透控制层到达 MyBatis SQL 执行阶段才抛出数据库截断异常。
        @Size(max = 64, message = "访客姓名不能超过 64 字符")
        String visitorName,

        // 【注解】@Size：访客公司名称允许留空，填写时上限为 120 个字符，与物理表 company VARCHAR(120) 对齐，
        //   确保入库安全不溢出，空白字符串会在业务层自动规整为 null。
        @Size(max = 120)
        String company,

        // 【注解】@Size：访客职位字段同样允许留空，填写时最长不超过 80 个字符，与物理表 role VARCHAR(80) 保持一致，
        //   用于在前台或后台辅助展示来访者的身份背景。
        @Size(max = 80)
        String role,

        // 【注解】@Size：访客联系方式为选填隐私信息，上限 120 字符匹配表字段 contact VARCHAR(120)，
        //   落库时存入数据库供博主联系，但会在实体 @ToString(exclude = "contact") 里屏蔽防止日志外泄。
        @Size(max = 120)
        String contact,

        // 【注解】@JsonAlias：允许请求 JSON 使用蛇形键名 message_type 或驼峰键名 messageType 两种格式传业务类型。
        //   留空时 VisitorService 会默认按普通留言 GUESTBOOK 处理，不强制调用方每次必填。
        @JsonAlias("message_type")
        // 【注解】@Size：限制留言类型标识最长 32 字符（如 GUESTBOOK / INTERVIEW_INVITE），与数据库列宽完全匹配，
        //   杜绝恶意构造超长枚举字符串冲击数据库。
        @Size(max = 32)
        String messageType,

        // 【注解】@NotBlank：强制要求留言或面试邀约正文不能为空白，保证每条提交进系统的记录都具备真实内容价值。
        //   若前端表单漏填或只敲了空格，控制器入口校验会第一时间拦下并提示用户补填。
        @NotBlank(message = "留言或邀约内容不能为空")
        // 【注解】@Size：把正文长度上限锁定在 2000 个字符以内，兼顾详细面试沟通需求与防范大报文攻击的双重目标，
        //   让接口内存占用和网络传输大小始终处于可控范围。
        @Size(max = 2000, message = "内容长度不能超过 2000 字符")
        String content
) {
}
