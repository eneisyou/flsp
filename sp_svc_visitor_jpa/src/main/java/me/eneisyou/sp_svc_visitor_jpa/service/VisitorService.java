package me.eneisyou.sp_svc_visitor_jpa.service;

import me.eneisyou.ja_lib_common.annotation.AuditLog;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import me.eneisyou.sp_svc_visitor_jpa.context.VisitorTraceContext;
import me.eneisyou.sp_svc_visitor_jpa.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor_jpa.entity.ProjectStatsEntity;
import me.eneisyou.sp_svc_visitor_jpa.entity.VisitorMessageEntity;
import me.eneisyou.sp_svc_visitor_jpa.manager.VisitorAuditManager;
import me.eneisyou.sp_svc_visitor_jpa.mq.VisitorMessageSubmittedEvent;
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

/**
 * 【L1 文件定位】访客留言、面试邀约与互动统计核心业务编排层（纯 JPA 版，Spring 事务全景教学主战场）
 * <p>
 * - 职责：完整实现公开留言查询、防刷滑动窗口限流、Spring 7 原生并发保护（{@link ConcurrencyLimit}）、
 *   管理后台审核与删除、高并发原子点赞与浏览递增，以及贯穿本服务的四层 Spring 事务实战：
 *   <ol>
 *     <li>{@code @Transactional(readOnly = true)}：全部只读查询方法统一标记，让 Hibernate 跳过脏检查快照降低内存和 CPU 消耗；</li>
 *     <li>{@code @Transactional(rollbackFor = Exception.class)}：全部写方法显式覆盖 Spring 默认只回滚非受检异常的保守行为；</li>
 *     <li>{@code Propagation.REQUIRES_NEW}：调用独立 Bean {@link VisitorAuditManager#recordAudit} 写入审计表，
 *         即使外层主事务因 429 限流或异常回滚，审计流水依然独立提交留存在 {@code t_visitor_audit_log}；</li>
 *     <li>{@code @TransactionalEventListener(AFTER_COMMIT) + @Async}：只有数据库提交成功后才在 Java 25 虚拟线程发送通知，绝不发幽灵消息。</li>
 *   </ol>
 * - 上下游引用：
 *   * 上游调用方：{@link me.eneisyou.sp_svc_visitor_jpa.controller.VisitorController}（放好 Java 25 {@code ScopedValue} 后调用本服务）；
 *   * 下游持久层：{@link VisitorMessageRepository}、{@link ProjectStatsRepository} 与独立事务管理器 {@link VisitorAuditManager}；
 *   * 异步事件通道：{@link ApplicationEventPublisher} 发出事件，由 {@code VisitorEventPublisher} 在事务提交后转入虚拟线程处理。
 */
// 【注解】@Service：将本类注册为 Spring 容器管理的业务逻辑层单例组件，专门负责编排校验、限流、数据库事务与领域事件发布。
//   因为本类方法上贴了 @Transactional、@ConcurrencyLimit 和 @AuditLog，容器启动时会自动为本类套上动态代理拦截层，
//   这也是为什么独立子事务 recordAudit 必须拆到外部的 VisitorAuditManager 而不能写在本类里自调用。
@Service
public class VisitorService {

    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);

    private final VisitorMessageRepository messageRepository;
    private final ProjectStatsRepository statsRepository;
    private final VisitorAuditManager visitorAuditManager;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final int maxSubmissionsPerMinute;

    // 单实例进程内滑动窗口限流桶：键为客户端标识，值为最近一分钟内历次成功提交的时间戳队列；多实例部署时可平滑替换为 Redis Lua 脚本。
    private final ConcurrentHashMap<String, Deque<Instant>> rateLimitBuckets = new ConcurrentHashMap<>();

    public VisitorService(
            VisitorMessageRepository messageRepository,
            ProjectStatsRepository statsRepository,
            VisitorAuditManager visitorAuditManager,
            ApplicationEventPublisher applicationEventPublisher,
            // 【注解】@Value：从 application.yaml 或环境变量读取单客户端每分钟允许提交的上限，未配置时默认 10 次。
            //   在测试配置 application-test.yaml 中特意把该值压低为 3 次，让自动化测试发到第 4 条就能精准验证 429 与独立审计留存。
            @Value("${me.eneisyou.sp-svc-visitor.rate-limit-per-minute:10}") int maxSubmissionsPerMinute
    ) {
        this.messageRepository = messageRepository;
        this.statsRepository = statsRepository;
        this.visitorAuditManager = visitorAuditManager;
        this.applicationEventPublisher = applicationEventPublisher;
        this.maxSubmissionsPerMinute = maxSubmissionsPerMinute;
    }

    /**
     * 查询所有已经审核通过的公开留言，按最新时间倒序返回给前台展示页。
     */
    // 【注解】@Transactional：显式设为 readOnly = true 开启只读事务优化，告诉 Hibernate 本次查询绝不会修改任何实体字段。
    //   底层一方面会跳过脏检查快照对象创建、大幅省去无谓的内存分配，另一方面也允许底层驱动把读请求路由到只读从库减轻主库压力。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listApprovedMessages() {
        return messageRepository.findAllByApprovedTrueOrderByCreatedAtDescIdDesc()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /**
     * 查询全部访客留言与面试邀约（包含未审核项），供 {@code sp_svc_admin} 管理后台审核面板展示。
     */
    // 【注解】@Transactional：开启 readOnly = true 只读事务模式拉取全量审核列表，避免 Hibernate 在方法结束时做无意义的脏检查刷新。
    //   对于只读接口统一标上只读事务是企业级 JPA 开发的标准防线，能显著降低大列表查询时的内存抖动。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listAllMessages() {
        return messageRepository.findAllByOrderByCreatedAtDescIdDesc()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /**
     * 提交访客留言或面试邀约：依次完成防刷限流检查、独立子事务审计落库、留言持久化以及事务提交后异步通知。
     * <p>
     * 重点演示：如果同一客户端一分钟内超限，我们先调用 {@link VisitorAuditManager#recordAudit} 在全新独立事务
     * （{@code Propagation.REQUIRES_NEW}）里把 {@code REJECTED_RATE_LIMIT} 拦截记录写死进数据库，然后再抛出 429 业务异常。
     * 外层主事务因此整体回滚且不会发出任何异步事件，但审计表里的拦截流水却稳稳保留了下来！
     */
    // 【注解】@AuditLog：公共库 ja_lib_common 提供的自定义方法级审计切面注解，由 sp_lib_config 里的环绕拦截器自动记录模块名、动作、耗时和成败。
    //   它和下方的 VisitorAuditManager 互补：@AuditLog 负责统一输出结构化应用审计日志，VisitorAuditManager 负责把风控轨迹持久写进数据库审计表。
    @AuditLog(module = "visitor", action = "提交访客留言或面试邀约")
    // 【注解】@ConcurrencyLimit：Spring Framework 7 原生零外部依赖的并发保护注解，由 VisitorResilienceConfig 上的 @EnableResilientMethods 激活。
    //   开启 Java 25 虚拟线程后，Tomcat 可能同一瞬间放进上万个并发请求，这里用信号量把同时进写库方法的并发度稳稳框在 20 以内，温柔保护数据库连接池不被打垮。
    @ConcurrencyLimit(20)
    // 【注解】@Transactional：显式声明 rollbackFor = Exception.class，覆盖 Spring 默认只回滚 RuntimeException 而放过受检异常的经典暗坑。
    //   只有本方法顺利返回且数据库事务真正提交成功，下方发布的 VisitorMessageSubmittedEvent 才会被 AFTER_COMMIT 监听器放行到虚拟线程。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto submitMessage(CreateVisitorMessageRequest req, String clientKey) {
        String safeClientKey = (clientKey == null || clientKey.isBlank()) ? "anonymous" : clientKey.trim();
        // 从 Java 25 ScopedValue 作用域直接读出本次 HTTP 请求的追踪码，免去在每个方法参数里层层手传。
        String traceId = VisitorTraceContext.currentTraceId();

        // 1. 滑动窗口防刷检查：一旦超限，先在独立 REQUIRES_NEW 子事务写入拦截审计流水，再抛 429 触发外层事务回滚。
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

        // 2. 组装受管 JPA 实体并默认置为未审核（approved = false），坚持先审后发避免垃圾内容污染首页。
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

        // 3. 记录正常受理的独立审计流水（与主事务隔离提交，注意 detail 严禁拼接访客隐私联系方式 contact）。
        visitorAuditManager.recordAudit(
                "SUBMIT_MESSAGE",
                "ACCEPTED",
                safeClientKey,
                traceId,
                "访客留言已入库待审核 id=" + saved.getId() + " type=" + saved.getMessageType()
        );

        // 4. 发布应用内领域事件：Spring 会暂存它，直到外层事务成功提交才交给虚拟线程发往 RabbitMQ 或日志。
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
     * 管理员审核通过指定留言，将其 {@code approved} 标记改为 {@code true} 使其在前台公开列表展示。
     */
    // 【注解】@AuditLog：记录管理员在后台执行留言审核动作的统一操作日志，方便事后追溯是谁在何时放行了哪条内容。
    //   执行出错（例如传入不存在的留言编号）时，切面同样会捕获并记录失败耗时与异常原因。
    @AuditLog(module = "visitor", action = "审核通过访客留言")
    // 【注解】@Transactional：开启全异常回滚读写事务，确保查出实体、修改审核状态与保存写回在同一个数据库事务里原子完成。
    //   若传入的留言主键不存在，抛出 404 BusinessException 后事务立刻干净回滚。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto approveMessage(Long id) {
        VisitorMessageEntity entity = messageRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id));
        entity.setApproved(true);
        return toMessageDto(messageRepository.save(entity));
    }

    /**
     * 管理员删除指定留言；若目标主键不存在则抛出标准 404 业务异常，由全局异常处理器转为统一 JSON 响应。
     */
    // 【注解】@AuditLog：为删除留言这一高危写操作挂上公共审计切面日志，确保每次删除动作在控制台和日志中心都有据可查。
    //   该方法通常由管理后台 sp_svc_admin 通过内部 HTTP 接口调用触发。
    @AuditLog(module = "visitor", action = "删除访客留言")
    // 【注解】@Transactional：开启全异常回滚读写事务，把存在性校验和按主键删除包在同一事务边界里避免半截状态。
    //   无论遇到业务异常还是底层受检异常都会完整回滚，保持数据库状态绝对一致。
    @Transactional(rollbackFor = Exception.class)
    public void deleteMessage(Long id) {
        if (!messageRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id);
        }
        messageRepository.deleteById(id);
    }

    /**
     * 查询所有作品的点赞和浏览统计榜单，按点赞数从高到低排列。
     */
    // 【注解】@Transactional：使用只读事务读取项目统计榜单，让 Hibernate 免除实体快照维护并减少连接持有时的写锁开销。
    //   返回的列表直接转换成不可变 DTO 交给前端渲染每个作品卡片上的点赞数与浏览量。
    @Transactional(readOnly = true)
    public List<ProjectLikeStatsDto> listProjectStats() {
        return statsRepository.findAllByOrderByLikeCountDescProjectSlugAsc()
                .stream()
                .map(this::toStatsDto)
                .toList();
    }

    /**
     * 为指定作品原子增加一次点赞：先尝试执行数据库原子 {@code UPDATE like_count = like_count + 1}，
     * 彻底杜绝高并发下「先查再改」的丢赞覆盖问题；只有在该作品从未建过统计行（更新返回 0 行）时才插入初始记录。
     */
    // 【注解】@AuditLog：记录项目点赞写接口的操作耗时与执行结果，便于观察高并发点赞下的接口响应表现。
    //   配合下方的数据库原子更新，既能准确计数又保留完整的运维观测日志。
    @AuditLog(module = "visitor", action = "项目点赞加一")
    // 【注解】@Transactional：开启读写事务保护原子递增与首次建行逻辑，同时满足 JPA @Modifying 更新必须在事务内执行的硬性要求。
    //   由于 incrementLikeCountAtomically 配了 clearAutomatically = true，更新后立刻再查库一定能读到递增后的真实最新值。
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementLike(String slug) {
        String normalized = normalizeSlug(slug);
        Instant now = Instant.now();

        // 优先走单条原子 UPDATE，把加一计算交给数据库行锁，彻底避免两条并发线程读到同一个旧值后互相覆盖。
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
     * 为指定作品原子增加一次浏览量：同样优先执行数据库原子 {@code UPDATE view_count = view_count + 1}，
     * 不存在时再动态初始化一行初始浏览记录，确保并发浏览不丢数。
     */
    // 【注解】@AuditLog：记录作品详情页浏览计数的写操作审计日志，和点赞接口保持一致的可观测体验。
    //   当前端用户点开作品详情页时会自动触发本方法累计热度数据。
    @AuditLog(module = "visitor", action = "项目浏览加一")
    // 【注解】@Transactional：开启全异常回滚读写事务，为 JPA @Modifying 原子浏览更新与首次初始化插入提供安全事务边界。
    //   更新完毕后重新查出数据库最新状态转换成 ProjectLikeStatsDto 回传给调用方刷新界面。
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

    private String normalizeSlug(String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 不能为空");
        }
        return normalized;
    }

    /**
     * 基于一分钟滑动时间窗口尝试为当前客户端申请一个提交名额：未超限返回 {@code true} 并记下时间戳，超限返回 {@code false}。
     * <p>
     * Java 25 虚拟线程说明（JEP 491）：早期 Java 21 虚拟线程里用 {@code synchronized} 做阻塞操作会钉死载体平台线程，
     * 到了 Java 24/25 已经从 JVM 底层彻底解决了这个问题，而且这里锁住的只是单个客户端内存队列的纳秒级操作，毫无阻塞风险。
     */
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
