package me.eneisyou.sp_lib_config.messaging;

import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 【文件定位】多云 HTTP Push 事件信封统一解码器（sp_lib_config/.../messaging/CloudEventPushDecoder.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> 六边形架构「入站协议适配层（Inbound Adapter）」。
 * - 【作用与原理】
 *   在双云 Serverless 架构中，下游微服务的内部事件端点（例如 {@code POST /internal/events/resume-updated}）
 *   可能会收到 3 种不同外层包装的 HTTP POST 请求体；本解码器把它们全部透明地还原成统一的 {@link CloudEventEnvelope}，
 *   让下游业务控制器完全不用写 {@code if (isGcp) ... else if (isAliyun) ...}：
 *   <ol>
 *     <li><b>GCP Pub/Sub Push 格式</b>：{@code {"message":{"data":"<Base64编码的CloudEvent JSON>","messageId":"...","attributes":{...}},"subscription":"..."}} ——
 *         自动先对 {@code message.data} 做 Base64 解码，再解析内层 CloudEvent（若内层不是标准 CloudEvent 则自动结合 {@code messageId}/{@code attributes} 包装）；</li>
 *     <li><b>阿里云 EventBridge HTTP 事件源嵌套格式</b>：EventBridge 把 Webhook 原始请求体包在 {@code data.body} 中 ——
 *         自动识别并解开 {@code data.body} 里真实的业务 CloudEvent（若内层缺 {@code id} 则沿用外层 EventBridge 事件 ID）；</li>
 *     <li><b>标准 CloudEvents 1.0 JSON 格式</b>：本地直推（{@code MESSAGING_PROVIDER=local}）、EventBridge 自定义结构化总线或自动化测试直接传入。</li>
 *   </ol>
 * - 【依赖来源】由 {@link me.eneisyou.sp_lib_config.autoconfigure.CloudMessagingAutoConfiguration} 自动注册为单例 Bean，供消费端事件控制器注入。
 * - 【避坑提醒】遇到无法解析的损坏 JSON 或非法 Base64 时，抛出 {@link BusinessException}（HTTP 400）；
 *   若下游业务逻辑处理失败抛出系统异常（HTTP 500），云端 Pub/Sub 或 EventBridge 才会按重试策略重新投递并在耗尽后转入死信队列。
 */
public class CloudEventPushDecoder {

    private final JsonMapper jsonMapper;

    public CloudEventPushDecoder(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /**
     * 【作用与原理】把原始 HTTP Push 请求体 JSON 字符串自动识别并解码为标准的 {@link CloudEventEnvelope}。
     */
    public CloudEventEnvelope decode(String rawPayload) {
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "事件推送请求体不能为空");
        }
        try {
            JsonNode root = jsonMapper.readTree(rawPayload);
            if (!root.isObject()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "事件推送请求体必须是 JSON 对象");
            }

            // 分支 1：识别 GCP Pub/Sub Push 包装格式（包含 message.data 字段）
            JsonNode pubSubMessage = root.path("message");
            if (pubSubMessage.isObject() && pubSubMessage.has("data")) {
                return decodeGcpPubSubPush(pubSubMessage);
            }

            // 分支 2：识别阿里云 EventBridge HTTP 事件源嵌套格式（外层是 CloudEvent，实际业务 CloudEvent 位于 data.body 中）
            JsonNode eventBridgeBody = root.path("data").path("body");
            if (root.has("specversion") && eventBridgeBody.isObject() && eventBridgeBody.has("type") && eventBridgeBody.has("source")) {
                return parseCloudEventNode(eventBridgeBody, textOrNull(root, "id"));
            }

            // 分支 3：标准 CloudEvents 1.0 JSON（本地直推、EventBridge 自定义结构化模式或测试直调）
            if (root.has("type") && root.has("source")) {
                return parseCloudEventNode(root, null);
            }

            throw new BusinessException(ErrorCode.BAD_REQUEST, "无法识别的事件信封格式，需符合 CloudEvents 1.0 或 GCP Pub/Sub Push 规范");
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "事件信封解析失败: " + ex.getMessage());
        }
    }

    private CloudEventEnvelope decodeGcpPubSubPush(JsonNode messageNode) {
        String encodedData = messageNode.path("data").asString("");
        if (encodedData.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "GCP Pub/Sub Push 缺少 message.data");
        }
        String decodedJson = new String(Base64.getDecoder().decode(encodedData), StandardCharsets.UTF_8);
        JsonNode inner = jsonMapper.readTree(decodedJson);
        String fallbackId = textOrNull(messageNode, "messageId");

        if (inner.isObject() && inner.has("type") && inner.has("source")) {
            return parseCloudEventNode(inner, fallbackId);
        }

        // 兜底：若发送方未在内层再套 CloudEvent，则从 Pub/Sub attributes 提取 ce-* 元数据组装标准信封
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

    private CloudEventEnvelope parseCloudEventNode(JsonNode node, String fallbackId) {
        String id = textOrNull(node, "id");
        if (id == null) {
            id = fallbackId;
        }
        String specversion = textOrDefault(node, "specversion", CloudEventEnvelope.SPEC_VERSION);
        String source = textOrNull(node, "source");
        String type = textOrNull(node, "type");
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

    @SuppressWarnings("unchecked")
    private Map<String, Object> toMap(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return Map.of();
        }
        if (node.isObject()) {
            return jsonMapper.convertValue(node, LinkedHashMap.class);
        }
        return Map.of("value", node.asString());
    }

    private static Instant parseInstant(String raw) {
        if (raw == null || raw.isBlank()) {
            return Instant.now();
        }
        try {
            return Instant.parse(raw);
        } catch (Exception ignored) {
            return Instant.now();
        }
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode child = node.path(field);
        if (child.isMissingNode() || child.isNull()) {
            return null;
        }
        String text = child.asString("");
        return text.isBlank() ? null : text;
    }

    private static String textOrDefault(JsonNode node, String field, String defaultValue) {
        String value = textOrNull(node, field);
        return value == null ? defaultValue : value;
    }
}
