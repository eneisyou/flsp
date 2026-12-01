package me.eneisyou.sp_svc_resume.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 【L1 文件定位】简历变更 RabbitMQ 事件发布器（兼容云端 Serverless 一键降级）
 * <p>
 * - 职责：每当个人档案、项目作品（JPA）或技能树（MyBatis）发生写操作时，向 Topic 交换机发送
 *   {@code routingKey = "resume.updated"} 广播事件，通知下游 {@code sp_svc_twin} 实时失效本地知识缓存。
 * - 上下游引用：
 *   <ul>
 *     <li>调用方：{@code ResumeService} 全部写操作方法；</li>
 *     <li>订阅方：{@code sp_svc_twin/.../TwinResumeSyncListener}（{@code @RabbitListener} 监听同交换机与路由键）；</li>
 *     <li>配置开关：{@code application.yaml} 中的 {@code me.eneisyou.mq.enabled}（默认 {@code false}）。</li>
 *   </ul>
 */
// 【注解】@Slf4j：Lombok 日志门面注入注解，编译期注入 SLF4J `log` 静态实例，用于记录事件广播成功、降级跳过与发送失败告警。
@Slf4j
// 【注解】@Component：将事件发布器注册为 Spring 单例 Bean，供 ResumeService 在写操作成功后调用广播。
// 【性质】[Spring 分层规范] MQ 基础设施适配器使用 @Component 语义清晰。
@Component
public class ResumeEventPublisher {

    // =========================================================================
    // 【L2 弹性依赖与配置字段（支持无 MQ 环境优雅降级）】
    // =========================================================================

    // 【原理/为什么注入 ObjectProvider<RabbitTemplate> 而不是直接注入 RabbitTemplate？】
    //   在 Serverless 精简部署或某些单元测试切片中，RabbitMQ 自动配置可能未激活导致容器里没有 RabbitTemplate Bean。
    //   直接构造器注入会直接导致启动报 NoSuchBeanDefinitionException；用 Spring 的 ObjectProvider 延迟按需获取，
    //   可实现「有 MQ 就发消息、无 MQ 优雅跳过」的云原生弹性架构！
    // 【性质】[Spring 高级依赖注入最佳实践]
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final boolean mqEnabled;
    private final String exchange;

    public ResumeEventPublisher(
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
            // 【注解】@Value：Spring 外部化配置占位符注入注解，支持 `${配置键:默认值}` 语法；未配置时默认 `false`（关闭 MQ 防止本地无 Docker 或 Serverless 启动失败）。
            // 【性质】[云原生 Serverless 降级规范] 与 application.yaml 中的 `me.eneisyou.mq.enabled` 绑定。
            @Value("${me.eneisyou.mq.enabled:false}") boolean mqEnabled,
            // 【注解】@Value：注入事件广播目标 RabbitMQ Topic 交换机名称（默认 `me.eneisyou.events.exchange`）
            @Value("${me.eneisyou.mq.exchange:me.eneisyou.events.exchange}") String exchange
    ) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.mqEnabled = mqEnabled;
        this.exchange = exchange;
    }

    // =========================================================================
    // 【L2 简历变更事件广播入口（弱依赖降级，不阻断主事务）】
    // =========================================================================

    /**
     * 【作用】广播简历变更通知（弱依赖降级设计：MQ 不可用时仅告警，绝不回滚已成功落库的业务主事务）。
     * 【性质】[微服务解耦最佳实践] 与 {@code sp_svc_visitor} 的 {@code @TransactionalEventListener(AFTER_COMMIT)} 互补教学。
     */
    public void publishResumeUpdated(String reason) {
        // 1) 开关未启用时直接短路跳过（本地开发 / Serverless 缩容至 0 的默认零依赖路径）
        if (!mqEnabled) {
            log.debug("[ResumeEvent] MQ 未开启（Serverless 降级模式），跳过广播 reason={}", reason);
            return;
        }
        // 2) 安全按需获取 RabbitTemplate：若容器中不存在 Bean 返回 null 而非抛异常
        RabbitTemplate template = rabbitTemplateProvider.getIfAvailable();
        if (template == null) {
            log.warn("[ResumeEvent] RabbitTemplate 不可用，跳过广播 reason={}", reason);
            return;
        }
        try {
            // 3) 【联动】发送至 Topic 交换机 + routingKey="resume.updated"，匹配 sp_svc_twin/.../TwinResumeSyncListener 的绑定键
            template.convertAndSend(exchange, "resume.updated", reason);
            log.info("[ResumeEvent] 已广播简历变更事件 routingKey=resume.updated reason={}", reason);
        } catch (Exception ex) {
            // 4) 弱依赖兜底：吞掉 MQ 网络抖动异常仅记告警，保证主库已提交的简历修改不受影响
            log.warn("[ResumeEvent] 广播失败已忽略（不影响主流程） reason={} err={}", reason, ex.getMessage());
        }
    }
}
