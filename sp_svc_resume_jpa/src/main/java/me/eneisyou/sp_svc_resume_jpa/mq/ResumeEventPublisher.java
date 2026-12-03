package me.eneisyou.sp_svc_resume_jpa.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 【L1 文件定位】简历变更 RabbitMQ 事件发布器（支持本地无 MQ 与 Serverless 环境优雅降级）
 * <p>
 * - 核心职责：每当本服务完成个人档案更新、项目作品增改删或技能条目增改删后，负责向 RabbitMQ 的 Topic 交换机发送路由键为
 *   {@code resume.updated} 的通知消息，告知下游 AI 数字分身服务（{@code sp_svc_twin}）及时刷新它的本地简历知识缓存。
 * - 为什么不直接注入 {@code RabbitTemplate}，而是注入 {@code ObjectProvider<RabbitTemplate>}？
 *   因为在某些精简云原生部署或隔离的单元测试场景下，RabbitMQ 自动配置可能未开启，容器里根本不存在 {@code RabbitTemplate} 实例；
 *   使用 {@link ObjectProvider} 延迟按需获取，可以实现「配了 RabbitMQ 就正常发消息，没配就打印日志优雅跳过」，彻底避免服务启动失败。
 * - 上下游引用：由 {@code ResumeJpaService} 的全部写操作方法调用；由 {@code application.yaml} 中的 {@code me.eneisyou.mq.enabled} 控制开关。
 */
// 【注解】@Slf4j：由 Lombok 在编译期自动为本类生成一个私有的 SLF4J 日志对象 log，方便记录事件广播成功、降级跳过以及网络发送失败告警，省去手写 LoggerFactory 样板代码。
@Slf4j
// 【注解】@Component：将本消息发送适配器注册为 Spring 单例组件，供 ResumeJpaService 通过构造器注入并在写库成功后发起异步事件广播。
@Component
public class ResumeEventPublisher {

    // =========================================================================
    // 【L2 弹性消息发送依赖与外部化配置参数】
    // =========================================================================

    // 按需获取 RabbitTemplate 的延迟提供器，容器里没有该组件时调用 getIfAvailable() 只会返回 null 而不会报错
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    // 是否开启 RabbitMQ 事件广播的总开关，默认关闭以便本地零外部中间件启动
    private final boolean mqEnabled;
    // 发送简历变更事件的目标 RabbitMQ Topic 交换机名称，需要与消费端保持一致
    private final String exchange;

    public ResumeEventPublisher(
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
            // 【注解】@Value：从 application.yaml 或系统环境变量读取 me.eneisyou.mq.enabled 配置项，如果未显式设置则默认取值 false，让服务在没有 RabbitMQ 的 Serverless 环境也能顺畅运行。
            @Value("${me.eneisyou.mq.enabled:false}") boolean mqEnabled,
            // 【注解】@Value：从外部配置读取广播使用的 RabbitMQ Topic 交换机名称，未配置时默认使用组织统一事件交换机 me.eneisyou.events.exchange。
            @Value("${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}") String exchange
    ) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.mqEnabled = mqEnabled;
        this.exchange = exchange;
    }

    // =========================================================================
    // 【L2 简历变更广播入口（弱依赖保护：MQ 故障绝不拖垮已成功落库的业务写操作）】
    // =========================================================================

    /**
     * 【作用】向外广播一条简历数据已变更的事件消息；该方法遵循微服务「弱依赖隔离」原则，
     *         即使 RabbitMQ 临时网络闪断或未启动，也只会记录一条警告日志，绝对不会抛出异常去回滚已经成功保存的简历修改。
     */
    public void publishResumeUpdated(String reason) {
        // 第一步：如果当前环境关闭了 MQ 开关，直接记录调试日志并结束，不触发任何网络连接
        if (!mqEnabled) {
            log.debug("[ResumeJpaEvent] MQ 广播开关未启用，当前以零依赖降级模式跳过通知 reason={}", reason);
            return;
        }
        // 第二步：从 Spring 容器按需尝试取出 RabbitTemplate，不存在时仅打印告警日志并安全返回
        RabbitTemplate template = rabbitTemplateProvider.getIfAvailable();
        if (template == null) {
            log.warn("[ResumeJpaEvent] 容器中未找到 RabbitTemplate，跳过本次事件广播 reason={}", reason);
            return;
        }
        try {
            // 第三步：向统一 Topic 交换机发送路由键为 resume.updated 的变更原因字符串，下游监听者收到后会刷新缓存
            template.convertAndSend(exchange, "resume.updated", reason);
            log.info("[ResumeJpaEvent] 已向 RabbitMQ 广播简历变更通知 routingKey=resume.updated reason={}", reason);
        } catch (Exception ex) {
            // 第四步：捕获消息中间件超时或断网异常并降级告警，确保前端用户的简历保存操作照常成功返回
            log.warn("[ResumeJpaEvent] 广播简历变更事件失败但已自动忽略，不影响主业务落库 reason={} err={}", reason, ex.getMessage());
        }
    }
}
