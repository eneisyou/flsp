package me.eneisyou.jaxp.svc_twin_vt.dto;

// 导入 Jackson 注解包中的 @JsonAlias；注意 Jackson 3 将核心序列化类移至 tools.jackson.databind，
// 但注解包 jackson-annotations 仍保留在 com.fasterxml.jackson.annotation 以维持生态兼容
import com.fasterxml.jackson.annotation.JsonAlias;
// 导入 Jakarta Bean Validation 非空白校验注解，拦截 null、空字符串与纯空格提问
import jakarta.validation.constraints.NotBlank;
// 导入 Jakarta Bean Validation 长度上限校验注解，防止超长输入超出数据库列宽或消耗过多大模型上下文
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】数字分身对话请求入参 DTO（spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/dto/TwinChatRequest.java）
 *
 * - 所属层级：后端 AI 数字分身域（虚拟线程路线）-&gt; 接口请求数据传输层（{@code dto/}）。
 * - 【作用与原理】
 *   使用 Java 25 不可变 {@code record} 承载 {@code POST /api/v1/twin/chat} 的 JSON 请求体，并在各组件上声明 Jakarta Bean Validation 约束；
 *   请求进入 {@code TwinController#chat} 时，由 Spring MVC 调用 Jackson 3 反序列化并触发 {@code @Valid} 校验，
 *   不合法的请求会直接抛出 {@code MethodArgumentNotValidException}，由公共基座 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java} 统一返回 HTTP 400。
 * - 【对比学习】
 *   本 DTO 的字段名、JSON 别名与长度约束和对照组 {@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/dto/TwinChatRequest.java} 完全一致；
 *   因此 React 前端（{@code react/lib_common/src/data/client/jaxpApiClient.js}）通过 {@code VITE_API_BASE_URL}
 *   在 GCP Cloud Run（{@code app_mybatis}）与阿里云 FC 3.0（{@code app_jpa}）之间切换时，无需改动任何前端请求字段。
 * - 【数据流向】
 *   React 前端（{@code react/lib_common/src/data/client/jaxpApiClient.js#askDigitalTwin}）或 Swagger UI 发送 JSON →
 *   {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/controller/TwinController.java#chat} 反序列化并校验 →
 *   {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinChatService.java#chat} 读取提问、计算会话键及组装面试邀约指令。
 *
 * @param question    访客输入的提问正文，必填且最长 1000 字符；来源为 {@code POST /api/v1/twin/chat} 请求体字段 {@code question}（前端发送处见 {@code react/lib_common/src/data/client/jaxpApiClient.js}）
 * @param visitorName 可选访客姓名，最长 64 字符（对齐 {@code visitor.t_visitor_message.visitor_name} 列宽）；支持 JSON 字段 {@code visitorName} 与别名 {@code visitor_name}
 * @param company     可选访客所属公司或招聘团队名称，最长 120 字符（对齐 {@code visitor.t_visitor_message.company} 列宽）
 * @param contact     可选访客联系方式，最长 120 字符（对齐 {@code visitor.t_visitor_message.contact} 列宽）；非空时优先被 {@code TwinChatService#resolveSessionKey} 选作 Redis 会话键后缀
 */
public record TwinChatRequest(
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：
        //   作用与效果：校验 question 既不能为 null，也不能在去掉首尾空白字符后长度为 0；校验失败时向客户端返回 message 中定义的中文提示。
        //   等效说明：不等效于 @NotNull（允许 "" 和 "   "）也不等效于 @NotEmpty（允许纯空格 "   "），针对文本提问必须使用更严格的 @NotBlank。
        @NotBlank(message = "提问内容不能为空")
        // 【注解】@Size（来自 Jakarta Bean Validation）：
        //   作用与效果：校验字符串字符数不超过 max = 1000，防止恶意超长文本拖慢规则匹配或增加大模型 Token 消耗。
        //   等效说明：与 Hibernate 专有注解 @Length(max = 1000) 效果等效；使用标准 Jakarta 规范注解 @Size 可保持与具体实现解耦。
        @Size(max = 1000, message = "提问长度不能超过 1000 字符")
        // 参数含义：访客提交的提问内容，供 service/TwinChatService.java#chat 送入大模型或本地规则引擎并记录到会话快照
        String question,

        // 【注解】@JsonAlias("visitor_name")（来自 Jackson）：
        //   作用与效果：反序列化 JSON 时，除了默认识别 Java 字段名 visitorName 外，还额外接受蛇形命名 visitor_name（例如集成测试或旧版前端请求体）。
        //   等效说明：区别于 @JsonProperty("visitor_name")——@JsonProperty 会同时强制改写序列化输出名且只认单一名字，而 @JsonAlias 仅在反序列化阶段增加兼容别名，不改变规范字段名。
        @JsonAlias("visitor_name")
        // 【注解】@Size(max = 64)（来自 Jakarta Bean Validation）：
        //   作用与效果：限制可选访客姓名最多 64 字符，与 spring/svc_visitor_mybatis/src/main/resources/db/changelog/visitor/001-init-visitor-schema.yml 中 visitor_name VARCHAR(64) 严格对齐；值为 null 时校验自动跳过。
        @Size(max = 64)
        // 参数含义：访客姓名（可空），在代发面试邀约时传入 SubmitVisitorMessageCommand，或作为备选 Redis 会话键
        String visitorName,

        // 【注解】@Size(max = 120)（来自 Jakarta Bean Validation）：
        //   作用与效果：限制可选公司/团队名称最多 120 字符，与 visitor.t_visitor_message.company VARCHAR(120) 列宽保持一致；值为 null 时自动放行。
        @Size(max = 120)
        // 参数含义：访客所属公司或招聘团队名称（可空），在触发面试邀约分支时写入访客留言记录
        String company,

        // 【注解】@Size(max = 120)（来自 Jakarta Bean Validation）：
        //   作用与效果：限制可选联系方式最多 120 字符，与 visitor.t_visitor_message.contact VARCHAR(120) 列宽保持一致；值为 null 时自动放行。
        @Size(max = 120)
        // 参数含义：访客联系方式如邮箱或微信（可空），非空时被 service/TwinChatService.java#resolveSessionKey 优先用作 Redis 键后缀
        String contact
) {
    /**
     * 【作用与原理】提供只传 {@code question} 的单参数便捷构造器，自动将可选的访客身份字段填为 {@code null}，
     * 便于匿名访客提问以及单元测试（如 {@code spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtChatServiceTest.java}）简洁构造请求对象。
     *
     * @param question 访客提问正文，将转发给本 {@code record} 的全参数规范构造器
     */
    public TwinChatRequest(
            // 参数含义：匿名提问场景或单元测试中仅需提供的提问文本，其余访客身份信息默认置 null
            String question
    ) {
        // 委托调用 record 规范构造器，将 visitorName、company、contact 统一置为 null
        this(question, null, null, null);
    }
}
