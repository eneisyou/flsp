package me.eneisyou.jaxp.lib_config.messaging;

// 导入 Lombok 日志注解，编译期自动生成 SLF4J Logger 字段 log
import lombok.extern.slf4j.Slf4j;
// 导入纯 Java 公共契约库中的 CloudEvents 信封与出站端口接口
import me.eneisyou.jaxp.lib_common.event.CloudEventEnvelope;
import me.eneisyou.jaxp.lib_common.event.DomainEventPublisher;
// 导入公共配置属性中的 GCP Pub/Sub 子配置记录
import me.eneisyou.jaxp.lib_config.properties.JaxpConfigProperties;
// 导入 HTTP 请求头常量、媒体类型与 Spring 7 同步 RestClient
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
// 导入 Jackson 3 树模型与映射器（用于把信封序列化为 JSON 字符串及解析 Metadata Server 返回的令牌 JSON）
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// 导入字符集、时间戳、Base64 编码器及集合工具
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 【文件定位】谷歌云 Pub/Sub REST 轻量事件发布适配器（spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/GcpPubSubRestEventPublisher.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; 六边形架构 GCP 出站适配器（实现 {@link DomainEventPublisher}）。
 * - 【作用与原理】
 *   当 {@code jaxp-mybatis} 部署到 GCP Cloud Run 且注入 {@code MESSAGING_PROVIDER=gcp-pubsub} 时，
 *   由 {@link me.eneisyou.jaxp.lib_config.autoconfigure.CloudMessagingAutoConfiguration} 自动装配本类，用纯 HTTP + JSON 完成 4 步发送：
 *   1. 将 {@link CloudEventEnvelope} 序列化为 UTF-8 JSON 并做 Base64 编码（满足 GCP Pub/Sub REST API 负载规范）；
 *   2. 在 {@code attributes} 中附带 {@code ce-*} 元数据，供 Pub/Sub 订阅过滤与链路追踪；
 *   3. 从 Cloud Run 内置 Metadata Server（携带请求头 {@code Metadata-Flavor: Google}）免静态私钥获取短期 OAuth2 Bearer Token，
 *      并用 {@code volatile} + 双重检查锁在内存中缓存至过期前 60 秒自动续期；
 *   4. 用 Spring 7 {@link RestClient} 调用 <code>POST {endpoint}/v1/projects/{project}/topics/{topic}:publish</code>。
 * - 【技术选型说明】不引入官方 {@code google-cloud-pubsub} gRPC Java SDK，是为了避免数十 MB 的 Netty/Protobuf/gRPC 传递依赖
 *   与复杂反射配置拖慢或破坏 GraalVM Native Image 编译，同时让本类可在单元测试中通过修改 {@code endpoint} 直接对接本地模拟 HTTP 服务。
 * - 【多对多关联文件】
 *   - 注册入口：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java
 *   - 配置属性定义：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java 中的 GcpPubSub
 *   - 云端环境变量与 Topic 编排：infra/gcp/services.tf 与 infra/gcp/messaging.tf
 *   - 对应入站解码器：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/CloudEventPushDecoder.java 中的 decodeGcpPubSubPush()
 *   - 单元测试验证：spring/lib_config/vmodel/d_put/java/me/eneisyou/jaxp/lib_config/AutoConfigurationTest.java 中的 shouldPublishViaGcpPubSubRestAndCacheMetadataToken()
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成静态日志记录器 log，输出投递结果与降级告警。
@Slf4j
public class GcpPubSubRestEventPublisher implements DomainEventPublisher {

    // 作用：本适配器对应的配置属性值常量，被 CloudMessagingAutoConfiguration 的 @ConditionalOnProperty(havingValue = ...) 引用。
    public static final String PROVIDER = "gcp-pubsub";
    // 作用：GCP Metadata Server 强制要求的安全防 SSRF 请求头名称与固定值（缺失该头 Metadata Server 会直接返回 403）。
    private static final String METADATA_FLAVOR_HEADER = "Metadata-Flavor";
    private static final String METADATA_FLAVOR_GOOGLE = "Google";

    // 作用：保存 GCP Pub/Sub 配置参数（projectId、topicPrefix、endpoint、metadataTokenUrl、accessToken、topics）。
    private final JaxpConfigProperties.GcpPubSub gcp;
    // 作用：Spring 7 同步 HTTP 客户端，用于请求 Metadata Server 和调用 Pub/Sub REST :publish 接口。
    private final RestClient restClient;
    // 作用：Jackson 3 映射器，用于序列化事件 JSON 和解析令牌 JSON 响应。
    private final JsonMapper jsonMapper;

    // 作用：进程内存缓存当前有效的 OAuth2 访问令牌与提前刷新时刻；
    // 为什么加 volatile：配合下方 resolveAccessToken() 的双重检查锁（DCL），保证多线程/虚拟线程并发读取时的内存可见性与禁止指令重排。
    private volatile CachedToken cachedToken;

    /**
     * 【作用与原理】全参构造器，由 {@code CloudMessagingAutoConfiguration#gcpPubSubRestEventPublisher} 创建并注入依赖。
     */
    public GcpPubSubRestEventPublisher(
            // 【参数】谷歌云 Pub/Sub 子配置记录（来自 `JaxpConfigProperties.GcpPubSub`），提供 `projectId`、Topic 映射与 Metadata URL
            JaxpConfigProperties.GcpPubSub gcp,
            // 【参数】由 `CloudMessagingAutoConfiguration` 注入的 Spring 7 同步 HTTP 客户端
            RestClient restClient,
            // 【参数】由 `CloudMessagingAutoConfiguration` 注入的 Jackson 3 映射器，用于序列化事件与解析 OAuth2 令牌 JSON
            JsonMapper jsonMapper
    ) {
        this.gcp = gcp;
        this.restClient = restClient;
        this.jsonMapper = jsonMapper;
    }

    // 【注解】@Override（JDK 标准注解）：编译期确认准确实现 DomainEventPublisher#publish(CloudEventEnvelope)。
    @Override
    public void publish(
            // 【参数】待发布至 GCP Pub/Sub 的标准 CloudEvents 1.0 事件信封（由业务发布器如 `VisitorEventPublisher` 构造）
            CloudEventEnvelope event
    ) {
        // 保护检查：若未注入 GCP_PROJECT_ID（例如误在本地开启 gcp-pubsub 但未配项目），记录告警并安全跳过
        if (gcp.projectId().isBlank()) {
            log.warn("[CloudEvent][gcp-pubsub] 尚未配置 GCP_PROJECT_ID（me.eneisyou.jaxp.config.messaging.gcp.project-id），安全跳过事件 id={} type={}",
                    event.id(), event.type());
            return;
        }

        // 解析本次事件对应的目标 Pub/Sub Topic 名称（优先显式映射，未配置时按前缀规则生成）
        String topicId = resolveTopicId(event.type());
        // 按 GCP Pub/Sub v1 REST API 规范拼接发布接口完整地址
        String publishUrl = "%s/v1/projects/%s/topics/%s:publish".formatted(gcp.endpoint(), gcp.projectId(), topicId);

        try {
            // 步骤 1：将不可变事件信封序列化为 JSON 字符串，并按 Pub/Sub REST 规范做 UTF-8 Base64 编码
            String rawJson = jsonMapper.writeValueAsString(event);
            String base64Data = Base64.getEncoder().encodeToString(rawJson.getBytes(StandardCharsets.UTF_8));

            // 步骤 2：组装 CloudEvents 二进制模式属性头（ce-*），便于 Pub/Sub 订阅规则过滤与消费端兜底解析
            Map<String, String> attributes = new LinkedHashMap<>();
            attributes.put("ce-specversion", event.specversion());
            attributes.put("ce-id", event.id());
            attributes.put("ce-source", event.source());
            attributes.put("ce-type", event.type());
            if (event.traceId() != null && !event.traceId().isBlank()) {
                attributes.put("ce-traceid", event.traceId());
            }

            // 步骤 3：按 Pub/Sub API 要求把消息包入 {"messages": [{"data": "...", "attributes": {...}}]} 请求体
            PubSubPublishRequest body = new PubSubPublishRequest(List.of(new PubSubMessage(base64Data, attributes)));
            // 步骤 4：获取缓存中的短期 OAuth2 令牌（或静态调试令牌）
            String token = resolveAccessToken();

            // 组装 HTTP POST 请求并按需附加 Authorization: Bearer <token> 认证头
            RestClient.RequestBodySpec request = restClient.post()
                    .uri(publishUrl)
                    .contentType(MediaType.APPLICATION_JSON);
            if (!token.isBlank()) {
                request = request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }
            // 发送请求并确认返回 2xx 成功状态
            request.body(body)
                    .retrieve()
                    .toBodilessEntity();

            // 记录发布成功日志（不含敏感凭据）
            log.info("[CloudEvent][gcp-pubsub] 已成功发布至 GCP Pub/Sub topic={} id={} type={} traceId={}",
                    topicId, event.id(), event.type(), event.traceId());
        } catch (Exception ex) {
            // 弱依赖降级保护：云端网络抖动或权限异常只记录 WARN 日志，不抛异常中断主业务流程
            log.warn("[CloudEvent][gcp-pubsub] 发布至 GCP Pub/Sub 失败但已安全降级忽略 topic={} id={} type={} err={}",
                    topicId, event.id(), event.type(), ex.getMessage());
        }
    }

    // 【注解】@Override（JDK 标准注解）：实现 DomainEventPublisher#providerName()，固定返回 "gcp-pubsub"。
    @Override
    public String providerName() {
        return PROVIDER;
    }

    /**
     * 【作用与原理】根据事件类型解析目标 GCP Pub/Sub Topic ID：
     * 优先查显式映射表 {@code gcp.topics}（例如 {@code infra/gcp/services.tf} 注入的 {@code GCP_TOPIC_VISITOR_INVITE}）；
     * 未命中时将事件类型中的点号等非字母数字字符替换为中划线并拼上 {@code topicPrefix}。
     */
    // 包级可见以便单元测试直接校验命名规范
    String resolveTopicId(
            // 【参数】CloudEvent 事件业务类型（来自 `event.type()`，如 `"me.eneisyou.visitor.invite.created"`），用于查找显式映射或推导默认 Topic 名
            String eventType
    ) {
        String mapped = gcp.topics().get(eventType);
        if (mapped != null && !mapped.isBlank()) {
            return mapped.trim();
        }
        String normalized = eventType.replaceAll("[^a-zA-Z0-9-]+", "-").toLowerCase(Locale.ROOT);
        return gcp.topicPrefix() + "-" + normalized;
    }

    /**
     * 【作用与原理】获取 GCP Pub/Sub 调用凭据（OAuth2 Bearer Token）：
     * 1. 若配置了静态 {@code accessToken}（本地调试用），直接返回；
     * 2. 否则通过双重检查锁读取内存缓存 {@code cachedToken}，未命中或临近过期（提前 60 秒）时向 Cloud Run Metadata Server 刷新。
     */
    private String resolveAccessToken() {
        // 优先使用显式静态调试令牌
        if (!gcp.accessToken().isBlank()) {
            return gcp.accessToken();
        }
        // 第一重无锁快路径检查：绝大多数请求直接命中内存缓存，避免同步锁竞争
        CachedToken current = cachedToken;
        Instant now = Instant.now();
        if (current != null && now.isBefore(current.refreshAt())) {
            return current.token();
        }
        // 仅在缓存为空或临近过期时加锁，防止高并发下同时向 Metadata Server 发起大量重复换令牌请求
        synchronized (this) {
            // 第二重锁内检查：若前一并发线程刚刷新完缓存，当前线程直接复用
            current = cachedToken;
            if (current != null && now.isBefore(current.refreshAt())) {
                return current.token();
            }
            // 向 Metadata Server 发起 GET 请求，必须携带固定安全头 Metadata-Flavor: Google
            String tokenJson = restClient.get()
                    .uri(gcp.metadataTokenUrl())
                    .header(METADATA_FLAVOR_HEADER, METADATA_FLAVOR_GOOGLE)
                    .retrieve()
                    .body(String.class);
            // 解析返回的 {"access_token": "...", "expires_in": 3600} JSON
            JsonNode root = jsonMapper.readTree(tokenJson);
            String token = root.path("access_token").asString("");
            // 缺省有效期兜底 300 秒
            long expiresIn = root.path("expires_in").asLong(300L);
            // 提前 60 秒触发续期（且至少保留 30 秒缓存），防止请求发到一半令牌刚好过期返回 401
            long safeTtlSeconds = Math.max(30L, expiresIn - 60L);
            cachedToken = new CachedToken(token, now.plusSeconds(safeTtlSeconds));
            return token;
        }
    }

    // 内部不可变令牌缓存载体（token 字符串 + 建议下次刷新的 UTC 时刻）
    private record CachedToken(
            // 【参数】从 GCP Metadata Server 换取的短期 OAuth2 Bearer 访问令牌原文
            String token,
            // 【参数】触发下次续期的安全截止 UTC 时刻（实际过期时间提前 60 秒）
            Instant refreshAt
    ) {
    }

    // 内部不可变请求载体，对应 GCP Pub/Sub REST API 的 {"messages": [...]} 外层结构
    private record PubSubPublishRequest(
            // 【参数】待批量发布的 Pub/Sub 消息条目列表（本适配器单次发布包装为单元素列表）
            List<PubSubMessage> messages
    ) {
    }

    // 内部不可变单条消息载体，对应 Pub/Sub API 的 {"data": "<base64>", "attributes": {...}} 结构
    private record PubSubMessage(
            // 【参数】`CloudEventEnvelope` JSON 经 UTF-8 编码后再转 Base64 的负载字符串
            String data,
            // 【参数】附带的 `ce-*` 二进制模式元数据键值对，供 Pub/Sub 订阅规则过滤与追踪
            Map<String, String> attributes
    ) {
    }
}
