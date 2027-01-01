package me.eneisyou.jaxp.lib_config.messaging;

// 导入 Lombok 日志注解，编译期自动生成 SLF4J Logger 字段 log
import lombok.extern.slf4j.Slf4j;
// 导入标准 CloudEvents 1.0 信封与出站事件端口接口（来自 lib_common）
import me.eneisyou.jaxp.lib_common.event.CloudEventEnvelope;
import me.eneisyou.jaxp.lib_common.event.DomainEventPublisher;
// 导入公共强类型配置属性类（读取 messaging.localTargets 与 messaging.pushToken）
import me.eneisyou.jaxp.lib_config.properties.JaxpConfigProperties;
// 导入 Spring HTTP 媒体类型与同步客户端 RestClient
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * 【文件定位】本地开发与离线 CI 事件发布适配器（spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/LocalDomainEventPublisher.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; 六边形架构本地出站适配器（实现 {@link DomainEventPublisher}）。
 * - 【作用与原理】
 *   当 {@code me.eneisyou.jaxp.config.messaging.provider=local}（默认缺省值）时，由 {@link me.eneisyou.jaxp.lib_config.autoconfigure.CloudMessagingAutoConfiguration}
 *   装配本类，在无公有云账号和无外部 MQ 容器的本地/CI 环境中提供两种工作模式：
 *   1. <b>零依赖日志模式（默认，`localTargets` 未配置目标地址）</b>：将事件字段打印为结构化 INFO 日志后直接返回，零网络请求；
 *   2. <b>本地 HTTP 直推模式（配置了 `localTargets.&lt;eventType&gt;`）</b>：用 Spring 7 {@link RestClient} 将标准 CloudEvents JSON 直接 POST
 *      到目标 {@code /internal/events/**} 回调端点，并按需附带 {@code X-Event-Token} 请求头，用于 SIT 离线闭环验证。
 * - 【多对多关联文件】
 *   - 注册入口：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java
 *   - 实现端口：spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/DomainEventPublisher.java
 *   - 校验配对请求头常量：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/EventPushGuard.java 中的 TOKEN_HEADER
 *   - 业务调用方：svc_visitor_{mybatis,jpa}/.../event/VisitorEventPublisher.java
 *   - 单元测试验证：spring/lib_config/vmodel/d_put/java/me/eneisyou/jaxp/lib_config/AutoConfigurationTest.java 中的 shouldPublishViaLocalLogAndDirectHttpPush()
 * - 【弱依赖保护原则】事件通知属于主业务写库之外的异步副链路；直推失败时只打印 WARN 告警并安全返回，绝不向外抛异常干扰已提交的主业务。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成静态日志记录器 log（等效于手写 LoggerFactory.getLogger(LocalDomainEventPublisher.class)）。
@Slf4j
public class LocalDomainEventPublisher implements DomainEventPublisher {

    // 作用：本适配器对应的配置属性值常量，被 CloudMessagingAutoConfiguration 中的 @ConditionalOnProperty(havingValue = ...) 引用，避免硬编码字符串拼错。
    public static final String PROVIDER = "local";
    // 作用：CNCF CloudEvents 1.0 结构化内容模式（Structured Content Mode）规定的标准 HTTP Content-Type 媒体类型。
    private static final MediaType CLOUD_EVENT_JSON = MediaType.parseMediaType("application/cloudevents+json");

    // 作用：持有 messaging 强类型配置（读取 localTargets 目标 URL 映射与 pushToken 鉴权口令）。
    private final JaxpConfigProperties.Messaging messaging;
    // 作用：持有 Spring 7 同步 HTTP 客户端，用于在配置了 localTargets 时向本地端点发送 POST 请求。
    private final RestClient restClient;

    /**
     * 【作用与原理】全参构造器，由 {@code CloudMessagingAutoConfiguration#localDomainEventPublisher} 调用并注入配置与 HTTP 客户端。
     */
    public LocalDomainEventPublisher(
            // 【参数】由 `CloudMessagingAutoConfiguration` 注入的消息子配置对象（提供 `localTargets` 与 `pushToken`）
            JaxpConfigProperties.Messaging messaging,
            // 【参数】由 `CloudMessagingAutoConfiguration` 注入的 Spring 7 同步 HTTP 客户端（用于本地直推闭环）
            RestClient restClient
    ) {
        this.messaging = messaging;
        this.restClient = restClient;
    }

    // 【注解】@Override（JDK 标准注解）：编译期确认准确实现 DomainEventPublisher#publish(CloudEventEnvelope)。
    @Override
    public void publish(
            // 【参数】待记录或本地直推的标准 CloudEvents 1.0 事件信封（由业务发布器如 `VisitorEventPublisher` 构造）
            CloudEventEnvelope event
    ) {
        // 按事件类型（如 "me.eneisyou.visitor.invite.created"）查找是否配置了本地直推目标 URL
        String targetUrl = messaging.localTargets().get(event.type());
        // 分支 1：未配置目标 URL 时走零依赖日志模式，打印结构化事件字段后立即返回，不发任何 HTTP 请求
        if (targetUrl == null || targetUrl.isBlank()) {
            log.info("[CloudEvent][local] 未配置本地转发地址，以零依赖日志模式记录事件 id={} type={} source={} subject={} traceId={} data={}",
                    event.id(), event.type(), event.source(), event.subject(), event.traceId(), event.data());
            return;
        }

        // 分支 2：已配置本地转发目标时，发起真实 HTTP POST 闭环推送
        try {
            // 构造 POST 请求，指定目标回调地址与 CloudEvents 标准 Content-Type
            RestClient.RequestBodySpec request = restClient.post()
                    .uri(targetUrl)
                    .contentType(CLOUD_EVENT_JSON);
            // 若配置了入站共享口令，自动在请求头附带 X-Event-Token，以便通过接收端 EventPushGuard.verifyToken() 校验
            if (!messaging.pushToken().isBlank()) {
                request = request.header(EventPushGuard.TOKEN_HEADER, messaging.pushToken());
            }
            // 将 CloudEventEnvelope 自动序列化为 JSON 发送，并等待无响应体成功确认（2xx）
            request.body(event)
                    .retrieve()
                    .toBodilessEntity();
            // 记录直推成功的结构化日志，便于 SIT 或本地联调核对事件 ID 与追踪号
            log.info("[CloudEvent][local] 已直推本地事件端点 url={} id={} type={} traceId={}",
                    targetUrl, event.id(), event.type(), event.traceId());
        } catch (Exception ex) {
            // 弱依赖降级保护：连接拒绝或目标超时只记 WARN 日志，不向外抛异常，确保主业务写库不受影响
            log.warn("[CloudEvent][local] 本地 HTTP 直推失败但已安全降级忽略，不影响主业务落库 url={} id={} type={} err={}",
                    targetUrl, event.id(), event.type(), ex.getMessage());
        }
    }

    // 【注解】@Override（JDK 标准注解）：实现 DomainEventPublisher#providerName()，固定返回 "local"。
    @Override
    public String providerName() {
        return PROVIDER;
    }
}
