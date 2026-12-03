package me.eneisyou.sp_svc_visitor_mybatis.service;

import me.eneisyou.ja_lib_common.annotation.AuditLog;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import me.eneisyou.sp_svc_visitor_mybatis.context.VisitorTraceContext;
import me.eneisyou.sp_svc_visitor_mybatis.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor_mybatis.entity.ProjectStatsEntity;
import me.eneisyou.sp_svc_visitor_mybatis.entity.VisitorMessageEntity;
import me.eneisyou.sp_svc_visitor_mybatis.manager.VisitorAuditManager;
import me.eneisyou.sp_svc_visitor_mybatis.mapper.ProjectStatsMapper;
import me.eneisyou.sp_svc_visitor_mybatis.mapper.VisitorMessageMapper;
import me.eneisyou.sp_svc_visitor_mybatis.mq.VisitorMessageSubmittedEvent;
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
 * 【L1 文件定位】访客留言、面试邀约与互动统计核心业务编排层（100% 纯 MyBatis 版，Spring 事务全景教学主战场）
 * <p>
 * - 职责：与 {@code sp_svc_visitor_jpa} 里的同名服务保持 100% 一致的业务规则、限流策略、事务传播和返回结果，
 *   但底层完全不依赖 Hibernate/JPA，而是由纯 MyBatis 4.0.1 映射器搭配 Spring JDBC {@code DataSourceTransactionManager} 驱动。
 * - 四层 Spring 事务全景实战一览：
 *   <ol>
 *     <li>{@code @Transactional(readOnly = true)}：所有查询方法统一标记只读事务，向 JDBC 连接与只读数据库代理传递只读提示；</li>
 *     <li>{@code @Transactional(rollbackFor = Exception.class)}：所有写方法显式覆盖默认仅回滚非受检异常的保守设定；</li>
 *     <li>{@code Propagation.REQUIRES_NEW}：跨 Bean 调用独立组件 {@link VisitorAuditManager#recordAudit} 写入审计流水，
 *         外层主事务因 429 限流或异常回滚时，审计表里的记录依然独立提交留证；</li>
 *     <li>{@code @TransactionalEventListener(AFTER_COMMIT) + @Async}：只有数据库真正提交后才切入 Java 25 虚拟线程发送通知。</li>
 *   </ol>
 * - 上下游引用：
 *   * 上游调用方：{@link me.eneisyou.sp_svc_visitor_mybatis.controller.VisitorController}；
 *   * 下游持久层：{@link VisitorMessageMapper}、{@link ProjectStatsMapper} 以及独立事务管理器 {@link VisitorAuditManager}；
 *   * 异步事件通道：{@link ApplicationEventPublisher} -> {@code VisitorEventPublisher}。
 */
// 【注解】@Service：将本类注册为 Spring 容器托管的业务逻辑层单例组件，专门编排校验、限流、JDBC 事务边界与领域事件发布。
//   启动时 Spring 会为本类自动套上动态代理以拦截 @Transactional、@ConcurrencyLimit 与 @AuditLog，因此独立子事务必须拆去外部的 VisitorAuditManager。
@Service
public class VisitorService {

    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);

    private final VisitorMessageMapper messageMapper;
    private final ProjectStatsMapper statsMapper;
    private final VisitorAuditManager visitorAuditManager;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final int maxSubmissionsPerMinute;

    // 单实例内存滑动窗口限流桶：键为客户端标识，值为最近一分钟历次成功提交时间戳；集群扩展时可平滑替换为 Redis Lua 脚本。
    private final ConcurrentHashMap<String, Deque<Instant>> rateLimitBuckets = new ConcurrentHashMap<>();

    public VisitorService(
            VisitorMessageMapper messageMapper,
            ProjectStatsMapper statsMapper,
            VisitorAuditManager visitorAuditManager,
            ApplicationEventPublisher applicationEventPublisher,
            // 【注解】@Value：从 application.yaml 或环境变量读入每分钟防刷限流阈值，默认 10 次，测试环境设为 3 次方便触发 429 断言。
            //   配置键名与 JPA 版完全一致，确保两套服务在部署与压测时只需同一份环境变量即可无缝互换。
            @Value("${me.eneisyou.sp-svc-visitor.rate-limit-per-minute:10}") int maxSubmissionsPerMinute
    ) {
        this.messageMapper = messageMapper;
        this.statsMapper = statsMapper;
        this.visitorAuditManager = visitorAuditManager;
        this.applicationEventPublisher = applicationEventPublisher;
        this.maxSubmissionsPerMinute = maxSubmissionsPerMinute;
    }

    /**
     * 查询已经通过管理员审核的前台公开留言，按创建时间与主键倒序排列。
     */
    // 【注解】@Transactional：显式开启 readOnly = true 只读事务模式，告知 Spring JDBC 事务管理器与底层数据库本次仅执行读操作。
    //   在读写分离架构中，这个标记能让数据源路由代理把高频列表查询自动引流到只读从库，显著减轻主库写入压力。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listApprovedMessages() {
        return messageMapper.findAllApprovedOrdered()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /**
     * 查询全部访客留言与面试邀约（含未审核记录），供 {@code sp_svc_admin} 后台集中审核。
     */
    // 【注解】@Transactional：开启只读事务查询后台全量审核列表，明确标示该方法不会修改任何数据库行，保持读写事务规范统一。
    //   纯 MyBatis 下结合显式只读标记同样能保证同一查询方法内复用同一条只读数据库连接。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listAllMessages() {
        return messageMapper.findAllOrdered()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /**
     * 提交访客留言或面试邀约：依次执行滑动窗口防刷检查、独立子事务审计落库、MyBatis 写入并回填主键，以及事务提交后异步事件发布。
     * <p>
     * 重点教学：一旦触发 1 分钟限流，先通过独立 Bean {@link VisitorAuditManager#recordAudit} 在全新 {@code REQUIRES_NEW}
     * 事务里提交一条 {@code REJECTED_RATE_LIMIT} 审计流水，再抛 429 迫使外层事务回滚且不发异步事件，真实呈现两层事务的彻底隔离。
     */
    // 【注解】@AuditLog：公共库 ja_lib_common 的方法级业务审计注解，由 AspectJ 环绕拦截器统一记录接口操作模块、动作名、耗时与异常状态。
    //   它负责输出结构化运维日志，与下方写进数据库的 VisitorAuditManager 审计表共同组成完整可观测体系。
    @AuditLog(module = "visitor", action = "提交访客留言或面试邀约")
    // 【注解】@ConcurrencyLimit：Spring Framework 7 原生零第三方依赖的并发信号量保护注解，最多允许 20 个虚拟线程同时进入本写方法。
    //   开启 Java 25 虚拟线程后必须用它守住底层数据库连接池防线，避免突发高并发流量瞬间把 HikariCP 挤爆引发雪崩。
    @ConcurrencyLimit(20)
    // 【注解】@Transactional：开启全异常回滚的 JDBC 读写事务（rollbackFor = Exception.class），杜绝受检异常意外漏回滚的风险。
    //   同时只有本事务成功提交后，下方发布的 VisitorMessageSubmittedEvent 才会被 AFTER_COMMIT 监听器放行到虚拟线程执行。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto submitMessage(CreateVisitorMessageRequest req, String clientKey) {
        String safeClientKey = (clientKey == null || clientKey.isBlank()) ? "anonymous" : clientKey.trim();
        // 直接从 Java 25 ScopedValue 作用域获取本次请求的全链路追踪编号，免去在方法签名里层层透传。
        String traceId = VisitorTraceContext.currentTraceId();

        // 1. 滑动窗口防刷检查：超限时先用 REQUIRES_NEW 独立事务把拦截记录写死进审计表，再抛 429 回滚外层主事务。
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

        // 2. 用 Lombok 建造者组装纯 MyBatis POJO，默认 approved = false 实现先审后发，插入后由 JDBC 自动回填自增 id。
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

        messageMapper.insert(entity);

        // 3. 记录正常受理的独立子事务审计流水，detail 中绝不写入访客隐私联系方式 contact。
        visitorAuditManager.recordAudit(
                "SUBMIT_MESSAGE",
                "ACCEPTED",
                safeClientKey,
                traceId,
                "访客留言已入库待审核 id=" + entity.getId() + " type=" + entity.getMessageType()
        );

        // 4. 发布领域事件：会被 Spring 事务同步管理器暂存，直到当前 JDBC 事务真正提交成功才切入虚拟线程推送通知。
        applicationEventPublisher.publishEvent(new VisitorMessageSubmittedEvent(
                entity.getId(),
                entity.getVisitorName(),
                entity.getCompany(),
                entity.getMessageType(),
                entity.getContent(),
                traceId
        ));
        return toMessageDto(entity);
    }

    /**
     * 管理员审核通过指定留言：先执行单条定向 {@code UPDATE}，返回 0 行说明主键不存在立即抛 404，否则查回最新实体转 DTO 返回。
     */
    // 【注解】@AuditLog：记录管理员在后台点击审核通过的操作耗时与成败日志，与 JPA 版保持完全相同的审计追踪粒度。
    //   审核接口被 sp_svc_admin 管理后台远程调用，任何异常都会留下清晰日志线索。
    @AuditLog(module = "visitor", action = "审核通过访客留言")
    // 【注解】@Transactional：开启全异常回滚读写事务，把定向更新审核标志与回查最新留言记录包在同一个数据库事务里保证一致性。
    //   如果目标主键不存在，抛出 404 BusinessException 后事务立刻干净退出。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto approveMessage(Long id) {
        int updated = messageMapper.approveById(id);
        if (updated == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id);
        }
        VisitorMessageEntity refreshed = messageMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id));
        return toMessageDto(refreshed);
    }

    /**
     * 管理员删除指定留言：直接执行按主键删除 SQL，通过受影响行数判断目标是否存在，不存在则抛标准 404 业务异常。
     */
    // 【注解】@AuditLog：为删除留言这一不可逆操作记录结构化审计日志，便于后续排查误删或异常操作。
    //   切面会在方法前后自动计时并捕获抛出的 404 或系统异常。
    @AuditLog(module = "visitor", action = "删除访客留言")
    // 【注解】@Transactional：开启全异常回滚读写事务保护删除操作，确保单条 DELETE 语义清晰、遇错自动回滚。
    //   相比 JPA 需要先查 existsById 再删，MyBatis 直接看 deleteById 受影响行数即可少走一次数据库查询。
    @Transactional(rollbackFor = Exception.class)
    public void deleteMessage(Long id) {
        int deleted = messageMapper.deleteById(id);
        if (deleted == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id);
        }
    }

    /**
     * 查询所有项目的累计点赞与浏览榜单，按点赞数降序排列。
     */
    // 【注解】@Transactional：使用 readOnly = true 只读事务读取作品互动榜单，明确只读意图并支持只读数据库路由优化。
    //   查询出的纯 POJO 经流式转换成跨端蛇形 DTO 列表返回给前端展示。
    @Transactional(readOnly = true)
    public List<ProjectLikeStatsDto> listProjectStats() {
        return statsMapper.findAllOrdered()
                .stream()
                .map(this::toStatsDto)
                .toList();
    }

    /**
     * 为指定作品原子增加一次点赞：直接执行 {@link ProjectStatsMapper#incrementLikeCountAtomically} 原子 SQL，
     * 把高并发加一交给数据库行锁彻底防丢赞；只有受影响行数为 0（新作品首次点赞）时才插入初始统计行。
     */
    // 【注解】@AuditLog：记录项目点赞接口的调用耗时和成败状态，方便观察高并发互动接口的真实性能表现。
    //   日志仅记录动作名与耗时，不打印多余大对象保持输出精炼。
    @AuditLog(module = "visitor", action = "项目点赞加一")
    // 【注解】@Transactional：开启全异常回滚读写事务，为原子点赞 SQL 与首次建行插入提供可靠的数据库事务保障。
    //   MyBatis 在执行完 @Update 后会自动清掉当前会话一级缓存，因此随后的 findByProjectSlug 必然查出递增后的真实最新值。
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementLike(String slug) {
        String normalized = normalizeSlug(slug);
        Instant now = Instant.now();

        // 优先走数据库级原子 UPDATE，高并发下绝不会出现先读旧值再内存加一写回造成的丢赞覆盖。
        int updated = statsMapper.incrementLikeCountAtomically(normalized, now);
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

        ProjectStatsEntity refreshed = statsMapper.findByProjectSlug(normalized)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目统计记录不存在 slug=" + normalized));
        return toStatsDto(refreshed);
    }

    /**
     * 为指定作品原子增加一次浏览量：同样优先执行数据库原子 {@code UPDATE view_count = view_count + 1}，
     * 尚无统计行时再自动初始化一条初始记录。
     */
    // 【注解】@AuditLog：为项目浏览量递增写接口记录操作审计日志，和点赞接口保持对称的可观测能力。
    //   当前端打开任意作品详情页时会异步触发本方法累计访问热度。
    @AuditLog(module = "visitor", action = "项目浏览加一")
    // 【注解】@Transactional：开启全异常回滚读写事务，确保原子浏览更新与首次建行逻辑在数据库层具备完整原子性。
    //   更新完毕后重新查出最新一行统计结果返回，供前端同步刷新页面计数。
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementView(String slug) {
        String normalized = normalizeSlug(slug);
        Instant now = Instant.now();

        int updated = statsMapper.incrementViewCountAtomically(normalized, now);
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

        ProjectStatsEntity refreshed = statsMapper.findByProjectSlug(normalized)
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
     * 基于一分钟滑动时间窗口尝试申请提交名额：未超限返回 {@code true} 并记录本次时间，超限返回 {@code false}。
     * Java 25（JEP 491）已彻底消除虚拟线程在 {@code synchronized} 中的载体线程钉住问题，且这里只做纳秒级内存队列操作。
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
