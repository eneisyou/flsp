package me.eneisyou.sp_svc_twin.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】数字分身对话请求入参 DTO（对应 {@code POST /api/v1/twin/chat}）
 * <p>
 * - 上下游联动：前端 {@code fl_app_client} 的「04 AI 数字分身」专栏通过 {@code FlspApiClient#chatWithTwin} 发送本结构。
 */
public record TwinChatRequest(
        // 【注解】@NotBlank：Jakarta Bean Validation 必填校验，防止提交纯空白提问浪费算力与网络调用
        @NotBlank(message = "提问内容不能为空")
        // 【注解】@Size：限制单次提问不超过 1000 字符，控制 Prompt Token 上限并防范大报文滥用
        @Size(max = 1000, message = "提问长度不能超过 1000 字符")
        String question,

        // 【注解】@JsonAlias：Jackson 反序列化别名注解，允许前端发送蛇形 "visitor_name" 或 Java 驼峰 "visitorName" 均可正确映射
        @JsonAlias("visitor_name")
        // 【注解】@Size：限制可选访客姓名最长 64 字符（与 sp_svc_visitor 字段长度对齐）
        @Size(max = 64)
        String visitorName,

        // 【注解】@Size：限制可选访客公司名称最长 120 字符
        @Size(max = 120)
        String company,

        // 【注解】@Size：限制可选联系方式最长 120 字符（兼作 TwinSessionStore 的会话键）
        @Size(max = 120)
        String contact
) {
    /** 【作用】便捷单参构造器，供单元测试或匿名访客快速提问 */
    public TwinChatRequest(String question) {
        this(question, null, null, null);
    }
}
