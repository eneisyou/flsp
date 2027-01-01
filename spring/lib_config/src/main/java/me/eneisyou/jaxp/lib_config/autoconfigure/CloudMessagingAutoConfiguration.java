package me.eneisyou.jaxp.lib_config.autoconfigure;

// 导入六边形出站事件端口接口：spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/DomainEventPublisher.java
import me.eneisyou.jaxp.lib_common.event.DomainEventPublisher;
// 导入 3 套出站事件适配器与 2 个入站 HTTP Push 公共组件（均位于 spring/lib_config/.../messaging/）
import me.eneisyou.jaxp.lib_config.messaging.AliyunEventBridgeHttpEventPublisher;
import me.eneisyou.jaxp.lib_config.messaging.CloudEventPushDecoder;
import me.eneisyou.jaxp.lib_config.messaging.EventPushGuard;
import me.eneisyou.jaxp.lib_config.messaging.GcpPubSubRestEventPublisher;
import me.eneisyou.jaxp.lib_config.messaging.LocalDomainEventPublisher;
// 导入公共强类型配置属性类：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java
import me.eneisyou.jaxp.lib_config.properties.JaxpConfigProperties;
// 导入 Spring 可选延迟依赖提供者 ObjectProvider（容器中不存在对应 Bean 时允许安全回退默认构造）
import org.springframework.beans.factory.ObjectProvider;
// 导入 Spring Boot 4 自动配置与条件装配注解
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
// 导入 Spring Bean 注册注解
import org.springframework.context.annotation.Bean;
// 导入 Spring Framework 7 同步 HTTP 客户端 RestClient
import org.springframework.web.client.RestClient;
// 导入 Spring Boot 4 默认搭载的 Jackson 3 核心 JSON 映射器（注意包名已从旧版 com.fasterxml 迁至 tools.jackson）
import tools.jackson.databind.json.JsonMapper;

/**
 * 【文件定位】双云 Serverless CloudEvents 事件自动配置类（spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; Spring Boot 4 自动装配层（六边形架构配置驱动适配器装配入口）。
 * - 【作用与原理】
 *   根据单一配置属性 {@code me.eneisyou.jaxp.config.messaging.provider}（云端对应环境变量 {@code MESSAGING_PROVIDER}），
 *   向 Spring 容器互斥注册唯一一个 {@link DomainEventPublisher} 实现 Bean，实现业务代码零改动、仅靠环境变量切换双云：
 *   1. {@code provider=local}（缺省默认）：注册 {@link LocalDomainEventPublisher}（本地零依赖日志或本机 HTTP 直推）；
 *   2. {@code provider=gcp-pubsub}：注册 {@link GcpPubSubRestEventPublisher}（GCP Cloud Run Metadata 免密令牌 + Pub/Sub REST API）；
 *   3. {@code provider=aliyun-eventbridge}：注册 {@link AliyunEventBridgeHttpEventPublisher}（阿里云 FC 3.0 + EventBridge HTTP 事件源 Webhook）。
 *   同时统一注册入站组件 {@link CloudEventPushDecoder}（三类云推送格式解码）与 {@link EventPushGuard}（口令鉴权 + 幂等防重）。
 * - 【多对多关联文件】
 *   - 自动发现清单：spring/lib_config/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
 *   - 读取配置定义：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java（Messaging）
 *   - 云环境变量注入方：infra/gcp/services.tf（MESSAGING_PROVIDER=gcp-pubsub）、infra/aliyun/services.tf（MESSAGING_PROVIDER=aliyun-eventbridge）
 *   - 下游注入消费本类 Bean 的模块：
 *     - spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/{VisitorEventPublisher,VisitorEventPushController}.java
 *     - spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/{VisitorEventPublisher,VisitorEventPushController}.java
 *   - 单元测试验证：spring/lib_config/vmodel/d_put/java/me/eneisyou/jaxp/lib_config/AutoConfigurationTest.java
 */
/*
【调用链路】双云 Serverless CloudEvents 自动装配与入站幂等守卫架构（VS Code 光标置内按 Alt+D / Option+D 预览）
@startuml
skinparam shadowing false
skinparam componentStyle rectangle
package "モジュラーモノリス業務ドメイン (app_{mybatis,jpa} / Visitor)" {
  [VisitorEventPublisher] --> [DomainEventPublisher\n(Port Interface)]
}
package "lib_config · CloudMessagingAutoConfiguration" {
  [DomainEventPublisher\n(Port Interface)] <|.. [LocalDomainEventPublisher\nprovider=local (default)]
  [DomainEventPublisher\n(Port Interface)] <|.. [GcpPubSubRestEventPublisher\nprovider=gcp-pubsub]
  [DomainEventPublisher\n(Port Interface)] <|.. [AliyunEventBridgeHttpEventPublisher\nprovider=aliyun-eventbridge]
}
package "Serverless 入站 HTTP Push (/internal/events/**)" {
  [Cloud Event Push] --> [EventPushGuard\nトークン認証 + eventId 冪等防重]
  [EventPushGuard\nトークン認証 + eventId 冪等防重] --> [CloudEventPushDecoder\nGCP/Aliyun/Local 封筒デコード]
  [CloudEventPushDecoder\nGCP/Aliyun/Local 封筒デコード] --> [VisitorEventPushController]
}
@enduml
*/
// 【注解】@AutoConfiguration（来自 Spring Boot 3/4）：声明为自动配置类，由 AutoConfiguration.imports 发现加载。
@AutoConfiguration
// 【注解】@ConditionalOnClass({RestClient.class, JsonMapper.class})：
//   - 效果：仅当运行类路径同时具备 Spring RestClient 与 Jackson 3 JsonMapper 时才激活，保护不引入 Web/JSON 的纯工具应用不报错。
@ConditionalOnClass({RestClient.class, JsonMapper.class})
// 【注解】@EnableConfigurationProperties(JaxpConfigProperties.class)：激活强类型配置属性类绑定，供下方 5 个 @Bean 方法注入读取。
@EnableConfigurationProperties(JaxpConfigProperties.class)
public class CloudMessagingAutoConfiguration {

    // =========================================================================
    // 【分区】一、三档互斥出站事件适配器（按 me.eneisyou.jaxp.config.messaging.provider 三选一）
    // =========================================================================

    /**
     * 【作用与原理】注册默认本地事件适配器 {@link LocalDomainEventPublisher}（{@code matchIfMissing = true}）：
     * 本地开发、离线单元测试与未配置公有云环境变量时自动生效，确保零云账号依赖即可正常启动和运行测试。
     */
    // 【注解】@Bean：注册名为 localDomainEventPublisher 的 DomainEventPublisher 单例 Bean。
    @Bean
    // 【注解】@ConditionalOnMissingBean(DomainEventPublisher.class)：
    //   - 效果：按接口类型 DomainEventPublisher 检查；若应用或测试已自定义注册了任意 DomainEventPublisher 实现，本默认 Bean 自动退让。
    @ConditionalOnMissingBean(DomainEventPublisher.class)
    // 【注解】@ConditionalOnProperty：当 provider 配置值为 "local" 或完全未配置（matchIfMissing = true）时生效。
    @ConditionalOnProperty(
            prefix = "me.eneisyou.jaxp.config.messaging",
            name = "provider",
            havingValue = LocalDomainEventPublisher.PROVIDER,
            matchIfMissing = true
    )
    public DomainEventPublisher localDomainEventPublisher(
            // 【参数】全局公共强类型配置对象（来自 `spring/lib_config/.../properties/JaxpConfigProperties.java`），提供 `messaging.localTargets` 与 `pushToken`
            JaxpConfigProperties properties,
            // 【参数】Spring 延迟依赖提供者，用于优先复用容器统一装配的 `RestClient.Builder`（测试上下文缺失时安全回退 `RestClient::builder`）
            ObjectProvider<RestClient.Builder> restClientBuilderProvider
    ) {
        // 优先复用 Spring Boot 自动配置好的 RestClient.Builder（继承观测与超时配置）；若轻量测试上下文未注册该 Bean，则安全回退 RestClient::builder
        RestClient client = restClientBuilderProvider.getIfAvailable(RestClient::builder).build();
        // 创建本地适配器实例，传入 messaging 分组配置与 RestClient
        return new LocalDomainEventPublisher(properties.messaging(), client);
    }

    /**
     * 【作用与原理】注册谷歌云 Pub/Sub REST 出站适配器 {@link GcpPubSubRestEventPublisher}：
     * 仅在部署到 GCP Cloud Run 并注入 {@code MESSAGING_PROVIDER=gcp-pubsub}（见 {@code infra/gcp/services.tf}）时生效。
     */
    // 【注解】@Bean：注册名为 gcpPubSubRestEventPublisher 的 DomainEventPublisher 单例 Bean。
    @Bean
    // 【注解】@ConditionalOnMissingBean(DomainEventPublisher.class)：允许业务或测试替换自定义实现。
    @ConditionalOnMissingBean(DomainEventPublisher.class)
    // 【注解】@ConditionalOnProperty：仅当 provider 显式等于 "gcp-pubsub" 时生效（默认 matchIfMissing=false）。
    @ConditionalOnProperty(
            prefix = "me.eneisyou.jaxp.config.messaging",
            name = "provider",
            havingValue = GcpPubSubRestEventPublisher.PROVIDER
    )
    public DomainEventPublisher gcpPubSubRestEventPublisher(
            // 【参数】全局公共强类型配置对象（来自 `JaxpConfigProperties`），提取 `messaging.gcp` 分组（项目 ID、Topic 映射与 Metadata URL）
            JaxpConfigProperties properties,
            // 【参数】Spring `RestClient.Builder` 延迟提供者，用于构造访问 GCP Metadata Server 与 Pub/Sub REST API 的同步 HTTP 客户端
            ObjectProvider<RestClient.Builder> restClientBuilderProvider,
            // 【参数】Jackson 3 `JsonMapper` 延迟提供者，用于序列化 `CloudEventEnvelope` 与解析 OAuth2 令牌 JSON 响应
            ObjectProvider<JsonMapper> jsonMapperProvider
    ) {
        // 获取或新建 RestClient 用于调用 GCP Metadata Server 与 Pub/Sub REST API
        RestClient client = restClientBuilderProvider.getIfAvailable(RestClient::builder).build();
        // 获取或新建 Jackson 3 JsonMapper，用于把 CloudEventEnvelope 序列化为 JSON 再做 Base64 编码，以及解析 Metadata Token 响应
        JsonMapper mapper = jsonMapperProvider.getIfAvailable(() -> JsonMapper.builder().build());
        return new GcpPubSubRestEventPublisher(properties.messaging().gcp(), client, mapper);
    }

    /**
     * 【作用与原理】注册阿里云 EventBridge HTTP 事件源出站适配器 {@link AliyunEventBridgeHttpEventPublisher}：
     * 仅在部署到阿里云 FC 3.0 并注入 {@code MESSAGING_PROVIDER=aliyun-eventbridge}（见 {@code infra/aliyun/services.tf}）时生效。
     */
    // 【注解】@Bean：注册名为 aliyunEventBridgeHttpEventPublisher 的 DomainEventPublisher 单例 Bean。
    @Bean
    // 【注解】@ConditionalOnMissingBean(DomainEventPublisher.class)：允许业务或测试替换自定义实现。
    @ConditionalOnMissingBean(DomainEventPublisher.class)
    // 【注解】@ConditionalOnProperty：仅当 provider 显式等于 "aliyun-eventbridge" 时生效。
    @ConditionalOnProperty(
            prefix = "me.eneisyou.jaxp.config.messaging",
            name = "provider",
            havingValue = AliyunEventBridgeHttpEventPublisher.PROVIDER
    )
    public DomainEventPublisher aliyunEventBridgeHttpEventPublisher(
            // 【参数】全局公共强类型配置对象（来自 `JaxpConfigProperties`），提取 `messaging.aliyun` 分组（EventBridge Webhook 地址映射）
            JaxpConfigProperties properties,
            // 【参数】Spring `RestClient.Builder` 延迟提供者，用于构造向阿里云 EventBridge HTTP 事件源发起 POST 请求的客户端
            ObjectProvider<RestClient.Builder> restClientBuilderProvider
    ) {
        // 获取或新建 RestClient 用于向阿里云 EventBridge HTTP Webhook 发起 POST 请求
        RestClient client = restClientBuilderProvider.getIfAvailable(RestClient::builder).build();
        return new AliyunEventBridgeHttpEventPublisher(properties.messaging().aliyun(), client);
    }

    // =========================================================================
    // 【分区】二、入站 HTTP Push 公共组件（协议解码器与鉴权幂等守卫，三档模式共用）
    // =========================================================================

    /**
     * 【作用与原理】注册多云 HTTP Push 信封统一解码器 {@link CloudEventPushDecoder}，
     * 供 <code>svc_visitor_{mybatis,jpa}/.../event/VisitorEventPushController.java</code> 注入，自动解码 GCP / 阿里云 / 本地三种推送格式。
     */
    // 【注解】@Bean：注册全局单例解码器 Bean。
    @Bean
    // 【注解】@ConditionalOnMissingBean：按返回类型 CloudEventPushDecoder.class 检查，支持下游自定义覆盖。
    @ConditionalOnMissingBean
    public CloudEventPushDecoder cloudEventPushDecoder(
            // 【参数】Jackson 3 `JsonMapper` 延迟提供者，用于解析三类云平台推送 JSON 树并还原标准 `CloudEventEnvelope`
            ObjectProvider<JsonMapper> jsonMapperProvider
    ) {
        // 复用容器内统一配置的 Jackson 3 JsonMapper，轻量单测无容器 Mapper 时自动兜底新建
        JsonMapper mapper = jsonMapperProvider.getIfAvailable(() -> JsonMapper.builder().build());
        return new CloudEventPushDecoder(mapper);
    }

    /**
     * 【作用与原理】注册入站事件鉴权与幂等防重守卫 {@link EventPushGuard}，
     * 供 <code>svc_visitor_{mybatis,jpa}/.../event/VisitorEventPushController.java</code> 注入，执行共享令牌验签与重复 {@code eventId} 去重。
     */
    // 【注解】@Bean：注册全局单例守卫 Bean。
    @Bean
    // 【注解】@ConditionalOnMissingBean：按返回类型 EventPushGuard.class 检查，未来如需换成基于 Redis SETNX 的分布式幂等实现可直接覆盖。
    @ConditionalOnMissingBean
    public EventPushGuard eventPushGuard(
            // 【参数】全局公共强类型配置对象（来自 `JaxpConfigProperties`），提供入站 `/internal/events/**` 验签口令 `messaging.pushToken`
            JaxpConfigProperties properties
    ) {
        return new EventPushGuard(properties.messaging());
    }
}
