package me.eneisyou.sp_svc_twin_vt.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】数字分身对话请求入参 DTO（sp_svc_twin_vt/.../dto/TwinChatRequest.java）
 * <p>
 * - 所属层级：后端接口数据传输层（dto/）。
 * - 【作用与原理】
 *   使用 Java 25 不可变 {@code record} 接收 {@code POST /api/v1/twin/chat} 的 JSON 请求体，
 *   并在字段上声明 Jakarta Bean Validation 规则，确保空提问或超长异常报文在进入控制器时就被直接拦截。
 * - 【对比学习】
 *   本 DTO 的字段名、JSON 别名和长度约束与传统路线姐妹模块 {@code sp_svc_twin_r4j} 100% 一致，
 *   前端调用方不需要感知后端运行的是经典平台线程还是 Java 25 虚拟线程，只需改端口即可无缝切换。
 * - 【数据流向】
 *   Flutter 前端或 Swagger UI 发送 JSON → {@link me.eneisyou.sp_svc_twin_vt.controller.TwinController#chat}
 *   反序列化并触发 {@code @Valid} 校验 → 转交 {@code TwinChatService} 生成回答和记录会话。
 */
public record TwinChatRequest(
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：校验提问内容不能为空或纯空白，避免无效请求触发下游调用或大模型计费。
        @NotBlank(message = "提问内容不能为空")
        // 【注解】@Size（来自 Jakarta Bean Validation）：限制单次提问最多 1000 个字符，防止超长上下文拖慢处理或引发恶意大包攻击。
        @Size(max = 1000, message = "提问长度不能超过 1000 字符")
        String question,

        // 【注解】@JsonAlias（来自 Jackson）：兼容蛇形命名 `visitor_name` 和驼峰命名 `visitorName`，无论前端或测试传哪种字段名都能正确解析。
        @JsonAlias("visitor_name")
        // 【注解】@Size（来自 Jakarta Bean Validation）：限制可选访客姓名最多 64 个字符，与下游访客服务的数据库字段长度保持一致。
        @Size(max = 64)
        String visitorName,

        // 【注解】@Size（来自 Jakarta Bean Validation）：限制可选公司或招聘团队名称最多 120 个字符，在接口边界做好长度防护。
        @Size(max = 120)
        String company,

        // 【注解】@Size（来自 Jakarta Bean Validation）：限制可选联系方式最多 120 个字符；非空时会优先作为 `TwinSessionManager` 的 Redis 会话键后缀。
        @Size(max = 120)
        String contact
) {
    /**
     * 【作用与原理】提供只传提问内容的单参数便捷构造器，方便匿名访客快速提问或在单元测试中简洁构造请求对象。
     */
    public TwinChatRequest(String question) {
        this(question, null, null, null);
    }
}
