package me.eneisyou.sp_svc_visitor_jpa.service;

import me.eneisyou.ja_lib_common.annotation.AuditLog;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import me.eneisyou.sp_svc_visitor_jpa.context.VisitorTraceContext;
import me.eneisyou.sp_svc_visitor_jpa.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor_jpa.entity.ProjectStatsEntity;
import me.eneisyou.sp_svc_visitor_jpa.entity.VisitorMessageEntity;
import me.eneisyou.sp_svc_visitor_jpa.manager.VisitorAuditManager;
import me.eneisyou.sp_svc_visitor_jpa.event.VisitorMessageSubmittedEvent;
import me.eneisyou.sp_svc_visitor_jpa.repository.ProjectStatsRepository;
import me.eneisyou.sp_svc_visitor_jpa.repository.VisitorMessageRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/// 【文件定位】访客留言、面试邀约与作品互动统计核心业务服务类（sp_svc_visitor_jpa/.../service/VisitorService.java）
///
/// - 所属层级：访客互动域模块（纯 JPA 对照组） -> 业务逻辑与事务边界层。
/// - 【作用与原理】
///   负责实现公开留言查询、管理后台审核与删除、防刷滑动窗口限流、Spring Framework 7 原生并发保护
///   （[ConcurrencyLimit]）、高并发数据库原子点赞与浏览累加，并完整演示四层 Spring 事务机制：
///   1. `@Transactional(readOnly = true)`：所有只读查询统一标记，让 Hibernate 跳过脏检查快照创建，减少内存与 CPU 开销；
///   2. `@Transactional(rollbackFor = Exception.class)`：所有写方法显式覆盖 Spring 默认只回滚非受检异常的行为；
///   3. `Propagation.REQUIRES_NEW`：跨 Bean 调用 [VisitorAuditManager#recordAudit] 写入审计表，
///      即使外层主事务因 429 限流或异常回滚，审计流水仍会在独立子事务中提交保存到 `t_visitor_audit_log`；
///   4. `@TransactionalEventListener(AFTER_COMMIT) + @Async`：只有外层主事务提交成功后，
///      才在 Java 25 虚拟线程中发布标准 CloudEvents（按配置路由至本地、谷歌云 Pub/Sub 或阿里云 EventBridge），防止事务回滚后发出幽灵消息。
/// - 【依赖来源】
///   - `messageRepository` / `statsRepository`：定义在同模块 `repository/` 下，
///     应用启动时由 Spring Data JPA 自动生成动态代理实现类并注册为 Spring Bean；
///   - `visitorAuditManager`：定义在同模块 `manager/VisitorAuditManager.java`，由 `@Component` 注册为独立 Bean；
///   - `applicationEventPublisher`：由 Spring Framework 容器本身（`ApplicationContext`）原生实现并自动注入，无需手工注册；
///   - `maxSubmissionsPerMinute`：通过 `@Value` 读取 `application.yaml` 中的 `me.eneisyou.sp-svc-visitor.rate-limit-per-minute`；
///   - `@AuditLog` 切面处理器：定义在公共库 `sp_lib_config/.../aspect/AuditAspect.java`，由 `AuditAopAutoConfiguration` 自动注册为 Spring Bean。
/// - 【调用链路】
///   HTTP 请求进入虚拟线程 -> `VisitorController#submitMessage` 开启 `ScopedValue` 追踪作用域
///   -> 本类 [#submitMessage]（依次穿过 `@AuditLog` 切面、`@ConcurrencyLimit(20)` 并发代理、`@Transactional` 外层事务 A）
///   -> 跨 Bean 调用 [VisitorAuditManager#recordAudit]（开启 `REQUIRES_NEW` 独立子事务 B 并立即提交）
///   -> 发布 [VisitorMessageSubmittedEvent] -> 外层事务 A 提交成功后，由 `VisitorEventPublisher` 在虚拟线程中发布标准 CloudEvent。
/// - 【对比学习】
///   本类与默认主线 `sp_svc_visitor_mybatis/.../VisitorService.java` 实现完全一致的业务规则、限流策略和事务语义，
///   差异仅在于底层调用：这里使用 Spring Data JPA 的 `JpaRepository` 与 `@Modifying` JPQL 原子更新，
///   而 MyBatis 版本调用 `Mapper` 接口中手写的原生 SQL 语句。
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
  Svc -> Audit : recordAudit("SUBMIT", "RATE_LIMITED")
  Audit --> Svc : 子Tx B 独立 COMMIT 落库
  Svc --> Ctrl : 抛 BusinessException(429) -> 主Tx A ROLLBACK
  note right of Pub : 主Tx A 回滚 -> AFTER_COMMIT 自动丢弃，绝不发假消息
else 校验与限流通过（正常落库）
  Svc -> Svc : VisitorMessageRepository.save(...)
  Svc -> Audit : recordAudit("SUBMIT", "ACCEPTED")
  Audit --> Svc : 子Tx B 独立 COMMIT 落库
  Svc -> Pub : publishEvent(VisitorMessageSubmittedEvent)
  Svc --> Ctrl : 主Tx A COMMIT 成功
  Pub -> Pub : 虚拟线程异步发送 CloudEvent
end
deactivate Svc
@enduml
*/
// 【注解】@Service（来自 Spring Framework）：将本类注册为 Spring 容器管理的业务层单例 Bean。
// 【避坑提醒】由于本类方法上贴有 `@Transactional`、`@ConcurrencyLimit` 和 `@AuditLog`，Spring 启动时会为本类创建动态代理对象。
//   凡是需要独立事务传播（如 `REQUIRES_NEW`）的子方法，必须拆到外部独立 Bean（`VisitorAuditManager`），绝不能写在本类里通过 `this.` 自调用，否则代理会被绕过导致事务注解失效。
@Service
public class VisitorService implements VisitorModuleApi {

    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);

    // 【依赖来源】定义在 `repository/VisitorMessageRepository.java`，由 Spring Data JPA 启动时自动代理注册进 Spring 容器。
    private final VisitorMessageRepository messageRepository;
    // 【依赖来源】定义在 `repository/ProjectStatsRepository.java`，由 Spring Data JPA 启动时自动代理注册进 Spring 容器。
    private final ProjectStatsRepository statsRepository;
    // 【依赖来源】定义在 `manager/VisitorAuditManager.java`，由 `@Component` 注册为独立 Spring Bean，用于承载 `REQUIRES_NEW` 独立子事务。
    private final VisitorAuditManager visitorAuditManager;
    // 【依赖来源】由 Spring `ApplicationContext` 自身直接提供的内置事件发布器 Bean，负责把领域事件分发给 `@TransactionalEventListener`。
    private final ApplicationEventPublisher applicationEventPublisher;
    private final int maxSubmissionsPerMinute;

    // 【作用与原理】单实例进程内滑动窗口限流桶：键为客户端来源标识，值为最近 1 分钟内成功提交的时间戳队列。
    // 【规则级别】《架构取舍》 当前教学项目采用无外部 Redis 依赖的本机内存滑动窗口；如果未来扩展为多实例集群部署，可平滑替换为 Redis + Lua 脚本实现分布式限流。
    private final ConcurrentHashMap<String, Deque<Instant>> rateLimitBuckets = new ConcurrentHashMap<>();

    public VisitorService(
            VisitorMessageRepository messageRepository,
            ProjectStatsRepository statsRepository,
            VisitorAuditManager visitorAuditManager,
            ApplicationEventPublisher applicationEventPublisher,
            // 【注解】@Value（来自 Spring Framework）：读取每分钟单客户端允许提交的上限，未配置时默认 10 次；
            //   在 `application-test.yaml` 中特意设为 3 次，方便自动化测试在第 4 次提交时精准触发 429 限流并验证独立审计留存。
            @Value("${me.eneisyou.sp-svc-visitor.rate-limit-per-minute:10}") int maxSubmissionsPerMinute
    ) {
        this.messageRepository = messageRepository;
        this.statsRepository = statsRepository;
        this.visitorAuditManager = visitorAuditManager;
        this.applicationEventPublisher = applicationEventPublisher;
        this.maxSubmissionsPerMinute = maxSubmissionsPerMinute;
    }

    // =========================================================================
    // 【分区】一、访客留言查询、提交（限流 + 独立子事务审计 + 提交后事件）、审核与删除
    // =========================================================================

    /// 【作用与原理】查询全部已审核通过（`approved = true`）的公开留言，按最新时间倒序转为 [VisitorMessageDto] 返回。
    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：声明只读事务。
    // 【作用与原理】通知 Hibernate 本方法不会修改任何实体字段，从而跳过脏检查快照对象的内存分配，也便于后续接入读写分离数据库路由到从库。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listApprovedMessages() {
        return messageRepository.findAllByApprovedTrueOrderByCreatedAtDescIdDesc()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /// 【作用与原理】查询全部访客留言与面试邀约（包含未审核项），按最新提交时间倒序返回给管理后台审核使用。
    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：开启只读事务，降低大列表查询时的 Hibernate 快照内存消耗。
    @Override
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listAllMessages() {
        return messageRepository.findAllByOrderByCreatedAtDescIdDesc()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /// 【作用与原理】提交访客留言或面试邀约：依次完成防刷滑动窗口检查、独立子事务审计记录、留言保存以及事务提交后异步事件发布。
    ///
    /// 当同一客户端 1 分钟内超过上限时，先跨 Bean 调用 [VisitorAuditManager#recordAudit] 在全新独立事务
    /// （`Propagation.REQUIRES_NEW`）中保存 `REJECTED_RATE_LIMIT` 拦截流水，随后抛出 429 异常回滚外层主事务。
    /// 最终留言表不会增加脏记录、也不会发出异步消息，但审计表中的拦截记录会完整留存。
    // 【注解】@AuditLog（来自公共库 `ja_lib_common`）：自定义方法审计注解，由 `sp_lib_config` 中的 `AuditAspect` 切面拦截并输出结构化应用审计日志（耗时、模块、成败）。
    // 【对比学习】`@AuditLog` 负责把操作轨迹打到应用日志，而 `VisitorAuditManager` 负责把风控审计记录持久化到数据库表 `t_visitor_audit_log`，二者互补。
    @AuditLog(module = "visitor", action = "提交访客留言或面试邀约")
    // 【注解】@ConcurrencyLimit(20)（来自 Spring Framework 7）：原生并发信号量保护注解，由 `VisitorResilienceConfig` 上的 `@EnableResilientMethods` 启用。
    // 【作用与原理】开启 Java 25 虚拟线程后，单机可瞬间涌入大量并发写请求；本注解把同时进入写库流程的并发数限制在 20 以内，保护底层数据库连接池不被打满。
    @ConcurrencyLimit(20)
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：开启外层读写事务并要求遇到任何异常（含受检异常）都回滚。
    // 【避坑提醒】Spring 默认只对 `RuntimeException` 和 `Error` 回滚，显式指定 `rollbackFor = Exception.class` 是生产写方法的稳妥规范。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto submitMessage(CreateVisitorMessageRequest req, String clientKey) {
        String safeClientKey = (clientKey == null || clientKey.isBlank()) ? "anonymous" : clientKey.trim();
        // 【数据流向】从 `VisitorController#submitMessage` 建立的 Java 25 `ScopedValue` 作用域读取当前请求追踪编号，无需在参数列表逐层传递。
        String traceId = VisitorTraceContext.currentTraceId();

        // 1. 滑动窗口防刷检查：超限时先通过独立 Bean 在 REQUIRES_NEW 子事务中写入拦截审计，再抛出 429 触发外层事务回滚。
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

        // 2. 组装 JPA 实体并默认置为未审核（approved = false），坚持先审后发避免垃圾留言直接出现在首页。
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

        // 3. 记录正常受理的独立子事务审计流水（detail 严禁拼接访客隐私联系方式 contact）。
        visitorAuditManager.recordAudit(
                "SUBMIT_MESSAGE",
                "ACCEPTED",
                safeClientKey,
                traceId,
                "访客留言已入库待审核 id=" + saved.getId() + " type=" + saved.getMessageType()
        );

        // 4. 发布应用内领域事件：由 Spring 挂钩到当前事务同步器，直到外层事务真正提交成功后才交给 `VisitorEventPublisher` 在虚拟线程中发送消息。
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

    /// 【作用与原理】模块化单体进程内契约实现：供 AI 数字分身通过 [VisitorModuleApi] 直接登记面试邀约，
    /// 依然完整走过限流、独立审计子事务与 `AFTER_COMMIT` 双云 Pub/Sub & EventBridge 异步通知闭环。
    @Override
    @AuditLog(module = "visitor", action = "提交访客留言或面试邀约（进程内模块契约）")
    @ConcurrencyLimit(20)
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto submitMessage(SubmitVisitorMessageCommand command, String clientKey) {
        return submitMessage(new CreateVisitorMessageRequest(
                command.visitorName(),
                command.company(),
                command.role(),
                command.contact(),
                command.messageType(),
                command.content()
        ), clientKey);
    }

    /// 【作用与原理】管理员审核通过指定留言，将其 `approved` 置为 `true` 使其在前台公开展示；若主键不存在则抛出 404 业务异常。
    // 【注解】@AuditLog（来自 `ja_lib_common`）：由 `sp_lib_config` 的切面自动记录管理员审核操作日志与耗时。
    @Override
    @AuditLog(module = "visitor", action = "审核通过访客留言")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：将查询、状态修改与保存包裹在同一读写事务中，遇任何异常统一回滚。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto approveMessage(Long id) {
        VisitorMessageEntity entity = messageRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id));
        entity.setApproved(true);
        return toMessageDto(messageRepository.save(entity));
    }

    /// 【作用与原理】管理员按主键删除指定留言；若记录不存在则先抛出标准 404 业务异常，由全局异常处理器转为 404 JSON。
    // 【注解】@AuditLog（来自 `ja_lib_common`）：记录高危删除操作的审计日志，方便事后追溯。
    @Override
    @AuditLog(module = "visitor", action = "删除访客留言")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：保证存在性校验与删除在同一事务边界内完成。
    @Transactional(rollbackFor = Exception.class)
    public void deleteMessage(Long id) {
        if (!messageRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id);
        }
        messageRepository.deleteById(id);
    }

    // =========================================================================
    // 【分区】二、作品点赞与浏览统计（榜单查询、数据库原子递增与首次自动建行）
    // =========================================================================

    /// 【作用与原理】按点赞数降序查询所有作品的互动统计榜单，并转换为 [ProjectLikeStatsDto] 列表返回。
    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：只读事务查询统计榜单，减少 Hibernate 快照开销。
    @Override
    @Transactional(readOnly = true)
    public List<ProjectLikeStatsDto> listProjectStats() {
        return statsRepository.findAllByOrderByLikeCountDescProjectSlugAsc()
                .stream()
                .map(this::toStatsDto)
                .toList();
    }

    /// 【作用与原理】为指定作品原子增加一次点赞数：先调用 [ProjectStatsRepository#incrementLikeCountAtomically]
    /// 直接在数据库执行 `like_count = like_count + 1` 避免并发丢赞；如果返回受影响行数为 0（说明是新作品首次被点赞），
    /// 则插入一行初始统计记录。
    // 【注解】@AuditLog（来自 `ja_lib_common`）：记录项目点赞操作耗时与结果，便于观测接口表现。
    @AuditLog(module = "visitor", action = "项目点赞加一")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：
    //   既为原子递增与首次建行提供事务保护，也满足 Spring Data JPA `@Modifying` 更新必须在事务内执行的硬性要求。
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementLike(String slug) {
        String normalized = normalizeSlug(slug);
        Instant now = Instant.now();

        // 【作用与原理】先走单条数据库原子 UPDATE；由于仓储方法配置了 `clearAutomatically = true`，下方重新查库必能读到递增后的真实最新值。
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

    /// 【作用与原理】为指定作品原子增加一次浏览量：同样先走数据库原子 `view_count = view_count + 1`，
    /// 不存在时再动态插入初始记录，确保高并发访问作品详情页时不错漏浏览计数。
    // 【注解】@AuditLog（来自 `ja_lib_common`）：记录作品浏览计数更新日志。
    @AuditLog(module = "visitor", action = "项目浏览加一")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：保护 `@Modifying` 原子更新与首次初始化插入。
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementView(String slug) {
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
    // 【分区】三、私有辅助方法（参数规范化、滑动窗口限流与实体转 DTO）
    // =========================================================================

    private String normalizeSlug(String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 不能为空");
        }
        return normalized;
    }

    /// 【作用与原理】基于 1 分钟滑动时间窗口为当前客户端申请一次提交名额：清理过期时间戳后，若窗口内次数未达上限则记录本次时间并返回 `true`，否则返回 `false`。
    /// 【对比学习】在早期 Java 21 虚拟线程中，如果在 `synchronized` 块里做阻塞 I/O 会钉住载体平台线程；
    /// Java 24/25（JEP 491）已从 JVM 底层解决该问题，并且本方法锁住的只是单个客户端内存队列的纳秒级操作，没有任何阻塞风险。
    private boolean tryAcquireRateLimitSlot(String key) {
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

    private String normalizeMessageType(String raw) {
        if (raw == null || raw.isBlank()) {
            return "GUESTBOOK";
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private VisitorMessageDto toMessageDto(VisitorMessageEntity entity) {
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

    private ProjectLikeStatsDto toStatsDto(ProjectStatsEntity entity) {
        return new ProjectLikeStatsDto(entity.getProjectSlug(), entity.getLikeCount(), entity.getViewCount());
    }
}
