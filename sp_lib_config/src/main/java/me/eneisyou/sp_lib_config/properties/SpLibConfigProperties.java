package me.eneisyou.sp_lib_config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 【文件定位】公共自动配置强类型属性类（sp_lib_config/.../properties/SpLibConfigProperties.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> 外部化配置读取层。
 * - 【作用与原理】
 *   把各个微服务 {@code application.yaml} 或云端环境变量中以 {@code me.eneisyou.sp-lib-config} 开头的配置项，
 *   统一读进这个不可变的 Java 25 {@code record} 对象中，替代零散且容易拼错字符串键名的 {@code @Value("${...}")}。
 *   当前集中管理 3 大公共基础设施配置分组：
 *   <ol>
 *     <li>{@code cors}：Flutter Web 跨域白名单；</li>
 *     <li>{@code audit}：{@code @AuditLog} 切面总开关；</li>
 *     <li>{@code messaging}：双云 Serverless 事件总线的核心切换开关（{@code local} / {@code gcp-pubsub} / {@code aliyun-eventbridge}）
 *         与目标地址、鉴权令牌配置。</li>
 *   </ol>
 * - 【依赖来源】
 *   本类上面没有贴 {@code @Component}，而是由 {@code WebCommonAutoConfiguration} 与 {@code CloudMessagingAutoConfiguration}
 *   上的 {@code @EnableConfigurationProperties(SpLibConfigProperties.class)} 激活后，由 Spring Boot 自动实例化并注册进容器。
 * - 【数据流向】
 *   YAML 文件或云平台环境变量（如 {@code MESSAGING_PROVIDER}、{@code EVENT_PUSH_TOKEN}） →
 *   Spring Boot 宽松绑定填充本 {@code record} → 紧凑构造器补齐安全默认值并做不可变拷贝 →
 *   注入到 CORS 配置类与 {@code CloudMessagingAutoConfiguration} 按条件装配适配器。
 */
// 【注解】@ConfigurationProperties(prefix = "me.eneisyou.sp-lib-config")（来自 Spring Boot）：
//   告诉 Spring Boot 从外部配置源里收集所有以 `me.eneisyou.sp-lib-config` 开头的配置项并绑定到下方 record。
// 【避坑提醒】Spring Boot 强制规定 `prefix` 里只能使用小写字母、数字和连字符 `-`（kebab-case），
//   绝对不能出现下划线 `_`，否则服务启动时会直接抛出 `InvalidConfigurationPropertyNameException`！
// 【规则级别】[框架强制] 配置前缀必须采用中划线风格，并且不与具体项目仓库名 `flsp` 写死在一起。
@ConfigurationProperties(prefix = "me.eneisyou.sp-lib-config")
public record SpLibConfigProperties(
        Cors cors,
        Audit audit,
        Messaging messaging
) {

    // =========================================================================
    // 【分区】一、紧凑构造器：缺省配置分组的安全兜底
    // =========================================================================

    /**
     * 【作用与原理】Java 25 {@code record} 的紧凑构造器会在实例化时自动执行。
     * 哪怕某个微服务在 {@code application.yaml} 里完全没有写 {@code me.eneisyou.sp-lib-config} 节点，
     * 这里也会自动补齐安全的默认值（CORS 放行本机任意端口、审计开启、消息模式默认 {@code local}），杜绝空指针异常。
     */
    public SpLibConfigProperties {
        cors = (cors == null) ? new Cors(List.of("http://localhost:*", "http://127.0.0.1:*")) : cors;
        audit = (audit == null) ? new Audit(true) : audit;
        messaging = (messaging == null) ? Messaging.defaults() : messaging;
    }

    // =========================================================================
    // 【分区】二、CORS 跨域白名单与审计开关分组
    // =========================================================================

    /**
     * 【作用与原理】对应 YAML 中的 {@code me.eneisyou.sp-lib-config.cors.allowed-origin-patterns} 列表。
     * 本地开发默认放行本机任意端口（兼容 Flutter Web 调试随机端口）；线上部署时通过环境变量收紧为正式前端域名。
     */
    public record Cors(List<String> allowedOriginPatterns) {
        public Cors {
            allowedOriginPatterns = (allowedOriginPatterns == null || allowedOriginPatterns.isEmpty())
                    ? List.of("http://localhost:*", "http://127.0.0.1:*")
                    : List.copyOf(allowedOriginPatterns);
        }
    }

    /**
     * 【作用与原理】对应 YAML 中的 {@code me.eneisyou.sp-lib-config.audit.enabled} 布尔开关。
     */
    public record Audit(boolean enabled) {
    }

    // =========================================================================
    // 【分区】三、双云 Serverless 异步事件总控配置（local / gcp-pubsub / aliyun-eventbridge）
    // =========================================================================

    /**
     * 【作用与原理】集中管理跨微服务 CloudEvents 异步事件的传输通道与入站鉴权配置：
     * <ul>
     *   <li>{@code provider = "local"}（默认）：专供本地开发、单元测试与 CI 离线全栈联调。
     *       未配置 {@code localTargets} 时只输出结构化日志（零外部依赖）；配置了 {@code localTargets} 时直接向本机其他微服务的
     *       {@code /internal/events/**} 发起 HTTP POST 闭环直推；</li>
     *   <li>{@code provider = "gcp-pubsub"}：谷歌云 Cloud Run 生产模式，通过 Metadata Server 免密钥令牌调用 GCP Pub/Sub REST API；</li>
     *   <li>{@code provider = "aliyun-eventbridge"}：阿里云函数计算 FC 3.0（Custom Container）生产模式，调用阿里云 EventBridge 自定义 HTTP 事件源 Webhook；</li>
     *   <li>{@code pushToken}：入站 HTTP Push 端点（{@code /internal/events/**}）共享校验口令，防止公网伪造云端推送请求。</li>
     * </ul>
     */
    public record Messaging(
            String provider,
            String pushToken,
            Map<String, String> localTargets,
            GcpPubSub gcp,
            AliyunEventBridge aliyun
    ) {

        public static Messaging defaults() {
            return new Messaging("local", "", Map.of(), GcpPubSub.defaults(), AliyunEventBridge.defaults());
        }

        public Messaging {
            provider = (provider == null || provider.isBlank()) ? "local" : provider.trim();
            pushToken = (pushToken == null) ? "" : pushToken.trim();
            localTargets = immutableMap(localTargets);
            gcp = (gcp == null) ? GcpPubSub.defaults() : gcp;
            aliyun = (aliyun == null) ? AliyunEventBridge.defaults() : aliyun;
        }
    }

    /**
     * 【作用与原理】谷歌云 Pub/Sub REST 适配器专属配置：
     * <ul>
     *   <li>{@code projectId}：GCP 项目 ID（通过环境变量 {@code GCP_PROJECT_ID} 注入）；</li>
     *   <li>{@code topicPrefix}：当 {@code topics} 未单独指定某事件类型的 Topic 时，自动拼接 {@code <topicPrefix>-<事件短名>}；</li>
     *   <li>{@code endpoint}：Pub/Sub API 地址（生产为 {@code https://pubsub.googleapis.com}，测试可指向本地 Emulator 或模拟桩）；</li>
     *   <li>{@code metadataTokenUrl}：Cloud Run 内置 Metadata Server 令牌地址（默认官方固定内网地址）；</li>
     *   <li>{@code accessToken}：可选的静态 OAuth2 令牌（仅用于本地调试，生产留空自动走 Metadata Server 免密钥获取）；</li>
     *   <li>{@code topics}：事件类型 {@code type} 到 GCP Pub/Sub Topic 名称的显式映射表。</li>
     * </ul>
     */
    public record GcpPubSub(
            String projectId,
            String topicPrefix,
            String endpoint,
            String metadataTokenUrl,
            String accessToken,
            Map<String, String> topics
    ) {

        public static final String DEFAULT_ENDPOINT = "https://pubsub.googleapis.com";
        public static final String DEFAULT_METADATA_TOKEN_URL =
                "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token";

        public static GcpPubSub defaults() {
            return new GcpPubSub("", "eneisyou", DEFAULT_ENDPOINT, DEFAULT_METADATA_TOKEN_URL, "", Map.of());
        }

        public GcpPubSub {
            projectId = (projectId == null) ? "" : projectId.trim();
            topicPrefix = (topicPrefix == null || topicPrefix.isBlank()) ? "eneisyou" : topicPrefix.trim();
            endpoint = (endpoint == null || endpoint.isBlank()) ? DEFAULT_ENDPOINT : trimTrailingSlash(endpoint.trim());
            metadataTokenUrl = (metadataTokenUrl == null || metadataTokenUrl.isBlank())
                    ? DEFAULT_METADATA_TOKEN_URL
                    : metadataTokenUrl.trim();
            accessToken = (accessToken == null) ? "" : accessToken.trim();
            topics = immutableMap(topics);
        }
    }

    /**
     * 【作用与原理】阿里云 EventBridge HTTP 事件源适配器专属配置：
     * <ul>
     *   <li>{@code defaultWebhookUrl}：默认事件源 Webhook 地址（推荐同地域 VPC 内网地址 {@code https://<uid>.eventbridge.<region>-vpc.aliyuncs.com/webhook/putEvents?token=<secret>}）；</li>
     *   <li>{@code webhookUrls}：按 CloudEvent {@code type} 精准指定不同事件源 Webhook 地址的映射表，未命中时回退 {@code defaultWebhookUrl}。</li>
     * </ul>
     */
    public record AliyunEventBridge(
            String defaultWebhookUrl,
            Map<String, String> webhookUrls
    ) {

        public static AliyunEventBridge defaults() {
            return new AliyunEventBridge("", Map.of());
        }

        public AliyunEventBridge {
            defaultWebhookUrl = (defaultWebhookUrl == null) ? "" : defaultWebhookUrl.trim();
            webhookUrls = immutableMap(webhookUrls);
        }
    }

    private static Map<String, String> immutableMap(Map<String, String> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }

    private static String trimTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
