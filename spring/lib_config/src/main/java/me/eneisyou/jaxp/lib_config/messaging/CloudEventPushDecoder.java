package me.eneisyou.jaxp.lib_config.messaging;

// 导入纯 Java 公共契约库中的标准事件信封与业务异常类型
import me.eneisyou.jaxp.lib_common.event.CloudEventEnvelope;
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
import me.eneisyou.jaxp.lib_common.exception.ErrorCode;
// 导入 Jackson 3 树模型与 JSON 映射器（Spring Boot 4 包名 tools.jackson.*）
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// 导入 UTF-8 字符集、UTC 时间戳、Base64 解码器与集合工具
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 【文件定位】多云 HTTP Push 事件信封统一解码器（spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/CloudEventPushDecoder.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; 六边形架构入站协议适配层（Inbound Adapter）。
 * - 【作用与原理】
 *   双静态模块化单体暴露的入站回调端点（{@code POST /internal/events/visitor-invite}）可能接收来自三种不同来源的 HTTP POST 请求体；
 *   本类在进入业务逻辑之前，自动识别并把这 3 种外层包装全部还原为统一的不可变 {@link CloudEventEnvelope}：
 *   1. <b>GCP Pub/Sub Push 格式</b>：外层为 <code>{"message":{"data":"&lt;Base64&gt;","messageId":"...","attributes":{...}}}</code>，
 *      先对 {@code message.data} 做 Base64 解码再解析内层 CloudEvent（若内层不是标准信封则从 {@code attributes} 的 {@code ce-*} 字段兜底拼装）；
 *   2. <b>阿里云 EventBridge HTTP 事件源嵌套格式</b>：外层是 EventBridge 信封，真实业务 CloudEvent 嵌套在 {@code data.body} 中，
 *      自动拆出 {@code data.body}（内层无 {@code id} 时回退采用外层 EventBridge 事件 ID）；
 *   3. <b>标准 CloudEvents 1.0 JSON 格式</b>：本地 {@code LocalDomainEventPublisher} 直推、EventBridge 自定义结构化投递或自动化测试直接传入。
 * - 【多对多关联文件】
 *   - 注册入口：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java 中的 cloudEventPushDecoder()
 *   - 入站控制器调用方：
 *     1. spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPushController.java
 *     2. spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPushController.java
 *   - 输出目标模型：spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/CloudEventEnvelope.java
 *   - 单元测试验证：spring/lib_config/vmodel/d_put/java/me/eneisyou/jaxp/lib_config/AutoConfigurationTest.java 中的 shouldDecodeGcpAliyunAndStandardCloudEvents()
 * - 【重试语义说明】
 *   损坏 JSON 或非法 Base64 属于不可恢复的格式错误，抛出 HTTP 400 {@link BusinessException} 告知云端停止无意义重试；
 *   业务执行阶段若抛出系统异常返回 HTTP 500，GCP Pub/Sub 与阿里云 EventBridge 才会按退避策略重推直至进入死信队列。
 */
public class CloudEventPushDecoder {

    // 作用：持有 Jackson 3 映射器，用于解析树模型 JsonNode 以及把对象节点转为 LinkedHashMap。
    private final JsonMapper jsonMapper;

    /**
     * 【作用与原理】单参构造器，由 {@code CloudMessagingAutoConfiguration#cloudEventPushDecoder} 注入统一的 {@code JsonMapper}。
     */
    public CloudEventPushDecoder(
            // 【参数】由 `CloudMessagingAutoConfiguration#cloudEventPushDecoder` 注入的 Jackson 3 `JsonMapper`，用于解析 JSON 树与转换载荷映射
            JsonMapper jsonMapper
    ) {
        this.jsonMapper = jsonMapper;
    }

    /**
     * 【作用与原理】自动识别入站 HTTP Push 原始 JSON 字符串属于哪一种云平台包装格式，并统一解码为标准 {@link CloudEventEnvelope}。
     * 【参数】rawPayload HTTP 请求体原始文本。
     */
    public CloudEventEnvelope decode(
            // 【参数】入站 HTTP Push 请求体原始 UTF-8 JSON 字符串（由 `VisitorEventPushController` 直接接收 `@RequestBody String` 传入）
            String rawPayload
    ) {
        // 防空校验：空字符串直接按 400 参数错误拒绝
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "事件推送请求体不能为空");
        }
        try {
            // 将原始文本解析为 Jackson 树模型，便于在不提前假设具体 POJO 类型的情况下嗅探外层结构
            JsonNode root = jsonMapper.readTree(rawPayload);
            // 合法的 CloudEvent / Pub/Sub Push 根节点必须是 JSON 对象（{...}），不能是数组或纯标量
            if (!root.isObject()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "事件推送请求体必须是 JSON 对象");
            }

            // 分支 1：识别 GCP Pub/Sub Push 外层包装（包含 message 对象且其内含 Base64 编码的 data 字段）
            JsonNode pubSubMessage = root.path("message");
            if (pubSubMessage.isObject() && pubSubMessage.has("data")) {
                return decodeGcpPubSubPush(pubSubMessage);
            }

            // 分支 2：识别阿里云 EventBridge HTTP 事件源嵌套包装（外层带 specversion，内层 data.body 是真正的业务 CloudEvent）
            JsonNode eventBridgeBody = root.path("data").path("body");
            if (root.has("specversion") && eventBridgeBody.isObject() && eventBridgeBody.has("type") && eventBridgeBody.has("source")) {
                // 内层如果缺 id，则传外层 EventBridge 事件的 id 作为幂等兜底标识
                return parseCloudEventNode(eventBridgeBody, textOrNull(root, "id"));
            }

            // 分支 3：直接就是标准 CloudEvents 1.0 JSON（本地直推、结构化总线或测试调用）
            if (root.has("type") && root.has("source")) {
                return parseCloudEventNode(root, null);
            }

            // 以上 3 种规范均不匹配时，明确抛出 HTTP 400 错误
            throw new BusinessException(ErrorCode.BAD_REQUEST, "无法识别的事件信封格式，需符合 CloudEvents 1.0 或 GCP Pub/Sub Push 规范");
        } catch (BusinessException ex) {
            // 已经构造好的 400 业务异常原样向外抛出，不重复包装
            throw ex;
        } catch (Exception ex) {
            // 捕获 JSON 语法错误或 Base64 解码失败等异常，统一转为 400 业务异常交由 GlobalExceptionHandler 输出标准错误 JSON
            throw new BusinessException(ErrorCode.BAD_REQUEST, "事件信封解析失败: " + ex.getMessage());
        }
    }

    // 作用：解码 GCP Pub/Sub Push 内的 message 节点（Base64 解码 message.data -> 解析内层 JSON）。
    private CloudEventEnvelope decodeGcpPubSubPush(
            // 【参数】GCP Pub/Sub Push 报文中的 `message` JSON 对象节点（包含 Base64 `data`、`messageId` 与可选 `attributes`）
            JsonNode messageNode
    ) {
        // 读取 Base64 字符串；若不存在或非文本返回空串
        String encodedData = messageNode.path("data").asString("");
        if (encodedData.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "GCP Pub/Sub Push 缺少 message.data");
        }
        // 将 Base64 还原为 UTF-8 JSON 字符串并解析为树节点
        String decodedJson = new String(Base64.getDecoder().decode(encodedData), StandardCharsets.UTF_8);
        JsonNode inner = jsonMapper.readTree(decodedJson);
        // 提取 Pub/Sub 平台分配的 messageId，作为内层缺失 id 时的兜底幂等编号
        String fallbackId = textOrNull(messageNode, "messageId");

        // 优先路径：内层 JSON 本身就是完整 CloudEvent（由 GcpPubSubRestEventPublisher 发布时走此路径）
        if (inner.isObject() && inner.has("type") && inner.has("source")) {
            return parseCloudEventNode(inner, fallbackId);
        }

        // 兜底路径：若外部发送方只传了纯业务 JSON 而未在内层再包 CloudEvent，则从 Pub/Sub attributes 的 ce-* 元数据组装标准信封
        JsonNode attrs = messageNode.path("attributes");
        String source = textOrDefault(attrs, "ce-source", "/gcp-pubsub");
        String type = textOrDefault(attrs, "ce-type", "me.eneisyou.unknown");
        String traceId = textOrNull(attrs, "ce-traceid");
        Map<String, Object> data = toMap(inner);
        return new CloudEventEnvelope(
                CloudEventEnvelope.SPEC_VERSION,
                fallbackId,
                source,
                type,
                CloudEventEnvelope.JSON_CONTENT_TYPE,
                null,
                Instant.now(),
                traceId,
                data
        );
    }

    // 作用：把标准 CloudEvents 1.0 的 JsonNode 提取为不可变 CloudEventEnvelope（缺失可选字段自动补默认值）。
    private CloudEventEnvelope parseCloudEventNode(
            // 【参数】代表标准 CNCF CloudEvents 1.0 结构的 JSON 对象节点（来自直接请求体、Pub/Sub 解码内层或 EventBridge `data.body`）
            JsonNode node,
            // 【参数】外层云平台提供的兜底消息编号（如 Pub/Sub `messageId` 或 EventBridge 外层 `id`），仅当内层缺失 `id` 时启用，可为 `null`
            String fallbackId
    ) {
        String id = textOrNull(node, "id");
        // 若内层信封未填 id，使用外层云平台传入的 fallbackId
        if (id == null) {
            id = fallbackId;
        }
        String specversion = textOrDefault(node, "specversion", CloudEventEnvelope.SPEC_VERSION);
        String source = textOrNull(node, "source");
        String type = textOrNull(node, "type");
        // 校验 CloudEvents 必填路由字段
        if (source == null || type == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "CloudEvent 缺少必填字段 source 或 type");
        }
        String datacontenttype = textOrDefault(node, "datacontenttype", CloudEventEnvelope.JSON_CONTENT_TYPE);
        String subject = textOrNull(node, "subject");
        String traceId = textOrNull(node, "traceid");
        Instant time = parseInstant(textOrNull(node, "time"));
        Map<String, Object> data = toMap(node.path("data"));

        return new CloudEventEnvelope(specversion, id, source, type, datacontenttype, subject, time, traceId, data);
    }

    // 【注解】@SuppressWarnings("unchecked")（JDK 标准编译告警抑制注解，保留期为 SOURCE）：
    //   - 效果：告诉 javac 抑制此处将原始类型 LinkedHashMap 赋给泛型 Map<String, Object> 时产生的 unchecked 警告；
    //   - 为什么安全：下方已用 node.isObject() 确认 JSON 节点是键值对对象，JSON 对象的键恒为 String，转为 Map<String, Object> 运行期绝对类型安全；
    //   - 等效写法：也可用 Jackson TypeReference<LinkedHashMap<String, Object>> 替代，但直接传 LinkedHashMap.class 无需额外匿名子类且更利于 GraalVM AOT。
    @SuppressWarnings("unchecked")
    private Map<String, Object> toMap(
            // 【参数】CloudEvent `data` 字段对应的 Jackson 树节点（可能为对象、缺失节点、null 或纯标量值）
            JsonNode node
    ) {
        // 节点缺失或为 JSON null 时返回空不可变映射
        if (node == null || node.isMissingNode() || node.isNull()) {
            return Map.of();
        }
        // JSON 对象节点直接转换为保持字段顺序的 LinkedHashMap
        if (node.isObject()) {
            return jsonMapper.convertValue(node, LinkedHashMap.class);
        }
        // 非对象标量（如纯字符串或数字）包装为单键 {"value": "..."} 避免丢失信息
        return Map.of("value", node.asString());
    }

    // 作用：将 RFC 3339 / ISO-8601 时间字符串解析为 Instant；缺失或格式异常时安全回退为当前 UTC 时刻。
    private static Instant parseInstant(
            // 【参数】CloudEvent `time` 字段的原始 RFC 3339 / ISO-8601 字符串（缺失或非法时自动回退当前 UTC 时刻）
            String raw
    ) {
        if (raw == null || raw.isBlank()) {
            return Instant.now();
        }
        try {
            return Instant.parse(raw);
        } catch (Exception ignored) {
            return Instant.now();
        }
    }

    // 作用：从父节点安全提取指定字段的非空文本；字段缺失、为 null 或纯空格时统一返回 null。
    private static String textOrNull(
            // 【参数】待读取子属性的父级 Jackson JSON 节点
            JsonNode node,
            // 【参数】要提取的 JSON 属性键名（如 `"id"`、`"source"`、`"traceid"`）
            String field
    ) {
        JsonNode child = node.path(field);
        if (child.isMissingNode() || child.isNull()) {
            return null;
        }
        String text = child.asString("");
        return text.isBlank() ? null : text;
    }

    // 作用：读取字段文本，若不存在或空白则返回指定的 defaultValue。
    private static String textOrDefault(
            // 【参数】待读取子属性的父级 Jackson JSON 节点
            JsonNode node,
            // 【参数】要提取的 JSON 属性键名（如 `"specversion"`、`"ce-type"`）
            String field,
            // 【参数】当属性缺失、为 null 或纯空白时返回的默认兜底字符串
            String defaultValue
    ) {
        String value = textOrNull(node, field);
        return value == null ? defaultValue : value;
    }
}
