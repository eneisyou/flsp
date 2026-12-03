package me.eneisyou.sp_svc_twin_vt.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】数字分身对话请求入参 DTO（对应 {@code POST /api/v1/twin/chat} 请求体）
 * <p>
 * - 职责：与传统路线姐妹服务 {@code sp_svc_twin_r4j} 保持 100% 相同的对外 JSON 字段契约与校验规则，
 *   确保前端调用方无需感知后端到底是经典平台线程还是 Java 25 虚拟线程即可无痛切换端口。
 * - 上下游引用：
 *   * 前端发送方：{@code fl_app_client} 客户端通过统一 API 客户端发送 JSON 提问体；
 *   * 后端消费方：{@link me.eneisyou.sp_svc_twin_vt.controller.TwinController#chat} 校验后转交 {@code TwinChatService}。
 */
public record TwinChatRequest(
        // 【注解】@NotBlank：Jakarta Bean Validation 必填非空白校验注解，拦截空字符串或纯空白字符提问，避免无效请求白白触发跨服务调用与大模型计费。
        @NotBlank(message = "提问内容不能为空")
        // 【注解】@Size：Jakarta Bean Validation 长度上限约束，限制单次提问不超过 1000 个字符，保护提示词上下文长度并防范异常大包攻击。
        @Size(max = 1000, message = "提问长度不能超过 1000 字符")
        String question,

        // 【注解】@JsonAlias：Jackson 反序列化字段别名注解，让外部请求体 JSON 里无论传蛇形 "visitor_name" 还是驼峰 "visitorName"，都能准确填进下面这个 visitorName 字段。
        @JsonAlias("visitor_name")
        // 【注解】@Size：限制可选访客姓名最多 64 个字符，确保向下游访客微服务转发邀约时完全满足其表结构字段长度要求。
        @Size(max = 64)
        String visitorName,

        // 【注解】@Size：限制可选访客所属公司或招聘团队名称最多 120 个字符，在控制器边界即完成安全长度防护。
        @Size(max = 120)
        String company,

        // 【注解】@Size：限制可选访客联系方式最多 120 个字符，该值将优先用于生成 TwinSessionManager 的规范 Redis 会话键。
        @Size(max = 120)
        String contact
) {
    /**
     * 【作用】提供单参数便捷构造器，方便匿名访客快速发起对话或在测试代码中简洁构造提问对象。
     */
    public TwinChatRequest(String question) {
        this(question, null, null, null);
    }
}
