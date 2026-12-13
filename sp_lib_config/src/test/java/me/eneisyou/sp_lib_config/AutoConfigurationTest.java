package me.eneisyou.sp_lib_config;

import com.sun.net.httpserver.HttpServer;
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.event.DomainEventPublisher;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_lib_config.aot.SpLibConfigRuntimeHints;
import me.eneisyou.sp_lib_config.aspect.AuditAspect;
import me.eneisyou.sp_lib_config.autoconfigure.AuditAopAutoConfiguration;
import me.eneisyou.sp_lib_config.autoconfigure.CloudMessagingAutoConfiguration;
import me.eneisyou.sp_lib_config.autoconfigure.MonolithApiSecurityAutoConfiguration;
import me.eneisyou.sp_lib_config.autoconfigure.WebCommonAutoConfiguration;
import me.eneisyou.sp_lib_config.messaging.AliyunEventBridgeHttpEventPublisher;
import me.eneisyou.sp_lib_config.messaging.CloudEventPushDecoder;
import me.eneisyou.sp_lib_config.messaging.EventPushGuard;
import me.eneisyou.sp_lib_config.messaging.GcpPubSubRestEventPublisher;
import me.eneisyou.sp_lib_config.messaging.LocalDomainEventPublisher;
import me.eneisyou.sp_lib_config.properties.SpLibConfigProperties;
import me.eneisyou.sp_lib_config.web.GlobalExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// 【文件定位】Spring Boot 自动配置条件装配与双云事件解码专项测试（sp_lib_config/.../AutoConfigurationTest.java）
///
/// - 所属层级：测试金字塔第二层 —— 轻量级容器上下文与协议单元测试（不启动 Tomcat、零 Docker，毫秒级运行）。
/// - 【作用与原理】
///   专门验证 [AuditAopAutoConfiguration]、[WebCommonAutoConfiguration] 以及
///   [CloudMessagingAutoConfiguration] 的条件装配开关是否按预期生效，同时验证：
///   1. 单一配置 `me.eneisyou.sp-lib-config.messaging.provider` 在 `local` / `gcp-pubsub` / `aliyun-eventbridge` 间精准切换适配器；
///   2. [CloudEventPushDecoder] 能无损解码 GCP Pub/Sub Push（Base64）、阿里云 EventBridge（HTTP 事件源嵌套）与标准 CloudEvents 三种入站格式；
///   3. [EventPushGuard] 的令牌鉴权（401 拦截）与 `eventId` 幂等去重逻辑准确可靠。
class AutoConfigurationTest {

    // =========================================================================
    // 【分区】一、轻量级 Spring 容器测试运行器初始化
    // =========================================================================

    private final ApplicationContextRunner auditContextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AuditAopAutoConfiguration.class));

    private final WebApplicationContextRunner webContextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(WebCommonAutoConfiguration.class));

    private final WebApplicationContextRunner monolithSecurityContextRunner = new WebApplicationContextRunner()
            .withUserConfiguration(TestWebSecurityConfig.class)
            .withConfiguration(AutoConfigurations.of(
                    WebCommonAutoConfiguration.class,
                    MonolithApiSecurityAutoConfiguration.class
            ));

    private final ApplicationContextRunner messagingContextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(CloudMessagingAutoConfiguration.class));

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    static class TestWebSecurityConfig {
    }

    // =========================================================================
    // 【分区】二、审计切面与 Web 全局异常条件装配测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证审计切面默认开启并支持通过属性关闭。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `AuditAspect` 条件装配开关。
    @DisplayName("默认应自动装配 AuditAspect，且可通过 me.eneisyou.sp-lib-config.audit.enabled=false 关闭")
    void shouldConditionallyRegisterAuditAspect() {
        auditContextRunner.run(ctx -> assertThat(ctx).hasSingleBean(AuditAspect.class));

        auditContextRunner
                .withPropertyValues("me.eneisyou.sp-lib-config.audit.enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(AuditAspect.class));
    }

    // 【注解】@Test（来自 JUnit 5）：验证 Servlet Web 环境下自动装配全局 REST 异常处理器。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `GlobalExceptionHandler` 自动注册。
    @DisplayName("Servlet Web 环境应自动装配 GlobalExceptionHandler")
    void shouldRegisterGlobalExceptionHandlerInWebApp() {
        webContextRunner.run(ctx -> assertThat(ctx).hasSingleBean(GlobalExceptionHandler.class));
    }

    // 【注解】@Test（来自 JUnit 5）：验证模块化单体共享安全过滤链默认关闭，仅在显式开启配置属性后才装配。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `MonolithApiSecurityAutoConfiguration` 按需生效，不干扰独立业务库测试。
    @DisplayName("MonolithApiSecurityAutoConfiguration 应默认关闭，仅在 enabled=true 时注册 monolithApiSecurityFilterChain")
    void shouldConditionallyRegisterMonolithApiSecurityFilterChain() {
        monolithSecurityContextRunner.run(ctx -> {
            assertThat(ctx).doesNotHaveBean("monolithApiSecurityFilterChain");
            assertThat(ctx).doesNotHaveBean(SecurityFilterChain.class);
        });

        monolithSecurityContextRunner
                .withPropertyValues("me.eneisyou.sp-lib-config.monolith-security.enabled=true")
                .run(ctx -> {
                    assertThat(ctx).hasBean("monolithApiSecurityFilterChain");
                    assertThat(ctx).hasSingleBean(SecurityFilterChain.class);
                    assertThat(ctx.getBean(SpLibConfigProperties.class).monolithSecurity().enabled()).isTrue();
                });
    }

    // =========================================================================
    // 【分区】三、双云 Serverless 事件适配器配置切换测试（local / gcp-pubsub / aliyun-eventbridge）
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证未配置 provider 时默认装配本地适配器，切换配置时自动切换为 GCP 或阿里云适配器。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `MESSAGING_PROVIDER` 三档自动装配切换。
    @DisplayName("CloudMessagingAutoConfiguration 应按 provider 配置在 local / gcp-pubsub / aliyun-eventbridge 间精准切换")
    void shouldSwitchDomainEventPublisherByProviderProperty() {
        // 1. 缺省配置：自动装配 LocalDomainEventPublisher（零外部云依赖）
        messagingContextRunner.run(ctx -> {
            assertThat(ctx).hasSingleBean(DomainEventPublisher.class);
            assertThat(ctx.getBean(DomainEventPublisher.class)).isInstanceOf(LocalDomainEventPublisher.class);
            assertThat(ctx.getBean(DomainEventPublisher.class).providerName()).isEqualTo("local");
            assertThat(ctx).hasSingleBean(CloudEventPushDecoder.class);
            assertThat(ctx).hasSingleBean(EventPushGuard.class);
        });

        // 2. 切换谷歌云模式：自动装配 GcpPubSubRestEventPublisher
        messagingContextRunner
                .withPropertyValues(
                        "me.eneisyou.sp-lib-config.messaging.provider=gcp-pubsub",
                        "me.eneisyou.sp-lib-config.messaging.gcp.project-id=demo-gcp-project"
                )
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(DomainEventPublisher.class);
                    assertThat(ctx.getBean(DomainEventPublisher.class)).isInstanceOf(GcpPubSubRestEventPublisher.class);
                    assertThat(ctx.getBean(DomainEventPublisher.class).providerName()).isEqualTo("gcp-pubsub");
                });

        // 3. 切换阿里云模式：自动装配 AliyunEventBridgeHttpEventPublisher
        messagingContextRunner
                .withPropertyValues(
                        "me.eneisyou.sp-lib-config.messaging.provider=aliyun-eventbridge",
                        "me.eneisyou.sp-lib-config.messaging.aliyun.default-webhook-url=https://demo.eventbridge.cn-hangzhou-vpc.aliyuncs.com/webhook/putEvents?token=test"
                )
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(DomainEventPublisher.class);
                    assertThat(ctx.getBean(DomainEventPublisher.class)).isInstanceOf(AliyunEventBridgeHttpEventPublisher.class);
                    assertThat(ctx.getBean(DomainEventPublisher.class).providerName()).isEqualTo("aliyun-eventbridge");
                });
    }

    // 【注解】@Test（来自 JUnit 5）：验证通过 `SPRING_APPLICATION_JSON` 注入带点号的事件类型键时，
    //   Spring Boot 4 能够把完整键名 `me.eneisyou.resume.updated` / `me.eneisyou.visitor.invite.created` 无损绑定到 `localTargets`。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `SPRING_APPLICATION_JSON` 注入带点号事件键的离线直推绑定。
    @DisplayName("SPRING_APPLICATION_JSON 应把带点号的本地直推事件键完整绑定到 localTargets")
    void shouldBindDottedLocalTargetKeysFromSpringApplicationJson() {
        String json = """
                {
                  "me": {
                    "eneisyou": {
                      "sp-lib-config": {
                        "messaging": {
                          "local-targets": {
                            "me.eneisyou.resume.updated": "http://localhost:8080/internal/events/resume-updated",
                            "me.eneisyou.visitor.invite.created": "http://localhost:8080/internal/events/visitor-invite"
                          }
                        }
                      }
                    }
                  }
                }
                """;
        try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(CloudMessagingAutoConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties("spring.application.json=" + json, "me.eneisyou.sp-lib-config.messaging.push-token=e2e-token")
                .run()) {
            SpLibConfigProperties props = ctx.getBean(SpLibConfigProperties.class);
            assertThat(props.messaging().provider()).isEqualTo("local");
            assertThat(props.messaging().pushToken()).isEqualTo("e2e-token");
            assertThat(props.messaging().localTargets())
                    .containsEntry(
                            CloudEventEnvelope.TYPE_RESUME_UPDATED,
                            "http://localhost:8080/internal/events/resume-updated"
                    )
                    .containsEntry(
                            CloudEventEnvelope.TYPE_VISITOR_INVITE_CREATED,
                            "http://localhost:8080/internal/events/visitor-invite"
                    );
        }
    }

    // =========================================================================
    // 【分区】四、多云 HTTP Push 信封解码与鉴权幂等守卫测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证解码器同时支持 GCP Pub/Sub Push、阿里云 EventBridge 嵌套体与标准 CloudEvents 1.0。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证三类入站 HTTP Push 协议统一还原为 `CloudEventEnvelope`。
    @DisplayName("CloudEventPushDecoder 应统一解码 GCP Pub/Sub Push、阿里云 EventBridge 与标准 CloudEvents")
    void shouldDecodeGcpAliyunAndStandardCloudEvents() {
        CloudEventPushDecoder decoder = new CloudEventPushDecoder(JsonMapper.builder().build());

        String standardJson = """
                {
                  "specversion": "1.0",
                  "id": "evt-001",
                  "source": "/sp-svc-resume-jpa",
                  "type": "me.eneisyou.resume.updated",
                  "subject": "update_project",
                  "traceid": "trace-001",
                  "data": {"reason": "update_project"}
                }
                """;

        // 1. 标准 CloudEvents 1.0
        CloudEventEnvelope fromStandard = decoder.decode(standardJson);
        assertThat(fromStandard.id()).isEqualTo("evt-001");
        assertThat(fromStandard.type()).isEqualTo(CloudEventEnvelope.TYPE_RESUME_UPDATED);
        assertThat(fromStandard.data().get("reason")).isEqualTo("update_project");

        // 2. GCP Pub/Sub Push（Base64 编码）
        String encoded = Base64.getEncoder().encodeToString(standardJson.getBytes(StandardCharsets.UTF_8));
        String gcpPushJson = """
                {
                  "message": {
                    "messageId": "pubsub-msg-99",
                    "data": "%s",
                    "attributes": {"ce-type": "me.eneisyou.resume.updated"}
                  },
                  "subscription": "projects/demo/subscriptions/twin-resume-push"
                }
                """.formatted(encoded);
        CloudEventEnvelope fromGcp = decoder.decode(gcpPushJson);
        assertThat(fromGcp.id()).isEqualTo("evt-001");
        assertThat(fromGcp.source()).isEqualTo("/sp-svc-resume-jpa");
        assertThat(fromGcp.traceId()).isEqualTo("trace-001");

        // 3. 阿里云 EventBridge HTTP 事件源嵌套（data.body 内为真实 CloudEvent）
        String aliyunEbJson = """
                {
                  "specversion": "1.0",
                  "id": "eb-outer-88",
                  "source": "acs:eventbridge:custom",
                  "type": "eventbridge:Events:HTTPEvent",
                  "data": {
                    "httpMethod": "POST",
                    "body": %s
                  }
                }
                """.formatted(standardJson);
        CloudEventEnvelope fromAliyun = decoder.decode(aliyunEbJson);
        assertThat(fromAliyun.id()).isEqualTo("evt-001");
        assertThat(fromAliyun.type()).isEqualTo(CloudEventEnvelope.TYPE_RESUME_UPDATED);
    }

    // 【注解】@Test（来自 JUnit 5）：验证令牌校验拦截伪造请求并返回 401，以及重复 eventId 被幂等守卫拦截。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `EventPushGuard` 的鉴权与 At-Least-Once 幂等去重能力。
    @DisplayName("EventPushGuard 应拦截非法推送令牌（401）并阻止重复 eventId 二次消费")
    void shouldEnforceTokenAuthAndIdempotency() {
        SpLibConfigProperties.Messaging messaging = new SpLibConfigProperties.Messaging(
                "local",
                "secret-push-token",
                java.util.Map.of(),
                SpLibConfigProperties.GcpPubSub.defaults(),
                SpLibConfigProperties.AliyunEventBridge.defaults()
        );
        EventPushGuard guard = new EventPushGuard(messaging);

        // 合法 Header 或 Query 令牌均应通过
        guard.verifyToken("secret-push-token", null);
        guard.verifyToken(null, "secret-push-token");

        // 错误或缺失令牌应抛出 401 BusinessException
        assertThatThrownBy(() -> guard.verifyToken("wrong-token", null))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(401);

        // 同一 eventId 首次放行，二次被判为重复投递返回 false
        assertThat(guard.tryAcquireIdempotency("evt-dup-1")).isTrue();
        assertThat(guard.tryAcquireIdempotency("evt-dup-1")).isFalse();
        assertThat(guard.tryAcquireIdempotency("evt-dup-2")).isTrue();
    }

    // =========================================================================
    // 【分区】五、三档事件发布适配器真实 HTTP 闭环与安全降级测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：使用 JDK 内置 HttpServer 验证本地适配器日志模式、HTTP 直推与失败降级。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `LocalDomainEventPublisher` 零依赖日志与本地 HTTP 闭环直推。
    @DisplayName("LocalDomainEventPublisher 应支持零依赖日志模式与携带 X-Event-Token 的本地 HTTP 直推")
    void shouldPublishViaLocalLogAndDirectHttpPush() throws IOException {
        CloudEventEnvelope event = CloudEventEnvelope.of(
                "/sp-svc-resume-jpa",
                CloudEventEnvelope.TYPE_RESUME_UPDATED,
                "update_project",
                "trace-local-1",
                Map.of("reason", "update_project")
        );

        // 1. 未配置 localTargets：零依赖日志模式直接成功返回
        LocalDomainEventPublisher logOnly = new LocalDomainEventPublisher(
                SpLibConfigProperties.Messaging.defaults(),
                RestClient.builder().build()
        );
        logOnly.publish(event);

        // 2. 配置 localTargets：通过 JDK 内置 HttpServer 验证真实 POST、Content-Type 与 X-Event-Token
        AtomicReference<String> receivedToken = new AtomicReference<>();
        AtomicReference<String> receivedBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/internal/events/resume-updated", exchange -> {
            receivedToken.set(exchange.getRequestHeaders().getFirst(EventPushGuard.TOKEN_HEADER));
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
        try {
            String targetUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/internal/events/resume-updated";
            SpLibConfigProperties.Messaging messaging = new SpLibConfigProperties.Messaging(
                    "local",
                    "local-secret-token",
                    Map.of(CloudEventEnvelope.TYPE_RESUME_UPDATED, targetUrl),
                    SpLibConfigProperties.GcpPubSub.defaults(),
                    SpLibConfigProperties.AliyunEventBridge.defaults()
            );
            LocalDomainEventPublisher pushPublisher = new LocalDomainEventPublisher(messaging, RestClient.builder().build());
            pushPublisher.publish(event);

            assertThat(receivedToken.get()).isEqualTo("local-secret-token");
            assertThat(receivedBody.get()).contains(event.id()).contains("update_project");
        } finally {
            server.stop(0);
        }

        // 3. 目标已关闭时安全降级不抛异常
        SpLibConfigProperties.Messaging broken = new SpLibConfigProperties.Messaging(
                "local",
                "",
                Map.of(CloudEventEnvelope.TYPE_RESUME_UPDATED, "http://127.0.0.1:1/unreachable"),
                SpLibConfigProperties.GcpPubSub.defaults(),
                SpLibConfigProperties.AliyunEventBridge.defaults()
        );
        new LocalDomainEventPublisher(broken, RestClient.builder().build()).publish(event);
    }

    // 【注解】@Test（来自 JUnit 5）：使用 JDK 内置 HttpServer 验证阿里云 EventBridge Webhook 发布与未配置安全跳过。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `AliyunEventBridgeHttpEventPublisher` 按事件类型路由并推送 JSON。
    @DisplayName("AliyunEventBridgeHttpEventPublisher 应向自定义 HTTP 事件源 Webhook 发送 CloudEvents JSON")
    void shouldPublishViaAliyunEventBridgeWebhook() throws IOException {
        CloudEventEnvelope event = CloudEventEnvelope.of(
                "/sp-svc-visitor-jpa",
                CloudEventEnvelope.TYPE_VISITOR_INVITE_CREATED,
                "42",
                "trace-ali-1",
                Map.of("messageId", 42)
        );

        // 1. 未配置 Webhook 地址时安全跳过
        AliyunEventBridgeHttpEventPublisher emptyPublisher = new AliyunEventBridgeHttpEventPublisher(
                SpLibConfigProperties.AliyunEventBridge.defaults(),
                RestClient.builder().build()
        );
        emptyPublisher.publish(event);

        // 2. 配置带 ?token=... 的事件源 Webhook 时真实 POST 并校验报文
        AtomicReference<String> receivedQuery = new AtomicReference<>();
        AtomicReference<String> receivedBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/webhook/putEvents", exchange -> {
            receivedQuery.set(exchange.getRequestURI().getQuery());
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try {
            String webhookUrl = "http://127.0.0.1:" + server.getAddress().getPort()
                    + "/webhook/putEvents?token=eb-secret";
            SpLibConfigProperties.AliyunEventBridge aliyun = new SpLibConfigProperties.AliyunEventBridge(
                    "",
                    Map.of(CloudEventEnvelope.TYPE_VISITOR_INVITE_CREATED, webhookUrl)
            );
            AliyunEventBridgeHttpEventPublisher publisher = new AliyunEventBridgeHttpEventPublisher(
                    aliyun, RestClient.builder().build()
            );
            publisher.publish(event);

            assertThat(receivedQuery.get()).isEqualTo("token=eb-secret");
            assertThat(receivedBody.get()).contains(event.id()).contains("me.eneisyou.visitor.invite.created");
        } finally {
            server.stop(0);
        }
    }

    // 【注解】@Test（来自 JUnit 5）：使用 JDK 内置 HttpServer 模拟 GCP Metadata Server 与 Pub/Sub REST API，验证令牌缓存与 Base64 编码发布。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `GcpPubSubRestEventPublisher` Metadata 令牌缓存与 Pub/Sub REST 发布。
    @DisplayName("GcpPubSubRestEventPublisher 应自动从 Metadata Server 换取并缓存令牌，再 Base64 发布至 Pub/Sub REST API")
    void shouldPublishViaGcpPubSubRestAndCacheMetadataToken() throws IOException {
        JsonMapper jsonMapper = JsonMapper.builder().build();
        CloudEventEnvelope event = CloudEventEnvelope.of(
                "/sp-svc-resume-jpa",
                CloudEventEnvelope.TYPE_RESUME_UPDATED,
                "update_profile",
                "trace-gcp-1",
                Map.of("reason", "update_profile")
        );

        // 1. 未配置 GCP_PROJECT_ID 时安全跳过
        GcpPubSubRestEventPublisher missingProject = new GcpPubSubRestEventPublisher(
                SpLibConfigProperties.GcpPubSub.defaults(),
                RestClient.builder().build(),
                jsonMapper
        );
        missingProject.publish(event);

        // 2. 启动模拟服务器，同时承接 Metadata Server 令牌签发与 Pub/Sub :publish 接口
        AtomicInteger metadataCalls = new AtomicInteger(0);
        AtomicReference<String> metadataFlavor = new AtomicReference<>();
        AtomicReference<String> publishAuth = new AtomicReference<>();
        AtomicReference<String> publishBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/metadata/token", exchange -> {
            metadataCalls.incrementAndGet();
            metadataFlavor.set(exchange.getRequestHeaders().getFirst("Metadata-Flavor"));
            byte[] resp = "{\"access_token\":\"mock-gcp-bearer\",\"expires_in\":3600}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        server.createContext("/v1/projects/demo-proj/topics/resume-topic:publish", exchange -> {
            publishAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            publishBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = "{\"messageIds\":[\"1001\"]}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            SpLibConfigProperties.GcpPubSub gcp = new SpLibConfigProperties.GcpPubSub(
                    "demo-proj",
                    "eneisyou",
                    baseUrl,
                    baseUrl + "/metadata/token",
                    "",
                    Map.of(CloudEventEnvelope.TYPE_RESUME_UPDATED, "resume-topic")
            );
            GcpPubSubRestEventPublisher publisher = new GcpPubSubRestEventPublisher(
                    gcp, RestClient.builder().build(), jsonMapper
            );

            // 连续发布 2 次：验证 Metadata Server 仅被请求 1 次（内存令牌缓存命中）
            publisher.publish(event);
            publisher.publish(event);

            assertThat(metadataCalls.get()).isEqualTo(1);
            assertThat(metadataFlavor.get()).isEqualTo("Google");
            assertThat(publishAuth.get()).isEqualTo("Bearer mock-gcp-bearer");

            JsonNode payload = jsonMapper.readTree(publishBody.get());
            JsonNode firstMsg = payload.path("messages").get(0);
            assertThat(firstMsg.path("attributes").path("ce-type").asString())
                    .isEqualTo(CloudEventEnvelope.TYPE_RESUME_UPDATED);
            String decodedEvent = new String(
                    Base64.getDecoder().decode(firstMsg.path("data").asString()),
                    StandardCharsets.UTF_8
            );
            assertThat(decodedEvent).contains(event.id()).contains("update_profile");
        } finally {
            server.stop(0);
        }
    }

    // =========================================================================
    // 【分区】六、GlobalExceptionHandler 状态码映射与 AOT RuntimeHints 验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证全局异常处理器对业务异常、JSON 解析异常与未知异常的状态码和脱敏输出。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `GlobalExceptionHandler` 精确映射 4xx/5xx 并保留 `X-Trace-Id`。
    @DisplayName("GlobalExceptionHandler 应精确映射各类业务状态码并对未知异常做 500 脱敏兜底")
    void shouldMapExceptionsToStandardApiResponses() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/projects");
        request.addHeader("X-Trace-Id", "trace-err-99");

        // 1. 业务错误码精确对应 HTTP 状态码
        ResponseEntity<ApiResponse<Void>> notFound = handler.handleBusinessException(
                new BusinessException(ErrorCode.NOT_FOUND, "项目不存在"), request
        );
        assertThat(notFound.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(notFound.getBody()).isNotNull();
        assertThat(notFound.getBody().traceId()).isEqualTo("trace-err-99");

        assertThat(handler.handleBusinessException(new BusinessException(ErrorCode.BAD_REQUEST, "参数错"), request)
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(handler.handleBusinessException(new BusinessException(ErrorCode.UNAUTHORIZED, "未认证"), request)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(handler.handleBusinessException(new BusinessException(ErrorCode.FORBIDDEN, "无权限"), request)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(handler.handleBusinessException(new BusinessException(ErrorCode.CONFLICT, "版本冲突"), request)
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(handler.handleBusinessException(new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "限流"), request)
                .getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(handler.handleBusinessException(new BusinessException(ErrorCode.DOWNSTREAM_UNAVAILABLE, "降级"), request)
                .getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        // 2. JSON 解析失败统一返回 HTTP 400
        HttpMessageNotReadableException badJson = new HttpMessageNotReadableException(
                "Malformed JSON",
                new MockHttpInputMessage("{".getBytes(StandardCharsets.UTF_8))
        );
        ResponseEntity<ApiResponse<Void>> badJsonResp = handler.handleUnreadableMessage(badJson, request);
        assertThat(badJsonResp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        // 3. 未知异常对外脱敏返回 HTTP 500，绝不暴露内部堆栈文本
        ResponseEntity<ApiResponse<Void>> unexpected = handler.handleUnexpectedException(
                new IllegalStateException("internal-db-secret"), request
        );
        assertThat(unexpected.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(unexpected.getBody()).isNotNull();
        assertThat(unexpected.getBody().message()).doesNotContain("internal-db-secret");
    }

    // 【注解】@Test（来自 JUnit 5）：验证 GraalVM Native Image 静态资源白名单正确注册 Liquibase 与 Thymeleaf 路径模式。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `SpLibConfigRuntimeHints` 保护数据库脚本与网页模板资源。
    @DisplayName("SpLibConfigRuntimeHints 应为 Liquibase 脚本与 Thymeleaf 模板注册 GraalVM 资源白名单")
    void shouldRegisterLiquibaseAndThymeleafRuntimeHints() {
        RuntimeHints hints = new RuntimeHints();
        new SpLibConfigRuntimeHints().registerHints(hints, getClass().getClassLoader());

        assertThat(RuntimeHintsPredicates.resource().forResource("db/changelog/db.changelog-master.yaml").test(hints))
                .isTrue();
        assertThat(RuntimeHintsPredicates.resource().forResource("templates/projects/list.html").test(hints))
                .isTrue();
    }
}
