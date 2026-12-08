package me.eneisyou.ja_lib_common.event;

/**
 * 【文件定位】云厂商中立的领域事件发布端口接口（ja_lib_common/.../event/DomainEventPublisher.java）
 * <p>
 * - 所属层级：后端纯 Java 公共库 -> 六边形架构「出站端口（Outbound Port）」定义。
 * - 【作用与原理】
 *   本接口把“业务服务想要发出一条领域事件”这个业务意图，与“底层究竟发给本地日志/本机直推、谷歌云 Pub/Sub 还是阿里云 EventBridge”
 *   彻底隔离开：
 *   <ul>
 *     <li>业务服务（如 {@code ResumeJpaService}、{@code VisitorEventPublisher}）只面向本接口编程，代码里完全不出现任何云厂商类名或配置判断；</li>
 *     <li>具体适配器实现全部集中在自动配置库 {@code sp_lib_config/.../messaging/} 中，并通过单一环境变量
 *         {@code MESSAGING_PROVIDER}（{@code local} / {@code gcp-pubsub} / {@code aliyun-eventbridge}）按条件自动切换；</li>
 *     <li>同一个编译好的容器镜像，无需修改代码或重新打包，只需在谷歌云 Cloud Run 与阿里云函数计算 FC 3.0（Custom Container）分别注入不同环境变量即可运行。</li>
 *   </ul>
 * - 【对比学习】为什么在双云 Serverless 场景下推荐「端口与适配器 + {@code @ConditionalOnProperty}」，而不是把两套云 SDK 写死在业务服务里？
 *   因为把云厂商协议收口在公共自动配置库的适配器中，既能保持业务代码零污染、单元测试可轻松替换为内存替身，
 *   又能避免把庞大的第三方云 SDK 扩散到全部业务微服务里拖慢编译与 GraalVM 原生构建。
 * - 【调用链路】
 *   各微服务事件发布器 → 调用 {@link #publish(CloudEventEnvelope)} → Spring 容器按 {@code me.eneisyou.sp-lib-config.messaging.provider}
 *   路由到 {@code LocalDomainEventPublisher}、{@code GcpPubSubRestEventPublisher} 或 {@code AliyunEventBridgeHttpEventPublisher}。
 */
public interface DomainEventPublisher {

    /**
     * 【作用与原理】发布一条标准 CloudEvents 1.0 领域事件。
     * <p>
     * 【规则级别】[工程规范] 事件通知属于主业务写库之外的异步副链路，具体实现应保证弱依赖保护：
     * 当外部事件总线临时抖动或未配置目标地址时，应记录清晰告警日志而非阻断或回滚已经提交的主业务数据。
     *
     * @param event 符合 CNCF CloudEvents 1.0 规范的不可变领域事件信封
     */
    void publish(CloudEventEnvelope event);

    /**
     * 【作用与原理】返回当前激活的消息适配器名称（{@code "local"}、{@code "gcp-pubsub"} 或 {@code "aliyun-eventbridge"}），
     * 方便启动日志排查、监控打标以及自动配置单元测试断言。
     */
    String providerName();
}
