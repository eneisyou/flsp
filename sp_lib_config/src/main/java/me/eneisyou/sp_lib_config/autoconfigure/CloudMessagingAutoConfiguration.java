package me.eneisyou.sp_lib_config.autoconfigure;

import me.eneisyou.ja_lib_common.event.DomainEventPublisher;
import me.eneisyou.sp_lib_config.messaging.AliyunEventBridgeHttpEventPublisher;
import me.eneisyou.sp_lib_config.messaging.CloudEventPushDecoder;
import me.eneisyou.sp_lib_config.messaging.EventPushGuard;
import me.eneisyou.sp_lib_config.messaging.GcpPubSubRestEventPublisher;
import me.eneisyou.sp_lib_config.messaging.LocalDomainEventPublisher;
import me.eneisyou.sp_lib_config.properties.SpLibConfigProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * 【文件定位】双云 Serverless CloudEvents 事件自动配置类（sp_lib_config/.../autoconfigure/CloudMessagingAutoConfiguration.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> Spring Boot 4 自动配置层（六边形架构「配置驱动适配器装配中心」）。
 * - 【作用与原理】
 *   根据单一配置开关 {@code me.eneisyou.sp-lib-config.messaging.provider}（对应环境变量 {@code MESSAGING_PROVIDER}），
 *   自动向 Spring 容器注册唯一一个 {@link DomainEventPublisher} 实现，实现<b>同镜像零代码修改切换双云</b>：
 *   <ul>
 *     <li>{@code provider=local}（默认，缺省自动生效）：装配 {@link LocalDomainEventPublisher}（本地零依赖日志或本机 HTTP 直推）；</li>
 *     <li>{@code provider=gcp-pubsub}：装配 {@link GcpPubSubRestEventPublisher}（谷歌云 Cloud Run Metadata Server + Pub/Sub REST API）；</li>
 *     <li>{@code provider=aliyun-eventbridge}：装配 {@link AliyunEventBridgeHttpEventPublisher}（阿里云函数计算 FC 3.0 + EventBridge HTTP 事件源 Webhook）。</li>
 *   </ul>
 *   同时统一注册入站组件 {@link CloudEventPushDecoder}（多云 HTTP Push 信封解码）与 {@link EventPushGuard}（令牌鉴权 + 幂等防重）。
 * - 【调用链路】
 *   <ul>
 *     <li>自动发现入口：{@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}；</li>
 *     <li>读取配置来源：{@link SpLibConfigProperties}（{@code me.eneisyou.sp-lib-config.messaging.*}）；</li>
 *     <li>自动化测试：{@code sp_lib_config/.../AutoConfigurationTest} 验证三档配置切换、双云解码与鉴权幂等。</li>
 *   </ul>
 */
// =============================================================================
// 【调用链路】双云 Serverless CloudEvents 自动装配与入站幂等守卫架构（VS Code 光标置内按 Option+D 预览）
// @startuml
// skinparam shadowing false
// skinparam componentStyle rectangle
// package "業務マイクロサービス (Resume / Visitor / Twin)" {
//   [Business Service] --> [DomainEventPublisher\n(Port Interface)]
// }
// package "sp_lib_config · CloudMessagingAutoConfiguration" {
//   [DomainEventPublisher\n(Port Interface)] <|.. [LocalDomainEventPublisher\nprovider=local (default)]
//   [DomainEventPublisher\n(Port Interface)] <|.. [GcpPubSubRestEventPublisher\nprovider=gcp-pubsub]
//   [DomainEventPublisher\n(Port Interface)] <|.. [AliyunEventBridgeHttpEventPublisher\nprovider=aliyun-eventbridge]
// }
// package "Serverless 入站 HTTP Push (/internal/events/**)" {
//   [Cloud Event Push] --> [EventPushGuard\nトークン認証 + eventId 冪等防重]
//   [EventPushGuard\nトークン認証 + eventId 冪等防重] --> [CloudEventPushDecoder\nGCP/Aliyun/Local 封筒デコード]
//   [CloudEventPushDecoder\nGCP/Aliyun/Local 封筒デコード] --> [Event Push Controller]
// }
// @enduml
// =============================================================================
// 【注解】@AutoConfiguration（来自 Spring Boot 4）：声明本类由 `AutoConfiguration.imports` 自动发现并加载。
@AutoConfiguration
// 【注解】@ConditionalOnClass（来自 Spring Boot）：仅当类路径存在 Spring Web `RestClient` 与 Jackson 3 `JsonMapper` 时激活，保护非 Web 命令行模块安全启动。
@ConditionalOnClass({RestClient.class, JsonMapper.class})
// 【注解】@EnableConfigurationProperties(SpLibConfigProperties.class)（来自 Spring Boot）：主动启用强类型公共配置属性读取。
@EnableConfigurationProperties(SpLibConfigProperties.class)
public class CloudMessagingAutoConfiguration {

    // =========================================================================
    // 【分区】一、三档可配置出站适配器（按 MESSAGING_PROVIDER 条件装配）
    // =========================================================================

    /**
     * 【作用与原理】默认本地适配器（{@code matchIfMissing = true}）：
     * 本地开发、单元测试与未配置公有云环境变量时自动生效，保证零云账号依赖即可启动全部微服务。
     */
    // 【注解】@Bean（来自 Spring Framework）：向容器注册默认本地事件发布器。
    @Bean
    // 【注解】@ConditionalOnMissingBean(DomainEventPublisher.class)（来自 Spring Boot）：允许下游微服务或测试按需用自定义实现覆盖。
    @ConditionalOnMissingBean(DomainEventPublisher.class)
    // 【注解】@ConditionalOnProperty（来自 Spring Boot）：当 `provider` 为 `local` 或未配置时激活。
    @ConditionalOnProperty(
            prefix = "me.eneisyou.sp-lib-config.messaging",
            name = "provider",
            havingValue = LocalDomainEventPublisher.PROVIDER,
            matchIfMissing = true
    )
    public DomainEventPublisher localDomainEventPublisher(
            SpLibConfigProperties properties,
            ObjectProvider<RestClient.Builder> restClientBuilderProvider
    ) {
        RestClient client = restClientBuilderProvider.getIfAvailable(RestClient::builder).build();
        return new LocalDomainEventPublisher(properties.messaging(), client);
    }

    /**
     * 【作用与原理】谷歌云 Pub/Sub REST 适配器：部署到 GCP Cloud Run 并注入 {@code MESSAGING_PROVIDER=gcp-pubsub} 时自动激活。
     */
    // 【注解】@Bean（来自 Spring Framework）：向容器注册谷歌云 Pub/Sub 出站适配器。
    @Bean
    // 【注解】@ConditionalOnMissingBean(DomainEventPublisher.class)（来自 Spring Boot）：存在自定义覆盖 Bean 时自动退让。
    @ConditionalOnMissingBean(DomainEventPublisher.class)
    // 【注解】@ConditionalOnProperty（来自 Spring Boot）：仅在 `provider=gcp-pubsub` 时激活。
    @ConditionalOnProperty(
            prefix = "me.eneisyou.sp-lib-config.messaging",
            name = "provider",
            havingValue = GcpPubSubRestEventPublisher.PROVIDER
    )
    public DomainEventPublisher gcpPubSubRestEventPublisher(
            SpLibConfigProperties properties,
            ObjectProvider<RestClient.Builder> restClientBuilderProvider,
            ObjectProvider<JsonMapper> jsonMapperProvider
    ) {
        RestClient client = restClientBuilderProvider.getIfAvailable(RestClient::builder).build();
        JsonMapper mapper = jsonMapperProvider.getIfAvailable(() -> JsonMapper.builder().build());
        return new GcpPubSubRestEventPublisher(properties.messaging().gcp(), client, mapper);
    }

    /**
     * 【作用与原理】阿里云 EventBridge HTTP 适配器：部署到阿里云函数计算 FC 3.0（Custom Container）并注入 {@code MESSAGING_PROVIDER=aliyun-eventbridge} 时自动激活。
     */
    // 【注解】@Bean（来自 Spring Framework）：向容器注册阿里云 EventBridge 出站适配器。
    @Bean
    // 【注解】@ConditionalOnMissingBean(DomainEventPublisher.class)（来自 Spring Boot）：存在自定义覆盖 Bean 时自动退让。
    @ConditionalOnMissingBean(DomainEventPublisher.class)
    // 【注解】@ConditionalOnProperty（来自 Spring Boot）：仅在 `provider=aliyun-eventbridge` 时激活。
    @ConditionalOnProperty(
            prefix = "me.eneisyou.sp-lib-config.messaging",
            name = "provider",
            havingValue = AliyunEventBridgeHttpEventPublisher.PROVIDER
    )
    public DomainEventPublisher aliyunEventBridgeHttpEventPublisher(
            SpLibConfigProperties properties,
            ObjectProvider<RestClient.Builder> restClientBuilderProvider
    ) {
        RestClient client = restClientBuilderProvider.getIfAvailable(RestClient::builder).build();
        return new AliyunEventBridgeHttpEventPublisher(properties.messaging().aliyun(), client);
    }

    // =========================================================================
    // 【分区】二、入站 HTTP Push 公共组件（多云协议解码器 + 鉴权幂等守卫）
    // =========================================================================

    /**
     * 【作用与原理】注册多云 HTTP Push 信封统一解码器，自动兼容 GCP Pub/Sub Push、阿里云 EventBridge 与本地 CloudEvents。
     */
    // 【注解】@Bean（来自 Spring Framework）：注册全局单例解码器供各服务 `/internal/events/**` 控制器注入。
    @Bean
    // 【注解】@ConditionalOnMissingBean（来自 Spring Boot）：允许下游按需替换定制解码器。
    @ConditionalOnMissingBean
    public CloudEventPushDecoder cloudEventPushDecoder(ObjectProvider<JsonMapper> jsonMapperProvider) {
        JsonMapper mapper = jsonMapperProvider.getIfAvailable(() -> JsonMapper.builder().build());
        return new CloudEventPushDecoder(mapper);
    }

    /**
     * 【作用与原理】注册入站事件鉴权与幂等防重守卫，保护所有 {@code /internal/events/**} 免受伪造请求与重复投递干扰。
     */
    // 【注解】@Bean（来自 Spring Framework）：注册全局单例守卫供各服务 `/internal/events/**` 控制器注入。
    @Bean
    // 【注解】@ConditionalOnMissingBean（来自 Spring Boot）：允许下游替换为基于 Redis 的分布式幂等实现。
    @ConditionalOnMissingBean
    public EventPushGuard eventPushGuard(SpLibConfigProperties properties) {
        return new EventPushGuard(properties.messaging());
    }
}
