package me.eneisyou.sp_lib_config;

// 导入 JDK 标准库内置轻量 HTTP 服务器，用于在单元测试中零外部依赖模拟本地回调端点、阿里云 EventBridge 与 GCP Metadata/Pub/Sub
import com.sun.net.httpserver.HttpServer;
// 导入纯 Java 公共契约库中的事件信封、发布端口、异常与统一响应模型
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import me.eneisyou.ja_lib_common.event.DomainEventPublisher;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import me.eneisyou.ja_lib_common.model.ApiResponse;
// 导入本模块全部待测生产类（AOT、切面、4 个自动配置、5 个消息组件、属性类与全局异常处理器）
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
// 导入 JUnit 5 测试注解
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
// 导入 Spring AOT 运行时提示与断言谓词工具
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
// 导入 Spring Boot 轻量级自动配置测试运行器（不启动内嵌 Tomcat，毫秒级验证条件装配）
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
// 导入 Spring Web / Mock HTTP / Security 测试类型
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
// 导入 Jackson 3 树模型与映射器
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// 导入网络、编码与并发原子引用辅助类（用于跨线程捕获本地模拟 HttpServer 收到的请求头与请求体）
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

// 静态导入 AssertJ 流式断言入口
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// 【文件定位】Spring Boot 4 公共自动配置与双云事件组件专项测试（sp_lib_config/src/test/java/me/eneisyou/sp_lib_config/AutoConfigurationTest.java）
///
/// - 所属层级：测试金字塔第二层 —— 轻量级容器条件装配测试 + 本地 HttpServer 协议闭环测试（零 Tomcat、零 Docker，毫秒级运行）。
/// - 【作用与原理】
///   全量验证 `sp_lib_config` 模块内全部 4 个 `@AutoConfiguration` 自动配置类及核心组件：
///   1. [AuditAopAutoConfiguration]：默认装配 [AuditAspect]，设置 `audit.enabled=false` 时不装配；
///   2. [WebCommonAutoConfiguration]：Servlet 环境下自动注册 [GlobalExceptionHandler] 与 CORS 配置；
///   3. [MonolithApiSecurityAutoConfiguration]：默认关闭，仅当 `monolith-security.enabled=true` 时注册 `@Order(1)` 安全过滤链；
///   4. [CloudMessagingAutoConfiguration]：按 `provider` 在 `local` / `gcp-pubsub` / `aliyun-eventbridge` 间精准切换适配器，
///      并验证 `SPRING_APPLICATION_JSON` 带点号键绑定；
///   5. [CloudEventPushDecoder]、[EventPushGuard]、三套出站发布器、[GlobalExceptionHandler] 状态码映射与 [SpLibConfigRuntimeHints] 白名单。
/// - 【执行入口】`./gradlew :sp_lib_config:test --no-daemon` 与 `.github/workflows/put.yaml`。
class AutoConfigurationTest {

    // =========================================================================
    // 【分区】一、Spring Boot 官方轻量容器测试运行器（ApplicationContextRunner）
    // =========================================================================

    // 作用：非 Web 轻量上下文运行器，专门加载 AuditAopAutoConfiguration，验证审计切面不依赖 Web 容器也能独立工作。
    private final ApplicationContextRunner auditContextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AuditAopAutoConfiguration.class));

    // 作用：模拟 Servlet Web 上下文的轻量运行器（满足 @ConditionalOnWebApplication(SERVLET)），专门验证 WebCommonAutoConfiguration。
    private final WebApplicationContextRunner webContextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(WebCommonAutoConfiguration.class));

    // 作用：同时加载 MVC + Security 最小测试配置与两个自动配置类，专门验证 MonolithApiSecurityAutoConfiguration 的默认关闭与开启装配。
    private final WebApplicationContextRunner monolithSecurityContextRunner = new WebApplicationContextRunner()
            .withUserConfiguration(TestWebSecurityConfig.class)
            .withConfiguration(AutoConfigurations.of(
                    WebCommonAutoConfiguration.class,
                    MonolithApiSecurityAutoConfiguration.class
            ));

    // 作用：非 Web 轻量上下文运行器，专门验证 CloudMessagingAutoConfiguration 按 provider 属性三选一装配。
    private final ApplicationContextRunner messagingContextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(CloudMessagingAutoConfiguration.class));

    // 作用：为 monolithSecurityContextRunner 提供最小的 Spring MVC 与 Spring Security 基础设施 Bean（如 HttpSecurity 与 HandlerMappingIntrospector），
    //   避免因轻量测试未加载全量 Spring Boot 自动配置而缺少 CORS / HttpSecurity 依赖。
    // 【注解】@Configuration：声明内部静态配置类，仅被上方 withUserConfiguration(...) 显式加载。
    @Configuration
    // 【注解】@EnableWebMvc：在轻量上下文中启用 Spring MVC 基础设施，使 WebCommonAutoConfiguration 注册的 CORS 规则能被 HttpSecurity.cors() 找到。
    @EnableWebMvc
    // 【注解】@EnableWebSecurity：在轻量上下文中启用 Spring Security 核心配置，提供 HttpSecurity 原型 Bean 供过滤链方法注入。
    @EnableWebSecurity
    static class TestWebSecurityConfig {
    }

    // =========================================================================
    // 【分区】二、审计切面、Web 公共组件与单体 API 安全链条件装配测试
    // =========================================================================

    // 【注解】@Test（JUnit 5）：标记独立测试用例，验证 AuditAopAutoConfiguration 默认开启与关闭开关。
    @Test
    // 【注解】@DisplayName（JUnit 5）：说明测试目标。
    @DisplayName("默认应自动装配 AuditAspect，且可通过 me.eneisyou.sp-lib-config.audit.enabled=false 关闭")
    void shouldConditionallyRegisterAuditAspect() {
        // 默认未传属性（matchIfMissing=true）：容器内应精确存在 1 个 AuditAspect Bean
        auditContextRunner.run(ctx -> assertThat(ctx).hasSingleBean(AuditAspect.class));

        // 显式关闭开关：容器内不应存在 AuditAspect Bean
        auditContextRunner
                .withPropertyValues("me.eneisyou.sp-lib-config.audit.enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(AuditAspect.class));
    }

    // 【注解】@Test（JUnit 5）：验证 Servlet Web 上下文下自动装配 GlobalExceptionHandler。
    @Test
    @DisplayName("Servlet Web 环境应自动装配 GlobalExceptionHandler")
    void shouldRegisterGlobalExceptionHandlerInWebApp() {
        webContextRunner.run(ctx -> assertThat(ctx).hasSingleBean(GlobalExceptionHandler.class));
    }

    // 【注解】@Test（JUnit 5）：验证单体 API 安全过滤链默认不生效、仅在显式开启后生效。
    @Test
    @DisplayName("MonolithApiSecurityAutoConfiguration 应默认关闭，仅在 enabled=true 时注册 monolithApiSecurityFilterChain")
    void shouldConditionallyRegisterMonolithApiSecurityFilterChain() {
        // 默认未配置 enabled=true：绝不能注册过滤链，避免干扰独立 sp_svc_* 业务库测试
        monolithSecurityContextRunner.run(ctx -> {
            assertThat(ctx).doesNotHaveBean("monolithApiSecurityFilterChain");
            assertThat(ctx).doesNotHaveBean(SecurityFilterChain.class);
        });

        // 显式设为 true（模拟双单体入口 application.yaml）：应注册唯一 monolithApiSecurityFilterChain 且强类型属性绑定为 true
        monolithSecurityContextRunner
                .withPropertyValues("me.eneisyou.sp-lib-config.monolith-security.enabled=true")
                .run(ctx -> {
                    assertThat(ctx).hasBean("monolithApiSecurityFilterChain");
                    assertThat(ctx).hasSingleBean(SecurityFilterChain.class);
                    assertThat(ctx.getBean(SpLibConfigProperties.class).monolithSecurity().enabled()).isTrue();
                });
    }

    // =========================================================================
    // 【分区】三、双云 Serverless 事件适配器切换与 SPRING_APPLICATION_JSON 绑定测试
    // =========================================================================

    // 【注解】@Test（JUnit 5）：验证按 provider 属性精准切换 3 套 DomainEventPublisher 适配器，并同时注册入站解码器与守卫。
    @Test
    @DisplayName("CloudMessagingAutoConfiguration 应按 provider 配置在 local / gcp-pubsub / aliyun-eventbridge 间精准切换")
    void shouldSwitchDomainEventPublisherByProviderProperty() {
        // 1. 缺省配置：自动装配 LocalDomainEventPublisher，同时注册 CloudEventPushDecoder 与 EventPushGuard
        messagingContextRunner.run(ctx -> {
            assertThat(ctx).hasSingleBean(DomainEventPublisher.class);
            assertThat(ctx.getBean(DomainEventPublisher.class)).isInstanceOf(LocalDomainEventPublisher.class);
            assertThat(ctx.getBean(DomainEventPublisher.class).providerName()).isEqualTo("local");
            assertThat(ctx).hasSingleBean(CloudEventPushDecoder.class);
            assertThat(ctx).hasSingleBean(EventPushGuard.class);
        });

        // 2. 切换为 gcp-pubsub：自动装配 GcpPubSubRestEventPublisher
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

        // 3. 切换为 aliyun-eventbridge：自动装配 AliyunEventBridgeHttpEventPublisher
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

    // 【注解】@Test（JUnit 5）：验证通过 SPRING_APPLICATION_JSON（sit.yaml 真容器 E2E 的注入方式）绑定带点号的事件类型 Map 键不会丢失点号。
    @Test
    @DisplayName("SPRING_APPLICATION_JSON 应把带点号的本地直推事件键完整绑定到 localTargets")
    void shouldBindDottedLocalTargetKeysFromSpringApplicationJson() {
        // 构造模拟 sit.yaml 传入的 JSON 嵌套属性字符串（普通环境变量无法安全表达 Map 键里的点号，故使用 SPRING_APPLICATION_JSON）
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
        // 使用 try-with-resources 启动非 Web 最小上下文并在退出代码块时自动关闭释放资源
        try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(CloudMessagingAutoConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties("spring.application.json=" + json, "me.eneisyou.sp-lib-config.messaging.push-token=e2e-token")
                .run()) {
            SpLibConfigProperties props = ctx.getBean(SpLibConfigProperties.class);
            assertThat(props.messaging().provider()).isEqualTo("local");
            assertThat(props.messaging().pushToken()).isEqualTo("e2e-token");
            // 断言带点号的两个完整事件类型键原样落入 localTargets 映射表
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
    // 【分区】四、多云入站信封解码（CloudEventPushDecoder）与鉴权幂等守卫（EventPushGuard）测试
    // =========================================================================

    // 【注解】@Test（JUnit 5）：验证解码器能无损还原标准 CloudEvents、GCP Pub/Sub Base64 Push、阿里云 EventBridge 嵌套三种格式。
    @Test
    @DisplayName("CloudEventPushDecoder 应统一解码 GCP Pub/Sub Push、阿里云 EventBridge 与标准 CloudEvents")
    void shouldDecodeGcpAliyunAndStandardCloudEvents() {
        CloudEventPushDecoder decoder = new CloudEventPushDecoder(JsonMapper.builder().build());

        // 准备一份标准 CloudEvents 1.0 JSON 作为内层业务事件样本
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

        // 场景 1：直接解码标准 CloudEvents 1.0 JSON
        CloudEventEnvelope fromStandard = decoder.decode(standardJson);
        assertThat(fromStandard.id()).isEqualTo("evt-001");
        assertThat(fromStandard.type()).isEqualTo(CloudEventEnvelope.TYPE_RESUME_UPDATED);
        assertThat(fromStandard.data().get("reason")).isEqualTo("update_project");

        // 场景 2：将标准 JSON 做 Base64 编码装入 GCP Pub/Sub Push 的 message.data 中验证解包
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

        // 场景 3：将标准 JSON 嵌套在阿里云 EventBridge HTTP 事件源外层的 data.body 中验证拆包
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

    // 【注解】@Test（JUnit 5）：验证口令鉴权放行/拒绝（401）以及同一 eventId 重复消费拦截。
    @Test
    @DisplayName("EventPushGuard 应拦截非法推送令牌（401）并阻止重复 eventId 二次消费")
    void shouldEnforceTokenAuthAndIdempotency() {
        // 构造配置了固定口令 "secret-push-token" 的守卫实例
        SpLibConfigProperties.Messaging messaging = new SpLibConfigProperties.Messaging(
                "local",
                "secret-push-token",
                java.util.Map.of(),
                SpLibConfigProperties.GcpPubSub.defaults(),
                SpLibConfigProperties.AliyunEventBridge.defaults()
        );
        EventPushGuard guard = new EventPushGuard(messaging);

        // 分别通过 Header 或 Query 参数传入正确口令，均应放行不抛异常
        guard.verifyToken("secret-push-token", null);
        guard.verifyToken(null, "secret-push-token");

        // 传入错误口令时应抛出 code=401 的 BusinessException
        assertThatThrownBy(() -> guard.verifyToken("wrong-token", null))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(401);

        // 同一 eventId 首次获取消费权返回 true，第二次重复到达返回 false，新 eventId 再次返回 true
        assertThat(guard.tryAcquireIdempotency("evt-dup-1")).isTrue();
        assertThat(guard.tryAcquireIdempotency("evt-dup-1")).isFalse();
        assertThat(guard.tryAcquireIdempotency("evt-dup-2")).isTrue();
    }

    // =========================================================================
    // 【分区】五、三套出站事件发布器的本地 HttpServer 真实 HTTP 闭环与安全降级测试
    // =========================================================================

    // 【注解】@Test（JUnit 5）：验证 LocalDomainEventPublisher 的日志模式、真实 HTTP 直推（含 X-Event-Token）与目标不可达降级。
    @Test
    @DisplayName("LocalDomainEventPublisher 应支持零依赖日志模式与携带 X-Event-Token 的本地 HTTP 直推")
    void shouldPublishViaLocalLogAndDirectHttpPush() throws IOException {
        CloudEventEnvelope event = CloudEventEnvelope.of(
                "/sp-svc-resume-jpa",
                CloudEventEnvelope.TYPE_RESUME_UPDATED,
                "update_project",
                "trace-local-1",
                Map.of("reason", "update_project")
        );

        // 场景 1：未配置 localTargets，走零依赖日志模式应直接成功返回
        LocalDomainEventPublisher logOnly = new LocalDomainEventPublisher(
                SpLibConfigProperties.Messaging.defaults(),
                RestClient.builder().build()
        );
        logOnly.publish(event);

        // 场景 2：用 JDK 内置 HttpServer 在随机空闲端口（0）起一个临时接收端，验证真实 HTTP POST 报文与 X-Event-Token 头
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

            // 断言服务端收到正确的鉴权请求头与完整事件 JSON
            assertThat(receivedToken.get()).isEqualTo("local-secret-token");
            assertThat(receivedBody.get()).contains(event.id()).contains("update_project");
        } finally {
            // 无论断言成功或失败都确保立即关闭临时模拟服务器释放端口
            server.stop(0);
        }

        // 场景 3：指向不可达端口，验证适配器内部吞掉网络异常并降级告警，不阻断调用方
        SpLibConfigProperties.Messaging broken = new SpLibConfigProperties.Messaging(
                "local",
                "",
                Map.of(CloudEventEnvelope.TYPE_RESUME_UPDATED, "http://127.0.0.1:1/unreachable"),
                SpLibConfigProperties.GcpPubSub.defaults(),
                SpLibConfigProperties.AliyunEventBridge.defaults()
        );
        new LocalDomainEventPublisher(broken, RestClient.builder().build()).publish(event);
    }

    // 【注解】@Test（JUnit 5）：验证 AliyunEventBridgeHttpEventPublisher 空地址安全跳过与带 ?token= 的真实 POST 投递。
    @Test
    @DisplayName("AliyunEventBridgeHttpEventPublisher 应向自定义 HTTP 事件源 Webhook 发送 CloudEvents JSON")
    void shouldPublishViaAliyunEventBridgeWebhook() throws IOException {
        CloudEventEnvelope event = CloudEventEnvelope.of(
                "/sp-svc-visitor-jpa",
                CloudEventEnvelope.TYPE_VISITOR_INVITE_CREATED,
                "42",
                "trace-ali-1",
                Map.of("messageId", 42)
        );

        // 场景 1：未配置任何 Webhook 地址时安全跳过不报错
        AliyunEventBridgeHttpEventPublisher emptyPublisher = new AliyunEventBridgeHttpEventPublisher(
                SpLibConfigProperties.AliyunEventBridge.defaults(),
                RestClient.builder().build()
        );
        emptyPublisher.publish(event);

        // 场景 2：启动本地模拟 Webhook 端点，验证 URL 中的 ?token=eb-secret 查询参数与 CloudEvents JSON 请求体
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

    // 【注解】@Test（JUnit 5）：验证 GcpPubSubRestEventPublisher 换取 Metadata 令牌、内存缓存命中以及 Base64 发布格式。
    @Test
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

        // 场景 1：未配置 GCP_PROJECT_ID 时安全跳过不报错
        GcpPubSubRestEventPublisher missingProject = new GcpPubSubRestEventPublisher(
                SpLibConfigProperties.GcpPubSub.defaults(),
                RestClient.builder().build(),
                jsonMapper
        );
        missingProject.publish(event);

        // 场景 2：在单个模拟 HttpServer 上同时挂载 /metadata/token 与 /v1/projects/...:publish 两个路由
        AtomicInteger metadataCalls = new AtomicInteger(0);
        AtomicReference<String> metadataFlavor = new AtomicReference<>();
        AtomicReference<String> publishAuth = new AtomicReference<>();
        AtomicReference<String> publishBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        // 模拟 Cloud Run Metadata Server 签发短期 OAuth2 令牌并统计请求次数
        server.createContext("/metadata/token", exchange -> {
            metadataCalls.incrementAndGet();
            metadataFlavor.set(exchange.getRequestHeaders().getFirst("Metadata-Flavor"));
            byte[] resp = "{\"access_token\":\"mock-gcp-bearer\",\"expires_in\":3600}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        // 模拟 GCP Pub/Sub REST :publish 接口，记录收到的 Bearer Token 与 JSON 载荷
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

            // 连续发布 2 次事件，验证第二次直接命中内存 cachedToken，不会重复打 Metadata Server
            publisher.publish(event);
            publisher.publish(event);

            assertThat(metadataCalls.get()).isEqualTo(1);
            assertThat(metadataFlavor.get()).isEqualTo("Google");
            assertThat(publishAuth.get()).isEqualTo("Bearer mock-gcp-bearer");

            // 解码并校验发往 Pub/Sub 的 Base64 负载和 ce-type 属性完全正确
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
    // 【分区】六、GlobalExceptionHandler 状态码映射与 GraalVM AOT RuntimeHints 验证
    // =========================================================================

    // 【注解】@Test（JUnit 5）：验证 GlobalExceptionHandler 覆盖 400/401/403/404/409/429/503/500 全部分支与对外脱敏。
    @Test
    @DisplayName("GlobalExceptionHandler 应精确映射各类业务状态码并对未知异常做 500 脱敏兜底")
    void shouldMapExceptionsToStandardApiResponses() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        // 构造模拟 Servlet 请求并塞入 X-Trace-Id，验证异常响应原样回传追踪号
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/projects");
        request.addHeader("X-Trace-Id", "trace-err-99");

        // 1. 验证全部 7 种业务错误码分别精确映射为对应 HTTP 状态码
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

        // 2. 验证损坏 JSON 解析失败映射为 HTTP 400
        HttpMessageNotReadableException badJson = new HttpMessageNotReadableException(
                "Malformed JSON",
                new MockHttpInputMessage("{".getBytes(StandardCharsets.UTF_8))
        );
        ResponseEntity<ApiResponse<Void>> badJsonResp = handler.handleUnreadableMessage(badJson, request);
        assertThat(badJsonResp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        // 3. 验证未预期系统异常映射为 HTTP 500，且响应正文绝不泄露原始异常中的敏感信息
        ResponseEntity<ApiResponse<Void>> unexpected = handler.handleUnexpectedException(
                new IllegalStateException("internal-db-secret"), request
        );
        assertThat(unexpected.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(unexpected.getBody()).isNotNull();
        assertThat(unexpected.getBody().message()).doesNotContain("internal-db-secret");
    }

    // 【注解】@Test（JUnit 5）：验证 SpLibConfigRuntimeHints 正确匹配 Liquibase 迁移脚本与 Thymeleaf 网页模板路径。
    @Test
    @DisplayName("SpLibConfigRuntimeHints 应为 Liquibase 脚本与 Thymeleaf 模板注册 GraalVM 资源白名单")
    void shouldRegisterLiquibaseAndThymeleafRuntimeHints() {
        RuntimeHints hints = new RuntimeHints();
        // 手动触发注册器写入资源白名单通配符
        new SpLibConfigRuntimeHints().registerHints(hints, getClass().getClassLoader());

        // 断言总清册 YAML 与多级子目录模板均命中白名单，打包 GraalVM 原生镜像时不会被裁剪掉
        assertThat(RuntimeHintsPredicates.resource().forResource("db/changelog/db.changelog-master.yaml").test(hints))
                .isTrue();
        assertThat(RuntimeHintsPredicates.resource().forResource("templates/projects/list.html").test(hints))
                .isTrue();
    }
}
