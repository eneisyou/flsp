package me.eneisyou.sp_svc_resume_jpa.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 【文件定位】简历变更 RabbitMQ 事件发布器（sp_svc_resume_jpa/.../mq/ResumeEventPublisher.java）
 * <p>
 * - 所属层级：消息队列出站适配器层（MQ Publisher）。
 * - 【作用与原理】
 *   每当个人档案、项目作品或技能条目写入数据库后，向 RabbitMQ 的 Topic 交换机发送路由键为
 *   {@code resume.updated} 的变更通知，让下游 AI 数字分身服务（{@code sp_svc_twin}）及时刷新自己的简历知识缓存；
 *   同时内置弱依赖保护，本地开发或无 RabbitMQ 的 Serverless 环境下可平滑关闭或降级，绝不影响主业务正常保存。
 * - 【调用链路】
 *   {@code ResumeJpaService} 的各个写方法（更新档案、增改删项目、增改删技能）在写库并清缓存后调用 {@link #publishResumeUpdated}
 *   -> 本类检查开关与 {@code RabbitTemplate} -> 发送消息到 RabbitMQ 交换机（或记录日志安全跳过）。
 * - 【避坑提醒】为什么注入 {@code ObjectProvider<RabbitTemplate>} 而不是直接注入 {@code RabbitTemplate}？
 *   在精简 Serverless 部署或部分隔离测试里，RabbitMQ 自动配置可能被禁用，容器里不存在 {@code RabbitTemplate} Bean；
 *   直接注入会因为找不到依赖导致应用启动失败，而 {@link ObjectProvider} 支持运行时按需检查 {@code getIfAvailable()}，
 *   有就发消息、没有就打日志跳过，让服务在无外部中间件时也能顺利启动。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成 `private static final Logger log = LoggerFactory.getLogger(ResumeEventPublisher.class)`，省去手写日志工厂样板代码。
@Slf4j
// 【注解】@Component（来自 Spring Framework）：把本事件发布器注册为 Spring 单例 Bean，供 `ResumeJpaService` 通过构造器注入使用。
@Component
public class ResumeEventPublisher {

    // =========================================================================
    // 【分区】弹性消息依赖与外部化配置参数
    // =========================================================================

    // 【依赖来源】`RabbitTemplate` 定义在 `spring-rabbit` 依赖中，由 Spring Boot 的 `RabbitAutoConfiguration`
    //   在存在 RabbitMQ 配置时自动注册为 Bean；Spring 容器会自动把它包装成 `ObjectProvider<RabbitTemplate>`，
    //   并通过下方唯一构造器注入到这里；如果当前环境没有注册 `RabbitTemplate`，调用 `getIfAvailable()` 会安全返回 `null`。
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    // 【作用与原理】RabbitMQ 广播总开关，默认关闭以便本地无需启动 RabbitMQ 即可运行服务。
    private final boolean mqEnabled;
    // 【作用与原理】简历变更消息发送到的 RabbitMQ Topic 交换机名称，需与下游消费者保持一致。
    private final String exchange;

    /**
     * 【作用与原理】唯一构造器，Spring 容器启动时自动注入 {@code ObjectProvider<RabbitTemplate>}
     * 以及从配置文件/环境变量解析出的开关和交换机名称。
     */
    public ResumeEventPublisher(
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
            // 【注解】@Value（来自 Spring Framework）：读取 `application.yaml` 或环境变量中的 `me.eneisyou.mq.enabled`，未配置时默认取 `false`。
            @Value("${me.eneisyou.mq.enabled:false}") boolean mqEnabled,
            // 【注解】@Value（来自 Spring Framework）：读取目标 Topic 交换机名称，未配置时默认使用 `me.eneisyou.events.exchange`。
            @Value("${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}") String exchange
    ) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.mqEnabled = mqEnabled;
        this.exchange = exchange;
    }

    // =========================================================================
    // 【分区】简历变更广播入口（弱依赖保护：MQ 故障绝不回滚已成功写入的主业务）
    // =========================================================================

    /**
     * 【作用与原理】
     * 向外发送简历数据变更事件；遵循弱依赖隔离原则，就算 RabbitMQ 网络闪断或未启动，
     * 也只记录告警日志而不向上抛出异常，避免把已经成功写入数据库的简历修改给连带回滚。
     */
    public void publishResumeUpdated(String reason) {
        // 第一步：开关关闭时直接记录调试日志返回，不尝试建立任何网络连接
        if (!mqEnabled) {
            log.debug("[ResumeJpaEvent] MQ 广播开关未启用，当前以零依赖降级模式跳过通知 reason={}", reason);
            return;
        }
        // 第二步：按需从 Spring 容器获取 RabbitTemplate，不存在时打警告日志并安全返回
        RabbitTemplate template = rabbitTemplateProvider.getIfAvailable();
        if (template == null) {
            log.warn("[ResumeJpaEvent] 容器中未找到 RabbitTemplate，跳过本次事件广播 reason={}", reason);
            return;
        }
        try {
            // 第三步：向指定 Topic 交换机发送路由键为 resume.updated 的消息体，通知下游刷新缓存
            template.convertAndSend(exchange, "resume.updated", reason);
            log.info("[ResumeJpaEvent] 已向 RabbitMQ 广播简历变更通知 routingKey=resume.updated reason={}", reason);
        } catch (Exception ex) {
            // 第四步：捕获连接超时或网络中断异常并降级告警，确保主业务保存结果照常返回成功
            log.warn("[ResumeJpaEvent] 广播简历变更事件失败但已自动忽略，不影响主业务落库 reason={} err={}", reason, ex.getMessage());
        }
    }
}
