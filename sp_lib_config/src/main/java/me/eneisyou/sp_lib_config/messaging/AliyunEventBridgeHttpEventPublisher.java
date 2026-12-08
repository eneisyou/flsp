package me.eneisyou.sp_lib_config.messaging;

import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.event.DomainEventPublisher;
import me.eneisyou.sp_lib_config.properties.SpLibConfigProperties;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * 【文件定位】阿里云 EventBridge HTTP 事件源发布适配器（sp_lib_config/.../messaging/AliyunEventBridgeHttpEventPublisher.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> 六边形架构「阿里云出站适配器（Outbound Adapter）」。
 * - 【作用与原理】
 *   当在阿里云函数计算 FC 3.0（Custom Container）部署并配置环境变量 {@code MESSAGING_PROVIDER=aliyun-eventbridge} 时，由 {@code CloudMessagingAutoConfiguration} 自动装配本类。
 *   它直接向阿里云 EventBridge 自定义 <b>HTTP/HTTPS 事件源 Webhook</b>
 *   （生产推荐同地域 VPC 内网地址 {@code https://<uid>.eventbridge.<region>-vpc.aliyuncs.com/webhook/putEvents?token=<secret>}）
 *   发起标准 HTTP POST，发送 CNCF CloudEvents 1.0 JSON：
 *   <ul>
 *     <li>阿里云 EventBridge 收到请求后按事件总线规则匹配，再通过 <b>HTTP Target</b> 推送回调下游 FC 3.0 HTTP 触发器的 {@code /internal/events/**} 端点，
 *         自动唤醒缩容到 0 的容器实例并内置指数退避重试与死信策略；</li>
 *     <li>全程只使用 Spring 7 内置 {@link RestClient}，零重型第三方云 SDK 依赖，100% 兼容 GraalVM Native Image 编译。</li>
 *   </ul>
 * - 【依赖来源】由 {@link me.eneisyou.sp_lib_config.autoconfigure.CloudMessagingAutoConfiguration} 在 {@code provider=aliyun-eventbridge} 时自动创建。
 * - 【避坑提醒】Webhook 地址里的 {@code token=} 属于敏感凭证，必须通过阿里云 FC 3.0 环境变量或密钥服务注入，绝不要硬编码提交到 Git！
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志记录器 `log`，打印投递状态（日志刻意隐去 URL 查询参数，防止泄露 token）。
@Slf4j
public class AliyunEventBridgeHttpEventPublisher implements DomainEventPublisher {

    public static final String PROVIDER = "aliyun-eventbridge";

    private final SpLibConfigProperties.AliyunEventBridge aliyun;
    private final RestClient restClient;

    public AliyunEventBridgeHttpEventPublisher(
            SpLibConfigProperties.AliyunEventBridge aliyun,
            RestClient restClient
    ) {
        this.aliyun = aliyun;
        this.restClient = restClient;
    }

    // 【注解】@Override（Java 标准注解）：实现 `DomainEventPublisher#publish`，向阿里云 EventBridge HTTP 事件源发送 CloudEvents JSON。
    @Override
    public void publish(CloudEventEnvelope event) {
        String webhookUrl = resolveWebhookUrl(event.type());
        if (webhookUrl.isBlank()) {
            log.warn("[CloudEvent][aliyun-eventbridge] 尚未配置 EventBridge Webhook 地址，安全跳过事件 id={} type={}",
                    event.id(), event.type());
            return;
        }

        try {
            restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(event)
                    .retrieve()
                    .toBodilessEntity();
            log.info("[CloudEvent][aliyun-eventbridge] 已成功发布至阿里云 EventBridge target={} id={} type={} traceId={}",
                    redactQuery(webhookUrl), event.id(), event.type(), event.traceId());
        } catch (Exception ex) {
            log.warn("[CloudEvent][aliyun-eventbridge] 发布至阿里云 EventBridge 失败但已安全降级忽略 target={} id={} type={} err={}",
                    redactQuery(webhookUrl), event.id(), event.type(), ex.getMessage());
        }
    }

    // 【注解】@Override（Java 标准注解）：返回当前适配器标识 `"aliyun-eventbridge"`。
    @Override
    public String providerName() {
        return PROVIDER;
    }

    private String resolveWebhookUrl(String eventType) {
        String specific = aliyun.webhookUrls().get(eventType);
        if (specific != null && !specific.isBlank()) {
            return specific.trim();
        }
        return aliyun.defaultWebhookUrl();
    }

    /**
     * 【作用与原理】日志脱敏工具：去掉 Webhook 地址问号后的 {@code ?token=...} 查询串，防止密钥被写入云端日志系统。
     */
    private static String redactQuery(String url) {
        int queryIdx = url.indexOf('?');
        return queryIdx >= 0 ? url.substring(0, queryIdx) + "?<redacted>" : url;
    }
}
