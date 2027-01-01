package me.eneisyou.jaxp.svc_twin_r4j.dto;

// 导入 Jackson 注解包中的 @JsonAlias；Jackson 3 将核心映射类移至 tools.jackson.databind，
// 但注解包 jackson-annotations 仍保持 com.fasterxml.jackson.annotation 包名以维持兼容
import com.fasterxml.jackson.annotation.JsonAlias;
// 导入 Jakarta Bean Validation 非空白校验注解，拦截 null、空字符串与纯空格提问
import jakarta.validation.constraints.NotBlank;
// 导入 Jakarta Bean Validation 长度上限校验注解，防止超长报文超出数据库列宽或浪费限流与大模型配额
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】数字分身对话请求入参 DTO（spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/dto/TwinChatRequest.java）
 *
 * - 所属层级：后端 AI 数字分身域（Resilience4j 路线）-&gt; 接口请求数据传输层（{@code dto/}）。
 * - 【作用与原理】
 *   使用 Java 25 不可变 {@code record} 承载 {@code POST /api/v1/twin/chat} 的 JSON 请求体，并在各组件上声明 Jakarta Bean Validation 约束；
 *   请求进入 {@code TwinController#chat} 时，由 Spring MVC 调用 Jackson 3 反序列化并触发 {@code @Valid} 校验，
 *   不合法的请求会直接抛出 {@code MethodArgumentNotValidException}，由 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java} 统一返回 HTTP 400。
 * - 【对比学习】
 *   本 DTO 的字段名、JSON 别名与长度约束和对照组 {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/dto/TwinChatRequest.java} 100% 一致；
 *   React 前端（{@code react/lib_common/src/data/client/jaxpApiClient.js}）只需通过 {@code VITE_API_BASE_URL} 切换目标单体地址，无需修改任何请求体字段。
 * - 【数据流向】
 *   React 前端（{@code react/lib_common/src/data/client/jaxpApiClient.js#askDigitalTwin}）或 Swagger UI 发送 JSON →
 *   {@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/controller/TwinController.java#chat} 反序列化并校验 →
 *   {@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java#chat} 读取提问、计算会话键及组装面试邀约指令。
 *
 * @param question    访客输入的提问正文，必填且最长 1000 字符；来源为 {@code POST /api/v1/twin/chat} 请求体字段 {@code question}
 * @param visitorName 可选访客姓名，最长 64 字符（对齐 {@code visitor.t_visitor_message.visitor_name VARCHAR(64)}）；支持 JSON 字段 {@code visitorName} 与别名 {@code visitor_name}
 * @param company     可选访客所属公司或招聘团队名称，最长 120 字符（对齐 {@code visitor.t_visitor_message.company VARCHAR(120)}）
 * @param contact     可选访客联系方式，最长 120 字符（对齐 {@code visitor.t_visitor_message.contact VARCHAR(120)}）；非空时优先被 {@code TwinChatService#resolveSessionKey} 选作 Redis 会话键后缀
 */
public record TwinChatRequest(
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：
        //   作用与效果：校验 question 既不能为 null，也不能在去掉首尾空白字符后长度为 0；校验不通过时返回指定中文错误提示，避免空白提问白白占用限流配额。
        //   等效说明：比 @NotNull（允许 "" 和 "   "）和 @NotEmpty（允许纯空格 "   "）更严格，适合校验必填文本字段。
        @NotBlank(message = "提问内容不能为空")
        // 【注解】@Size（来自 Jakarta Bean Validation）：
        //   作用与效果：校验提问字符数不超过 1000，兼顾大模型 Token 预算控制与接口防大包保护。
        //   等效说明：与 Hibernate 专有注解 @Length(max = 1000) 等效；使用标准 Jakarta @Size 不绑定具体校验实现。
        @Size(max = 1000, message = "提问长度不能超过 1000 字符")
        // 参数含义：访客提交的提问正文，供 service/TwinChatService.java#chat 送入大模型或本地规则引擎并记录到会话快照
        String question,

        // 【注解】@JsonAlias("visitor_name")（来自 Jackson）：
        //   作用与效果：反序列化 JSON 时同时接受驼峰字段名 "visitorName" 与蛇形字段名 "visitor_name"。
        //   等效说明：区别于 @JsonProperty("visitor_name")——@JsonProperty 会改变序列化输出键名且只接受单一名字，而 @JsonAlias 仅在反序列化时增加兼容别名。
        @JsonAlias("visitor_name")
        // 【注解】@Size(max = 64)（来自 Jakarta Bean Validation）：
        //   作用与效果：限制可选访客姓名最多 64 字符，与 spring/svc_visitor_jpa/src/main/resources/db/changelog/visitor/001-init-visitor-schema.yml 中的 visitor_name VARCHAR(64) 对齐；值为 null 时跳过校验。
        @Size(max = 64)
        // 参数含义：访客姓名（可空），用于代发面试邀约或作为备选 Redis 会话键后缀
        String visitorName,

        // 【注解】@Size(max = 120)（来自 Jakarta Bean Validation）：
        //   作用与效果：限制可选公司/团队名称最多 120 字符，与 visitor.t_visitor_message.company VARCHAR(120) 列宽保持一致；值为 null 时跳过校验。
        @Size(max = 120)
        // 参数含义：访客所属公司或招聘团队名称（可空），在识别面试邀约分支时写入访客留言记录
        String company,

        // 【注解】@Size(max = 120)（来自 Jakarta Bean Validation）：
        //   作用与效果：限制可选联系方式最多 120 字符，与 visitor.t_visitor_message.contact VARCHAR(120) 列宽保持一致；值为 null 时跳过校验。
        @Size(max = 120)
        // 参数含义：访客联系方式如邮箱或微信（可空），非空时被 service/TwinChatService.java#resolveSessionKey 优先选作 Redis 会话键后缀
        String contact
) {
    /**
     * 【作用与原理】提供只传 {@code question} 的单参数便捷构造器，将可选的访客身份字段统一置为 {@code null}，
     * 方便匿名访客提问以及单元测试（{@code TwinR4jChatServiceTest.java}、{@code TwinR4jResilienceIntegrationTest.java}）简洁构造入参对象。
     *
     * @param question 访客提问正文，将转发给本 {@code record} 的全参数规范构造器
     */
    public TwinChatRequest(
            // 参数含义：匿名提问或测试场景下仅需传入的提问正文，其余可选访客字段默认置 null
            String question
    ) {
        // 委托调用 record 规范构造器，将 visitorName、company、contact 统一置为 null
        this(question, null, null, null);
    }
}
