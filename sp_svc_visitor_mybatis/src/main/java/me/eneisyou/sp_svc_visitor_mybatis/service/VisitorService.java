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
import me.eneisyou.sp_svc_visitor_mybatis.event.VisitorMessageSubmittedEvent;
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
 * 【文件定位】访客留言、面试邀约与互动统计核心业务服务层（sp_svc_visitor_mybatis/.../service/VisitorService.java）
 * <p>
 * - 所属层级：访客互动微服务（纯 MyBatis 4.0.1 版）-> 业务逻辑与事务控制层。
 * - 【作用与原理】
 *   在完全不含 JPA/Hibernate 的纯 MyBatis + Spring JDBC（{@code DataSourceTransactionManager}）架构下，
 *   完整实现留言公开查询、后台全量查询/审核/删除、单客户端滑动窗口防刷限流、作品高并发原子点赞与浏览递增，
 *   并系统演示 Spring 事务管理的四层核心能力：
 *   <ol>
 *     <li>{@code @Transactional(readOnly = true)}：所有查询方法统一声明只读事务，向 JDBC 连接和只读数据库路由传递只读提示；</li>
 *     <li>{@code @Transactional(rollbackFor = Exception.class)}：所有写方法显式覆盖默认仅回滚运行时异常的规则，确保任何受检异常也回滚；</li>
 *     <li>{@code Propagation.REQUIRES_NEW}：跨 Bean 调用 {@link VisitorAuditManager#recordAudit} 独立写入审计表，
 *         外层主事务因 429 限流或异常回滚时，内层审计记录仍独立提交留存；</li>
 *     <li>{@code @TransactionalEventListener(AFTER_COMMIT) + @Async}：通过 {@link ApplicationEventPublisher} 发布事件，
 *         等当前 JDBC 事务提交成功后再切入 Java 25 虚拟线程发送通知，回滚则自动丢弃。</li>
 *   </ol>
 * - 【依赖来源】
 *   1. {@link VisitorMessageMapper} 与 {@link ProjectStatsMapper}：定义在 {@code mapper/} 目录，因贴有 {@code @Mapper}，
 *      由 {@code MybatisAutoConfiguration} 在启动时生成动态代理 Bean 并注入本服务；
 *   2. {@link VisitorAuditManager}：定义在 {@code manager/VisitorAuditManager.java}，因贴有 {@code @Component} 注册为独立 Bean，
 *      经 Spring 事务代理包装后注入，避免同类自调用导致 {@code REQUIRES_NEW} 失效；
 *   3. {@link ApplicationEventPublisher}：由 Spring {@code ApplicationContext} 容器自身实现并自动注入，负责把事件交给 {@code VisitorEventPublisher}；
 *   4. {@code @AuditLog} 切面：定义在公共库 {@code sp_lib_config} 中并由自动配置注册，依赖本模块引入的 {@code spring-boot-starter-aspectj} 生效；
 *   5. {@code @ConcurrencyLimit(20)} 拦截器：由 {@code config/VisitorResilienceConfig.java} 上的 {@code @EnableResilientMethods} 激活；
 *   6. 底层事务管理器：由 {@code mybatis-spring-boot-starter} 引入的 Spring JDBC 自动配置注册为 {@code DataSourceTransactionManager}。
 * - 【调用链路】
 *   HTTP 请求（Java 25 虚拟线程）-> {@code VisitorController}（设置 {@code ScopedValue} 追踪编号）
 *   -> 本类代理（依次经过 {@code @AuditLog} 切面 -> {@code @ConcurrencyLimit(20)} 并发限流 -> {@code @Transactional} 开启 JDBC 事务）
 *   -> 内存滑动窗口限流检查 -> {@link VisitorMessageMapper} / {@link ProjectStatsMapper} 执行 SQL
 *   -> 跨 Bean 调用 {@link VisitorAuditManager#recordAudit}（{@code REQUIRES_NEW} 独立事务）
 *   -> {@link ApplicationEventPublisher#publishEvent} -> 事务提交后由 {@code VisitorEventPublisher} 在虚拟线程发布标准 CloudEvent（按配置路由至本地/GCP/阿里云）。
 * - 【对比学习】
 *   与 {@code sp_svc_visitor_jpa}（8082 端口）中的同名服务相比，业务规则、错误码、限流阈值和事务传播行为完全一致；
 *   不同之处在于：本模块由 {@code DataSourceTransactionManager} 驱动纯 MyBatis 显式 SQL（如定向 {@code approveById}、直接看受影响行数的 {@code deleteById}
 *   以及原子 {@code incrementLikeCountAtomically}），不涉及 Hibernate 一级缓存和脏检查快照。
 * - 【避坑提醒】
 *   1. {@code REQUIRES_NEW} 独立子事务必须跨 Bean 调用 {@link VisitorAuditManager}，绝不能写成同类内部方法自调用；
 *   2. 这里的 {@code rateLimitBuckets} 属于单机进程内滑动窗口限流，适合单实例演示；如果部署为多副本集群，需要替换为 Redis + Lua 原子脚本统一计数。
 */
// =============================================================================
// 【调用链路】访客提交事务全景（ScopedValue + REQUIRES_NEW 独立审计 + AFTER_COMMIT 防假消息）
// @startuml
// skinparam shadowing false
// actor Client
// participant "VisitorController\n(ScopedValue TRACE_ID)" as Ctrl
// participant "VisitorService\n(@Transactional 主Tx A)" as Svc
// participant "VisitorAuditManager\n(REQUIRES_NEW 独立子Tx B)" as Audit
// participant "VisitorEventPublisher\n(AFTER_COMMIT + @Async)" as Pub
// Client -> Ctrl : POST /api/v1/visitor/messages
// Ctrl -> Svc : submitMessage(req, clientKey)
// activate Svc
// alt 1分钟内超限触发 429 限流
//   Svc -> Audit : recordAudit("SUBMIT", "RATE_LIMITED")
//   Audit --> Svc : 子Tx B 独立 COMMIT 落库
//   Svc --> Ctrl : 抛 BusinessException(429) -> 主Tx A ROLLBACK
//   note right of Pub : 主Tx A 回滚 -> AFTER_COMMIT 自动丢弃，绝不发假消息
// else 校验与限流通过（正常落库）
//   Svc -> Svc : VisitorMessageMapper.insert(...)
//   Svc -> Audit : recordAudit("SUBMIT", "ACCEPTED")
//   Audit --> Svc : 子Tx B 独立 COMMIT 落库
//   Svc -> Pub : publishEvent(VisitorMessageSubmittedEvent)
//   Svc --> Ctrl : 主Tx A COMMIT 成功
//   Pub -> Pub : 虚拟线程异步发送 CloudEvent
// end
// deactivate Svc
// @enduml
// =============================================================================
// 【注解】@Service（Spring Framework）：将本类注册为业务逻辑层单例 Bean，并在启动时由 Spring 生成动态代理，
//   统一承载方法上的 @Transactional、@ConcurrencyLimit 与 @AuditLog 拦截逻辑。
@Service
public class VisitorService {

    // 【作用与原理】防刷限流的滑动时间窗口长度，固定为 1 分钟。
    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);

    // 【依赖来源】MyBatis 自动生成的 VisitorMessageMapper 动态代理 Bean，负责 t_visitor_message 表的 SQL 读写。
    private final VisitorMessageMapper messageMapper;
    // 【依赖来源】MyBatis 自动生成的 ProjectStatsMapper 动态代理 Bean，负责 t_project_stats 表的查询与原子递增。
    private final ProjectStatsMapper statsMapper;
    // 【依赖来源】独立的 @Component Bean VisitorAuditManager，负责在 REQUIRES_NEW 新事务中写入 t_visitor_audit_log。
    private final VisitorAuditManager visitorAuditManager;
    // 【依赖来源】Spring 容器内置的 ApplicationEventPublisher，用于发布由 AFTER_COMMIT 监听器接收的领域事件。
    private final ApplicationEventPublisher applicationEventPublisher;
    // 【作用与原理】单个客户端在 1 分钟内允许成功提交留言的上限次数（生产默认 10，测试配置设为 3）。
    private final int maxSubmissionsPerMinute;

    // 【作用与原理】单实例内存滑动窗口限流桶：键为客户端标识，值为该客户端最近 1 分钟历次成功提交的时间戳队列。
    // 【规则级别】[架构取舍] 当前为单机内存实现，零外部依赖即可离线运行；多实例水平扩展时可平滑替换为 Redis Lua 脚本限流器。
    private final ConcurrentHashMap<String, Deque<Instant>> rateLimitBuckets = new ConcurrentHashMap<>();

    public VisitorService(
            VisitorMessageMapper messageMapper,
            ProjectStatsMapper statsMapper,
            VisitorAuditManager visitorAuditManager,
            ApplicationEventPublisher applicationEventPublisher,
            // 【注解】@Value("${me.eneisyou.sp-svc-visitor.rate-limit-per-minute:10}")（Spring Framework）：
            //   从 application.yaml 或环境变量读取每分钟限流上限，未配置时默认 10 次；测试配置压低为 3 次以便触发 429 断言。
            @Value("${me.eneisyou.sp-svc-visitor.rate-limit-per-minute:10}") int maxSubmissionsPerMinute
    ) {
        this.messageMapper = messageMapper;
        this.statsMapper = statsMapper;
        this.visitorAuditManager = visitorAuditManager;
        this.applicationEventPublisher = applicationEventPublisher;
        this.maxSubmissionsPerMinute = maxSubmissionsPerMinute;
    }

    // =========================================================================
    // 【分区】一、访客留言查询、提交、审核与删除业务
    // =========================================================================

    /**
     * 【作用与原理】查询已通过管理员审核的前台公开留言，按创建时间与主键倒序返回。
     */
    // 【注解】@Transactional(readOnly = true)（Spring 事务注解）：开启只读 JDBC 事务，向连接与只读从库路由传递只读提示。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listApprovedMessages() {
        return messageMapper.findAllApprovedOrdered()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /**
     * 【作用与原理】查询包含未审核项在内的全量访客留言与面试邀约，供管理后台 {@code sp_svc_admin} 审核处理。
     */
    // 【注解】@Transactional(readOnly = true)（Spring 事务注解）：以只读事务执行全量查询，保持读写边界清晰。
    @Transactional(readOnly = true)
    public List<VisitorMessageDto> listAllMessages() {
        return messageMapper.findAllOrdered()
                .stream()
                .map(this::toMessageDto)
                .toList();
    }

    /**
     * 【作用与原理】处理访客留言或面试邀约提交请求，按顺序执行 4 步：
     * <ol>
     *   <li>滑动窗口防刷检查：超限时先跨 Bean 调用 {@link VisitorAuditManager#recordAudit} 在 {@code REQUIRES_NEW}
     *       独立事务里写入 {@code REJECTED_RATE_LIMIT} 审计记录并立即提交，再抛出 429 异常回滚外层主事务；</li>
     *   <li>通过 MyBatis {@link VisitorMessageMapper#insert} 写入未审核留言（{@code approved = false}）并自动回填自增主键；</li>
     *   <li>跨 Bean 调用 {@link VisitorAuditManager#recordAudit} 记录脱敏的 {@code ACCEPTED} 受理审计流水；</li>
     *   <li>发布 {@link VisitorMessageSubmittedEvent}，等待当前 JDBC 事务真正提交后再在虚拟线程异步推送通知。</li>
     * </ol>
     */
    // 【注解】@AuditLog（ja_lib_common 自定义注解）：由 sp_lib_config 的 AspectJ 切面环绕拦截，自动记录模块、动作、耗时与成败运维日志。
    @AuditLog(module = "visitor", action = "提交访客留言或面试邀约")
    // 【注解】@ConcurrencyLimit(20)（Spring Framework 7 原生并发保护注解）：限制最多 20 个虚拟线程同时执行本写方法。
    // 【避坑提醒】虚拟线程大幅提高了 HTTP 并发接收能力，如果不限制同时写数据库的并发数，海量写请求会瞬间耗尽 HikariCP 数据库连接池。
    @ConcurrencyLimit(20)
    // 【注解】@Transactional(rollbackFor = Exception.class)（Spring 事务注解）：开启全异常回滚的 JDBC 读写事务。
    // 【避坑提醒】Spring 默认只对 RuntimeException 和 Error 回滚，显式写上 rollbackFor = Exception.class 可防止受检异常漏回滚。
    @Transactional(rollbackFor = Exception.class)
    public VisitorMessageDto submitMessage(CreateVisitorMessageRequest req, String clientKey) {
        String safeClientKey = (clientKey == null || clientKey.isBlank()) ? "anonymous" : clientKey.trim();
        // 从 Java 25 ScopedValue 作用域直接读取当前请求追踪编号，无需通过方法参数层层传递。
        String traceId = VisitorTraceContext.currentTraceId();

        // 1. 滑动窗口防刷检查：超限时先用 REQUIRES_NEW 独立事务把拦截流水写入审计表，再抛 429 回滚外层主事务。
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

        // 2. 使用 Lombok 建造者组装纯 MyBatis 实体，默认 approved = false 实现先审后展示，插入后由 JDBC 回填自增主键 id。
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

        // 3. 记录正常受理的独立子事务审计流水，detail 中绝不包含访客隐私联系方式 contact。
        visitorAuditManager.recordAudit(
                "SUBMIT_MESSAGE",
                "ACCEPTED",
                safeClientKey,
                traceId,
                "访客留言已写入数据库待审核 id=" + entity.getId() + " type=" + entity.getMessageType()
        );

        // 4. 发布领域事件：由 Spring 事务同步管理器暂存，直到当前 JDBC 事务成功提交才由虚拟线程回调推送通知，杜绝幽灵消息。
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
     * 【作用与原理】管理员审核通过指定留言：先执行单条定向 {@code UPDATE}，若受影响行数为 0 说明主键不存在立即抛 404，
     * 否则重新查回最新记录并转为 DTO 返回。
     */
    // 【注解】@AuditLog（ja_lib_common）：记录管理员点击审核通过的接口耗时与结果日志。
    @AuditLog(module = "visitor", action = "审核通过访客留言")
    // 【注解】@Transactional(rollbackFor = Exception.class)（Spring 事务注解）：将定向更新与回查最新记录包在同一读写事务内保证一致性。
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
     * 【作用与原理】管理员删除指定留言：直接执行按主键删除 SQL，利用受影响行数判断目标是否存在，不存在则抛 404 异常。
     */
    // 【注解】@AuditLog（ja_lib_common）：为不可逆的删除操作留下结构化审计日志，便于事后排查。
    @AuditLog(module = "visitor", action = "删除访客留言")
    // 【注解】@Transactional(rollbackFor = Exception.class)（Spring 事务注解）：在全异常回滚事务中执行删除操作。
    // 【对比学习】相比 JPA 常见写法先查 existsById 再删，MyBatis 直接检查 deleteById 受影响行数少了一次数据库查询。
    @Transactional(rollbackFor = Exception.class)
    public void deleteMessage(Long id) {
        int deleted = messageMapper.deleteById(id);
        if (deleted == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "留言不存在 id=" + id);
        }
    }

    // =========================================================================
    // 【分区】二、项目作品点赞与浏览统计业务（MyBatis 数据库原子 SQL 递增）
    // =========================================================================

    /**
     * 【作用与原理】查询全部项目的累计点赞与浏览榜单，按点赞数降序排列并转换为跨端 DTO 列表。
     */
    // 【注解】@Transactional(readOnly = true)（Spring 事务注解）：以只读事务读取作品互动榜单。
    @Transactional(readOnly = true)
    public List<ProjectLikeStatsDto> listProjectStats() {
        return statsMapper.findAllOrdered()
                .stream()
                .map(this::toStatsDto)
                .toList();
    }

    /**
     * 【作用与原理】为指定作品原子增加一次点赞：优先调用 {@link ProjectStatsMapper#incrementLikeCountAtomically}
     * 在数据库行锁内直接执行 {@code like_count = like_count + 1}，彻底防止高并发丢赞；
     * 仅当受影响行数为 0（新作品首次点赞）时才插入首条统计记录。
     */
    // 【注解】@AuditLog（ja_lib_common）：记录项目点赞接口的执行耗时与结果状态。
    @AuditLog(module = "visitor", action = "项目点赞加一")
    // 【注解】@Transactional(rollbackFor = Exception.class)（Spring 事务注解）：保障原子更新、首次建行与回查最新值在同一事务内完成。
    // 【作用与原理】MyBatis 执行完 @Update 会自动清空当前会话一级缓存，因此后续 findByProjectSlug 必然读回数据库加一后的实时数值。
    @Transactional(rollbackFor = Exception.class)
    public ProjectLikeStatsDto incrementLike(String slug) {
        String normalized = normalizeSlug(slug);
        Instant now = Instant.now();

        // 优先执行数据库级原子 UPDATE，高并发下绝不会出现“先查旧值、内存加一、再写回覆盖”导致的丢赞问题。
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
     * 【作用与原理】为指定作品原子增加一次浏览量：同样优先执行数据库原子 {@code UPDATE view_count = view_count + 1}，
     * 尚无统计记录时再自动插入初始行。
     */
    // 【注解】@AuditLog（ja_lib_common）：为项目浏览递增接口记录操作审计日志，与点赞接口保持一致。
    @AuditLog(module = "visitor", action = "项目浏览加一")
    // 【注解】@Transactional(rollbackFor = Exception.class)（Spring 事务注解）：确保原子浏览更新与首次建行的完整事务性。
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

    // =========================================================================
    // 【分区】三、入参规整、滑动窗口限流与 DTO 转换辅助方法
    // =========================================================================

    /**
     * 【作用与原理】将作品标识去空格并统一转为小写，防止因大小写不一致在同一张统计表里建出重复行；空白时抛 400 业务异常。
     */
    private String normalizeSlug(String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 不能为空");
        }
        return normalized;
    }

    /**
     * 【作用与原理】基于 1 分钟滑动时间窗口尝试申请一次提交名额：先清理早于 1 分钟的过期时间戳，
     * 未达上限则记入当前时间并返回 {@code true}，已达上限则返回 {@code false} 触发 429 拦截。
     * 【对比学习】Java 25（JEP 491）已经彻底解决早期虚拟线程在 {@code synchronized} 内钉住载体线程的问题，
     * 且本同步块内只执行纯内存双端队列操作，耗时极短且线程安全。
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

    /**
     * 【作用与原理】规整留言业务类型：未填或为空白时默认归类为 {@code GUESTBOOK}，已填时去空格并转为大写。
     */
    private String normalizeMessageType(String raw) {
        if (raw == null || raw.isBlank()) {
            return "GUESTBOOK";
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * 【作用与原理】将空白字符串统一转为 {@code null}，避免数据库可选列存入无意义的纯空格文本。
     */
    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    /**
     * 【作用与原理】将纯 MyBatis 留言实体转换为公共跨端响应 DTO，屏蔽底层表结构实现细节。
     */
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

    /**
     * 【作用与原理】将作品统计实体转换为公共跨端响应 DTO（输出 {@code project_slug}、{@code like_count}、{@code view_count}）。
     */
    private ProjectLikeStatsDto toStatsDto(ProjectStatsEntity entity) {
        return new ProjectLikeStatsDto(entity.getProjectSlug(), entity.getLikeCount(), entity.getViewCount());
    }
}
