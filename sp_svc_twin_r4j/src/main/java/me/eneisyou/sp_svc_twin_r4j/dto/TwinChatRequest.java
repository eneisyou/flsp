package me.eneisyou.sp_svc_twin_r4j.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】数字分身对话请求入参 DTO（对应 {@code POST /api/v1/twin/chat} 请求体）
 * <p>
 * - 职责：以不可变 Java 25 {@code record} 接收并装入前端发送的用户提问及可选访客身份信息，并在进入业务编排前
 *   通过 Jakarta Bean Validation 注解拦住空白提问或超长恶意载荷，保护下游大模型与微服务资源。
 * - 上下游引用：
 *   * 前端发送方：{@code fl_app_client} 客户端通过 {@code FlspApiClient} 发起 JSON POST 请求；
 *   * 后端消费方：{@link me.eneisyou.sp_svc_twin_r4j.controller.TwinController#chat} 接收校验后转交 {@code TwinChatService}。
 */
public record TwinChatRequest(
        // 【注解】@NotBlank：Jakarta Bean Validation 非空白校验注解，要求提问字符串既不能为 null 也不能只包含空格或换行，防止无效空请求白白消耗限流配额与下游算力。
        @NotBlank(message = "提问内容不能为空")
        // 【注解】@Size：Jakarta Bean Validation 长度边界约束注解，将单次提问文本上限严格锁定在 1000 字符以内，既控制大模型上下文 Token 成本也防止超长恶意报文攻击。
        @Size(max = 1000, message = "提问长度不能超过 1000 字符")
        String question,

        // 【注解】@JsonAlias：Jackson 反序列化字段别名注解，使本入参同时兼容前端按蛇形协议传来的 "visitor_name" 以及传统 Java 驼峰格式 "visitorName"，降低跨端联调出错率。
        @JsonAlias("visitor_name")
        // 【注解】@Size：限制可选访客姓名的最大字符长度为 64，确保与下游访客微服务数据库字段长度约束完全对齐，避免跨服务入库时触发字段截断异常。
        @Size(max = 64)
        String visitorName,

        // 【注解】@Size：限制可选访客所属公司或团队名称不超过 120 字符，在进入跨服务调用前即完成输入边界防御。
        @Size(max = 120)
        String company,

        // 【注解】@Size：限制可选联系方式（如邮箱或微信号）不超过 120 字符，该字段同时会作为 TwinSessionManager 生成 Redis 会话键的首选业务标识。
        @Size(max = 120)
        String contact
) {
    /**
     * 【作用】提供单参数便捷构造器，方便匿名访客快速提问或在自动化测试中省去填写三个可选访客字段的样板代码。
     */
    public TwinChatRequest(String question) {
        this(question, null, null, null);
    }
}
