package me.eneisyou.jaxp.lib_config.messaging;

// 导入 Lombok 日志注解，编译期自动生成 SLF4J Logger 字段 log
import lombok.extern.slf4j.Slf4j;
// 导入纯 Java 公共契约库中的 CloudEvents 信封与出站端口接口
import me.eneisyou.jaxp.lib_common.event.CloudEventEnvelope;
import me.eneisyou.jaxp.lib_common.event.DomainEventPublisher;
// 导入公共配置属性中的阿里云 EventBridge 子配置记录
import me.eneisyou.jaxp.lib_config.properties.JaxpConfigProperties;
// 导入 Spring HTTP 媒体类型与同步客户端 RestClient
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * 【文件定位】阿里云 EventBridge HTTP 事件源发布适配器（spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/AliyunEventBridgeHttpEventPublisher.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; 六边形架构阿里云出站适配器（实现 {@link DomainEventPublisher}）。
 * - 【作用与原理】
 *   当 {@code jaxp-jpa} 部署到阿里云函数计算 FC 3.0 且注入 {@code MESSAGING_PROVIDER=aliyun-eventbridge} 时，
 *   由 {@link me.eneisyou.jaxp.lib_config.autoconfigure.CloudMessagingAutoConfiguration} 自动装配本类：
 *   1. 根据事件类型解析目标阿里云 EventBridge 自定义 HTTP 事件源 Webhook 地址（生产推荐同地域 VPC 内网地址
 *      {@code https://<uid>.eventbridge.<region>-vpc.aliyuncs.com/webhook/putEvents?token=<secret>}）；
 *   2. 使用 Spring 7 内置 {@link RestClient} 直接 POST 发送标准 CloudEvents 1.0 JSON（零重型云 SDK 依赖，100% 兼容 GraalVM Native Image）；
 *   3. EventBridge 收到事件后按规则匹配并异步回调 FC 3.0 的 {@code /internal/events/visitor-invite} 端点，支持自动唤醒缩零实例与失败重试。
 * - 【多对多关联文件】
 *   - 注册入口：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java
 *   - 配置属性定义：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java 中的 AliyunEventBridge
 *   - 云端环境变量与事件总线编排：infra/aliyun/services.tf 与 infra/aliyun/messaging.tf
 *   - 对应入站解码器：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/CloudEventPushDecoder.java（自动解包 EventBridge {@code data.body}）
 *   - 单元测试验证：spring/lib_config/vmodel/d_put/java/me/eneisyou/jaxp/lib_config/AutoConfigurationTest.java 中的 shouldPublishViaAliyunEventBridgeWebhook()
 * - 【安全红线】Webhook URL 中的 {@code ?token=...} 是敏感凭证，必须由环境变量注入；本类打印日志前统一调用 [#redactQuery] 脱敏查询参数。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成静态日志记录器 log。
@Slf4j
public class AliyunEventBridgeHttpEventPublisher implements DomainEventPublisher {

    // 作用：本适配器对应的配置属性值常量，被 CloudMessagingAutoConfiguration 的 @ConditionalOnProperty(havingValue = ...) 引用。
    public static final String PROVIDER = "aliyun-eventbridge";

    // 作用：持有阿里云 EventBridge 配置（包含 defaultWebhookUrl 与按事件类型区分的 webhookUrls 映射表）。
    private final JaxpConfigProperties.AliyunEventBridge aliyun;
    // 作用：持有 Spring 7 同步 HTTP 客户端，用于向阿里云 EventBridge Webhook 发起 POST 请求。
    private final RestClient restClient;

    /**
     * 【作用与原理】全参构造器，由 {@code CloudMessagingAutoConfiguration#aliyunEventBridgeHttpEventPublisher} 创建并注入依赖。
     */
    public AliyunEventBridgeHttpEventPublisher(
            // 【参数】阿里云 EventBridge 子配置记录（来自 `JaxpConfigProperties.AliyunEventBridge`），包含默认与按类型区分的 Webhook URL
            JaxpConfigProperties.AliyunEventBridge aliyun,
            // 【参数】由 `CloudMessagingAutoConfiguration` 构建并注入的 Spring 7 同步 HTTP 客户端
            RestClient restClient
    ) {
        this.aliyun = aliyun;
        this.restClient = restClient;
    }

    // 【注解】@Override（JDK 标准注解）：编译期确认准确实现 DomainEventPublisher#publish(CloudEventEnvelope)。
    @Override
    public void publish(
            // 【参数】待发送的标准 CNCF CloudEvents 1.0 事件信封（由业务发布器如 `VisitorEventPublisher` 构造）
            CloudEventEnvelope event
    ) {
        // 按事件类型查找专属 Webhook URL，未配置专属项时回退默认 Webhook URL
        String webhookUrl = resolveWebhookUrl(event.type());
        // 若未配置任何 Webhook 地址，打印告警日志后安全返回，防止阻断主业务
        if (webhookUrl.isBlank()) {
            log.warn("[CloudEvent][aliyun-eventbridge] 尚未配置 EventBridge Webhook 地址，安全跳过事件 id={} type={}",
                    event.id(), event.type());
            return;
        }

        try {
            // 向阿里云 EventBridge HTTP 事件源发起 POST 请求，直接将 CloudEventEnvelope 序列化为 application/json
            restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(event)
                    .retrieve()
                    .toBodilessEntity();
            // 记录成功日志；调用 redactQuery 隐去 ?token=... 防止凭证泄露到云日志服务（SLS）
            log.info("[CloudEvent][aliyun-eventbridge] 已成功发布至阿里云 EventBridge target={} id={} type={} traceId={}",
                    redactQuery(webhookUrl), event.id(), event.type(), event.traceId());
        } catch (Exception ex) {
            // 弱依赖降级保护：EventBridge 临时不可达只记录脱敏告警日志，绝不抛异常回滚或阻断主业务
            log.warn("[CloudEvent][aliyun-eventbridge] 发布至阿里云 EventBridge 失败但已安全降级忽略 target={} id={} type={} err={}",
                    redactQuery(webhookUrl), event.id(), event.type(), ex.getMessage());
        }
    }

    // 【注解】@Override（JDK 标准注解）：实现 DomainEventPublisher#providerName()，固定返回 "aliyun-eventbridge"。
    @Override
    public String providerName() {
        return PROVIDER;
    }

    // 作用：优先按事件类型查 webhookUrls 精确映射，未命中或为空白时回退 defaultWebhookUrl。
    private String resolveWebhookUrl(
            // 【参数】事件业务类型字符串（来自 `event.type()`，如 `"me.eneisyou.visitor.invite.created"`），用于匹配专属 Webhook 地址
            String eventType
    ) {
        String specific = aliyun.webhookUrls().get(eventType);
        if (specific != null && !specific.isBlank()) {
            return specific.trim();
        }
        return aliyun.defaultWebhookUrl();
    }

    /**
     * 【作用与原理】日志安全脱敏工具：把 URL 问号之后的所有查询参数（例如 {@code ?token=xxx}）替换为 {@code ?<redacted>}，
     * 防止 Webhook 密钥随 INFO/WARN 日志落盘或被外部采集泄露。
     */
    private static String redactQuery(
            // 【参数】可能包含 `?token=...` 敏感查询参数的完整 Webhook URL 字符串，脱敏后再写入日志
            String url
    ) {
        int queryIdx = url.indexOf('?');
        return queryIdx >= 0 ? url.substring(0, queryIdx) + "?<redacted>" : url;
    }
}
