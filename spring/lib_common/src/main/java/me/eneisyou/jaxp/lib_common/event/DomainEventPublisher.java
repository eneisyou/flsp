package me.eneisyou.jaxp.lib_common.event;

/**
 * 【文件定位】云厂商中立的领域事件发布端口接口（spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/DomainEventPublisher.java）
 *
 * - 所属层级：后端纯 Java 公共契约库 -&gt; 六边形架构（端口与适配器）出站端口定义（零 Spring 依赖、零云 SDK 依赖）。
 * - 【作用与原理】
 *   将“业务代码需要发出一条异步领域事件”与“底层具体发往本地日志/本机 HTTP、GCP Pub/Sub 还是阿里云 EventBridge”彻底分离：
 *   1. 访客域事件发布器只依赖本接口，代码里不出现任何云厂商类名或环境判断；
 *   2. 3 套具体云适配器全部集中在 {@code lib_config} 模块，按环境变量 {@code MESSAGING_PROVIDER}
 *      （{@code local} / {@code gcp-pubsub} / {@code aliyun-eventbridge}）自动注册唯一生效的实现 Bean；
 *   3. 两个静态模块化单体镜像（{@code jaxp-mybatis} 部署 GCP Cloud Run、{@code jaxp-jpa} 部署阿里云 FC 3.0）
 *      共享同一套业务代码，仅靠云端注入的环境变量即可切换到对应的云消息总线。
 * - 【多对多关联文件】
 *   - 全部适配器实现类（3 个，按配置条件三选一激活）：
 *     1. spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/LocalDomainEventPublisher.java（默认 local）
 *     2. spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/GcpPubSubRestEventPublisher.java（gcp-pubsub）
 *     3. spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/AliyunEventBridgeHttpEventPublisher.java（aliyun-eventbridge）
 *   - 条件自动装配入口：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/CloudMessagingAutoConfiguration.java
 *   - 业务调用方：
 *     - spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPublisher.java
 *     - spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPublisher.java
 */
public interface DomainEventPublisher {

    /**
     * 【作用与原理】发布一条符合 CNCF CloudEvents 1.0 规范的不可变领域事件信封。
     * 【规则级别】《工程规范》 事件通知属于主业务写库之外的异步副链路，实现类必须具备弱依赖容错能力：
     * 当外部消息总线临时抖动或未配置目标地址时，应记录告警日志而不能抛出未捕获异常阻断或回滚已提交的主业务。
     *
     * @param event 不可变 CloudEvents 1.0 事件信封，见 {@link CloudEventEnvelope}
     */
    void publish(CloudEventEnvelope event);

    /**
     * 【作用与原理】返回当前生效的事件适配器标识名称（{@code "local"}、{@code "gcp-pubsub"} 或 {@code "aliyun-eventbridge"}），
     * 供启动排查日志打印、可观测性打标以及 {@code spring/lib_config/.../AutoConfigurationTest.java} 断言验证当前装配的适配器。
     */
    String providerName();
}
