// 声明本类所属包路径，位于纯 MyBatis 访客业务模块的业务逻辑（Service）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.service;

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
import me.eneisyou.jaxp.svc_visitor_mybatis.context.VisitorTraceContext;
// 引入访客提交留言/邀约请求入参 record（同模块 dto/CreateVisitorMessageRequest.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.dto.CreateVisitorMessageRequest;
// 引入作品统计持久化实体类（同模块 entity/ProjectStatsEntity.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.entity.ProjectStatsEntity;
// 引入访客留言持久化实体类（同模块 entity/VisitorMessageEntity.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.entity.VisitorMessageEntity;
// 引入进程内留言落库领域事件 record（同模块 event/VisitorMessageSubmittedEvent.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.event.VisitorMessageSubmittedEvent;
// 引入独立子事务审计管理器（同模块 manager/VisitorAuditManager.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.manager.VisitorAuditManager;
// 引入作品统计 MyBatis Mapper 动态代理接口（同模块 mapper/ProjectStatsMapper.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.mapper.ProjectStatsMapper;
// 引入访客留言 MyBatis Mapper 动态代理接口（同模块 mapper/VisitorMessageMapper.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.mapper.VisitorMessageMapper;
// 引入 Spring 配置属性注入注解，用于读取每分钟防刷限流阈值
import org.springframework.beans.factory.annotation.Value;
// 引入 Spring 容器事件发布器接口，将事件交由 AFTER_COMMIT 监听器处理
import org.springframework.context.ApplicationEventPublisher;
// 引入 Spring Framework 7 原生并发限流保护注解（需配合 VisitorResilienceConfig 的 @EnableResilientMethods）
import org.springframework.resilience.annotation.ConcurrencyLimit;
// 引入 Spring 业务层组件注册注解
import org.springframework.stereotype.Service;
// 引入 Spring 声明式数据库事务注解
import org.springframework.transaction.annotation.Transactional;

// 引入 JDK 时间段类型 Duration，定义 1 分钟滑动限流窗口
import java.time.Duration;
// 引入 JDK UTC 时间戳类型 Instant
import java.time.Instant;
// 引入 JDK 双端队列实现类 ArrayDeque，存储单客户端滑动窗口内的历次提交时刻
import java.util.ArrayDeque;
// 引入 JDK 双端队列接口 Deque
import java.util.Deque;
// 引入 JDK List 集合接口
import java.util.List;
// 引入 JDK 区域常量 Locale（统一使用 Locale.ROOT 避免土耳其语等区域大小写转换陷阱）
import java.util.Locale;
// 引入 JDK 线程安全并发哈希表 ConcurrentHashMap，维护按 clientKey 隔离的滑动限流桶
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【文件定位】纯 MyBatis 4.0.1 版访客留言、面试邀约与互动统计核心业务服务层
 *            （{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 业务逻辑与事务编排（Service）层。
 * - 【作用与原理】
 *   同时服务于外部 REST 接口（{@code controller/VisitorController.java}）和同进程模块契约
 *   （{@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java}，由
 *   {@code spring/svc_admin_vendor/.../AdminGatewayService.java} 与 {@code spring/svc_twin_vt/.../TwinResumeAiTools.java} 直接调用），
 *   在完全不含 JPA/Hibernate 的纯 MyBatis + Spring JDBC（{@code DataSourceTransactionManager}）环境下，集中演示 4 项事务与并发机制：
 *   1. {@code @Transactional(readOnly = true)}：全部只读查询方法统一标记只读事务；
 *   2. {@code @Transactional(rollbackFor = Exception.class)}：全部写方法对受检与非受检异常一律回滚；
 *   3. {@code Propagation.REQUIRES_NEW}：跨 Bean 调用 {@link VisitorAuditManager#recordAudit} 在独立新连接提交审计流水，
 *      即使外层主事务因 429 限流或异常回滚，审计证据仍稳妥留存；
 *   4. {@code @TransactionalEventListener(AFTER_COMMIT) + @Async}：提交留言后通过 {@link ApplicationEventPublisher} 发布
 *      {@link VisitorMessageSubmittedEvent}，只有当前 JDBC 事务真正提交成功后才由 {@code VisitorEventPublisher} 在 Java 25 虚拟线程异步推送双云 CloudEvent。
 * - 【依赖来源】
 *   - {@link VisitorMessageMapper}、{@link ProjectStatsMapper}：同模块 {@code mapper/} 下带 {@code @Mapper} 的 MyBatis 动态代理 Bean；
 *   - {@link VisitorAuditManager}：同模块 {@code manager/VisitorAuditManager.java}（独立 {@code @Component} Bean，确保跨 Bean 调用触发 {@code REQUIRES_NEW}）；
 *   - {@link ApplicationEventPublisher}：Spring 容器内置事件发布接口；
 *   - {@code maxSubmissionsPerMinute}：通过 {@code @Value} 读取配置项 {@code me.eneisyou.jaxp.visitor.rate-limit-per-minute}（默认 10，测试压低为 3）；
 *   - {@code @ConcurrencyLimit(20)} 由 {@code config/VisitorResilienceConfig.java} 上的 {@code @EnableResilientMethods} 激活；
 *   - {@code @AuditLog} 由 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java} 拦截。
 * - 【对比学习】
 *   与对照组 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java}
 *   业务规则、错误码、限流策略和事务传播行为完全一致；差别仅在于本类驱动纯 MyBatis 显式 SQL 与 {@code DataSourceTransactionManager}。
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
  Svc -> Svc : VisitorMessageMapper.insert(...)
  Svc -> Audit : recordAudit("SUBMIT_MESSAGE", "ACCEPTED")
  Audit --> Svc : 子Tx B 独立 COMMIT 落库
  Svc -> Pub : publishEvent(VisitorMessageSubmittedEvent)
  Svc --> Ctrl : 主Tx A COMMIT 成功
  Pub -> Pub : 虚拟线程异步发送 CloudEvent
end
deactivate Svc
@enduml
*/
// 【注解】@Service（来自 Spring Framework）：注册为业务逻辑层单例 Bean，由 Spring 动态代理叠加 `@Transactional`、`@ConcurrencyLimit` 与 `@AuditLog` 拦截，
//   并作为 `VisitorModuleApi` 的唯一实现注入同进程 `svc_admin_vendor` 与 `svc_twin_vt`；等效替代为 `@Component`。
@Service
public class VisitorService implements VisitorModuleApi {

    // 滑动时间窗口长度常量：单客户端提交频率统计窗口固定为 1 分钟
    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);

    // 访客留言表 `visitor.t_visitor_message` 的 MyBatis 动态代理接口（同模块 mapper/VisitorMessageMapper.java）
    private final VisitorMessageMapper messageMapper;
    // 作品统计表 `visitor.t_project_stats` 的 MyBatis 动态代理接口（同模块 mapper/ProjectStatsMapper.java）
    private final ProjectStatsMapper statsMapper;
    // 独立子事务审计管理器（同模块 manager/VisitorAuditManager.java），跨 Bean 调用确保 `REQUIRES_NEW` 代理生效
    private final VisitorAuditManager visitorAuditManager;
    // Spring 内置事件发布器，将 `VisitorMessageSubmittedEvent` 投递给 `VisitorEventPublisher`（`AFTER_COMMIT`）
    private final ApplicationEventPublisher applicationEventPublisher;
    // 单客户端每分钟允许成功提交的最大次数（生产默认 10，单元测试在 `application-test.yml` 中设为 3，集成测试设为 2）
    private final int maxSubmissionsPerMinute;

    // 单实例内存滑动窗口限流桶：键为客户端标识 `clientKey`，值为该客户端最近 1 分钟历次成功提交的 UTC 时间戳队列
    // 【规则级别】《架构取舍》 单实例内存实现零外部依赖、支持离线测试；多实例水平扩容时可替换为 Redis + Lua 滑动窗口脚本
    private final ConcurrentHashMap<String, Deque<Instant>> rateLimitBuckets = new ConcurrentHashMap<>();

    // 显式手写唯一构造器（而非 Lombok @RequiredArgsConstructor），因为第 5 个基础类型参数需要直接贴 `@Value` 绑定配置项
    public VisitorService(
            // 访客留言 MyBatis 映射器代理，定义于 `spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/mapper/VisitorMessageMapper.java`
            VisitorMessageMapper messageMapper,
            // 作品统计 MyBatis 映射器代理，定义于 `spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/mapper/ProjectStatsMapper.java`
            ProjectStatsMapper statsMapper,
            // 独立子事务审计管理器，定义于 `spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/manager/VisitorAuditManager.java`
            VisitorAuditManager visitorAuditManager,
            // Spring 容器内置事件发布接口，由 `ApplicationContext` 自动注入
            ApplicationEventPublisher applicationEventPublisher,
            // 每分钟单客户端最大提交次数阈值（来源：`application.yml` / `application-test.yml` 或环境变量 `VISITOR_RATE_LIMIT_PER_MINUTE`）
            // 【注解】@Value("${me.eneisyou.jaxp.visitor.rate-limit-per-minute:10}")（来自 Spring Framework）：
            //   1. 作用与效果：从 Spring Environment 读取 `me.eneisyou.jaxp.visitor.rate-limit-per-minute` 并转为 `int`，未配置时回退默认值 `10`。
            //   2. 等效替代：定义 `@ConfigurationProperties(prefix = "me.eneisyou.jaxp.visitor")` 强类型配置类；仅有一个标量配置项时 `@Value` 更轻便。
            @Value("${me.eneisyou.jaxp.visitor.rate-limit-per-minute:10}") int maxSubmissionsPerMinute
    ) {
        this.messageMapper = messageMapper;
        this.statsMapper = statsMapper;
        this.visitorAuditManager = visitorAuditManager;
        this.applicationEventPublisher = applicationEventPublisher;
        this.maxSubmissionsPerMinute = maxSubmissionsPerMinute;
    }

    // =========================================================================
    // 【分区】一、访客留言查询、提交（限流 + REQUIRES_NEW 审计 + AFTER_COMMIT 推送）、审核与删除
    // =========================================================================

    /**
     * 【作用与原理】查询所有已通过管理员审核（{@code approved = TRUE}）的公开访客留言，按时间与主键倒序返回。
     *
     * @return 对外只读 {@link VisitorMessageDto} 列表
     */
    // 【注解】@Transactional(readOnly = true)（来自 Spring Transactions）：开启只读 JDBC 事务，传递只读优化提示；等效于只读 `TransactionTemplate`。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listApprovedMessages() {
        // 查询已审核留言实体列表并逐条转为对外只读 DTO
        return messageMapper.findAllApprovedOrdered()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /**
     * 【作用与原理】查询包含未审核项在内的全量访客留言与面试邀约，供同进程管理后台 {@code svc_admin_vendor} 审核与清理使用。
     *
     * @return 全量只读 {@link VisitorMessageDto} 列表
     */
    // 【注解】@Override：编译期校验严格实现 `VisitorModuleApi#listAllMessages()` 契约。
    @Override
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务读取全表留言。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listAllMessages() {
        // 查询全量留言实体并转为对外只读 DTO 列表
        return messageMapper.findAllOrdered()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /**
     * 【作用与原理】处理访客提交留言或面试邀约的完整写事务，顺序执行 4 步：
     * 1. 滑动窗口防刷检查：超限时先跨 Bean 调用 {@link VisitorAuditManager#recordAudit} 在 {@code REQUIRES_NEW} 独立子事务中提交
     *    {@code REJECTED_RATE_LIMIT} 审计记录，再抛 HTTP 429 {@link BusinessException} 回滚外层主事务；
     * 2. 组装默认待审核（{@code approved = false}）的 {@link VisitorMessageEntity} 并调用 {@link VisitorMessageMapper#insert} 写入数据库及回填自增主键；
     * 3. 跨 Bean 调用 {@link VisitorAuditManager#recordAudit} 写入脱敏的 {@code ACCEPTED} 受理审计流水（绝不记录 {@code contact}）；
     * 4. 通过 {@link ApplicationEventPublisher} 发布 {@link VisitorMessageSubmittedEvent}，等当前 JDBC 事务成功 COMMIT 后再由
     *    {@code VisitorEventPublisher} 在 Java 25 虚拟线程异步发送双云 CloudEvent。
     *
     * @param req 经过 {@code @Valid} 校验的访客留言/邀约请求对象（定义于同模块 {@code dto/CreateVisitorMessageRequest.java}）
     * @param clientKey 请求来源客户端标识（源自 {@code VisitorController#submitMessage} 解析的 IP，或数字分身传入的调用方标识；空白时兜底 {@code "anonymous"}）
     * @return 包含回填后自增主键的只读 {@link VisitorMessageDto}
     */
    // 【注解】@AuditLog（自定义注解，定义于 `lib_common/.../annotation/AuditLog.java`）：由 `spring/lib_config/.../AuditAspect.java` 环绕记录耗时与结果。
    @AuditLog(module = "visitor", action = "提交访客留言或面试邀约")
    // 【注解】@ConcurrencyLimit(20)（来自 Spring Framework 7）：
    //   1. 作用与效果：由 `config/VisitorResilienceConfig.java` 上的 `@EnableResilientMethods` 激活，限制最多同时 20 个虚拟线程进入本写方法，
    //      防止海量虚拟线程突发写入瞬间耗尽 HikariCP 数据库连接池（尤其本方法内部还嵌套了需额外占 1 条连接的 `REQUIRES_NEW` 子事务）。
    //   2. 等效替代：引入 Resilience4j `@Bulkhead(type = Bulkhead.Type.SEMAPHORE)` 或手工使用 `java.util.concurrent.Semaphore(20)`；
    //      Spring 7 原生注解零第三方依赖且无需额外配置。
    @ConcurrencyLimit(20)
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Transactions）：开启全异常回滚的 JDBC 读写事务；
    //   默认仅对 `RuntimeException` 回滚，显式指定 `Exception.class` 确保受检异常同样安全回滚。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto submitMessage(
            // 访客提交请求体，类型 `CreateVisitorMessageRequest` 定义于 `spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/dto/CreateVisitorMessageRequest.java`
            CreateVisitorMessageRequest req,
            // 请求来源客户端标识（类型为可空 JDK String，用于 1 分钟滑动窗口防刷计数与审计记录 `client_key`）
            String clientKey
    ) {
        // 客户端标识缺失或为空白时归为 `"anonymous"`，防止空键引发 ConcurrentHashMap 空指针异常
        String safeClientKey = (clientKey == null || clientKey.isBlank()) ? "anonymous" : clientKey.trim();
        // 从 Java 25 ScopedValue 作用域直接读取当前请求追踪编号（非 Web 作用域回退为 `"local-test"`）
        String traceId = VisitorTraceContext.currentTraceId();

        // 1. 滑动窗口防刷检查：超限时先通过 REQUIRES_NEW 独立事务落盘拦截审计，再抛 429 回滚外层主事务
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

        // 2. 组装待入库留言实体（强制 `approved = false` 先审后展示，主键留空由 MyBatis 插入后自动回填）
        VisitorMessageEntity entity = VisitorMessageEntity.builder()
                .visitorName(req.visitorName().trim())
                .company(trimToNull(req.company()))
                .role(trimToNull(req.role()))
                .contact(trimToNull(req.contact()))
                .messageType(normalizeMessageType(req.messageType()))
                .content(req.content().trim())
                .approved(false)
                .createdAt(Instant.now())
                .build();

        // 执行 INSERT SQL，并由 `@Options(useGeneratedKeys = true)` 原地把数据库自增主键写入 `entity.id`
        messageMapper.insert(entity);

        // 3. 在独立子事务中记录脱敏受理审计流水（detail 中严禁拼接访客隐私联系方式 contact）
        visitorAuditManager.recordAudit(
                "SUBMIT_MESSAGE",
                "ACCEPTED",
                safeClientKey,
                traceId,
                "访客留言已写入数据库待审核 id=" + entity.getId() + " type=" + entity.getMessageType()
        );

        // 4. 发布进程内领域事件：由 Spring 事务同步管理器暂存至主事务真正 COMMIT 成功后，才交由 `VisitorEventPublisher` 在虚拟线程推送 CloudEvent
        applicationEventPublisher.publishEvent(new VisitorMessageSubmittedEvent(
                entity.getId(),
                entity.getVisitorName(),
                entity.getCompany(),
                entity.getMessageType(),
                entity.getContent(),
                traceId
        ));
        // 返回包含真实自增主键的只读 DTO
        return toMessageDto(entity);
    }

    /**
     * 【作用与原理】进程内模块契约适配方法：实现 {@link VisitorModuleApi#submitMessage(SubmitVisitorMessageCommand, String)}，
     * 供同进程 AI 数字分身 {@code spring/svc_twin_vt/.../ai/TwinResumeAiTools.java} 直接代发面试邀约，
     * 完整复用滑动窗口限流、{@code REQUIRES_NEW} 独立审计与 {@code AFTER_COMMIT} 双云异步事件通知闭环。
     *
     * @param command 跨模块提交访客留言/邀约命令（定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java}）
     * @param clientKey 调用方来源标识（如 {@code "twin-ai-tool"} 或会话 ID，用于滑动窗口限流与审计追踪）
     * @return 落库后的只读 {@link VisitorMessageDto}
     */
    // 【注解】@Override：声明实现 `VisitorModuleApi` 跨模块写契约。
    @Override
    // 【注解】@AuditLog：区分记录“进程内模块契约”调用来源的审计日志。
    @AuditLog(module = "visitor", action = "提交访客留言或面试邀约（进程内模块契约）")
    // 【注解】@ConcurrencyLimit(20)：与 HTTP 入口共享同类高并发写保护上限。
    @ConcurrencyLimit(20)
    // 【注解】@Transactional(rollbackFor = Exception.class)：保证契约入口调用同样具备全异常回滚事务保护。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto submitMessage(
            // 跨模块访客留言/邀约命令，类型 `VisitorModuleApi.SubmitVisitorMessageCommand` 定义于 `spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java`，
            // 由 `spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/ai/TwinResumeAiTools.java` 构造传入
            SubmitVisitorMessageCommand command,
            // 调用方客户端来源标识（类型为 JDK String，用于防刷限流桶分桶与审计流水记录）
            String clientKey
    ) {
        // 转换为本模块请求 record，复用同一套防刷、写库、独立审计和事务后置事件逻辑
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
     * 【作用与原理】管理员审核通过指定留言：先执行单条定向 {@code UPDATE} 将 {@code approved} 置为 {@code TRUE}，
     * 受影响行数为 {@code 0} 时直接抛 404，否则重新查回最新记录并转为只读 DTO 返回。
     *
     * @param id 待审核通过的留言主键 ID（对应列 {@code visitor.t_visitor_message.id}，源自 {@code VisitorController#approveMessage} 或 {@code AdminGatewayService}）
     * @return 已审核状态的最新 {@link VisitorMessageDto}
     */
    // 【注解】@Override：声明实现 `VisitorModuleApi#approveMessage(Long)` 跨模块审核契约。
    @Override
    // 【注解】@AuditLog：记录管理员审核通过的操作耗时与结果。
    @AuditLog(module = "visitor", action = "审核通过访客留言")
    // 【注解】@Transactional(rollbackFor = Exception.class)：将定向更新与回查最新记录包裹在同一读写事务内。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto approveMessage(
            // 待审核留言的主键 ID（对应列 `visitor.t_visitor_message.id`，类型为 JDK Long，源自 `VisitorController.java` 或 `spring/svc_admin_vendor/.../AdminGatewayService.java`）
            Long id
    ) {
        // 执行单列定向 UPDATE，受影响行数为 0 说明主键不存在立即抛 HTTP 404
        int updated = messageMapper.approveById(id);
        if (updated == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id);
        }
        // MyBatis 在 `@Update` 后已自动清空当前会话缓存，此处回查必能读到 `approved = true` 的最新完整行
        VisitorMessageEntity refreshed = messageMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id));
        return toMessageDto(refreshed);
    }

    /**
     * 【作用与原理】按主键直接删除指定留言，凭受影响行数是否为 {@code 0} 判断目标是否存在（比先查再删少一次往返），不存在则抛 HTTP 404。
     *
     * @param id 待删除留言的主键 ID（对应列 {@code visitor.t_visitor_message.id}，源自 {@code VisitorController#deleteMessage} 或 {@code AdminGatewayService}）
     */
    // 【注解】@Override：声明实现 `VisitorModuleApi#deleteMessage(Long)` 跨模块删除契约。
    @Override
    // 【注解】@AuditLog：为不可逆的删除操作留下结构化审计日志。
    @AuditLog(module = "visitor", action = "删除访客留言")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚读写事务保护删除。
    @Transactional(rollbackFor = Exception.class)
    public void deleteMessage(
            // 待删除留言主键 ID（对应列 `visitor.t_visitor_message.id`，类型为 JDK Long，源自 `VisitorController.java` 或 `spring/svc_admin_vendor/.../AdminGatewayService.java`）
            Long id
    ) {
        // 单条 DELETE 并检查受影响行数，为 0 表示目标记录不存在
        int deleted = messageMapper.deleteById(id);
        if (deleted == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id);
        }
    }

    // =========================================================================
    // 【分区】二、项目作品点赞与浏览统计业务（MyBatis 数据库行锁原子 SQL 递增）
    // =========================================================================

    /**
     * 【作用与原理】按点赞数降序查询全部作品的累计点赞与浏览榜单，转换为只读 DTO 列表返回。
     *
     * @return 按热度降序排列的 {@link ProjectLikeStatsDto} 列表
     */
    // 【注解】@Override：声明实现 `VisitorModuleApi#listProjectStats()` 跨模块统计查询契约。
    @Override
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务查询榜单。
    @Transactional(readOnly = true)
    public List<ProjectLikeStatsDto> listProjectStats() {
        // 查询全表有序统计实体并逐条转换为对外只读 DTO
        return statsMapper.findAllOrdered()
                .stream()
                .map(this::toStatsDto)
                .toList();
    }

    /**
     * 【作用与原理】为指定作品原子增加一次点赞：优先调用 {@link ProjectStatsMapper#incrementLikeCountAtomically}
     * 在数据库行锁内执行 {@code like_count = like_count + 1}（杜绝高并发丢赞）；
     * 仅当受影响行数为 {@code 0}（新作品首次点赞）时插入首条初始统计行（{@code likeCount = 1, viewCount = 0}）。
     *
     * @param slug 项目唯一短标识（对应列 {@code visitor.t_project_stats.project_slug}，源自 {@code VisitorController#likeProject}）
     * @return 包含最新点赞数与浏览数的只读 {@link ProjectLikeStatsDto}
     */
    // 【注解】@AuditLog：记录项目点赞操作的耗时与执行状态。
    @AuditLog(module = "visitor", action = "项目点赞加一")
    // 【注解】@Transactional(rollbackFor = Exception.class)：保障原子更新、首次建行与回查最新值在同一事务边界内完成。
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementLike(
            // 作品唯一短标识（对应列 `visitor.t_project_stats.project_slug`，类型为 JDK String，源自 `VisitorController#likeProject` 或测试）
            String slug
    ) {
        // 统一去空白并转为小写，确保 `"JAXP-MONOREPO"` 与 `"jaxp-monorepo"` 命中同一行
        String normalized = normalizeSlug(slug);
        Instant now = Instant.now();

        // 优先执行数据库级原子 UPDATE，高并发下绝不会因“读-改-写”发生丢赞
        int updated = statsMapper.incrementLikeCountAtomically(normalized, now);
        // 受影响行数为 0 说明该作品尚无统计行，初始化首行并直接返回
        if (updated == 0) {
            ProjectStatsEntity created = ProjectStatsEntity.builder()
                    .projectSlug(normalized)
                    .likeCount(1L)
                    .viewCount(0L)
                    .updatedAt(now)
                    .build();
            statsMapper.insert(created);
            return toStatsDto(created);
        }

        // MyBatis 在 `@Update` 后已自动清理当前会话一级缓存，此处回查必能读到数据库加 1 后的实时计数
        ProjectStatsEntity refreshed = statsMapper.findByProjectSlug(normalized)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目统计记录不存在 slug=" + normalized));
        return toStatsDto(refreshed);
    }

    /**
     * 【作用与原理】为指定作品原子增加一次浏览量：优先执行数据库原子 {@code UPDATE view_count = view_count + 1}，
     * 尚无统计行时初始化首行（{@code likeCount = 0, viewCount = 1}）。
     *
     * @param slug 项目唯一短标识（对应列 {@code visitor.t_project_stats.project_slug}，源自 {@code VisitorController#viewProject}）
     * @return 包含最新点赞数与浏览数的只读 {@link ProjectLikeStatsDto}
     */
    // 【注解】@AuditLog：记录项目浏览量递增的耗时与执行结果。
    @AuditLog(module = "visitor", action = "项目浏览加一")
    // 【注解】@Transactional(rollbackFor = Exception.class)：保障原子浏览更新、首次建行与回查最新值在同一事务内执行。
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementView(
            // 作品唯一短标识（对应列 `visitor.t_project_stats.project_slug`，类型为 JDK String，源自 `VisitorController#viewProject` 或测试）
            String slug
    ) {
        // 规整作品短标识为去空格小写形式
        String normalized = normalizeSlug(slug);
        Instant now = Instant.now();

        // 优先执行数据库行锁内原子递增浏览数
        int updated = statsMapper.incrementViewCountAtomically(normalized, now);
        // 受影响行数为 0 表示首次浏览该新作品，初始化首行记录
        if (updated == 0) {
            ProjectStatsEntity created = ProjectStatsEntity.builder()
                    .projectSlug(normalized)
                    .likeCount(0L)
                    .viewCount(1L)
                    .updatedAt(now)
                    .build();
            statsMapper.insert(created);
            return toStatsDto(created);
        }

        // 回查最新统计快照并转换为只读 DTO 返回
        ProjectStatsEntity refreshed = statsMapper.findByProjectSlug(normalized)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目统计记录不存在 slug=" + normalized));
        return toStatsDto(refreshed);
    }

    // =========================================================================
    // 【分区】三、入参规整、1 分钟滑动窗口限流与实体转 DTO 辅助方法
    // =========================================================================

    // 将作品标识去首尾空白并按 `Locale.ROOT` 转为小写，避免大小写不同在统计表中生成重复行；空白时抛 HTTP 400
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

    // 基于 1 分钟滑动时间窗口尝试为指定客户端申请一个提交名额：
    // 1. 淘汰队头早于 `now - 1min` 的过期时间戳；
    // 2. 若队列当前大小已达 `maxSubmissionsPerMinute` 则返回 `false` 拒绝放行；否则记录当前时刻并返回 `true`。
    // 【对比学习】Java 25（JEP 491）已解除 `synchronized` 钉住虚拟线程载体线程的历史限制，且锁内仅做极快纯内存队列操作，线程安全无阻塞。
    private boolean tryAcquireRateLimitSlot(
            // 已规整的非空客户端来源标识（对应 `rateLimitBuckets` 的键）
            String key
    ) {
        Instant now = Instant.now();
        Instant cutoff = now.minus(RATE_WINDOW);
        // 使用 Java 22+ 未命名变量 `_` 忽略 computeIfAbsent lambda 中未使用的 key 参数
        Deque<Instant> timestamps = rateLimitBuckets.computeIfAbsent(key, _ -> new ArrayDeque<>());
        synchronized (timestamps) {
            // 弹出所有已滑出 1 分钟窗口的历史提交时间戳
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            // 窗口内已达上限则拒绝本次提交
            if (timestamps.size() >= maxSubmissionsPerMinute) {
                return false;
            }
            // 记入本次提交时刻并放行
            timestamps.addLast(now);
            return true;
        }
    }

    // 规整留言业务类型：未填或纯空白默认归为 `"GUESTBOOK"`，否则去空格并按 `Locale.ROOT` 转为大写
    private String normalizeMessageType(
            // 来自 `CreateVisitorMessageRequest#messageType` 的原始类型字符串（可为 null）
            String raw
    ) {
        if (raw == null || raw.isBlank()) {
            return "GUESTBOOK";
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    // 将 `null` 或纯空白字符串统一转换为 `null`，避免可选数据库列存入无意义的空格文本
    private String trimToNull(
            // 待清洗的可选文本字段值（如 `company`、`role`、`contact`）
            String value
    ) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    // 将纯 MyBatis 留言实体转换为公共跨端只读 DTO（定义于 `lib_common/.../ResumeContracts.java`）
    private VisitorMessageDto toMessageDto(
            // 访客留言持久化实体（定义于同模块 `entity/VisitorMessageEntity.java`）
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

    // 将纯 MyBatis 作品统计实体转换为公共跨端只读 DTO（输出 `project_slug`、`like_count`、`view_count`）
    private ProjectLikeStatsDto toStatsDto(
            // 项目互动统计持久化实体（定义于同模块 `entity/ProjectStatsEntity.java`）
            ProjectStatsEntity entity
    ) {
        return new ProjectLikeStatsDto(entity.getProjectSlug(), entity.getLikeCount(), entity.getViewCount());
    }
}
