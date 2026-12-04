package me.eneisyou.sp_svc_twin_r4j.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】数字分身对话请求入参模型（sp_svc_twin_r4j/.../dto/TwinChatRequest.java）
 * <p>
 * - 所属层级：后端控制层 -> 请求入参数据传输对象（dto/）。
 * - 【作用与原理】
 *   用不可变的 Java 25 {@code record} 接收 {@code POST /api/v1/twin/chat} 请求体里的用户提问以及可选的访客身份信息，
 *   在进入业务处理前先用 Jakarta 参数校验注解挡住空白提问和超长文本，保护下游大模型预算与微服务资源。
 * - 【数据流向】
 *   前端 {@code FlspApiClient} 发送 JSON → {@link me.eneisyou.sp_svc_twin_r4j.controller.TwinController#chat} 用 Jackson 3
 *   解析并校验成当前对象 → 传入 {@code TwinChatService#chat} 执行问答与会话保存。
 */
public record TwinChatRequest(
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：要求提问内容既不能是 `null`，也不能只填空格或换行，
        //   防止无效空问题白白消耗限流配额与大模型调用次数。
        @NotBlank(message = "提问内容不能为空")
        // 【注解】@Size(max = 1000)（来自 Jakarta Bean Validation）：限制单次提问最多 1000 个字符，
        //   既控制大模型 Token 费用，也能防止恶意超长报文攻击。
        @Size(max = 1000, message = "提问长度不能超过 1000 字符")
        String question,

        // 【注解】@JsonAlias("visitor_name")（来自 Jackson）：反序列化别名注解，允许外部请求既可以传蛇形键 `"visitor_name"`，
        //   也可以传驼峰键 `"visitorName"`，降低前后端和第三方调试工具的联调出错率。
        @JsonAlias("visitor_name")
        // 【注解】@Size(max = 64)（来自 Jakarta Bean Validation）：限制可选访客称呼长度不超过 64 字符，
        //   与下游访客微服务数据库表字段长度保持一致，避免跨服务写入时触发字段超长报错。
        @Size(max = 64)
        String visitorName,

        // 【注解】@Size(max = 120)（来自 Jakarta Bean Validation）：限制可选公司或团队名称不超过 120 字符。
        @Size(max = 120)
        String company,

        // 【注解】@Size(max = 120)（来自 Jakarta Bean Validation）：限制可选联系方式（邮箱/微信等）不超过 120 字符；
        //   `TwinSessionManager` 也会优先使用这个字段作为 Redis 会话编号。
        @Size(max = 120)
        String contact
) {
    /**
     * 【作用与原理】提供单参数便捷构造器，方便匿名访客只传一个问题，或者单元测试省略后三个可选字段。
     */
    public TwinChatRequest(String question) {
        this(question, null, null, null);
    }
}
