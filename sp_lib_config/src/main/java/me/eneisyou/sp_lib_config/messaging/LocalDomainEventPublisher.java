package me.eneisyou.sp_lib_config.messaging;

import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.event.DomainEventPublisher;
import me.eneisyou.sp_lib_config.properties.SpLibConfigProperties;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * 【文件定位】本地开发与 CI 离线联调事件发布适配器（sp_lib_config/.../messaging/LocalDomainEventPublisher.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> 六边形架构「本地出站适配器（Outbound Adapter）」。
 * - 【作用与原理】
 *   当环境变量 {@code MESSAGING_PROVIDER=local}（也是未配置时的默认值）时，由 {@code CloudMessagingAutoConfiguration} 自动装配本类。
 *   它专门解决「本地电脑与 CI 测试环境既没有谷歌云 Metadata Server、也没有阿里云 EventBridge」的现实痛点，提供两档能力：
 *   <ol>
 *     <li><b>零依赖日志模式（默认，未配置 {@code localTargets}）</b>：只把标准 {@link CloudEventEnvelope} 打印成清晰的结构化日志，
 *         不发起任何外部网络请求，保证在本地单独启动任意一个微服务或跑单元测试时 100% 丝滑零报错；</li>
 *     <li><b>本机/CI 闭环直推模式（配置了 {@code localTargets.<eventType>=http://...}）</b>：使用 Spring 7 内置 {@link RestClient}
 *         把 CloudEvents 1.0 JSON 直接 POST 到目标微服务的 {@code /internal/events/**} 端口（若配置了 {@code pushToken} 会自动附带
 *         {@code X-Event-Token} 请求头），实现零云账号、零消息队列容器的本地跨服务真实事件联调。</li>
 *   </ol>
 * - 【依赖来源】
 *   由 {@link me.eneisyou.sp_lib_config.autoconfigure.CloudMessagingAutoConfiguration} 通过 {@code @ConditionalOnProperty} 创建并注入到各微服务的事件发布组件。
 * - 【避坑提醒】
 *   事件通知属于主业务写库之外的异步弱依赖：即便本机下游微服务尚未启动导致直推连接被拒，本类也只打印告警日志而不抛异常，
 *   绝不干扰已经提交成功的主业务写操作。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志记录器 `log`，输出本地事件发布明细与直推告警。
@Slf4j
public class LocalDomainEventPublisher implements DomainEventPublisher {

    public static final String PROVIDER = "local";
    private static final MediaType CLOUD_EVENT_JSON = MediaType.parseMediaType("application/cloudevents+json");

    private final SpLibConfigProperties.Messaging messaging;
    private final RestClient restClient;

    public LocalDomainEventPublisher(SpLibConfigProperties.Messaging messaging, RestClient restClient) {
        this.messaging = messaging;
        this.restClient = restClient;
    }

    // 【注解】@Override（Java 标准注解）：实现 `DomainEventPublisher#publish`，按是否配置本机转发目标自动走日志或 HTTP 直推。
    @Override
    public void publish(CloudEventEnvelope event) {
        String targetUrl = messaging.localTargets().get(event.type());
        if (targetUrl == null || targetUrl.isBlank()) {
            log.info("[CloudEvent][local] 未配置本地转发地址，以零依赖日志模式记录事件 id={} type={} source={} subject={} traceId={} data={}",
                    event.id(), event.type(), event.source(), event.subject(), event.traceId(), event.data());
            return;
        }

        try {
            RestClient.RequestBodySpec request = restClient.post()
                    .uri(targetUrl)
                    .contentType(CLOUD_EVENT_JSON);
            if (!messaging.pushToken().isBlank()) {
                request = request.header(EventPushGuard.TOKEN_HEADER, messaging.pushToken());
            }
            request.body(event)
                    .retrieve()
                    .toBodilessEntity();
            log.info("[CloudEvent][local] 已直推本地事件端点 url={} id={} type={} traceId={}",
                    targetUrl, event.id(), event.type(), event.traceId());
        } catch (Exception ex) {
            log.warn("[CloudEvent][local] 本地 HTTP 直推失败但已安全降级忽略，不影响主业务落库 url={} id={} type={} err={}",
                    targetUrl, event.id(), event.type(), ex.getMessage());
        }
    }

    // 【注解】@Override（Java 标准注解）：返回当前适配器标识 `"local"`。
    @Override
    public String providerName() {
        return PROVIDER;
    }
}
