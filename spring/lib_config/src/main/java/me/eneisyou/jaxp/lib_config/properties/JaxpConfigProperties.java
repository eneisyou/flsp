package me.eneisyou.jaxp.lib_config.properties;

// 导入 Spring Boot 强类型外部化配置绑定注解
import org.springframework.boot.context.properties.ConfigurationProperties;

// 导入只读集合包装、保序哈希表、列表与映射接口，用于对配置集合做防御性不可变拷贝
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 【文件定位】公共自动配置强类型属性绑定类（spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; 外部化配置读取与默认值规整层。
 * - 【作用与原理】
 *   把 {@code application.yml} 或云平台环境变量中以 {@code me.eneisyou.jaxp.config} 开头的配置项，
 *   通过 Spring Boot 宽松绑定（Relaxed Binding）一次性映射为不可变 Java 25 {@code record} 树，
 *   替代容易写错字符串键名、缺少分组结构的零散 <code>@Value("${...}")</code>：
 *   1. {@code cors}：{@code /api/**} 跨域来源白名单；
 *   2. {@code audit}：{@code @AuditLog} 切面开关；
 *   3. {@code messaging}：双云 Serverless 异步事件适配器选择（{@code local} / {@code gcp-pubsub} / {@code aliyun-eventbridge}）、入站推送口令与云参数；
 *   4. {@code monolithSecurity}：双模块化单体共享的 {@code @Order(1)} REST API 安全过滤链启用开关（默认 {@code false}）。
 * - 【多对多关联文件】
 *   - 激活本类注册为 Spring Bean 的 3 个自动配置类（均贴有 {@code @EnableConfigurationProperties(JaxpConfigProperties.class)}）：
 *     1. spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/WebCommonAutoConfiguration.java
 *     2. spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java
 *     3. spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java
 *   - 写入本配置项的配置文件与云编排（多对多）：
 *     - spring/app_mybatis/src/main/resources/application.yml 与 spring/app_jpa/src/main/resources/application.yml
 *     - infra/gcp/services.tf 与 infra/aliyun/services.tf（通过环境变量注入 MESSAGING_PROVIDER、EVENT_PUSH_TOKEN 等）
 *   - 读取本属性对象的消费类：
 *     - WebCommonAutoConfiguration（读取 cors）
 *     - CloudMessagingAutoConfiguration、LocalDomainEventPublisher、GcpPubSubRestEventPublisher、AliyunEventBridgeHttpEventPublisher、EventPushGuard（读取 messaging）
 *     - AutoConfigurationTest（断言属性绑定与 SPRING_APPLICATION_JSON 带点号键映射）
 */
// 【注解】@ConfigurationProperties(prefix = "me.eneisyou.jaxp.config")（来自 Spring Boot）：
//   - 效果：告诉 Spring Boot 的配置绑定器收集所有前缀为 `me.eneisyou.jaxp.config` 的配置项（自动兼容 YAML 中划线、Java 驼峰和大写下划线环境变量），
//     通过 record 全参构造器生成不可变配置对象（构造器绑定，不需要写 setter）。
//   - 等效写法：写 `@ConfigurationProperties("me.eneisyou.jaxp.config")` 与写 `prefix = ...` 完全等效（两者互为 @AliasFor 别名）；
//     相比逐字段写 `@Value("${me.eneisyou.jaxp.config.xxx}")`，本注解支持嵌套对象、Map/List 绑定、类型安全和 IDE 提示。
//   - 注意事项：本类没有贴 `@Component`，由上述 3 个自动配置类上的 `@EnableConfigurationProperties` 主动启用注册；
//     且 Spring Boot 强制规定 prefix 只能用小写字母、数字和中划线（kebab-case），不能包含下划线 `_`，否则启动直接报 InvalidConfigurationPropertyNameException。
// 【规则级别】《框架强制》
@ConfigurationProperties(prefix = "me.eneisyou.jaxp.config")
public record JaxpConfigProperties(
        // 对应 me.eneisyou.jaxp.config.cors.* 跨域配置分组
        Cors cors,
        // 对应 me.eneisyou.jaxp.config.audit.* 操作审计开关分组
        Audit audit,
        // 对应 me.eneisyou.jaxp.config.messaging.* 双云异步事件配置分组
        Messaging messaging,
        // 对应 me.eneisyou.jaxp.config.monolith-security.* 单体 API 安全链开关分组
        MonolithSecurity monolithSecurity
) {

    // =========================================================================
    // 【分区】一、顶层紧凑构造器：为未在 YAML 中声明的子分组补齐安全默认值
    // =========================================================================

    /**
     * 【作用与原理】当宿主应用的 {@code application.yml} 完全未配置某些子分组时，Spring Boot 会向对应 record 参数传入 {@code null}；
     * 本紧凑构造器将所有 {@code null} 分组替换为非空默认值，保证下游调用 {@code properties.cors()} / {@code properties.messaging()} 等永远不会抛出 {@code NullPointerException}。
     */
    public JaxpConfigProperties {
        // 默认放行本机 localhost 和 127.0.0.1 任意端口（适配 React/Vite+ 本地开发与预览端口）
        cors = (cors == null) ? new Cors(List.of("http://localhost:*", "http://127.0.0.1:*")) : cors;
        // 默认开启 @AuditLog 审计切面
        audit = (audit == null) ? new Audit(true) : audit;
        // 默认启用零外部依赖的 local 消息模式
        messaging = (messaging == null) ? Messaging.defaults() : messaging;
        // 默认关闭单体 API 安全链，防止干扰 8 个独立 svc_* 业务域模块的测试上下文
        monolithSecurity = (monolithSecurity == null) ? new MonolithSecurity(false) : monolithSecurity;
    }

    // =========================================================================
    // 【分区】二、CORS 跨域、审计开关与单体安全链开关子分组
    // =========================================================================

    /**
     * 【作用与原理】对应 YAML 节点 {@code me.eneisyou.jaxp.config.cors.allowed-origin-patterns}。
     * 【消费方】spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/WebCommonAutoConfiguration.java 中的 jaxpConfigCorsConfigurer()。
     */
    public record Cors(
            // 【参数】允许跨域访问 `/api/**` 的浏览器 Origin 通配白名单列表（为空时紧凑构造器回退为 `http://localhost:*` 与 `http://127.0.0.1:*`）
            List<String> allowedOriginPatterns
    ) {
        // 紧凑构造器：空列表回退为本机任意端口白名单，非空时用 List.copyOf 做不可变防御拷贝
        public Cors {
            allowedOriginPatterns = (allowedOriginPatterns == null || allowedOriginPatterns.isEmpty())
                    ? List.of("http://localhost:*", "http://127.0.0.1:*")
                    : List.copyOf(allowedOriginPatterns);
        }
    }

    /**
     * 【作用与原理】对应 YAML 节点 {@code me.eneisyou.jaxp.config.audit.enabled}，控制 {@link me.eneisyou.jaxp.lib_config.autoconfigure.AuditAopAutoConfiguration} 是否激活。
     */
    public record Audit(
            // 【参数】是否启用 `@AuditLog` 审计切面（默认 `true`，由 `AuditAopAutoConfiguration` 读取）
            boolean enabled
    ) {
    }

    /**
     * 【作用与原理】对应 YAML 节点 {@code me.eneisyou.jaxp.config.monolith-security.enabled}，
     * 控制 {@link me.eneisyou.jaxp.lib_config.autoconfigure.MonolithApiSecurityAutoConfiguration} 是否激活；
     * 仅在 {@code spring/app_mybatis/src/main/resources/application.yml} 与 {@code spring/app_jpa/src/main/resources/application.yml} 中设为 {@code true}。
     */
    public record MonolithSecurity(
            // 【参数】是否启用单体共享的 `@Order(1)` REST API 安全过滤链（默认 `false`，避免干扰独立业务域模块切片测试）
            boolean enabled
    ) {
    }

    // =========================================================================
    // 【分区】三、双云 Serverless 异步事件配置分组（local / gcp-pubsub / aliyun-eventbridge）
    // =========================================================================

    /**
     * 【作用与原理】集中承载 CloudEvents 1.0 事件传输模式、入站推送鉴权口令与三套适配器参数。
     * 【消费方】CloudMessagingAutoConfiguration、LocalDomainEventPublisher、EventPushGuard。
     */
    public record Messaging(
            // 当前生效的出站适配器标识（"local" | "gcp-pubsub" | "aliyun-eventbridge"），生产通常由环境变量 MESSAGING_PROVIDER 绑定
            String provider,
            // 入站 /internal/events/** 端点校验共享口令（生产由 EVENT_PUSH_TOKEN 注入），为空时本地放行
            String pushToken,
            // 本地直推模式下的「事件类型 -> 目标回调 URL」映射表（如 me.eneisyou.visitor.invite.created -> http://localhost:8080/internal/events/visitor-invite）
            Map<String, String> localTargets,
            // GCP Pub/Sub REST 适配器专属参数分组（me.eneisyou.jaxp.config.messaging.gcp.*）
            GcpPubSub gcp,
            // 阿里云 EventBridge Webhook 适配器专属参数分组（me.eneisyou.jaxp.config.messaging.aliyun.*）
            AliyunEventBridge aliyun
    ) {

        /**
         * 【作用与原理】构造全缺省安全的 Messaging 配置（provider="local"、空令牌、空本地转发映射）。
         */
        public static Messaging defaults() {
            return new Messaging("local", "", Map.of(), GcpPubSub.defaults(), AliyunEventBridge.defaults());
        }

        // 紧凑构造器：去除首尾多余空格、为空属性补默认值、对映射做不可变拷贝
        public Messaging {
            provider = (provider == null || provider.isBlank()) ? "local" : provider.trim();
            pushToken = (pushToken == null) ? "" : pushToken.trim();
            localTargets = immutableMap(localTargets);
            gcp = (gcp == null) ? GcpPubSub.defaults() : gcp;
            aliyun = (aliyun == null) ? AliyunEventBridge.defaults() : aliyun;
        }
    }

    /**
     * 【作用与原理】谷歌云 Pub/Sub REST 适配器配置（对应 {@code me.eneisyou.jaxp.config.messaging.gcp.*}）。
     * 【消费方】spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/GcpPubSubRestEventPublisher.java
     * 【环境变量来源】infra/gcp/services.tf 中的 locals.monolith_env（GCP_PROJECT_ID、GCP_PUBSUB_TOPIC_PREFIX、GCP_TOPIC_VISITOR_INVITE）。
     */
    public record GcpPubSub(
            // 谷歌云项目 ID（为空时发布器会安全跳过并打印告警，不阻断主业务）
            String projectId,
            // Topic 自动命名默认前缀（当 topics 映射表未显式配置某事件类型时，拼出 <topicPrefix>-<事件短名>）
            String topicPrefix,
            // Pub/Sub REST API 根地址（默认官方线上地址，自动化测试可指向本地模拟 HTTP 服务器）
            String endpoint,
            // Cloud Run 内置 Metadata Server 令牌换取地址（用于免静态密钥获取短期 OAuth2 Bearer Token）
            String metadataTokenUrl,
            // 可选静态 OAuth2 访问令牌（留空时自动向 metadataTokenUrl 申请并缓存；仅本地手动调试时按需填写）
            String accessToken,
            // 「CloudEvent type -> 显式 GCP Pub/Sub Topic 名」精确映射表
            Map<String, String> topics
    ) {

        // 官方 GCP Pub/Sub REST API 生产根地址常量
        public static final String DEFAULT_ENDPOINT = "https://pubsub.googleapis.com";
        // GCP Cloud Run / GCE 容器内置 Metadata Server 默认服务账号令牌端点常量
        public static final String DEFAULT_METADATA_TOKEN_URL =
                "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token";

        /**
         * 【作用与原理】构造 GCP Pub/Sub 默认配置（空 projectId、前缀 "eneisyou"、官方默认 API 与 Metadata 地址）。
         */
        public static GcpPubSub defaults() {
            return new GcpPubSub("", "eneisyou", DEFAULT_ENDPOINT, DEFAULT_METADATA_TOKEN_URL, "", Map.of());
        }

        // 紧凑构造器：清理空白并去掉 endpoint 末尾可能多写的斜杠 `/`，避免后续拼接 `/v1/projects/...` 时出现双斜杠 `//`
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
     * 【作用与原理】阿里云 EventBridge HTTP 事件源适配器配置（对应 {@code me.eneisyou.jaxp.config.messaging.aliyun.*}）。
     * 【消费方】spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/AliyunEventBridgeHttpEventPublisher.java
     * 【环境变量来源】infra/aliyun/services.tf 中的 locals.monolith_function_env（ALIYUN_EVENTBRIDGE_WEBHOOK_URL 等）。
     */
    public record AliyunEventBridge(
            // 默认自定义 HTTP 事件源 Webhook 地址（推荐同地域 VPC 内网地址，避免公网流量费与延迟）
            String defaultWebhookUrl,
            // 「CloudEvent type -> 专属 Webhook 地址」精确映射表，未命中时回退 defaultWebhookUrl
            Map<String, String> webhookUrls
    ) {

        /**
         * 【作用与原理】构造阿里云 EventBridge 默认空配置。
         */
        public static AliyunEventBridge defaults() {
            return new AliyunEventBridge("", Map.of());
        }

        // 紧凑构造器：修剪默认地址空白并对映射表做不可变防御拷贝
        public AliyunEventBridge {
            defaultWebhookUrl = (defaultWebhookUrl == null) ? "" : defaultWebhookUrl.trim();
            webhookUrls = immutableMap(webhookUrls);
        }
    }

    // =========================================================================
    // 【分区】四、内部辅助静态工具方法
    // =========================================================================

    // 作用：将外部传入的 Map 转为保留插入顺序的不可变只读 Map（空 Map 返回轻量 Map.of()），防止运行期被意外篡改。
    private static Map<String, String> immutableMap(
            // 【参数】Spring Boot 配置绑定传入的原始键值对映射（可能为 `null` 或可变 `Map`），将被安全复制为不可变只读视图
            Map<String, String> source
    ) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }

    // 作用：移除 URL 末尾多余的单个斜杠 `/`，确保后续拼接相对路径时格式稳定。
    private static String trimTrailingSlash(
            // 【参数】待规整的外部基础 URL 字符串（例如 `gcp.endpoint`），若末尾多写 `/` 则裁掉
            String value
    ) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
