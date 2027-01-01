// 声明本类所属包路径，位于纯 Spring Data JPA 访客业务模块的业务逻辑（Service）包下
package me.eneisyou.jaxp.svc_visitor_jpa.service;

// 引入公共方法级审计日志注解（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/annotation/AuditLog.java）
import me.eneisyou.jaxp.lib_common.annotation.AuditLog;
// 引入跨模块同进程直调契约接口（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
// 引入公共不可变作品互动统计 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
// 引入公共不可变访客留言 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 引入公共可预期业务异常类（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java）
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
// 引入公共业务错误码枚举（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/ErrorCode.java）
import me.eneisyou.jaxp.lib_common.exception.ErrorCode;
// 引入 Java 25 ScopedValue 追踪上下文工具类（同模块 context/VisitorTraceContext.java）
import me.eneisyou.jaxp.svc_visitor_jpa.context.VisitorTraceContext;
// 引入访客提交留言/邀约请求入参 record（同模块 dto/CreateVisitorMessageRequest.java）
import me.eneisyou.jaxp.svc_visitor_jpa.dto.CreateVisitorMessageRequest;
// 引入作品统计 JPA 实体类（同模块 entity/ProjectStatsEntity.java）
import me.eneisyou.jaxp.svc_visitor_jpa.entity.ProjectStatsEntity;
// 引入访客留言 JPA 实体类（同模块 entity/VisitorMessageEntity.java）
import me.eneisyou.jaxp.svc_visitor_jpa.entity.VisitorMessageEntity;
// 引入进程内留言落库领域事件 record（同模块 event/VisitorMessageSubmittedEvent.java）
import me.eneisyou.jaxp.svc_visitor_jpa.event.VisitorMessageSubmittedEvent;
// 引入独立子事务审计管理器（同模块 manager/VisitorAuditManager.java）
import me.eneisyou.jaxp.svc_visitor_jpa.manager.VisitorAuditManager;
// 引入作品统计 JPA 仓储接口（同模块 repository/ProjectStatsRepository.java）
import me.eneisyou.jaxp.svc_visitor_jpa.repository.ProjectStatsRepository;
// 引入访客留言 JPA 仓储接口（同模块 repository/VisitorMessageRepository.java）
import me.eneisyou.jaxp.svc_visitor_jpa.repository.VisitorMessageRepository;
// 引入 Spring 配置属性注入注解，用于读取每分钟限流上限
import org.springframework.beans.factory.annotation.Value;
// 引入 Spring 容器事件发布器接口
import org.springframework.context.ApplicationEventPublisher;
// 引入 Spring Framework 7 原生并发保护注解（需配合 VisitorResilienceConfig 的 @EnableResilientMethods）
import org.springframework.resilience.annotation.ConcurrencyLimit;
// 引入 Spring 业务层组件注册注解
import org.springframework.stereotype.Service;
// 引入 Spring 声明式数据库事务注解
import org.springframework.transaction.annotation.Transactional;

// 引入 JDK 时间段类型 Duration，定义 1 分钟滑动限流窗口
import java.time.Duration;
// 引入 JDK UTC 时间戳类型 Instant
import java.time.Instant;
// 引入 JDK 双端队列实现类 ArrayDeque，保存单客户端最近 1 分钟历次提交时刻
import java.util.ArrayDeque;
// 引入 JDK 双端队列接口 Deque
import java.util.Deque;
// 引入 JDK List 集合接口
import java.util.List;
// 引入 JDK 区域常量 Locale（统一使用 Locale.ROOT 避免地区性大小写转换差异）
import java.util.Locale;
// 引入 JDK 线程安全并发哈希表 ConcurrentHashMap，维护按 clientKey 分桶的滑动窗口限流状态
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【文件定位】纯 Spring Data JPA 版访客留言、面试邀约与互动统计核心业务服务层
 *            （{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 业务逻辑与事务编排（Service）层。
 * - 【作用与原理】
 *   同时服务于外部 REST 接口（{@code controller/VisitorController.java}）与同进程模块契约
 *   （{@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java}，由
 *   {@code spring/svc_admin_vanilla/.../AdminGatewayService.java} 与 {@code spring/svc_twin_r4j/.../TwinResumeAiTools.java} 直接调用），
 *   在纯 JPA + Hibernate（{@code JpaTransactionManager}）环境下完整演示 4 项事务与并发机制：
 *   1. {@code @Transactional(readOnly = true)}：只读查询通知 Hibernate 跳过脏检查快照分配，降低内存与 CPU 开销；
 *   2. {@code @Transactional(rollbackFor = Exception.class)}：全部写方法遇到任何受检或非受检异常均安全回滚；
 *   3. {@code Propagation.REQUIRES_NEW}：跨 Bean 调用 {@link VisitorAuditManager#recordAudit} 在独立新连接提交审计流水，
 *      即使外层主事务因 429 限流或异常回滚，审计流水仍完好落盘；
 *   4. {@code @TransactionalEventListener(AFTER_COMMIT) + @Async}：提交留言后通过 {@link ApplicationEventPublisher} 发布
 *      {@link VisitorMessageSubmittedEvent}，只有当前 JPA 事务真正提交成功后才由 {@code VisitorEventPublisher} 在虚拟线程异步推送双云 CloudEvent。
 * - 【依赖来源】
 *   - {@link VisitorMessageRepository}、{@link ProjectStatsRepository}：同模块 {@code repository/} 下由 Spring Data JPA 自动代理的 Bean；
 *   - {@link VisitorAuditManager}：同模块 {@code manager/VisitorAuditManager.java}（独立 {@code @Component} Bean，确保跨 Bean 调用触发 {@code REQUIRES_NEW}）；
 *   - {@link ApplicationEventPublisher}：Spring 容器内置事件发布接口；
 *   - {@code maxSubmissionsPerMinute}：通过 {@code @Value} 读取 {@code me.eneisyou.jaxp.visitor.rate-limit-per-minute}（默认 10，测试压低为 3）；
 *   - {@code @AuditLog} 切面：{@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java}
 *     （由 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/AuditAopAutoConfiguration.java} 自动注册）。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java}
 *   业务规则、错误码、限流阈值和事务传播行为完全一致；差异仅在于底层由 {@code JpaRepository} 与 {@code @Modifying} JPQL 驱动。
 */
/*
【调用链路】访客提交事务全景（ScopedValue + REQUIRES_NEW 独立审计 + AFTER_COMMIT 防假消息）
@startuml
skinparam shadowing false
actor Client
participant "VisitorController\n(ScopedValue TRACE_ID)" as Ctrl
participant "VisitorService\n(@Transactional 主Tx A)" as Svc
participant "VisitorAuditManager\n(REQUIRES_NEW 独立子Tx B)" as Audit
participant "VisitorEventPublisher\n(AFTER_COMMIT + @Async)" as Pub
Client -> Ctrl : POST /api/v1/visitor/messages
Ctrl -> Svc : submitMessage(req, clientKey)
activate Svc
alt 1分钟内超限触发 429 限流
  Svc -> Audit : recordAudit("SUBMIT_MESSAGE", "REJECTED_RATE_LIMIT")
  Audit --> Svc : 子Tx B 独立 COMMIT 落库
  Svc --> Ctrl : 抛 BusinessException(429) -> 主Tx A ROLLBACK
  note right of Pub : 主Tx A 回滚 -> AFTER_COMMIT 自动丢弃，绝不发假消息
else 校验与限流通过（正常落库）
  Svc -> Svc : VisitorMessageRepository.save(...)
  Svc -> Audit : recordAudit("SUBMIT_MESSAGE", "ACCEPTED")
  Audit --> Svc : 子Tx B 独立 COMMIT 落库
  Svc -> Pub : publishEvent(VisitorMessageSubmittedEvent)
  Svc --> Ctrl : 主Tx A COMMIT 成功
  Pub -> Pub : 虚拟线程异步发送 CloudEvent
end
deactivate Svc
@enduml
*/
// 【注解】@Service（来自 Spring Framework）：注册为业务逻辑层单例 Bean，由 Spring 动态代理承载 `@Transactional`、`@ConcurrencyLimit` 与 `@AuditLog`，
//   并作为 `VisitorModuleApi` 的唯一实现注入同进程 `svc_admin_vanilla` 与 `svc_twin_r4j`；等效替代为 `@Component`。
@Service
public class VisitorService implements VisitorModuleApi {

    // 滑动时间窗口长度常量：单客户端提交频率统计窗口固定为 1 分钟
    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);

    // 访客留言表 `visitor.t_visitor_message` 的 JPA 仓储代理（同模块 repository/VisitorMessageRepository.java）
    private final VisitorMessageRepository messageRepository;
    // 作品统计表 `visitor.t_project_stats` 的 JPA 仓储代理（同模块 repository/ProjectStatsRepository.java）
    private final ProjectStatsRepository statsRepository;
    // 独立子事务审计管理器（同模块 manager/VisitorAuditManager.java），跨 Bean 调用确保 `REQUIRES_NEW` 代理生效
    private final VisitorAuditManager visitorAuditManager;
    // Spring 内置事件发布器，将 `VisitorMessageSubmittedEvent` 投递给 `VisitorEventPublisher`（`AFTER_COMMIT`）
    private final ApplicationEventPublisher applicationEventPublisher;
    // 单客户端每分钟允许成功提交的最大次数（生产默认 10，单元测试设为 3，真库集成测试设为 2）
    private final int maxSubmissionsPerMinute;

    // 单实例内存滑动窗口限流桶：键为客户端标识 `clientKey`，值为该客户端最近 1 分钟历次成功提交的 UTC 时间戳队列
    // 【规则级别】《架构取舍》 单实例内存实现零外部依赖、支持离线测试；多实例扩容时可平滑替换为 Redis + Lua 滑动窗口脚本
    private final ConcurrentHashMap<String, Deque<Instant>> rateLimitBuckets = new ConcurrentHashMap<>();

    // 显式手写唯一构造器，便于在第 5 个标量参数上直接贴 `@Value` 绑定限流阈值配置项
    public VisitorService(
            // 访客留言 JPA 仓储代理，定义于 `spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/repository/VisitorMessageRepository.java`
            VisitorMessageRepository messageRepository,
            // 作品统计 JPA 仓储代理，定义于 `spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/repository/ProjectStatsRepository.java`
            ProjectStatsRepository statsRepository,
            // 独立子事务审计管理器，定义于 `spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/manager/VisitorAuditManager.java`
            VisitorAuditManager visitorAuditManager,
            // Spring 容器内置事件发布接口，由 `ApplicationContext` 自动注入
            ApplicationEventPublisher applicationEventPublisher,
            // 每分钟单客户端最大提交次数阈值（来源：`application.yml` / `application-test.yml` 或环境变量 `VISITOR_RATE_LIMIT_PER_MINUTE`）
            // 【注解】@Value("${me.eneisyou.jaxp.visitor.rate-limit-per-minute:10}")（来自 Spring Framework）：
            //   从 Spring Environment 读取限流上限，缺省回退默认值 `10`；等效替代为 `@ConfigurationProperties` 配置绑定类。
            @Value("${me.eneisyou.jaxp.visitor.rate-limit-per-minute:10}") int maxSubmissionsPerMinute
    ) {
        this.messageRepository = messageRepository;
        this.statsRepository = statsRepository;
        this.visitorAuditManager = visitorAuditManager;
        this.applicationEventPublisher = applicationEventPublisher;
        this.maxSubmissionsPerMinute = maxSubmissionsPerMinute;
    }

    // =========================================================================
    // 【分区】一、访客留言查询、提交（限流 + REQUIRES_NEW 审计 + AFTER_COMMIT 推送）、审核与删除
    // =========================================================================

    /**
     * 【作用与原理】查询全部已审核通过（{@code approved = true}）的前台公开留言，按创建时间与主键倒序返回。
     *
     * @return 对外只读 {@link VisitorMessageDto} 列表
     */
    // 【注解】@Transactional(readOnly = true)（来自 Spring Transactions）：开启只读事务，通知 Hibernate 跳过脏检查快照创建。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listApprovedMessages() {
        return messageRepository.findAllByApprovedTrueOrderByCreatedAtDescIdDesc()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /**
     * 【作用与原理】查询包含未审核项在内的全量访客留言与面试邀约，供同进程管理后台 {@code svc_admin_vanilla} 审核使用。
     *
     * @return 全量只读 {@link VisitorMessageDto} 列表
     */
    // 【注解】@Override：声明实现 `VisitorModuleApi#listAllMessages()`。
    @Override
    // 【注解】@Transactional(readOnly = true)：开启只读事务读取全量留言。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listAllMessages() {
        return messageRepository.findAllByOrderByCreatedAtDescIdDesc()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /**
     * 【作用与原理】处理访客留言或面试邀约提交的完整写事务，顺序执行 4 步：
     * 1. 滑动窗口防刷检查：超限时先跨 Bean 调用 {@link VisitorAuditManager#recordAudit} 在 {@code REQUIRES_NEW} 独立子事务中提交
     *    {@code REJECTED_RATE_LIMIT} 审计记录，再抛 HTTP 429 {@link BusinessException} 回滚外层主事务；
     * 2. 构造默认待审核（{@code approved = false}）的 {@link VisitorMessageEntity} 并经 {@code messageRepository.save} 入库获取回填主键；
     * 3. 跨 Bean 调用 {@link VisitorAuditManager#recordAudit} 记录脱敏 {@code ACCEPTED} 受理审计流水（绝不含 {@code contact}）；
     * 4. 发布 {@link VisitorMessageSubmittedEvent}，等外层 JPA 事务真正 COMMIT 后再由 {@code VisitorEventPublisher} 在虚拟线程异步推送 CloudEvent。
     *
     * @param req 经过 {@code @Valid} 校验的访客提交请求对象（定义于同模块 {@code dto/CreateVisitorMessageRequest.java}）
     * @param clientKey 请求来源客户端标识（源自 {@code VisitorController#submitMessage} 或数字分身调用方；空白时兜底 {@code "anonymous"}）
     * @return 包含数据库自增主键的只读 {@link VisitorMessageDto}
     */
    // 【注解】@AuditLog（自定义注解，定义于 `lib_common/.../annotation/AuditLog.java`）：由 `spring/lib_config/.../aspect/AuditAspect.java` 环绕记录耗时与结果日志。
    @AuditLog(module = "visitor", action = "提交访客留言或面试邀约")
    // 【注解】@ConcurrencyLimit(20)（来自 Spring Framework 7）：由 `config/VisitorResilienceConfig.java` 的 `@EnableResilientMethods` 激活，
    //   限制最多 20 个虚拟线程同时进入写库逻辑，防止并发写入打满 HikariCP 数据库连接池；等效替代为 Resilience4j `@Bulkhead` 或 `Semaphore(20)`。
    @ConcurrencyLimit(20)
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Transactions）：开启全异常回滚的 JPA 读写事务，防止受检异常漏回滚。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto submitMessage(
            // 访客提交请求体，类型 `CreateVisitorMessageRequest` 定义于 `spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/dto/CreateVisitorMessageRequest.java`
            CreateVisitorMessageRequest req,
            // 请求来源客户端标识（类型为可空 JDK String，用于 1 分钟滑动窗口限流与审计 `client_key`）
            String clientKey
    ) {
        // 客户端标识缺失或空白时归为 `"anonymous"`
        String safeClientKey = (clientKey == null || clientKey.isBlank()) ? "anonymous" : clientKey.trim();
        // 从 Java 25 ScopedValue 作用域直接读取当前请求追踪号（非 Web 作用域回退 `"local-test"`）
        String traceId = VisitorTraceContext.currentTraceId();

        // 1. 滑动窗口防刷检查：超限时先在 REQUIRES_NEW 独立子事务记录拦截审计，再抛 429 回滚外层主事务
        if (!tryAcquireRateLimitSlot(safeClientKey)) {
            visitorAuditManager.recordAudit(
                    "SUBMIT_MESSAGE",
                    "REJECTED_RATE_LIMIT",
                    safeClientKey,
                    traceId,
                    "访客 " + req.visitorName().trim() + " 触发每分钟 " + maxSubmissionsPerMinute + " 次限流拦截，外层主事务将回滚"
            );
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "提交过于频繁，请 1 分钟后再试");
        }

        // 2. 组装 JPA 瞬态实体（强制 `approved = false` 先审后发）并交由 Hibernate 持久化返回带自增 ID 的受管实体
        VisitorMessageEntity entity = new VisitorMessageEntity();
        entity.setVisitorName(req.visitorName().trim());
        entity.setCompany(trimToNull(req.company()));
        entity.setRole(trimToNull(req.role()));
        entity.setContact(trimToNull(req.contact()));
        entity.setMessageType(normalizeMessageType(req.messageType()));
        entity.setContent(req.content().trim());
        entity.setApproved(false);
        entity.setCreatedAt(Instant.now());

        VisitorMessageEntity saved = messageRepository.save(entity);

        // 3. 写入脱敏的正常受理独立子事务审计流水（严禁在 detail 中拼接访客联系方式 contact）
        visitorAuditManager.recordAudit(
                "SUBMIT_MESSAGE",
                "ACCEPTED",
                safeClientKey,
                traceId,
                "访客留言已入库待审核 id=" + saved.getId() + " type=" + saved.getMessageType()
        );

        // 4. 发布进程内领域事件：暂存至当前 JPA 事务真正 COMMIT 成功后，再由 `VisitorEventPublisher` 在虚拟线程异步推送 CloudEvent
        applicationEventPublisher.publishEvent(new VisitorMessageSubmittedEvent(
                saved.getId(),
                saved.getVisitorName(),
                saved.getCompany(),
                saved.getMessageType(),
                saved.getContent(),
                traceId
        ));
        return toMessageDto(saved);
    }

    /**
     * 【作用与原理】进程内模块契约适配方法：实现 {@link VisitorModuleApi#submitMessage(SubmitVisitorMessageCommand, String)}，
     * 供同进程 AI 数字分身 {@code spring/svc_twin_r4j/.../ai/TwinResumeAiTools.java} 直接代发面试邀约，
     * 完整复用滑动窗口限流、{@code REQUIRES_NEW} 独立审计与 {@code AFTER_COMMIT} 双云异步事件通知闭环。
     *
     * @param command 跨模块提交留言/邀约命令（定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java}）
     * @param clientKey 调用方来源标识（如 {@code "twin-ai-tool"} 或会话 ID）
     * @return 落库后的只读 {@link VisitorMessageDto}
     */
    // 【注解】@Override：声明实现 `VisitorModuleApi` 跨模块写契约。
    @Override
    // 【注解】@AuditLog：区分记录进程内模块契约调用来源的审计日志。
    @AuditLog(module = "visitor", action = "提交访客留言或面试邀约（进程内模块契约）")
    // 【注解】@ConcurrencyLimit(20)：与 HTTP 入口共享同类高并发写保护上限。
    @ConcurrencyLimit(20)
    // 【注解】@Transactional(rollbackFor = Exception.class)：保证契约入口调用受全异常回滚事务保护。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto submitMessage(
            // 跨模块留言/邀约命令，类型 `VisitorModuleApi.SubmitVisitorMessageCommand` 定义于 `spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java`，
            // 由 `spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/ai/TwinResumeAiTools.java` 构造传入
            SubmitVisitorMessageCommand command,
            // 调用方客户端来源标识（类型为 JDK String，用于滑动窗口限流分桶与审计留痕）
            String clientKey
    ) {
        return submitMessage(new CreateVisitorMessageRequest(
                command.visitorName(),
                command.company(),
                command.role(),
                command.contact(),
                command.messageType(),
                command.content()
        ), clientKey);
    }

    /**
     * 【作用与原理】管理员审核通过指定留言：先按主键查出受管实体（不存在抛 404），修改 {@code approved = true} 后交由 {@code save()} 持久化。
     *
     * @param id 待审核通过的留言主键 ID（对应列 {@code visitor.t_visitor_message.id}，源自 {@code VisitorController#approveMessage} 或 {@code AdminGatewayService}）
     * @return 已审核状态的只读 {@link VisitorMessageDto}
     */
    // 【注解】@Override：声明实现 `VisitorModuleApi#approveMessage(Long)`。
    @Override
    // 【注解】@AuditLog：记录管理员审核通过的操作日志与耗时。
    @AuditLog(module = "visitor", action = "审核通过访客留言")
    // 【注解】@Transactional(rollbackFor = Exception.class)：将查询、改状态与保存包在同一读写事务内。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto approveMessage(
            // 待审核留言主键 ID（对应列 `visitor.t_visitor_message.id`，类型为 JDK Long，源自 `VisitorController.java` 或 `spring/svc_admin_vanilla/.../AdminGatewayService.java`）
            Long id
    ) {
        VisitorMessageEntity entity = messageRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id));
        entity.setApproved(true);
        return toMessageDto(messageRepository.save(entity));
    }

    /**
     * 【作用与原理】管理员按主键删除指定留言：先用 {@code existsById} 确认存在（避免 JPA 对不存在主键静默成功），不存在抛 404。
     *
     * @param id 待删除留言的主键 ID（对应列 {@code visitor.t_visitor_message.id}，源自 {@code VisitorController#deleteMessage} 或 {@code AdminGatewayService}）
     */
    // 【注解】@Override：声明实现 `VisitorModuleApi#deleteMessage(Long)`。
    @Override
    // 【注解】@AuditLog：记录不可逆删除操作的结构化审计日志。
    @AuditLog(module = "visitor", action = "删除访客留言")
    // 【注解】@Transactional(rollbackFor = Exception.class)：保护存在性校验与删除原子执行。
    @Transactional(rollbackFor = Exception.class)
    public void deleteMessage(
            // 待删除留言主键 ID（对应列 `visitor.t_visitor_message.id`，类型为 JDK Long，源自 `VisitorController.java` 或 `spring/svc_admin_vanilla/.../AdminGatewayService.java`）
            Long id
    ) {
        if (!messageRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id);
        }
        messageRepository.deleteById(id);
    }

    // =========================================================================
    // 【分区】二、作品点赞与浏览统计（榜单查询、原子 JPQL 递增与首次自动建行）
    // =========================================================================

    /**
     * 【作用与原理】按点赞数降序查询全部作品的互动统计榜单，并转为对外只读 DTO 列表。
     *
     * @return 按热度降序排列的 {@link ProjectLikeStatsDto} 列表
     */
    // 【注解】@Override：声明实现 `VisitorModuleApi#listProjectStats()`。
    @Override
    // 【注解】@Transactional(readOnly = true)：只读事务查询统计榜单，减少 Hibernate 快照内存开销。
    @Transactional(readOnly = true)
    public List<ProjectLikeStatsDto> listProjectStats() {
        return statsRepository.findAllByOrderByLikeCountDescProjectSlugAsc()
                .stream()
                .map(this::toStatsDto)
                .toList();
    }

    /**
     * 【作用与原理】为指定作品原子增加一次点赞数：先调用 {@link ProjectStatsRepository#incrementLikeCountAtomically}
     * 在数据库行锁内执行 {@code like_count = like_count + 1}（防高并发丢赞）；若受影响行数为 {@code 0}（新作品首次点赞）则插入首行统计记录。
     *
     * @param slug 项目唯一短标识（对应列 {@code visitor.t_project_stats.project_slug}，源自 {@code VisitorController#likeProject}）
     * @return 包含最新点赞数与浏览数的只读 {@link ProjectLikeStatsDto}
     */
    // 【注解】@AuditLog：记录项目点赞操作耗时与结果。
    @AuditLog(module = "visitor", action = "项目点赞加一")
    // 【注解】@Transactional(rollbackFor = Exception.class)：既提供事务保护，也满足 Spring Data JPA `@Modifying` 必须在活跃事务内执行的硬性要求。
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementLike(
            // 作品唯一短标识（对应列 `visitor.t_project_stats.project_slug`，类型为 JDK String，源自 `VisitorController#likeProject` 或测试）
            String slug
    ) {
        String normalized = normalizeSlug(slug);
        Instant now = Instant.now();

        // 优先走数据库级原子 UPDATE；因仓储方法配置了 `clearAutomatically = true`，下方重查必读到加 1 后的最新计数
        int updated = statsRepository.incrementLikeCountAtomically(normalized, now);
        if (updated == 0) {
            ProjectStatsEntity created = new ProjectStatsEntity();
            created.setProjectSlug(normalized);
            created.setLikeCount(1L);
            created.setViewCount(0L);
            created.setUpdatedAt(now);
            return toStatsDto(statsRepository.saveAndFlush(created));
        }

        ProjectStatsEntity refreshed = statsRepository.findByProjectSlug(normalized)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目统计记录不存在 slug=" + normalized));
        return toStatsDto(refreshed);
    }

    /**
     * 【作用与原理】为指定作品原子增加一次浏览量：同样先走数据库原子 {@code view_count = view_count + 1}，尚无统计行时自动建行。
     *
     * @param slug 项目唯一短标识（对应列 {@code visitor.t_project_stats.project_slug}，源自 {@code VisitorController#viewProject}）
     * @return 包含最新点赞数与浏览数的只读 {@link ProjectLikeStatsDto}
     */
    // 【注解】@AuditLog：记录作品浏览递增日志。
    @AuditLog(module = "visitor", action = "项目浏览加一")
    // 【注解】@Transactional(rollbackFor = Exception.class)：满足 `@Modifying` 事务要求并保护首次建行。
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementView(
            // 作品唯一短标识（对应列 `visitor.t_project_stats.project_slug`，类型为 JDK String，源自 `VisitorController#viewProject` 或测试）
            String slug
    ) {
        String normalized = normalizeSlug(slug);
        Instant now = Instant.now();

        int updated = statsRepository.incrementViewCountAtomically(normalized, now);
        if (updated == 0) {
            ProjectStatsEntity created = new ProjectStatsEntity();
            created.setProjectSlug(normalized);
            created.setLikeCount(0L);
            created.setViewCount(1L);
            created.setUpdatedAt(now);
            return toStatsDto(statsRepository.saveAndFlush(created));
        }

        ProjectStatsEntity refreshed = statsRepository.findByProjectSlug(normalized)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目统计记录不存在 slug=" + normalized));
        return toStatsDto(refreshed);
    }

    // =========================================================================
    // 【分区】三、私有辅助方法（参数规整、1 分钟滑动窗口限流与实体转 DTO）
    // =========================================================================

    // 将作品标识去空白并按 `Locale.ROOT` 转为小写，避免大小写不同建出重复统计行；空白时抛 HTTP 400
    private String normalizeSlug(
            // 原始路径参数中的作品短标识（可为 null 或含大写字母/空格）
            String slug
    ) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 不能为空");
        }
        return normalized;
    }

    // 基于 1 分钟滑动时间窗口为当前客户端申请一次提交名额：淘汰过期时间戳后，未达上限则记录当前时间并返回 `true`，否则返回 `false`；
    // Java 25（JEP 491）已解决虚拟线程 `synchronized` 钉住载体线程问题，且锁内仅做极快内存队列操作
    private boolean tryAcquireRateLimitSlot(
            // 已规整的非空客户端来源标识（对应 `rateLimitBuckets` 的键）
            String key
    ) {
        Instant now = Instant.now();
        Instant cutoff = now.minus(RATE_WINDOW);
        Deque<Instant> timestamps = rateLimitBuckets.computeIfAbsent(key, _ -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxSubmissionsPerMinute) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    // 规整留言业务类型：未填或纯空白默认归为 `"GUESTBOOK"`，否则去空格并按 `Locale.ROOT` 转为大写
    private String normalizeMessageType(
            // 来自 `CreateVisitorMessageRequest#messageType` 的原始类型文本（可为 null）
            String raw
    ) {
        if (raw == null || raw.isBlank()) {
            return "GUESTBOOK";
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    // 将 `null` 或纯空白字符串统一转换为 `null`，避免可选数据库列存入无意义空格
    private String trimToNull(
            // 待清洗的可选文本字段（如 `company`、`role`、`contact`）
            String value
    ) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    // 将 JPA 留言实体转换为公共跨端只读 DTO（定义于 `lib_common/.../ResumeContracts.java`）
    private VisitorMessageDto toMessageDto(
            // 访客留言 JPA 实体（定义于同模块 `entity/VisitorMessageEntity.java`）
            VisitorMessageEntity entity
    ) {
        return new VisitorMessageDto(
                entity.getId(),
                entity.getVisitorName(),
                entity.getCompany(),
                entity.getRole(),
                entity.getContact(),
                entity.getMessageType(),
                entity.getContent(),
                entity.isApproved(),
                entity.getCreatedAt()
        );
    }

    // 将 JPA 作品统计实体转换为公共跨端只读 DTO
    private ProjectLikeStatsDto toStatsDto(
            // 项目互动统计 JPA 实体（定义于同模块 `entity/ProjectStatsEntity.java`）
            ProjectStatsEntity entity
    ) {
        return new ProjectLikeStatsDto(entity.getProjectSlug(), entity.getLikeCount(), entity.getViewCount());
    }
}
