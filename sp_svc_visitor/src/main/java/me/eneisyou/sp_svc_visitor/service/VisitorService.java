package me.eneisyou.sp_svc_visitor.service;

import me.eneisyou.ja_lib_common.annotation.AuditLog;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import me.eneisyou.sp_svc_visitor.context.VisitorTraceContext;
import me.eneisyou.sp_svc_visitor.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor.entity.ProjectStatsEntity;
import me.eneisyou.sp_svc_visitor.entity.VisitorMessageEntity;
import me.eneisyou.sp_svc_visitor.mq.VisitorMessageSubmittedEvent;
import me.eneisyou.sp_svc_visitor.repository.ProjectStatsRepository;
import me.eneisyou.sp_svc_visitor.repository.VisitorMessageRepository;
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

/**
 * 【L1 文件定位】访客留言、面试邀约与互动统计核心业务层
 * <p>
 * - 职责：实现公开留言查询、防刷滑动窗口限流、Spring 7 原生并发保护（{@link ConcurrencyLimit}）、
 *   管理员审核/删除、项目点赞/浏览统计以及事务提交后的异步事件触发。
 * - 上下游引用：
 *   <ul>
 *     <li>上游调用：{@link me.eneisyou.sp_svc_visitor.controller.VisitorController}（绑定 JDK 25 {@code ScopedValue} 后调用本服务）；</li>
 *     <li>持久层：{@link VisitorMessageRepository} & {@link ProjectStatsRepository}（纯 Spring Data JPA）；</li>
 *     <li>异步事件：{@link ApplicationEventPublisher} -> {@code VisitorEventPublisher}（{@code AFTER_COMMIT} + 虚拟线程）。</li>
 *   </ul>
 */
// 【注解】@Service：Spring 业务逻辑层组件标识注解（@Component 的语义特化），将本类注册为受容器托管的业务单例 Bean
//   - 底层机制：由于方法上存在 @Transactional / @ConcurrencyLimit / @AuditLog，Spring 会在启动时为本类创建动态代理以织入切面逻辑。
@Service
public class VisitorService {

    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);

    private final VisitorMessageRepository messageRepository;
    private final ProjectStatsRepository statsRepository;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final int maxSubmissionsPerMinute;
    // 【作用】单实例内存级滑动窗口限流桶（key=客户端 IP，value=最近 1 分钟内的提交时间戳队列）
    // 【说明】多副本集群生产环境可平滑替换为 Redis Lua 滑动窗口脚本
    private final ConcurrentHashMap<String, Deque<Instant>> rateLimitBuckets = new ConcurrentHashMap<>();

    public VisitorService(
            VisitorMessageRepository messageRepository,
            ProjectStatsRepository statsRepository,
            ApplicationEventPublisher applicationEventPublisher,
            // 【注解】@Value：从 application.yaml / 环境变量读取每分钟提交限流阈值（生产默认 10，application-test.yaml 压低为 3 方便单测触发 429）
            @Value("${me.eneisyou.sp-svc-visitor.rate-limit-per-minute:10}") int maxSubmissionsPerMinute
    ) {
        this.messageRepository = messageRepository;
        this.statsRepository = statsRepository;
        this.applicationEventPublisher = applicationEventPublisher;
        this.maxSubmissionsPerMinute = maxSubmissionsPerMinute;
    }

    // 【注解】@Transactional：声明声明式数据库事务边界；此处设为 readOnly = true 开启只读事务优化
    //   - 底层机制：告知 Hibernate 跳过脏检查快照创建，且底层 JDBC 驱动/数据库可将其路由至只读副本并免除写锁开销；
    //   - [规范] 所有纯查询 Service 方法显式标注 @Transactional(readOnly = true) 可显著降低内存分配与 CPU 消耗。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listApprovedMessages() {
        return messageRepository.findAllByApprovedTrueOrderByCreatedAtDescIdDesc()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    // 【注解】@Transactional：开启只读事务查询后台全量留言列表
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listAllMessages() {
        return messageRepository.findAllByOrderByCreatedAtDescIdDesc()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /**
     * 【作用】提交访客留言或面试邀约（限流校验 -> 落库 -> 发布领域事件 -> 事务提交后在虚拟线程推送通知）。
     * 【原理/Spring Framework 7 原生韧性注解 @ConcurrencyLimit】
     *   当开启 Java 25 虚拟线程后，单机可以瞬间涌入成千上万个并发请求，但底层数据库连接池（HikariCP 默认 10~20 连接）
     *   是有限稀缺资源！Spring 7 内置的 {@code @ConcurrencyLimit(20)}（由 {@code VisitorResilienceConfig} 的
     *   {@code @EnableResilientMethods} 激活）相当于零外部依赖的舱壁限流器（Bulkhead），将同一时刻进入本写方法的
     *   最大并发虚拟线程数限制在 20 以内，温柔排队保护数据库不被打垮！
     * 【对照教学】本处与 {@code sp_svc_admin}（{@code @Retryable}）共同演示 Spring 7 原生零依赖韧性；
     *             {@code sp_svc_twin} 演示 Resilience4j {@code @CircuitBreaker} 断路器状态机。
     * 【性质】[Spring Boot 4 + Java 25 虚拟线程黄金最佳实践]
     */
    // 【注解】@AuditLog：公共库 ja_lib_common 自定义业务审计注解，由 AspectJ 环绕切面统一记录操作模块、动作名、耗时与成功/异常状态
    //   - [联动] 依赖 build.gradle.kts 引入 spring-boot-starter-aspectj 与 sp_lib_config 自动装配的 AuditLogAspect。
    @AuditLog(module = "visitor", action = "提交访客留言或面试邀约")
    // 【注解】@ConcurrencyLimit：Spring Framework 7 原生零外部依赖并发舱壁限流注解（最大同时允许 20 个调用进入）
    //   - 底层机制：基于 Semaphore 信号量控制方法并发度，由 VisitorResilienceConfig 上的 @EnableResilientMethods 激活；
    //   - [取舍] 虚拟线程时代必须给有限下游资源（DB 连接池）加并发上限，否则海量虚拟线程会瞬间打满 HikariCP 导致雪崩；
    //     与 sp_svc_admin 的 @Retryable（瞬态故障重试）、sp_svc_twin 的 Resilience4j @CircuitBreaker（熔断状态机）构成完整容错教学谱系。
    @ConcurrencyLimit(20)
    // 【注解】@Transactional：开启读写事务并显式指定 rollbackFor = Exception.class（覆盖 Spring 默认仅回滚 RuntimeException 的保守行为）
    //   - [联动] 只有本事务成功提交，下方 publishEvent 发出的 VisitorMessageSubmittedEvent 才会被 VisitorEventPublisher(AFTER_COMMIT) 消费。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto submitMessage(CreateVisitorMessageRequest req, String clientKey) {
        // 1. 客户端维度滑动窗口限流（超限抛 429 BusinessException，自动回滚且不落库）
        enforceRateLimit(clientKey == null || clientKey.isBlank() ? "anonymous" : clientKey);

        // 2. 构造受管 JPA 实体并默认置为未审核（approved = false）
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

        // 3. 从 JDK 25 ScopedValue 捕获当前请求的 traceId，装入不可变领域事件传给事务提交后的异步虚拟线程
        String traceId = VisitorTraceContext.currentTraceId();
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

    // 【注解】@AuditLog：记录管理员审核通过留言的审计轨迹
    @AuditLog(module = "visitor", action = "审核通过访客留言")
    // 【注解】@Transactional：开启全异常回滚读写事务，原子更新留言审核标志
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto approveMessage(Long id) {
        VisitorMessageEntity entity = messageRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id));
        entity.setApproved(true);
        return toMessageDto(messageRepository.save(entity));
    }

    // 【注解】@AuditLog：记录管理员删除留言的审计轨迹
    @AuditLog(module = "visitor", action = "删除访客留言")
    // 【注解】@Transactional：开启全异常回滚读写事务，确保存在性检查与删除原子执行
    @Transactional(rollbackFor = Exception.class)
    public void deleteMessage(Long id) {
        if (!messageRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id);
        }
        messageRepository.deleteById(id);
    }

    // 【注解】@Transactional：开启只读事务查询所有项目点赞与浏览统计
    @Transactional(readOnly = true)
    public List<ProjectLikeStatsDto> listProjectStats() {
        return statsRepository.findAllByOrderByLikeCountDescProjectSlugAsc()
                .stream()
                .map(this::toStatsDto)
                .toList();
    }

    // 【注解】@AuditLog：记录项目点赞加一的写操作审计日志
    @AuditLog(module = "visitor", action = "项目点赞加一")
    // 【注解】@Transactional：开启读写事务保障首次初始化与点赞数自增的持久化一致性
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementLike(String slug) {
        ProjectStatsEntity entity = findOrCreateStats(slug);
        entity.setLikeCount(entity.getLikeCount() + 1);
        entity.setUpdatedAt(Instant.now());
        return toStatsDto(statsRepository.save(entity));
    }

    // 【注解】@AuditLog：记录项目浏览数加一的写操作审计日志
    @AuditLog(module = "visitor", action = "项目浏览加一")
    // 【注解】@Transactional：开启读写事务保障首次初始化与浏览数自增的持久化一致性
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementView(String slug) {
        ProjectStatsEntity entity = findOrCreateStats(slug);
        entity.setViewCount(entity.getViewCount() + 1);
        entity.setUpdatedAt(Instant.now());
        return toStatsDto(statsRepository.save(entity));
    }

    private ProjectStatsEntity findOrCreateStats(String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 不能为空");
        }
        return statsRepository.findByProjectSlug(normalized)
                .orElseGet(() -> {
                    ProjectStatsEntity created = new ProjectStatsEntity();
                    created.setProjectSlug(normalized);
                    created.setLikeCount(0L);
                    created.setViewCount(0L);
                    created.setUpdatedAt(Instant.now());
                    return created;
                });
    }

    /**
     * 【作用】基于滑动时间窗口的细粒度并发限流算法。
     * 【Java 25 虚拟线程冷知识（JEP 491）】
     *   在旧版 Java 21 中，虚拟线程进入 {@code synchronized} 块执行阻塞操作会发生“载体线程钉住（Pinning）”；
     *   1) 自 Java 24/25（JEP 491）起，JVM 已彻底消除 {@code synchronized} 的虚拟线程 Pinning 问题；
     *   2) 且此处锁粒度仅覆盖单个客户端 key 的纳秒级内存队列操作（零 I/O），完全安全高效！
     *   （注：Java 22+ 未使用的 Lambda 参数可用下划线 {@code _} 命名，语义更清爽。）
     */
    private void enforceRateLimit(String key) {
        Instant now = Instant.now();
        Instant cutoff = now.minus(RATE_WINDOW);
        Deque<Instant> timestamps = rateLimitBuckets.computeIfAbsent(key, _ -> new ArrayDeque<>());
        synchronized (timestamps) {
            // 弹出超过 1 分钟窗口的过期记录
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxSubmissionsPerMinute) {
                throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "提交过于频繁，请 1 分钟后再试");
            }
            timestamps.addLast(now);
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

    private VisitorMessageDto toMessageDto(VisitorMessageEntity e) {
        return new VisitorMessageDto(
                e.getId(), e.getVisitorName(), e.getCompany(), e.getRole(),
                e.getContact(), e.getMessageType(), e.getContent(), e.isApproved(), e.getCreatedAt()
        );
    }

    private ProjectLikeStatsDto toStatsDto(ProjectStatsEntity e) {
        return new ProjectLikeStatsDto(e.getProjectSlug(), e.getLikeCount(), e.getViewCount());
    }
}
