package me.eneisyou.sp_lib_config.messaging;

import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.event.DomainEventPublisher;
import me.eneisyou.sp_lib_config.properties.SpLibConfigProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 【文件定位】谷歌云 Pub/Sub REST 轻量事件发布适配器（sp_lib_config/.../messaging/GcpPubSubRestEventPublisher.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> 六边形架构「谷歌云 GCP 出站适配器（Outbound Adapter）」。
 * - 【作用与原理】
 *   当在谷歌云 Cloud Run 部署并配置环境变量 {@code MESSAGING_PROVIDER=gcp-pubsub} 时，由 {@code CloudMessagingAutoConfiguration} 自动装配本类。
 *   它的完整发送流程只有 4 步纯标准 HTTP 操作：
 *   <ol>
 *     <li>把标准 {@link CloudEventEnvelope} 序列化为 UTF-8 JSON 并做 Base64 编码（符合 GCP Pub/Sub REST API 规范）；</li>
 *     <li>在 {@code attributes} 里附加标准 {@code ce-*} 元数据头，方便 Pub/Sub 订阅端做过滤与追踪；</li>
 *     <li>从 Cloud Run 内置的 <b>Metadata Server</b>（带请求头 {@code Metadata-Flavor: Google}）免静态私钥换取短期 OAuth2 Bearer Token，
 *         并在内存中缓存至过期前 60 秒自动续期（也支持配置静态 {@code accessToken} 方便本地调试）；</li>
 *     <li>用 Spring 7 内置 {@link RestClient} 调用官方接口 {@code POST {endpoint}/v1/projects/{project}/topics/{topic}:publish}。</li>
 *   </ol>
 * - 【对比学习】为什么不用 Google 官方重量级 {@code google-cloud-pubsub} gRPC Java SDK，而直接用 Spring 7 {@code RestClient} 调官方 REST API？
 *   <ul>
 *     <li><b>100% 友好支持 GraalVM Native Image</b>：gRPC + Netty + Protobuf 会引入数十 MB 依赖和大量动态反射配置，极易拖慢甚至炸掉原生镜像编译；
 *         基于 {@code RestClient} 的纯 JSON HTTP 调用几乎零额外体积、零反射黑洞；</li>
 *     <li><b>零代码锁死与极易测试</b>：只需改 {@code gcp.endpoint} 即可在测试里对接模拟服务或 Pub/Sub Emulator。</li>
 *   </ul>
 * - 【依赖来源】由 {@link me.eneisyou.sp_lib_config.autoconfigure.CloudMessagingAutoConfiguration} 在 {@code provider=gcp-pubsub} 时自动创建。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志记录器 `log`，记录 GCP Pub/Sub 投递结果与降级告警。
@Slf4j
public class GcpPubSubRestEventPublisher implements DomainEventPublisher {

    public static final String PROVIDER = "gcp-pubsub";
    private static final String METADATA_FLAVOR_HEADER = "Metadata-Flavor";
    private static final String METADATA_FLAVOR_GOOGLE = "Google";

    private final SpLibConfigProperties.GcpPubSub gcp;
    private final RestClient restClient;
    private final JsonMapper jsonMapper;

    // 【作用与原理】在进程内存里缓存 Metadata Server 下发的短期 OAuth2 令牌及其过期时刻，避免每次发事件都多打一次元数据接口。
    private volatile CachedToken cachedToken;

    public GcpPubSubRestEventPublisher(
            SpLibConfigProperties.GcpPubSub gcp,
            RestClient restClient,
            JsonMapper jsonMapper
    ) {
        this.gcp = gcp;
        this.restClient = restClient;
        this.jsonMapper = jsonMapper;
    }

    // 【注解】@Override（Java 标准注解）：实现 `DomainEventPublisher#publish`，向 GCP Pub/Sub Topic 发送 Base64 编码的 CloudEvent。
    @Override
    public void publish(CloudEventEnvelope event) {
        if (gcp.projectId().isBlank()) {
            log.warn("[CloudEvent][gcp-pubsub] 尚未配置 GCP_PROJECT_ID（me.eneisyou.sp-lib-config.messaging.gcp.project-id），安全跳过事件 id={} type={}",
                    event.id(), event.type());
            return;
        }

        String topicId = resolveTopicId(event.type());
        String publishUrl = "%s/v1/projects/%s/topics/%s:publish".formatted(gcp.endpoint(), gcp.projectId(), topicId);

        try {
            String rawJson = jsonMapper.writeValueAsString(event);
            String base64Data = Base64.getEncoder().encodeToString(rawJson.getBytes(StandardCharsets.UTF_8));

            Map<String, String> attributes = new LinkedHashMap<>();
            attributes.put("ce-specversion", event.specversion());
            attributes.put("ce-id", event.id());
            attributes.put("ce-source", event.source());
            attributes.put("ce-type", event.type());
            if (event.traceId() != null && !event.traceId().isBlank()) {
                attributes.put("ce-traceid", event.traceId());
            }

            PubSubPublishRequest body = new PubSubPublishRequest(List.of(new PubSubMessage(base64Data, attributes)));
            String token = resolveAccessToken();

            RestClient.RequestBodySpec request = restClient.post()
                    .uri(publishUrl)
                    .contentType(MediaType.APPLICATION_JSON);
            if (!token.isBlank()) {
                request = request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }
            request.body(body)
                    .retrieve()
                    .toBodilessEntity();

            log.info("[CloudEvent][gcp-pubsub] 已成功发布至 GCP Pub/Sub topic={} id={} type={} traceId={}",
                    topicId, event.id(), event.type(), event.traceId());
        } catch (Exception ex) {
            log.warn("[CloudEvent][gcp-pubsub] 发布至 GCP Pub/Sub 失败但已安全降级忽略 topic={} id={} type={} err={}",
                    topicId, event.id(), event.type(), ex.getMessage());
        }
    }

    // 【注解】@Override（Java 标准注解）：返回当前适配器标识 `"gcp-pubsub"`。
    @Override
    public String providerName() {
        return PROVIDER;
    }

    /**
     * 【作用与原理】按事件类型解析 GCP Pub/Sub Topic 名称：
     * 优先查显式映射表 {@code gcp.topics}；若未显式配置，则按规则 {@code <topicPrefix>-<事件类型点号转横线>} 自动生成合规名称。
     */
    String resolveTopicId(String eventType) {
        String mapped = gcp.topics().get(eventType);
        if (mapped != null && !mapped.isBlank()) {
            return mapped.trim();
        }
        String normalized = eventType.replaceAll("[^a-zA-Z0-9-]+", "-").toLowerCase(Locale.ROOT);
        return gcp.topicPrefix() + "-" + normalized;
    }

    /**
     * 【作用与原理】获取调用 GCP Pub/Sub REST API 所需的 OAuth2 Bearer Token：
     * 1. 若配置了静态 {@code accessToken}（本地测试或自定义代理），直接使用；
     * 2. 否则向 Cloud Run 内置 Metadata Server 发起带 {@code Metadata-Flavor: Google} 的 GET 请求并缓存到过期前 60 秒。
     */
    private String resolveAccessToken() {
        if (!gcp.accessToken().isBlank()) {
            return gcp.accessToken();
        }
        CachedToken current = cachedToken;
        Instant now = Instant.now();
        if (current != null && now.isBefore(current.refreshAt())) {
            return current.token();
        }
        synchronized (this) {
            current = cachedToken;
            if (current != null && now.isBefore(current.refreshAt())) {
                return current.token();
            }
            String tokenJson = restClient.get()
                    .uri(gcp.metadataTokenUrl())
                    .header(METADATA_FLAVOR_HEADER, METADATA_FLAVOR_GOOGLE)
                    .retrieve()
                    .body(String.class);
            JsonNode root = jsonMapper.readTree(tokenJson);
            String token = root.path("access_token").asString("");
            long expiresIn = root.path("expires_in").asLong(300L);
            long safeTtlSeconds = Math.max(30L, expiresIn - 60L);
            cachedToken = new CachedToken(token, now.plusSeconds(safeTtlSeconds));
            return token;
        }
    }

    private record CachedToken(String token, Instant refreshAt) {
    }

    private record PubSubPublishRequest(List<PubSubMessage> messages) {
    }

    private record PubSubMessage(String data, Map<String, String> attributes) {
    }
}
